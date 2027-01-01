package com.example.util

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.res.AssetManager
import android.content.res.Configuration
import android.content.res.Resources
import android.os.Build
import android.os.LocaleList
import com.example.domain.DateTimeUtils
import com.example.model.AppLanguage
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class LanguageTransitionPhase {
    IDLE,
    ENTERING,
    HOLDING,
    EXITING
}

data class LanguageTransitionState(
    val phase: LanguageTransitionPhase = LanguageTransitionPhase.IDLE,
    val fromLanguage: AppLanguage = AppLanguage.ZH_CN,
    val toLanguage: AppLanguage = AppLanguage.EN,
    val isDark: Boolean = true,
    val isFemale: Boolean = false,
    val startedAtMillis: Long = 0L
)

/**
 * Unwraps nested [ContextWrapper] layers to locate the hosting [Activity], if any.
 */
tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext?.findActivity()
    else -> null
}

/**
 * Wraps an [Activity] context with localized [Resources] and [Assets] while preserving
 * the real [Activity] base chain (`getTheme`, `getSystemService`, `startActivity`, `getWindow`).
 */
private class LocalizedActivityContextWrapper(
    base: Context,
    private val configContext: Context
) : ContextWrapper(base) {
    override fun getResources(): Resources = configContext.resources
    override fun getAssets(): AssetManager = configContext.assets
    override fun getSystemService(name: String): Any? = baseContext.getSystemService(name)
    override fun createConfigurationContext(overrideConfiguration: Configuration): Context =
        configContext.createConfigurationContext(overrideConfiguration)
}

/**
 * Lightweight, dependency-free locale controller supporting instant runtime switching between
 * Simplified Chinese (strict first-launch default) and English across both Compose UI and
 * home-screen AppWidgets without waiting for encrypted DataStore hydration.
 */
object AppLocaleHelper {
    private const val PREFS_NAME = "flight_locale_prefs"
    private const val KEY_LANGUAGE = "app_lang"

    private val _languageFlow = MutableStateFlow(AppLanguage.ZH_CN)
    val languageFlow: StateFlow<AppLanguage> = _languageFlow.asStateFlow()

    private val _transitionFlow = MutableStateFlow(LanguageTransitionState())
    val transitionFlow: StateFlow<LanguageTransitionState> = _transitionFlow.asStateFlow()

    @Synchronized
    fun beginLanguageTransitionIfIdle(
        from: AppLanguage,
        to: AppLanguage,
        isDark: Boolean,
        isFemale: Boolean
    ): Boolean {
        if (_transitionFlow.value.phase != LanguageTransitionPhase.IDLE || from == to) {
            return false
        }
        _transitionFlow.value = LanguageTransitionState(
            phase = LanguageTransitionPhase.ENTERING,
            fromLanguage = from,
            toLanguage = to,
            isDark = isDark,
            isFemale = isFemale,
            startedAtMillis = System.currentTimeMillis()
        )
        return true
    }

    fun beginLanguageTransition(
        from: AppLanguage,
        to: AppLanguage,
        isDark: Boolean,
        isFemale: Boolean
    ) {
        _transitionFlow.value = LanguageTransitionState(
            phase = LanguageTransitionPhase.ENTERING,
            fromLanguage = from,
            toLanguage = to,
            isDark = isDark,
            isFemale = isFemale,
            startedAtMillis = System.currentTimeMillis()
        )
    }

    fun markLanguageTransitionHolding() {
        val current = _transitionFlow.value
        if (current.phase == LanguageTransitionPhase.ENTERING) {
            _transitionFlow.value = current.copy(phase = LanguageTransitionPhase.HOLDING)
        }
    }

    fun beginLanguageTransitionExit() {
        val current = _transitionFlow.value
        if (current.phase == LanguageTransitionPhase.HOLDING || current.phase == LanguageTransitionPhase.ENTERING) {
            _transitionFlow.value = current.copy(phase = LanguageTransitionPhase.EXITING)
        }
    }

    fun clearLanguageTransition() {
        _transitionFlow.value = LanguageTransitionState()
    }

    @Volatile
    var currentLanguage: AppLanguage = AppLanguage.ZH_CN
        private set

    val isEnglish: Boolean
        get() = currentLanguage == AppLanguage.EN

    val currentLocale: Locale
        get() = currentLanguage.locale

    private fun safePrefsContext(context: Context): Context =
        runCatching { context.applicationContext }.getOrNull() ?: context

    fun readPersistedLanguage(context: Context): AppLanguage {
        val raw = runCatching {
            safePrefsContext(context)
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString(KEY_LANGUAGE, null)
        }.getOrNull()
        return AppLanguage.fromRaw(raw).also {
            applyRuntimeLocale(it)
        }
    }

    fun savePersistedLanguage(context: Context, language: AppLanguage) {
        applyRuntimeLocale(language)
        runCatching {
            safePrefsContext(context)
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_LANGUAGE, language.code)
                .apply()
        }
    }

    /**
     * Synchronously commits the chosen language to SharedPreferences before Activity recreation
     * so `attachBaseContext` immediately observes the new locale on real devices.
     */
    fun savePersistedLanguageSync(context: Context, language: AppLanguage) {
        applyRuntimeLocale(language)
        runCatching {
            safePrefsContext(context)
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_LANGUAGE, language.code)
                .commit()
        }
    }

    fun syncRuntimeLanguage(language: AppLanguage) {
        applyRuntimeLocale(language)
    }

    private fun applyRuntimeLocale(language: AppLanguage) {
        currentLanguage = language
        _languageFlow.value = language
        DateTimeUtils.setLanguage(language)
        runCatching {
            if (Locale.getDefault().language != language.locale.language) {
                Locale.setDefault(language.locale)
            }
        }
    }

    fun localizedConfiguration(
        base: Context,
        language: AppLanguage,
        baseConfig: Configuration = base.resources.configuration
    ): Configuration {
        val locale = language.locale
        return Configuration(baseConfig).apply {
            setLocale(locale)
            setLayoutDirection(locale)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                setLocales(LocaleList(locale))
            }
        }
    }

    fun wrapContext(base: Context, language: AppLanguage): Context {
        return runCatching {
            val config = localizedConfiguration(base, language)
            base.createConfigurationContext(config)
        }.getOrDefault(base)
    }

    /**
     * Produces a Compose-safe localized [Context] that keeps the hosting [Activity] in its
     * [ContextWrapper] chain rather than replacing `LocalContext` with a detached `ContextImpl`.
     */
    fun wrapActivityContext(
        base: Context,
        language: AppLanguage,
        baseConfig: Configuration = base.resources.configuration
    ): Context {
        return runCatching {
            val config = localizedConfiguration(base, language, baseConfig)
            val configContext = base.createConfigurationContext(config)
            LocalizedActivityContextWrapper(base, configContext)
        }.getOrDefault(base)
    }

    fun localizedContext(context: Context): Context {
        val lang = readPersistedLanguage(context)
        return wrapContext(context, lang)
    }
}
