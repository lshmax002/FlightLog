package com.example.data

import android.content.Context
import android.os.Build
import android.util.Base64
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Two-layer, zero-universal-key authenticated encryption engine (100% offline).
 *
 * Wire format (`v3:`):
 * ```
 * v3:<base64-no-wrap(
 *   [VERSION = 3 (1B)]
 *   [SUITE (1B): 1 = ChaCha20-Poly1305 inner + AES-256-GCM outer (API 28+),
 *                2 = AES-256-GCM inner + AES-256-GCM outer (API 24-27 fallback)]
 *   [salt2 (32B)]  // HKDF-SHA512 salt for Layer 2 per-record subkey
 *   [iv2 (12B)]    // 96-bit CSPRNG IV for Layer 2 AES-256-GCM
 *   [AES-256-GCM(K_l2_subkey, iv2, AAD_L2, innerBlob)]
 * )>
 * ```
 * where `innerBlob` is:
 * ```
 *   [salt1 (32B)]  // HKDF-SHA512 salt for Layer 1 per-record subkey
 *   [nonce1 (12B)] // 96-bit CSPRNG nonce for Layer 1 ChaCha20-Poly1305 (or AES-256-GCM)
 *   [L1_AEAD(K_l1_subkey, nonce1, AAD_L1, paddedPlaintext)]
 * ```
 *
 * Key separation:
 * - **Layer 1 (`K_l1_master`)**: stretched from the user's 6-digit PIN (`PBKDF2WithHmacSHA512`
 *   210,000 iterations + hardware pepper + `HKDF-SHA512`) via [CryptoKeyVault]. Remains active
 *   even when PIN lock is disabled, and is atomically rotated & zero-wiped when PIN changes.
 * - **Layer 2 (`K_l2_master`)**: unique per-installation 256-bit CSPRNG key wrapped by
 *   AndroidKeyStore StrongBox -> TEE -> OTA-stable software KEK. Every record, preference blob,
 *   widget snapshot, and sealed Layer 1 key blob is double-encrypted under Layer 2.
 *
 * Performance:
 * - Key stretching runs ONLY on PIN set/change/verify.
 * - Per-record decryption performs 1 Base64 decode, 2 HKDF-SHA512 derivations, 1 AES-256-GCM
 *   decrypt, and 1 ChaCha20-Poly1305 decrypt (~0.04 ms/record on modern ARM devices).
 * - Legacy `v2:` and `v1:` payloads remain transparently readable for one-way upgrade to `v3:`.
 */
object CryptoManager {
    private const val AES_GCM = "AES/GCM/NoPadding"
    private const val CHACHA_POLY = "ChaCha20/Poly1305/NoPadding"
    private const val HMAC_SHA512 = "HmacSHA512"

    private const val PREFIX_V1 = "v1:"
    private const val PREFIX_V2 = "v2:"
    private const val PREFIX_V3 = "v3:"

    private const val VERSION_V2: Byte = 2
    private const val VERSION_V3: Byte = 3

    private const val SUITE_CHACHA_AES: Byte = 1
    private const val SUITE_DUAL_AES: Byte = 2

    private const val SALT_BYTES = 32
    private const val IV_BYTES = 12
    private const val SUBKEY_BYTES = 32
    private const val GCM_TAG_BITS = 128
    private const val TAG_BYTES = 16
    private const val PADDING_BUCKET_BYTES = 256

    private const val V2_HEADER_BYTES = 1 + 1 + SALT_BYTES + IV_BYTES + IV_BYTES
    private const val V3_OUTER_HEADER_BYTES = 1 + 1 + SALT_BYTES + IV_BYTES
    private const val V3_INNER_HEADER_BYTES = SALT_BYTES + IV_BYTES

    @Volatile
    private var cachedChaChaSupported: Boolean? = null

    private val localAesGcmCipher = object : ThreadLocal<Cipher>() {
        override fun initialValue(): Cipher = Cipher.getInstance(AES_GCM)
    }
    private val localChaChaCipher = object : ThreadLocal<Cipher>() {
        override fun initialValue(): Cipher = Cipher.getInstance(CHACHA_POLY)
    }
    private val localHmacSha512 = object : ThreadLocal<Mac>() {
        override fun initialValue(): Mac = Mac.getInstance(HMAC_SHA512)
    }

    private inline fun <T> withAesGcmCipher(block: (Cipher) -> T): T {
        val cipher = localAesGcmCipher.get()!!
        return try {
            block(cipher)
        } catch (t: Throwable) {
            localAesGcmCipher.remove()
            throw t
        }
    }

    private inline fun <T> withChaChaCipher(block: (Cipher) -> T): T {
        val cipher = localChaChaCipher.get()!!
        return try {
            block(cipher)
        } catch (t: Throwable) {
            localChaChaCipher.remove()
            throw t
        }
    }

    private inline fun <T> withHmacSha512(block: (Mac) -> T): T {
        val mac = localHmacSha512.get()!!
        return try {
            block(mac)
        } catch (t: Throwable) {
            localHmacSha512.remove()
            throw t
        }
    }

    private val defaultAadL1ChaCha = "hangji-aad-l1-v3|$SUITE_CHACHA_AES|".toByteArray(Charsets.UTF_8)
    private val defaultAadL2ChaCha = "hangji-aad-l2-v3|$SUITE_CHACHA_AES|".toByteArray(Charsets.UTF_8)
    private val defaultInfoL1ChaCha = "hangji-hkdf-l1-v3|$SUITE_CHACHA_AES|".toByteArray(Charsets.UTF_8)
    private val defaultInfoL2ChaCha = "hangji-hkdf-l2-v3|$SUITE_CHACHA_AES|".toByteArray(Charsets.UTF_8)
    private val defaultAadL1Aes = "hangji-aad-l1-v3|$SUITE_DUAL_AES|".toByteArray(Charsets.UTF_8)
    private val defaultAadL2Aes = "hangji-aad-l2-v3|$SUITE_DUAL_AES|".toByteArray(Charsets.UTF_8)
    private val defaultInfoL1Aes = "hangji-hkdf-l1-v3|$SUITE_DUAL_AES|".toByteArray(Charsets.UTF_8)
    private val defaultInfoL2Aes = "hangji-hkdf-l2-v3|$SUITE_DUAL_AES|".toByteArray(Charsets.UTF_8)

    /** True if [encoded] uses an older cipher format (`v1:` or `v2:`) that should be upgraded to `v3:`. */
    fun needsUpgrade(encoded: String): Boolean = !encoded.startsWith(PREFIX_V3)

    fun isV3(encoded: String): Boolean = encoded.startsWith(PREFIX_V3)

    fun encrypt(context: Context, plainText: String, aadContext: String = ""): String {
        val appContext = context.applicationContext
        val l1Key = CryptoKeyVault.getOrCreateLayer1Key(appContext)
        return encryptWithKey(appContext, l1Key, plainText, aadContext)
    }

    /**
     * Encrypts [plainText] into a `v3:` two-layer envelope using an explicit Layer 1 key
     * (used during atomic PIN key rotation before the new key is committed).
     */
    fun encryptWithKey(
        context: Context,
        layer1MasterKey: ByteArray,
        plainText: String,
        aadContext: String = ""
    ): String {
        val appContext = context.applicationContext
        val l2Key = CryptoKeyVault.getOrCreateLayer2Key(appContext)
        val suite = if (isChaChaPolySupported()) SUITE_CHACHA_AES else SUITE_DUAL_AES
        val rng = CryptoKeyVault.secureRandom

        val salt1 = ByteArray(SALT_BYTES).also { rng.nextBytes(it) }
        val nonce1 = ByteArray(IV_BYTES).also { rng.nextBytes(it) }
        val salt2 = ByteArray(SALT_BYTES).also { rng.nextBytes(it) }
        val iv2 = ByteArray(IV_BYTES).also { rng.nextBytes(it) }

        val aadL1 = buildV3Aad(layer = 1, suite = suite, aadContext = aadContext)
        val infoL1 = buildV3HkdfInfo(layer = 1, suite = suite, aadContext = aadContext)
        val aadL2 = buildV3Aad(layer = 2, suite = suite, aadContext = aadContext)
        val infoL2 = buildV3HkdfInfo(layer = 2, suite = suite, aadContext = aadContext)

        val plainBytes = plainText.toByteArray(Charsets.UTF_8)
        val padded = padPlaintext(plainBytes)

        var prk1: ByteArray? = null
        var k1: ByteArray? = null
        var prk2: ByteArray? = null
        var k2: ByteArray? = null
        var l1Ciphertext: ByteArray? = null
        var innerBlob: ByteArray? = null
        return try {
            // Layer 1: single ultra-strong fast AEAD (ChaCha20-Poly1305 on API 28+) with PIN-derived subkey.
            prk1 = hkdfExtract(salt1, layer1MasterKey)
            k1 = hkdfExpand(prk1, infoL1, SUBKEY_BYTES)
            l1Ciphertext = encryptLayer1(suite, k1, nonce1, aadL1, padded)

            innerBlob = ByteArray(V3_INNER_HEADER_BYTES + l1Ciphertext.size)
            System.arraycopy(salt1, 0, innerBlob, 0, SALT_BYTES)
            System.arraycopy(nonce1, 0, innerBlob, SALT_BYTES, IV_BYTES)
            System.arraycopy(l1Ciphertext, 0, innerBlob, V3_INNER_HEADER_BYTES, l1Ciphertext.size)

            // Layer 2: AES-256-GCM second encryption layer with unique per-install subkey.
            prk2 = hkdfExtract(salt2, l2Key)
            k2 = hkdfExpand(prk2, infoL2, SUBKEY_BYTES)
            val l2Ciphertext = encryptAesGcm(k2, iv2, aadL2, innerBlob)

            val output = ByteArray(V3_OUTER_HEADER_BYTES + l2Ciphertext.size)
            output[0] = VERSION_V3
            output[1] = suite
            var offset = 2
            System.arraycopy(salt2, 0, output, offset, SALT_BYTES)
            offset += SALT_BYTES
            System.arraycopy(iv2, 0, output, offset, IV_BYTES)
            offset += IV_BYTES
            System.arraycopy(l2Ciphertext, 0, output, offset, l2Ciphertext.size)

            PREFIX_V3 + Base64.encodeToString(output, Base64.NO_WRAP)
        } finally {
            plainBytes.fill(0)
            padded.fill(0)
            prk1?.fill(0)
            k1?.fill(0)
            prk2?.fill(0)
            k2?.fill(0)
            l1Ciphertext?.fill(0)
            innerBlob?.fill(0)
        }
    }

    fun decrypt(context: Context, encoded: String, aadContext: String = ""): String? {
        val appContext = context.applicationContext
        return when {
            encoded.startsWith(PREFIX_V3) -> {
                val l1Key = CryptoKeyVault.getOrCreateLayer1Key(appContext)
                decryptV3(appContext, l1Key, encoded, aadContext)
            }
            encoded.startsWith(PREFIX_V2) -> decryptV2Legacy(appContext, encoded, aadContext)
            encoded.startsWith(PREFIX_V1) -> decryptV1Legacy(encoded)
            else -> null
        }
    }

    /**
     * Decrypts [encoded] using an explicit Layer 1 key snapshot (for atomic PIN rotation).
     * Transparently handles legacy `v2:` and `v1:` payloads during migration/rotation.
     */
    fun decryptWithKey(
        context: Context,
        layer1MasterKey: ByteArray?,
        encoded: String,
        aadContext: String = ""
    ): String? {
        val appContext = context.applicationContext
        return when {
            encoded.startsWith(PREFIX_V3) -> {
                val key = layer1MasterKey ?: return null
                decryptV3(appContext, key, encoded, aadContext)
            }
            encoded.startsWith(PREFIX_V2) -> decryptV2Legacy(appContext, encoded, aadContext)
            encoded.startsWith(PREFIX_V1) -> decryptV1Legacy(encoded)
            else -> null
        }
    }

    fun hardwareHmacSha256(context: Context, input: ByteArray): ByteArray =
        CryptoKeyVault.hardwareHmacSha256(context, input)

    fun securityProfile(context: Context): CryptoSecurityProfile =
        CryptoKeyVault.securityProfile(context)

    private fun decryptV3(
        appContext: Context,
        layer1MasterKey: ByteArray,
        encoded: String,
        aadContext: String
    ): String? {
        val raw = try {
            Base64.decode(encoded.removePrefix(PREFIX_V3), Base64.NO_WRAP)
        } catch (_: Exception) {
            return null
        }
        val minSize = V3_OUTER_HEADER_BYTES + TAG_BYTES + V3_INNER_HEADER_BYTES + TAG_BYTES + 4
        if (raw.size < minSize) return null
        if (raw[0] != VERSION_V3) return null
        val suite = raw[1]
        if (suite != SUITE_CHACHA_AES && suite != SUITE_DUAL_AES) return null

        val salt2 = raw.copyOfRange(2, 2 + SALT_BYTES)
        val iv2 = raw.copyOfRange(2 + SALT_BYTES, V3_OUTER_HEADER_BYTES)

        val aadL1 = buildV3Aad(layer = 1, suite = suite, aadContext = aadContext)
        val infoL1 = buildV3HkdfInfo(layer = 1, suite = suite, aadContext = aadContext)
        val aadL2 = buildV3Aad(layer = 2, suite = suite, aadContext = aadContext)
        val infoL2 = buildV3HkdfInfo(layer = 2, suite = suite, aadContext = aadContext)

        var prk2: ByteArray? = null
        var k2: ByteArray? = null
        var innerBlob: ByteArray? = null
        var prk1: ByteArray? = null
        var k1: ByteArray? = null
        var padded: ByteArray? = null
        var plainBytes: ByteArray? = null
        return try {
            // Unwrap Layer 2 first using the unique per-install master key.
            val l2Key = CryptoKeyVault.getOrCreateLayer2Key(appContext)
            prk2 = hkdfExtract(salt2, l2Key)
            k2 = hkdfExpand(prk2, infoL2, SUBKEY_BYTES)
            innerBlob = decryptAesGcm(k2, iv2, aadL2, raw, V3_OUTER_HEADER_BYTES, raw.size - V3_OUTER_HEADER_BYTES)

            if (innerBlob.size < V3_INNER_HEADER_BYTES + TAG_BYTES + 4) return null
            val salt1 = innerBlob.copyOfRange(0, SALT_BYTES)
            val nonce1 = innerBlob.copyOfRange(SALT_BYTES, V3_INNER_HEADER_BYTES)
            val l1Len = innerBlob.size - V3_INNER_HEADER_BYTES

            // Unwrap Layer 1 using the user's PIN-derived master key.
            prk1 = hkdfExtract(salt1, layer1MasterKey)
            k1 = hkdfExpand(prk1, infoL1, SUBKEY_BYTES)
            padded = decryptLayer1(suite, k1, nonce1, aadL1, innerBlob, V3_INNER_HEADER_BYTES, l1Len)

            plainBytes = unpadPlaintext(padded) ?: return null
            String(plainBytes, Charsets.UTF_8)
        } catch (_: Exception) {
            null
        } finally {
            prk2?.fill(0)
            k2?.fill(0)
            innerBlob?.fill(0)
            prk1?.fill(0)
            k1?.fill(0)
            padded?.fill(0)
            plainBytes?.fill(0)
        }
    }

    private fun decryptV2Legacy(appContext: Context, encoded: String, aadContext: String): String? {
        val masterDek = CryptoKeyVault.getExistingLegacyV2Dek(appContext) ?: return null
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
        val aad = "flightlog-aad-v2|$suite|$aadContext".toByteArray(Charsets.UTF_8)
        val info = "flightlog-hkdf-v2|$suite|$aadContext".toByteArray(Charsets.UTF_8)

        var prk: ByteArray? = null
        var okm: ByteArray? = null
        var kInner: ByteArray? = null
        var kOuter: ByteArray? = null
        var innerCiphertext: ByteArray? = null
        var padded: ByteArray? = null
        var plainBytes: ByteArray? = null
        return try {
            prk = hkdfExtract(salt, masterDek)
            okm = hkdfExpand(prk, info, SUBKEY_BYTES * 2)
            kInner = okm.copyOfRange(0, SUBKEY_BYTES)
            kOuter = okm.copyOfRange(SUBKEY_BYTES, SUBKEY_BYTES * 2)

            innerCiphertext = decryptAesGcm(kOuter, ivOuter, aad, raw, V2_HEADER_BYTES, raw.size - V2_HEADER_BYTES)
            padded = decryptLayer1(suite, kInner, ivInner, aad, innerCiphertext, 0, innerCiphertext.size)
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

    private fun decryptV1Legacy(encoded: String): String? {
        val key = CryptoKeyVault.getExistingLegacyV1Key() ?: return null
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

    internal fun isChaChaPolySupported(): Boolean {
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

    private fun encryptLayer1(
        suite: Byte,
        key: ByteArray,
        nonce: ByteArray,
        aad: ByteArray,
        plain: ByteArray
    ): ByteArray = when (suite) {
        SUITE_CHACHA_AES -> withChaChaCipher { cipher ->
            cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "ChaCha20"), IvParameterSpec(nonce))
            cipher.updateAAD(aad)
            cipher.doFinal(plain)
        }
        else -> encryptAesGcm(key, nonce, aad, plain)
    }

    private fun decryptLayer1(
        suite: Byte,
        key: ByteArray,
        nonce: ByteArray,
        aad: ByteArray,
        input: ByteArray,
        offset: Int,
        length: Int
    ): ByteArray = when (suite) {
        SUITE_CHACHA_AES -> withChaChaCipher { cipher ->
            cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "ChaCha20"), IvParameterSpec(nonce))
            cipher.updateAAD(aad)
            cipher.doFinal(input, offset, length)
        }
        else -> decryptAesGcm(key, nonce, aad, input, offset, length)
    }

    private fun encryptAesGcm(
        key: ByteArray,
        iv: ByteArray,
        aad: ByteArray,
        plain: ByteArray
    ): ByteArray = withAesGcmCipher { cipher ->
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(GCM_TAG_BITS, iv))
        cipher.updateAAD(aad)
        cipher.doFinal(plain)
    }

    private fun decryptAesGcm(
        key: ByteArray,
        iv: ByteArray,
        aad: ByteArray,
        input: ByteArray,
        offset: Int,
        length: Int
    ): ByteArray = withAesGcmCipher { cipher ->
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(GCM_TAG_BITS, iv))
        cipher.updateAAD(aad)
        cipher.doFinal(input, offset, length)
    }

    internal fun hkdfExtract(salt: ByteArray, ikm: ByteArray): ByteArray = withHmacSha512 { mac ->
        mac.init(SecretKeySpec(salt, HMAC_SHA512))
        mac.doFinal(ikm)
    }

    internal fun hkdfExpand(prk: ByteArray, info: ByteArray, length: Int): ByteArray = withHmacSha512 { mac ->
        val hashLen = 64
        val blocks = (length + hashLen - 1) / hashLen
        require(blocks in 1..255) { "Invalid HKDF length" }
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
        okm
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
            CryptoKeyVault.secureRandom.nextBytes(randomPad)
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

    private fun buildV3Aad(layer: Int, suite: Byte, aadContext: String): ByteArray {
        if (aadContext.isEmpty()) {
            return when {
                layer == 1 && suite == SUITE_CHACHA_AES -> defaultAadL1ChaCha
                layer == 2 && suite == SUITE_CHACHA_AES -> defaultAadL2ChaCha
                layer == 1 -> defaultAadL1Aes
                else -> defaultAadL2Aes
            }
        }
        return "hangji-aad-l$layer-v3|$suite|$aadContext".toByteArray(Charsets.UTF_8)
    }

    private fun buildV3HkdfInfo(layer: Int, suite: Byte, aadContext: String): ByteArray {
        if (aadContext.isEmpty()) {
            return when {
                layer == 1 && suite == SUITE_CHACHA_AES -> defaultInfoL1ChaCha
                layer == 2 && suite == SUITE_CHACHA_AES -> defaultInfoL2ChaCha
                layer == 1 -> defaultInfoL1Aes
                else -> defaultInfoL2Aes
            }
        }
        return "hangji-hkdf-l$layer-v3|$suite|$aadContext".toByteArray(Charsets.UTF_8)
    }
}
