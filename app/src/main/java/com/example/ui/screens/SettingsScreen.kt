package com.example.ui.screens

import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import com.example.ui.components.AppIcons
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.data.ApkShareHelper
import com.example.data.CryptoManager
import com.example.data.CryptoSecurityProfile
import com.example.data.PreferencesRepository
import com.example.model.AppLanguage
import com.example.model.DurationReferenceGroup
import com.example.model.EntryConstraints
import com.example.model.ThemeMode
import com.example.model.UserGender
import com.example.model.UserPreferences
import com.example.model.WidgetThemeMode
import com.example.ui.components.AvionicsCard
import com.example.ui.components.DialogActionButton
import com.example.ui.components.DialogActionColumn
import com.example.ui.components.LiquidGlassConfirmDialog
import com.example.ui.components.DialogActionStyle
import com.example.ui.components.EncryptionVaultAnimationPanel
import com.example.ui.components.EncryptionVisualPhase
import com.example.ui.components.FlightMotion
import com.example.ui.components.GitHubPromoCard
import com.example.ui.components.LiquidGlassButton
import com.example.ui.components.LiquidGlassIconOrb
import com.example.ui.components.LiquidGlassMultiSegmentedSlider
import com.example.ui.components.LiquidGlassReferenceGroupOption
import com.example.ui.components.LiquidGlassSegmentedSlider
import com.example.ui.components.LiquidGlassSwitch
import com.example.ui.components.LiquidGlassTier
import com.example.ui.components.LocalLiquidBackdrop
import com.example.ui.components.PinPadContent
import com.example.ui.components.ProgressiveBlurTopBar
import com.example.ui.components.TactileIconButton
import com.example.ui.components.UnsavedChangesDialog
import com.example.ui.components.liquidGlass
import com.example.ui.components.topBarForegroundColor
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberCombinedBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.example.ui.components.performConfirmHaptic
import com.example.ui.components.performRejectHaptic
import com.example.ui.components.performTapHaptic
import com.example.ui.components.performTickHaptic
import com.example.ui.components.pressScale
import com.example.ui.theme.LocalFlightLogColors
import com.example.ui.theme.MonoReadoutStyle
import com.example.util.AppLocaleHelper
import com.example.util.FlightSoundEffects
import com.example.util.OemCompat
import com.example.util.OemFamily
import com.example.widget.FlightWidgetUpdater
import com.example.widget.PinRequestResult
import com.example.widget.WidgetSize
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val SECURITY_BADGES = listOf(
    R.string.settings_badge_no_net,
    R.string.settings_badge_no_perm,
    R.string.settings_badge_no_gms,
    R.string.settings_badge_no_backup
)

private val WIDGET_PIN_ROWS = listOf(
    listOf(
        WidgetSize.W2X1 to R.string.settings_widget_pin_2x1,
        WidgetSize.W4X1 to R.string.settings_widget_pin_4x1
    ),
    listOf(
        WidgetSize.W2X2 to R.string.settings_widget_pin_2x2,
        WidgetSize.W4X2 to R.string.settings_widget_pin_4x2
    )
)

private fun widgetLabelResFor(size: WidgetSize): Int = when (size) {
    WidgetSize.W2X1 -> R.string.settings_widget_pin_2x1
    WidgetSize.W4X1 -> R.string.settings_widget_pin_4x1
    WidgetSize.W2X2 -> R.string.settings_widget_pin_2x2
    WidgetSize.W4X2 -> R.string.settings_widget_pin_4x2
}

private val THEME_MODE_OPTIONS = listOf(
    ThemeMode.SYSTEM to R.string.settings_theme_system,
    ThemeMode.DARK to R.string.settings_theme_dark,
    ThemeMode.LIGHT to R.string.settings_theme_light
)

private val WIDGET_THEME_OPTIONS = listOf(
    WidgetThemeMode.FOLLOW_SYSTEM to R.string.widget_theme_follow_system,
    WidgetThemeMode.LIGHT to R.string.widget_theme_light,
    WidgetThemeMode.DARK to R.string.widget_theme_dark
)

private enum class PinDialogMode {
    ENABLE,
    CHANGE,
    DISABLE
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    preferences: UserPreferences,
    isMutating: Boolean,
    onBack: () -> Unit,
    onNicknameChange: (String) -> Unit,
    onReferenceGroupChange: (DurationReferenceGroup) -> Unit,
    onGenderChange: (UserGender) -> Unit = {},
    onThemeChange: (ThemeMode) -> Unit,
    currentLanguage: AppLanguage = AppLanguage.ZH_CN,
    onLanguageChange: (AppLanguage) -> Unit = {},
    onWeeklyGoalChange: (Int) -> Unit,
    onQuietGoalChange: (Int) -> Unit,
    onScreenSecureChange: (Boolean) -> Unit,
    onWidgetHideNumbersChange: (Boolean) -> Unit,
    onWidgetThemeChange: (WidgetThemeMode) -> Unit = {},
    onKeepStartFixedChange: (Boolean) -> Unit,
    onVerifyPin: suspend (String) -> Boolean,
    onSavePin: suspend (String) -> Boolean,
    onDisablePin: () -> Unit,
    onLockNow: () -> Unit,
    onEnableShieldNow: () -> Unit,
    onClearAllEntries: () -> Unit,
    onShowMessage: (String) -> Unit,
    isSavingApk: Boolean = false,
    onSaveApk: () -> Unit = {},
    onSoundEffectsChange: (Boolean) -> Unit = {}
) {
    BackHandler(onBack = onBack)
    val isFemale = preferences.gender == UserGender.FEMALE
    val context = LocalContext.current
    val view = LocalView.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val canPinWidget by produceState(
        initialValue = FlightWidgetUpdater.peekPinSupported() ?: false,
        context
    ) {
        if (FlightWidgetUpdater.peekPinSupported() == null) {
            value = withContext(Dispatchers.IO) { FlightWidgetUpdater.isPinSupported(context) }
        }
    }
    val oemFamily = remember { OemCompat.detectOemFamily() }
    val currentOnShowMessage by rememberUpdatedState(onShowMessage)
    val currentPreferences = rememberUpdatedState(preferences)
    val currentIsMutating = rememberUpdatedState(isMutating)
    val currentIsSavingApk = rememberUpdatedState(isSavingApk)
    val currentContext by rememberUpdatedState(context)
    var isSharingApk by remember { mutableStateOf(false) }

    var securityRefreshTick by remember { mutableIntStateOf(0) }
    val securityProfile by produceState<CryptoSecurityProfile?>(
        initialValue = null,
        context,
        preferences.pinEnabled,
        preferences.pinSalt,
        securityRefreshTick
    ) {
        value = withContext(Dispatchers.IO) {
            runCatching { CryptoManager.securityProfile(context) }.getOrNull()
        }
    }

    var pinDialogMode by remember { mutableStateOf<PinDialogMode?>(null) }
    var showNicknameDialog by remember { mutableStateOf(false) }
    var showRefGroupDialog by remember { mutableStateOf(false) }
    var showClearAllDialog by remember { mutableStateOf(false) }
    var showPinGuide by remember { mutableStateOf(false) }
    var lastPausedAtMs by remember { mutableLongStateOf(0L) }
    var lastPinnedAtMs by remember { mutableLongStateOf(0L) }
    var lastPinRequestAtMs by remember { mutableLongStateOf(0L) }
    var pendingOemLabel by remember { mutableStateOf<String?>(null) }
    var pinCheckJob by remember { mutableStateOf<Job?>(null) }
    var lastManualWidgetTheme by rememberSaveable {
        mutableStateOf(
            preferences.widgetThemeMode.takeIf { it != WidgetThemeMode.FOLLOW_APP }
                ?: WidgetThemeMode.FOLLOW_SYSTEM
        )
    }
    LaunchedEffect(preferences.widgetThemeMode) {
        if (preferences.widgetThemeMode != WidgetThemeMode.FOLLOW_APP) {
            lastManualWidgetTheme = preferences.widgetThemeMode
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) {
                lastPausedAtMs = SystemClock.elapsedRealtime()
                val oemLabel = pendingOemLabel
                if (oemLabel != null) {
                    pendingOemLabel = null
                    currentOnShowMessage(currentContext.getString(R.string.settings_widget_pin_requested, oemLabel))
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            pinCheckJob?.cancel()
        }
    }

    LaunchedEffect(Unit) {
        FlightWidgetUpdater.pinConfirmedEvents.collect { pinnedSize ->
            val now = SystemClock.elapsedRealtime()
            lastPinnedAtMs = now
            pendingOemLabel = null
            showPinGuide = false
            if (lastPinRequestAtMs > 0L && now - lastPinRequestAtMs in 0L..60_000L) {
                lastPinRequestAtMs = 0L
                val pinnedLabel = currentContext.getString(widgetLabelResFor(pinnedSize))
                currentOnShowMessage(currentContext.getString(R.string.settings_widget_pin_confirmed, pinnedLabel))
            }
        }
    }

    val isDarkTopBar = LocalFlightLogColors.current.isDark
    val topBarFg = topBarForegroundColor(isDarkTopBar)
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val settingsTopBarInset = statusBarTop + 64.dp
    val outerBackdrop = LocalLiquidBackdrop.current
    val settingsContentBackdrop = if (outerBackdrop != null) rememberLayerBackdrop() else null
    val settingsBarBackdrop = if (outerBackdrop != null && settingsContentBackdrop != null) {
        rememberCombinedBackdrop(outerBackdrop, settingsContentBackdrop)
    } else {
        outerBackdrop
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Transparent)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .then(
                    if (settingsContentBackdrop != null) Modifier.layerBackdrop(settingsContentBackdrop)
                    else Modifier
                ),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 680.dp)
                    .weight(1f)
                    .imePadding()
                    .testTag("settings_list"),
                contentPadding = PaddingValues(
                    start = 20.dp,
                    end = 20.dp,
                    top = settingsTopBarInset + 8.dp,
                    bottom = 24.dp
                ),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
            // Offline encryption & privacy guarantee card
            item(key = "section_security", contentType = "security_card") {
                val shieldSecondary = MaterialTheme.colorScheme.secondary
                val tierLabel = stringResource(
                    if (securityProfile?.isStrongBoxBacked == true) R.string.settings_security_tier_strongbox
                    else R.string.settings_security_tier_tee
                )
                val cipherLabel = stringResource(
                    if (securityProfile?.usesChaCha20 == true) R.string.settings_security_cipher_chacha
                    else R.string.settings_security_cipher_aes
                )
                val badgeTexts = buildList {
                    val prof = securityProfile
                    if (prof != null) {
                        add(
                            stringResource(
                                if (prof.usesChaCha20) R.string.settings_badge_chacha20_only
                                else R.string.settings_badge_aes_fallback
                            )
                        )
                        add(stringResource(R.string.settings_badge_layer2_aes))
                        add(
                            if (prof.isPinKeyDerived) {
                                if (prof.keyGeneration > 0) {
                                    stringResource(R.string.settings_badge_pin_derived_key_gen, prof.keyGeneration)
                                } else {
                                    stringResource(R.string.settings_badge_pin_derived_key)
                                }
                            } else {
                                stringResource(R.string.settings_badge_pin_key_pending)
                            }
                        )
                        add(stringResource(R.string.settings_badge_no_universal_key))
                        add(stringResource(R.string.settings_badge_key_rotation))
                        add(
                            stringResource(
                                if (prof.isStrongBoxBacked) R.string.settings_badge_strongbox
                                else R.string.settings_badge_tee
                            )
                        )
                    }
                    add(stringResource(R.string.settings_badge_pin_kdf))
                    add(stringResource(R.string.settings_badge_padding))
                    SECURITY_BADGES.forEach { add(stringResource(it)) }
                }
                SettingsSection(title = stringResource(R.string.settings_security_section)) {
                    AvionicsCard(
                        modifier = Modifier.fillMaxWidth(),
                        borderColor = shieldSecondary.copy(alpha = 0.35f)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(46.dp)
                                        .drawWithCache {
                                            val maxR = (size.maxDimension * 0.78f).coerceAtLeast(1f)
                                            val center = Offset(size.width / 2f, size.height / 2f)
                                            val haloBrush = Brush.radialGradient(
                                                colors = listOf(shieldSecondary.copy(alpha = 0.30f), Color.Transparent),
                                                center = center,
                                                radius = maxR
                                            )
                                            onDrawBehind {
                                                drawCircle(
                                                    brush = haloBrush,
                                                    radius = maxR * 0.92f,
                                                    center = center
                                                )
                                            }
                                        }
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.78f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                Icon(
                                    imageVector = AppIcons.EnhancedEncryption,
                                    contentDescription = null,
                                    tint = shieldSecondary,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.settings_security_headline_dual),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = stringResource(R.string.settings_security_sub_fmt, cipherLabel, tierLabel),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            badgeTexts.forEach { badgeText ->
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                                    border = BorderStroke(1.dp, shieldSecondary.copy(alpha = 0.28f))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = AppIcons.VerifiedUser,
                                            contentDescription = null,
                                            modifier = Modifier.size(12.dp),
                                            tint = shieldSecondary
                                        )
                                        Text(
                                            text = badgeText,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            }

            // Profile nickname, gender edition & duration reference group
            item(key = "section_profile", contentType = "profile_card") {
            val preferences = currentPreferences.value
            val isFemale = preferences.gender == UserGender.FEMALE
            SettingsSection(title = stringResource(R.string.settings_profile_section)) {
                AvionicsCard(modifier = Modifier.fillMaxWidth()) {
                    val isDark = LocalFlightLogColors.current.isDark
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = stringResource(R.string.settings_gender_title),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(
                                    if (isFemale) R.string.settings_gender_subtitle_female
                                    else R.string.settings_gender_subtitle_male
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            listOf(
                                Triple(UserGender.MALE, R.string.gender_male, R.string.gender_male_role),
                                Triple(UserGender.FEMALE, R.string.gender_female, R.string.gender_female_role)
                            ).forEach { (option, titleRes, roleRes) ->
                                val selected = preferences.gender == option
                                LiquidGlassButton(
                                    onClick = {
                                        if (preferences.gender != option) {
                                            view.performTickHaptic()
                                            onGenderChange(option)
                                        }
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    tier = LiquidGlassTier.BUTTON,
                                    tint = if (selected) {
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (isDark) 0.56f else 0.72f)
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (isDark) 0.28f else 0.44f)
                                    },
                                    borderColor = if (selected) {
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.72f)
                                    } else {
                                        LocalFlightLogColors.current.hairlineBorder
                                    },
                                    contentColor = if (selected) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 58.dp)
                                        .testTag("settings_gender_${option.name.lowercase()}")
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        Text(
                                            text = stringResource(titleRes),
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = stringResource(roleRes),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                    HorizontalDivider(color = LocalFlightLogColors.current.hairlineBorder)
                    val nicknameValue = preferences.nickname.trim().ifEmpty {
                        stringResource(R.string.settings_nickname_unset)
                    }
                    ClickableSettingRow(
                        icon = Icons.Rounded.Person,
                        title = stringResource(if (isFemale) R.string.settings_nickname_title_female else R.string.settings_nickname_title),
                        subtitle = nicknameValue,
                        onClick = { showNicknameDialog = true },
                        modifier = Modifier.testTag("settings_nickname_row")
                    )
                    HorizontalDivider(color = LocalFlightLogColors.current.hairlineBorder)
                    val groupLabel = stringResource(preferences.referenceGroup.labelRes)
                    val range = preferences.referenceGroup.rangeFor(preferences.gender)
                    val rangeBadge = stringResource(
                        R.string.settings_ref_median_badge_fmt,
                        range.medianMinMinutes,
                        range.medianMaxMinutes
                    )
                    ClickableSettingRow(
                        icon = AppIcons.Public,
                        title = stringResource(R.string.settings_ref_group_title),
                        subtitle = "$groupLabel · $rangeBadge",
                        onClick = { showRefGroupDialog = true },
                        modifier = Modifier.testTag("settings_ref_group_row")
                    )
                }
            }
            }

            // Home screen widgets
            item(key = "section_widgets", contentType = "widgets_card") {
            val preferences = currentPreferences.value
            SettingsSection(title = stringResource(R.string.settings_widgets_section)) {
                AvionicsCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = stringResource(
                                if (canPinWidget) R.string.settings_widgets_desc
                                else R.string.settings_widgets_manual_hint
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (canPinWidget) {
                            Spacer(modifier = Modifier.height(12.dp))
                            WIDGET_PIN_ROWS.forEachIndexed { rowIdx, pair ->
                                if (rowIdx > 0) Spacer(modifier = Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    pair.forEach { (size, labelRes) ->
                                        val label = stringResource(labelRes)
                                        val interactionSource = remember { MutableInteractionSource() }
                                        val isDark = LocalFlightLogColors.current.isDark
                                        LiquidGlassButton(
                                            onClick = {
                                                view.performTapHaptic()
                                                pinCheckJob?.cancel()
                                                pendingOemLabel = null
                                                val result = FlightWidgetUpdater.requestPin(
                                                    context = context,
                                                    size = size,
                                                    hideNumbers = preferences.widgetHideNumbers,
                                                    widgetThemeMode = preferences.widgetThemeMode,
                                                    appThemeMode = preferences.themeMode,
                                                    gender = preferences.gender
                                                )
                                                when (result) {
                                                    PinRequestResult.UNSUPPORTED -> {
                                                        showPinGuide = true
                                                    }
                                                    PinRequestResult.REQUESTED,
                                                    PinRequestResult.REQUESTED_OEM_MAY_BLOCK -> {
                                                        val reqAt = SystemClock.elapsedRealtime()
                                                        lastPinRequestAtMs = reqAt
                                                        val mayBlock = result == PinRequestResult.REQUESTED_OEM_MAY_BLOCK
                                                        if (mayBlock) {
                                                            pendingOemLabel = label
                                                        } else {
                                                            currentOnShowMessage(
                                                                currentContext.getString(R.string.settings_widget_pin_requested, label)
                                                            )
                                                        }
                                                        pinCheckJob = scope.launch {
                                                            delay(if (mayBlock) 900L else 1500L)
                                                            if (lastPausedAtMs < reqAt && lastPinnedAtMs < reqAt) {
                                                                pendingOemLabel = null
                                                                showPinGuide = true
                                                            }
                                                        }
                                                    }
                                                }
                                            },
                                            interactionSource = interactionSource,
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                                .testTag("pin_widget_${size.name.lowercase()}"),
                                            shape = RoundedCornerShape(14.dp),
                                            tier = LiquidGlassTier.BUTTON,
                                            tint = MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (isDark) 0.38f else 0.50f),
                                            borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.36f)
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.Center,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                                            ) {
                                                Icon(
                                                    imageVector = AppIcons.Widgets,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(16.dp),
                                                    tint = MaterialTheme.colorScheme.primary
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(
                                                    text = label,
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        TextButton(
                            onClick = {
                                view.performTapHaptic()
                                showPinGuide = true
                            },
                            modifier = Modifier
                                .align(Alignment.End)
                                .testTag("widget_pin_help_button")
                        ) {
                            Text(
                                text = stringResource(R.string.settings_widget_pin_help_button),
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }
            }
            }

            // Privacy controls
            item(key = "section_privacy", contentType = "privacy_card") {
            val preferences = currentPreferences.value
            val isFemale = preferences.gender == UserGender.FEMALE
            SettingsSection(title = stringResource(R.string.settings_privacy_section)) {
                AvionicsCard(modifier = Modifier.fillMaxWidth()) {
                    SwitchSettingRow(
                        icon = AppIcons.Security,
                        title = stringResource(R.string.settings_screen_secure_title),
                        subtitle = stringResource(R.string.settings_screen_secure_desc),
                        checked = preferences.screenSecure,
                        onCheckedChange = onScreenSecureChange,
                        testTag = "switch_screen_secure"
                    )
                    HorizontalDivider(color = LocalFlightLogColors.current.hairlineBorder)
                    SwitchSettingRow(
                        icon = AppIcons.Widgets,
                        title = stringResource(R.string.widget_hide_numbers_title),
                        subtitle = stringResource(R.string.widget_hide_numbers_desc),
                        checked = preferences.widgetHideNumbers,
                        onCheckedChange = onWidgetHideNumbersChange,
                        testTag = "switch_widget_hide_numbers"
                    )
                    HorizontalDivider(color = LocalFlightLogColors.current.hairlineBorder)
                    SwitchSettingRow(
                        icon = AppIcons.VolumeUp,
                        title = stringResource(if (isFemale) R.string.settings_sound_effects_title_female else R.string.settings_sound_effects_title),
                        subtitle = stringResource(if (isFemale) R.string.settings_sound_effects_desc_female else R.string.settings_sound_effects_desc),
                        checked = preferences.soundEffectsEnabled,
                        onCheckedChange = { enabled ->
                            onSoundEffectsChange(enabled)
                            if (enabled) {
                                if (isFemale) FlightSoundEffects.playDig(context)
                                else FlightSoundEffects.playTakeoff(context)
                            }
                        },
                        testTag = "switch_sound_effects"
                    )
                    AnimatedVisibility(
                        visible = preferences.soundEffectsEnabled,
                        enter = expandVertically(tween(220, easing = FlightMotion.EmphasizedDecelerate)) + fadeIn(tween(180)),
                        exit = shrinkVertically(tween(180)) + fadeOut(tween(140))
                    ) {
                        val playPreview: (() -> Unit) -> Unit = { play ->
                            view.performTickHaptic()
                            if (FlightSoundEffects.isMediaVolumeMuted(context)) {
                                currentOnShowMessage(currentContext.getString(R.string.settings_sound_media_muted_hint))
                            } else {
                                play()
                            }
                        }
                        FlowRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 52.dp, end = 16.dp, bottom = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            TextButton(
                                onClick = {
                                    playPreview {
                                        if (isFemale) FlightSoundEffects.playDig(context)
                                        else FlightSoundEffects.playTakeoff(context)
                                    }
                                },
                                modifier = Modifier.testTag("preview_takeoff_sound")
                            ) {
                                Text(
                                    text = stringResource(if (isFemale) R.string.settings_sound_preview_dig else R.string.settings_sound_preview_takeoff),
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                            TextButton(
                                onClick = {
                                    playPreview {
                                        if (isFemale) FlightSoundEffects.playDigFinish(context)
                                        else FlightSoundEffects.playLanding(context)
                                    }
                                },
                                modifier = Modifier.testTag("preview_landing_sound")
                            ) {
                                Text(
                                    text = stringResource(if (isFemale) R.string.settings_sound_preview_finish else R.string.settings_sound_preview_landing),
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                            TextButton(
                                onClick = {
                                    playPreview {
                                        if (isFemale) FlightSoundEffects.playCrystalGeyser(context)
                                        else FlightSoundEffects.playRocketLaunch(context)
                                    }
                                },
                                modifier = Modifier.testTag("preview_rocket_sound")
                            ) {
                                Text(
                                    text = stringResource(if (isFemale) R.string.settings_sound_preview_geyser else R.string.settings_sound_preview_rocket),
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        }
                    }
                    HorizontalDivider(color = LocalFlightLogColors.current.hairlineBorder)
                    SwitchSettingRow(
                        icon = Icons.Rounded.Lock,
                        title = stringResource(R.string.settings_pin_lock_title),
                        subtitle = stringResource(R.string.settings_pin_lock_desc),
                        checked = preferences.pinEnabled,
                        onCheckedChange = { wantEnable ->
                            pinDialogMode = if (wantEnable) PinDialogMode.ENABLE else PinDialogMode.DISABLE
                        },
                        testTag = "switch_pin_lock"
                    )
                    AnimatedVisibility(
                        visible = preferences.pinEnabled,
                        enter = expandVertically(tween(260, easing = FlightMotion.EmphasizedDecelerate)) + fadeIn(tween(200)),
                        exit = shrinkVertically(tween(200)) + fadeOut(tween(150))
                    ) {
                        Column {
                            HorizontalDivider(color = LocalFlightLogColors.current.hairlineBorder)
                            ClickableSettingRow(
                                icon = AppIcons.Key,
                                title = stringResource(R.string.settings_pin_change),
                                onClick = { pinDialogMode = PinDialogMode.CHANGE }
                            )
                            HorizontalDivider(color = LocalFlightLogColors.current.hairlineBorder)
                            ClickableSettingRow(
                                icon = AppIcons.PhonelinkLock,
                                title = stringResource(R.string.settings_pin_lock_now),
                                onClick = onLockNow
                            )
                        }
                    }
                    HorizontalDivider(color = LocalFlightLogColors.current.hairlineBorder)
                    ClickableSettingRow(
                        icon = AppIcons.VisibilityOff,
                        title = stringResource(R.string.settings_shield_now),
                        onClick = onEnableShieldNow
                    )
                }
            }
            }

            // Recording preferences
            item(key = "section_recording", contentType = "recording_card") {
            val preferences = currentPreferences.value
            SettingsSection(title = stringResource(R.string.settings_recording_section)) {
                AvionicsCard(modifier = Modifier.fillMaxWidth()) {
                    DurationAnchorSettingContent(
                        keepStartFixed = preferences.keepStartFixed,
                        onKeepStartFixedChange = onKeepStartFixedChange
                    )
                }
            }
            }

            // Goals
            item(key = "section_goals", contentType = "goals_card") {
            val preferences = currentPreferences.value
            SettingsSection(title = stringResource(R.string.settings_goals_section)) {
                AvionicsCard(modifier = Modifier.fillMaxWidth()) {
                    StepperSettingRow(
                        title = stringResource(R.string.settings_weekly_goal_title),
                        numericValue = preferences.weeklyGoal,
                        maxValue = EntryConstraints.MAX_WEEKLY_GOAL,
                        valueText = if (preferences.weeklyGoal == 0) {
                            stringResource(R.string.settings_weekly_goal_off)
                        } else {
                            stringResource(R.string.settings_weekly_goal_value, preferences.weeklyGoal)
                        },
                        canDecrease = preferences.weeklyGoal > 0,
                        canIncrease = preferences.weeklyGoal < EntryConstraints.MAX_WEEKLY_GOAL,
                        onDecrease = { onWeeklyGoalChange(preferences.weeklyGoal - 1) },
                        onIncrease = { onWeeklyGoalChange(preferences.weeklyGoal + 1) },
                        onValueChange = onWeeklyGoalChange,
                        inputTestTag = "input_weekly_goal"
                    )
                    HorizontalDivider(color = LocalFlightLogColors.current.hairlineBorder)
                    StepperSettingRow(
                        title = stringResource(R.string.settings_quiet_goal_title),
                        numericValue = preferences.quietGoalDays,
                        maxValue = EntryConstraints.MAX_QUIET_GOAL_DAYS,
                        valueText = if (preferences.quietGoalDays == 0) {
                            stringResource(R.string.settings_weekly_goal_off)
                        } else {
                            stringResource(R.string.settings_quiet_goal_value, preferences.quietGoalDays)
                        },
                        canDecrease = preferences.quietGoalDays > 0,
                        canIncrease = preferences.quietGoalDays < EntryConstraints.MAX_QUIET_GOAL_DAYS,
                        onDecrease = { onQuietGoalChange(preferences.quietGoalDays - 1) },
                        onIncrease = { onQuietGoalChange(preferences.quietGoalDays + 1) },
                        onValueChange = onQuietGoalChange,
                        inputTestTag = "input_quiet_goal"
                    )
                }
            }
            }

            // Appearance (App theme + Widget theme in cohesive liquid-glass card)
            item(key = "section_appearance", contentType = "appearance_card") {
            val preferences = currentPreferences.value
            SettingsSection(title = stringResource(R.string.settings_appearance_section)) {
                val isFollowingApp = preferences.widgetThemeMode == WidgetThemeMode.FOLLOW_APP
                val manualWidgetHeaderAlpha by animateFloatAsState(
                    targetValue = if (isFollowingApp) 0.46f else 1f,
                    animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
                    label = "widget_theme_header_alpha"
                )
                AvionicsCard(modifier = Modifier.fillMaxWidth()) {
                    // 0. App & Widget Language
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = AppIcons.Public,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = stringResource(R.string.settings_language_title),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = stringResource(R.string.settings_language_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        val langOptions = remember { listOf(AppLanguage.ZH_CN, AppLanguage.EN) }
                        val langLabels = remember { langOptions.map { it.nativeLabel } }
                        val langTags = remember { langOptions.map { "settings_lang_${it.code.lowercase()}" } }
                        val selectedLangIdx = langOptions.indexOf(currentLanguage).coerceAtLeast(0)
                        LiquidGlassMultiSegmentedSlider(
                            options = langLabels,
                            selectedIndex = selectedLangIdx,
                            onSelectIndex = { idx ->
                                val picked = langOptions[idx]
                                if (picked != currentLanguage) {
                                    view.performTickHaptic()
                                    onLanguageChange(picked)
                                }
                            },
                            testTags = langTags,
                            singleLineLabels = true
                        )
                    }

                    HorizontalDivider(color = LocalFlightLogColors.current.hairlineBorder)

                    // 1. APP Theme
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = AppIcons.AutoAwesome,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = stringResource(R.string.settings_app_theme_title),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = stringResource(R.string.settings_app_theme_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        val themeLabels = THEME_MODE_OPTIONS.map { stringResource(it.second) }
                        val themeTags = THEME_MODE_OPTIONS.map { "theme_mode_${it.first.name.lowercase()}" }
                        val themeIdx = THEME_MODE_OPTIONS.indexOfFirst { it.first == preferences.themeMode }
                            .coerceAtLeast(0)
                        LiquidGlassMultiSegmentedSlider(
                            options = themeLabels,
                            selectedIndex = themeIdx,
                            onSelectIndex = { idx ->
                                onThemeChange(THEME_MODE_OPTIONS[idx].first)
                            },
                            testTags = themeTags,
                            singleLineLabels = true
                        )
                    }

                    HorizontalDivider(color = LocalFlightLogColors.current.hairlineBorder)

                    // 2. Standalone Widget Follow-App Switch
                    SwitchSettingRow(
                        icon = AppIcons.Widgets,
                        title = stringResource(R.string.settings_widget_follow_app_title),
                        subtitle = stringResource(R.string.settings_widget_follow_app_desc),
                        checked = isFollowingApp,
                        onCheckedChange = { followApp ->
                            val target = if (followApp) {
                                WidgetThemeMode.FOLLOW_APP
                            } else {
                                lastManualWidgetTheme
                            }
                            onWidgetThemeChange(target)
                        },
                        testTag = "switch_widget_follow_app"
                    )

                    HorizontalDivider(color = LocalFlightLogColors.current.hairlineBorder)

                    // 3. Manual Widget Theme (dimmed & disabled when following App theme)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                    ) {
                        Column(
                            modifier = Modifier.graphicsLayer { alpha = manualWidgetHeaderAlpha }
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = AppIcons.DarkMode,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = stringResource(R.string.settings_widget_theme_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = stringResource(
                                    if (isFollowingApp) {
                                        R.string.settings_widget_theme_locked_desc
                                    } else {
                                        R.string.settings_widget_theme_desc
                                    }
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        val activeManualMode = if (isFollowingApp) {
                            lastManualWidgetTheme
                        } else {
                            preferences.widgetThemeMode
                        }
                        val widgetThemeLabels = WIDGET_THEME_OPTIONS.map { stringResource(it.second) }
                        val widgetThemeTags = WIDGET_THEME_OPTIONS.map { "widget_theme_${it.first.name.lowercase()}" }
                        val widgetThemeIdx = WIDGET_THEME_OPTIONS.indexOfFirst { it.first == activeManualMode }
                            .coerceAtLeast(0)
                        LiquidGlassMultiSegmentedSlider(
                            options = widgetThemeLabels,
                            selectedIndex = widgetThemeIdx,
                            onSelectIndex = { idx ->
                                val chosen = WIDGET_THEME_OPTIONS[idx].first
                                lastManualWidgetTheme = chosen
                                onWidgetThemeChange(chosen)
                            },
                            enabled = !isFollowingApp,
                            testTags = widgetThemeTags,
                            singleLineLabels = true
                        )
                    }
                }
            }
            }

            // About & danger action
            item(key = "section_about", contentType = "about_card") {
            val isMutating = currentIsMutating.value
            val isSavingApk = currentIsSavingApk.value
            SettingsSection(title = stringResource(R.string.settings_about_section)) {
                AvionicsCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = stringResource(R.string.settings_about_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        val isDarkAbout = LocalFlightLogColors.current.isDark
                        val apkBusy = isSharingApk || isSavingApk
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            LiquidGlassButton(
                                onClick = {
                                    if (apkBusy) return@LiquidGlassButton
                                    view.performTapHaptic()
                                    isSharingApk = true
                                    val appContext = context.applicationContext
                                    val localizedAppContext = AppLocaleHelper.wrapContext(appContext, AppLocaleHelper.currentLanguage)
                                    ApkShareHelper.ioScope.launch {
                                        val prepared = ApkShareHelper.prepareShareFile(appContext)
                                        withContext(Dispatchers.Main) {
                                            isSharingApk = false
                                            when (prepared) {
                                                is ApkShareHelper.PreparedShare.Ready -> {
                                                    val chooserTitle = localizedAppContext.getString(R.string.settings_apk_share_chooser)
                                                    val launched = ApkShareHelper.launchShareIntent(
                                                        context = currentContext,
                                                        file = prepared.file,
                                                        mimeType = prepared.mimeType,
                                                        chooserTitle = chooserTitle
                                                    )
                                                    if (!launched) {
                                                        currentOnShowMessage(localizedAppContext.getString(R.string.settings_apk_share_failed))
                                                    }
                                                }
                                                ApkShareHelper.PreparedShare.Failed -> {
                                                    currentOnShowMessage(localizedAppContext.getString(R.string.settings_apk_share_failed))
                                                }
                                            }
                                        }
                                    }
                                },
                                enabled = !apkBusy,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("share_apk_button"),
                                shape = RoundedCornerShape(14.dp),
                                tier = LiquidGlassTier.KEY,
                                glossy = true,
                                tint = MaterialTheme.colorScheme.primary.copy(alpha = if (isDarkAbout) 0.26f else 0.18f),
                                contentColor = MaterialTheme.colorScheme.onSurface,
                                borderColor = MaterialTheme.colorScheme.primary.copy(alpha = if (isDarkAbout) 0.60f else 0.48f),
                                rippleColor = MaterialTheme.colorScheme.primary
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                                ) {
                                    if (isSharingApk) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(16.dp),
                                            strokeWidth = 2.dp,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    } else {
                                        LiquidGlassIconOrb(
                                            accentColor = MaterialTheme.colorScheme.primary,
                                            size = 26.dp,
                                            shape = CircleShape,
                                            enabled = !apkBusy
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Share,
                                                contentDescription = null,
                                                modifier = Modifier.size(14.dp),
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = stringResource(
                                            if (isSharingApk) R.string.settings_apk_preparing
                                            else R.string.settings_share_apk_button
                                        ),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            val saveApkGreen = MaterialTheme.colorScheme.secondary
                            val saveApkIconInk = if (isDarkAbout) Color(0xFFA7F3D0) else Color(0xFF065F46)
                            LiquidGlassButton(
                                onClick = {
                                    if (apkBusy) return@LiquidGlassButton
                                    view.performTapHaptic()
                                    onSaveApk()
                                },
                                enabled = !apkBusy,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("save_apk_button"),
                                shape = RoundedCornerShape(14.dp),
                                tier = LiquidGlassTier.KEY,
                                glossy = true,
                                tint = saveApkGreen.copy(alpha = if (isDarkAbout) 0.32f else 0.22f),
                                contentColor = MaterialTheme.colorScheme.onSurface,
                                borderColor = saveApkGreen.copy(alpha = if (isDarkAbout) 0.65f else 0.52f),
                                rippleColor = saveApkGreen
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                                ) {
                                    if (isSavingApk) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(16.dp),
                                            strokeWidth = 2.dp,
                                            color = saveApkGreen
                                        )
                                    } else {
                                        LiquidGlassIconOrb(
                                            accentColor = saveApkGreen,
                                            size = 26.dp,
                                            shape = CircleShape,
                                            enabled = !apkBusy
                                        ) {
                                            Icon(
                                                imageVector = AppIcons.Download,
                                                contentDescription = null,
                                                modifier = Modifier.size(15.dp),
                                                tint = saveApkIconInk
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = stringResource(
                                            if (isSavingApk) R.string.settings_apk_preparing
                                            else R.string.settings_save_apk_button
                                        ),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = stringResource(R.string.settings_apk_share_hint),
                            style = MaterialTheme.typography.labelSmall,
                            color = LocalFlightLogColors.current.mutedText
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        HorizontalDivider(color = LocalFlightLogColors.current.hairlineBorder.copy(alpha = 0.55f))
                        Spacer(modifier = Modifier.height(14.dp))
                        val errorColor = MaterialTheme.colorScheme.error
                        LiquidGlassButton(
                            onClick = {
                                view.performTapHaptic()
                                showClearAllDialog = true
                            },
                            enabled = !isMutating,
                            shape = RoundedCornerShape(14.dp),
                            tier = LiquidGlassTier.BUTTON,
                            tint = errorColor.copy(alpha = if (isDarkAbout) 0.16f else 0.10f),
                            contentColor = errorColor,
                            borderColor = errorColor.copy(alpha = 0.50f),
                            rippleColor = errorColor,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("clear_all_entries_button")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Icon(
                                    imageVector = AppIcons.DeleteForever,
                                    contentDescription = null,
                                    tint = errorColor,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.settings_clear_all_button),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = errorColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
            }

            // GitHub repository liquid-glass promo card
            item(key = "section_github_promo", contentType = "github_promo_card") {
                SettingsSection(title = stringResource(R.string.settings_github_section)) {
                    GitHubPromoCard(
                        onShowMessage = currentOnShowMessage,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
        }

        ProgressiveBlurTopBar(
            isDark = isDarkTopBar,
            backdrop = settingsBarBackdrop,
            modifier = Modifier.align(Alignment.TopCenter)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 680.dp)
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TactileIconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("settings_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.cd_back),
                        tint = topBarFg
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = stringResource(R.string.settings_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = topBarFg,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }

    val activePinMode = pinDialogMode
    if (activePinMode != null) {
        PinManageDialog(
            mode = activePinMode,
            onVerifyCurrent = onVerifyPin,
            onDismiss = { pinDialogMode = null },
            onPinSaved = { pin -> onSavePin(pin) },
            onPinSaveFinished = {
                securityRefreshTick += 1
                pinDialogMode = null
            },
            onPinDisabled = {
                onDisablePin()
                securityRefreshTick += 1
                pinDialogMode = null
            }
        )
    }

    if (showPinGuide) {
        WidgetPinGuideDialog(
            oemFamily = oemFamily,
            onOpenSettings = {
                if (!FlightWidgetUpdater.openAppDetailsSettings(context)) {
                    currentOnShowMessage(currentContext.getString(R.string.settings_widget_guide_open_failed))
                }
            },
            onDismiss = { showPinGuide = false }
        )
    }

    if (showNicknameDialog) {
        NicknameEditDialog(
            initialNickname = preferences.nickname,
            gender = preferences.gender,
            onDismiss = { showNicknameDialog = false },
            onSave = { raw ->
                val clean = PreferencesRepository.sanitizeNickname(raw)
                onNicknameChange(clean)
                showNicknameDialog = false
                if (clean.isNotEmpty()) {
                    currentOnShowMessage(
                        currentContext.getString(
                            if (isFemale) R.string.settings_nickname_saved_female else R.string.settings_nickname_saved,
                            clean
                        )
                    )
                } else {
                    currentOnShowMessage(
                        currentContext.getString(
                            if (isFemale) R.string.settings_nickname_cleared_female else R.string.settings_nickname_cleared
                        )
                    )
                }
            }
        )
    }

    if (showRefGroupDialog) {
        ReferenceGroupDialog(
            selected = preferences.referenceGroup,
            gender = preferences.gender,
            onSelect = { group ->
                onReferenceGroupChange(group)
                showRefGroupDialog = false
                currentOnShowMessage(
                    currentContext.getString(
                        R.string.settings_ref_group_saved,
                        currentContext.getString(group.labelRes)
                    )
                )
            },
            onDismiss = { showRefGroupDialog = false }
        )
    }

    if (showClearAllDialog) {
        LiquidGlassConfirmDialog(
            title = stringResource(R.string.settings_clear_all_title),
            message = stringResource(R.string.settings_clear_all_message),
            confirmText = stringResource(R.string.settings_clear_all_confirm),
            cancelText = stringResource(R.string.detail_cancel),
            onConfirm = {
                view.performConfirmHaptic()
                showClearAllDialog = false
                onClearAllEntries()
            },
            onDismiss = {
                view.performTapHaptic()
                showClearAllDialog = false
            },
            icon = AppIcons.DeleteForever,
            isDestructive = true,
            dialogTestTag = "clear_all_dialog",
            confirmButtonTestTag = "confirm_clear_all_button",
            cancelButtonTestTag = "cancel_clear_all_button"
        )
    }
}

@Composable
private fun SettingsSection(
    title: String,
    content: @Composable () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
        content()
    }
}

@Composable
private fun StepperSettingRow(
    title: String,
    numericValue: Int,
    maxValue: Int,
    valueText: String,
    canDecrease: Boolean,
    canIncrease: Boolean,
    onDecrease: () -> Unit,
    onIncrease: () -> Unit,
    onValueChange: (Int) -> Unit,
    inputTestTag: String,
    minValue: Int = 0
) {
    val isDark = LocalFlightLogColors.current.isDark
    val hairlineBorder = LocalFlightLogColors.current.hairlineBorder
    val primary = MaterialTheme.colorScheme.primary
    val onSurface = MaterialTheme.colorScheme.onSurface
    val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant
    val focusManager = LocalFocusManager.current
    val focusRequester = remember { FocusRequester() }
    val tapInteraction = remember { MutableInteractionSource() }
    val inputDescription = stringResource(R.string.cd_goal_value_input, title)

    val maxDigits = remember(maxValue) { maxValue.toString().length.coerceAtLeast(1) }
    val latestNumericValue by rememberUpdatedState(numericValue)
    var isFocused by remember { mutableStateOf(false) }
    var lastCommitted by remember { mutableIntStateOf(numericValue) }
    var pendingValue by remember { mutableStateOf<Int?>(null) }
    var textFieldValue by remember {
        val initial = numericValue.toString()
        mutableStateOf(TextFieldValue(text = initial, selection = TextRange(initial.length)))
    }

    LaunchedEffect(pendingValue) {
        if (pendingValue != null) {
            delay(500L)
            pendingValue = null
            if (!isFocused) {
                val latest = latestNumericValue
                lastCommitted = latest
                val formatted = latest.toString()
                if (textFieldValue.text != formatted) {
                    textFieldValue = TextFieldValue(text = formatted, selection = TextRange(formatted.length))
                }
            }
        }
    }

    LaunchedEffect(numericValue) {
        val pending = pendingValue
        if (pending != null) {
            if (numericValue == pending) {
                pendingValue = null
                lastCommitted = numericValue
            }
            return@LaunchedEffect
        }
        if (!isFocused) {
            lastCommitted = numericValue
            val formatted = numericValue.toString()
            if (textFieldValue.text != formatted) {
                textFieldValue = TextFieldValue(text = formatted, selection = TextRange(formatted.length))
            }
        }
    }

    fun emitValue(target: Int) {
        if (target != lastCommitted) {
            lastCommitted = target
            pendingValue = target
            onValueChange(target)
        }
    }

    fun commitText() {
        val parsed = textFieldValue.text.toIntOrNull()
        val clamped = (parsed ?: minValue).coerceIn(minValue, maxValue)
        val formatted = clamped.toString()
        textFieldValue = TextFieldValue(text = formatted, selection = TextRange(formatted.length))
        emitValue(clamped)
    }

    val focusAlphaState = animateFloatAsState(
        targetValue = if (isFocused) 1f else 0f,
        animationSpec = tween(durationMillis = 180),
        label = "stepper_input_focus_$inputTestTag"
    )
    val inputShape = remember { RoundedCornerShape(12.dp) }
    val inputBaseTint = if (isDark) {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f)
    } else {
        Color.White.copy(alpha = 0.56f)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 4.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            AnimatedContent(
                targetState = numericValue to valueText,
                transitionSpec = {
                    val dir = if (targetState.first >= initialState.first) -1 else 1
                    (slideInVertically(tween(200, easing = FlightMotion.EmphasizedDecelerate)) { -dir * it / 2 } +
                        fadeIn(tween(180))) togetherWith
                        (slideOutVertically(tween(140)) { dir * it / 2 } + fadeOut(tween(120))) using
                        SizeTransform(clip = false)
                },
                contentKey = { it.first },
                label = "stepper_$title"
            ) { (_, text) ->
                Text(
                    text = text,
                    style = MonoReadoutStyle,
                    color = primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Spacer(modifier = Modifier.width(6.dp))
        TactileIconButton(
            onClick = {
                val target = (numericValue - 1).coerceIn(minValue, maxValue)
                val formatted = target.toString()
                textFieldValue = TextFieldValue(text = formatted, selection = TextRange(formatted.length))
                lastCommitted = target
                pendingValue = target
                if (isFocused) focusManager.clearFocus()
                onDecrease()
            },
            enabled = canDecrease,
            hapticTick = true
        ) {
            Icon(
                imageVector = AppIcons.Remove,
                contentDescription = stringResource(R.string.cd_decrease)
            )
        }
        Box(
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .defaultMinSize(minWidth = 54.dp, minHeight = 48.dp)
                .clickable(
                    interactionSource = tapInteraction,
                    indication = null,
                    onClick = { focusRequester.requestFocus() }
                ),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .width(54.dp)
                    .height(36.dp)
                    .liquidGlass(
                        shape = inputShape,
                        tier = LiquidGlassTier.CHIP,
                        tint = inputBaseTint,
                        borderColor = hairlineBorder,
                        borderWidth = 1.dp
                    )
                    .clip(inputShape)
                    .drawWithContent {
                        val f = focusAlphaState.value.coerceIn(0f, 1f)
                        if (f > 0.005f) {
                            drawRect(color = primary.copy(alpha = 0.12f * f))
                        }
                        drawContent()
                        val strokePx = (1.dp.toPx() + 0.65.dp.toPx() * f)
                        val half = strokePx * 0.5f
                        val radius = 12.dp.toPx()
                        val borderTint = lerp(
                            hairlineBorder.copy(alpha = if (isDark) 0.55f else 0.75f),
                            primary.copy(alpha = 0.90f),
                            f
                        )
                        drawRoundRect(
                            color = borderTint,
                            topLeft = Offset(half, half),
                            size = Size(size.width - strokePx, size.height - strokePx),
                            cornerRadius = CornerRadius(radius - half, radius - half),
                            style = Stroke(width = strokePx)
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                BasicTextField(
                    value = textFieldValue,
                    onValueChange = { incoming ->
                        val digits = incoming.text.filter { it.isDigit() }
                        if (digits.isEmpty()) {
                            textFieldValue = TextFieldValue(text = "", selection = TextRange.Zero)
                            return@BasicTextField
                        }
                        val trimmed = digits.trimStart('0').ifEmpty { "0" }.take(maxDigits + 1)
                        val parsed = trimmed.toIntOrNull() ?: maxValue
                        val clamped = parsed.coerceIn(minValue, maxValue)
                        val formatted = clamped.toString()
                        val cursor = if (formatted == incoming.text) {
                            incoming.selection.end.coerceIn(0, formatted.length)
                        } else {
                            formatted.length
                        }
                        textFieldValue = TextFieldValue(text = formatted, selection = TextRange(cursor))
                        emitValue(clamped)
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 4.dp)
                        .focusRequester(focusRequester)
                        .onFocusChanged { state ->
                            val nowFocused = state.isFocused
                            if (nowFocused && !isFocused) {
                                val currentText = textFieldValue.text
                                textFieldValue = textFieldValue.copy(
                                    selection = TextRange(0, currentText.length)
                                )
                            } else if (!nowFocused && isFocused) {
                                commitText()
                            }
                            isFocused = nowFocused
                        }
                        .semantics { contentDescription = inputDescription }
                        .testTag(inputTestTag),
                    singleLine = true,
                    textStyle = MonoReadoutStyle.copy(
                        color = if (!isFocused && numericValue == minValue) {
                            onSurfaceVariant.copy(alpha = 0.78f)
                        } else {
                            onSurface
                        },
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center
                    ),
                    cursorBrush = SolidColor(primary),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            commitText()
                            focusManager.clearFocus()
                        }
                    ),
                    decorationBox = { innerTextField ->
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            if (textFieldValue.text.isEmpty()) {
                                Text(
                                    text = minValue.toString(),
                                    style = MonoReadoutStyle.copy(
                                        color = onSurfaceVariant.copy(alpha = 0.36f),
                                        fontWeight = FontWeight.Medium,
                                        textAlign = TextAlign.Center
                                    ),
                                    maxLines = 1
                                )
                            }
                            innerTextField()
                        }
                    }
                )
            }
        }
        TactileIconButton(
            onClick = {
                val target = (numericValue + 1).coerceIn(minValue, maxValue)
                val formatted = target.toString()
                textFieldValue = TextFieldValue(text = formatted, selection = TextRange(formatted.length))
                lastCommitted = target
                pendingValue = target
                if (isFocused) focusManager.clearFocus()
                onIncrease()
            },
            enabled = canIncrease,
            hapticTick = true
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = stringResource(R.string.cd_increase)
            )
        }
    }
}

@Composable
private fun SwitchSettingRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    val view = LocalView.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable {
                view.performTickHaptic()
                onCheckedChange(!checked)
            }
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            tint = MaterialTheme.colorScheme.primary
        )
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        LiquidGlassSwitch(
            checked = checked,
            onCheckedChange = {
                view.performTickHaptic()
                onCheckedChange(it)
            }
        )
    }
}

@Composable
private fun DurationAnchorSettingContent(
    keepStartFixed: Boolean,
    onKeepStartFixedChange: (Boolean) -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Icon(
                imageVector = AppIcons.Schedule,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = colorScheme.primary
            )
            Text(
                text = stringResource(R.string.settings_duration_anchor_title),
                style = MaterialTheme.typography.bodyLarge
            )
        }

        LiquidGlassSegmentedSlider(
            leftLabel = stringResource(R.string.settings_duration_anchor_start),
            rightLabel = stringResource(R.string.settings_duration_anchor_end),
            isLeftSelected = keepStartFixed,
            onSelectionChange = onKeepStartFixedChange,
            leftTestTag = "option_keep_start_fixed",
            rightTestTag = "option_keep_end_fixed"
        )

        AnimatedContent(
            targetState = keepStartFixed,
            transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
            label = "duration_anchor_desc"
        ) { anchorStart ->
            Text(
                text = stringResource(
                    if (anchorStart) {
                        R.string.settings_duration_anchor_desc_start
                    } else {
                        R.string.settings_duration_anchor_desc_end
                    }
                ),
                style = MaterialTheme.typography.bodySmall,
                color = colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 2.dp)
            )
        }
    }
}

@Composable
private fun ClickableSettingRow(
    icon: ImageVector,
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null
) {
    val view = LocalView.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable {
                view.performTapHaptic()
                onClick()
            }
            .padding(horizontal = 16.dp, vertical = if (subtitle != null) 13.dp else 15.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            tint = MaterialTheme.colorScheme.primary
        )
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge
            )
            if (subtitle != null) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(modifier = Modifier.width(8.dp))
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            tint = LocalFlightLogColors.current.mutedText
        )
    }
}

private enum class PinManageStep {
    VERIFY_CURRENT,
    ENTER_NEW,
    CONFIRM_NEW
}

@Composable
private fun PinManageDialog(
    mode: PinDialogMode,
    onVerifyCurrent: suspend (String) -> Boolean,
    onDismiss: () -> Unit,
    onPinSaved: suspend (String) -> Boolean,
    onPinSaveFinished: () -> Unit,
    onPinDisabled: () -> Unit
) {
    val view = LocalView.current
    val scope = rememberCoroutineScope()

    var step by remember(mode) {
        mutableStateOf(
            when (mode) {
                PinDialogMode.ENABLE -> PinManageStep.ENTER_NEW
                PinDialogMode.CHANGE, PinDialogMode.DISABLE -> PinManageStep.VERIFY_CURRENT
            }
        )
    }
    var firstPin by remember(mode) { mutableStateOf<String?>(null) }
    var errorText by remember(mode) { mutableStateOf<String?>(null) }
    var resetKey by remember(mode) { mutableIntStateOf(0) }
    var errorShakeKey by remember(mode) { mutableIntStateOf(0) }
    var isSuccess by remember(mode) { mutableStateOf(false) }
    var isRejecting by remember(mode) { mutableStateOf(false) }
    var isVerifying by remember(mode) { mutableStateOf(false) }
    var encryptPhase by remember(mode) { mutableStateOf<EncryptionVisualPhase?>(null) }
    var rejectJob by remember(mode) { mutableStateOf<Job?>(null) }

    val wrongCurrentMsg = stringResource(R.string.settings_pin_verify_wrong)
    val mismatchMsg = stringResource(R.string.settings_pin_mismatch)

    val stepLabel = when (mode) {
        PinDialogMode.ENABLE -> stringResource(
            R.string.settings_pin_step_fmt,
            if (step == PinManageStep.ENTER_NEW) 1 else 2,
            2
        )
        PinDialogMode.CHANGE -> stringResource(
            R.string.settings_pin_step_fmt,
            when (step) {
                PinManageStep.VERIFY_CURRENT -> 1
                PinManageStep.ENTER_NEW -> 2
                PinManageStep.CONFIRM_NEW -> 3
            },
            3
        )
        PinDialogMode.DISABLE -> null
    }

    val titleRes = when (step) {
        PinManageStep.VERIFY_CURRENT -> if (mode == PinDialogMode.DISABLE) {
            R.string.settings_pin_verify_disable_title
        } else {
            R.string.settings_pin_verify_current_title
        }
        PinManageStep.ENTER_NEW -> R.string.settings_pin_set_title
        PinManageStep.CONFIRM_NEW -> R.string.settings_pin_confirm_title
    }
    val rotateFailedMsg = stringResource(R.string.settings_pin_rotate_failed)
    val rotatingMsg = stringResource(R.string.settings_pin_rotating)
    val subtitleText = if (isVerifying && step == PinManageStep.CONFIRM_NEW) {
        rotatingMsg
    } else {
        stringResource(
            when (step) {
                PinManageStep.VERIFY_CURRENT -> R.string.settings_pin_verify_subtitle
                PinManageStep.ENTER_NEW -> R.string.settings_pin_set_subtitle
                PinManageStep.CONFIRM_NEW -> R.string.settings_pin_confirm_subtitle
            }
        )
    }

    fun triggerReject(message: String, resetToEnterNew: Boolean = false) {
        isRejecting = true
        errorText = message
        errorShakeKey += 1
        view.performRejectHaptic()
        rejectJob?.cancel()
        rejectJob = scope.launch {
            delay(260L)
            if (resetToEnterNew) {
                firstPin = null
                step = PinManageStep.ENTER_NEW
            }
            resetKey += 1
            isRejecting = false
        }
    }

    Dialog(
        onDismissRequest = { if (!isSuccess && !isVerifying) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        // Dialog runs in a separate window; use null backdrop so keys & card render optical frosted glass safely
        CompositionLocalProvider(LocalLiquidBackdrop provides null) {
        val dialogShape = remember { RoundedCornerShape(30.dp) }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 396.dp)
                .padding(horizontal = 20.dp, vertical = 24.dp)
                .liquidGlass(
                    shape = dialogShape,
                    tier = LiquidGlassTier.BAR
                )
                .clip(dialogShape)
        ) {
            val activeEncryptPhase = encryptPhase
            AnimatedContent(
                targetState = activeEncryptPhase != null,
                transitionSpec = {
                    (fadeIn(tween(260, easing = FlightMotion.EmphasizedDecelerate)) +
                        scaleIn(tween(300, easing = FlightMotion.EmphasizedDecelerate), initialScale = 0.94f)) togetherWith
                        fadeOut(tween(180))
                },
                label = "pin_dialog_encrypt_morph"
            ) { showEncrypting ->
                if (showEncrypting && activeEncryptPhase != null) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 22.dp, vertical = 30.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        EncryptionVaultAnimationPanel(
                            phase = activeEncryptPhase,
                            compact = true
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 18.dp, vertical = 22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        PinPadContent(
                            title = stringResource(titleRes),
                            subtitle = subtitleText,
                            errorText = errorText,
                            resetKey = resetKey,
                            errorShakeKey = errorShakeKey,
                            isSuccess = isSuccess,
                            isBusy = isRejecting || isVerifying,
                            stepLabel = stepLabel,
                            compact = true,
                            onDigitChanged = {
                                if (errorText != null) errorText = null
                            },
                            onPinComplete = { entered ->
                                if (isSuccess || isRejecting || isVerifying) return@PinPadContent
                                when (step) {
                                    PinManageStep.VERIFY_CURRENT -> {
                                        isVerifying = true
                                        scope.launch {
                                            val ok = runCatching { onVerifyCurrent(entered) }.getOrDefault(false)
                                            isVerifying = false
                                            if (ok) {
                                                errorText = null
                                                if (mode == PinDialogMode.DISABLE) {
                                                    isSuccess = true
                                                    view.performConfirmHaptic()
                                                    delay(260L)
                                                    onPinDisabled()
                                                } else {
                                                    view.performTickHaptic()
                                                    step = PinManageStep.ENTER_NEW
                                                    resetKey += 1
                                                }
                                            } else {
                                                triggerReject(wrongCurrentMsg)
                                            }
                                        }
                                    }
                                    PinManageStep.ENTER_NEW -> {
                                        view.performTickHaptic()
                                        firstPin = entered
                                        errorText = null
                                        step = PinManageStep.CONFIRM_NEW
                                        resetKey += 1
                                    }
                                    PinManageStep.CONFIRM_NEW -> {
                                        if (firstPin == entered) {
                                            isVerifying = true
                                            encryptPhase = EncryptionVisualPhase.ENCRYPTING
                                            errorText = null
                                            scope.launch {
                                                val startedAt = SystemClock.elapsedRealtime()
                                                val ok = runCatching { onPinSaved(entered) }.getOrDefault(false)
                                                val remaining = (2_000L - (SystemClock.elapsedRealtime() - startedAt))
                                                    .coerceAtLeast(0L)
                                                if (remaining > 0L) delay(remaining)
                                                if (ok) {
                                                    isSuccess = true
                                                    encryptPhase = EncryptionVisualPhase.COMPLETED
                                                    view.performConfirmHaptic()
                                                    delay(880L)
                                                    onPinSaveFinished()
                                                } else {
                                                    encryptPhase = null
                                                    isVerifying = false
                                                    triggerReject(rotateFailedMsg, resetToEnterNew = true)
                                                }
                                            }
                                        } else {
                                            triggerReject(mismatchMsg, resetToEnterNew = true)
                                        }
                                    }
                                }
                            }
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        LiquidGlassButton(
                            onClick = {
                                view.performTapHaptic()
                                onDismiss()
                            },
                            enabled = !isSuccess && !isVerifying,
                            shape = RoundedCornerShape(14.dp),
                            tier = LiquidGlassTier.BUTTON,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("pin_dialog_cancel_button")
                        ) {
                            Text(
                                text = stringResource(R.string.detail_cancel),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun WidgetPinGuideDialog(
    oemFamily: OemFamily,
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit
) {
    val view = LocalView.current
    val titleRes = when (oemFamily) {
        OemFamily.VIVO -> R.string.settings_widget_guide_title_vivo
        OemFamily.XIAOMI -> R.string.settings_widget_guide_title_xiaomi
        OemFamily.HUAWEI_HARMONY -> R.string.settings_widget_guide_title_harmony
        OemFamily.HONOR -> R.string.settings_widget_guide_title_honor
        OemFamily.OTHER -> R.string.settings_widget_guide_title_generic
    }
    val introRes = when (oemFamily) {
        OemFamily.VIVO -> R.string.settings_widget_guide_intro_vivo
        OemFamily.XIAOMI -> R.string.settings_widget_guide_intro_xiaomi
        OemFamily.HUAWEI_HARMONY -> R.string.settings_widget_guide_intro_harmony
        OemFamily.HONOR -> R.string.settings_widget_guide_intro_honor
        OemFamily.OTHER -> R.string.settings_widget_guide_intro_generic
    }
    val stepResList = when (oemFamily) {
        OemFamily.VIVO -> listOf(
            R.string.settings_widget_guide_step1_vivo,
            R.string.settings_widget_guide_step2_vivo,
            R.string.settings_widget_guide_step3_vivo
        )
        OemFamily.XIAOMI -> listOf(
            R.string.settings_widget_guide_step1_xiaomi,
            R.string.settings_widget_guide_step2_xiaomi,
            R.string.settings_widget_guide_step3_xiaomi
        )
        OemFamily.HUAWEI_HARMONY -> listOf(
            R.string.settings_widget_guide_step1_harmony,
            R.string.settings_widget_guide_step2_harmony,
            R.string.settings_widget_guide_step3_harmony
        )
        OemFamily.HONOR -> listOf(
            R.string.settings_widget_guide_step1_honor,
            R.string.settings_widget_guide_step2_honor,
            R.string.settings_widget_guide_step3_honor
        )
        OemFamily.OTHER -> listOf(
            R.string.settings_widget_guide_step1_generic,
            R.string.settings_widget_guide_step2_generic
        )
    }
    val showSettingsButton = oemFamily.mayBlockPinWidget
    CompositionLocalProvider(LocalLiquidBackdrop provides null) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(26.dp),
        icon = {
            Icon(
                imageVector = AppIcons.Widgets,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Text(
                text = stringResource(titleRes),
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = stringResource(introRes),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                stepResList.forEach { stepRes ->
                    Text(
                        text = stringResource(stepRes),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        },
        confirmButton = {
            DialogActionColumn {
                if (showSettingsButton) {
                    DialogActionButton(
                        text = stringResource(R.string.settings_widget_guide_open_settings),
                        onClick = {
                            view.performTapHaptic()
                            onDismiss()
                            onOpenSettings()
                        },
                        style = DialogActionStyle.PRIMARY,
                        testTag = "widget_guide_open_settings"
                    )
                    DialogActionButton(
                        text = stringResource(R.string.settings_widget_guide_got_it),
                        onClick = {
                            view.performTapHaptic()
                            onDismiss()
                        },
                        style = DialogActionStyle.OUTLINED,
                        testTag = "widget_guide_got_it"
                    )
                } else {
                    DialogActionButton(
                        text = stringResource(R.string.settings_widget_guide_got_it),
                        onClick = {
                            view.performTapHaptic()
                            onDismiss()
                        },
                        style = DialogActionStyle.PRIMARY,
                        testTag = "widget_guide_got_it"
                    )
                }
            }
        }
    )
    }
}

@Composable
private fun NicknameEditDialog(
    initialNickname: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
    gender: UserGender = UserGender.MALE
) {
    val view = LocalView.current
    var draft by remember(initialNickname) { mutableStateOf(initialNickname) }
    var showDiscardDialog by remember { mutableStateOf(false) }
    val hasChanges = PreferencesRepository.sanitizeNickname(draft) !=
        PreferencesRepository.sanitizeNickname(initialNickname)
    val submit = {
        view.performConfirmHaptic()
        showDiscardDialog = false
        onSave(draft)
    }
    val requestDismiss = {
        if (hasChanges) {
            showDiscardDialog = true
        } else {
            onDismiss()
        }
    }

    val isDark = LocalFlightLogColors.current.isDark
    val dialogShape = remember { RoundedCornerShape(30.dp) }
    val fieldShape = remember { RoundedCornerShape(16.dp) }
    val inputContainerColor = if (isDark) {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.36f)
    } else {
        Color.White.copy(alpha = 0.62f)
    }

    Dialog(
        onDismissRequest = requestDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        CompositionLocalProvider(LocalLiquidBackdrop provides null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 396.dp)
                    .padding(horizontal = 24.dp, vertical = 24.dp)
                    .liquidGlass(
                        shape = dialogShape,
                        tier = LiquidGlassTier.BAR
                    )
                    .clip(dialogShape)
                    .testTag("nickname_edit_dialog")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 22.dp, vertical = 22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .liquidGlass(
                                shape = CircleShape,
                                tier = LiquidGlassTier.CHIP,
                                tint = MaterialTheme.colorScheme.primaryContainer.copy(
                                    alpha = if (isDark) 0.44f else 0.62f
                                ),
                                borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.40f)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Person,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = stringResource(
                            if (gender == UserGender.FEMALE) R.string.settings_nickname_dialog_title_female
                            else R.string.settings_nickname_dialog_title
                        ),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    OutlinedTextField(
                        value = draft,
                        onValueChange = { next ->
                            draft = next.replace("\n", "").replace("\r", "")
                                .take(EntryConstraints.MAX_NICKNAME_LENGTH)
                        },
                        placeholder = {
                            Text(
                                text = stringResource(
                                    if (gender == UserGender.FEMALE) R.string.settings_nickname_dialog_hint_female
                                    else R.string.settings_nickname_dialog_hint
                                ),
                                style = MaterialTheme.typography.bodyMedium
                            )
                        },
                        singleLine = true,
                        shape = fieldShape,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = inputContainerColor,
                            unfocusedContainerColor = inputContainerColor,
                            focusedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.72f),
                            unfocusedBorderColor = LocalFlightLogColors.current.hairlineBorder
                        ),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { submit() }),
                        trailingIcon = if (draft.isNotEmpty()) {
                            {
                                TactileIconButton(
                                    onClick = { draft = "" },
                                    modifier = Modifier.testTag("nickname_dialog_clear")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = stringResource(R.string.editor_clear)
                                    )
                                }
                            }
                        } else null,
                        supportingText = {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                Text(
                                    text = "${draft.length} / ${EntryConstraints.MAX_NICKNAME_LENGTH}",
                                    style = MonoReadoutStyle,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("nickname_dialog_input")
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    DialogActionColumn {
                        DialogActionButton(
                            text = stringResource(R.string.editor_confirm),
                            onClick = submit,
                            style = DialogActionStyle.SAVE,
                            testTag = "nickname_dialog_save"
                        )
                        DialogActionButton(
                            text = stringResource(R.string.detail_cancel),
                            onClick = {
                                view.performTapHaptic()
                                requestDismiss()
                            },
                            style = DialogActionStyle.OUTLINED,
                            testTag = "nickname_dialog_cancel"
                        )
                    }
                }
            }
        }
    }

    if (showDiscardDialog) {
        UnsavedChangesDialog(
            title = stringResource(R.string.nickname_discard_title),
            message = stringResource(R.string.nickname_discard_message),
            hasUnsavedContent = hasChanges,
            onContinueEditing = { showDiscardDialog = false },
            onDiscard = {
                showDiscardDialog = false
                onDismiss()
            },
            onSave = submit,
            dialogTestTag = "nickname_discard_dialog",
            saveButtonTestTag = "nickname_discard_save_button",
            keepButtonTestTag = "nickname_discard_keep_button",
            discardButtonTestTag = "nickname_discard_confirm_button"
        )
    }
}

@Composable
private fun ReferenceGroupDialog(
    selected: DurationReferenceGroup,
    onSelect: (DurationReferenceGroup) -> Unit,
    onDismiss: () -> Unit,
    gender: UserGender = UserGender.MALE
) {
    val view = LocalView.current
    val isDark = LocalFlightLogColors.current.isDark
    val dialogShape = remember { RoundedCornerShape(30.dp) }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        CompositionLocalProvider(LocalLiquidBackdrop provides null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 408.dp)
                    .padding(horizontal = 20.dp, vertical = 24.dp)
                    .liquidGlass(
                        shape = dialogShape,
                        tier = LiquidGlassTier.BAR
                    )
                    .clip(dialogShape)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .liquidGlass(
                                shape = CircleShape,
                                tier = LiquidGlassTier.CHIP,
                                tint = MaterialTheme.colorScheme.primaryContainer.copy(
                                    alpha = if (isDark) 0.44f else 0.62f
                                ),
                                borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.40f)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = AppIcons.Public,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = stringResource(R.string.settings_ref_group_dialog_title),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DurationReferenceGroup.entries.forEach { group ->
                            val isSelected = group == selected
                            LiquidGlassReferenceGroupOption(
                                group = group,
                                isSelected = isSelected,
                                gender = gender,
                                onClick = {
                                    view.performTickHaptic()
                                    onSelect(group)
                                },
                                modifier = Modifier.testTag("ref_group_option_${group.name.lowercase()}")
                            )
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .liquidGlass(
                                    shape = RoundedCornerShape(14.dp),
                                    tier = LiquidGlassTier.CHIP,
                                    tint = MaterialTheme.colorScheme.surfaceVariant.copy(
                                        alpha = if (isDark) 0.36f else 0.54f
                                    ),
                                    borderColor = LocalFlightLogColors.current.hairlineBorder
                                )
                        ) {
                            Text(
                                text = stringResource(R.string.settings_ref_group_disclaimer),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    DialogActionColumn {
                        DialogActionButton(
                            text = stringResource(R.string.detail_cancel),
                            onClick = {
                                view.performTapHaptic()
                                onDismiss()
                            },
                            style = DialogActionStyle.OUTLINED,
                            testTag = "ref_group_dialog_close"
                        )
                    }
                }
            }
        }
    }
}
