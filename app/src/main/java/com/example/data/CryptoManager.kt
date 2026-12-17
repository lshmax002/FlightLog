package com.example.data

import android.content.Context
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.Mac
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

data class CryptoSecurityProfile(
    val isStrongBoxBacked: Boolean,
    val usesChaChaCascade: Boolean,
    val pinKdfAlgorithm: String,
    val pinIterations: Int,
    val isHardwarePeppered: Boolean
)

/**
 * Hardware-anchored envelope encryption and key-pepper manager (100% offline).
 *
 * Record encryption (`v2:`):
 * 1. Hardware KEK (AES-256-GCM in AndroidKeyStore, preferring StrongBox dedicated security chip
 *    on API 28+ with graceful TEE fallback) wraps a 512-bit CSPRNG master key (DEK).
 * 2. Each record write generates a fresh 256-bit salt and derives two independent 256-bit subkeys
 *    via RFC 5869 HKDF-SHA512 bound to the record's AAD context (ID) and cipher suite.
 * 3. Plaintext UTF-8 is padded with a 4-byte length prefix + random bytes to 256-byte buckets
 *    so ciphertext lengths do not reveal whether a record contains notes or tags.
 * 4. Cascaded dual-layer AEAD with AAD binding (prevents cross-row swapping & downgrade):
 *    - API 28+ (suite 1): inner ChaCha20-Poly1305 -> outer AES-256-GCM (distinct keys & 96-bit IVs).
 *    - API 24-27 fallback (suite 2): inner AES-256-GCM -> outer AES-256-GCM (distinct keys & IVs).
 * 5. Legacy `v1:` single-key AES-256-GCM ciphertexts remain transparently readable for migration.
 *
 * Caching the unwrapped DEK in process memory also eliminates per-row KeyStore Binder IPCs,
 * making decryption significantly faster while strengthening cryptographic guarantees.
 */
object CryptoManager {
    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val VAULT_PREFS = "flight_crypto_vault"

    private const val KEY_LEGACY_V1 = "flightlog_aes256_gcm_v1"
    private const val KEY_KEK_V2_SB = "flightlog_kek_v2_sb"
    private const val KEY_KEK_V2_TEE = "flightlog_kek_v2_tee"
    private const val KEY_PEPPER_V2_SB = "flightlog_pin_pepper_v2_sb"
    private const val KEY_PEPPER_V2_TEE = "flightlog_pin_pepper_v2_tee"

    private const val PREF_WRAPPED_DEK = "wrapped_dek_v2"
    private const val PREF_WRAPPED_PEPPER = "wrapped_pepper_v2"
    private const val PREF_KEK_TIER = "kek_tier_v2"
    private const val PREF_PEPPER_TIER = "pepper_tier_v2"
    private const val TIER_STRONGBOX = "sb"
    private const val TIER_TEE = "tee"
    private const val TIER_TEE_WRAPPED = "tee_wrap"

    private const val AES_GCM = "AES/GCM/NoPadding"
    private const val CHACHA_POLY = "ChaCha20/Poly1305/NoPadding"
    private const val HMAC_SHA512 = "HmacSHA512"
    private const val HMAC_SHA256 = "HmacSHA256"

    private const val PREFIX_V1 = "v1:"
    private const val PREFIX_V2 = "v2:"
    private const val VERSION_V2: Byte = 2
    private const val SUITE_CHACHA_AES: Byte = 1
    private const val SUITE_DUAL_AES: Byte = 2

    private const val DEK_BYTES = 64
    private const val PEPPER_BYTES = 32
    private const val SALT_BYTES = 32
    private const val IV_BYTES = 12
    private const val SUBKEY_BYTES = 32
    private const val GCM_TAG_BITS = 128
    private const val TAG_BYTES = 16
    private const val PADDING_BUCKET_BYTES = 256
    private const val V2_HEADER_BYTES = 1 + 1 + SALT_BYTES + IV_BYTES + IV_BYTES

    private val vaultLock = Any()
    private val pepperLock = Any()
    private val legacyLock = Any()
    private val secureRandom = SecureRandom()

    @Volatile
    private var cachedMasterDek: ByteArray? = null

    @Volatile
    private var cachedDekStrongBox: Boolean = false

    @Volatile
    private var cachedPepperKey: SecretKey? = null

    @Volatile
    private var cachedLegacyKey: SecretKey? = null

    @Volatile
    private var legacyKeyMissing: Boolean = false

    @Volatile
    private var cachedChaChaSupported: Boolean? = null

    fun needsUpgrade(encoded: String): Boolean = encoded.startsWith(PREFIX_V1)

    fun encrypt(context: Context, plainText: String, aadContext: String = ""): String {
        val masterDek = getOrCreateMasterDek(context.applicationContext)
        val suite = if (isChaChaPolySupported()) SUITE_CHACHA_AES else SUITE_DUAL_AES
        val salt = ByteArray(SALT_BYTES).also { secureRandom.nextBytes(it) }
        val ivInner = ByteArray(IV_BYTES).also { secureRandom.nextBytes(it) }
        val ivOuter = ByteArray(IV_BYTES).also { secureRandom.nextBytes(it) }
        val aad = buildRecordAad(suite, aadContext)
        val info = buildHkdfInfo(suite, aadContext)

        val plainBytes = plainText.toByteArray(Charsets.UTF_8)
        val padded = padPlaintext(plainBytes)
        var prk: ByteArray? = null
        var okm: ByteArray? = null
        var kInner: ByteArray? = null
        var kOuter: ByteArray? = null
        var innerCiphertext: ByteArray? = null
        return try {
            prk = hkdfExtract(salt, masterDek)
            okm = hkdfExpand(prk, info, SUBKEY_BYTES * 2)
            kInner = okm.copyOfRange(0, SUBKEY_BYTES)
            kOuter = okm.copyOfRange(SUBKEY_BYTES, SUBKEY_BYTES * 2)

            innerCiphertext = encryptInner(suite, kInner, ivInner, aad, padded)
            val outerCiphertext = encryptAesGcm(kOuter, ivOuter, aad, innerCiphertext)

            val output = ByteArray(V2_HEADER_BYTES + outerCiphertext.size)
            output[0] = VERSION_V2
            output[1] = suite
            var offset = 2
            System.arraycopy(salt, 0, output, offset, SALT_BYTES)
            offset += SALT_BYTES
            System.arraycopy(ivInner, 0, output, offset, IV_BYTES)
            offset += IV_BYTES
            System.arraycopy(ivOuter, 0, output, offset, IV_BYTES)
            offset += IV_BYTES
            System.arraycopy(outerCiphertext, 0, output, offset, outerCiphertext.size)
            PREFIX_V2 + Base64.encodeToString(output, Base64.NO_WRAP)
        } finally {
            plainBytes.fill(0)
            padded.fill(0)
            prk?.fill(0)
            okm?.fill(0)
            kInner?.fill(0)
            kOuter?.fill(0)
            innerCiphertext?.fill(0)
        }
    }

    fun decrypt(context: Context, encoded: String, aadContext: String = ""): String? {
        return when {
            encoded.startsWith(PREFIX_V2) -> decryptV2(context.applicationContext, encoded, aadContext)
            encoded.startsWith(PREFIX_V1) -> decryptV1(encoded)
            else -> null
        }
    }

    /**
     * Computes a non-exportable hardware-backed HMAC-SHA256 tag for PIN peppering.
     * Even if DataStore and SQLite are copied off the device, PIN digests cannot be verified
     * without the AndroidKeyStore HMAC key resident inside TEE / StrongBox.
     */
    fun hardwareHmacSha256(context: Context, input: ByteArray): ByteArray {
        val key = getOrCreatePepperKey(context.applicationContext)
        return Mac.getInstance(HMAC_SHA256).apply { init(key) }.doFinal(input)
    }

    /**
     * Returns the live cryptographic profile active on this device.
     * Call from a background dispatcher so initial KeyStore inspection never blocks rendering.
     */
    fun securityProfile(context: Context): CryptoSecurityProfile {
        val appContext = context.applicationContext
        val strongBox = try {
            val prefs = vaultPrefs(appContext)
            when (prefs.getString(PREF_KEK_TIER, null)) {
                TIER_STRONGBOX -> true
                TIER_TEE -> false
                else -> {
                    getOrCreateMasterDek(appContext)
                    cachedDekStrongBox
                }
            }
        } catch (_: Exception) {
            hasStrongBoxFeature(appContext)
        }
        val chaCha = isChaChaPolySupported()
        val kdfAlg = PinHasher.preferredAlgorithm()
        return CryptoSecurityProfile(
            isStrongBoxBacked = strongBox,
            usesChaChaCascade = chaCha,
            pinKdfAlgorithm = kdfAlg,
            pinIterations = PinHasher.ITERATIONS,
            isHardwarePeppered = true
        )
    }

    private fun decryptV2(appContext: Context, encoded: String, aadContext: String): String? {
        val raw = try {
            Base64.decode(encoded.removePrefix(PREFIX_V2), Base64.NO_WRAP)
        } catch (_: Exception) {
            return null
        }
        if (raw.size < V2_HEADER_BYTES + TAG_BYTES * 2 + 4) return null
        if (raw[0] != VERSION_V2) return null
        val suite = raw[1]
        if (suite != SUITE_CHACHA_AES && suite != SUITE_DUAL_AES) return null

        val salt = raw.copyOfRange(2, 2 + SALT_BYTES)
        val ivInner = raw.copyOfRange(2 + SALT_BYTES, 2 + SALT_BYTES + IV_BYTES)
        val ivOuter = raw.copyOfRange(2 + SALT_BYTES + IV_BYTES, V2_HEADER_BYTES)
        val aad = buildRecordAad(suite, aadContext)
        val info = buildHkdfInfo(suite, aadContext)

        var prk: ByteArray? = null
        var okm: ByteArray? = null
        var kInner: ByteArray? = null
        var kOuter: ByteArray? = null
        var innerCiphertext: ByteArray? = null
        var padded: ByteArray? = null
        var plainBytes: ByteArray? = null
        return try {
            val masterDek = getOrCreateMasterDek(appContext)
            prk = hkdfExtract(salt, masterDek)
            okm = hkdfExpand(prk, info, SUBKEY_BYTES * 2)
            kInner = okm.copyOfRange(0, SUBKEY_BYTES)
            kOuter = okm.copyOfRange(SUBKEY_BYTES, SUBKEY_BYTES * 2)

            innerCiphertext = decryptAesGcm(kOuter, ivOuter, aad, raw, V2_HEADER_BYTES, raw.size - V2_HEADER_BYTES)
            padded = decryptInner(suite, kInner, ivInner, aad, innerCiphertext)
            plainBytes = unpadPlaintext(padded) ?: return null
            String(plainBytes, Charsets.UTF_8)
        } catch (_: Exception) {
            null
        } finally {
            prk?.fill(0)
            okm?.fill(0)
            kInner?.fill(0)
            kOuter?.fill(0)
            innerCiphertext?.fill(0)
            padded?.fill(0)
            plainBytes?.fill(0)
        }
    }

    private fun decryptV1(encoded: String): String? {
        val key = getExistingLegacyV1Key() ?: return null
        return try {
            val raw = Base64.decode(encoded.removePrefix(PREFIX_V1), Base64.NO_WRAP)
            if (raw.size < IV_BYTES + TAG_BYTES) return null
            val cipher = Cipher.getInstance(AES_GCM)
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, raw, 0, IV_BYTES))
            String(cipher.doFinal(raw, IV_BYTES, raw.size - IV_BYTES), Charsets.UTF_8)
        } catch (_: Exception) {
            null
        }
    }

    private fun getExistingLegacyV1Key(): SecretKey? {
        cachedLegacyKey?.let { return it }
        if (legacyKeyMissing) return null
        return synchronized(legacyLock) {
            cachedLegacyKey?.let { return it }
            if (legacyKeyMissing) return null
            val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            val existing = keyStore.getKey(KEY_LEGACY_V1, null) as? SecretKey
            if (existing != null) {
                cachedLegacyKey = existing
            } else {
                legacyKeyMissing = true
            }
            existing
        }
    }

    private fun getOrCreateMasterDek(appContext: Context): ByteArray {
        cachedMasterDek?.let { return it }
        return synchronized(vaultLock) {
            cachedMasterDek?.let { return it }
            val prefs = vaultPrefs(appContext)
            val existingWrapped = prefs.getString(PREF_WRAPPED_DEK, null)
            if (!existingWrapped.isNullOrBlank()) {
                val tier = prefs.getString(PREF_KEK_TIER, TIER_TEE) ?: TIER_TEE
                val alias = if (tier == TIER_STRONGBOX) KEY_KEK_V2_SB else KEY_KEK_V2_TEE
                val kek = loadKeyWithRetry(alias)
                    ?: throw IllegalStateException("Hardware KEK missing for tier=$tier")
                val raw = Base64.decode(existingWrapped, Base64.NO_WRAP)
                if (raw.size < IV_BYTES + TAG_BYTES + DEK_BYTES) {
                    throw IllegalStateException("Corrupted wrapped DEK payload")
                }
                val cipher = Cipher.getInstance(AES_GCM)
                cipher.init(Cipher.DECRYPT_MODE, kek, GCMParameterSpec(GCM_TAG_BITS, raw, 0, IV_BYTES))
                cipher.updateAAD(wrapAad(tier))
                val dek = cipher.doFinal(raw, IV_BYTES, raw.size - IV_BYTES)
                require(dek.size == DEK_BYTES) { "Unexpected DEK size" }
                cachedDekStrongBox = tier == TIER_STRONGBOX
                cachedMasterDek = dek
                return dek
            }

            // Generate a fresh 512-bit DEK and wrap it with StrongBox (preferred) or TEE KEK.
            val freshDek = ByteArray(DEK_BYTES).also { secureRandom.nextBytes(it) }
            var tier = TIER_TEE
            var wrapped: ByteArray? = null
            if (hasStrongBoxFeature(appContext)) {
                wrapped = try {
                    val sbKek = getOrGenerateKek(KEY_KEK_V2_SB, strongBox = true)
                    wrapDek(sbKek, TIER_STRONGBOX, freshDek).also { tier = TIER_STRONGBOX }
                } catch (_: Exception) {
                    deleteKeyQuietly(KEY_KEK_V2_SB)
                    null
                }
            }
            if (wrapped == null) {
                wrapped = try {
                    val teeKek = getOrGenerateKek(KEY_KEK_V2_TEE, strongBox = false)
                    wrapDek(teeKek, TIER_TEE, freshDek)
                } catch (_: Exception) {
                    if (prefs.getString(PREF_PEPPER_TIER, null) != TIER_TEE_WRAPPED) {
                        deleteKeyQuietly(KEY_KEK_V2_TEE)
                    }
                    val teeKek = getOrGenerateKek(KEY_KEK_V2_TEE, strongBox = false)
                    wrapDek(teeKek, TIER_TEE, freshDek)
                }
                tier = TIER_TEE
            }
            val encoded = Base64.encodeToString(wrapped, Base64.NO_WRAP)
            // commit() synchronously so an immediate process kill cannot discard the newly created DEK.
            val saved = prefs.edit()
                .putString(PREF_KEK_TIER, tier)
                .putString(PREF_WRAPPED_DEK, encoded)
                .commit()
            if (!saved) {
                freshDek.fill(0)
                throw IllegalStateException("Failed to persist wrapped DEK")
            }
            cachedDekStrongBox = tier == TIER_STRONGBOX
            cachedMasterDek = freshDek
            freshDek
        }
    }

    private fun getOrGenerateKek(alias: String, strongBox: Boolean): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (keyStore.getKey(alias, null) as? SecretKey)?.let { return it }
        val builder = KeyGenParameterSpec.Builder(
            alias,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setRandomizedEncryptionRequired(true)
        if (strongBox && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            builder.setIsStrongBoxBacked(true)
        }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        generator.init(builder.build())
        return generator.generateKey()
    }

    private fun wrapDek(kek: SecretKey, tier: String, dek: ByteArray): ByteArray {
        val cipher = Cipher.getInstance(AES_GCM)
        cipher.init(Cipher.ENCRYPT_MODE, kek)
        cipher.updateAAD(wrapAad(tier))
        val iv = cipher.iv
        require(iv.size == IV_BYTES) { "Unexpected wrap IV length" }
        val ct = cipher.doFinal(dek)
        return ByteArray(iv.size + ct.size).apply {
            System.arraycopy(iv, 0, this, 0, iv.size)
            System.arraycopy(ct, 0, this, iv.size, ct.size)
        }
    }

    private fun getOrCreatePepperKey(appContext: Context): SecretKey {
        cachedPepperKey?.let { return it }
        return synchronized(pepperLock) {
            cachedPepperKey?.let { return it }
            val prefs = vaultPrefs(appContext)
            val savedTier = prefs.getString(PREF_PEPPER_TIER, null)
            if (savedTier == TIER_TEE_WRAPPED) {
                val encoded = prefs.getString(PREF_WRAPPED_PEPPER, null)
                    ?: throw IllegalStateException("Wrapped PIN pepper payload missing")
                val kek = loadKeyWithRetry(KEY_KEK_V2_TEE)
                    ?: throw IllegalStateException("Hardware KEK missing for wrapped PIN pepper")
                val raw = Base64.decode(encoded, Base64.NO_WRAP)
                if (raw.size < IV_BYTES + TAG_BYTES + PEPPER_BYTES) {
                    throw IllegalStateException("Corrupted wrapped PIN pepper payload")
                }
                val cipher = Cipher.getInstance(AES_GCM)
                cipher.init(Cipher.DECRYPT_MODE, kek, GCMParameterSpec(GCM_TAG_BITS, raw, 0, IV_BYTES))
                cipher.updateAAD(pepperWrapAad())
                val pepperBytes = cipher.doFinal(raw, IV_BYTES, raw.size - IV_BYTES)
                require(pepperBytes.size == PEPPER_BYTES) { "Unexpected PIN pepper size" }
                val spec = SecretKeySpec(pepperBytes, HMAC_SHA256)
                cachedPepperKey = spec
                return spec
            }
            if (savedTier != null) {
                val alias = if (savedTier == TIER_STRONGBOX) KEY_PEPPER_V2_SB else KEY_PEPPER_V2_TEE
                val existing = loadKeyWithRetry(alias)
                    ?: throw IllegalStateException("Hardware PIN pepper missing for tier=$savedTier")
                cachedPepperKey = existing
                return existing
            }

            var tier = TIER_TEE
            var key: SecretKey? = null
            if (hasStrongBoxFeature(appContext)) {
                key = try {
                    val candidate = getOrGenerateHmacKey(KEY_PEPPER_V2_SB, strongBox = true)
                    // Probe signing once because some StrongBox HALs reject HMAC at runtime.
                    Mac.getInstance(HMAC_SHA256).apply { init(candidate) }.doFinal(byteArrayOf(0x42))
                    tier = TIER_STRONGBOX
                    candidate
                } catch (_: Exception) {
                    deleteKeyQuietly(KEY_PEPPER_V2_SB)
                    null
                }
            }
            if (key == null) {
                key = tryGenerateAndProbeTeeHmac()
                if (key == null) {
                    deleteKeyQuietly(KEY_PEPPER_V2_TEE)
                    key = tryGenerateAndProbeTeeHmac()
                }
                if (key != null) {
                    tier = TIER_TEE
                }
            }
            if (key != null) {
                prefs.edit().putString(PREF_PEPPER_TIER, tier).commit()
                cachedPepperKey = key
                return key
            }

            // Fallback for TEE HALs (e.g. select Huawei HarmonyOS / MediaTek devices) that reject
            // KeyStore HMAC-SHA256: generate a 256-bit CSPRNG pepper wrapped by the TEE AES-GCM KEK.
            val freshPepper = ByteArray(PEPPER_BYTES).also { secureRandom.nextBytes(it) }
            val teeKek = getOrGenerateKek(KEY_KEK_V2_TEE, strongBox = false)
            val cipher = Cipher.getInstance(AES_GCM)
            cipher.init(Cipher.ENCRYPT_MODE, teeKek)
            cipher.updateAAD(pepperWrapAad())
            val iv = cipher.iv
            require(iv.size == IV_BYTES) { "Unexpected pepper wrap IV length" }
            val ct = cipher.doFinal(freshPepper)
            val wrapped = ByteArray(iv.size + ct.size).apply {
                System.arraycopy(iv, 0, this, 0, iv.size)
                System.arraycopy(ct, 0, this, iv.size, ct.size)
            }
            val saved = prefs.edit()
                .putString(PREF_PEPPER_TIER, TIER_TEE_WRAPPED)
                .putString(PREF_WRAPPED_PEPPER, Base64.encodeToString(wrapped, Base64.NO_WRAP))
                .commit()
            if (!saved) {
                freshPepper.fill(0)
                throw IllegalStateException("Failed to persist wrapped PIN pepper")
            }
            val spec = SecretKeySpec(freshPepper, HMAC_SHA256)
            cachedPepperKey = spec
            spec
        }
    }

    private fun tryGenerateAndProbeTeeHmac(): SecretKey? = try {
        val candidate = getOrGenerateHmacKey(KEY_PEPPER_V2_TEE, strongBox = false)
        Mac.getInstance(HMAC_SHA256).apply { init(candidate) }.doFinal(byteArrayOf(0x42))
        candidate
    } catch (_: Exception) {
        null
    }

    private fun loadKeyWithRetry(alias: String): SecretKey? {
        repeat(2) { attempt ->
            try {
                val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
                val key = keyStore.getKey(alias, null) as? SecretKey
                if (key != null || attempt == 1) return key
            } catch (_: Exception) {
                if (attempt == 1) return null
            }
        }
        return null
    }

    private fun getOrGenerateHmacKey(alias: String, strongBox: Boolean): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (keyStore.getKey(alias, null) as? SecretKey)?.let { return it }
        val builder = KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_SIGN)
            .setDigests(KeyProperties.DIGEST_SHA256)
            .setKeySize(256)
        if (strongBox && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            builder.setIsStrongBoxBacked(true)
        }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_HMAC_SHA256, ANDROID_KEYSTORE)
        generator.init(builder.build())
        return generator.generateKey()
    }

    private fun deleteKeyQuietly(alias: String) {
        runCatching {
            val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            if (keyStore.containsAlias(alias)) keyStore.deleteEntry(alias)
        }
    }

    private fun hasStrongBoxFeature(appContext: Context): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.P &&
            runCatching { appContext.packageManager.hasSystemFeature(PackageManager.FEATURE_STRONGBOX_KEYSTORE) }
                .getOrDefault(false)

    private fun isChaChaPolySupported(): Boolean {
        cachedChaChaSupported?.let { return it }
        val supported = if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
            false
        } else {
            runCatching {
                val c = Cipher.getInstance(CHACHA_POLY)
                c.init(
                    Cipher.ENCRYPT_MODE,
                    SecretKeySpec(ByteArray(SUBKEY_BYTES), "ChaCha20"),
                    IvParameterSpec(ByteArray(IV_BYTES))
                )
                c.updateAAD(byteArrayOf(1))
                c.doFinal(byteArrayOf(2)).size == 1 + TAG_BYTES
            }.getOrDefault(false)
        }
        cachedChaChaSupported = supported
        return supported
    }

    private fun encryptInner(
        suite: Byte,
        key: ByteArray,
        iv: ByteArray,
        aad: ByteArray,
        plain: ByteArray
    ): ByteArray = when (suite) {
        SUITE_CHACHA_AES -> {
            val cipher = Cipher.getInstance(CHACHA_POLY)
            cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "ChaCha20"), IvParameterSpec(iv))
            cipher.updateAAD(aad)
            cipher.doFinal(plain)
        }
        else -> encryptAesGcm(key, iv, aad, plain)
    }

    private fun decryptInner(
        suite: Byte,
        key: ByteArray,
        iv: ByteArray,
        aad: ByteArray,
        ciphertext: ByteArray
    ): ByteArray = when (suite) {
        SUITE_CHACHA_AES -> {
            val cipher = Cipher.getInstance(CHACHA_POLY)
            cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "ChaCha20"), IvParameterSpec(iv))
            cipher.updateAAD(aad)
            cipher.doFinal(ciphertext)
        }
        else -> decryptAesGcm(key, iv, aad, ciphertext, 0, ciphertext.size)
    }

    private fun encryptAesGcm(
        key: ByteArray,
        iv: ByteArray,
        aad: ByteArray,
        plain: ByteArray
    ): ByteArray {
        val cipher = Cipher.getInstance(AES_GCM)
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(GCM_TAG_BITS, iv))
        cipher.updateAAD(aad)
        return cipher.doFinal(plain)
    }

    private fun decryptAesGcm(
        key: ByteArray,
        iv: ByteArray,
        aad: ByteArray,
        input: ByteArray,
        offset: Int,
        length: Int
    ): ByteArray {
        val cipher = Cipher.getInstance(AES_GCM)
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(GCM_TAG_BITS, iv))
        cipher.updateAAD(aad)
        return cipher.doFinal(input, offset, length)
    }

    private fun hkdfExtract(salt: ByteArray, ikm: ByteArray): ByteArray {
        val mac = Mac.getInstance(HMAC_SHA512)
        mac.init(SecretKeySpec(salt, HMAC_SHA512))
        return mac.doFinal(ikm)
    }

    private fun hkdfExpand(prk: ByteArray, info: ByteArray, length: Int): ByteArray {
        val hashLen = 64
        val blocks = (length + hashLen - 1) / hashLen
        require(blocks in 1..255) { "Invalid HKDF length" }
        val mac = Mac.getInstance(HMAC_SHA512)
        val prkKey = SecretKeySpec(prk, HMAC_SHA512)
        val okm = ByteArray(length)
        var prev = ByteArray(0)
        var offset = 0
        for (i in 1..blocks) {
            mac.init(prkKey)
            if (prev.isNotEmpty()) mac.update(prev)
            mac.update(info)
            mac.update(i.toByte())
            val block = mac.doFinal()
            if (prev.isNotEmpty()) prev.fill(0)
            prev = block
            val take = minOf(hashLen, length - offset)
            System.arraycopy(block, 0, okm, offset, take)
            offset += take
        }
        prev.fill(0)
        return okm
    }

    private fun padPlaintext(plain: ByteArray): ByteArray {
        val headerAndBody = 4 + plain.size
        val paddedLen = ((headerAndBody + PADDING_BUCKET_BYTES - 1) / PADDING_BUCKET_BYTES) * PADDING_BUCKET_BYTES
        val out = ByteArray(paddedLen)
        val len = plain.size
        out[0] = ((len ushr 24) and 0xFF).toByte()
        out[1] = ((len ushr 16) and 0xFF).toByte()
        out[2] = ((len ushr 8) and 0xFF).toByte()
        out[3] = (len and 0xFF).toByte()
        System.arraycopy(plain, 0, out, 4, len)
        val padCount = paddedLen - headerAndBody
        if (padCount > 0) {
            val randomPad = ByteArray(padCount)
            secureRandom.nextBytes(randomPad)
            System.arraycopy(randomPad, 0, out, headerAndBody, padCount)
            randomPad.fill(0)
        }
        return out
    }

    private fun unpadPlaintext(padded: ByteArray): ByteArray? {
        if (padded.size < 4) return null
        val len = ((padded[0].toInt() and 0xFF) shl 24) or
            ((padded[1].toInt() and 0xFF) shl 16) or
            ((padded[2].toInt() and 0xFF) shl 8) or
            (padded[3].toInt() and 0xFF)
        if (len < 0 || len > padded.size - 4) return null
        return padded.copyOfRange(4, 4 + len)
    }

    private fun buildRecordAad(suite: Byte, aadContext: String): ByteArray =
        "flightlog-aad-v2|$suite|$aadContext".toByteArray(Charsets.UTF_8)

    private fun buildHkdfInfo(suite: Byte, aadContext: String): ByteArray =
        "flightlog-hkdf-v2|$suite|$aadContext".toByteArray(Charsets.UTF_8)

    private fun wrapAad(tier: String): ByteArray =
        "flightlog-dek-wrap-v2|$tier".toByteArray(Charsets.UTF_8)

    private fun pepperWrapAad(): ByteArray =
        "flightlog-pepper-wrap-v2|$TIER_TEE_WRAPPED".toByteArray(Charsets.UTF_8)

    private fun vaultPrefs(appContext: Context): SharedPreferences =
        appContext.getSharedPreferences(VAULT_PREFS, Context.MODE_PRIVATE)
}
