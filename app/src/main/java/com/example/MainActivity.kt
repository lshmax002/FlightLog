package com.example

import android.graphics.Color as AndroidColor
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.FlightEntryRepository
import com.example.data.PreferencesRepository
import com.example.domain.FlightStatsCalculator
import com.example.model.FlightEntry
import com.example.model.ThemeMode
import com.example.model.UiState
import com.example.model.UserPreferences
import com.example.ui.components.AppIcons
import com.example.ui.components.EntryEditorSheet
import com.example.ui.components.FlightMotion
import com.example.ui.components.PinLockScreen
import com.example.ui.components.PrivacyShieldOverlay
import com.example.ui.components.TactileIconButton
import com.example.ui.components.performTapHaptic
import com.example.ui.components.performTickHaptic
import com.example.ui.screens.CounterScreen
import com.example.ui.screens.EntryDetailScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TrendsScreen
import com.example.ui.screens.WelcomeOnboardingScreen
import com.example.ui.theme.FlightLogTheme
import com.example.ui.theme.LocalFlightLogColors
import com.example.viewmodel.FlightLogViewModel
import com.example.viewmodel.FlightUiEvent
import com.example.viewmodel.SettingsViewModel
import com.example.widget.FlightWidgetUpdater
import kotlinx.coroutines.delay

private const val ROUTE_COUNTER = "counter"
private const val ROUTE_HISTORY = "history"
private const val ROUTE_TRENDS = "trends"
private const val ROUTE_SETTINGS = "settings"
private const val ROUTE_DETAIL = "detail/{entryId}"
private fun detailRoute(entryId: String) = "detail/$entryId"

private val TOP_LEVEL_ROUTES = setOf(ROUTE_COUNTER, ROUTE_HISTORY, ROUTE_TRENDS)

private fun tabIndexOf(route: String?): Int = when (route) {
    ROUTE_COUNTER -> 0
    ROUTE_HISTORY -> 1
    ROUTE_TRENDS -> 2
    else -> -1
}

private enum class MainTab(
    val route: String,
    @StringRes val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    COUNTER(ROUTE_COUNTER, R.string.nav_counter, AppIcons.Radar, AppIcons.RadarOutlined),
    HISTORY(ROUTE_HISTORY, R.string.nav_history, AppIcons.History, AppIcons.History),
    TRENDS(ROUTE_TRENDS, R.string.nav_trends, AppIcons.BarChart, AppIcons.BarChart)
}

@Immutable
private data class BannerToast(
    val id: Long,
    val message: String,
    val quickAddedEntryId: String? = null,
    val undoDeletedEntry: FlightEntry? = null,
    val isError: Boolean = false
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Enforce screenshot & recents-thumbnail blocking immediately before any frame renders
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        enableEdgeToEdge()

        setContent {
            val context = LocalContext.current
            val settingsViewModel: SettingsViewModel = viewModel(
                factory = viewModelFactory {
                    initializer { SettingsViewModel(PreferencesRepository(context.applicationContext)) }
                }
            )
            val preferences by settingsViewModel.preferences.collectAsStateWithLifecycle()

            val systemDark = isSystemInDarkTheme()
            val isDark = when (preferences.themeMode) {
                ThemeMode.DARK -> true
                ThemeMode.LIGHT -> false
                ThemeMode.SYSTEM -> systemDark
            }

            LaunchedEffect(isDark) {
                enableEdgeToEdge(
                    statusBarStyle = if (isDark) SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                    else SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT),
                    navigationBarStyle = if (isDark) SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                    else SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                )
            }

            LaunchedEffect(preferences.loaded, preferences.screenSecure) {
                if (!preferences.loaded || preferences.screenSecure) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
            }

            FlightLogTheme(themeMode = preferences.themeMode) {
                AppRoot(
                    preferences = preferences,
                    settingsViewModel = settingsViewModel
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        FlightWidgetUpdater.refreshIfStale(applicationContext)
    }
}

@Composable
private fun AppRoot(
    preferences: UserPreferences,
    settingsViewModel: SettingsViewModel
) {
    var isPinUnlocked by rememberSaveable { mutableStateOf(false) }
    var shieldVisible by rememberSaveable { mutableStateOf(false) }

    // Re-lock whenever returning from background if PIN is enabled
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, preferences.pinEnabled) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP && preferences.pinEnabled) {
                isPinUnlocked = false
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Once DataStore hydrates, unlock automatically if PIN is disabled
    LaunchedEffect(preferences.loaded, preferences.pinEnabled) {
        if (preferences.loaded && !preferences.pinEnabled) {
            isPinUnlocked = true
        }
    }

    val needsPin = preferences.loaded &&
        preferences.pinEnabled &&
        preferences.pinHash.isNotBlank() &&
        !isPinUnlocked

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Never flash private content before preferences finish hydrating or while PIN is locked
        if (preferences.loaded && !needsPin) {
            AnimatedContent(
                targetState = preferences.hasCompletedOnboarding,
                transitionSpec = {
                    (fadeIn(tween(340)) + scaleIn(tween(360, easing = FlightMotion.EmphasizedDecelerate), initialScale = 0.98f)) togetherWith
                        fadeOut(tween(220))
                },
                label = "onboarding_gate"
            ) { onboarded ->
                if (onboarded) {
                    FlightLogShell(
                        preferences = preferences,
                        settingsViewModel = settingsViewModel,
                        onShowShield = { shieldVisible = true },
                        onPinConfigured = { isPinUnlocked = true },
                        onLockNow = {
                            shieldVisible = false
                            if (preferences.pinEnabled) {
                                isPinUnlocked = false
                            }
                        }
                    )
                } else {
                    WelcomeOnboardingScreen(
                        onComplete = { nickname, refGroup, pin ->
                            settingsViewModel.completeOnboarding(nickname, refGroup, pin)
                        }
                    )
                }
            }
        }

        PrivacyShieldOverlay(
            visible = shieldVisible && !needsPin && preferences.hasCompletedOnboarding,
            onDismiss = { shieldVisible = false }
        )

        if (needsPin) {
            PinLockScreen(
                nickname = preferences.nickname,
                onVerify = { settingsViewModel.verifyPin(it) },
                onUnlocked = { isPinUnlocked = true }
            )
        }
    }
}

@Composable
private fun FlightLogShell(
    preferences: UserPreferences,
    settingsViewModel: SettingsViewModel,
    onShowShield: () -> Unit,
    onPinConfigured: () -> Unit,
    onLockNow: () -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val viewModel: FlightLogViewModel = viewModel(
        factory = viewModelFactory {
            initializer { FlightLogViewModel(FlightEntryRepository(context.applicationContext)) }
        }
    )

    val entriesState by viewModel.entriesState.collectAsStateWithLifecycle()
    val isMutating by viewModel.isMutating.collectAsStateWithLifecycle()

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: ROUTE_COUNTER
    val isTopLevel = currentRoute in TOP_LEVEL_ROUTES

    var showEditorSheet by remember { mutableStateOf(false) }
    var editingEntry by remember { mutableStateOf<FlightEntry?>(null) }
    var prefilledDuration by remember { mutableStateOf<Int?>(null) }
    var isFromStopwatch by remember { mutableStateOf(false) }
    var stopwatchElapsedSeconds by remember { mutableStateOf<Int?>(null) }
    var pulseTrigger by remember { mutableIntStateOf(0) }
    var activeToast by remember { mutableStateOf<BannerToast?>(null) }
    var renderedToast by remember { mutableStateOf<BannerToast?>(null) }
    activeToast?.let { renderedToast = it }

    fun showToast(
        message: String,
        isError: Boolean = false,
        quickAddedEntryId: String? = null,
        undoDeletedEntry: FlightEntry? = null
    ) {
        activeToast = BannerToast(
            id = System.nanoTime(),
            message = message,
            quickAddedEntryId = quickAddedEntryId,
            undoDeletedEntry = undoDeletedEntry,
            isError = isError
        )
    }

    // Collect one-shot UI events
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is FlightUiEvent.EntryQuickAdded -> {
                    pulseTrigger += 1
                    showToast(
                        message = context.getString(R.string.counter_logged_toast),
                        quickAddedEntryId = event.entryId
                    )
                }
                FlightUiEvent.EntrySaved -> showToast(context.getString(R.string.detail_saved_toast))
                FlightUiEvent.EntryDeleted -> showToast(context.getString(R.string.detail_deleted_toast))
                is FlightUiEvent.EntrySwipeDeleted -> showToast(
                    message = context.getString(R.string.detail_deleted_toast),
                    undoDeletedEntry = event.deleted
                )
                FlightUiEvent.EntryRestored -> showToast(context.getString(R.string.entry_restored_toast))
                FlightUiEvent.EntryUndone -> showToast(context.getString(R.string.counter_undone_toast))
                is FlightUiEvent.FavoriteToggled -> showToast(
                    context.getString(
                        if (event.isFavorite) R.string.favorite_added_toast
                        else R.string.favorite_removed_toast
                    )
                )
                is FlightUiEvent.BatchUpdated -> showToast(
                    context.getString(R.string.batch_updated_toast, event.count)
                )
                is FlightUiEvent.BatchDeleted -> showToast(
                    context.getString(R.string.batch_deleted_toast, event.count)
                )
                FlightUiEvent.AllCleared -> showToast(context.getString(R.string.all_cleared_toast))
                FlightUiEvent.Error -> showToast(context.getString(R.string.error_write_failed), isError = true)
            }
        }
    }

    LaunchedEffect(activeToast?.id) {
        val toast = activeToast ?: return@LaunchedEffect
        val hasAction = toast.quickAddedEntryId != null || toast.undoDeletedEntry != null
        delay(if (hasAction) 4_800L else 2_800L)
        if (activeToast?.id == toast.id) {
            activeToast = null
        }
    }

    fun navigateToTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    val allEntries = (entriesState as? UiState.Success)?.data.orEmpty()
    val intervalMap = remember(allEntries) { FlightStatsCalculator.buildIntervalMap(allEntries) }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Box(modifier = Modifier.fillMaxSize()) {
            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                topBar = {
                    if (isTopLevel) {
                        val isDark = LocalFlightLogColors.current.isDark
                        MainTopBar(
                            isDark = isDark,
                            pulseTrigger = pulseTrigger,
                            onToggleTheme = {
                                settingsViewModel.setThemeMode(if (isDark) ThemeMode.LIGHT else ThemeMode.DARK)
                            },
                            onShowShield = onShowShield,
                            onOpenSettings = {
                                navController.navigate(ROUTE_SETTINGS) { launchSingleTop = true }
                            }
                        )
                    }
                },
                bottomBar = {
                    if (isTopLevel && !useRail) {
                        Column {
                            HorizontalDivider(color = LocalFlightLogColors.current.hairlineBorder)
                            NavigationBar(
                                containerColor = MaterialTheme.colorScheme.surface,
                                windowInsets = WindowInsets.navigationBars,
                                tonalElevation = 0.dp
                            ) {
                                MainTab.entries.forEach { tab ->
                                    val selected = currentRoute == tab.route
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = {
                                            if (!selected) view.performTickHaptic()
                                            navigateToTab(tab.route)
                                        },
                                        icon = {
                                            TabNavIcon(
                                                selected = selected,
                                                selectedIcon = tab.selectedIcon,
                                                unselectedIcon = tab.unselectedIcon,
                                                contentDescription = stringResource(tab.labelRes)
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = stringResource(tab.labelRes),
                                                style = MaterialTheme.typography.labelMedium
                                            )
                                        },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = MaterialTheme.colorScheme.primary,
                                            selectedTextColor = MaterialTheme.colorScheme.primary,
                                            indicatorColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.8f),
                                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                        ),
                                        modifier = Modifier.testTag("nav_tab_${tab.route}")
                                    )
                                }
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (isTopLevel && useRail) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.fillMaxHeight()
                        ) {
                            Spacer(modifier = Modifier.weight(1f))
                            MainTab.entries.forEach { tab ->
                                val selected = currentRoute == tab.route
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = {
                                        if (!selected) view.performTickHaptic()
                                        navigateToTab(tab.route)
                                    },
                                    icon = {
                                        TabNavIcon(
                                            selected = selected,
                                            selectedIcon = tab.selectedIcon,
                                            unselectedIcon = tab.unselectedIcon,
                                            contentDescription = stringResource(tab.labelRes)
                                        )
                                    },
                                    label = { Text(stringResource(tab.labelRes)) },
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.primary,
                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                        indicatorColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.8f)
                                    )
                                )
                            }
                            Spacer(modifier = Modifier.weight(1f))
                        }
                        VerticalDivider(color = LocalFlightLogColors.current.hairlineBorder)
                    }

                    NavHost(
                        navController = navController,
                        startDestination = ROUTE_COUNTER,
                        modifier = Modifier.weight(1f),
                        enterTransition = {
                            val fromIdx = tabIndexOf(initialState.destination.route)
                            val toIdx = tabIndexOf(targetState.destination.route)
                            if (fromIdx >= 0 && toIdx >= 0) {
                                val dir = if (toIdx >= fromIdx) 1 else -1
                                slideInHorizontally(tween(290, easing = FlightMotion.EmphasizedDecelerate)) { dir * (it / 10) } +
                                    fadeIn(tween(260, easing = FlightMotion.StandardEasing))
                            } else {
                                slideInHorizontally(tween(320, easing = FlightMotion.EmphasizedDecelerate)) { (it * 0.14f).toInt() } +
                                    scaleIn(tween(320, easing = FlightMotion.EmphasizedDecelerate), initialScale = 0.97f) +
                                    fadeIn(tween(240, easing = FlightMotion.StandardEasing))
                            }
                        },
                        exitTransition = {
                            val fromIdx = tabIndexOf(initialState.destination.route)
                            val toIdx = tabIndexOf(targetState.destination.route)
                            if (fromIdx >= 0 && toIdx >= 0) {
                                val dir = if (toIdx >= fromIdx) 1 else -1
                                slideOutHorizontally(tween(210, easing = FlightMotion.EmphasizedAccelerate)) { -dir * (it / 10) } +
                                    fadeOut(tween(180))
                            } else {
                                slideOutHorizontally(tween(260, easing = FlightMotion.StandardEasing)) { -(it * 0.05f).toInt() } +
                                    scaleOut(tween(260, easing = FlightMotion.StandardEasing), targetScale = 0.97f) +
                                    fadeOut(tween(190))
                            }
                        },
                        popEnterTransition = {
                            slideInHorizontally(tween(300, easing = FlightMotion.EmphasizedDecelerate)) { -(it * 0.05f).toInt() } +
                                scaleIn(tween(300, easing = FlightMotion.EmphasizedDecelerate), initialScale = 0.97f) +
                                fadeIn(tween(240))
                        },
                        popExitTransition = {
                            slideOutHorizontally(tween(240, easing = FlightMotion.EmphasizedAccelerate)) { (it * 0.14f).toInt() } +
                                scaleOut(tween(240, easing = FlightMotion.EmphasizedAccelerate), targetScale = 0.97f) +
                                fadeOut(tween(190))
                        }
                    ) {
                        composable(ROUTE_COUNTER) {
                            val stopwatchStartMillis by viewModel.stopwatchStartMillis.collectAsStateWithLifecycle()
                            CounterScreen(
                                entriesState = entriesState,
                                intervalMap = intervalMap,
                                preferences = preferences,
                                isMutating = isMutating,
                                stopwatchStartMillis = stopwatchStartMillis,
                                pulseTrigger = pulseTrigger,
                                onQuickAdd = { viewModel.quickAdd() },
                                onOpenDetailedAdd = {
                                    editingEntry = null
                                    prefilledDuration = null
                                    isFromStopwatch = false
                                    stopwatchElapsedSeconds = null
                                    showEditorSheet = true
                                },
                                onStartStopwatch = { viewModel.startStopwatch() },
                                onStopStopwatch = {
                                    val result = viewModel.stopStopwatchAndConsume() ?: return@CounterScreen
                                    editingEntry = null
                                    prefilledDuration = result.durationMinutes
                                    isFromStopwatch = true
                                    stopwatchElapsedSeconds = result.elapsedSeconds
                                    showEditorSheet = true
                                },
                                onEntryClick = { id ->
                                    navController.navigate(detailRoute(id)) { launchSingleTop = true }
                                },
                                onToggleFavorite = { id -> viewModel.toggleFavorite(id) },
                                onViewAllHistory = { navigateToTab(ROUTE_HISTORY) },
                                onRetry = { viewModel.retryLoad() }
                            )
                        }

                        composable(ROUTE_HISTORY) {
                            val historyRange by viewModel.historyRange.collectAsStateWithLifecycle()
                            val historyMood by viewModel.historyMood.collectAsStateWithLifecycle()
                            val historyFavoritesOnly by viewModel.historyFavoritesOnly.collectAsStateWithLifecycle()
                            val historySelectedDayKey by viewModel.historySelectedDayKey.collectAsStateWithLifecycle()
                            val historySelectedDayMillis by viewModel.historySelectedDayMillis.collectAsStateWithLifecycle()
                            val historyCalendarExpanded by viewModel.historyCalendarExpanded.collectAsStateWithLifecycle()
                            val historyCalendarMonthOffset by viewModel.historyCalendarMonthOffset.collectAsStateWithLifecycle()
                            HistoryScreen(
                                entriesState = entriesState,
                                intervalMap = intervalMap,
                                rangeFilter = historyRange,
                                moodFilter = historyMood,
                                favoritesOnly = historyFavoritesOnly,
                                selectedDayKey = historySelectedDayKey,
                                selectedDayMillis = historySelectedDayMillis,
                                calendarExpanded = historyCalendarExpanded,
                                calendarMonthOffset = historyCalendarMonthOffset,
                                isMutating = isMutating,
                                onRangeChange = { viewModel.setHistoryRange(it) },
                                onMoodToggle = { viewModel.toggleHistoryMood(it) },
                                onToggleFavoritesOnly = { viewModel.toggleHistoryFavoritesOnly() },
                                onSelectDay = { key, millis -> viewModel.selectHistoryDay(key, millis) },
                                onToggleCalendar = { viewModel.toggleHistoryCalendar() },
                                onStepCalendarMonth = { viewModel.stepHistoryCalendarMonth(it) },
                                onClearFilters = { viewModel.clearHistoryFilters() },
                                onEntryClick = { id ->
                                    navController.navigate(detailRoute(id)) { launchSingleTop = true }
                                },
                                onToggleFavorite = { id -> viewModel.toggleFavorite(id) },
                                onSwipeDelete = { entry -> viewModel.swipeDeleteEntry(entry) },
                                onBatchUpdate = { ids, update, onDone ->
                                    viewModel.batchUpdateEntries(ids, update, onDone)
                                },
                                onBatchDelete = { ids, onDone ->
                                    viewModel.batchDeleteEntries(ids, onDone)
                                },
                                onAddEntryClick = {
                                    editingEntry = null
                                    prefilledDuration = null
                                    isFromStopwatch = false
                                    stopwatchElapsedSeconds = null
                                    showEditorSheet = true
                                },
                                onRetry = { viewModel.retryLoad() }
                            )
                        }

                        composable(ROUTE_TRENDS) {
                            val trendMode by viewModel.trendMode.collectAsStateWithLifecycle()
                            val trendPeriodOffset by viewModel.trendPeriodOffset.collectAsStateWithLifecycle()
                            TrendsScreen(
                                entriesState = entriesState,
                                mode = trendMode,
                                periodOffset = trendPeriodOffset,
                                onModeChange = { viewModel.setTrendMode(it) },
                                onStepPeriod = { viewModel.stepTrendPeriod(it) },
                                onResetPeriod = { viewModel.resetTrendPeriod() },
                                onJumpToDayHistory = { dayKey, dayStartMillis ->
                                    viewModel.focusHistoryOnDay(dayKey, dayStartMillis)
                                    navigateToTab(ROUTE_HISTORY)
                                },
                                onRetry = { viewModel.retryLoad() }
                            )
                        }

                        composable(
                            route = ROUTE_DETAIL,
                            arguments = listOf(navArgument("entryId") { type = NavType.StringType })
                        ) { entryBackStack ->
                            val entryId = entryBackStack.arguments?.getString("entryId").orEmpty()
                            val entry = remember(allEntries, entryId) {
                                allEntries.firstOrNull { it.id == entryId }
                            }
                            EntryDetailScreen(
                                entry = entry,
                                intervalMillis = intervalMap[entryId],
                                isMutating = isMutating,
                                onBack = { navController.popBackStack() },
                                onToggleFavorite = { id -> viewModel.toggleFavorite(id) },
                                onEditClick = { target ->
                                    editingEntry = target
                                    prefilledDuration = null
                                    isFromStopwatch = false
                                    stopwatchElapsedSeconds = null
                                    showEditorSheet = true
                                },
                                onDeleteConfirm = { id ->
                                    viewModel.deleteEntry(id) {
                                        navController.popBackStack()
                                    }
                                }
                            )
                        }

                        composable(ROUTE_SETTINGS) {
                            SettingsScreen(
                                preferences = preferences,
                                isMutating = isMutating,
                                onBack = { navController.popBackStack() },
                                onNicknameChange = { settingsViewModel.setNickname(it) },
                                onReferenceGroupChange = { settingsViewModel.setReferenceGroup(it) },
                                onThemeChange = { settingsViewModel.setThemeMode(it) },
                                onWeeklyGoalChange = { settingsViewModel.setWeeklyGoal(it) },
                                onQuietGoalChange = { settingsViewModel.setQuietGoalDays(it) },
                                onScreenSecureChange = { settingsViewModel.setScreenSecure(it) },
                                onWidgetHideNumbersChange = { settingsViewModel.setWidgetHideNumbers(it) },
                                onVerifyPin = { settingsViewModel.verifyPin(it) },
                                onSavePin = { pin ->
                                    settingsViewModel.savePin(pin)
                                    onPinConfigured()
                                    showToast(context.getString(R.string.settings_pin_saved))
                                },
                                onDisablePin = {
                                    settingsViewModel.disablePin()
                                    showToast(context.getString(R.string.settings_pin_disabled))
                                },
                                onLockNow = {
                                    navController.popBackStack(ROUTE_COUNTER, inclusive = false)
                                    onLockNow()
                                },
                                onEnableShieldNow = onShowShield,
                                onClearAllEntries = { viewModel.clearAllEntries() },
                                onShowMessage = { msg -> showToast(msg) }
                            )
                        }
                    }
                }
            }

            // Floating toast banner supporting both "Add Note" and "Undo" on quick-add
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(
                        start = 16.dp,
                        end = 16.dp,
                        bottom = if (isTopLevel && !useRail) 86.dp else 20.dp
                    )
            ) {
                AnimatedVisibility(
                    visible = activeToast != null,
                    enter = fadeIn(tween(220)) +
                        slideInVertically(FlightMotion.snappySpring()) { it / 2 } +
                        scaleIn(FlightMotion.snappySpring(), initialScale = 0.92f),
                    exit = fadeOut(tween(160)) +
                        slideOutVertically(tween(180, easing = FlightMotion.EmphasizedAccelerate)) { it / 3 } +
                        scaleOut(tween(160), targetScale = 0.95f)
                ) {
                    val toast = renderedToast ?: return@AnimatedVisibility
                    val hasAction = toast.quickAddedEntryId != null || toast.undoDeletedEntry != null
                    val durationMs = if (hasAction) 4_800 else 2_800
                    val progressAnim = remember(toast.id) { Animatable(1f) }
                    LaunchedEffect(toast.id) {
                        progressAnim.snapTo(1f)
                        progressAnim.animateTo(0f, tween(durationMillis = durationMs, easing = LinearEasing))
                    }
                    val accentDotColor = if (toast.isError) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.secondary
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 520.dp),
                        shape = RoundedCornerShape(16.dp),
                        color = if (toast.isError) MaterialTheme.colorScheme.errorContainer
                        else MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(
                            1.dp,
                            if (toast.isError) MaterialTheme.colorScheme.error.copy(alpha = 0.5f)
                            else LocalFlightLogColors.current.hairlineBorder
                        ),
                        shadowElevation = 8.dp
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(accentDotColor)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = toast.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (toast.isError) MaterialTheme.colorScheme.onErrorContainer
                                else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            val addedId = toast.quickAddedEntryId
                            if (addedId != null) {
                                TextButton(
                                    onClick = {
                                        if (activeToast?.id != toast.id) return@TextButton
                                        view.performTapHaptic()
                                        activeToast = null
                                        val found = allEntries.firstOrNull { it.id == addedId }
                                        if (found != null) {
                                            editingEntry = found
                                            prefilledDuration = null
                                            isFromStopwatch = false
                                            stopwatchElapsedSeconds = null
                                            showEditorSheet = true
                                        } else {
                                            navController.navigate(detailRoute(addedId)) { launchSingleTop = true }
                                        }
                                    },
                                    modifier = Modifier.testTag("toast_edit_detail_button")
                                ) {
                                    Text(
                                        text = stringResource(R.string.counter_action_edit_detail),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                TextButton(
                                    onClick = {
                                        if (activeToast?.id != toast.id) return@TextButton
                                        view.performTapHaptic()
                                        activeToast = null
                                        viewModel.deleteEntry(addedId, isUndo = true)
                                    },
                                    modifier = Modifier.testTag("toast_undo_button")
                                ) {
                                    Text(
                                        text = stringResource(R.string.counter_action_undo),
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                            val deletedEntry = toast.undoDeletedEntry
                            if (deletedEntry != null) {
                                TextButton(
                                    onClick = {
                                        if (activeToast?.id != toast.id) return@TextButton
                                        view.performTapHaptic()
                                        activeToast = null
                                        viewModel.restoreEntry(deletedEntry)
                                    },
                                    modifier = Modifier.testTag("toast_restore_deleted_button")
                                ) {
                                    Text(
                                        text = stringResource(R.string.counter_action_undo),
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(2.5.dp)
                                .drawBehind {
                                    val w = size.width * progressAnim.value.coerceIn(0f, 1f)
                                    if (w > 0.5f) {
                                        drawRect(
                                            color = accentDotColor.copy(alpha = 0.72f),
                                            size = Size(w, size.height)
                                        )
                                    }
                                }
                        )
                        }
                    }
                }
            }
        }
    }

    if (showEditorSheet) {
        val currentEditing = editingEntry
        EntryEditorSheet(
            editingEntry = currentEditing,
            prefilledDurationMinutes = prefilledDuration,
            fromStopwatch = isFromStopwatch,
            stopwatchElapsedSeconds = stopwatchElapsedSeconds,
            nickname = preferences.nickname,
            referenceGroup = preferences.referenceGroup,
            isSaving = isMutating,
            onDismiss = {
                showEditorSheet = false
                editingEntry = null
                prefilledDuration = null
                isFromStopwatch = false
                stopwatchElapsedSeconds = null
            },
            onSave = { draft, occurredAtChanged ->
                if (currentEditing == null) {
                    viewModel.addDetailed(draft) {
                        showEditorSheet = false
                        prefilledDuration = null
                        isFromStopwatch = false
                        stopwatchElapsedSeconds = null
                    }
                } else {
                    viewModel.updateEntry(currentEditing.id, draft, occurredAtChanged) {
                        showEditorSheet = false
                        editingEntry = null
                        isFromStopwatch = false
                        stopwatchElapsedSeconds = null
                    }
                }
            }
        )
    }
}

@Composable
private fun TabNavIcon(
    selected: Boolean,
    selectedIcon: ImageVector,
    unselectedIcon: ImageVector,
    contentDescription: String
) {
    var wasSelected by remember { mutableStateOf(selected) }
    val scaleAnim = remember { Animatable(1f) }
    LaunchedEffect(selected) {
        if (selected && !wasSelected) {
            scaleAnim.snapTo(0.80f)
            scaleAnim.animateTo(1f, FlightMotion.bouncySpring())
        }
        wasSelected = selected
    }
    Icon(
        imageVector = if (selected) selectedIcon else unselectedIcon,
        contentDescription = contentDescription,
        modifier = Modifier.graphicsLayer {
            val s = scaleAnim.value
            scaleX = s
            scaleY = s
        }
    )
}

@Composable
private fun MainTopBar(
    isDark: Boolean,
    pulseTrigger: Int,
    onToggleTheme: () -> Unit,
    onShowShield: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val logoPulse = remember { Animatable(0f) }
    LaunchedEffect(pulseTrigger) {
        if (pulseTrigger > 0) {
            logoPulse.snapTo(0f)
            logoPulse.animateTo(1f, tween(170, easing = FastOutSlowInEasing))
            logoPulse.animateTo(0f, tween(340, easing = FlightMotion.EmphasizedDecelerate))
        }
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 8.dp, top = 8.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                modifier = Modifier
                    .size(34.dp)
                    .graphicsLayer {
                        val s = 1f + logoPulse.value * 0.12f
                        scaleX = s
                        scaleY = s
                    },
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Send,
                        contentDescription = stringResource(R.string.cd_app_logo),
                        modifier = Modifier
                            .size(16.dp)
                            .graphicsLayer {
                                val shift = logoPulse.value * 3.5.dp.toPx()
                                translationX = shift
                                translationY = -shift
                            }
                            .rotate(-35f),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.weight(1f)
            )
            Row(horizontalArrangement = Arrangement.spacedBy(0.dp)) {
                TactileIconButton(
                    onClick = onToggleTheme,
                    modifier = Modifier.testTag("top_bar_theme_button")
                ) {
                    AnimatedContent(
                        targetState = isDark,
                        transitionSpec = {
                            (fadeIn(tween(240)) + scaleIn(tween(260), initialScale = 0.65f)) togetherWith
                                (fadeOut(tween(180)) + scaleOut(tween(180), targetScale = 0.65f))
                        },
                        label = "theme_icon_toggle"
                    ) { dark ->
                        val spinAnim = remember(dark) { Animatable(if (dark) -90f else 90f) }
                        LaunchedEffect(dark) {
                            spinAnim.animateTo(0f, FlightMotion.snappySpring())
                        }
                        Icon(
                            imageVector = if (dark) AppIcons.LightMode else AppIcons.DarkMode,
                            contentDescription = stringResource(R.string.cd_toggle_theme),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.graphicsLayer { rotationZ = spinAnim.value }
                        )
                    }
                }
                TactileIconButton(
                    onClick = onShowShield,
                    modifier = Modifier.testTag("top_bar_shield_button")
                ) {
                    Icon(
                        imageVector = AppIcons.VisibilityOff,
                        contentDescription = stringResource(R.string.cd_privacy_shield),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                TactileIconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier.testTag("top_bar_settings_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Settings,
                        contentDescription = stringResource(R.string.cd_settings),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
