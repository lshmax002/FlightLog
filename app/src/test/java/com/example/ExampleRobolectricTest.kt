package com.example

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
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
        composeRule.onNodeWithTag("stopwatch_pause_button").assertExists()
    }

    @Test
    fun batchEditAndDetailScreens_renderFlowRowsWithoutCrash() {
        composeRule.mainClock.autoAdvance = false
        val entry = sampleEntry()
        var hiddenToggled: Boolean? = null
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
                    onDeleteConfirm = {},
                    onToggleHiddenFromRecent = { _, hidden -> hiddenToggled = hidden }
                )
            }
        }
        composeRule.mainClock.advanceTimeBy(1_200)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("detail_toggle_recent_visibility_button")
            .assertExists()
            .performSemanticsAction(SemanticsActions.OnClick)
        assertEquals(true, hiddenToggled)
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

    @Test
    fun widgetThemeHelper_reapplyFromFemalePinkToMaleFollowSystem_restoresMaleStyle() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val parent = android.widget.FrameLayout(context)
        val barIds = intArrayOf(
            R.id.widget_bar_0, R.id.widget_bar_1, R.id.widget_bar_2,
            R.id.widget_bar_3, R.id.widget_bar_4, R.id.widget_bar_5, R.id.widget_bar_6
        )
        val valIds = intArrayOf(
            R.id.widget_bar_val_0, R.id.widget_bar_val_1, R.id.widget_bar_val_2,
            R.id.widget_bar_val_3, R.id.widget_bar_val_4, R.id.widget_bar_val_5, R.id.widget_bar_val_6
        )
        val dayIds = intArrayOf(
            R.id.widget_bar_day_0, R.id.widget_bar_day_1, R.id.widget_bar_day_2,
            R.id.widget_bar_day_3, R.id.widget_bar_day_4, R.id.widget_bar_day_5, R.id.widget_bar_day_6
        )

        for (size in com.example.widget.WidgetSize.entries) {
            val femaleViews = android.widget.RemoteViews(context.packageName, size.layoutRes)
            com.example.widget.WidgetThemeHelper.applyWidgetTheme(
                context = context,
                views = femaleViews,
                size = size,
                isDarkOverride = false,
                timerRunning = false,
                isPaused = false,
                barViewIds = barIds,
                barValIds = valIds,
                barDayIds = dayIds,
                isFemale = true
            )
            val view = femaleViews.apply(context, parent)

            // Switch back to Male + FOLLOW_SYSTEM (isDarkOverride = null) via reapply (recycled AppWidgetHostView)
            val maleViews = android.widget.RemoteViews(context.packageName, size.layoutRes)
            com.example.widget.WidgetThemeHelper.applyWidgetTheme(
                context = context,
                views = maleViews,
                size = size,
                isDarkOverride = null,
                timerRunning = false,
                isPaused = false,
                barViewIds = barIds,
                barValIds = valIds,
                barDayIds = dayIds,
                isFemale = false
            )
            maleViews.reapply(context, view)

            val rootBg = view.findViewById<android.view.View>(R.id.widget_root).background
            val topGrad = when (rootBg) {
                is android.graphics.drawable.GradientDrawable -> rootBg
                is android.graphics.drawable.LayerDrawable -> rootBg.getDrawable(0) as android.graphics.drawable.GradientDrawable
                else -> throw AssertionError("Unexpected background drawable for $size: $rootBg")
            }
            val expectedBg = androidx.core.content.ContextCompat.getDrawable(
                context,
                if (size == com.example.widget.WidgetSize.W4X1) R.drawable.widget_bg_4x1_card else R.drawable.widget_bg_card
            )
            val expectedGrad = when (expectedBg) {
                is android.graphics.drawable.GradientDrawable -> expectedBg
                is android.graphics.drawable.LayerDrawable -> expectedBg.getDrawable(0) as android.graphics.drawable.GradientDrawable
                else -> throw AssertionError("Unexpected expected drawable for $size: $expectedBg")
            }
            assertEquals(
                "Root background gradient colors for $size must match Male XML drawable",
                expectedGrad.colors?.toList(),
                topGrad.colors?.toList()
            )
            val todayText = view.findViewById<android.widget.TextView>(R.id.widget_today_count)
            val expectedTodayColor = androidx.core.content.ContextCompat.getColor(
                context,
                if (size == com.example.widget.WidgetSize.W4X1 || size == com.example.widget.WidgetSize.W4X2) {
                    R.color.widget_text_today
                } else {
                    R.color.widget_text_primary
                }
            )
            assertEquals(
                "Today text color for $size must match Male XML color",
                expectedTodayColor,
                todayText.currentTextColor
            )
        }
    }

    @Test
    fun counterScreen_longPressRecent_hidesFromRecentAndAllowsRestore() {
        composeRule.mainClock.autoAdvance = false
        val now = System.currentTimeMillis()
        var entries by mutableStateOf(
            listOf(
                FlightEntry(id = "r1", occurredAtMillis = now - 60_000L),
                FlightEntry(id = "r2", occurredAtMillis = now - 120_000L)
            )
        )
        composeRule.setContent {
            FlightLogTheme(themeMode = ThemeMode.DARK) {
                CounterScreen(
                    entriesState = UiState.Success(entries),
                    intervalMap = mapOf("r1" to 60_000L, "r2" to null),
                    preferences = samplePrefs(),
                    isMutating = false,
                    stopwatchStartMillis = null,
                    pulseTrigger = 0,
                    onQuickAdd = {},
                    onOpenDetailedAdd = {},
                    onStartStopwatch = {},
                    onStopStopwatch = {},
                    onEntryClick = {},
                    onToggleFavorite = {},
                    onViewAllHistory = {},
                    onRetry = {},
                    onHideFromRecent = { targetId ->
                        entries = entries.map { if (it.id == targetId) it.copy(hiddenFromRecent = true) else it }
                    },
                    onUnhideAllRecent = {
                        entries = entries.map { it.copy(hiddenFromRecent = false) }
                    }
                )
            }
        }
        composeRule.mainClock.advanceTimeBy(500)
        composeRule.waitForIdle()

        // Long-press first recent card -> confirmation dialog appears
        composeRule.onNodeWithTag("entry_card_r1")
            .performScrollTo()
            .performTouchInput { longClick() }
        composeRule.mainClock.advanceTimeBy(300)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("hide_recent_confirm_dialog").assertExists()

        // Confirm hide -> r1 removed from Recent, r2 remains, restore button appears, all entries preserved
        composeRule.onNodeWithTag("confirm_hide_recent_button").performClick()
        composeRule.mainClock.advanceTimeBy(400)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("entry_card_r1").assertDoesNotExist()
        composeRule.onNodeWithTag("entry_card_r2").assertExists()
        composeRule.onNodeWithTag("restore_hidden_recent_button").performScrollTo().assertExists()
        assertEquals(2, entries.size)
        assertTrue(entries.first { it.id == "r1" }.hiddenFromRecent)

        // Hide r2 as well -> all-hidden card appears instead of "尚未起飞"
        composeRule.onNodeWithTag("entry_card_r2")
            .performScrollTo()
            .performTouchInput { longClick() }
        composeRule.mainClock.advanceTimeBy(300)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("confirm_hide_recent_button").performClick()
        composeRule.mainClock.advanceTimeBy(400)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("recent_all_hidden_card").performScrollTo().assertExists()

        // Restore all -> both cards visible again
        composeRule.onNodeWithTag("restore_all_recent_button").performScrollTo().performClick()
        composeRule.mainClock.advanceTimeBy(400)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("entry_card_r1").assertExists()
        composeRule.onNodeWithTag("entry_card_r2").assertExists()
    }
}
