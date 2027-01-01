package com.example.data

import android.content.Context
import android.util.Base64
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.AppLanguage
import com.example.model.DurationReferenceGroup
import com.example.model.EntryConstraints
import com.example.model.ThemeMode
import com.example.model.UserGender
import com.example.model.UserPreferences
import com.example.util.AppLocaleHelper
import com.example.widget.FlightWidgetUpdater
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject

private val Context.flightLogDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "flight_log_prefs"
)

/**
 * Memory-hard/key-stretched PIN verifier (`v3`).
 * Uses PBKDF2-HMAC-SHA512 (210,000 iterations, 256-bit salt, 512-bit derived key;
 * automatic fallback to PBKDF2-HMAC-SHA256 / SHA1 on API 24-25) combined with a
 * non-exportable AndroidKeyStore HMAC-SHA256 hardware pepper.
 * Legacy `v2` single-round SHA-256 hashes remain verifiable for transparent upgrade.
 */
object PinHasher {
    private const val SALT_BYTES = 32
    const val ITERATIONS = 210_000
    private const val MIN_ITERATIONS = 10_000
    private const val MAX_ITERATIONS = 2_000_000
    private const val DK_BITS = 512
    private const val V3_PREFIX = "v3$"

    private val CANDIDATE_ALGORITHMS = listOf(
        "PBKDF2WithHmacSHA512",
        "PBKDF2WithHmacSHA256",
        "PBKDF2WithHmacSHA1"
    )
    private val ALLOWED_ALGORITHMS = CANDIDATE_ALGORITHMS.toSet()
    private val secureRandom = SecureRandom()

    @Volatile
    private var cachedAlgorithm: String? = null

    fun preferredAlgorithm(): String {
        cachedAlgorithm?.let { return it }
        val resolved = CANDIDATE_ALGORITHMS.firstOrNull { alg ->
            runCatching { SecretKeyFactory.getInstance(alg) }.isSuccess
        } ?: "PBKDF2WithHmacSHA1"
        cachedAlgorithm = resolved
        return resolved
    }

    fun generateSalt(): String {
        val bytes = ByteArray(SALT_BYTES)
        secureRandom.nextBytes(bytes)
        return Base64.encodeToString(bytes, Base64.NO_WRAP)
    }

    fun needsUpgrade(storedHash: String): Boolean = !storedHash.startsWith(V3_PREFIX)

    fun hashV3(context: Context, pin: String, saltB64: String): String {
        val alg = preferredAlgorithm()
        val saltBytes = Base64.decode(saltB64, Base64.NO_WRAP)
        val tag = derivePepperedTag(context, pin, saltBytes, alg, ITERATIONS)
        return try {
            val digestB64 = Base64.encodeToString(tag, Base64.NO_WRAP)
            listOf("v3", alg, ITERATIONS.toString(), digestB64).joinToString("$")
        } finally {
            tag.fill(0)
        }
    }

    fun verify(context: Context, pin: String, salt: String, expectedHash: String): Boolean {
        if (salt.isBlank() || expectedHash.isBlank()) return false
        return if (expectedHash.startsWith(V3_PREFIX)) {
            verifyV3(context, pin, salt, expectedHash)
        } else {
            verifyLegacyV2(pin, salt, expectedHash)
        }
    }

    private fun verifyV3(context: Context, pin: String, saltB64: String, expectedHash: String): Boolean {
        val parts = expectedHash.split('$')
        if (parts.size != 4 || parts[0] != "v3") return false
        val alg = parts[1]
        if (alg !in ALLOWED_ALGORITHMS) return false
        val iters = parts[2].toIntOrNull() ?: return false
        if (iters !in MIN_ITERATIONS..MAX_ITERATIONS) return false
        val expectedBytes = runCatching { Base64.decode(parts[3], Base64.NO_WRAP) }.getOrNull()
            ?.takeIf { it.isNotEmpty() } ?: return false
        val saltBytes = runCatching { Base64.decode(saltB64, Base64.NO_WRAP) }.getOrNull()
            ?.takeIf { it.size >= 16 } ?: return false
        var actual: ByteArray? = null
        return try {
            actual = derivePepperedTag(context, pin, saltBytes, alg, iters)
            MessageDigest.isEqual(actual, expectedBytes)
        } catch (_: Exception) {
            false
        } finally {
            actual?.fill(0)
            expectedBytes.fill(0)
        }
    }

    private fun verifyLegacyV2(pin: String, salt: String, expectedHash: String): Boolean {
        val digest = MessageDigest.getInstance("SHA-256")
        val input = "$salt:$pin".toByteArray(Charsets.UTF_8)
        return try {
            val actual = Base64.encodeToString(digest.digest(input), Base64.NO_WRAP)
            MessageDigest.isEqual(
                actual.toByteArray(Charsets.UTF_8),
                expectedHash.toByteArray(Charsets.UTF_8)
            )
        } finally {
            input.fill(0)
        }
    }

    internal fun derivePepperedTag(
        context: Context,
        pin: String,
        saltBytes: ByteArray,
        algorithm: String,
        iterations: Int
    ): ByteArray {
        val chars = pin.toCharArray()
        val spec = PBEKeySpec(chars, saltBytes, iterations, DK_BITS)
        var dk: ByteArray? = null
        return try {
            val factory = SecretKeyFactory.getInstance(algorithm)
            dk = factory.generateSecret(spec).encoded
            CryptoKeyVault.hardwareHmacSha256(context, dk)
        } finally {
            spec.clearPassword()
            chars.fill('\u0000')
            dk?.fill(0)
        }
    }
}

sealed interface PinVerifyResult {
    data object Success : PinVerifyResult
    data class Wrong(val failedAttempts: Int, val remainingAttemptsBeforeLockout: Int) : PinVerifyResult
    data class LockedOut(val remainingMs: Long) : PinVerifyResult
}

/**
 * Stores user preferences double-encrypted in `encrypted_prefs_blob_v3` via [CryptoManager]
 * (PIN-derived Layer 1 ChaCha20-Poly1305 + unique per-device Layer 2 AES-256-GCM).
 *
 * Only the lock-gate verifier metadata (`pin_enabled`, `pin_hash`, `pin_salt`, `pin_version`,
 * `onboarding_done`) remains outside the profile blob so the lock screen can verify the PIN
 * before opening the app. Disabling PIN lock leaves [CryptoKeyVault]'s Layer 1 key intact so
 * encryption continues reusing the user's first/active PIN-derived key.
 */
class PreferencesRepository(context: Context) {
    private val appContext = context.applicationContext
    private val dataStore = appContext.flightLogDataStore

    private object Keys {
        val ENCRYPTED_PREFS_BLOB = stringPreferencesKey("encrypted_prefs_blob_v3")

        // Lock-gate verifier metadata (separate random salt from encryption key)
        val PIN_ENABLED = booleanPreferencesKey("pin_enabled")
        val PIN_HASH = stringPreferencesKey("pin_hash")
        val PIN_SALT = stringPreferencesKey("pin_salt")
        val PIN_VERSION = intPreferencesKey("pin_version")
        val PIN_FAILED_ATTEMPTS = intPreferencesKey("pin_failed_attempts")
        val PIN_LOCKOUT_UNTIL_MS = longPreferencesKey("pin_lockout_until_ms")
        val ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")

        // Legacy plaintext preference keys (read once for migration, then scrubbed)
        val LEGACY_THEME_MODE = stringPreferencesKey("theme_mode")
        val LEGACY_WEEKLY_GOAL = intPreferencesKey("weekly_goal")
        val LEGACY_QUIET_GOAL_DAYS = intPreferencesKey("quiet_goal_days")
        val LEGACY_SCREEN_SECURE = booleanPreferencesKey("screen_secure")
        val LEGACY_WIDGET_HIDE_NUMBERS = booleanPreferencesKey("widget_hide_numbers")
        val LEGACY_NICKNAME = stringPreferencesKey("nickname")
        val LEGACY_REFERENCE_GROUP = stringPreferencesKey("reference_group")
        val LEGACY_KEEP_START_FIXED = booleanPreferencesKey("keep_start_fixed")
        val LEGACY_SOUND_EFFECTS_ENABLED = booleanPreferencesKey("sound_effects_enabled")
    }

    private data class ProfilePayload(
        val themeMode: ThemeMode = ThemeMode.SYSTEM,
        val weeklyGoal: Int = 0,
        val quietGoalDays: Int = 0,
        val screenSecure: Boolean = false,
        val widgetHideNumbers: Boolean = false,
        val widgetThemeMode: com.example.model.WidgetThemeMode = com.example.model.WidgetThemeMode.FOLLOW_APP,
        val nickname: String = "",
        val referenceGroup: DurationReferenceGroup = DurationReferenceGroup.GLOBAL,
        val keepStartFixed: Boolean = true,
        val soundEffectsEnabled: Boolean = true,
        val gender: UserGender = UserGender.MALE,
        val language: AppLanguage = AppLanguage.ZH_CN
    )

    private fun mapPreferences(prefs: Preferences): UserPreferences {
        val rawEnabled = prefs[Keys.PIN_ENABLED] ?: false
        val version = prefs[Keys.PIN_VERSION] ?: 0
        val validSixDigitPin = rawEnabled &&
            (version == LEGACY_SIX_DIGIT_PIN_VERSION || version == CURRENT_PIN_VERSION) &&
            !prefs[Keys.PIN_HASH].isNullOrBlank() && !prefs[Keys.PIN_SALT].isNullOrBlank()

        val payload = decodeProfile(prefs)
        return UserPreferences(
            loaded = true,
            themeMode = payload.themeMode,
            weeklyGoal = payload.weeklyGoal,
            quietGoalDays = payload.quietGoalDays,
            screenSecure = payload.screenSecure,
            widgetHideNumbers = payload.widgetHideNumbers,
            widgetThemeMode = payload.widgetThemeMode,
            pinEnabled = validSixDigitPin,
            pinHash = if (validSixDigitPin) prefs[Keys.PIN_HASH].orEmpty() else "",
            pinSalt = if (validSixDigitPin) prefs[Keys.PIN_SALT].orEmpty() else "",
            nickname = payload.nickname,
            hasCompletedOnboarding = prefs[Keys.ONBOARDING_DONE] ?: false,
            referenceGroup = payload.referenceGroup,
            keepStartFixed = payload.keepStartFixed,
            soundEffectsEnabled = payload.soundEffectsEnabled,
            gender = payload.gender,
            language = payload.language
        )
    }

    val preferencesFlow: Flow<UserPreferences> = dataStore.data.map(::mapPreferences)

    suspend fun getOnce(): UserPreferences = preferencesFlow.first()

    suspend fun setThemeMode(mode: ThemeMode) {
        updateProfile { it.copy(themeMode = mode) }
        FlightWidgetUpdater.refreshAll(appContext)
    }

    suspend fun setWeeklyGoal(goal: Int) {
        updateProfile { it.copy(weeklyGoal = goal.coerceAtLeast(0)) }
    }

    suspend fun setQuietGoalDays(days: Int) {
        updateProfile { it.copy(quietGoalDays = days.coerceAtLeast(0)) }
    }

    suspend fun setScreenSecure(enabled: Boolean) {
        updateProfile { it.copy(screenSecure = enabled) }
    }

    suspend fun setWidgetHideNumbers(hide: Boolean) {
        updateProfile { it.copy(widgetHideNumbers = hide) }
        FlightWidgetUpdater.refreshAll(appContext)
    }

    suspend fun setWidgetThemeMode(mode: com.example.model.WidgetThemeMode) {
        updateProfile { it.copy(widgetThemeMode = mode) }
        FlightWidgetUpdater.refreshAll(appContext)
    }

    suspend fun setNickname(raw: String) {
        val clean = sanitizeNickname(raw)
        updateProfile { it.copy(nickname = clean) }
    }

    suspend fun completeOnboarding(
        rawNickname: String,
        group: DurationReferenceGroup,
        gender: UserGender = UserGender.MALE
    ) {
        val clean = sanitizeNickname(rawNickname)
        CryptoKeyVault.rotationMutex.withLock {
            dataStore.edit { prefs ->
                prefs[Keys.ONBOARDING_DONE] = true
                val current = decodeProfile(prefs)
                val updated = current.copy(
                    nickname = if (clean.isNotEmpty()) clean else current.nickname,
                    referenceGroup = group,
                    gender = gender
                )
                writeEncryptedProfile(prefs, updated)
            }
        }
        FlightWidgetUpdater.onGenderChanged(appContext, gender)
    }

    suspend fun setReferenceGroup(group: DurationReferenceGroup) {
        updateProfile { it.copy(referenceGroup = group) }
    }

    suspend fun setGender(gender: UserGender) {
        updateProfile { it.copy(gender = gender) }
        FlightWidgetUpdater.onGenderChanged(appContext, gender)
    }

    suspend fun setKeepStartFixed(keepStart: Boolean) {
        updateProfile { it.copy(keepStartFixed = keepStart) }
    }

    suspend fun setSoundEffectsEnabled(enabled: Boolean) {
        updateProfile { it.copy(soundEffectsEnabled = enabled) }
    }

    suspend fun setLanguage(language: AppLanguage) {
        AppLocaleHelper.savePersistedLanguage(appContext, language)
        updateProfile { it.copy(language = language) }
        FlightWidgetUpdater.refreshAll(appContext)
    }

    /**
     * Re-encrypts the stored preferences blob from [oldKey] to [newKey] during atomic PIN rotation.
     * Caller must hold [CryptoKeyVault.rotationMutex].
     */
    internal suspend fun reencryptPrefsForRotation(oldKey: ByteArray?, newKey: ByteArray) {
        dataStore.edit { prefs ->
            val currentBlob = prefs[Keys.ENCRYPTED_PREFS_BLOB]
            val payload = if (!currentBlob.isNullOrBlank()) {
                val jsonStr = CryptoManager.decryptWithKey(appContext, oldKey, currentBlob, PREFS_AAD)
                if (jsonStr != null) parsePayloadJson(jsonStr) else decodeLegacyPlaintext(prefs)
            } else {
                decodeLegacyPlaintext(prefs)
            }
            val encoded = CryptoManager.encryptWithKey(appContext, newKey, encodePayloadJson(payload), PREFS_AAD)
            prefs[Keys.ENCRYPTED_PREFS_BLOB] = encoded
            removeLegacyPlaintextKeys(prefs)
            cachedBlob = encoded
            cachedPayload = payload
        }
    }

    /** Updates verifier hash/salt/version using an independent random salt from the encryption key. */
    suspend fun setPinMetadata(pin: String) {
        if (pin.length != EntryConstraints.PIN_LENGTH || !pin.all { it.isDigit() }) return
        val (salt, hash) = withContext(Dispatchers.Default) {
            val s = PinHasher.generateSalt()
            s to PinHasher.hashV3(appContext, pin, s)
        }
        dataStore.edit {
            it[Keys.PIN_SALT] = salt
            it[Keys.PIN_HASH] = hash
            it[Keys.PIN_VERSION] = CURRENT_PIN_VERSION
            it[Keys.PIN_ENABLED] = true
            it.remove(Keys.PIN_FAILED_ATTEMPTS)
            it.remove(Keys.PIN_LOCKOUT_UNTIL_MS)
        }
    }

    suspend fun setPin(pin: String) {
        setPinMetadata(pin)
    }

    /** Returns remaining PIN brute-force cooldown in milliseconds (0 if unlocked for attempts). */
    suspend fun getPinLockoutRemainingMs(): Long {
        val prefs = dataStore.data.first()
        val untilMs = prefs[Keys.PIN_LOCKOUT_UNTIL_MS] ?: 0L
        if (untilMs <= 0L) return 0L
        val now = System.currentTimeMillis()
        val remaining = untilMs - now
        return when {
            remaining <= 0L -> 0L
            remaining > MAX_LOCKOUT_MS -> MAX_LOCKOUT_MS
            else -> remaining
        }
    }

    /**
     * Verifies a 6-digit PIN off the main thread with persistent progressive brute-force lockout
     * (5 fails -> 30s, 8 fails -> 2m, 10+ fails -> 5m) and transparently upgrades legacy v2 hashes.
     */
    suspend fun verifyPinWithLockout(pin: String): PinVerifyResult {
        if (pin.length != EntryConstraints.PIN_LENGTH || !pin.all { it.isDigit() }) {
            return PinVerifyResult.Wrong(failedAttempts = 0, remainingAttemptsBeforeLockout = LOCKOUT_THRESHOLD_1)
        }
        val prefsSnapshot = dataStore.data.first()
        val nowBefore = System.currentTimeMillis()
        val storedUntil = prefsSnapshot[Keys.PIN_LOCKOUT_UNTIL_MS] ?: 0L
        if (storedUntil > nowBefore) {
            val remaining = (storedUntil - nowBefore).coerceAtMost(MAX_LOCKOUT_MS)
            return PinVerifyResult.LockedOut(remaining)
        }

        val current = mapPreferences(prefsSnapshot)
        if (!current.pinEnabled || current.pinHash.isBlank() || current.pinSalt.isBlank()) {
            return PinVerifyResult.Wrong(failedAttempts = 0, remainingAttemptsBeforeLockout = LOCKOUT_THRESHOLD_1)
        }
        val matched = withContext(Dispatchers.Default) {
            PinHasher.verify(appContext, pin, current.pinSalt, current.pinHash)
        }
        if (matched) {
            val upgraded = if (PinHasher.needsUpgrade(current.pinHash)) {
                runCatching {
                    withContext(Dispatchers.Default) {
                        val s = PinHasher.generateSalt()
                        s to PinHasher.hashV3(appContext, pin, s)
                    }
                }.getOrNull()
            } else null
            dataStore.edit { prefs ->
                prefs.remove(Keys.PIN_FAILED_ATTEMPTS)
                prefs.remove(Keys.PIN_LOCKOUT_UNTIL_MS)
                if (upgraded != null && prefs[Keys.PIN_HASH] == current.pinHash && prefs[Keys.PIN_ENABLED] == true) {
                    prefs[Keys.PIN_SALT] = upgraded.first
                    prefs[Keys.PIN_HASH] = upgraded.second
                    prefs[Keys.PIN_VERSION] = CURRENT_PIN_VERSION
                }
            }
            return PinVerifyResult.Success
        }

        var resultingAttempts = 0
        var resultingLockoutMs = 0L
        dataStore.edit { prefs ->
            val now = System.currentTimeMillis()
            val prevAttempts = prefs[Keys.PIN_FAILED_ATTEMPTS] ?: 0
            val nextAttempts = prevAttempts + 1
            prefs[Keys.PIN_FAILED_ATTEMPTS] = nextAttempts
            resultingAttempts = nextAttempts
            val lockoutDuration = computeLockoutDurationMs(nextAttempts)
            if (lockoutDuration > 0L) {
                prefs[Keys.PIN_LOCKOUT_UNTIL_MS] = now + lockoutDuration
                resultingLockoutMs = lockoutDuration
            }
        }
        return if (resultingLockoutMs > 0L) {
            PinVerifyResult.LockedOut(resultingLockoutMs)
        } else {
            PinVerifyResult.Wrong(
                failedAttempts = resultingAttempts,
                remainingAttemptsBeforeLockout = (LOCKOUT_THRESHOLD_1 - resultingAttempts).coerceAtLeast(0)
            )
        }
    }

    /**
     * Verifies a 6-digit PIN off the main thread and transparently upgrades legacy v2 hashes
     * to v3 (PBKDF2 + hardware HMAC pepper) upon first successful verification.
     */
    suspend fun verifyAndMigratePin(pin: String): Boolean =
        verifyPinWithLockout(pin) is PinVerifyResult.Success

    /**
     * Disables the lock-screen PIN gate while deliberately preserving [CryptoKeyVault]'s active
     * Layer 1 PIN-derived key so all local data continues to be encrypted with the user's first
     * (or most recent) PIN-derived key.
     */
    suspend fun disablePin() {
        dataStore.edit {
            it[Keys.PIN_ENABLED] = false
            it.remove(Keys.PIN_HASH)
            it.remove(Keys.PIN_SALT)
            it.remove(Keys.PIN_VERSION)
            it.remove(Keys.PIN_FAILED_ATTEMPTS)
            it.remove(Keys.PIN_LOCKOUT_UNTIL_MS)
        }
    }

    /** Migrates any legacy plaintext preference keys into the double-encrypted blob once. */
    suspend fun migrateLegacyPlaintextIfNeeded() = withContext(Dispatchers.IO) {
        val prefs = dataStore.data.first()
        val hasEncrypted = !prefs[Keys.ENCRYPTED_PREFS_BLOB].isNullOrBlank()
        val hasLegacy = hasLegacyPlaintextKeys(prefs)
        if (!hasEncrypted || hasLegacy) {
            CryptoKeyVault.rotationMutex.withLock {
                dataStore.edit { mutable ->
                    val current = decodeProfile(mutable)
                    writeEncryptedProfile(mutable, current)
                }
            }
        }
    }

    private suspend fun updateProfile(transform: (ProfilePayload) -> ProfilePayload) {
        CryptoKeyVault.rotationMutex.withLock {
            dataStore.edit { prefs ->
                val current = decodeProfile(prefs)
                val updated = transform(current)
                writeEncryptedProfile(prefs, updated)
            }
        }
    }

    private fun writeEncryptedProfile(prefs: MutablePreferences, payload: ProfilePayload) {
        val encoded = CryptoManager.encrypt(appContext, encodePayloadJson(payload), PREFS_AAD)
        prefs[Keys.ENCRYPTED_PREFS_BLOB] = encoded
        removeLegacyPlaintextKeys(prefs)
        cachedBlob = encoded
        cachedPayload = payload
    }

    private fun decodeProfile(prefs: Preferences): ProfilePayload {
        val blob = prefs[Keys.ENCRYPTED_PREFS_BLOB]
        if (!blob.isNullOrBlank()) {
            if (blob == cachedBlob) {
                cachedPayload?.let { return it }
            }
            val decrypted = runCatching { CryptoManager.decrypt(appContext, blob, PREFS_AAD) }.getOrNull()
            if (decrypted != null) {
                return parsePayloadJson(decrypted).also {
                    cachedBlob = blob
                    cachedPayload = it
                }
            }
        }
        return decodeLegacyPlaintext(prefs)
    }

    private fun decodeLegacyPlaintext(prefs: Preferences): ProfilePayload = ProfilePayload(
        themeMode = ThemeMode.fromRaw(prefs[Keys.LEGACY_THEME_MODE]),
        weeklyGoal = (prefs[Keys.LEGACY_WEEKLY_GOAL] ?: 0).coerceAtLeast(0),
        quietGoalDays = (prefs[Keys.LEGACY_QUIET_GOAL_DAYS] ?: 0).coerceAtLeast(0),
        screenSecure = prefs[Keys.LEGACY_SCREEN_SECURE] ?: false,
        widgetHideNumbers = prefs[Keys.LEGACY_WIDGET_HIDE_NUMBERS] ?: false,
        nickname = prefs[Keys.LEGACY_NICKNAME].orEmpty(),
        referenceGroup = DurationReferenceGroup.fromRaw(prefs[Keys.LEGACY_REFERENCE_GROUP]),
        keepStartFixed = prefs[Keys.LEGACY_KEEP_START_FIXED] ?: true,
        soundEffectsEnabled = prefs[Keys.LEGACY_SOUND_EFFECTS_ENABLED] ?: true
    )

    private fun hasLegacyPlaintextKeys(prefs: Preferences): Boolean =
        prefs.contains(Keys.LEGACY_THEME_MODE) ||
            prefs.contains(Keys.LEGACY_WEEKLY_GOAL) ||
            prefs.contains(Keys.LEGACY_QUIET_GOAL_DAYS) ||
            prefs.contains(Keys.LEGACY_SCREEN_SECURE) ||
            prefs.contains(Keys.LEGACY_WIDGET_HIDE_NUMBERS) ||
            prefs.contains(Keys.LEGACY_NICKNAME) ||
            prefs.contains(Keys.LEGACY_REFERENCE_GROUP) ||
            prefs.contains(Keys.LEGACY_KEEP_START_FIXED) ||
            prefs.contains(Keys.LEGACY_SOUND_EFFECTS_ENABLED)

    private fun removeLegacyPlaintextKeys(prefs: MutablePreferences) {
        prefs.remove(Keys.LEGACY_THEME_MODE)
        prefs.remove(Keys.LEGACY_WEEKLY_GOAL)
        prefs.remove(Keys.LEGACY_QUIET_GOAL_DAYS)
        prefs.remove(Keys.LEGACY_SCREEN_SECURE)
        prefs.remove(Keys.LEGACY_WIDGET_HIDE_NUMBERS)
        prefs.remove(Keys.LEGACY_NICKNAME)
        prefs.remove(Keys.LEGACY_REFERENCE_GROUP)
        prefs.remove(Keys.LEGACY_KEEP_START_FIXED)
        prefs.remove(Keys.LEGACY_SOUND_EFFECTS_ENABLED)
    }

    private fun encodePayloadJson(p: ProfilePayload): String = JSONObject().apply {
        put("themeMode", p.themeMode.name)
        put("weeklyGoal", p.weeklyGoal)
        put("quietGoalDays", p.quietGoalDays)
        put("screenSecure", p.screenSecure)
        put("widgetHideNumbers", p.widgetHideNumbers)
        put("widgetThemeMode", p.widgetThemeMode.name)
        put("nickname", p.nickname)
        put("referenceGroup", p.referenceGroup.name)
        put("keepStartFixed", p.keepStartFixed)
        put("soundEffectsEnabled", p.soundEffectsEnabled)
        put("gender", p.gender.name)
        put("language", p.language.code)
    }.toString()

    private fun parsePayloadJson(raw: String): ProfilePayload = runCatching {
        val json = JSONObject(raw)
        ProfilePayload(
            themeMode = ThemeMode.fromRaw(json.optString("themeMode", null)),
            weeklyGoal = json.optInt("weeklyGoal", 0).coerceAtLeast(0),
            quietGoalDays = json.optInt("quietGoalDays", 0).coerceAtLeast(0),
            screenSecure = json.optBoolean("screenSecure", false),
            widgetHideNumbers = json.optBoolean("widgetHideNumbers", false),
            widgetThemeMode = com.example.model.WidgetThemeMode.fromRaw(json.optString("widgetThemeMode", null)),
            nickname = json.optString("nickname", ""),
            referenceGroup = DurationReferenceGroup.fromRaw(json.optString("referenceGroup", null)),
            keepStartFixed = json.optBoolean("keepStartFixed", true),
            soundEffectsEnabled = json.optBoolean("soundEffectsEnabled", true),
            gender = UserGender.fromRaw(json.optString("gender", null)),
            language = AppLanguage.fromRaw(json.optString("language", null))
        )
    }.getOrDefault(ProfilePayload())

    companion object {
        private const val PREFS_AAD = "prefs:profile"
        private const val LEGACY_SIX_DIGIT_PIN_VERSION = 2
        private const val CURRENT_PIN_VERSION = 3
        private const val LOCKOUT_THRESHOLD_1 = 5
        private const val LOCKOUT_THRESHOLD_2 = 8
        private const val LOCKOUT_THRESHOLD_3 = 10
        private const val LOCKOUT_MS_1 = 30_000L
        private const val LOCKOUT_MS_2 = 120_000L
        private const val MAX_LOCKOUT_MS = 300_000L
        private val WHITESPACE_REGEX = Regex("\\s+")

        @Volatile
        private var cachedBlob: String? = null

        @Volatile
        private var cachedPayload: ProfilePayload? = null

        internal fun computeLockoutDurationMs(failedAttempts: Int): Long = when {
            failedAttempts >= LOCKOUT_THRESHOLD_3 -> MAX_LOCKOUT_MS
            failedAttempts >= LOCKOUT_THRESHOLD_2 -> LOCKOUT_MS_2
            failedAttempts >= LOCKOUT_THRESHOLD_1 -> LOCKOUT_MS_1
            else -> 0L
        }

        fun sanitizeNickname(raw: String): String =
            raw.trim().replace(WHITESPACE_REGEX, " ").take(EntryConstraints.MAX_NICKNAME_LENGTH)
    }
}
