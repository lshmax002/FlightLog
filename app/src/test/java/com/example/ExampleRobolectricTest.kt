package com.example

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ApplicationProvider
import com.example.domain.DateTimeUtils
import com.example.domain.FlightStatsCalculator
import com.example.model.DurationReferenceGroup
import com.example.model.FlightEntry
import com.example.model.HistoryRangeFilter
import com.example.model.MoodTag
import com.example.model.ThemeMode
import com.example.model.TrendPeriodMode
import com.example.model.UiState
import com.example.model.UserPreferences
import com.example.model.WidgetThemeMode
import com.example.ui.components.BADGE_GYRO_DEADZONE_RAD
import com.example.ui.components.BADGE_GYRO_MAX_TILT_DEG
import com.example.ui.components.BadgeTiltXKey
import com.example.ui.components.BadgeTiltYKey
import com.example.ui.components.BatchEditSheet
import com.example.ui.components.DissolveProgressKey
import com.example.ui.components.EntryEditorSheet
import com.example.ui.components.FlightBadgeEasterEggDialog
import com.example.ui.components.LocalLiquidBackdrop
import com.example.ui.components.OrbitalTakeoffDial
import com.example.ui.components.PinLockScreen
import com.example.ui.components.RocketEasterEggState
import com.example.ui.components.RocketLaunchOverlay
import com.example.ui.components.mapGyroDeltaToTiltDeg
import com.example.ui.components.rememberRocketEasterEggState
import com.example.model.UserGender
import com.example.ui.screens.CounterScreen
import com.example.ui.screens.EntryDetailScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TrendsScreen
import com.example.ui.screens.WelcomeOnboardingScreen
import com.example.ui.theme.FlightLogTheme
import com.example.util.AppDispatchers
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import kotlin.math.abs
import kotlinx.coroutines.runBlocking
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
        composeRule.onNodeWithTag("settings_list").performScrollToIndex(1)
        pumpFrames(96L)
        composeRule.onNodeWithTag("settings_nickname_row").performClick()
        pumpFrames(256L)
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
        composeRule.onNodeWithTag("settings_list").performScrollToIndex(6)
        pumpFrames(160L)
        composeRule.onNodeWithTag("theme_mode_light").assertIsEnabled()
        composeRule.onNodeWithTag("widget_theme_dark").assertIsNotEnabled()
        composeRule.onNodeWithTag("widget_theme_light").assertIsNotEnabled()
        composeRule.onNodeWithTag("widget_theme_follow_system").assertIsNotEnabled()

        // Turn off "Follow App Theme" switch -> unlocks manual widget theme selection
        composeRule.onNodeWithTag("switch_widget_follow_app").performClick()
        pumpFrames(300L)
        assertEquals(WidgetThemeMode.FOLLOW_SYSTEM, prefs.widgetThemeMode)
        composeRule.onNodeWithTag("widget_theme_dark").assertIsEnabled().performClick()
        pumpFrames(300L)
        assertEquals(WidgetThemeMode.DARK, prefs.widgetThemeMode)

        // Toggle Follow-App ON again -> locks slider; turning OFF restores remembered DARK
        composeRule.onNodeWithTag("switch_widget_follow_app").performClick()
        pumpFrames(300L)
        assertEquals(WidgetThemeMode.FOLLOW_APP, prefs.widgetThemeMode)
        composeRule.onNodeWithTag("widget_theme_dark").assertIsNotEnabled()

        composeRule.onNodeWithTag("switch_widget_follow_app").performClick()
        pumpFrames(300L)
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

    private fun dissolveProgress(id: String): Float =
        composeRule.onNodeWithTag("dissolve_container_$id", useUnmergedTree = true)
            .fetchSemanticsNode()
            .config[DissolveProgressKey]

    private fun pumpFrames(totalMs: Long, stepMs: Long = 32L) {
        var remaining = totalMs
        while (remaining > 0L) {
            val step = minOf(stepMs, remaining)
            composeRule.mainClock.advanceTimeBy(step)
            composeRule.waitForIdle()
            remaining -= step
        }
    }

    @Test
    fun counterScreen_recentHoldToDissolve_handlesTapScrollStarRewindAndComplete() {
        composeRule.mainClock.autoAdvance = false
        val now = System.currentTimeMillis()
        var entries by mutableStateOf(
            listOf(
                FlightEntry(id = "r1", occurredAtMillis = now - 60_000L),
                FlightEntry(id = "r2", occurredAtMillis = now - 120_000L),
                FlightEntry(id = "r3", occurredAtMillis = now - 180_000L),
                FlightEntry(id = "r4", occurredAtMillis = now - 240_000L)
            )
        )
        val clickedIds = mutableListOf<String>()
        val favToggledIds = mutableListOf<String>()
        val hiddenIds = mutableListOf<String>()

        composeRule.setContent {
            FlightLogTheme(themeMode = ThemeMode.DARK) {
                CounterScreen(
                    entriesState = UiState.Success(entries),
                    intervalMap = mapOf("r1" to 60_000L, "r2" to 60_000L, "r3" to 60_000L, "r4" to null),
                    preferences = samplePrefs(),
                    isMutating = false,
                    stopwatchStartMillis = null,
                    pulseTrigger = 0,
                    onQuickAdd = {},
                    onOpenDetailedAdd = {},
                    onStartStopwatch = {},
                    onStopStopwatch = {},
                    onEntryClick = { clickedIds += it },
                    onToggleFavorite = { favToggledIds += it },
                    onViewAllHistory = {},
                    onRetry = {},
                    onHideFromRecent = { targetId ->
                        hiddenIds += targetId
                        entries = entries.map { if (it.id == targetId) it.copy(hiddenFromRecent = true) else it }
                    },
                    onUnhideAllRecent = {
                        entries = entries.map { it.copy(hiddenFromRecent = false) }
                    },
                    onUnhideSelectedRecent = { chosenIds ->
                        entries = entries.map { if (it.id in chosenIds) it.copy(hiddenFromRecent = false) else it }
                    }
                )
            }
        }
        pumpFrames(400L)

        // 1. Short tap opens entry without dissolving or hiding
        composeRule.onNodeWithTag("entry_card_r1").performScrollTo()
        composeRule.onNodeWithTag("entry_card_r1").performTouchInput { down(Offset(width * 0.35f, centerY)) }
        pumpFrames(90L)
        composeRule.onNodeWithTag("entry_card_r1").performTouchInput { up() }
        pumpFrames(100L)
        assertEquals(listOf("r1"), clickedIds)
        assertEquals(0f, dissolveProgress("r1"), 0.001f)
        assertTrue(hiddenIds.isEmpty())

        // 2. Vertical drag/scroll on card cancels cleanly without click or dissolve
        composeRule.onNodeWithTag("entry_card_r1").performTouchInput {
            down(Offset(width * 0.35f, centerY))
            moveBy(Offset(0f, -80f))
        }
        pumpFrames(300L)
        composeRule.onNodeWithTag("entry_card_r1").performTouchInput { up() }
        pumpFrames(100L)
        assertEquals(1, clickedIds.size)
        assertEquals(0f, dissolveProgress("r1"), 0.001f)
        assertTrue(hiddenIds.isEmpty())

        // 3. Holding on trailing favorite star never dissolves the card
        composeRule.onNodeWithTag("entry_fav_r1", useUnmergedTree = true).performTouchInput { down(center) }
        pumpFrames(450L)
        composeRule.onNodeWithTag("entry_fav_r1", useUnmergedTree = true).performTouchInput { up() }
        pumpFrames(100L)
        assertEquals(0f, dissolveProgress("r1"), 0.001f)
        assertTrue(hiddenIds.isEmpty())

        // 4. Holding card for ~1.1s dissolves partway, then releasing rewinds cleanly back to 0 without hiding
        composeRule.onNodeWithTag("entry_card_r1").performScrollTo()
        composeRule.onNodeWithTag("entry_card_r1").performTouchInput { down(Offset(width * 0.35f, centerY)) }
        pumpFrames(1250L)
        val midProgress = dissolveProgress("r1")
        assertTrue("Expected partial dissolve in (0.25, 0.85), got $midProgress", midProgress in 0.25f..0.85f)
        composeRule.onNodeWithTag("hide_recent_confirm_dialog").assertDoesNotExist()

        // Lift finger before 2s -> rewinds back to 0 and never hides
        composeRule.onNodeWithTag("entry_card_r1").performTouchInput { up() }
        pumpFrames(1200L)
        assertEquals(0f, dissolveProgress("r1"), 0.002f)
        assertTrue(hiddenIds.isEmpty())

        // 5. Re-hold mid-rewind and hold through 2s completion -> hides r1 once and backfills r4
        composeRule.onNodeWithTag("entry_card_r1").performTouchInput { down(Offset(width * 0.35f, centerY)) }
        pumpFrames(900L)
        assertTrue("Expected dissolve active before rewind", dissolveProgress("r1") > 0.15f)
        composeRule.onNodeWithTag("entry_card_r1").performTouchInput { up() }
        pumpFrames(160L)
        val partwayRewound = dissolveProgress("r1")
        assertTrue("Expected mid-rewind progress > 0, got $partwayRewound", partwayRewound > 0.05f)

        // Put finger back down mid-rewind and hold until completion
        composeRule.onNodeWithTag("entry_card_r1").performTouchInput { down(Offset(width * 0.35f, centerY)) }
        pumpFrames(2600L)
        assertEquals(listOf("r1"), hiddenIds)
        composeRule.onNodeWithTag("entry_card_r1").assertDoesNotExist()
        // Finger still held slightly after r1 removed -> underlying r2 must NOT start dissolving
        pumpFrames(350L)
        composeRule.onNodeWithTag("entry_card_r2").performTouchInput { up() }
        pumpFrames(60L)
        assertEquals(0f, dissolveProgress("r2"), 0.001f)
        // r4 backfills into the 3-item Recent window
        composeRule.onNodeWithTag("entry_card_r4").performScrollTo().assertExists()
        composeRule.onNodeWithTag("restore_hidden_recent_button").assertDoesNotExist()

        // 6. Dissolve remaining r2, r3, r4 -> all-hidden card appears, then restore brings back top 3
        for (id in listOf("r2", "r3", "r4")) {
            composeRule.onNodeWithTag("entry_card_$id").performScrollTo()
            composeRule.onNodeWithTag("entry_card_$id").performTouchInput { down(Offset(width * 0.35f, centerY)) }
            pumpFrames(2500L)
            composeRule.onRoot().performTouchInput { up() }
            pumpFrames(60L)
        }
        composeRule.onNodeWithTag("recent_all_hidden_card").performScrollTo().assertExists()
        composeRule.onNodeWithTag("restore_all_recent_button").performScrollTo().performClick()
        pumpFrames(200L)
        composeRule.onNodeWithTag("restore_recent_dialog").assertExists()
        composeRule.onNodeWithTag("restore_recent_confirm_button").assertIsNotEnabled()
        composeRule.onNodeWithTag("restore_recent_option_r1").performClick()
        pumpFrames(32L)
        composeRule.onNodeWithTag("restore_recent_option_r2").performClick()
        pumpFrames(32L)
        composeRule.onNodeWithTag("restore_recent_option_r3").performClick()
        pumpFrames(32L)
        // Attempting a 4th selection is capped at 3
        composeRule.onNodeWithTag("restore_recent_option_r4").performClick()
        pumpFrames(32L)
        composeRule.onNodeWithTag("restore_recent_option_r4").assertIsNotSelected()
        composeRule.onNodeWithTag("restore_recent_confirm_button").assertIsEnabled().performClick()
        pumpFrames(400L)
        composeRule.onNodeWithTag("restore_recent_dialog").assertDoesNotExist()
        composeRule.onNodeWithTag("entry_card_r1").performScrollTo().assertExists()
        composeRule.onNodeWithTag("entry_card_r2").assertExists()
        composeRule.onNodeWithTag("entry_card_r3").assertExists()
    }

    @Test
    fun counterScreen_restoreRecentDialog_filters24hHiddenAndCapsAtThree() {
        composeRule.mainClock.autoAdvance = false
        val now = System.currentTimeMillis()
        var entries by mutableStateOf(
            listOf(
                FlightEntry(id = "h1", occurredAtMillis = now - 60_000L, hiddenFromRecent = true, durationMinutes = 12),
                FlightEntry(id = "h2", occurredAtMillis = now - 120_000L, hiddenFromRecent = true, durationMinutes = 8),
                FlightEntry(id = "h3", occurredAtMillis = now - 180_000L, hiddenFromRecent = true, note = "微风"),
                FlightEntry(id = "h4", occurredAtMillis = now - 240_000L, hiddenFromRecent = true, isFavorite = true),
                FlightEntry(
                    id = "old_hidden",
                    occurredAtMillis = now - FlightStatsCalculator.RECENT_WINDOW_MILLIS - 120_000L,
                    hiddenFromRecent = true
                )
            )
        )
        val restoredBatches = mutableListOf<List<String>>()

        // Verify domain helper excludes >24h entries
        val domainFiltered = FlightStatsCalculator.hiddenRecentEntries(entries, now)
        assertEquals(listOf("h1", "h2", "h3", "h4"), domainFiltered.map { it.id })

        composeRule.setContent {
            FlightLogTheme(themeMode = ThemeMode.DARK) {
                CounterScreen(
                    entriesState = UiState.Success(entries),
                    intervalMap = mapOf("h1" to 60_000L, "h2" to 60_000L, "h3" to 60_000L, "h4" to null),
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
                    onUnhideSelectedRecent = { chosen ->
                        restoredBatches += chosen
                        entries = entries.map { if (it.id in chosen) it.copy(hiddenFromRecent = false) else it }
                    }
                )
            }
        }
        pumpFrames(300L)

        composeRule.onNodeWithTag("restore_all_recent_button").performScrollTo().performClick()
        pumpFrames(200L)

        composeRule.onNodeWithTag("restore_recent_dialog").assertExists()
        composeRule.onNodeWithTag("restore_recent_option_h1").assertExists()
        composeRule.onNodeWithTag("restore_recent_option_h2").assertExists()
        composeRule.onNodeWithTag("restore_recent_option_h3").assertExists()
        composeRule.onNodeWithTag("restore_recent_option_h4").assertExists()
        composeRule.onNodeWithTag("restore_recent_option_old_hidden").assertDoesNotExist()
        composeRule.onNodeWithTag("restore_recent_confirm_button").assertIsNotEnabled()

        // Pick 3, verify 4th is blocked, then swap h2 -> h4
        composeRule.onNodeWithTag("restore_recent_option_h1").performClick()
        pumpFrames(32L)
        composeRule.onNodeWithTag("restore_recent_option_h2").performClick()
        pumpFrames(32L)
        composeRule.onNodeWithTag("restore_recent_option_h3").performClick()
        pumpFrames(32L)
        composeRule.onNodeWithTag("restore_recent_option_h4").performClick()
        pumpFrames(32L)
        composeRule.onNodeWithTag("restore_recent_option_h4").assertIsNotSelected()
        composeRule.onNodeWithTag("restore_recent_option_h1").assertIsSelected()

        // Deselect h2 so h4 becomes selectable
        composeRule.onNodeWithTag("restore_recent_option_h2").performClick()
        pumpFrames(32L)
        composeRule.onNodeWithTag("restore_recent_option_h2").assertIsNotSelected()
        composeRule.onNodeWithTag("restore_recent_option_h4").performClick()
        pumpFrames(32L)
        composeRule.onNodeWithTag("restore_recent_option_h4").assertIsSelected()

        composeRule.onNodeWithTag("restore_recent_confirm_button").assertIsEnabled().performClick()
        pumpFrames(350L)

        assertEquals(listOf(listOf("h1", "h3", "h4")), restoredBatches)
        composeRule.onNodeWithTag("restore_recent_dialog").assertDoesNotExist()
        composeRule.onNodeWithTag("entry_card_h1").performScrollTo().assertExists()
        composeRule.onNodeWithTag("entry_card_h3").assertExists()
        composeRule.onNodeWithTag("entry_card_h4").assertExists()
        composeRule.onNodeWithTag("entry_card_h2").assertDoesNotExist()
    }

    @Test
    fun flightStatsCalculator_parallelParity_matchesSequentialAcrossLargeDataset() = runBlocking {
        val now = 1_750_000_000_000L
        val moods = MoodTag.entries
        val entries = (0 until 260).map { idx ->
            val occurredAt = now - idx * 5_400_000L - (idx % 7) * 900_000L
            FlightEntry(
                id = "p_$idx",
                occurredAtMillis = occurredAt,
                durationMinutes = 8 + (idx % 25),
                durationMillis = (8L + (idx % 25)) * 60_000L + (idx * 37L) % 1_000L,
                mood = "${moods[idx % moods.size].name},${moods[(idx + 1) % moods.size].name}",
                intensity = 1 + (idx % 5),
                isFavorite = idx % 3 == 0
            )
        }
        val todLabels = listOf("午夜", "凌晨", "上午", "下午", "夜晚")

        val seqDash = FlightStatsCalculator.computeDashboard(entries, now)
        val parDash = FlightStatsCalculator.computeDashboardParallel(entries, now)
        assertEquals(seqDash, parDash)

        val seqWeek = FlightStatsCalculator.computeTrendReport(entries, TrendPeriodMode.WEEK, 0, now, todLabels) { it.name }
        val parWeek = FlightStatsCalculator.computeTrendReportParallel(entries, TrendPeriodMode.WEEK, 0, now, todLabels) { it.name }
        assertEquals(seqWeek, parWeek)

        val seqMonth = FlightStatsCalculator.computeTrendReport(entries, TrendPeriodMode.MONTH, 0, now, todLabels) { it.name }
        val parMonth = FlightStatsCalculator.computeTrendReportParallel(entries, TrendPeriodMode.MONTH, 0, now, todLabels) { it.name }
        assertEquals(seqMonth, parMonth)

        // Verify DateTimeUtils day window cache stays exact across same-day and multi-day hops
        for (i in 0 until 40) {
            val t = now - i * 19_800_000L
            DateTimeUtils.withDayKeyAndStart(t) { key, start ->
                assertEquals(DateTimeUtils.dayKey(t), key)
                assertEquals(DateTimeUtils.startOfDay(t), start)
                assertTrue(t in start until (start + 90_000_000L))
            }
        }

        // Verify ordered chunk aggregation helper
        val aggregated = AppDispatchers.parallelAggregateChunked(
            items = entries,
            parallelThreshold = 64,
            mapSlice = { list, start, end ->
                var fav = 0
                val ids = ArrayList<String>(end - start)
                for (i in start until end) {
                    if (list[i].isFavorite) fav++
                    ids.add(list[i].id)
                }
                fav to ids
            },
            combine = { parts ->
                parts.sumOf { it.first } to parts.flatMap { it.second }
            }
        )
        assertEquals(entries.count { it.isFavorite }, aggregated.first)
        assertEquals(entries.map { it.id }, aggregated.second)
    }

    @Test
    fun historyScreen_batchDockAndSettings_renderLiquidGlassActionButtons() {
        composeRule.mainClock.autoAdvance = false
        val entry = sampleEntry()
        composeRule.setContent {
            FlightLogTheme(themeMode = ThemeMode.DARK) {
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
        }
        pumpFrames(300L)

        // Toggle batch mode -> dock appears with liquid glass buttons
        composeRule.onNodeWithTag("history_batch_toggle").performClick()
        pumpFrames(300L)

        composeRule.onNodeWithTag("history_batch_dock").assertExists()
        composeRule.onNodeWithTag("history_batch_edit_button").assertExists().assertIsNotEnabled()
        composeRule.onNodeWithTag("history_batch_delete_button").assertExists().assertIsNotEnabled()

        // Select all -> buttons become enabled
        composeRule.onNodeWithTag("history_batch_select_all").performClick()
        pumpFrames(150L)

        composeRule.onNodeWithTag("history_batch_edit_button").assertIsEnabled()
        composeRule.onNodeWithTag("history_batch_delete_button").assertIsEnabled()
    }

    @Test
    fun flightBadgeDialog_dragRotatesReliablyAndGyroMappingUsesLowSensitivity() {
        // Gyroscope mapping: deadzone suppresses micro jitter, boosted sensitivity feels responsive, clamps smoothly.
        assertEquals(0f, mapGyroDeltaToTiltDeg(0f), 0.0001f)
        assertEquals(0f, mapGyroDeltaToTiltDeg(BADGE_GYRO_DEADZONE_RAD * 0.9f), 0.0001f)
        assertEquals(0f, mapGyroDeltaToTiltDeg(-BADGE_GYRO_DEADZONE_RAD * 0.9f), 0.0001f)
        val fifteenDegTilt = mapGyroDeltaToTiltDeg(Math.toRadians(15.0).toFloat())
        assertTrue("Expected noticeable positive tilt for 15 deg turn, got $fifteenDegTilt", fifteenDegTilt in 4.0f..BADGE_GYRO_MAX_TILT_DEG)
        assertEquals(BADGE_GYRO_MAX_TILT_DEG, mapGyroDeltaToTiltDeg(2.0f), 0.0001f)
        assertEquals(-BADGE_GYRO_MAX_TILT_DEG, mapGyroDeltaToTiltDeg(-2.0f), 0.0001f)

        composeRule.mainClock.autoAdvance = false
        var dismissed = false
        composeRule.setContent {
            FlightLogTheme(themeMode = ThemeMode.DARK) {
                FlightBadgeEasterEggDialog(
                    entries = listOf(sampleEntry()),
                    nickname = "Test",
                    onDismiss = { dismissed = true }
                )
            }
        }
        pumpFrames(350L)

        // Drag diagonally starting on the lower half of the badge card -> must tilt (not swallowed by scroll).
        composeRule.onNodeWithTag("star_badge_card").performTouchInput {
            val start = Offset(centerX, height * 0.72f)
            down(start)
            moveBy(Offset(140f, -120f))
            moveBy(Offset(120f, -100f))
        }
        pumpFrames(48L)

        val midNode = composeRule.onNodeWithTag("star_badge_card").fetchSemanticsNode()
        val tiltX = midNode.config[BadgeTiltXKey]
        val tiltY = midNode.config[BadgeTiltYKey]
        assertTrue("Expected non-zero tiltX after diagonal drag, got $tiltX", abs(tiltX) > 1.0f)
        assertTrue("Expected non-zero tiltY after diagonal drag, got $tiltY", abs(tiltY) > 1.0f)

        // Release finger -> springs smoothly back toward 0 deg.
        composeRule.onNodeWithTag("star_badge_card").performTouchInput { up() }
        pumpFrames(900L)

        val restNode = composeRule.onNodeWithTag("star_badge_card").fetchSemanticsNode()
        val restX = restNode.config[BadgeTiltXKey]
        val restY = restNode.config[BadgeTiltYKey]
        assertTrue("Expected tiltX to spring back near 0, got $restX", abs(restX) < 0.6f)
        assertTrue("Expected tiltY to spring back near 0, got $restY", abs(restY) < 0.6f)

        // Pure tap on Close button runs the fold-away exit animation before dismissing.
        composeRule.onNodeWithTag("star_badge_close_button").performClick()
        pumpFrames(100L)
        assertTrue("Expected badge dialog to still be animating out at 100ms", !dismissed)
        pumpFrames(260L)
        assertTrue("Expected Close button tap to dismiss badge dialog after exit animation", dismissed)
    }

    @Test
    fun orbitalTakeoffDial_maleTapAndLongPressTriggerAnimations() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        composeRule.mainClock.autoAdvance = false
        var pulse by mutableIntStateOf(0)
        var lastPlayed by mutableIntStateOf(0)
        var showPlusOne by mutableStateOf(true)
        var themeMode by mutableStateOf(ThemeMode.DARK)
        var quickAdds = 0
        var chargeStarted = 0
        var liftoffs = 0
        lateinit var rocketState: RocketEasterEggState

        composeRule.setContent {
            rocketState = rememberRocketEasterEggState()
            val scope = rememberCoroutineScope()
            FlightLogTheme(themeMode = themeMode, gender = UserGender.MALE) {
                Box(modifier = Modifier.fillMaxSize()) {
                    OrbitalTakeoffDial(
                        weekCount = 3,
                        weeklyGoal = 7,
                        isMutating = false,
                        pulseTrigger = pulse,
                        lastPlayedPulse = lastPlayed,
                        showPlusOneBadge = showPlusOne,
                        onPulseConsumed = { lastPlayed = it },
                        onQuickAdd = {
                            quickAdds += 1
                            showPlusOne = true
                            pulse += 1
                        },
                        rocketState = rocketState,
                        onRocketChargeStart = {
                            chargeStarted += 1
                            rocketState.startCharge(
                                scope = scope,
                                appContext = context,
                                onLiftoff = { liftoffs += 1 }
                            )
                        },
                        onRocketChargeCancel = {
                            rocketState.cancelCharge(scope, context)
                        },
                        gender = UserGender.MALE
                    )
                    if (rocketState.isActive) {
                        RocketLaunchOverlay(state = rocketState)
                    }
                }
            }
        }

        // Idle bobbing frames in Dark mode
        pumpFrames(600L)

        // Tap 1 (Dark mode) -> must trigger quick add, display mid-flight +1 badge, and finish cleanly
        composeRule.onNodeWithTag("quick_add_button").performTouchInput {
            down(center)
            advanceEventTime(60L)
            up()
        }
        pumpFrames(260L)
        assertEquals("Expected single tap to invoke quickAdd", 1, quickAdds)
        assertEquals("Expected pulse to be consumed", 1, lastPlayed)
        composeRule.onNodeWithText("+1").assertExists()
        pumpFrames(1_100L)

        // Switch to Light mode to exercise Light-mode bevel/rim rendering path too
        themeMode = ThemeMode.LIGHT
        pumpFrames(200L)

        // Tap 2 (Light mode) -> must trigger takeoff choreography again
        composeRule.onNodeWithTag("quick_add_button").performTouchInput {
            down(center)
            advanceEventTime(60L)
            up()
        }
        pumpFrames(260L)
        assertEquals("Expected second tap to invoke quickAdd", 2, quickAdds)
        assertEquals("Expected second pulse to be consumed", 2, lastPlayed)
        composeRule.onNodeWithText("+1").assertExists()
        pumpFrames(1_100L)

        // Long press -> enter charge, traverse wing-fold/spin/rocket morph, and launch overlay
        composeRule.onNodeWithTag("quick_add_button").performTouchInput {
            down(center)
        }
        pumpFrames(500L)
        assertEquals("Expected hold to start rocket charge", 1, chargeStarted)
        assertTrue("Expected rocketState to be charging", rocketState.isCharging)
        assertTrue("Expected chargeAnim to advance", rocketState.chargeAnim.value > 0.05f)
        // Step through wing-fold & morph peak (charge ~0.78)
        pumpFrames(1_550L)
        assertTrue("Expected chargeAnim to reach rocket morph phase", rocketState.chargeAnim.value > 0.70f)
        pumpFrames(900L)
        assertEquals("Expected full charge to trigger liftoff", 1, liftoffs)
        assertTrue("Expected rocketState to be launching", rocketState.isLaunching)
        composeRule.onNodeWithTag("rocket_launch_overlay").assertExists()
        composeRule.onNodeWithTag("quick_add_button").performTouchInput { up() }
        // Advance through launch flight & settle cleanly
        pumpFrames(3_800L)
        assertTrue("Expected launch to complete cleanly", !rocketState.isLaunching)
    }
}

