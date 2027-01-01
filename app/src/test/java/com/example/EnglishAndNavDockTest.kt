package com.example

import android.content.ComponentName
import android.content.Context
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.model.AppLanguage
import com.example.model.DurationReferenceGroup
import com.example.model.FlightEntry
import com.example.model.HistoryRangeFilter
import com.example.model.MoodTag
import com.example.model.ThemeMode
import com.example.model.TrendPeriodMode
import com.example.model.UiState
import com.example.model.UserGender
import com.example.model.UserPreferences
import com.example.ui.components.AppIcons
import com.example.ui.components.EntryEditorSheet
import com.example.ui.components.FloatingLiquidBottomBar
import com.example.ui.components.NavDockItem
import com.example.ui.components.PinLockScreen
import com.example.ui.components.RestoreRecentSelectionDialog
import com.example.ui.components.RhythmTimelineCard
import com.example.ui.screens.CounterScreen
import com.example.ui.screens.EntryDetailScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TrendsScreen
import com.example.ui.screens.WelcomeOnboardingScreen
import com.example.ui.theme.FlightLogTheme
import com.example.util.AppLocaleHelper
import com.example.util.findActivity
import kotlinx.coroutines.launch
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp-xxhdpi")
class EnglishAndNavDockTest {

    @get:Rule
    val composeRule = createComposeRule()

    @After
    fun resetLocale() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        AppLocaleHelper.savePersistedLanguageSync(ctx, AppLanguage.ZH_CN)
    }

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
    fun mainActivity_coldStartsWithPersistedEnglish_andPreservesActivityWrapper() {
        val appCtx = ApplicationProvider.getApplicationContext<Context>()
        AppLocaleHelper.savePersistedLanguageSync(appCtx, AppLanguage.EN)

        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        assertEquals(AppLanguage.EN, AppLocaleHelper.currentLanguage)
        assertEquals("FlightLog", activity.getString(R.string.app_name))

        val wrappedActivityCtx = AppLocaleHelper.wrapActivityContext(activity, AppLanguage.EN)
        assertSame(activity, wrappedActivityCtx.findActivity())
        assertEquals("FlightLog", wrappedActivityCtx.getString(R.string.app_name))
        controller.pause().stop().destroy()
    }

    @Test
    fun settingsScreen_switchToEnglish_withoutCrash() {
        val base = ApplicationProvider.getApplicationContext<Context>()
        var lang by mutableStateOf(AppLanguage.ZH_CN)
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            val ctx = if (lang == AppLanguage.ZH_CN) base else AppLocaleHelper.wrapContext(base, lang)
            val cfg = if (lang == AppLanguage.ZH_CN) base.resources.configuration
            else AppLocaleHelper.localizedConfiguration(base, lang)
            AppLocaleHelper.syncRuntimeLanguage(lang)
            CompositionLocalProvider(
                LocalContext provides ctx,
                LocalConfiguration provides cfg,
                LocalResources provides ctx.resources
            ) {
                FlightLogTheme(themeMode = ThemeMode.DARK) {
                    SettingsScreen(
                        preferences = UserPreferences(loaded = true, hasCompletedOnboarding = true, language = lang),
                        isMutating = false,
                        onBack = {},
                        onNicknameChange = {},
                        onReferenceGroupChange = {},
                        onThemeChange = {},
                        currentLanguage = lang,
                        onLanguageChange = { lang = it },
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
        pumpFrames(300L)
        composeRule.onNodeWithTag("settings_list").performScrollToIndex(6)
        pumpFrames(200L)
        composeRule.onNodeWithTag("settings_lang_en").performClick()
        pumpFrames(400L)
        assertEquals(AppLanguage.EN, lang)
    }

    @Test
    fun onboarding_languageToggleToEnglish_withoutCrash() {
        val base = ApplicationProvider.getApplicationContext<Context>()
        var lang by mutableStateOf(AppLanguage.ZH_CN)
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            val ctx = if (lang == AppLanguage.ZH_CN) base else AppLocaleHelper.wrapContext(base, lang)
            val cfg = if (lang == AppLanguage.ZH_CN) base.resources.configuration
            else AppLocaleHelper.localizedConfiguration(base, lang)
            AppLocaleHelper.syncRuntimeLanguage(lang)
            CompositionLocalProvider(
                LocalContext provides ctx,
                LocalConfiguration provides cfg,
                LocalResources provides ctx.resources
            ) {
                FlightLogTheme(themeMode = ThemeMode.DARK) {
                    WelcomeOnboardingScreen(
                        currentLanguage = lang,
                        onLanguageChange = { lang = it },
                        onComplete = { _, _, _, _ -> }
                    )
                }
            }
        }
        composeRule.mainClock.advanceTimeBy(9_000L)
        composeRule.waitForIdle()
        pumpFrames(500L)
        composeRule.onNodeWithTag("onboarding_language_toggle").performClick()
        pumpFrames(400L)
        assertEquals(AppLanguage.EN, lang)
    }

    @Test
    fun allCoreScreens_renderInEnglish_withoutCrash() {
        val base = ApplicationProvider.getApplicationContext<Context>()
        val enCtx = AppLocaleHelper.wrapContext(base, AppLanguage.EN)
        val enCfg = AppLocaleHelper.localizedConfiguration(base, AppLanguage.EN)
        AppLocaleHelper.syncRuntimeLanguage(AppLanguage.EN)
        val now = System.currentTimeMillis()
        val entry = FlightEntry(
            id = "e1",
            occurredAtMillis = now - 120_000L,
            durationMinutes = 12,
            mood = MoodTag.entries.first().name,
            intensity = 4,
            note = "smooth"
        )
        var screenIdx by mutableStateOf(0)
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            CompositionLocalProvider(
                LocalContext provides enCtx,
                LocalConfiguration provides enCfg,
                LocalResources provides enCtx.resources
            ) {
                FlightLogTheme(themeMode = ThemeMode.DARK, gender = UserGender.FEMALE) {
                    when (screenIdx) {
                        0 -> CounterScreen(
                            entriesState = UiState.Success(listOf(entry)),
                            intervalMap = mapOf("e1" to null),
                            preferences = UserPreferences(
                                loaded = true,
                                hasCompletedOnboarding = true,
                                language = AppLanguage.EN,
                                gender = UserGender.FEMALE
                            ),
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
                            onRetry = {}
                        )
                        1 -> HistoryScreen(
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
                            onBatchUpdate = { _, _, cb -> cb() },
                            onBatchDelete = { _, cb -> cb() },
                            onAddEntryClick = {},
                            onRetry = {}
                        )
                        2 -> TrendsScreen(
                            entriesState = UiState.Success(listOf(entry)),
                            mode = TrendPeriodMode.WEEK,
                            periodOffset = 0,
                            onModeChange = {},
                            onStepPeriod = {},
                            onResetPeriod = {},
                            onJumpToDayHistory = { _, _ -> },
                            onRetry = {}
                        )
                        3 -> EntryDetailScreen(
                            entry = entry,
                            allEntries = listOf(entry),
                            referenceGroup = DurationReferenceGroup.GLOBAL,
                            intervalMillis = null,
                            isMutating = false,
                            onBack = {},
                            onToggleFavorite = {},
                            onEditClick = {},
                            onDeleteConfirm = {},
                            nickname = "Nova",
                            gender = UserGender.FEMALE
                        )
                        4 -> EntryEditorSheet(
                            editingEntry = entry,
                            nickname = "Nova",
                            referenceGroup = DurationReferenceGroup.GLOBAL,
                            isSaving = false,
                            onDismiss = {},
                            onSave = { _, _ -> },
                            gender = UserGender.FEMALE
                        )
                        else -> PinLockScreen(
                            nickname = "Nova",
                            onVerify = { false },
                            onUnlocked = {},
                            gender = UserGender.FEMALE
                        )
                    }
                }
            }
        }
        for (i in 0..5) {
            screenIdx = i
            pumpFrames(250L)
        }
    }

    @Test
    fun navDock_tapDragOverscrollAbortAndPagerSwipeWorkReliably() {
        composeRule.mainClock.autoAdvance = false
        val items = listOf(
            NavDockItem("counter", "Log", AppIcons.Radar, AppIcons.RadarOutlined),
            NavDockItem("history", "History", AppIcons.History, AppIcons.History),
            NavDockItem("trends", "Trends", AppIcons.BarChart, AppIcons.BarChart)
        )
        var lastRoute = "counter"
        var selectCalls = 0
        composeRule.setContent {
            FlightLogTheme(themeMode = ThemeMode.DARK) {
                val pagerState = rememberPagerState(initialPage = 0) { items.size }
                val scope = rememberCoroutineScope()
                Box(Modifier.fillMaxSize()) {
                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier.fillMaxSize().testTag("test_pager")
                    ) { page ->
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("Page $page")
                        }
                    }
                    FloatingLiquidBottomBar(
                        items = items,
                        currentRoute = items[pagerState.currentPage].route,
                        backdrop = null,
                        isPagerScrolling = pagerState.isScrollInProgress,
                        pagerFractionProvider = { pagerState.currentPage + pagerState.currentPageOffsetFraction },
                        onSelectTab = { route ->
                            lastRoute = route
                            selectCalls += 1
                            val idx = items.indexOfFirst { it.route == route }.coerceAtLeast(0)
                            scope.launch { pagerState.animateScrollToPage(idx) }
                        },
                        modifier = Modifier.align(Alignment.BottomCenter).padding(24.dp)
                    )
                }
            }
        }
        pumpFrames(300L)

        // 1. Tap jump 0 -> 2 (trends)
        composeRule.onNodeWithTag("nav_tab_trends").performClick()
        pumpFrames(700L)
        assertEquals("trends", lastRoute)
        composeRule.onNodeWithTag("nav_tab_trends").assertIsSelected()

        // 2. Re-tap active tab does not trigger another switch
        val callsBeforeRetap = selectCalls
        composeRule.onNodeWithTag("nav_tab_trends").performClick()
        pumpFrames(300L)
        assertEquals(callsBeforeRetap, selectCalls)
        composeRule.onNodeWithTag("nav_tab_trends").assertIsSelected()

        // 3. Drag across the dock 2 -> 0 (counter) with no snap-back
        composeRule.onNodeWithTag("nav_tab_trends").performTouchInput {
            down(center)
            moveBy(Offset(-320f, 0f))
            moveBy(Offset(-320f, 0f))
            up()
        }
        pumpFrames(700L)
        assertEquals("counter", lastRoute)
        composeRule.onNodeWithTag("nav_tab_counter").assertIsSelected()

        // 4. Drag 0 -> 2 (trends) with overscroll past right edge — still lands cleanly on trends
        composeRule.onNodeWithTag("nav_tab_counter").performTouchInput {
            down(center)
            moveBy(Offset(320f, 0f))
            moveBy(Offset(320f, 0f))
            moveBy(Offset(180f, 0f))
            up()
        }
        pumpFrames(700L)
        assertEquals("trends", lastRoute)
        composeRule.onNodeWithTag("nav_tab_trends").assertIsSelected()

        // 5. Vertical drag abort on counter tab does NOT switch away from trends
        composeRule.onNodeWithTag("nav_tab_counter").performTouchInput {
            down(center)
            moveBy(Offset(0f, -140f))
            up()
        }
        pumpFrames(500L)
        assertEquals("trends", lastRoute)
        composeRule.onNodeWithTag("nav_tab_trends").assertIsSelected()

        // 6. HorizontalPager body swipe 2 -> 1 (history) hands off cleanly
        composeRule.onNodeWithTag("test_pager").performTouchInput {
            down(centerLeft + Offset(120f, 0f))
            moveBy(Offset(260f, 0f), delayMillis = 32L)
            moveBy(Offset(260f, 0f), delayMillis = 32L)
            moveBy(Offset(260f, 0f), delayMillis = 32L)
            up()
        }
        pumpFrames(900L)
        composeRule.onNodeWithTag("nav_tab_history").assertIsSelected()

        // 7. Re-tap counter twice, then jump straight 0 -> 2 and back 2 -> 0 without issues
        composeRule.onNodeWithTag("nav_tab_counter").performClick()
        pumpFrames(600L)
        composeRule.onNodeWithTag("nav_tab_counter").performClick()
        pumpFrames(200L)
        composeRule.onNodeWithTag("nav_tab_counter").performClick()
        pumpFrames(200L)
        composeRule.onNodeWithTag("nav_tab_trends").performClick()
        pumpFrames(800L)
        assertEquals("trends", lastRoute)
        composeRule.onNodeWithTag("nav_tab_trends").assertIsSelected()
        composeRule.onNodeWithTag("nav_tab_counter").performClick()
        pumpFrames(800L)
        assertEquals("counter", lastRoute)
        composeRule.onNodeWithTag("nav_tab_counter").assertIsSelected()
    }

    @Test
    fun languageSwitchOverlay_darkAndLightModes_completeFullLifecycle() {
        var exitCompleted = false
        composeRule.mainClock.autoAdvance = false
        AppLocaleHelper.clearLanguageTransition()
        composeRule.setContent {
            val state = androidx.compose.runtime.remember { mutableStateOf(com.example.util.LanguageTransitionState()) }
            androidx.compose.runtime.LaunchedEffect(Unit) {
                AppLocaleHelper.transitionFlow.collect { state.value = it }
            }
            FlightLogTheme(themeMode = ThemeMode.DARK) {
                Box(Modifier.fillMaxSize()) {
                    com.example.ui.components.LanguageSwitchOverlay(
                        state = state.value,
                        onExitComplete = {
                            exitCompleted = true
                            AppLocaleHelper.clearLanguageTransition()
                        }
                    )
                }
            }
        }

        // Dark mode: ENTERING -> HOLDING -> EXITING -> IDLE
        AppLocaleHelper.beginLanguageTransition(AppLanguage.ZH_CN, AppLanguage.EN, isDark = true, isFemale = false)
        pumpFrames(420L)
        AppLocaleHelper.markLanguageTransitionHolding()
        pumpFrames(300L)
        AppLocaleHelper.beginLanguageTransitionExit()
        pumpFrames(800L)
        assertEquals(true, exitCompleted)
        assertEquals(com.example.util.LanguageTransitionPhase.IDLE, AppLocaleHelper.transitionFlow.value.phase)

        // Light mode (female): ENTERING -> HOLDING -> EXITING -> IDLE
        exitCompleted = false
        AppLocaleHelper.beginLanguageTransition(AppLanguage.EN, AppLanguage.ZH_CN, isDark = false, isFemale = true)
        pumpFrames(420L)
        AppLocaleHelper.markLanguageTransitionHolding()
        pumpFrames(300L)
        AppLocaleHelper.beginLanguageTransitionExit()
        pumpFrames(800L)
        assertEquals(true, exitCompleted)
        assertEquals(com.example.util.LanguageTransitionPhase.IDLE, AppLocaleHelper.transitionFlow.value.phase)
    }

    @Test
    fun animatedHistoryIcon_midFlightCancelSettlesSmoothly() {
        var selected by mutableStateOf(false)
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            FlightLogTheme(themeMode = ThemeMode.DARK) {
                com.example.ui.components.AnimatedTabNavIcon(
                    route = "history",
                    selected = selected,
                    selectedIcon = AppIcons.History,
                    unselectedIcon = AppIcons.History,
                    contentDescription = "History",
                    tint = androidx.compose.ui.graphics.Color.White
                )
            }
        }
        pumpFrames(100L)
        selected = true
        pumpFrames(180L) // interrupt mid-flight (~29%)
        selected = false
        pumpFrames(500L) // must smoothly finish settling to rest with no crash
        // Rapid re-toggle
        selected = true
        pumpFrames(120L)
        selected = false
        pumpFrames(400L)
    }

    @Test
    fun manifest_mainActivity_supportsFreeformSmallWindowResizing() {
        val appCtx = ApplicationProvider.getApplicationContext<Context>()
        @Suppress("DEPRECATION")
        val activityInfo = appCtx.packageManager.getActivityInfo(
            ComponentName(appCtx, MainActivity::class.java),
            PackageManager.GET_META_DATA
        )
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED, activityInfo.screenOrientation)
        val requiredConfigChanges =
            ActivityInfo.CONFIG_ORIENTATION or
                ActivityInfo.CONFIG_SCREEN_SIZE or
                ActivityInfo.CONFIG_SMALLEST_SCREEN_SIZE or
                ActivityInfo.CONFIG_SCREEN_LAYOUT
        assertEquals(requiredConfigChanges, activityInfo.configChanges and requiredConfigChanges)
    }

    @Test
    fun languageSwitchOverlay_zhToEn_onlyEmitsTargetEnglishAndNeverChineseFirst() {
        composeRule.mainClock.autoAdvance = false
        AppLocaleHelper.clearLanguageTransition()
        val observedTargets = mutableListOf<AppLanguage>()
        composeRule.setContent {
            val state = androidx.compose.runtime.remember { mutableStateOf(com.example.util.LanguageTransitionState()) }
            androidx.compose.runtime.LaunchedEffect(Unit) {
                AppLocaleHelper.transitionFlow.collect {
                    if (it.phase != com.example.util.LanguageTransitionPhase.IDLE) {
                        observedTargets.add(it.toLanguage)
                    }
                    state.value = it
                }
            }
            FlightLogTheme(themeMode = ThemeMode.DARK) {
                Box(Modifier.fillMaxSize()) {
                    com.example.ui.components.LanguageSwitchOverlay(
                        state = state.value,
                        onExitComplete = { AppLocaleHelper.clearLanguageTransition() }
                    )
                }
            }
        }

        assertTrue(
            AppLocaleHelper.beginLanguageTransitionIfIdle(
                from = AppLanguage.ZH_CN,
                to = AppLanguage.EN,
                isDark = true,
                isFemale = false
            )
        )
        // Re-entrant call while active must be ignored cleanly
        assertFalse(
            AppLocaleHelper.beginLanguageTransitionIfIdle(
                from = AppLanguage.ZH_CN,
                to = AppLanguage.ZH_CN,
                isDark = true,
                isFemale = false
            )
        )
        pumpFrames(220L)
        composeRule.onNodeWithText("Switching to English").assertIsDisplayed()
        composeRule.onNodeWithText("正在切换至简体中文").assertDoesNotExist()

        AppLocaleHelper.markLanguageTransitionHolding()
        pumpFrames(200L)
        composeRule.onNodeWithText("Switching to English").assertIsDisplayed()
        composeRule.onNodeWithText("正在切换至简体中文").assertDoesNotExist()

        AppLocaleHelper.beginLanguageTransitionExit()
        pumpFrames(160L)
        composeRule.onNodeWithText("English · Ready").assertIsDisplayed()

        pumpFrames(700L)
        assertTrue(observedTargets.isNotEmpty())
        assertTrue(observedTargets.all { it == AppLanguage.EN })
        assertEquals(com.example.util.LanguageTransitionPhase.IDLE, AppLocaleHelper.transitionFlow.value.phase)
    }

    @Test
    @Config(sdk = [36], qualifiers = "w320dp-h540dp-xhdpi")
    fun compactSmallWindow_englishAndChinese_renderCleanlyWithoutBrokenBadges() {
        val base = ApplicationProvider.getApplicationContext<Context>()
        val now = System.currentTimeMillis()
        val entry = FlightEntry(
            id = "e1",
            occurredAtMillis = now - 120_000L,
            durationMinutes = 12,
            mood = MoodTag.entries.first().name,
            intensity = 4,
            note = "smooth"
        )
        var currentLang by mutableStateOf(AppLanguage.EN)
        var screenIdx by mutableStateOf(0)
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            val ctx = if (currentLang == AppLanguage.ZH_CN) base else AppLocaleHelper.wrapContext(base, currentLang)
            val cfg = if (currentLang == AppLanguage.ZH_CN) base.resources.configuration
            else AppLocaleHelper.localizedConfiguration(base, currentLang)
            AppLocaleHelper.syncRuntimeLanguage(currentLang)
            CompositionLocalProvider(
                LocalContext provides ctx,
                LocalConfiguration provides cfg,
                LocalResources provides ctx.resources
            ) {
                FlightLogTheme(themeMode = ThemeMode.DARK, gender = UserGender.MALE) {
                    when (screenIdx) {
                        0 -> WelcomeOnboardingScreen(
                            currentLanguage = currentLang,
                            onLanguageChange = {},
                            onComplete = { _, _, _, _ -> }
                        )
                        1 -> SettingsScreen(
                            preferences = UserPreferences(loaded = true, hasCompletedOnboarding = true, language = currentLang),
                            isMutating = false,
                            onBack = {},
                            onNicknameChange = {},
                            onReferenceGroupChange = {},
                            onThemeChange = {},
                            currentLanguage = currentLang,
                            onLanguageChange = {},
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
                        2 -> CounterScreen(
                            entriesState = UiState.Success(listOf(entry)),
                            intervalMap = mapOf("e1" to null),
                            preferences = UserPreferences(
                                loaded = true,
                                hasCompletedOnboarding = true,
                                language = currentLang,
                                weeklyGoal = 5,
                                quietGoalDays = 7
                            ),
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
                            onRetry = {}
                        )
                        3 -> TrendsScreen(
                            entriesState = UiState.Success(listOf(entry)),
                            mode = TrendPeriodMode.WEEK,
                            periodOffset = 0,
                            onModeChange = {},
                            onStepPeriod = {},
                            onResetPeriod = {},
                            onJumpToDayHistory = { _, _ -> },
                            onRetry = {}
                        )
                        4 -> EntryDetailScreen(
                            entry = entry,
                            allEntries = listOf(entry),
                            referenceGroup = DurationReferenceGroup.GLOBAL,
                            intervalMillis = null,
                            isMutating = false,
                            onBack = {},
                            onToggleFavorite = {},
                            onEditClick = {},
                            onDeleteConfirm = {}
                        )
                        5 -> EntryEditorSheet(
                            editingEntry = entry,
                            nickname = "Ace",
                            referenceGroup = DurationReferenceGroup.GLOBAL,
                            isSaving = false,
                            onDismiss = {},
                            onSave = { _, _ -> }
                        )
                        else -> PinLockScreen(
                            nickname = "Ace",
                            onVerify = { false },
                            onUnlocked = {}
                        )
                    }
                }
            }
        }

        // Verify WelcomeOnboarding nickname label + counter pill ("0/16") stay side-by-side & single-line in English 320dp window
        composeRule.mainClock.advanceTimeBy(9_000L)
        composeRule.waitForIdle()
        pumpFrames(300L)
        val labelBounds = composeRule.onNodeWithTag("onboarding_nickname_label").getUnclippedBoundsInRoot()
        val counterBounds = composeRule.onNodeWithTag("onboarding_nickname_counter").getUnclippedBoundsInRoot()
        val counterWidth = counterBounds.right - counterBounds.left
        val counterHeight = counterBounds.bottom - counterBounds.top
        assertTrue(
            "0/16 pill must have positive width (was $counterWidth, counter=$counterBounds, label=$labelBounds)",
            counterWidth > 16.dp
        )
        assertTrue(
            "0/16 pill must not wrap vertically (was $counterHeight, counter=$counterBounds)",
            counterHeight < 34.dp
        )
        assertTrue(
            "nickname label must not overlap 0/16 pill (label=$labelBounds, counter=$counterBounds)",
            labelBounds.right <= counterBounds.left
        )

        // Verify Settings stacked gender cards fit cleanly on 320dp phone small window
        screenIdx = 1
        pumpFrames(250L)
        composeRule.onNodeWithTag("settings_list").performScrollToIndex(1)
        pumpFrames(200L)
        composeRule.onNodeWithTag("settings_gender_male").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_gender_female").assertIsDisplayed()

        // Verify remaining screens across both English & Simplified Chinese on 320dp x 540dp
        for (lang in listOf(AppLanguage.EN, AppLanguage.ZH_CN)) {
            currentLang = lang
            for (idx in 0..6) {
                screenIdx = idx
                pumpFrames(220L)
            }
        }
    }

    @Test
    @Config(sdk = [36], qualifiers = "w320dp-h540dp-xhdpi")
    fun liquidGlassConfirmDialog_confirmCancelAndLoading_workInDarkAndLightCompactWindow() {
        var confirmed = 0
        var dismissed = 0
        var isDark by mutableStateOf(true)
        var isLoading by mutableStateOf(false)
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            FlightLogTheme(themeMode = if (isDark) ThemeMode.DARK else ThemeMode.LIGHT) {
                com.example.ui.components.LiquidGlassConfirmDialog(
                    title = "Delete Record",
                    message = "This action cannot be undone.",
                    confirmText = "Delete",
                    cancelText = "Cancel",
                    onConfirm = { confirmed++ },
                    onDismiss = { dismissed++ },
                    icon = AppIcons.DeleteOutline,
                    isDestructive = true,
                    isLoading = isLoading,
                    confirmEnabled = !isLoading,
                    cancelEnabled = !isLoading,
                    dialogTestTag = "delete_entry_dialog",
                    confirmButtonTestTag = "confirm_delete_button",
                    cancelButtonTestTag = "cancel_delete_button"
                )
            }
        }

        pumpFrames(120L)
        composeRule.onNodeWithTag("delete_entry_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("confirm_delete_button").performClick()
        assertEquals(1, confirmed)

        isDark = false
        pumpFrames(120L)
        composeRule.onNodeWithTag("cancel_delete_button").performClick()
        assertEquals(1, dismissed)

        isLoading = true
        pumpFrames(120L)
        composeRule.onNodeWithTag("confirm_delete_button").assertIsNotEnabled()
        composeRule.onNodeWithTag("cancel_delete_button").assertIsNotEnabled()
    }

    @Test
    fun inPlaceLanguageSwitch_updatesSecondaryMenusDialogsAndSubScreensToEnglish() {
        val base = ApplicationProvider.getApplicationContext<Context>()
        val now = System.currentTimeMillis()
        val older = FlightEntry(
            id = "e0",
            occurredAtMillis = now - 7_200_000L,
            durationMinutes = 8,
            mood = MoodTag.CALM.name,
            intensity = 3,
            note = "steady"
        )
        val entry = FlightEntry(
            id = "e1",
            occurredAtMillis = now - 120_000L,
            durationMinutes = 12,
            mood = MoodTag.RELAXED.name,
            intensity = 4,
            note = "smooth"
        )
        var currentLang by mutableStateOf(AppLanguage.ZH_CN)
        var surfaceIdx by mutableStateOf(0)
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            val ctx = if (currentLang == AppLanguage.ZH_CN) base else AppLocaleHelper.wrapContext(base, currentLang)
            val cfg = if (currentLang == AppLanguage.ZH_CN) base.resources.configuration
            else AppLocaleHelper.localizedConfiguration(base, currentLang)
            AppLocaleHelper.syncRuntimeLanguage(currentLang)
            CompositionLocalProvider(
                LocalContext provides ctx,
                LocalConfiguration provides cfg,
                LocalResources provides ctx.resources
            ) {
                FlightLogTheme(themeMode = ThemeMode.DARK, gender = UserGender.MALE) {
                    when (surfaceIdx) {
                        0 -> SettingsScreen(
                            preferences = UserPreferences(
                                loaded = true,
                                hasCompletedOnboarding = true,
                                language = currentLang
                            ),
                            isMutating = false,
                            onBack = {},
                            onNicknameChange = {},
                            onReferenceGroupChange = {},
                            onThemeChange = {},
                            currentLanguage = currentLang,
                            onLanguageChange = { currentLang = it },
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
                        1 -> RestoreRecentSelectionDialog(
                            entries = listOf(entry),
                            intervalMap = mapOf("e1" to (entry.occurredAtMillis - older.occurredAtMillis)),
                            maxSelection = 3,
                            onConfirm = {},
                            onDismiss = {}
                        )
                        2 -> TrendsScreen(
                            entriesState = UiState.Success(listOf(entry, older)),
                            mode = TrendPeriodMode.WEEK,
                            periodOffset = 0,
                            onModeChange = {},
                            onStepPeriod = {},
                            onResetPeriod = {},
                            onJumpToDayHistory = { _, _ -> },
                            onRetry = {}
                        )
                        3 -> EntryDetailScreen(
                            entry = entry,
                            allEntries = listOf(entry, older),
                            referenceGroup = DurationReferenceGroup.GLOBAL,
                            intervalMillis = entry.occurredAtMillis - older.occurredAtMillis,
                            isMutating = false,
                            onBack = {},
                            onToggleFavorite = {},
                            onEditClick = {},
                            onDeleteConfirm = {},
                            nickname = "Ace",
                            gender = UserGender.MALE
                        )
                        else -> RhythmTimelineCard(
                            durationMinutes = 12,
                            referenceGroup = DurationReferenceGroup.GLOBAL,
                            gender = UserGender.MALE
                        )
                    }
                }
            }
        }

        // Start in Chinese on SettingsScreen, scroll to Language, switch in-place to English
        pumpFrames(250L)
        composeRule.onNodeWithTag("settings_list").performScrollToIndex(6)
        pumpFrames(200L)
        composeRule.onNodeWithTag("settings_lang_en").performClick()
        pumpFrames(300L)
        assertEquals(AppLanguage.EN, currentLang)

        // Secondary dialog 1: NicknameEditDialog must show English stringResource values
        composeRule.onNodeWithTag("settings_list").performScrollToIndex(2)
        pumpFrames(200L)
        composeRule.onNodeWithTag("settings_nickname_row").performClick()
        pumpFrames(250L)
        composeRule.onNodeWithTag("nickname_edit_dialog").assertIsDisplayed()
        composeRule.onNodeWithText("Edit Callsign").assertIsDisplayed()
        composeRule.onNodeWithTag("nickname_dialog_cancel").performClick()
        pumpFrames(200L)

        // Secondary dialog 2: ReferenceGroupDialog must show English stringResource values
        composeRule.onNodeWithTag("settings_ref_group_row").performClick()
        pumpFrames(250L)
        composeRule.onNodeWithText("Choose Reference Group").assertIsDisplayed()
        composeRule.onNodeWithTag("ref_group_dialog_close").performClick()
        pumpFrames(200L)

        // Secondary dialog 3: Clear All confirmation dialog must show English
        composeRule.onNodeWithTag("settings_list").performScrollToNode(
            androidx.compose.ui.test.hasTestTag("clear_all_entries_button")
        )
        pumpFrames(200L)
        composeRule.onNodeWithTag("clear_all_entries_button").performClick()
        pumpFrames(250L)
        composeRule.onNodeWithText("Erase all entries?").assertIsDisplayed()

        // Secondary dialog 4: RestoreRecentSelectionDialog switches live ZH -> EN
        currentLang = AppLanguage.ZH_CN
        surfaceIdx = 1
        pumpFrames(250L)
        currentLang = AppLanguage.EN
        pumpFrames(250L)
        composeRule.onNodeWithText("Restore Recent Entries").assertIsDisplayed()

        // Sub-screen 5: TrendsScreen switches live ZH -> EN (cached headers & chart labels)
        currentLang = AppLanguage.ZH_CN
        surfaceIdx = 2
        pumpFrames(250L)
        currentLang = AppLanguage.EN
        pumpFrames(250L)
        composeRule.onNodeWithText("Trends & Insights").assertIsDisplayed()
        composeRule.onNodeWithText("Daily Cadence").assertIsDisplayed()

        // Sub-screen 6: EntryDetailScreen switches live ZH -> EN (cached interval/time labels)
        currentLang = AppLanguage.ZH_CN
        surfaceIdx = 3
        pumpFrames(250L)
        currentLang = AppLanguage.EN
        pumpFrames(250L)
        composeRule.onNodeWithText("Entry Details").assertIsDisplayed()
        composeRule.onNodeWithText("Since Previous").assertIsDisplayed()

        // Component 7: RhythmTimelineCard switches live ZH -> EN
        currentLang = AppLanguage.ZH_CN
        surfaceIdx = 4
        pumpFrames(250L)
        currentLang = AppLanguage.EN
        pumpFrames(250L)
        composeRule.onNodeWithTag("detail_rhythm_timeline").assertIsDisplayed()
        composeRule.onNodeWithText("Global (Default)", substring = true).assertIsDisplayed()
    }
}
