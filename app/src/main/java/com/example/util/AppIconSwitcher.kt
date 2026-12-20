package com.example.util

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration
import com.example.model.ThemeMode

/**
 * Switches the home-screen launcher icon between dark and light activity aliases
 * to match the in-app [ThemeMode] without killing the running app session.
 */
object AppIconSwitcher {
    private const val ALIAS_DARK = "com.example.LauncherDark"
    private const val ALIAS_LIGHT = "com.example.LauncherLight"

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
        val appContext = context.applicationContext
        val wantDark = resolveDarkIcon(appContext, themeMode)
        val pm = appContext.packageManager
        val darkComponent = ComponentName(appContext.packageName, ALIAS_DARK)
        val lightComponent = ComponentName(appContext.packageName, ALIAS_LIGHT)

        val darkEnabled = when (pm.getComponentEnabledSetting(darkComponent)) {
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> true
            PackageManager.COMPONENT_ENABLED_STATE_DISABLED -> false
            else -> true // Manifest default for LauncherDark is android:enabled="true"
        }
        val lightEnabled = when (pm.getComponentEnabledSetting(lightComponent)) {
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> true
            PackageManager.COMPONENT_ENABLED_STATE_DISABLED -> false
            else -> false // Manifest default for LauncherLight is android:enabled="false"
        }

        if (darkEnabled == wantDark && lightEnabled == !wantDark) return

        val enableComponent = if (wantDark) darkComponent else lightComponent
        val disableComponent = if (wantDark) lightComponent else darkComponent

        runCatching {
            // Enable the target alias first so there is never a gap with zero launcher entries.
            pm.setComponentEnabledSetting(
                enableComponent,
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                PackageManager.DONT_KILL_APP
            )
            pm.setComponentEnabledSetting(
                disableComponent,
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                PackageManager.DONT_KILL_APP
            )
        }
    }
}
