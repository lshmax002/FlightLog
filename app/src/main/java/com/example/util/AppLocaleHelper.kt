package com.example.util

import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import com.example.domain.DateTimeUtils
import com.example.model.AppLanguage
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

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

    @Volatile
    var currentLanguage: AppLanguage = AppLanguage.ZH_CN
        private set

    val isEnglish: Boolean
        get() = currentLanguage == AppLanguage.EN

    val currentLocale: Locale
        get() = currentLanguage.locale

    fun readPersistedLanguage(context: Context): AppLanguage {
        val raw = runCatching {
            context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString(KEY_LANGUAGE, null)
        }.getOrNull()
        return AppLanguage.fromRaw(raw).also {
            currentLanguage = it
            _languageFlow.value = it
            DateTimeUtils.setLanguage(it)
        }
    }

    fun savePersistedLanguage(context: Context, language: AppLanguage) {
        currentLanguage = language
        _languageFlow.value = language
        DateTimeUtils.setLanguage(language)
        runCatching {
            context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_LANGUAGE, language.code)
                .apply()
        }
    }

    fun syncRuntimeLanguage(language: AppLanguage) {
        currentLanguage = language
        _languageFlow.value = language
        DateTimeUtils.setLanguage(language)
    }

    fun wrapContext(base: Context, language: AppLanguage): Context {
        val locale = language.locale
        val config = Configuration(base.resources.configuration)
        config.setLocale(locale)
        config.setLayoutDirection(locale)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            config.setLocales(LocaleList(locale))
        }
        return base.createConfigurationContext(config)
    }

    fun localizedContext(context: Context): Context {
        val lang = readPersistedLanguage(context)
        return wrapContext(context, lang)
    }
}
