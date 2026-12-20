package com.example

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ApplicationProvider
import com.example.model.DurationReferenceGroup
import com.example.model.FlightEntry
import com.example.model.HistoryRangeFilter
import com.example.model.MoodTag
import com.example.model.ThemeMode
import com.example.model.TrendPeriodMode
import com.example.model.UiState
import com.example.model.UserPreferences
import com.example.model.WidgetThemeMode
import com.example.ui.components.BatchEditSheet
import com.example.ui.components.EntryEditorSheet
import com.example.ui.components.LocalLiquidBackdrop
import com.example.ui.components.PinLockScreen
import com.example.ui.screens.CounterScreen
import com.example.ui.screens.EntryDetailScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TrendsScreen
import com.example.ui.screens.WelcomeOnboardingScreen
import com.example.ui.theme.FlightLogTheme
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp-xxhdpi")
class ExampleRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun samplePrefs(dark: Boolean = true) = UserPreferences(
        loaded = true,
        hasCompletedOnboarding = true,
        themeMode = if (dark) ThemeMode.DARK else ThemeMode.LIGHT
    )

    private fun sampleEntry() = FlightEntry(
        id = "e1",
        occurredAtMillis = System.currentTimeMillis() - 3_600_000L,
        durationMinutes = 12,
        mood = MoodTag.entries.take(2).joinToString(",") { it.name },
        intensity = 3,
        note = "test",
        isFavorite = false
    )

    @Test
    fun `read string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertTrue("Expected non-blank app_name", appName.isNotBlank())
    }

    @Test
    fun settingsScreen_rendersWithBackdropAndDialogs() {
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            FlightLogTheme(themeMode = ThemeMode.DARK) {
                val backdrop = rememberLayerBackdrop()
                Box(Modifier.fillMaxSize()) {
                    Box(Modifier.fillMaxSize().layerBackdrop(backdrop))
                    CompositionLocalProvider(LocalLiquidBackdrop provides backdrop) {
                        SettingsScreen(
                            preferences = samplePrefs(),
                            isMutating = false,
                            onBack = {},
                            onNicknameChange = {},
                            onReferenceGroupChange = {},
                            onThemeChange = {},
                            onWeeklyGoalChange = {},
                            onQuietGoalChange = {},
                            onScreenSecureChange = {},
                            onWidgetHideNumbersChange = {},
                            onKeepStartFixedChange = {},
                            onVerifyPin = { false },
                            onSavePin = { true },
                            onDisablePin = {},
                            onLockNow = {},
                            onEnableShieldNow = {},
                            onClearAllEntries = {},
                            onShowMessage = {}
                        )
                    }
                }
            }
        }
        composeRule.mainClock.advanceTimeBy(500)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_back_button").assertExists()
        composeRule.onNodeWithTag("settings_nickname_row").performScrollTo().performClick()
        composeRule.mainClock.advanceTimeBy(250)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("nickname_dialog_input").assertExists()
    }

    @Test
    fun settingsScreen_appearanceCard_controlsAppAndWidgetThemesWithFollowAppSwitch() {
        composeRule.mainClock.autoAdvance = false
        var prefs by mutableStateOf(
            samplePrefs(dark = true).copy(widgetThemeMode = WidgetThemeMode.FOLLOW_APP)
        )
        composeRule.setContent {
            FlightLogTheme(themeMode = prefs.themeMode) {
                val backdrop = rememberLayerBackdrop()
                Box(Modifier.fillMaxSize()) {
                    Box(Modifier.fillMaxSize().layerBackdrop(backdrop))
                    CompositionLocalProvider(LocalLiquidBackdrop provides backdrop) {
                        SettingsScreen(
                            preferences = prefs,
                            isMutating = false,
                            onBack = {},
                            onNicknameChange = {},
                            onReferenceGroupChange = {},
                            onThemeChange = { mode -> prefs = prefs.copy(themeMode = mode) },
                            onWeeklyGoalChange = {},
                            onQuietGoalChange = {},
                            onScreenSecureChange = {},
                            onWidgetHideNumbersChange = {},
                            onWidgetThemeChange = { mode -> prefs = prefs.copy(widgetThemeMode = mode) },
                            onKeepStartFixedChange = {},
                            onVerifyPin = { false },
                            onSavePin = { true },
                            onDisablePin = {},
                            onLockNow = {},
                            onEnableShieldNow = {},
                            onClearAllEntries = {},
                            onShowMessage = {}
                        )
                    }
                }
            }
        }
        composeRule.mainClock.advanceTimeBy(400)
        composeRule.waitForIdle()

        // Scroll to Appearance section & verify App Theme + disabled Widget Theme slider
        composeRule.onNodeWithTag("theme_mode_light").performScrollTo().assertIsEnabled()
        composeRule.onNodeWithTag("widget_theme_dark").performScrollTo().assertIsNotEnabled()
        composeRule.onNodeWithTag("widget_theme_light").assertIsNotEnabled()
        composeRule.onNodeWithTag("widget_theme_follow_system").assertIsNotEnabled()

        // Turn off "Follow App Theme" switch -> unlocks manual widget theme selection
        composeRule.onNodeWithTag("switch_widget_follow_app").performScrollTo().performClick()
        composeRule.mainClock.advanceTimeBy(300)
        composeRule.waitForIdle()
        assertEquals(WidgetThemeMode.FOLLOW_SYSTEM, prefs.widgetThemeMode)
        composeRule.onNodeWithTag("widget_theme_dark").performScrollTo().assertIsEnabled().performClick()
        composeRule.mainClock.advanceTimeBy(300)
        composeRule.waitForIdle()
        assertEquals(WidgetThemeMode.DARK, prefs.widgetThemeMode)

        // Toggle Follow-App ON again -> locks slider; turning OFF restores remembered DARK
        composeRule.onNodeWithTag("switch_widget_follow_app").performScrollTo().performClick()
        composeRule.mainClock.advanceTimeBy(300)
        composeRule.waitForIdle()
        assertEquals(WidgetThemeMode.FOLLOW_APP, prefs.widgetThemeMode)
        composeRule.onNodeWithTag("widget_theme_dark").assertIsNotEnabled()

        composeRule.onNodeWithTag("switch_widget_follow_app").performScrollTo().performClick()
        composeRule.mainClock.advanceTimeBy(300)
        composeRule.waitForIdle()
        assertEquals(WidgetThemeMode.DARK, prefs.widgetThemeMode)
    }

    @Test
    fun entryEditorSheet_manualBackfill_rendersGuardDialogAndSaves() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        var saved = false
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            FlightLogTheme(themeMode = ThemeMode.DARK) {
                val backdrop = rememberLayerBackdrop()
                CompositionLocalProvider(LocalLiquidBackdrop provides backdrop) {
                    EntryEditorSheet(
                        editingEntry = null,
                        prefilledDurationMinutes = null,
                        fromStopwatch = false,
                        stopwatchElapsedSeconds = null,
                        isSaving = false,
                        onDismiss = {},
                        onSave = { _, _ -> saved = true }
                    )
                }
            }
        }
        composeRule.mainClock.advanceTimeBy(500)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("editor_close_button").assertExists().performClick()
        composeRule.mainClock.advanceTimeBy(300)
        composeRule.waitForIdle()
        composeRule.onNodeWithText(context.getString(R.string.editor_discard_keep))
            .assertExists()
            .performClick()
        composeRule.mainClock.advanceTimeBy(300)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("editor_mood_${MoodTag.entries.first().name.lowercase()}")
            .performScrollTo()
            .performClick()
        composeRule.onNodeWithTag("editor_save_button").performScrollTo().performClick()
        composeRule.mainClock.advanceTimeBy(200)
        composeRule.waitForIdle()
        assertTrue("Expected onSave callback to fire", saved)
    }

    @Test
    fun entryEditorSheet_fromStopwatch_rendersDebriefAndSaves() {
        var saved = false
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            FlightLogTheme(themeMode = ThemeMode.DARK) {
                EntryEditorSheet(
                    editingEntry = null,
                    prefilledDurationMinutes = 2,
                    fromStopwatch = true,
                    stopwatchElapsedSeconds = 125,
                    nickname = "测试",
                    referenceGroup = DurationReferenceGroup.GLOBAL,
                    isSaving = false,
                    onDismiss = {},
                    onSave = { _, _ -> saved = true }
                )
            }
        }
        composeRule.mainClock.advanceTimeBy(500)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("flight_debrief_card").assertExists()
        composeRule.onNodeWithTag("debrief_shuffle_button").performClick()
        composeRule.onNodeWithTag("editor_save_button").performScrollTo().performClick()
        composeRule.mainClock.advanceTimeBy(200)
        composeRule.waitForIdle()
        assertTrue("Expected stopwatch onSave callback to fire", saved)
    }

    @Test
    fun counterScreen_rendersAndTriggersBackfillAndStopTimer() {
        var detailedClicked = false
        var stopClicked = false
        composeRule.mainClock.autoAdvance = false
        val entries = listOf(sampleEntry())
        val intervals = mapOf("e1" to null)
        composeRule.setContent {
            FlightLogTheme(themeMode = ThemeMode.DARK) {
                CounterScreen(
                    entriesState = UiState.Success(entries),
                    intervalMap = intervals,
                    preferences = samplePrefs(),
                    isMutating = false,
                    stopwatchStartMillis = System.currentTimeMillis() - 65_000L,
                    pulseTrigger = 0,
                    onQuickAdd = {},
                    onOpenDetailedAdd = { detailedClicked = true },
                    onStartStopwatch = {},
                    onStopStopwatch = { stopClicked = true },
                    onEntryClick = {},
                    onToggleFavorite = {},
                    onViewAllHistory = {},
                    onRetry = {}
                )
            }
        }
        composeRule.mainClock.advanceTimeBy(500)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("stopwatch_button").assertExists().performClick()
        assertTrue("Expected stop stopwatch callback", stopClicked)
        composeRule.onNodeWithTag("detailed_add_button").assertExists()
    }

    @Test
    fun batchEditAndDetailScreens_renderFlowRowsWithoutCrash() {
        composeRule.mainClock.autoAdvance = false
        val entry = sampleEntry()
        composeRule.setContent {
            FlightLogTheme(themeMode = ThemeMode.LIGHT) {
                EntryDetailScreen(
                    entry = entry,
                    allEntries = listOf(entry),
                    referenceGroup = DurationReferenceGroup.GLOBAL,
                    intervalMillis = 1_800_000L,
                    isMutating = false,
                    onBack = {},
                    onToggleFavorite = {},
                    onEditClick = {},
                    onDeleteConfirm = {}
                )
            }
        }
        composeRule.mainClock.advanceTimeBy(500)
        composeRule.waitForIdle()
    }

    @Test
    fun batchEditSheet_rendersWithoutCrash() {
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            FlightLogTheme(themeMode = ThemeMode.LIGHT) {
                BatchEditSheet(
                    selectedCount = 2,
                    isSaving = false,
                    onDismiss = {},
                    onApply = {}
                )
            }
        }
        composeRule.mainClock.advanceTimeBy(500)
        composeRule.waitForIdle()
    }

    @Test
    fun historyAndTrendsAndNavHost_renderAndNavigateWithoutCrash() {
        composeRule.mainClock.autoAdvance = false
        val entry = sampleEntry()
        lateinit var navigateToSettings: () -> Unit
        lateinit var navigateToTrends: () -> Unit
        composeRule.setContent {
            FlightLogTheme(themeMode = ThemeMode.DARK) {
                val navController = rememberNavController()
                navigateToSettings = { navController.navigate("settings") }
                navigateToTrends = { navController.navigate("trends") }
                NavHost(navController = navController, startDestination = "history") {
                    composable("history") {
                        HistoryScreen(
                            entriesState = UiState.Success(listOf(entry)),
                            intervalMap = mapOf("e1" to null),
                            rangeFilter = HistoryRangeFilter.ALL,
                            moodFilter = emptySet(),
                            favoritesOnly = false,
                            selectedDayKey = null,
                            selectedDayMillis = null,
                            calendarExpanded = false,
                            calendarMonthOffset = 0,
                            isMutating = false,
                            onRangeChange = {},
                            onMoodToggle = {},
                            onToggleFavoritesOnly = {},
                            onSelectDay = { _, _ -> },
                            onToggleCalendar = {},
                            onStepCalendarMonth = {},
                            onClearFilters = {},
                            onEntryClick = {},
                            onToggleFavorite = {},
                            onSwipeDelete = {},
                            onBatchUpdate = { _, _, done -> done() },
                            onBatchDelete = { _, done -> done() },
                            onAddEntryClick = {},
                            onRetry = {}
                        )
                    }
                    composable("trends") {
                        TrendsScreen(
                            entriesState = UiState.Success(listOf(entry)),
                            mode = TrendPeriodMode.WEEK,
                            periodOffset = 0,
                            onModeChange = {},
                            onStepPeriod = {},
                            onResetPeriod = {},
                            onJumpToDayHistory = { _, _ -> },
                            onRetry = {}
                        )
                    }
                    composable("settings") {
                        SettingsScreen(
                            preferences = samplePrefs(dark = false),
                            isMutating = false,
                            onBack = { navController.popBackStack() },
                            onNicknameChange = {},
                            onReferenceGroupChange = {},
                            onThemeChange = {},
                            onWeeklyGoalChange = {},
                            onQuietGoalChange = {},
                            onScreenSecureChange = {},
                            onWidgetHideNumbersChange = {},
                            onKeepStartFixedChange = {},
                            onVerifyPin = { false },
                            onSavePin = { true },
                            onDisablePin = {},
                            onLockNow = {},
                            onEnableShieldNow = {},
                            onClearAllEntries = {},
                            onShowMessage = {}
                        )
                    }
                }
            }
        }
        composeRule.mainClock.advanceTimeBy(500)
        composeRule.waitForIdle()
        composeRule.runOnUiThread { navigateToTrends() }
        composeRule.mainClock.advanceTimeBy(500)
        composeRule.waitForIdle()
        composeRule.runOnUiThread { navigateToSettings() }
        composeRule.mainClock.advanceTimeBy(500)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_back_button").assertExists().performClick()
        composeRule.mainClock.advanceTimeBy(500)
        composeRule.waitForIdle()
    }

    @Test
    fun pinLockAndOnboarding_renderWithoutCrash() {
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            FlightLogTheme(themeMode = ThemeMode.DARK) {
                PinLockScreen(
                    nickname = "测试",
                    onVerify = { false },
                    onUnlocked = {}
                )
            }
        }
        composeRule.mainClock.advanceTimeBy(500)
        composeRule.waitForIdle()
        composeRule.onNodeWithText("1").assertExists().performClick()
    }

    @Test
    fun welcomeOnboarding_rendersWithoutCrash() {
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            FlightLogTheme(themeMode = ThemeMode.LIGHT) {
                WelcomeOnboardingScreen(onComplete = { _, _, _, _ -> })
            }
        }
        composeRule.mainClock.advanceTimeBy(500)
        composeRule.waitForIdle()
    }
}
