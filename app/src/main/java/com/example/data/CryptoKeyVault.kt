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
import javax.crypto.spec.SecretKeySpec
import kotlinx.coroutines.sync.Mutex

data class CryptoSecurityProfile(
    val isStrongBoxBacked: Boolean,
    val usesChaCha20: Boolean,
    val isPinKeyDerived: Boolean,
    val isDualEncrypted: Boolean,
    val pinKdfAlgorithm: String,
    val pinIterations: Int,
    val isHardwarePeppered: Boolean,
    val keyGeneration: Int
)

/**
 * Pending Layer 1 PIN key rotation prepared off the main thread.
 * Persisted state is not modified until [CryptoKeyVault.commitPinRotation] succeeds.
 */
class PendingPinRotation internal constructor(
    internal val oldKeySnapshot: ByteArray?,
    internal val newKey: ByteArray,
    internal val newEncSaltB64: String,
    internal val previousGeneration: Int
) {
    fun wipeNew() {
        newKey.fill(0)
    }

    internal fun wipeAll() {
        oldKeySnapshot?.fill(0)
        newKey.fill(0)
    }
}

/**
 * Two-tier, zero-universal-key cryptographic vault (100% offline).
 *
 * - **Layer 2 master key (`K_l2_master`, 256-bit CSPRNG)**: uniquely generated per installation
 *   and sealed by AndroidKeyStore (StrongBox dedicated security chip on API 28+, graceful TEE
 *   fallback, and OTA-stable device-salted software KEK only when hardware KeyStore HALs fail).
 *   Used to double-encrypt every record, preference blob, widget snapshot, and the sealed Layer 1
 *   key blob.
 * - **Layer 1 master key (`K_l1_master`, 256-bit)**: stretched directly from the user's 6-digit
 *   PIN via `PBKDF2WithHmacSHA512` (210,000 iterations, fresh 256-bit CSPRNG salt) mixed with
 *   the unique per-device non-exportable HMAC-SHA256 pepper via `HKDF-SHA512`.
 *   - Persisted strictly sealed under Layer 2 so disabling PIN lock continues reusing the user's
 *     first/active PIN-derived key and headless home-screen widgets continue saving encrypted logs.
 *   - Before a user sets their first PIN, a unique per-install CSPRNG key is used temporarily and
 *     is retired/replaced the instant the first PIN is configured.
 *   - Changing the PIN derives a brand-new key from a fresh salt, re-encrypts all data atomically,
 *     increments `keyGeneration`, and zero-wipes the old key.
 */
object CryptoKeyVault {
    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val VAULT_PREFS = "flight_crypto_vault"

    // Legacy aliases preserved strictly for transparent v1/v2 migration
    private const val KEY_LEGACY_V1 = "flightlog_aes256_gcm_v1"
    private const val KEY_KEK_V2_SB = "flightlog_kek_v2_sb"
    private const val KEY_KEK_V2_TEE = "flightlog_kek_v2_tee"
    private const val KEY_PEPPER_V2_SB = "flightlog_pin_pepper_v2_sb"
    private const val KEY_PEPPER_V2_TEE = "flightlog_pin_pepper_v2_tee"

    private const val PREF_LEGACY_WRAPPED_DEK = "wrapped_dek_v2"
    private const val PREF_LEGACY_KEK_TIER = "kek_tier_v2"

    // Layer 2 & Pepper prefs
    private const val PREF_WRAPPED_L2_KEY = "wrapped_l2_key_v3"
    private const val PREF_L2_TIER = "l2_kek_tier_v3"
    private const val PREF_WRAPPED_PEPPER = "wrapped_pepper_v2"
    private const val PREF_PEPPER_TIER = "pepper_tier_v2"
    private const val PREF_SW_SALT = "sw_kek_salt_v2"

    // Layer 1 (PIN-derived) sealed prefs
    private const val PREF_SEALED_L1_KEY = "sealed_l1_key_v3"
    private const val PREF_L1_ENC_SALT = "l1_enc_salt_v3"
    private const val PREF_L1_SOURCE = "l1_key_source_v3"
    private const val PREF_L1_KEY_GEN = "l1_key_gen_v3"

    private const val SOURCE_PIN = "pin"
    private const val SOURCE_RANDOM_INIT = "random_init"

    private const val TIER_STRONGBOX = "sb"
    private const val TIER_TEE = "tee"
    private const val TIER_TEE_WRAPPED = "tee_wrap"
    private const val TIER_SW = "sw"

    private const val AES_GCM = "AES/GCM/NoPadding"
    private const val HMAC_SHA256 = "HmacSHA256"

    private const val KEY_BYTES = 32
    private const val LEGACY_DEK_BYTES = 64
    private const val PEPPER_BYTES = 32
    private const val SALT_BYTES = 32
    private const val IV_BYTES = 12
    private const val GCM_TAG_BITS = 128
    private const val TAG_BYTES = 16

    /** Serializes PIN key rotations against concurrent record/preference/widget writes. */
    val rotationMutex = Mutex()

    private val l1Lock = Any()
    private val l2Lock = Any()
    private val legacyDekLock = Any()
    private val pepperLock = Any()
    private val legacyV1Lock = Any()
    private val localSecureRandom = object : ThreadLocal<SecureRandom>() {
        override fun initialValue(): SecureRandom = SecureRandom()
    }
    internal val secureRandom: SecureRandom
        get() = localSecureRandom.get()!!

    @Volatile
    private var cachedL1Key: ByteArray? = null

    @Volatile
    private var cachedL2Key: ByteArray? = null

    @Volatile
    private var cachedL2StrongBox: Boolean = false

    @Volatile
    private var cachedLegacyDekV2: ByteArray? = null

    @Volatile
    private var cachedPepperKey: SecretKey? = null

    @Volatile
    private var cachedLegacyV1Key: SecretKey? = null

    @Volatile
    private var legacyV1Missing: Boolean = false

    /** Returns the active 256-bit Layer 1 master key (copied into cache once per process). */
    internal fun getOrCreateLayer1Key(context: Context): ByteArray {
        cachedL1Key?.let { return it }
        val appContext = context.applicationContext
        return synchronized(l1Lock) {
            cachedL1Key?.let { return it }
            val prefs = vaultPrefs(appContext)
            val sealed = prefs.getString(PREF_SEALED_L1_KEY, null)
            if (!sealed.isNullOrBlank()) {
                val unwrapped = runCatching {
                    val l2Key = getOrCreateLayer2Key(appContext)
                    val bytes = unwrapWithLayer2(l2Key, sealed, l1SealAad(prefs.getString(PREF_L1_SOURCE, SOURCE_RANDOM_INIT) ?: SOURCE_RANDOM_INIT))
                    if (bytes.size == KEY_BYTES) bytes else null
                }.getOrNull()
                if (unwrapped != null) {
                    cachedL1Key = unwrapped
                    return unwrapped
                }
            }
            // No Layer 1 key yet: generate a unique per-install CSPRNG key until the user sets their first PIN.
            val freshKey = ByteArray(KEY_BYTES).also { secureRandom.nextBytes(it) }
            val l2Key = getOrCreateLayer2Key(appContext)
            val sealedBlob = wrapWithLayer2(l2Key, freshKey, l1SealAad(SOURCE_RANDOM_INIT))
            prefs.edit()
                .putString(PREF_L1_SOURCE, SOURCE_RANDOM_INIT)
                .putString(PREF_SEALED_L1_KEY, sealedBlob)
                .putInt(PREF_L1_KEY_GEN, prefs.getInt(PREF_L1_KEY_GEN, 0))
                .commit()
            cachedL1Key = freshKey
            freshKey
        }
    }

    /** Returns a defensive copy of the current Layer 1 key for decryption verification during rotation. */
    internal fun snapshotCurrentLayer1Key(context: Context): ByteArray =
        getOrCreateLayer1Key(context).copyOf()

    /** Returns the unique per-installation 256-bit Layer 2 master key wrapped by hardware KEK. */
    internal fun getOrCreateLayer2Key(context: Context): ByteArray {
        cachedL2Key?.let { return it }
        val appContext = context.applicationContext
        return synchronized(l2Lock) {
            cachedL2Key?.let { return it }
            val prefs = vaultPrefs(appContext)
            val existingWrapped = prefs.getString(PREF_WRAPPED_L2_KEY, null)
            if (!existingWrapped.isNullOrBlank()) {
                val tier = prefs.getString(PREF_L2_TIER, TIER_TEE) ?: TIER_TEE
                val unwrapped = runCatching {
                    val kek = resolveKekForTier(appContext, tier)
                        ?: throw IllegalStateException("KEK unavailable for tier=$tier")
                    val bytes = unwrapBytes(kek, existingWrapped, wrapL2Aad(tier))
                    require(bytes.size == KEY_BYTES) { "Unexpected L2 key size" }
                    cachedL2StrongBox = tier == TIER_STRONGBOX
                    bytes
                }.getOrNull()
                if (unwrapped != null) {
                    cachedL2Key = unwrapped
                    return unwrapped
                }
            }

            val freshL2 = ByteArray(KEY_BYTES).also { secureRandom.nextBytes(it) }
            val (wrapped, tier) = wrapWithBestAvailableKek(appContext, freshL2, ::wrapL2Aad)
            prefs.edit()
                .putString(PREF_L2_TIER, tier)
                .putString(PREF_WRAPPED_L2_KEY, Base64.encodeToString(wrapped, Base64.NO_WRAP))
                .commit()
            cachedL2StrongBox = tier == TIER_STRONGBOX
            cachedL2Key = freshL2
            freshL2
        }
    }

    /** Returns the legacy `v2:` 512-bit DEK strictly for reading/migrating older records. */
    internal fun getExistingLegacyV2Dek(context: Context): ByteArray? {
        cachedLegacyDekV2?.let { return it }
        val appContext = context.applicationContext
        return synchronized(legacyDekLock) {
            cachedLegacyDekV2?.let { return it }
            val prefs = vaultPrefs(appContext)
            val existingWrapped = prefs.getString(PREF_LEGACY_WRAPPED_DEK, null) ?: return null
            val tier = prefs.getString(PREF_LEGACY_KEK_TIER, TIER_TEE) ?: TIER_TEE
            val unwrapped = runCatching {
                val kek = resolveKekForTier(appContext, tier) ?: return@runCatching null
                val bytes = unwrapBytes(kek, existingWrapped, legacyWrapAad(tier))
                if (bytes.size == LEGACY_DEK_BYTES) bytes else null
            }.getOrNull()
            if (unwrapped != null) {
                cachedLegacyDekV2 = unwrapped
            }
            unwrapped
        }
    }

    /** Returns the legacy `v1:` KeyStore key strictly for reading/migrating older records. */
    internal fun getExistingLegacyV1Key(): SecretKey? {
        cachedLegacyV1Key?.let { return it }
        if (legacyV1Missing) return null
        return synchronized(legacyV1Lock) {
            cachedLegacyV1Key?.let { return it }
            if (legacyV1Missing) return null
            val existing = runCatching {
                val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
                keyStore.getKey(KEY_LEGACY_V1, null) as? SecretKey
            }.getOrNull()
            if (existing != null) {
                cachedLegacyV1Key = existing
            } else {
                legacyV1Missing = true
            }
            existing
        }
    }

    /**
     * Computes a non-exportable hardware-backed HMAC-SHA256 tag for PIN peppering
     * (with graceful fallback to TEE-wrapped or OTA-stable device-salted key on broken HALs).
     */
    fun hardwareHmacSha256(context: Context, input: ByteArray): ByteArray {
        val appContext = context.applicationContext
        val key = try {
            getOrCreatePepperKey(appContext)
        } catch (_: Throwable) {
            getOrCreateSoftwareKek(appContext)
        }
        return try {
            Mac.getInstance(HMAC_SHA256).apply { init(key) }.doFinal(input)
        } catch (_: Throwable) {
            val fallbackKey = getOrCreateSoftwareKek(appContext)
            Mac.getInstance(HMAC_SHA256).apply { init(fallbackKey) }.doFinal(input)
        }
    }

    /**
     * Prepares a fresh Layer 1 key derived from the user's 6-digit [newPin] using
     * `PBKDF2WithHmacSHA512` (210,000 iterations, fresh 256-bit salt) + unique device pepper
     * + `HKDF-SHA512` domain separation.
     *
     * Does NOT overwrite the active key until [commitPinRotation] is called after all records
     * and preferences are atomically re-encrypted.
     */
    fun beginPinRotation(context: Context, newPin: String): PendingPinRotation {
        val appContext = context.applicationContext
        val oldSnapshot = runCatching { snapshotCurrentLayer1Key(appContext) }.getOrNull()
        val prefs = vaultPrefs(appContext)
        val prevGen = prefs.getInt(PREF_L1_KEY_GEN, 0)
        val newSaltB64 = PinHasher.generateSalt()
        val newSaltBytes = Base64.decode(newSaltB64, Base64.NO_WRAP)
        val alg = PinHasher.preferredAlgorithm()
        var stretched: ByteArray? = null
        return try {
            stretched = PinHasher.derivePepperedTag(
                context = appContext,
                pin = newPin,
                saltBytes = newSaltBytes,
                algorithm = alg,
                iterations = PinHasher.ITERATIONS
            )
            // Domain-separate encryption key from verifier hash using HKDF-SHA512.
            val prk = CryptoManager.hkdfExtract(newSaltBytes, stretched)
            val derivedEncKey = try {
                CryptoManager.hkdfExpand(prk, "hangji-pin-enc-key-v3".toByteArray(Charsets.UTF_8), KEY_BYTES)
            } finally {
                prk.fill(0)
            }
            PendingPinRotation(
                oldKeySnapshot = oldSnapshot,
                newKey = derivedEncKey,
                newEncSaltB64 = newSaltB64,
                previousGeneration = prevGen
            )
        } finally {
            newSaltBytes.fill(0)
            stretched?.fill(0)
        }
    }

    /**
     * Atomically promotes [rotation]'s new PIN-derived key to active Layer 1 key, seals it under
     * the unique Layer 2 key, increments `keyGeneration`, and zero-wipes the retired old key.
     */
    fun commitPinRotation(context: Context, rotation: PendingPinRotation) {
        val appContext = context.applicationContext
        synchronized(l1Lock) {
            val l2Key = getOrCreateLayer2Key(appContext)
            val nextKeyCopy = rotation.newKey.copyOf()
            val sealedBlob = wrapWithLayer2(l2Key, nextKeyCopy, l1SealAad(SOURCE_PIN))
            val prefs = vaultPrefs(appContext)
            val nextGen = rotation.previousGeneration + 1
            val saved = prefs.edit()
                .putString(PREF_L1_SOURCE, SOURCE_PIN)
                .putString(PREF_L1_ENC_SALT, rotation.newEncSaltB64)
                .putString(PREF_SEALED_L1_KEY, sealedBlob)
                .putInt(PREF_L1_KEY_GEN, nextGen)
                .commit()
            if (!saved) {
                nextKeyCopy.fill(0)
                throw IllegalStateException("Failed to persist rotated Layer 1 key")
            }
            val oldInMemory = cachedL1Key
            cachedL1Key = nextKeyCopy
            oldInMemory?.fill(0)
            rotation.wipeAll()
        }
    }

    fun abortPinRotation(rotation: PendingPinRotation) {
        rotation.wipeNew()
        rotation.oldKeySnapshot?.fill(0)
    }

    /**
     * Returns the live cryptographic profile active on this device.
     * Call from a background dispatcher so initial KeyStore inspection never blocks rendering.
     */
    fun securityProfile(context: Context): CryptoSecurityProfile {
        val appContext = context.applicationContext
        val prefs = vaultPrefs(appContext)
        val strongBox = try {
            when (prefs.getString(PREF_L2_TIER, null)) {
                TIER_STRONGBOX -> true
                TIER_TEE, TIER_SW -> false
                else -> {
                    getOrCreateLayer2Key(appContext)
                    cachedL2StrongBox
                }
            }
        } catch (_: Throwable) {
            hasStrongBoxFeature(appContext)
        }
        val chaCha = CryptoManager.isChaChaPolySupported()
        val kdfAlg = PinHasher.preferredAlgorithm()
        val isPinDerived = prefs.getString(PREF_L1_SOURCE, null) == SOURCE_PIN
        val keyGen = prefs.getInt(PREF_L1_KEY_GEN, 0)
        val pepperTier = prefs.getString(PREF_PEPPER_TIER, null)
        return CryptoSecurityProfile(
            isStrongBoxBacked = strongBox,
            usesChaCha20 = chaCha,
            isPinKeyDerived = isPinDerived,
            isDualEncrypted = true,
            pinKdfAlgorithm = kdfAlg,
            pinIterations = PinHasher.ITERATIONS,
            isHardwarePeppered = pepperTier != TIER_SW,
            keyGeneration = keyGen
        )
    }

    private fun wrapWithLayer2(l2Key: ByteArray, secretBytes: ByteArray, aad: ByteArray): String {
        val iv = ByteArray(IV_BYTES).also { secureRandom.nextBytes(it) }
        val cipher = Cipher.getInstance(AES_GCM)
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(l2Key, "AES"), GCMParameterSpec(GCM_TAG_BITS, iv))
        cipher.updateAAD(aad)
        val ct = cipher.doFinal(secretBytes)
        val out = ByteArray(iv.size + ct.size)
        System.arraycopy(iv, 0, out, 0, iv.size)
        System.arraycopy(ct, 0, out, iv.size, ct.size)
        return Base64.encodeToString(out, Base64.NO_WRAP)
    }

    private fun unwrapWithLayer2(l2Key: ByteArray, encoded: String, aad: ByteArray): ByteArray {
        val raw = Base64.decode(encoded, Base64.NO_WRAP)
        require(raw.size >= IV_BYTES + TAG_BYTES) { "Sealed key blob too short" }
        val cipher = Cipher.getInstance(AES_GCM)
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(l2Key, "AES"), GCMParameterSpec(GCM_TAG_BITS, raw, 0, IV_BYTES))
        cipher.updateAAD(aad)
        return cipher.doFinal(raw, IV_BYTES, raw.size - IV_BYTES)
    }

    private fun wrapWithBestAvailableKek(
        appContext: Context,
        payload: ByteArray,
        aadBuilder: (String) -> ByteArray
    ): Pair<ByteArray, String> {
        val prefs = vaultPrefs(appContext)
        if (hasStrongBoxFeature(appContext)) {
            val sb = runCatching {
                val sbKek = getOrGenerateKek(KEY_KEK_V2_SB, strongBox = true)
                wrapBytes(sbKek, payload, aadBuilder(TIER_STRONGBOX)) to TIER_STRONGBOX
            }.getOrNull()
            if (sb != null) return sb
            deleteKeyQuietly(KEY_KEK_V2_SB)
        }
        val tee = runCatching {
            val teeKek = getOrGenerateKek(KEY_KEK_V2_TEE, strongBox = false)
            wrapBytes(teeKek, payload, aadBuilder(TIER_TEE)) to TIER_TEE
        }.getOrNull()
        if (tee != null) return tee

        if (prefs.getString(PREF_PEPPER_TIER, null) != TIER_TEE_WRAPPED &&
            prefs.getString(PREF_LEGACY_KEK_TIER, null) != TIER_TEE
        ) {
            deleteKeyQuietly(KEY_KEK_V2_TEE)
        }
        val teeRetry = runCatching {
            val teeKek = getOrGenerateKek(KEY_KEK_V2_TEE, strongBox = false)
            wrapBytes(teeKek, payload, aadBuilder(TIER_TEE)) to TIER_TEE
        }.getOrNull()
        if (teeRetry != null) return teeRetry

        val swKek = getOrCreateSoftwareKek(appContext)
        return wrapBytes(swKek, payload, aadBuilder(TIER_SW)) to TIER_SW
    }

    private fun resolveKekForTier(appContext: Context, tier: String): SecretKey? = when (tier) {
        TIER_STRONGBOX -> loadKeyWithRetry(KEY_KEK_V2_SB)
        TIER_TEE -> loadKeyWithRetry(KEY_KEK_V2_TEE)
        TIER_SW -> getOrCreateSoftwareKek(appContext)
        else -> loadKeyWithRetry(KEY_KEK_V2_TEE) ?: getOrCreateSoftwareKek(appContext)
    }

    private fun wrapBytes(kek: SecretKey, data: ByteArray, aad: ByteArray): ByteArray {
        val cipher = Cipher.getInstance(AES_GCM)
        cipher.init(Cipher.ENCRYPT_MODE, kek)
        cipher.updateAAD(aad)
        val iv = cipher.iv
        require(iv.size == IV_BYTES) { "Unexpected wrap IV length" }
        val ct = cipher.doFinal(data)
        return ByteArray(iv.size + ct.size).apply {
            System.arraycopy(iv, 0, this, 0, iv.size)
            System.arraycopy(ct, 0, this, iv.size, ct.size)
        }
    }

    private fun unwrapBytes(kek: SecretKey, encoded: String, aad: ByteArray): ByteArray {
        val raw = Base64.decode(encoded, Base64.NO_WRAP)
        require(raw.size >= IV_BYTES + TAG_BYTES) { "Wrapped payload too short" }
        val cipher = Cipher.getInstance(AES_GCM)
        cipher.init(Cipher.DECRYPT_MODE, kek, GCMParameterSpec(GCM_TAG_BITS, raw, 0, IV_BYTES))
        cipher.updateAAD(aad)
        return cipher.doFinal(raw, IV_BYTES, raw.size - IV_BYTES)
    }

    private fun getOrCreateSoftwareKek(appContext: Context): SecretKey {
        val prefs = vaultPrefs(appContext)
        var salt = prefs.getString(PREF_SW_SALT, null)?.let {
            runCatching { Base64.decode(it, Base64.NO_WRAP) }.getOrNull()
        }
        if (salt == null || salt.size < SALT_BYTES) {
            salt = ByteArray(SALT_BYTES).also { secureRandom.nextBytes(it) }
            prefs.edit().putString(PREF_SW_SALT, Base64.encodeToString(salt, Base64.NO_WRAP)).commit()
        }
        val deviceSeed = "${Build.DEVICE}|${Build.MODEL}|${appContext.packageName}".toByteArray(Charsets.UTF_8)
        val derived = CryptoManager.hkdfExtract(salt, deviceSeed)
        val keyBytes = try {
            CryptoManager.hkdfExpand(derived, "flightlog-sw-kek".toByteArray(Charsets.UTF_8), KEY_BYTES)
        } finally {
            derived.fill(0)
            deviceSeed.fill(0)
        }
        return SecretKeySpec(keyBytes, "AES")
    }

    private fun getOrCreatePepperKey(appContext: Context): SecretKey {
        cachedPepperKey?.let { return it }
        return synchronized(pepperLock) {
            cachedPepperKey?.let { return it }
            val prefs = vaultPrefs(appContext)
            val savedTier = prefs.getString(PREF_PEPPER_TIER, null)
            if (savedTier == TIER_TEE_WRAPPED || savedTier == TIER_SW) {
                val encoded = prefs.getString(PREF_WRAPPED_PEPPER, null)
                if (!encoded.isNullOrBlank()) {
                    val unwrapped = runCatching {
                        val kek = if (savedTier == TIER_SW) {
                            getOrCreateSoftwareKek(appContext)
                        } else {
                            loadKeyWithRetry(KEY_KEK_V2_TEE) ?: getOrCreateSoftwareKek(appContext)
                        }
                        val pepperBytes = unwrapBytes(kek, encoded, pepperWrapAad(savedTier))
                        if (pepperBytes.size == PEPPER_BYTES) {
                            SecretKeySpec(pepperBytes, HMAC_SHA256).also { cachedPepperKey = it }
                        } else null
                    }.getOrNull()
                    if (unwrapped != null) return unwrapped
                }
            }
            if (savedTier != null && savedTier != TIER_TEE_WRAPPED && savedTier != TIER_SW) {
                val alias = if (savedTier == TIER_STRONGBOX) KEY_PEPPER_V2_SB else KEY_PEPPER_V2_TEE
                val existing = runCatching { loadKeyWithRetry(alias) }.getOrNull()
                if (existing != null) {
                    cachedPepperKey = existing
                    return existing
                }
            }

            var tier = TIER_TEE
            var key: SecretKey? = null
            if (hasStrongBoxFeature(appContext)) {
                key = runCatching {
                    val candidate = getOrGenerateHmacKey(KEY_PEPPER_V2_SB, strongBox = true)
                    Mac.getInstance(HMAC_SHA256).apply { init(candidate) }.doFinal(byteArrayOf(0x42))
                    tier = TIER_STRONGBOX
                    candidate
                }.getOrNull()
                if (key == null) deleteKeyQuietly(KEY_PEPPER_V2_SB)
            }
            if (key == null) {
                key = tryGenerateAndProbeTeeHmac()
                if (key == null) {
                    deleteKeyQuietly(KEY_PEPPER_V2_TEE)
                    key = tryGenerateAndProbeTeeHmac()
                }
                if (key != null) tier = TIER_TEE
            }
            if (key != null) {
                prefs.edit().putString(PREF_PEPPER_TIER, tier).commit()
                cachedPepperKey = key
                return key
            }

            val freshPepper = ByteArray(PEPPER_BYTES).also { secureRandom.nextBytes(it) }
            val (kek, actualTier) = runCatching {
                (loadKeyWithRetry(KEY_KEK_V2_TEE) ?: getOrGenerateKek(KEY_KEK_V2_TEE, strongBox = false)) to TIER_TEE_WRAPPED
            }.getOrElse {
                getOrCreateSoftwareKek(appContext) to TIER_SW
            }
            val wrapped = wrapBytes(kek, freshPepper, pepperWrapAad(actualTier))
            prefs.edit()
                .putString(PREF_PEPPER_TIER, actualTier)
                .putString(PREF_WRAPPED_PEPPER, Base64.encodeToString(wrapped, Base64.NO_WRAP))
                .commit()
            SecretKeySpec(freshPepper, HMAC_SHA256).also { cachedPepperKey = it }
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

    private fun tryGenerateAndProbeTeeHmac(): SecretKey? = runCatching {
        val candidate = getOrGenerateHmacKey(KEY_PEPPER_V2_TEE, strongBox = false)
        Mac.getInstance(HMAC_SHA256).apply { init(candidate) }.doFinal(byteArrayOf(0x42))
        candidate
    }.getOrNull()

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

    private fun loadKeyWithRetry(alias: String): SecretKey? {
        repeat(2) { attempt ->
            try {
                val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
                val key = keyStore.getKey(alias, null) as? SecretKey
                if (key != null || attempt == 1) return key
            } catch (_: Throwable) {
                if (attempt == 1) return null
            }
        }
        return null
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

    private fun wrapL2Aad(tier: String): ByteArray =
        "hangji-l2-wrap-v3|$tier".toByteArray(Charsets.UTF_8)

    private fun l1SealAad(source: String): ByteArray =
        "hangji-l1-seal-v3|$source".toByteArray(Charsets.UTF_8)

    private fun legacyWrapAad(tier: String): ByteArray =
        "flightlog-dek-wrap-v2|$tier".toByteArray(Charsets.UTF_8)

    private fun pepperWrapAad(tier: String): ByteArray =
        "flightlog-pepper-wrap-v2|$tier".toByteArray(Charsets.UTF_8)

    private fun vaultPrefs(appContext: Context): SharedPreferences =
        appContext.getSharedPreferences(VAULT_PREFS, Context.MODE_PRIVATE)
}
