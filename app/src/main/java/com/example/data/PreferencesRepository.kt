package com.example.data

import android.content.Context
import android.util.Base64
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.EntryConstraints
import com.example.model.ThemeMode
import com.example.model.UserPreferences
import com.example.widget.FlightWidgetUpdater
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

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

    private fun derivePepperedTag(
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
            CryptoManager.hardwareHmacSha256(context, dk)
        } finally {
            spec.clearPassword()
            chars.fill('\u0000')
            dk?.fill(0)
        }
    }
}

class PreferencesRepository(context: Context) {
    private val appContext = context.applicationContext
    private val dataStore = appContext.flightLogDataStore

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val WEEKLY_GOAL = intPreferencesKey("weekly_goal")
        val QUIET_GOAL_DAYS = intPreferencesKey("quiet_goal_days")
        val SCREEN_SECURE = booleanPreferencesKey("screen_secure")
        val WIDGET_HIDE_NUMBERS = booleanPreferencesKey("widget_hide_numbers")
        val PIN_ENABLED = booleanPreferencesKey("pin_enabled")
        val PIN_HASH = stringPreferencesKey("pin_hash")
        val PIN_SALT = stringPreferencesKey("pin_salt")
        val PIN_VERSION = intPreferencesKey("pin_version")
        val NICKNAME = stringPreferencesKey("nickname")
        val ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
        val REFERENCE_GROUP = stringPreferencesKey("reference_group")
        val KEEP_START_FIXED = booleanPreferencesKey("keep_start_fixed")
        val SOUND_EFFECTS_ENABLED = booleanPreferencesKey("sound_effects_enabled")
    }

    val preferencesFlow: Flow<UserPreferences> = dataStore.data.map { prefs ->
        val rawEnabled = prefs[Keys.PIN_ENABLED] ?: false
        val version = prefs[Keys.PIN_VERSION] ?: 0
        // Accept v2 (legacy 6-digit SHA-256) and v3 (6-digit PBKDF2 + hardware pepper);
        // exclude older 4-digit installs so upgrades cannot lock users out.
        val validSixDigitPin = rawEnabled &&
            (version == LEGACY_SIX_DIGIT_PIN_VERSION || version == CURRENT_PIN_VERSION) &&
            !prefs[Keys.PIN_HASH].isNullOrBlank() && !prefs[Keys.PIN_SALT].isNullOrBlank()
        UserPreferences(
            loaded = true,
            themeMode = ThemeMode.fromRaw(prefs[Keys.THEME_MODE]),
            weeklyGoal = (prefs[Keys.WEEKLY_GOAL] ?: 0).coerceAtLeast(0),
            quietGoalDays = (prefs[Keys.QUIET_GOAL_DAYS] ?: 0).coerceAtLeast(0),
            screenSecure = prefs[Keys.SCREEN_SECURE] ?: false, // Default OFF
            widgetHideNumbers = prefs[Keys.WIDGET_HIDE_NUMBERS] ?: false,
            pinEnabled = validSixDigitPin,
            pinHash = if (validSixDigitPin) prefs[Keys.PIN_HASH].orEmpty() else "",
            pinSalt = if (validSixDigitPin) prefs[Keys.PIN_SALT].orEmpty() else "",
            nickname = prefs[Keys.NICKNAME].orEmpty(),
            hasCompletedOnboarding = prefs[Keys.ONBOARDING_DONE] ?: false,
            referenceGroup = com.example.model.DurationReferenceGroup.fromRaw(prefs[Keys.REFERENCE_GROUP]),
            keepStartFixed = prefs[Keys.KEEP_START_FIXED] ?: true,
            soundEffectsEnabled = prefs[Keys.SOUND_EFFECTS_ENABLED] ?: true
        )
    }

    suspend fun getOnce(): UserPreferences = preferencesFlow.first()

    suspend fun setThemeMode(mode: ThemeMode) {
        dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setWeeklyGoal(goal: Int) {
        dataStore.edit { it[Keys.WEEKLY_GOAL] = goal.coerceAtLeast(0) }
    }

    suspend fun setQuietGoalDays(days: Int) {
        dataStore.edit { it[Keys.QUIET_GOAL_DAYS] = days.coerceAtLeast(0) }
    }

    suspend fun setScreenSecure(enabled: Boolean) {
        dataStore.edit { it[Keys.SCREEN_SECURE] = enabled }
    }

    suspend fun setWidgetHideNumbers(hide: Boolean) {
        dataStore.edit { it[Keys.WIDGET_HIDE_NUMBERS] = hide }
        FlightWidgetUpdater.refreshAll(appContext)
    }

    suspend fun setNickname(raw: String) {
        val clean = sanitizeNickname(raw)
        dataStore.edit {
            if (clean.isEmpty()) it.remove(Keys.NICKNAME) else it[Keys.NICKNAME] = clean
        }
    }

    suspend fun completeOnboarding(rawNickname: String, group: com.example.model.DurationReferenceGroup) {
        val clean = sanitizeNickname(rawNickname)
        dataStore.edit {
            it[Keys.ONBOARDING_DONE] = true
            if (clean.isNotEmpty()) it[Keys.NICKNAME] = clean
            it[Keys.REFERENCE_GROUP] = group.name
        }
    }

    suspend fun setReferenceGroup(group: com.example.model.DurationReferenceGroup) {
        dataStore.edit { it[Keys.REFERENCE_GROUP] = group.name }
    }

    suspend fun setKeepStartFixed(keepStart: Boolean) {
        dataStore.edit { it[Keys.KEEP_START_FIXED] = keepStart }
    }

    suspend fun setSoundEffectsEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.SOUND_EFFECTS_ENABLED] = enabled }
    }

    suspend fun setPin(pin: String) {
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
        }
    }

    /**
     * Verifies a 6-digit PIN off the main thread and transparently upgrades legacy v2 hashes
     * to v3 (PBKDF2 + hardware HMAC pepper) upon first successful verification.
     */
    suspend fun verifyAndMigratePin(pin: String): Boolean {
        if (pin.length != EntryConstraints.PIN_LENGTH || !pin.all { it.isDigit() }) return false
        val current = getOnce()
        if (!current.pinEnabled || current.pinHash.isBlank() || current.pinSalt.isBlank()) return false
        val matched = withContext(Dispatchers.Default) {
            PinHasher.verify(appContext, pin, current.pinSalt, current.pinHash)
        }
        if (matched && PinHasher.needsUpgrade(current.pinHash)) {
            runCatching {
                val (newSalt, newHash) = withContext(Dispatchers.Default) {
                    val s = PinHasher.generateSalt()
                    s to PinHasher.hashV3(appContext, pin, s)
                }
                dataStore.edit { prefs ->
                    if (prefs[Keys.PIN_HASH] == current.pinHash && prefs[Keys.PIN_ENABLED] == true) {
                        prefs[Keys.PIN_SALT] = newSalt
                        prefs[Keys.PIN_HASH] = newHash
                        prefs[Keys.PIN_VERSION] = CURRENT_PIN_VERSION
                    }
                }
            }
        }
        return matched
    }

    suspend fun disablePin() {
        dataStore.edit {
            it[Keys.PIN_ENABLED] = false
            it.remove(Keys.PIN_HASH)
            it.remove(Keys.PIN_SALT)
            it.remove(Keys.PIN_VERSION)
        }
    }

    companion object {
        private const val LEGACY_SIX_DIGIT_PIN_VERSION = 2
        private const val CURRENT_PIN_VERSION = 3
        private val WHITESPACE_REGEX = Regex("\\s+")

        fun sanitizeNickname(raw: String): String =
            raw.trim().replace(WHITESPACE_REGEX, " ").take(EntryConstraints.MAX_NICKNAME_LENGTH)
    }
}
