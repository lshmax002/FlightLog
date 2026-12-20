package com.example.util

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration
import com.example.model.ThemeMode
import com.example.model.UserGender

/**
 * Switches the home-screen launcher icon between male/female and dark/light
 * activity aliases to match the in-app [ThemeMode] and [UserGender] without
 * killing the running app session.
 */
object AppIconSwitcher {
    internal const val ALIAS_DARK = "com.example.LauncherDark"
    internal const val ALIAS_LIGHT = "com.example.LauncherLight"
    internal const val ALIAS_FEMALE_DARK = "com.example.LauncherFemaleDark"
    internal const val ALIAS_FEMALE_LIGHT = "com.example.LauncherFemaleLight"

    private val ALL_ALIASES = listOf(
        ALIAS_DARK,
        ALIAS_LIGHT,
        ALIAS_FEMALE_DARK,
        ALIAS_FEMALE_LIGHT
    )

    internal fun resolveAliasName(isDark: Boolean, gender: UserGender): String = when (gender) {
        UserGender.FEMALE -> if (isDark) ALIAS_FEMALE_DARK else ALIAS_FEMALE_LIGHT
        UserGender.MALE -> if (isDark) ALIAS_DARK else ALIAS_LIGHT
    }

    fun resolveDarkIcon(context: Context, themeMode: ThemeMode): Boolean {
        return when (themeMode) {
            ThemeMode.DARK -> true
            ThemeMode.LIGHT -> false
            ThemeMode.SYSTEM -> {
                val nightMask = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
                nightMask == Configuration.UI_MODE_NIGHT_YES
            }
        }
    }

    fun syncForTheme(context: Context, themeMode: ThemeMode) {
        syncForThemeAndGender(context, themeMode, UserGender.MALE)
    }

    fun syncForThemeAndGender(context: Context, themeMode: ThemeMode, gender: UserGender) {
        val appContext = context.applicationContext
        val wantDark = resolveDarkIcon(appContext, themeMode)
        val targetAlias = resolveAliasName(wantDark, gender)
        val pm = appContext.packageManager

        val states = ALL_ALIASES.associateWith { alias ->
            val component = ComponentName(appContext.packageName, alias)
            when (pm.getComponentEnabledSetting(component)) {
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> true
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED -> false
                else -> alias == ALIAS_DARK // Manifest default enables LauncherDark only
            }
        }

        val alreadySynced = ALL_ALIASES.all { alias ->
            states[alias] == (alias == targetAlias)
        }
        if (alreadySynced) return

        runCatching {
            // Enable the target alias first so there is never a gap with zero launcher entries.
            pm.setComponentEnabledSetting(
                ComponentName(appContext.packageName, targetAlias),
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                PackageManager.DONT_KILL_APP
            )
            ALL_ALIASES.filter { it != targetAlias }.forEach { alias ->
                if (states[alias] == true) {
                    pm.setComponentEnabledSetting(
                        ComponentName(appContext.packageName, alias),
                        PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                        PackageManager.DONT_KILL_APP
                    )
                }
            }
        }
    }
}
