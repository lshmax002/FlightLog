package com.example

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.Bundle
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContract
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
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
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.ApkShareHelper
import com.example.data.FlightEntryRepository
import com.example.data.PreferencesRepository
import com.example.domain.FlightStatsCalculator
import com.example.model.AppLanguage
import com.example.model.FlightEntry
import com.example.model.ThemeMode
import com.example.model.UiState
import com.example.model.UserGender
import com.example.model.UserPreferences
import com.example.ui.components.AppIcons
import com.example.ui.components.AtmosphericSkyBackground
import com.example.ui.components.CrystalGeyserOverlay
import com.example.ui.components.DeleteSuccessEvent
import com.example.ui.components.DeleteSuccessOverlay
import com.example.ui.components.DialogActionButton
import com.example.ui.components.DialogActionColumn
import com.example.ui.components.DialogActionStyle
import com.example.ui.components.EntryEditorSheet
import com.example.ui.components.FlightBadgeEasterEggDialog
import com.example.ui.components.FlightMotion
import com.example.ui.components.FloatingLiquidBottomBar
import com.example.ui.components.FloatingLiquidNavigationRail
import com.example.ui.components.InteractiveTopBarLogo
import com.example.ui.components.LanguageSwitchOverlay
import com.example.ui.components.LiquidGlassTier
import com.example.ui.components.LocalBottomGlassBarInset
import com.example.ui.components.LocalLiquidBackdrop
import com.example.ui.components.LocalPageActive
import com.example.ui.components.LocalTopGlassBarInset
import com.example.ui.components.NavDockItem
import com.example.ui.components.PinLockScreen
import com.example.ui.components.PrivacyShieldOverlay
import com.example.ui.components.ProgressiveBlurTopBar
import com.example.ui.components.RocketLaunchOverlay
import com.example.ui.components.TactileIconButton
import com.example.ui.components.rememberRocketEasterEggState
import com.example.ui.components.liquidGlass
import com.example.ui.components.topBarForegroundColor
import com.example.ui.components.performConfirmHaptic
import com.example.ui.components.performRejectHaptic
import com.example.ui.components.performTapHaptic
import com.example.ui.components.performTickHaptic
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberCombinedBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.example.ui.screens.CounterScreen
import com.example.ui.screens.EntryDetailScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TrendsScreen
import com.example.ui.screens.WelcomeOnboardingScreen
import com.example.ui.theme.FlightLogTheme
import com.example.ui.theme.LocalFlightLogColors
import com.example.util.AppIconSwitcher
import com.example.util.AppLocaleHelper
import com.example.util.FlightSoundEffects
import com.example.util.LanguageTransitionPhase
import com.example.util.OemCompat
import com.example.viewmodel.FlightLogViewModel
import com.example.viewmodel.FlightUiEvent
import com.example.viewmodel.SettingsViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.example.widget.FlightWidgetUpdater
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

private const val ROUTE_MAIN_TABS = "main_tabs"
private const val ROUTE_COUNTER = "counter"
private const val ROUTE_HISTORY = "history"
private const val ROUTE_TRENDS = "trends"
private const val ROUTE_SETTINGS = "settings"
private const val ROUTE_DETAIL = "detail/{entryId}"
private fun detailRoute(entryId: String) = "detail/$entryId"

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
    val isError: Boolean = false
)

class MainActivity : ComponentActivity() {
    private var latestThemeMode: ThemeMode = ThemeMode.SYSTEM
    private var latestGender: UserGender = UserGender.MALE
    private var preferencesLoaded: Boolean = false
    private var attachedLanguage: AppLanguage = AppLanguage.ZH_CN
    private var languageSwitchJob: Job? = null

    override fun attachBaseContext(newBase: Context) {
        val savedLanguage = AppLocaleHelper.readPersistedLanguage(newBase)
        attachedLanguage = savedLanguage
        super.attachBaseContext(AppLocaleHelper.wrapContext(newBase, savedLanguage))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val initialDark = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
        enableEdgeToEdge(
            statusBarStyle = if (initialDark) SystemBarStyle.dark(AndroidColor.TRANSPARENT)
            else SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT),
            navigationBarStyle = if (initialDark) SystemBarStyle.dark(AndroidColor.TRANSPARENT)
            else SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
        )

        setContent {
            val context = LocalContext.current
            val settingsViewModel: SettingsViewModel = viewModel(
                factory = viewModelFactory {
                    initializer {
                        val appCtx = context.applicationContext
                        SettingsViewModel(
                            preferencesRepository = PreferencesRepository(appCtx),
                            entryRepository = com.example.data.FlightEntryRepository(appCtx)
                        )
                    }
                }
            )
            val preferences by settingsViewModel.preferences.collectAsStateWithLifecycle()

            SideEffect {
                preferencesLoaded = preferences.loaded
                latestThemeMode = preferences.themeMode
                latestGender = preferences.gender
            }

            val systemDark = isSystemInDarkTheme()
            val isDark = when (preferences.themeMode) {
                ThemeMode.DARK -> true
                ThemeMode.LIGHT -> false
                ThemeMode.SYSTEM -> systemDark
            }

            var appliedSystemBarDark by remember { mutableStateOf(initialDark) }
            LaunchedEffect(isDark) {
                if (isDark != appliedSystemBarDark) {
                    appliedSystemBarDark = isDark
                    enableEdgeToEdge(
                        statusBarStyle = if (isDark) SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                        else SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT),
                        navigationBarStyle = if (isDark) SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                        else SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                    )
                }
            }

            LaunchedEffect(preferences.loaded, preferences.screenSecure) {
                if (preferences.loaded && preferences.screenSecure) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
            }

            var lastSyncedWidgetGender by remember { mutableStateOf<UserGender?>(null) }
            LaunchedEffect(preferences.loaded, preferences.gender) {
                if (preferences.loaded) {
                    val prev = lastSyncedWidgetGender
                    lastSyncedWidgetGender = preferences.gender
                    if (prev != null && prev != preferences.gender) {
                        FlightWidgetUpdater.refreshAll(applicationContext)
                    }
                }
            }

            var onboardingPreviewGender by remember { mutableStateOf<UserGender?>(null) }
            val effectiveGender = if (!preferences.hasCompletedOnboarding) {
                onboardingPreviewGender ?: preferences.gender
            } else {
                preferences.gender
            }

            val initialLanguage = remember { attachedLanguage }
            var activeLanguageOverride by remember { mutableStateOf<AppLanguage?>(null) }
            val effectiveLanguage = activeLanguageOverride ?: if (preferences.loaded) preferences.language else initialLanguage
            LaunchedEffect(preferences.loaded, preferences.language, activeLanguageOverride) {
                if (preferences.loaded) {
                    val override = activeLanguageOverride
                    if (override == null) {
                        AppLocaleHelper.savePersistedLanguage(applicationContext, preferences.language)
                    } else if (preferences.language == override) {
                        activeLanguageOverride = null
                    }
                }
            }
            SideEffect {
                AppLocaleHelper.syncRuntimeLanguage(effectiveLanguage)
            }
            val currentConfig = LocalConfiguration.current
            val localizedContext = remember(effectiveLanguage, context, currentConfig) {
                val configLocale = if (!currentConfig.locales.isEmpty) currentConfig.locales[0] else null
                if (effectiveLanguage == attachedLanguage &&
                    configLocale?.language == effectiveLanguage.locale.language
                ) {
                    context
                } else {
                    AppLocaleHelper.wrapActivityContext(context, effectiveLanguage, currentConfig)
                }
            }
            val localizedConfig = remember(effectiveLanguage, context, currentConfig) {
                AppLocaleHelper.localizedConfiguration(context, effectiveLanguage, currentConfig)
            }

            val transitionState by AppLocaleHelper.transitionFlow.collectAsStateWithLifecycle()
            val latestLanguage by rememberUpdatedState(effectiveLanguage)
            val latestDark by rememberUpdatedState(isDark)
            val latestIsFemale by rememberUpdatedState(effectiveGender == UserGender.FEMALE)

            CompositionLocalProvider(
                LocalContext provides localizedContext,
                LocalConfiguration provides localizedConfig,
                LocalResources provides localizedContext.resources
            ) {
                FlightLogTheme(themeMode = preferences.themeMode, gender = effectiveGender) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        AppRoot(
                            preferences = preferences,
                            settingsViewModel = settingsViewModel,
                            activeLanguage = effectiveLanguage,
                            onLanguageChange = { newLang ->
                                val fromLang = latestLanguage
                                if (newLang != fromLang &&
                                    AppLocaleHelper.beginLanguageTransitionIfIdle(
                                        from = fromLang,
                                        to = newLang,
                                        isDark = latestDark,
                                        isFemale = latestIsFemale
                                    )
                                ) {
                                    languageSwitchJob?.cancel()
                                    languageSwitchJob = lifecycleScope.launch {
                                        delay(380L)
                                        AppLocaleHelper.markLanguageTransitionHolding()
                                        activeLanguageOverride = newLang
                                        attachedLanguage = newLang
                                        AppLocaleHelper.savePersistedLanguageSync(applicationContext, newLang)
                                        runCatching { settingsViewModel.setLanguageAndAwait(newLang) }
                                        delay(220L)
                                        AppLocaleHelper.beginLanguageTransitionExit()
                                    }
                                }
                            },
                            onOnboardingGenderPreview = { onboardingPreviewGender = it },
                            isChangingConfigurationsProvider = { isChangingConfigurations }
                        )

                        LanguageSwitchOverlay(
                            state = transitionState,
                            onExitComplete = { AppLocaleHelper.clearLanguageTransition() }
                        )
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        FlightWidgetUpdater.refreshIfStale(applicationContext)
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations && preferencesLoaded) {
            AppIconSwitcher.syncForThemeAndGender(applicationContext, latestThemeMode, latestGender)
        }
    }

    override fun onDestroy() {
        if (!isChangingConfigurations) {
            FlightSoundEffects.release()
        }
        super.onDestroy()
    }
}

private class CreateApkDocumentContract : ActivityResultContract<ApkShareHelper.PackageSnapshot, Uri?>() {
    override fun createIntent(context: Context, input: ApkShareHelper.PackageSnapshot): Intent =
        Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = input.mimeType
            putExtra(Intent.EXTRA_TITLE, input.fileName)
        }

    override fun parseResult(resultCode: Int, intent: Intent?): Uri? =
        if (resultCode == Activity.RESULT_OK) intent?.data else null
}

@Composable
private fun AppRoot(
    preferences: UserPreferences,
    settingsViewModel: SettingsViewModel,
    activeLanguage: AppLanguage = AppLanguage.ZH_CN,
    onLanguageChange: (AppLanguage) -> Unit = {},
    onOnboardingGenderPreview: (UserGender?) -> Unit = {},
    isChangingConfigurationsProvider: () -> Boolean = { false }
) {
    val context = LocalContext.current
    val appContext = context.applicationContext
    var isPinUnlocked by rememberSaveable { mutableStateOf(false) }
    var shieldVisible by rememberSaveable { mutableStateOf(false) }
    var unlockTrigger by rememberSaveable { mutableIntStateOf(0) }
    var isSavingApk by remember { mutableStateOf(false) }

    // Registered above the PIN lock gate so ON_STOP relocking never drops the SAF document result.
    val saveApkLauncher = rememberLauncherForActivityResult(
        contract = remember { CreateApkDocumentContract() }
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        isSavingApk = true
        ApkShareHelper.ioScope.launch {
            val result = ApkShareHelper.writePackageToUri(appContext, uri)
            withContext(Dispatchers.Main) {
                isSavingApk = false
                val msgRes = when (result) {
                    is ApkShareHelper.SaveResult.Saved -> R.string.settings_apk_saved
                    ApkShareHelper.SaveResult.Failed -> R.string.settings_apk_save_failed
                }
                val locToastCtx = AppLocaleHelper.wrapContext(appContext, AppLocaleHelper.currentLanguage)
                Toast.makeText(appContext, locToastCtx.getString(msgRes), Toast.LENGTH_LONG).show()
            }
        }
    }
    val onSaveApk: () -> Unit = {
        if (!isSavingApk) {
            val snapshot = ApkShareHelper.inspectPackage(appContext)
            if (snapshot == null) {
                val locToastCtx = AppLocaleHelper.wrapContext(appContext, AppLocaleHelper.currentLanguage)
                Toast.makeText(appContext, locToastCtx.getString(R.string.settings_apk_save_failed), Toast.LENGTH_LONG).show()
            } else {
                val launched = runCatching {
                    saveApkLauncher.launch(snapshot)
                    true
                }.getOrDefault(false)
                if (!launched) {
                    val locToastCtx = AppLocaleHelper.wrapContext(appContext, AppLocaleHelper.currentLanguage)
                    Toast.makeText(appContext, locToastCtx.getString(R.string.settings_apk_save_failed), Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    // Re-lock whenever returning from background if PIN is enabled (ignore recreate/config changes)
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, preferences.pinEnabled) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP &&
                preferences.pinEnabled &&
                !isChangingConfigurationsProvider()
            ) {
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

    val isDark = LocalFlightLogColors.current.isDark
    val liveBackdropEnabled = remember(appContext) { OemCompat.supportsLiveBackdrop(appContext) }
    val skyBackdrop = if (liveBackdropEnabled) rememberLayerBackdrop() else null
    var isSkyPausedForSwipe by remember { mutableStateOf(false) }
    var isSkyPausedForNav by remember { mutableStateOf(false) }
    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .then(if (skyBackdrop != null) Modifier.layerBackdrop(skyBackdrop) else Modifier)
        ) {
            AtmosphericSkyBackground(
                isDark = isDark,
                paused = isSkyPausedForSwipe || isSkyPausedForNav,
                modifier = Modifier.fillMaxSize()
            )
        }
        CompositionLocalProvider(LocalLiquidBackdrop provides skyBackdrop) {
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
                            activeLanguage = activeLanguage,
                            onLanguageChange = onLanguageChange,
                            onShowShield = { shieldVisible = true },
                            onPinConfigured = {
                                isPinUnlocked = true
                                unlockTrigger += 1
                            },
                            onLockNow = {
                                shieldVisible = false
                                if (preferences.pinEnabled) {
                                    isPinUnlocked = false
                                }
                            },
                            isSavingApk = isSavingApk,
                            onSaveApk = onSaveApk,
                            unlockTrigger = unlockTrigger,
                            onPagerBusyChanged = { isSkyPausedForSwipe = it },
                            onNavTransitioningChanged = { isSkyPausedForNav = it }
                        )
                    } else {
                        WelcomeOnboardingScreen(
                            currentLanguage = activeLanguage,
                            onLanguageChange = onLanguageChange,
                            onComplete = { nickname, refGroup, pin, gender ->
                                onOnboardingGenderPreview(null)
                                settingsViewModel.completeOnboarding(nickname, refGroup, pin, gender)
                            },
                            onEncryptPin = { pin ->
                                settingsViewModel.encryptOnboardingPin(pin)
                            },
                            onFinalizeOnboarding = { nickname, refGroup, gender ->
                                onOnboardingGenderPreview(null)
                                settingsViewModel.finalizeOnboarding(nickname, refGroup, gender)
                            },
                            onGenderPreviewChange = { gender ->
                                onOnboardingGenderPreview(gender)
                            }
                        )
                    }
                }
            }

            PrivacyShieldOverlay(
                visible = shieldVisible && !needsPin && preferences.hasCompletedOnboarding,
                onDismiss = {
                    shieldVisible = false
                    unlockTrigger += 1
                }
            )

            if (needsPin) {
                PinLockScreen(
                    nickname = preferences.nickname,
                    gender = preferences.gender,
                    onVerify = { settingsViewModel.verifyPin(it) },
                    onVerifyWithResult = { settingsViewModel.verifyPinWithLockout(it) },
                    getLockoutRemainingMs = { settingsViewModel.getPinLockoutRemainingMs() },
                    onUnlocked = {
                        isPinUnlocked = true
                        unlockTrigger += 1
                    }
                )
            }
        }
    }
}

@Composable
private fun FlightLogShell(
    preferences: UserPreferences,
    settingsViewModel: SettingsViewModel,
    activeLanguage: AppLanguage = AppLanguage.ZH_CN,
    onLanguageChange: (AppLanguage) -> Unit = {},
    onShowShield: () -> Unit,
    onPinConfigured: () -> Unit,
    onLockNow: () -> Unit,
    isSavingApk: Boolean,
    onSaveApk: () -> Unit,
    unlockTrigger: Int = 0,
    onPagerBusyChanged: (Boolean) -> Unit = {},
    onNavTransitioningChanged: (Boolean) -> Unit = {}
) {
    val context = LocalContext.current
    val currentContext by rememberUpdatedState(context)
    val view = LocalView.current
    val viewModel: FlightLogViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                FlightLogViewModel(
                    repository = FlightEntryRepository(context.applicationContext),
                    appContext = context.applicationContext
                )
            }
        }
    )

    val entriesState by viewModel.entriesState.collectAsStateWithLifecycle()
    val isMutating by viewModel.isMutating.collectAsStateWithLifecycle()
    val stopwatchStartMillis by viewModel.stopwatchStartMillis.collectAsStateWithLifecycle()
    val isStopwatchPaused by viewModel.isStopwatchPaused.collectAsStateWithLifecycle()
    val isTimerRunning = stopwatchStartMillis != null

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val pagerState = rememberPagerState(initialPage = 0) { MainTab.entries.size }
    val pagerScope = rememberCoroutineScope()
    val navDestRoute = backStackEntry?.destination?.route
    val isTopLevel = navDestRoute == ROUTE_MAIN_TABS
    val isPagerScrolling by remember { derivedStateOf { pagerState.isScrollInProgress } }
    LaunchedEffect(isPagerScrolling, isTopLevel) {
        onPagerBusyChanged(isTopLevel && isPagerScrolling)
    }
    var lastObservedNavRoute by remember { mutableStateOf(navDestRoute) }
    LaunchedEffect(navDestRoute) {
        if (lastObservedNavRoute != null && navDestRoute != lastObservedNavRoute) {
            onNavTransitioningChanged(true)
            delay(380L)
            onNavTransitioningChanged(false)
        }
        lastObservedNavRoute = navDestRoute
    }
    DisposableEffect(Unit) {
        onDispose {
            onPagerBusyChanged(false)
            onNavTransitioningChanged(false)
        }
    }
    val activeTabIndex by remember { derivedStateOf { pagerState.currentPage } }
    val activeTabRoute = MainTab.entries.getOrElse(activeTabIndex) { MainTab.COUNTER }.route
    val currentRoute = if (isTopLevel) activeTabRoute else navDestRoute.orEmpty()

    var showEditorSheet by rememberSaveable { mutableStateOf(false) }
    var editingEntry by remember { mutableStateOf<FlightEntry?>(null) }
    var prefilledDuration by rememberSaveable { mutableStateOf<Int?>(null) }
    var isFromStopwatch by rememberSaveable { mutableStateOf(false) }
    var stopwatchElapsedSeconds by rememberSaveable { mutableStateOf<Int?>(null) }
    var stopwatchElapsedMillis by rememberSaveable { mutableStateOf<Long?>(null) }
    var pulseTrigger by remember { mutableIntStateOf(0) }
    var lastPlayedPulse by remember { mutableIntStateOf(0) }
    var showPlusOneBadge by remember { mutableStateOf(true) }
    var isReturnPulse by remember { mutableStateOf(false) }
    var previousRoute by remember { mutableStateOf<String?>(null) }
    var showTimerBlockedDialog by remember { mutableStateOf(false) }
    var logoOrbitTrigger by remember { mutableIntStateOf(0) }
    var showFlightBadgeDialog by remember { mutableStateOf(false) }
    var lastSeenWidgetSeq by remember { mutableLongStateOf(FlightWidgetUpdater.getWidgetTakeoffSeq(context)) }
    var activeToast by remember { mutableStateOf<BannerToast?>(null) }
    var renderedToast by remember { mutableStateOf<BannerToast?>(null) }
    activeToast?.let { renderedToast = it }
    var activeDeleteFx by remember { mutableStateOf<DeleteSuccessEvent?>(null) }
    val rocketState = rememberRocketEasterEggState()
    val rocketScope = rememberCoroutineScope()
    val latestSoundEnabled by rememberUpdatedState(preferences.soundEffectsEnabled)
    val isFemale = preferences.gender == UserGender.FEMALE
    val latestIsFemale by rememberUpdatedState(isFemale)

    DisposableEffect(Unit) {
        onDispose { rocketState.cancelEverythingImmediate(context) }
    }

    LaunchedEffect(isTimerRunning) {
        if (!isTimerRunning) showTimerBlockedDialog = false
    }

    LaunchedEffect(currentRoute, isTimerRunning) {
        if (currentRoute != ROUTE_COUNTER || isTimerRunning) {
            rocketState.abortAll(rocketScope, context)
        }
    }

    // Play takeoff animation whenever returning to the Counter tab from another destination
    val latestIsTimerRunning by rememberUpdatedState(isTimerRunning)
    val latestCurrentRoute by rememberUpdatedState(currentRoute)
    LaunchedEffect(currentRoute) {
        val prev = previousRoute
        previousRoute = currentRoute
        if (prev != null && prev != ROUTE_COUNTER && currentRoute == ROUTE_COUNTER && !latestIsTimerRunning) {
            showPlusOneBadge = false
            isReturnPulse = true
            pulseTrigger += 1
        }
    }

    var widgetStopCheckTick by remember { mutableIntStateOf(0) }

    // Trigger takeoff animation on every app entry / unlock (skip when widget-stop backfill sheet is pending)
    var hasTriggeredInitialUnlock by remember { mutableStateOf(false) }
    LaunchedEffect(preferences.loaded) {
        if (preferences.loaded && !hasTriggeredInitialUnlock) {
            hasTriggeredInitialUnlock = true
            viewModel.syncStopwatchState()
            widgetStopCheckTick += 1
            if (FlightWidgetUpdater.getPendingWidgetStop(context) == null) {
                showPlusOneBadge = false
                isReturnPulse = true
                pulseTrigger += 1
            }
        }
    }

    LaunchedEffect(preferences.loaded, preferences.soundEffectsEnabled) {
        if (preferences.loaded && preferences.soundEffectsEnabled) {
            delay(450L)
            FlightSoundEffects.prewarmAsync()
        }
    }

    // Prewarm Settings binder IPC & capability caches on IO once initial frame settles
    LaunchedEffect(preferences.loaded) {
        if (preferences.loaded) {
            delay(500L)
            withContext(Dispatchers.IO) {
                FlightWidgetUpdater.isPinSupported(context.applicationContext)
                OemCompat.detectOemFamily()
                OemCompat.supportsAgslLens(context.applicationContext)
            }
        }
    }

    LaunchedEffect(unlockTrigger) {
        if (unlockTrigger > 0 && preferences.loaded) {
            viewModel.syncStopwatchState()
            widgetStopCheckTick += 1
            if (FlightWidgetUpdater.getPendingWidgetStop(context) == null) {
                showPlusOneBadge = false
                isReturnPulse = true
                pulseTrigger += 1
            }
        }
    }

    // Live sync for split-screen / in-process widget actions across lifecycle transitions
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(lifecycleOwner, preferences.loaded) {
        if (!preferences.loaded) return@LaunchedEffect
        FlightWidgetUpdater.timerSyncVersion.collect {
            viewModel.syncStopwatchState()
            widgetStopCheckTick += 1
        }
    }

    // Open timed backfill sheet once the saved entry from a widget Stop is available in entriesState
    LaunchedEffect(preferences.loaded, entriesState, widgetStopCheckTick, showEditorSheet) {
        if (!preferences.loaded || showEditorSheet) return@LaunchedEffect
        val pending = FlightWidgetUpdater.getPendingWidgetStop(context) ?: return@LaunchedEffect
        val success = entriesState as? UiState.Success ?: return@LaunchedEffect
        val savedEntry = success.data.firstOrNull { it.id == pending.entryId }
        if (savedEntry != null) {
            FlightWidgetUpdater.clearPendingWidgetStop(context)
            showTimerBlockedDialog = false
            editingEntry = savedEntry
            prefilledDuration = pending.durationMinutes
            isFromStopwatch = true
            stopwatchElapsedSeconds = (pending.elapsedMillis / 1_000L).toInt()
            stopwatchElapsedMillis = pending.elapsedMillis
            showEditorSheet = true
        } else if (System.currentTimeMillis() - pending.savedAtMillis > 24L * 60L * 60L * 1_000L) {
            FlightWidgetUpdater.clearPendingWidgetStop(context)
        }
    }

    // Sync stopwatch state and replay takeoff animation when resuming after a home-screen widget action
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) {
                rocketState.abortAll(rocketScope, context)
            } else if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.syncStopwatchState()
                widgetStopCheckTick += 1
                val hasPendingStop = FlightWidgetUpdater.getPendingWidgetStop(context) != null
                val syncedRunning = FlightWidgetUpdater.isTimerRunning(context)
                val seq = FlightWidgetUpdater.getWidgetTakeoffSeq(context)
                if (seq > lastSeenWidgetSeq) {
                    lastSeenWidgetSeq = seq
                    if (!hasPendingStop && !syncedRunning && latestCurrentRoute == ROUTE_COUNTER) {
                        showPlusOneBadge = true
                        isReturnPulse = false
                        pulseTrigger += 1
                    }
                } else {
                    if (!hasPendingStop && !syncedRunning && latestCurrentRoute == ROUTE_COUNTER) {
                        showPlusOneBadge = false
                        isReturnPulse = true
                        pulseTrigger += 1
                    }
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    fun openNewEntryEditor() {
        if (isTimerRunning) {
            view.performRejectHaptic()
            showTimerBlockedDialog = true
            return
        }
        editingEntry = null
        prefilledDuration = null
        isFromStopwatch = false
        stopwatchElapsedSeconds = null
        stopwatchElapsedMillis = null
        showEditorSheet = true
    }

    fun showToast(
        message: String,
        isError: Boolean = false
    ) {
        activeToast = BannerToast(
            id = System.nanoTime(),
            message = message,
            isError = isError
        )
    }

    // Collect one-shot UI events
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is FlightUiEvent.EntryQuickAdded -> {
                    showPlusOneBadge = true
                    isReturnPulse = false
                    pulseTrigger += 1
                }
                FlightUiEvent.EntrySaved,
                FlightUiEvent.EntryRestored,
                FlightUiEvent.EntryUndone,
                is FlightUiEvent.BatchUpdated,
                is FlightUiEvent.FavoriteToggled -> Unit
                is FlightUiEvent.RecentVisibilityUpdated -> {
                    if (!event.hidden) {
                        showToast(currentContext.getString(R.string.recent_unhidden_toast))
                    }
                }
                is FlightUiEvent.RecentAllRestored -> {
                    showToast(currentContext.getString(R.string.recent_all_restored_toast, event.count))
                }
                is FlightUiEvent.RecentEntriesRestored -> {
                    showToast(currentContext.getString(R.string.recent_selected_restored_toast, event.count))
                }
                FlightUiEvent.EntryDeleted,
                is FlightUiEvent.EntrySwipeDeleted -> {
                    activeDeleteFx = DeleteSuccessEvent(
                        id = System.nanoTime(),
                        label = currentContext.getString(R.string.detail_deleted_toast)
                    )
                }
                is FlightUiEvent.BatchDeleted -> {
                    activeDeleteFx = DeleteSuccessEvent(
                        id = System.nanoTime(),
                        label = currentContext.getString(R.string.batch_deleted_toast, event.count)
                    )
                }
                FlightUiEvent.AllCleared -> {
                    activeDeleteFx = DeleteSuccessEvent(
                        id = System.nanoTime(),
                        label = currentContext.getString(R.string.all_cleared_toast)
                    )
                }
                FlightUiEvent.Error -> showToast(currentContext.getString(R.string.error_write_failed), isError = true)
            }
        }
    }

    LaunchedEffect(activeToast?.id) {
        val toast = activeToast ?: return@LaunchedEffect
        delay(2_800L)
        if (activeToast?.id == toast.id) {
            activeToast = null
        }
    }

    var pagerScrollJob by remember { mutableStateOf<Job?>(null) }
    fun navigateToTab(route: String) {
        val targetIndex = tabIndexOf(route).coerceAtLeast(0)
        val currentlyOnMainTabs = navController.currentBackStackEntry?.destination?.route == ROUTE_MAIN_TABS
        pagerScrollJob?.cancel()
        if (!currentlyOnMainTabs) {
            navController.popBackStack(ROUTE_MAIN_TABS, inclusive = false)
            pagerScrollJob = pagerScope.launch { pagerState.scrollToPage(targetIndex) }
        } else if (pagerState.currentPage != targetIndex || pagerState.currentPageOffsetFraction != 0f) {
            pagerScrollJob = pagerScope.launch {
                pagerState.animateScrollToPage(
                    page = targetIndex,
                    animationSpec = spring(
                        dampingRatio = 0.88f,
                        stiffness = Spring.StiffnessMediumLow
                    )
                )
            }
        }
    }

    val allEntries = (entriesState as? UiState.Success)?.data.orEmpty()
    val counterLabel = stringResource(R.string.nav_counter)
    val historyLabel = stringResource(R.string.nav_history)
    val trendsLabel = stringResource(R.string.nav_trends)
    val navDockItems = remember(counterLabel, historyLabel, trendsLabel) {
        listOf(
            NavDockItem(MainTab.COUNTER.route, counterLabel, MainTab.COUNTER.selectedIcon, MainTab.COUNTER.unselectedIcon),
            NavDockItem(MainTab.HISTORY.route, historyLabel, MainTab.HISTORY.selectedIcon, MainTab.HISTORY.unselectedIcon),
            NavDockItem(MainTab.TRENDS.route, trendsLabel, MainTab.TRENDS.selectedIcon, MainTab.TRENDS.unselectedIcon)
        )
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned { coords ->
                rocketState.overlayTopLeftInRoot = coords.positionInRoot()
            }
    ) {
        val useRail = maxWidth >= 600.dp
        val showFloatingBottomBar = isTopLevel && !useRail
        val layoutDirection = LocalLayoutDirection.current
        val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        val floatingTopInset = if (isTopLevel) 62.dp + statusBarTop else 0.dp
        val floatingBottomInset = if (showFloatingBottomBar) 88.dp + navBarBottom else 0.dp
        val isDark = LocalFlightLogColors.current.isDark
        val skyBackdrop = LocalLiquidBackdrop.current
        val contentBackdrop = if (skyBackdrop != null) rememberLayerBackdrop() else null
        val overlayBackdrop: Backdrop? = if (skyBackdrop != null && contentBackdrop != null) {
            rememberCombinedBackdrop(skyBackdrop, contentBackdrop)
        } else {
            skyBackdrop
        }

        val captureOverlayContent = contentBackdrop != null && (isTopLevel || activeToast != null)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    if (rocketState.isActive) {
                        translationX = rocketState.shakeXDp * density
                        translationY = rocketState.shakeYDp * density
                        rotationZ = rocketState.shakeRot
                        val s = rocketState.shakeScale
                        scaleX = s
                        scaleY = s
                    }
                }
        ) {
            Scaffold(
                containerColor = Color.Transparent,
                contentWindowInsets = WindowInsets(0, 0, 0, 0)
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(
                            start = innerPadding.calculateStartPadding(layoutDirection),
                            end = innerPadding.calculateEndPadding(layoutDirection)
                        )
                ) {
                    if (isTopLevel && useRail) {
                        FloatingLiquidNavigationRail(
                            items = navDockItems,
                            currentRoute = currentRoute,
                            onSelectTab = { route ->
                                if (currentRoute != route) view.performTickHaptic()
                                navigateToTab(route)
                            },
                            modifier = Modifier
                                .fillMaxHeight()
                                .navigationBarsPadding()
                                .padding(start = 14.dp, top = floatingTopInset + 8.dp, bottom = 16.dp)
                        )
                    }

                    CompositionLocalProvider(
                        LocalTopGlassBarInset provides floatingTopInset,
                        LocalBottomGlassBarInset provides floatingBottomInset
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .then(if (captureOverlayContent) Modifier.layerBackdrop(contentBackdrop!!) else Modifier)
                        ) {
                    NavHost(
                        navController = navController,
                        startDestination = ROUTE_MAIN_TABS,
                        modifier = Modifier.fillMaxSize(),
                        enterTransition = {
                            slideInHorizontally(tween(280, easing = FlightMotion.EmphasizedDecelerate)) { (it * 0.10f).toInt() } +
                                fadeIn(tween(210, easing = FlightMotion.StandardEasing))
                        },
                        exitTransition = {
                            slideOutHorizontally(tween(220, easing = FlightMotion.StandardEasing)) { -(it * 0.05f).toInt() } +
                                fadeOut(tween(150))
                        },
                        popEnterTransition = {
                            slideInHorizontally(tween(260, easing = FlightMotion.EmphasizedDecelerate)) { -(it * 0.05f).toInt() } +
                                fadeIn(tween(200, easing = FlightMotion.StandardEasing))
                        },
                        popExitTransition = {
                            slideOutHorizontally(tween(210, easing = FlightMotion.EmphasizedAccelerate)) { (it * 0.10f).toInt() } +
                                fadeOut(tween(140))
                        }
                    ) {
                        composable(ROUTE_MAIN_TABS) {
                            BackHandler(
                                enabled = isTopLevel &&
                                    pagerState.currentPage != 0 &&
                                    !showEditorSheet &&
                                    !showTimerBlockedDialog &&
                                    !showFlightBadgeDialog
                            ) {
                                navigateToTab(ROUTE_COUNTER)
                            }

                            HorizontalPager(
                                state = pagerState,
                                beyondViewportPageCount = 1,
                                key = { page -> MainTab.entries[page].route },
                                modifier = Modifier.fillMaxSize()
                            ) { pageIndex ->
                                val tabIsActive by remember(pageIndex, isTopLevel) {
                                    derivedStateOf {
                                        isTopLevel && (
                                            pagerState.currentPage == pageIndex ||
                                                pagerState.settledPage == pageIndex ||
                                                (pagerState.isScrollInProgress && kotlin.math.abs(pageIndex - pagerState.currentPage) <= 1)
                                            )
                                    }
                                }
                                CompositionLocalProvider(LocalPageActive provides tabIsActive) {
                                    when (pageIndex) {
                                        0 -> {
                                            val shellComputed by viewModel.shellComputedState.collectAsStateWithLifecycle()
                                            val counterIntervalMap = shellComputed.intervalMap
                                            CounterScreen(
                                            entriesState = entriesState,
                                            intervalMap = counterIntervalMap,
                                            preferences = preferences,
                                            isMutating = isMutating,
                                            stopwatchStartMillis = stopwatchStartMillis,
                                            isStopwatchPaused = isStopwatchPaused,
                                            onToggleStopwatchPause = { viewModel.toggleStopwatchPause() },
                                            pulseTrigger = pulseTrigger,
                                            lastPlayedPulse = lastPlayedPulse,
                                            showPlusOneBadge = showPlusOneBadge,
                                            isReturnPulse = isReturnPulse,
                                            onPulseConsumed = { lastPlayedPulse = it },
                                            onBlockedByTimer = { showTimerBlockedDialog = true },
                                            onQuickAdd = {
                                                if (isTimerRunning) {
                                                    view.performRejectHaptic()
                                                    showTimerBlockedDialog = true
                                                } else {
                                                    if (!isMutating && preferences.soundEffectsEnabled) {
                                                        if (isFemale) FlightSoundEffects.playDig(context)
                                                        else FlightSoundEffects.playTakeoff(context)
                                                    }
                                                    viewModel.quickAdd()
                                                }
                                            },
                                            onOpenDetailedAdd = { openNewEntryEditor() },
                                            onStartStopwatch = {
                                                if (!isTimerRunning && preferences.soundEffectsEnabled) {
                                                    if (isFemale) FlightSoundEffects.playDig(context)
                                                    else FlightSoundEffects.playTakeoff(context)
                                                }
                                                viewModel.startStopwatch()
                                            },
                                            onStopStopwatch = {
                                                val result = viewModel.stopStopwatchAndConsume() ?: return@CounterScreen
                                                if (preferences.soundEffectsEnabled) {
                                                    if (isFemale) FlightSoundEffects.playDigFinish(context)
                                                    else FlightSoundEffects.playLanding(context)
                                                }
                                                editingEntry = null
                                                prefilledDuration = result.durationMinutes
                                                isFromStopwatch = true
                                                stopwatchElapsedSeconds = result.elapsedSeconds
                                                stopwatchElapsedMillis = result.elapsedMillis
                                                showEditorSheet = true
                                            },
                                            onEntryClick = { id ->
                                                navController.navigate(detailRoute(id)) { launchSingleTop = true }
                                            },
                                            onToggleFavorite = { id -> viewModel.toggleFavorite(id) },
                                            onViewAllHistory = { navigateToTab(ROUTE_HISTORY) },
                                            onRetry = { viewModel.retryLoad() },
                                            rocketState = rocketState,
                                            onRocketChargeStart = {
                                                rocketState.startCharge(
                                                    scope = rocketScope,
                                                    appContext = context.applicationContext,
                                                    onCountdownStage = { stage ->
                                                        if (latestSoundEnabled) {
                                                            if (latestIsFemale) {
                                                                FlightSoundEffects.playGeyserCountdown(context, stage)
                                                            } else {
                                                                FlightSoundEffects.playRocketCountdown(context, stage)
                                                            }
                                                        }
                                                    },
                                                    onLiftoff = {
                                                        if (latestSoundEnabled) {
                                                            if (latestIsFemale) {
                                                                FlightSoundEffects.playCrystalGeyser(context)
                                                            } else {
                                                                FlightSoundEffects.playRocketLaunch(context)
                                                            }
                                                        }
                                                        val customNote = if (latestIsFemale) {
                                                            currentContext.getString(R.string.geyser_launch_entry_note)
                                                        } else {
                                                            null
                                                        }
                                                        viewModel.rocketQuickAdd(customNote)
                                                    }
                                                )
                                            },
                                            onRocketChargeCancel = {
                                                rocketState.cancelCharge(rocketScope, context.applicationContext)
                                            },
                                            onDialCenterChanged = { center ->
                                                rocketState.dialCenterInRoot = center
                                            },
                                            precomputedSummary = shellComputed.takeIf { it.entriesState === entriesState }?.dashboardSummary,
                                            precomputedRecent = shellComputed.takeIf { it.entriesState === entriesState }?.recentEntries,
                                            precomputedHiddenRecentCount = shellComputed.takeIf { it.entriesState === entriesState }?.hiddenRecentCount,
                                            onHideFromRecent = { id -> viewModel.setHiddenFromRecent(id, hidden = true) },
                                            onUnhideAllRecent = { viewModel.unhideAllFromRecent() },
                                            onUnhideSelectedRecent = { ids -> viewModel.unhideSelectedFromRecent(ids) }
                                        )
                                        }

                                        1 -> {
                                            val historyComputed by viewModel.historyComputedState.collectAsStateWithLifecycle()
                                            val shellComputed by viewModel.shellComputedState.collectAsStateWithLifecycle()
                                            val historyIntervalMap = shellComputed.intervalMap
                                            val historyRange by viewModel.historyRange.collectAsStateWithLifecycle()
                                            val historyMood by viewModel.historyMood.collectAsStateWithLifecycle()
                                            val historyFavoritesOnly by viewModel.historyFavoritesOnly.collectAsStateWithLifecycle()
                                            val historySelectedDayKey by viewModel.historySelectedDayKey.collectAsStateWithLifecycle()
                                            val historySelectedDayMillis by viewModel.historySelectedDayMillis.collectAsStateWithLifecycle()
                                            val historyCalendarExpanded by viewModel.historyCalendarExpanded.collectAsStateWithLifecycle()
                                            val historyCalendarMonthOffset by viewModel.historyCalendarMonthOffset.collectAsStateWithLifecycle()
                                            HistoryScreen(
                                                entriesState = entriesState,
                                                intervalMap = historyIntervalMap,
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
                                                isTimerRunning = isTimerRunning,
                                                onBlockedByTimer = { showTimerBlockedDialog = true },
                                                onAddEntryClick = { openNewEntryEditor() },
                                                onRetry = { viewModel.retryLoad() },
                                                gender = preferences.gender,
                                                precomputed = historyComputed
                                            )
                                        }

                                        else -> {
                                            val trendComputed by viewModel.trendComputedState.collectAsStateWithLifecycle()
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
                                                onRetry = { viewModel.retryLoad() },
                                                precomputed = trendComputed
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        composable(
                            route = ROUTE_DETAIL,
                            arguments = listOf(navArgument("entryId") { type = NavType.StringType })
                        ) { entryBackStack ->
                            val entryId = entryBackStack.arguments?.getString("entryId").orEmpty()
                            val shellComputed by viewModel.shellComputedState.collectAsStateWithLifecycle()
                            val entry = remember(allEntries, entryId) {
                                allEntries.firstOrNull { it.id == entryId }
                            }
                            EntryDetailScreen(
                                entry = entry,
                                allEntries = allEntries,
                                referenceGroup = preferences.referenceGroup,
                                intervalMillis = shellComputed.intervalMap[entryId],
                                isMutating = isMutating,
                                nickname = preferences.nickname,
                                gender = preferences.gender,
                                onBack = { navController.popBackStack() },
                                onToggleFavorite = { id -> viewModel.toggleFavorite(id) },
                                onToggleHiddenFromRecent = { id, hidden ->
                                    viewModel.setHiddenFromRecent(id, hidden)
                                },
                                onEditClick = { target ->
                                    editingEntry = target
                                    prefilledDuration = null
                                    isFromStopwatch = false
                                    stopwatchElapsedSeconds = null
                                    stopwatchElapsedMillis = null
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
                                onGenderChange = { settingsViewModel.setGender(it) },
                                onKeepStartFixedChange = { settingsViewModel.setKeepStartFixed(it) },
                                onSoundEffectsChange = { settingsViewModel.setSoundEffectsEnabled(it) },
                                onThemeChange = { settingsViewModel.setThemeMode(it) },
                                currentLanguage = activeLanguage,
                                onLanguageChange = onLanguageChange,
                                onWeeklyGoalChange = { settingsViewModel.setWeeklyGoal(it) },
                                onQuietGoalChange = { settingsViewModel.setQuietGoalDays(it) },
                                onScreenSecureChange = { settingsViewModel.setScreenSecure(it) },
                                onWidgetHideNumbersChange = { settingsViewModel.setWidgetHideNumbers(it) },
                                onWidgetThemeChange = { settingsViewModel.setWidgetThemeMode(it) },
                                onVerifyPin = { settingsViewModel.verifyPin(it) },
                                onSavePin = { pin ->
                                    val rotationResult = settingsViewModel.savePinAndRotate(pin)
                                    rotationResult.fold(
                                        onSuccess = {
                                            onPinConfigured()
                                            true
                                        },
                                        onFailure = {
                                            showToast(currentContext.getString(R.string.settings_pin_rotate_failed))
                                            false
                                        }
                                    )
                                },
                                onDisablePin = {
                                    settingsViewModel.disablePin()
                                },
                                onLockNow = {
                                    navController.popBackStack(ROUTE_MAIN_TABS, inclusive = false)
                                    pagerScope.launch { pagerState.scrollToPage(0) }
                                    onLockNow()
                                },
                                onEnableShieldNow = onShowShield,
                                onClearAllEntries = { viewModel.clearAllEntries() },
                                onShowMessage = { msg -> showToast(msg) },
                                isSavingApk = isSavingApk,
                                onSaveApk = onSaveApk
                            )
                        }
                    }
                        }
                    }
                }
            }

            // Floating progressive-blur top navigation bar (blurred at top, clear at bottom)
            AnimatedVisibility(
                visible = isTopLevel,
                enter = fadeIn(tween(200)),
                exit = fadeOut(tween(150)),
                modifier = Modifier.align(Alignment.TopCenter)
            ) {
                MainTopBar(
                    isDark = isDark,
                    backdrop = overlayBackdrop,
                    pulseTrigger = pulseTrigger,
                    orbitTrigger = logoOrbitTrigger,
                    gender = preferences.gender,
                    onTapLogo = {
                        view.performTickHaptic()
                        if (latestSoundEnabled) {
                            FlightSoundEffects.playLogoOrbit(context)
                        }
                        logoOrbitTrigger += 1
                    },
                    onLongPressLogo = {
                        view.performConfirmHaptic()
                        if (latestSoundEnabled) {
                            FlightSoundEffects.playStarBadge(context)
                        }
                        showFlightBadgeDialog = true
                    },
                    onToggleTheme = {
                        settingsViewModel.setThemeMode(if (isDark) ThemeMode.LIGHT else ThemeMode.DARK)
                    },
                    onShowShield = onShowShield,
                    onOpenSettings = {
                        navController.navigate(ROUTE_SETTINGS) { launchSingleTop = true }
                    }
                )
            }

            // Floating liquid glass bottom navigation capsule (refracts live sky + scrolled content)
            AnimatedVisibility(
                visible = showFloatingBottomBar,
                enter = fadeIn(tween(220)) + slideInVertically(FlightMotion.snappySpring()) { it / 2 },
                exit = fadeOut(tween(160)) + slideOutVertically(tween(180)) { it / 2 },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 12.dp)
            ) {
                FloatingLiquidBottomBar(
                    items = navDockItems,
                    currentRoute = currentRoute,
                    backdrop = overlayBackdrop,
                    isPagerScrolling = isTopLevel && pagerState.isScrollInProgress,
                    pagerFractionProvider = {
                        (pagerState.currentPage + pagerState.currentPageOffsetFraction)
                            .coerceIn(0f, (MainTab.entries.size - 1).toFloat())
                    },
                    onSelectTab = { route ->
                        if (currentRoute != route) view.performTickHaptic()
                        navigateToTab(route)
                    }
                )
            }

            // Floating toast banner supporting both "Add Note" and "Undo" on quick-add
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(
                        start = 16.dp,
                        end = 16.dp,
                        bottom = if (showFloatingBottomBar) 88.dp else 20.dp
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
                    val durationMs = 2_800
                    val progressAnim = remember(toast.id) { Animatable(1f) }
                    LaunchedEffect(toast.id) {
                        progressAnim.snapTo(1f)
                        progressAnim.animateTo(0f, tween(durationMillis = durationMs, easing = LinearEasing))
                    }
                    val accentDotColor = if (toast.isError) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.secondary
                    val toastShape = remember { RoundedCornerShape(18.dp) }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 520.dp)
                            .liquidGlass(
                                shape = toastShape,
                                tier = LiquidGlassTier.BAR,
                                tint = if (toast.isError) {
                                    MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.78f)
                                } else {
                                    Color.Unspecified
                                },
                                borderColor = if (toast.isError) {
                                    MaterialTheme.colorScheme.error.copy(alpha = 0.55f)
                                } else {
                                    Color.Unspecified
                                },
                                backdropOverride = overlayBackdrop
                            )
                            .clip(toastShape)
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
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

        if (rocketState.isActive) {
            if (isFemale) {
                CrystalGeyserOverlay(
                    state = rocketState,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                RocketLaunchOverlay(
                    state = rocketState,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        activeDeleteFx?.let { fx ->
            DeleteSuccessOverlay(
                event = fx,
                onFinished = { finishedId ->
                    if (activeDeleteFx?.id == finishedId) {
                        activeDeleteFx = null
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
        }
    }

    if (showEditorSheet) {
        val currentEditing = editingEntry
        EntryEditorSheet(
            editingEntry = currentEditing,
            prefilledDurationMinutes = prefilledDuration,
            fromStopwatch = isFromStopwatch,
            stopwatchElapsedSeconds = stopwatchElapsedSeconds,
            stopwatchElapsedMillis = stopwatchElapsedMillis,
            nickname = preferences.nickname,
            referenceGroup = preferences.referenceGroup,
            keepStartFixed = preferences.keepStartFixed,
            gender = preferences.gender,
            isSaving = isMutating,
            onDismiss = {
                showEditorSheet = false
                editingEntry = null
                prefilledDuration = null
                isFromStopwatch = false
                stopwatchElapsedSeconds = null
                stopwatchElapsedMillis = null
            },
            onSave = { draft, occurredAtChanged ->
                if (currentEditing == null) {
                    val shouldPlayLanding = !isFromStopwatch && preferences.soundEffectsEnabled
                    viewModel.addDetailed(draft) {
                        if (shouldPlayLanding) {
                            if (isFemale) FlightSoundEffects.playDigFinish(context)
                            else FlightSoundEffects.playLanding(context)
                        }
                    }
                } else {
                    viewModel.updateEntry(currentEditing.id, draft, occurredAtChanged) {
                        // Sheet dismisses once the transparent save-dissolve animation finishes
                    }
                }
            },
            onSaveAnimationComplete = {
                showEditorSheet = false
                editingEntry = null
                prefilledDuration = null
                isFromStopwatch = false
                stopwatchElapsedSeconds = null
                stopwatchElapsedMillis = null
            }
        )
    }

    if (showFlightBadgeDialog) {
        FlightBadgeEasterEggDialog(
            entries = allEntries,
            nickname = preferences.nickname,
            gender = preferences.gender,
            onDismiss = { showFlightBadgeDialog = false }
        )
    }

    if (showTimerBlockedDialog) {
        AlertDialog(
            onDismissRequest = {
                view.performTapHaptic()
                showTimerBlockedDialog = false
            },
            modifier = Modifier.testTag("timer_blocked_dialog"),
            shape = RoundedCornerShape(26.dp),
            title = {
                Text(
                    text = stringResource(
                        if (isFemale) R.string.timer_blocked_dialog_title_female
                        else R.string.timer_blocked_dialog_title
                    ),
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = stringResource(
                        if (isFemale) R.string.timer_blocked_dialog_message_female
                        else R.string.timer_blocked_dialog_message
                    )
                )
            },
            confirmButton = {
                DialogActionColumn {
                    if (currentRoute != ROUTE_COUNTER) {
                        DialogActionButton(
                            text = stringResource(R.string.timer_blocked_dialog_go_counter),
                            onClick = {
                                view.performTapHaptic()
                                showTimerBlockedDialog = false
                                navigateToTab(ROUTE_COUNTER)
                            },
                            style = DialogActionStyle.PRIMARY,
                            testTag = "timer_blocked_go_counter_button"
                        )
                    }
                    DialogActionButton(
                        text = stringResource(R.string.timer_blocked_dialog_ok),
                        onClick = {
                            view.performTapHaptic()
                            showTimerBlockedDialog = false
                        },
                        style = DialogActionStyle.OUTLINED,
                        testTag = "timer_blocked_ok_button"
                    )
                }
            }
        )
    }
}

@Composable
private fun MainTopBar(
    isDark: Boolean,
    backdrop: Backdrop?,
    pulseTrigger: Int,
    orbitTrigger: Int,
    onTapLogo: () -> Unit,
    onLongPressLogo: () -> Unit,
    onToggleTheme: () -> Unit,
    onShowShield: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
    gender: UserGender = UserGender.MALE
) {
    val foregroundColor = topBarForegroundColor(isDark)
    ProgressiveBlurTopBar(
        isDark = isDark,
        backdrop = backdrop,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            InteractiveTopBarLogo(
                isDark = isDark,
                backdrop = backdrop,
                pulseTrigger = pulseTrigger,
                orbitTrigger = orbitTrigger,
                onTapLogo = onTapLogo,
                onLongPressLogo = onLongPressLogo,
                gender = gender
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = foregroundColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            val clusterShape = remember { RoundedCornerShape(999.dp) }
            Row(
                horizontalArrangement = Arrangement.spacedBy(0.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .liquidGlass(
                        shape = clusterShape,
                        tier = LiquidGlassTier.BAR,
                        tint = if (isDark) Color.White.copy(alpha = 0.10f) else Color.White.copy(alpha = 0.56f),
                        backdropOverride = backdrop
                    )
                    .padding(horizontal = 2.dp)
            ) {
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
                            tint = foregroundColor,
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
                        tint = foregroundColor
                    )
                }
                TactileIconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier.testTag("top_bar_settings_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Settings,
                        contentDescription = stringResource(R.string.cd_settings),
                        tint = foregroundColor
                    )
                }
            }
        }
    }
}
