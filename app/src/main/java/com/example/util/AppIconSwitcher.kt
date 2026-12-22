package com.example.util

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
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

    internal data class ComponentStateChange(
        val alias: String,
        val newState: Int
    )

    internal fun resolveAliasName(isDark: Boolean, gender: UserGender): String = when (gender) {
        UserGender.FEMALE -> if (isDark) ALIAS_FEMALE_DARK else ALIAS_FEMALE_LIGHT
        UserGender.MALE -> if (isDark) ALIAS_DARK else ALIAS_LIGHT
    }

    /**
     * Builds the minimal ordered list of component state transitions: target alias enabled first
     * (when not already enabled), followed by disabling only currently enabled conflicting aliases.
     * Returns an empty list when the launcher state is already in sync.
     */
    internal fun buildComponentUpdates(
        targetAlias: String,
        currentStates: Map<String, Boolean>
    ): List<ComponentStateChange> {
        val updates = ArrayList<ComponentStateChange>(2)
        if (currentStates[targetAlias] != true) {
            updates.add(
                ComponentStateChange(
                    alias = targetAlias,
                    newState = PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                )
            )
        }
        ALL_ALIASES.forEach { alias ->
            if (alias != targetAlias && currentStates[alias] == true) {
                updates.add(
                    ComponentStateChange(
                        alias = alias,
                        newState = PackageManager.COMPONENT_ENABLED_STATE_DISABLED
                    )
                )
            }
        }
        return updates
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
        val pkgName = appContext.packageName

        val states = ALL_ALIASES.associateWith { alias ->
            val component = ComponentName(pkgName, alias)
            when (pm.getComponentEnabledSetting(component)) {
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> true
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED -> false
                else -> alias == ALIAS_DARK // Manifest default enables LauncherDark only
            }
        }

        val updates = buildComponentUpdates(targetAlias, states)
        if (updates.isEmpty()) return

        // On Android 13+ commit all alias flips in a single atomic PackageManager transaction so
        // launchers never observe a transient state with 0 or 2 simultaneously active icons.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val batchedOk = runCatching {
                val settings = updates.map { change ->
                    PackageManager.ComponentEnabledSetting(
                        ComponentName(pkgName, change.alias),
                        change.newState,
                        PackageManager.DONT_KILL_APP
                    )
                }
                pm.setComponentEnabledSettings(settings)
            }.isSuccess
            if (batchedOk) return
        }

        runCatching {
            updates.forEach { change ->
                pm.setComponentEnabledSetting(
                    ComponentName(pkgName, change.alias),
                    change.newState,
                    PackageManager.DONT_KILL_APP
                )
            }
        }
    }
}
