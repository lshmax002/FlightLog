package com.example.ui.components

import android.app.Activity
import android.view.HapticFeedbackConstants
import android.view.SoundEffectConstants
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.PinVerifyResult
import com.example.model.EntryConstraints
import com.example.ui.theme.LocalFlightLogColors
import com.example.ui.theme.MonoMetricStyle
import com.example.ui.theme.MonoReadoutStyle
import com.example.util.AppLocaleHelper
import com.example.util.findActivity
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberCombinedBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val PIN_SHAKE_STEPS = floatArrayOf(-14f, 14f, -10f, 10f, -5f, 5f, 0f)
private val PIN_KEYPAD_ROWS = listOf(
    listOf("1", "2", "3"),
    listOf("4", "5", "6"),
    listOf("7", "8", "9"),
    listOf("CLEAR", "0", "BACK")
)

// (xFrac, yFrac, radiusDp, phaseRad) — 10 subtle ambient stars for the lock-screen horizon
private val LOCK_STAR_SEEDS = floatArrayOf(
    0.12f, 0.14f, 1.3f, 0.2f,
    0.26f, 0.09f, 1.0f, 1.6f,
    0.84f, 0.13f, 1.5f, 2.7f,
    0.72f, 0.20f, 1.1f, 0.9f,
    0.18f, 0.30f, 1.2f, 3.8f,
    0.90f, 0.29f, 1.0f, 4.9f,
    0.08f, 0.44f, 1.1f, 2.1f,
    0.88f, 0.47f, 1.3f, 5.4f,
    0.34f, 0.18f, 0.9f, 4.2f,
    0.64f, 0.11f, 1.2f, 1.1f
)

private val UNLOCK_SPARK_TRIG = FloatArray(32).also { arr ->
    for (i in 0 until 16) {
        val rad = (i * (360.0 / 16.0) + 10.0) * (PI / 180.0)
        arr[i * 2] = cos(rad).toFloat()
        arr[i * 2 + 1] = sin(rad).toFloat()
    }
}

/**
 * Full-screen Material 3 flight-themed 6-digit app lock gate.
 * When enabled, this is the sole surface rendered until the exact 6-digit PIN is entered.
 * Pressing Back cleanly moves the app to the background rather than bypassing the lock.
 */
@Composable
fun PinLockScreen(
    nickname: String = "",
    onVerify: suspend (String) -> Boolean = { false },
    onVerifyWithResult: (suspend (String) -> PinVerifyResult)? = null,
    getLockoutRemainingMs: (suspend () -> Long)? = null,
    onUnlocked: () -> Unit,
    gender: com.example.model.UserGender = com.example.model.UserGender.MALE
) {
    val isFemale = gender == com.example.model.UserGender.FEMALE
    val context = LocalContext.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()

    BackHandler(enabled = true) {
        context.findActivity()?.moveTaskToBack(true)
    }

    var errorText by remember { mutableStateOf<String?>(null) }
    var resetKey by remember { mutableIntStateOf(0) }
    var errorShakeKey by remember { mutableIntStateOf(0) }
    var isUnlocking by remember { mutableStateOf(false) }
    var isRejecting by remember { mutableStateOf(false) }
    var isVerifying by remember { mutableStateOf(false) }
    var lockoutRemainingMs by remember { mutableLongStateOf(0L) }
    var lockoutTotalMs by remember { mutableLongStateOf(0L) }
    var rejectJob by remember { mutableStateOf<Job?>(null) }
    val unlockAnim = remember { Animatable(0f) }
    val entranceAnim = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        if (getLockoutRemainingMs != null) {
            val remaining = runCatching { getLockoutRemainingMs() }.getOrDefault(0L)
            if (remaining > 0L) {
                lockoutTotalMs = remaining
                lockoutRemainingMs = remaining
            }
        }
        entranceAnim.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 520, easing = FlightMotion.EmphasizedDecelerate)
        )
    }

    val isLockedOut = lockoutRemainingMs > 0L
    LaunchedEffect(isLockedOut) {
        if (!isLockedOut) return@LaunchedEffect
        val startDeadline = System.currentTimeMillis() + lockoutRemainingMs
        while (true) {
            val left = (startDeadline - System.currentTimeMillis()).coerceAtLeast(0L)
            lockoutRemainingMs = left
            if (left <= 0L) {
                lockoutTotalMs = 0L
                errorText = null
                break
            }
            delay(100L)
        }
    }

    val cleanName = remember(nickname) { nickname.trim() }
    val welcomeTitle = if (cleanName.isNotEmpty()) {
        stringResource(R.string.pin_welcome_user, cleanName)
    } else {
        stringResource(if (isFemale) R.string.pin_welcome_default_female else R.string.pin_welcome_default)
    }
    val wrongLabel = stringResource(R.string.pin_unlock_wrong)
    val lockedBadgeLabel = stringResource(R.string.pin_unlock_locked_badge)
    val activeLanguage by AppLocaleHelper.languageFlow.collectAsStateWithLifecycle()
    val formattedLockoutTime = remember(lockoutRemainingMs, activeLanguage) {
        val totalSec = ((lockoutRemainingMs + 999L) / 1_000L).coerceAtLeast(0L)
        if (totalSec >= 60L) {
            context.getString(R.string.pin_lockout_time_min_sec, (totalSec / 60L).toInt(), (totalSec % 60L).toInt())
        } else {
            context.getString(R.string.pin_lockout_time_sec, totalSec.toInt())
        }
    }
    val lockedMessage = if (isLockedOut) {
        stringResource(R.string.pin_unlock_locked_fmt, formattedLockoutTime)
    } else null
    val grantedLabel = if (cleanName.isNotEmpty()) {
        stringResource(R.string.pin_unlock_granted_user, cleanName)
    } else {
        stringResource(if (isFemale) R.string.pin_unlock_granted_female else R.string.pin_unlock_granted)
    }
    val extended = LocalFlightLogColors.current
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val bg = MaterialTheme.colorScheme.background
    val surfaceVariant = MaterialTheme.colorScheme.surfaceVariant
    val onBackground = MaterialTheme.colorScheme.onBackground

    // Keep State objects un-delegated so reads occur strictly in Canvas draw phase (0 idle recompositions)
    val infinite = rememberInfiniteTransition(label = "lock_ambient")
    val orbitAngleState = infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(28_000, easing = LinearEasing), RepeatMode.Restart),
        label = "lock_orbit"
    )
    val breatheState = infinite.animateFloat(
        initialValue = 0.14f,
        targetValue = 0.28f,
        animationSpec = infiniteRepeatable(tween(2_800, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "lock_breathe"
    )
    val bgBrush = remember(bg, surfaceVariant, extended.isDark) {
        Brush.verticalGradient(
            colors = listOf(
                bg.copy(alpha = if (extended.isDark) 0.18f else 0.12f),
                surfaceVariant.copy(alpha = if (extended.isDark) 0.16f else 0.20f),
                bg.copy(alpha = if (extended.isDark) 0.30f else 0.22f)
            )
        )
    }
    val scrimBrush = remember(bg, extended.isDark) {
        Brush.verticalGradient(
            listOf(
                bg.copy(alpha = if (extended.isDark) 0.26f else 0.28f),
                bg.copy(alpha = if (extended.isDark) 0.50f else 0.46f)
            )
        )
    }
    val sweepBrush = remember(primary, secondary) {
        Brush.sweepGradient(
            0.0f to Color.Transparent,
            0.74f to Color.Transparent,
            0.94f to primary.copy(alpha = 0.36f),
            1.0f to secondary.copy(alpha = 0.52f)
        )
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                if (isUnlocking) {
                    val t = unlockAnim.value
                    alpha = if (t > 0.70f) (1f - (t - 0.70f) / 0.30f).coerceIn(0f, 1f) else 1f
                    val s = 1f + t * 0.03f
                    scaleX = s
                    scaleY = s
                } else {
                    alpha = 1f
                    scaleX = 1f
                    scaleY = 1f
                }
            }
            .background(bgBrush)
            .testTag("pin_lock_screen")
    ) {
        val isShortScreen = maxHeight < 700.dp
        val isUltraShort = maxHeight < 580.dp
        val outerBackdrop = LocalLiquidBackdrop.current
        val pinDecorBackdrop = if (outerBackdrop != null) rememberLayerBackdrop() else null
        val combinedPinBackdrop = if (outerBackdrop != null && pinDecorBackdrop != null) {
            rememberCombinedBackdrop(outerBackdrop, pinDecorBackdrop)
        } else {
            outerBackdrop
        }

        // Capture horizon + scrim + orbital contour rings as a sibling layer so the glass keypad refracts them
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(if (pinDecorBackdrop != null) Modifier.layerBackdrop(pinDecorBackdrop) else Modifier)
        ) {
        // Subtle serene aviation horizon backdrop
        Image(
            painter = painterResource(
                id = if (extended.isDark) {
                    R.drawable.img_auth_horizon_1797411347955
                } else {
                    R.drawable.img_auth_horizon_light
                }
            ),
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
            alpha = if (extended.isDark) 0.28f else 0.42f
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(scrimBrush)
        )

        // Concentric altitude contour rings + orbital sweep + cached ambient glow (0 per-frame shader allocs)
        Spacer(
            modifier = Modifier
                .fillMaxSize()
                .drawWithCache {
                    if (size.width <= 0.5f || size.height <= 0.5f) return@drawWithCache onDrawBehind {}
                    val anchor = Offset(size.width / 2f, size.height * if (isShortScreen) 0.22f else 0.24f)
                    val baseR = size.minDimension * 0.22f
                    val glowR = (baseR * 2.1f).coerceAtLeast(1f)
                    val idleGlowBrush = Brush.radialGradient(
                        colors = listOf(primary, Color.Transparent),
                        center = anchor,
                        radius = glowR
                    )
                    val unlockGlowBrush = Brush.radialGradient(
                        colors = listOf(lerp(primary, secondary, 0.55f), Color.Transparent),
                        center = anchor,
                        radius = glowR
                    )
                    val ringStroke = Stroke(width = 1.dp.toPx())
                    val dashedStroke = Stroke(
                        width = 1.1.dp.toPx(),
                        cap = StrokeCap.Round,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 16f), 0f)
                    )
                    val sweepStroke = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
                    val ringBaseAlpha = if (extended.isDark) 0.14f else 0.11f
                    val sweepR = baseR * 1.14f
                    val counterR = baseR * 1.56f
                    val starColor = if (extended.isDark) onBackground else primary
                    val starMaxAlpha = if (extended.isDark) 0.50f else 0.24f
                    val starCount = LOCK_STAR_SEEDS.size / 4
                    val tx = anchor.x - size.width / 2f
                    val ty = anchor.y - size.height / 2f
                    val localCenter = Offset(size.width / 2f, size.height / 2f)

                    onDrawBehind {
                        val orbitAngle = orbitAngleState.value
                        val breathe = breatheState.value
                        val glowAlpha = if (extended.isDark) breathe else breathe * 0.65f
                        drawCircle(
                            brush = if (isUnlocking) unlockGlowBrush else idleGlowBrush,
                            radius = glowR,
                            center = anchor,
                            alpha = glowAlpha
                        )
                        val phaseShift = orbitAngle * (PI.toFloat() / 90f)
                        for (i in 0 until starCount) {
                            val base = i * 4
                            val twinkle = 0.35f + 0.65f * ((sin((phaseShift + LOCK_STAR_SEEDS[base + 3]).toDouble()).toFloat() + 1f) * 0.5f)
                            drawCircle(
                                color = starColor.copy(alpha = starMaxAlpha * twinkle),
                                radius = LOCK_STAR_SEEDS[base + 2].dp.toPx() * (0.8f + 0.35f * twinkle),
                                center = Offset(size.width * LOCK_STAR_SEEDS[base], size.height * LOCK_STAR_SEEDS[base + 1])
                            )
                        }
                        for (i in 1..4) {
                            drawCircle(
                                color = primary.copy(alpha = ringBaseAlpha / i),
                                radius = baseR * (0.72f + i * 0.42f),
                                center = anchor,
                                style = ringStroke
                            )
                        }
                        translate(tx, ty) {
                            rotate(orbitAngle, pivot = localCenter) {
                                drawCircle(
                                    brush = sweepBrush,
                                    radius = sweepR,
                                    center = localCenter,
                                    style = sweepStroke
                                )
                            }
                            rotate(-orbitAngle * 0.65f, pivot = localCenter) {
                                drawCircle(
                                    color = secondary.copy(alpha = if (extended.isDark) 0.22f else 0.16f),
                                    radius = counterR,
                                    center = localCenter,
                                    style = dashedStroke
                                )
                            }
                        }
                    }
                }
        )

        }

        CompositionLocalProvider(LocalLiquidBackdrop provides combinedPinBackdrop) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .then(if (isUltraShort) Modifier.verticalScroll(rememberScrollState()) else Modifier)
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = if (isShortScreen) 14.dp else 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top discreet avionics liquid glass badge
            Box(
                modifier = Modifier
                    .graphicsLayer {
                        val e = ((entranceAnim.value - 0.0f) / 0.65f).coerceIn(0f, 1f)
                        alpha = e
                        translationY = (1f - e) * -14.dp.toPx()
                    }
                    .liquidGlass(
                        shape = RoundedCornerShape(999.dp),
                        tier = LiquidGlassTier.CHIP,
                        tint = if (isLockedOut) {
                            MaterialTheme.colorScheme.errorContainer.copy(alpha = if (extended.isDark) 0.56f else 0.72f)
                        } else {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (extended.isDark) 0.42f else 0.54f)
                        },
                        borderColor = if (isLockedOut) {
                            MaterialTheme.colorScheme.error.copy(alpha = 0.55f)
                        } else {
                            primary.copy(alpha = 0.36f)
                        }
                    )
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = if (isUnlocking) AppIcons.VerifiedUser else Icons.Rounded.Lock,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                        tint = when {
                            isUnlocking -> secondary
                            isLockedOut -> MaterialTheme.colorScheme.error
                            else -> primary
                        }
                    )
                    Text(
                        text = if (isLockedOut) lockedBadgeLabel else stringResource(R.string.pin_lock_badge),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isLockedOut) MaterialTheme.colorScheme.onErrorContainer
                        else MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }

            AnimatedVisibility(
                visible = isLockedOut,
                enter = fadeIn(tween(200)) + expandVertically(tween(240, easing = FlightMotion.EmphasizedDecelerate)),
                exit = fadeOut(tween(160)) + shrinkVertically(tween(180))
            ) {
                val progress = if (lockoutTotalMs > 0L) {
                    (lockoutRemainingMs.toFloat() / lockoutTotalMs.toFloat()).coerceIn(0f, 1f)
                } else 0f
                val errColor = MaterialTheme.colorScheme.error
                Box(
                    modifier = Modifier
                        .padding(top = 12.dp)
                        .fillMaxWidth()
                        .widthIn(max = 320.dp)
                        .liquidGlass(
                            shape = RoundedCornerShape(16.dp),
                            tier = LiquidGlassTier.CHIP,
                            tint = MaterialTheme.colorScheme.errorContainer.copy(alpha = if (extended.isDark) 0.48f else 0.65f),
                            borderColor = errColor.copy(alpha = 0.45f)
                        )
                        .clip(RoundedCornerShape(16.dp))
                        .testTag("pin_lockout_banner")
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = lockedMessage.orEmpty(),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(3.dp)
                                .background(errColor.copy(alpha = 0.14f))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(progress)
                                    .height(3.dp)
                                    .background(errColor.copy(alpha = 0.80f))
                            )
                        }
                    }
                }
            }

            if (isUltraShort) {
                Spacer(modifier = Modifier.height(14.dp))
            } else {
                Spacer(modifier = Modifier.weight(if (isShortScreen) 0.6f else 1f))
            }

            PinPadContent(
                modifier = Modifier.graphicsLayer {
                    val e = ((entranceAnim.value - 0.10f) / 0.90f).coerceIn(0f, 1f)
                    alpha = e
                    translationY = (1f - e) * 20.dp.toPx()
                    val s = 0.96f + e * 0.04f
                    scaleX = s
                    scaleY = s
                },
                title = if (isUnlocking) grantedLabel else welcomeTitle,
                subtitle = if (isUnlocking || isLockedOut) "" else stringResource(R.string.pin_unlock_subtitle),
                errorText = when {
                    isUnlocking -> null
                    isLockedOut -> lockedMessage
                    else -> errorText
                },
                resetKey = resetKey,
                errorShakeKey = errorShakeKey,
                isSuccess = isUnlocking,
                isBusy = isRejecting || isVerifying || isLockedOut,
                unlockProgressProvider = { if (isUnlocking) unlockAnim.value else 0f },
                compact = isShortScreen,
                onDigitChanged = {
                    if (errorText != null) errorText = null
                },
                onPinComplete = { pin ->
                    if (isUnlocking || isRejecting || isVerifying || isLockedOut) return@PinPadContent
                    isVerifying = true
                    scope.launch {
                        val result = runCatching {
                            if (onVerifyWithResult != null) {
                                onVerifyWithResult(pin)
                            } else {
                                if (onVerify(pin)) PinVerifyResult.Success
                                else PinVerifyResult.Wrong(failedAttempts = 0, remainingAttemptsBeforeLockout = 5)
                            }
                        }.getOrDefault(PinVerifyResult.Wrong(failedAttempts = 0, remainingAttemptsBeforeLockout = 5))
                        isVerifying = false
                        when (result) {
                            PinVerifyResult.Success -> {
                                errorText = null
                                lockoutRemainingMs = 0L
                                lockoutTotalMs = 0L
                                isUnlocking = true
                                view.performConfirmHaptic()
                                unlockAnim.snapTo(0f)
                                unlockAnim.animateTo(1f, tween(durationMillis = 520, easing = LinearEasing))
                                onUnlocked()
                            }
                            is PinVerifyResult.LockedOut -> {
                                isRejecting = true
                                lockoutTotalMs = result.remainingMs
                                lockoutRemainingMs = result.remainingMs
                                errorText = null
                                errorShakeKey += 1
                                view.performRejectHaptic()
                                rejectJob?.cancel()
                                rejectJob = scope.launch {
                                    delay(260L)
                                    resetKey += 1
                                    isRejecting = false
                                }
                            }
                            is PinVerifyResult.Wrong -> {
                                isRejecting = true
                                errorText = if (result.remainingAttemptsBeforeLockout in 1..2) {
                                    context.getString(
                                        R.string.pin_unlock_wrong_attempts_left,
                                        result.remainingAttemptsBeforeLockout
                                    )
                                } else {
                                    wrongLabel
                                }
                                errorShakeKey += 1
                                view.performRejectHaptic()
                                rejectJob?.cancel()
                                rejectJob = scope.launch {
                                    delay(240L)
                                    resetKey += 1
                                    isRejecting = false
                                }
                            }
                        }
                    }
                }
            )

            if (isUltraShort) {
                Spacer(modifier = Modifier.height(14.dp))
            } else {
                Spacer(modifier = Modifier.weight(if (isShortScreen) 0.5f else 0.9f))
            }

            // Subtle reminder: no bypass/reset on lock screen
            Text(
                text = stringResource(R.string.pin_unlock_footer_hint),
                style = MaterialTheme.typography.labelSmall,
                color = extended.mutedText,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .padding(horizontal = 16.dp)
                    .graphicsLayer {
                        val e = ((entranceAnim.value - 0.30f) / 0.70f).coerceIn(0f, 1f)
                        alpha = e
                    }
            )
        }
        }

        // Foreground takeoff celebration FX overlay on successful unlock (cached shaders/paths)
        if (isUnlocking) {
            val brightColor = if (extended.isDark) onBackground else Color.White
            val goldColor = MaterialTheme.colorScheme.tertiary
            Spacer(
                modifier = Modifier
                    .fillMaxSize()
                    .drawWithCache {
                        val origin = Offset(size.width / 2f, size.height * if (isShortScreen) 0.22f else 0.24f)
                        val flashR = 110.dp.toPx().coerceAtLeast(1f)
                        val haloR = 32.dp.toPx().coerceAtLeast(1f)
                        val flashBrush = Brush.radialGradient(
                            colors = listOf(brightColor.copy(alpha = 0.85f), secondary.copy(alpha = 0.42f), Color.Transparent),
                            center = origin,
                            radius = flashR
                        )
                        val planeHaloBrush = Brush.radialGradient(
                            colors = listOf(brightColor.copy(alpha = 0.55f), primary.copy(alpha = 0.25f), Color.Transparent),
                            center = Offset.Zero,
                            radius = haloR
                        )
                        val upperPath = Path()
                        val lowerPath = Path()
                        val creasePath = Path()
                        val starPath = Path()
                        onDrawBehind {
                            val t = unlockAnim.value
                            if (t > 0.008f) {
                                if (extended.isFemale) {
                                    drawUnlockExcavatorCrystalFx(
                                        t = t,
                                        origin = origin,
                                        primary = primary,
                                        secondary = secondary,
                                        gold = goldColor,
                                        bright = brightColor,
                                        flashBrush = flashBrush,
                                        flashRadius = flashR,
                                        gemHaloBrush = planeHaloBrush,
                                        gemHaloRadius = haloR,
                                        gemPath = upperPath,
                                        starPath = starPath
                                    )
                                } else {
                                    drawUnlockTakeoffFx(
                                        t = t,
                                        origin = origin,
                                        primary = primary,
                                        secondary = secondary,
                                        gold = goldColor,
                                        bright = brightColor,
                                        flashBrush = flashBrush,
                                        flashRadius = flashR,
                                        planeHaloBrush = planeHaloBrush,
                                        planeHaloRadius = haloR,
                                        upperPath = upperPath,
                                        lowerPath = lowerPath,
                                        creasePath = creasePath,
                                        starPath = starPath
                                    )
                                }
                            }
                        }
                    }
            )
        }
    }
}

/**
 * Reusable 6-digit Material 3 takeoff-themed PIN entry pad with:
 * - Animated preflight charge ring + plane emblem
 * - 6-beacon illuminated runway indicator with spring bounce & error shake
 * - Expressive tactile digit keys (spring scale, corner morph, color shift, ripple, haptics)
 */
@Composable
fun PinPadContent(
    title: String,
    subtitle: String,
    errorText: String?,
    onPinComplete: (String) -> Unit,
    modifier: Modifier = Modifier,
    pinLength: Int = EntryConstraints.PIN_LENGTH,
    resetKey: Int = 0,
    errorShakeKey: Int = 0,
    isSuccess: Boolean = false,
    isBusy: Boolean = false,
    unlockProgressProvider: () -> Float = { 0f },
    stepLabel: String? = null,
    compact: Boolean = false,
    onDigitChanged: ((Int) -> Unit)? = null
) {
    val view = LocalView.current
    val padScope = rememberCoroutineScope()
    var digits by remember(resetKey) { mutableStateOf("") }
    var isErrorFlashing by remember(resetKey) { mutableStateOf(false) }

    // Shared optical light-source state for sustained press-and-hold + smooth lingering release glow
    var lastLightRow by remember { mutableIntStateOf(-1) }
    var lastLightCol by remember { mutableIntStateOf(-1) }
    val activePressedKeys = remember { ArrayDeque<Pair<Int, Int>>() }
    val ambientPulse = remember { Animatable(0f) }
    val ambientSpread = remember { Animatable(0f) }
    var lightAnimJob by remember { mutableStateOf<Job?>(null) }
    var spreadAnimJob by remember { mutableStateOf<Job?>(null) }

    fun startSustainedLight(row: Int, col: Int) {
        val key = row to col
        activePressedKeys.remove(key)
        activePressedKeys.addLast(key)
        val switchedOrigin = lastLightRow != row || lastLightCol != col
        lastLightRow = row
        lastLightCol = col

        lightAnimJob?.cancel()
        lightAnimJob = padScope.launch {
            val remaining = (1f - ambientPulse.value).coerceIn(0f, 1f)
            if (remaining > 0.01f) {
                ambientPulse.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(
                        durationMillis = (110f * remaining).toInt().coerceAtLeast(45),
                        easing = FlightMotion.EmphasizedDecelerate
                    )
                )
            }
        }
        if (switchedOrigin || ambientSpread.value < 0.99f) {
            spreadAnimJob?.cancel()
            spreadAnimJob = padScope.launch {
                if (switchedOrigin && ambientPulse.value < 0.35f) {
                    ambientSpread.snapTo(0f)
                }
                ambientSpread.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 200, easing = FlightMotion.EmphasizedDecelerate)
                )
            }
        }
    }

    fun releaseSustainedLight(row: Int, col: Int) {
        val removed = activePressedKeys.remove(row to col)
        if (!removed) return
        val nextHeld = activePressedKeys.lastOrNull()
        if (nextHeld != null) {
            lastLightRow = nextHeld.first
            lastLightCol = nextHeld.second
            return
        }
        lightAnimJob?.cancel()
        lightAnimJob = padScope.launch {
            // Ensure ultra-short taps still bloom visibly before lingering out smoothly
            if (ambientPulse.value < 0.92f) {
                ambientPulse.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 65, easing = FlightMotion.EmphasizedDecelerate)
                )
            }
            ambientPulse.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 620, easing = FlightMotion.EmphasizedDecelerate)
            )
            ambientSpread.snapTo(0f)
        }
    }

    fun emitKeyTapFallback(row: Int, col: Int) {
        if (activePressedKeys.isNotEmpty()) return
        val originChanged = lastLightRow != row || lastLightCol != col
        if (!originChanged && ambientPulse.value >= 0.45f) return
        lastLightRow = row
        lastLightCol = col
        lightAnimJob?.cancel()
        lightAnimJob = padScope.launch {
            if (ambientPulse.value < 0.95f) {
                ambientPulse.snapTo(maxOf(ambientPulse.value, 0.86f))
                ambientPulse.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 55, easing = FlightMotion.EmphasizedDecelerate)
                )
            }
            ambientPulse.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 620, easing = FlightMotion.EmphasizedDecelerate)
            )
            ambientSpread.snapTo(0f)
        }
        spreadAnimJob?.cancel()
        spreadAnimJob = padScope.launch {
            ambientSpread.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 180, easing = FlightMotion.EmphasizedDecelerate)
            )
        }
    }

    LaunchedEffect(isSuccess, isBusy) {
        if ((isSuccess || isBusy) && activePressedKeys.isNotEmpty()) {
            activePressedKeys.clear()
            lightAnimJob?.cancel()
            lightAnimJob = padScope.launch {
                ambientPulse.animateTo(
                    targetValue = 0f,
                    animationSpec = tween(durationMillis = 480, easing = FlightMotion.EmphasizedDecelerate)
                )
                ambientSpread.snapTo(0f)
            }
        }
    }

    val shakeOffset = remember { Animatable(0f) }
    LaunchedEffect(errorShakeKey) {
        if (errorShakeKey > 0) {
            isErrorFlashing = true
            for (target in PIN_SHAKE_STEPS) {
                shakeOffset.animateTo(target, tween(42, easing = LinearEasing))
            }
        }
    }

    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val errorColor = MaterialTheme.colorScheme.error
    val extended = LocalFlightLogColors.current

    val progressTarget = when {
        isSuccess -> 1f
        else -> (digits.length.toFloat() / pinLength.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
    }
    val animatedProgressState = animateFloatAsState(
        targetValue = progressTarget,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
        label = "pin_charge_progress"
    )
    val accentColor by animateColorAsState(
        targetValue = when {
            isSuccess -> secondary
            isErrorFlashing || errorText != null -> errorColor
            else -> primary
        },
        animationSpec = tween(200),
        label = "pin_accent"
    )

    val emblemSize = if (compact) 68.dp else 82.dp
    val keySize = if (compact) 60.dp else 72.dp
    val keyHorizGap = if (compact) 16.dp else 22.dp
    val keyVertGap = if (compact) 10.dp else 14.dp

    Column(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 340.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (stepLabel != null) {
            Box(
                modifier = Modifier.liquidGlass(
                    shape = RoundedCornerShape(999.dp),
                    tier = LiquidGlassTier.CHIP,
                    tint = MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (extended.isDark) 0.44f else 0.56f),
                    borderColor = primary.copy(alpha = 0.34f)
                )
            ) {
                Text(
                    text = stepLabel,
                    style = MonoReadoutStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                )
            }
            Spacer(modifier = Modifier.height(if (compact) 10.dp else 14.dp))
        }

        // Preflight charge ring + ascending paper plane emblem
        Box(
            modifier = Modifier.size(emblemSize + 18.dp),
            contentAlignment = Alignment.Center
        ) {
            val trackColor = extended.hairlineBorder
            Canvas(modifier = Modifier.fillMaxSize()) {
                val stroke = 3.dp.toPx()
                val inset = stroke / 2f + 2.dp.toPx()
                val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
                drawArc(
                    color = trackColor.copy(alpha = 0.7f),
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                )
                val animatedProgress = animatedProgressState.value
                if (animatedProgress > 0.005f) {
                    val clampedProgress = animatedProgress.coerceIn(0f, 1f)
                    val sweep = 360f * clampedProgress
                    drawArc(
                        color = accentColor,
                        startAngle = -90f,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(width = stroke + 0.6.dp.toPx(), cap = StrokeCap.Round)
                    )
                    // Delicate luminous tip bead gliding along the charge arc; fades out once the ring is full
                    val tipAlpha = if (isSuccess) {
                        0f
                    } else {
                        ((0.992f - animatedProgress) / 0.036f).coerceIn(0f, 1f)
                    }
                    if (tipAlpha > 0.01f) {
                        val tipRad = Math.toRadians((-90f + sweep).toDouble())
                        val r = arcSize.width * 0.5f
                        val tip = Offset(
                            x = inset + r + (cos(tipRad) * r).toFloat(),
                            y = inset + r + (sin(tipRad) * r).toFloat()
                        )
                        drawCircle(
                            color = lerp(accentColor, Color.White, 0.55f).copy(alpha = 0.40f * tipAlpha),
                            radius = stroke * 1.9f,
                            center = tip
                        )
                        drawCircle(
                            color = lerp(accentColor, Color.White, 0.78f).copy(alpha = 0.85f * tipAlpha),
                            radius = stroke * 0.72f,
                            center = tip
                        )
                    }
                }
            }
            val emblemScaleState = animateFloatAsState(
                targetValue = if (isSuccess) 1.08f else 1f + digits.length * 0.01f,
                animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
                label = "emblem_scale"
            )
            Box(
                modifier = Modifier
                    .size(emblemSize)
                    .graphicsLayer {
                        val s = emblemScaleState.value
                        scaleX = s
                        scaleY = s
                    }
                    .liquidGlass(
                        shape = CircleShape,
                        tier = LiquidGlassTier.KEY,
                        tint = if (isSuccess) {
                            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = if (extended.isDark) 0.58f else 0.72f)
                        } else {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (extended.isDark) 0.44f else 0.62f)
                        },
                        borderColor = accentColor.copy(alpha = 0.58f),
                        borderWidth = 1.4.dp
                    ),
                contentAlignment = Alignment.Center
            ) {
                Box(contentAlignment = Alignment.Center) {
                    val lift = digits.length * 1.1f
                    // Read unlockProgressProvider strictly inside graphicsLayer (0 recompositions during unlock)
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = secondary,
                        modifier = Modifier
                            .size(if (compact) 30.dp else 34.dp)
                            .graphicsLayer {
                                alpha = if (isSuccess && unlockProgressProvider() <= 0.02f) 1f else 0f
                            }
                    )
                    if (extended.isFemale) {
                        val excavatorPath = remember { Path() }
                        Canvas(
                            modifier = Modifier
                                .size(if (compact) 36.dp else 42.dp)
                                .graphicsLayer {
                                    alpha = if (!isSuccess) {
                                        1f
                                    } else {
                                        val p = unlockProgressProvider()
                                        if (p <= 0.02f) 0f else (1f - p / 0.16f).coerceIn(0f, 1f)
                                    }
                                    translationX = lift * 0.6f
                                    translationY = -lift * 0.4f
                                }
                        ) {
                            drawVectorExcavator(
                                center = Offset(size.width * 0.44f, size.height * 0.58f),
                                scalePx = (if (compact) 26.dp else 30.dp).toPx(),
                                boomAngleDeg = -36f - digits.length * 3.5f,
                                stickAngleDeg = 64f + digits.length * 2.5f,
                                bucketAngleDeg = 52f - digits.length * 3f,
                                beaconGlow = (digits.length / 6f).coerceIn(0.2f, 1f),
                                path = excavatorPath
                            )
                        }
                    } else {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier
                                .size(if (compact) 28.dp else 32.dp)
                                .graphicsLayer {
                                    alpha = if (!isSuccess) {
                                        1f
                                    } else {
                                        val p = unlockProgressProvider()
                                        if (p <= 0.02f) 0f else (1f - p / 0.16f).coerceIn(0f, 1f)
                                    }
                                    translationX = lift
                                    translationY = -lift
                                    rotationZ = -35f
                                }
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(if (compact) 12.dp else 18.dp))

        AnimatedContent(
            targetState = title,
            transitionSpec = {
                (fadeIn(tween(200)) + slideInVertically(tween(200)) { it / 4 }) togetherWith
                    (fadeOut(tween(150)) + slideOutVertically(tween(150)) { -it / 4 })
            },
            label = "pin_title_anim"
        ) { currentTitle ->
            Text(
                text = currentTitle,
                style = if (compact) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = if (isSuccess) secondary else MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center
            )
        }

        val caption = errorText ?: subtitle
        if (caption.isNotEmpty() || errorText != null) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = caption,
                style = MaterialTheme.typography.bodySmall,
                color = if (errorText != null) errorColor else MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.heightIn(min = 20.dp)
            )
        }

        Spacer(modifier = Modifier.height(if (compact) 16.dp else 24.dp))

        // 6-beacon illuminated runway indicator housed inside a sleek liquid glass capsule tray
        val trayGlowColor = if (extended.isDark) lerp(primary, Color.White, 0.72f) else lerp(primary, Color.White, 0.58f)
        Box(
            modifier = Modifier
                .offset { IntOffset(shakeOffset.value.dp.roundToPx(), 0) }
                .liquidGlass(
                    shape = RoundedCornerShape(999.dp),
                    tier = LiquidGlassTier.CHIP,
                    borderColor = when {
                        isSuccess -> secondary.copy(alpha = 0.55f)
                        isErrorFlashing || errorText != null -> errorColor.copy(alpha = 0.60f)
                        else -> Color.Unspecified
                    }
                )
                .clip(RoundedCornerShape(999.dp))
                .drawBehind {
                    val wave = ambientPulse.value
                    val srcRow = lastLightRow
                    val srcCol = lastLightCol
                    if (wave > 0.005f && srcRow in 0..1 && srcCol in 0..2) {
                        val rowFactor = if (srcRow == 0) 1f else 0.42f
                        val strength = (wave * rowFactor).coerceIn(0f, 1f)
                        val xFrac = when (srcCol) {
                            0 -> 0.18f
                            1 -> 0.50f
                            else -> 0.82f
                        }
                        val edgeCenter = Offset(size.width * xFrac, size.height)
                        val glowR = size.width * 0.46f
                        val brush = Brush.radialGradient(
                            0.0f to trayGlowColor.copy(alpha = (if (extended.isDark) 0.46f else 0.58f) * strength),
                            0.52f to primary.copy(alpha = (if (extended.isDark) 0.18f else 0.22f) * strength),
                            1.0f to Color.Transparent,
                            center = edgeCenter,
                            radius = glowR
                        )
                        val cr = CornerRadius(size.height * 0.5f, size.height * 0.5f)
                        val strokePx = 1.55.dp.toPx()
                        drawRoundRect(brush = brush, alpha = 0.14f, cornerRadius = cr)
                        drawRoundRect(
                            brush = brush,
                            topLeft = Offset(strokePx * 0.5f, strokePx * 0.5f),
                            size = Size(size.width - strokePx, size.height - strokePx),
                            cornerRadius = cr,
                            style = Stroke(width = strokePx)
                        )
                    }
                }
                .padding(horizontal = 20.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            RunwayPinIndicator(
                pinLength = pinLength,
                filledCount = if (isSuccess) pinLength else digits.length,
                accentColor = accentColor,
                isError = isErrorFlashing || errorText != null,
                isSuccess = isSuccess,
                modifier = Modifier.testTag("pin_runway_indicator")
            )
        }

        Spacer(modifier = Modifier.height(if (compact) 6.dp else 10.dp))
        Text(
            text = stringResource(R.string.pin_digit_progress, if (isSuccess) pinLength else digits.length, pinLength),
            style = MonoReadoutStyle.copy(fontSize = 11.sp),
            color = extended.mutedText
        )

        Spacer(modifier = Modifier.height(if (compact) 18.dp else 28.dp))

        // Tactile Material 3 Numeric Keypad
        val inputEnabled = !isSuccess && !isBusy
        Column(verticalArrangement = Arrangement.spacedBy(keyVertGap)) {
            PIN_KEYPAD_ROWS.forEachIndexed { rowIdx, row ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(keyHorizGap),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    row.forEachIndexed { colIdx, key ->
                        when (key) {
                            "CLEAR" -> {
                                val visible = digits.isNotEmpty() && !isSuccess
                                PinActionKey(
                                    icon = Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.cd_pin_clear),
                                    size = keySize,
                                    visible = visible,
                                    enabled = visible && inputEnabled,
                                    rowIdx = rowIdx,
                                    colIdx = colIdx,
                                    lightRowProvider = { lastLightRow },
                                    lightColProvider = { lastLightCol },
                                    lightPulseProvider = { ambientPulse.value },
                                    lightSpreadProvider = { ambientSpread.value },
                                    onPressChanged = { pressed ->
                                        if (pressed) startSustainedLight(rowIdx, colIdx)
                                        else releaseSustainedLight(rowIdx, colIdx)
                                    },
                                    onClick = {
                                        if (!inputEnabled) return@PinActionKey
                                        emitKeyTapFallback(rowIdx, colIdx)
                                        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                        view.playSoundEffect(SoundEffectConstants.CLICK)
                                        isErrorFlashing = false
                                        digits = ""
                                        onDigitChanged?.invoke(0)
                                    },
                                    modifier = Modifier.testTag("pin_clear")
                                )
                            }
                            "BACK" -> {
                                PinActionKey(
                                    icon = AppIcons.Backspace,
                                    contentDescription = stringResource(R.string.cd_pin_backspace),
                                    size = keySize,
                                    visible = true,
                                    enabled = digits.isNotEmpty() && inputEnabled,
                                    rowIdx = rowIdx,
                                    colIdx = colIdx,
                                    lightRowProvider = { lastLightRow },
                                    lightColProvider = { lastLightCol },
                                    lightPulseProvider = { ambientPulse.value },
                                    lightSpreadProvider = { ambientSpread.value },
                                    onPressChanged = { pressed ->
                                        if (pressed) startSustainedLight(rowIdx, colIdx)
                                        else releaseSustainedLight(rowIdx, colIdx)
                                    },
                                    onClick = {
                                        if (!inputEnabled) return@PinActionKey
                                        emitKeyTapFallback(rowIdx, colIdx)
                                        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                        view.playSoundEffect(SoundEffectConstants.CLICK)
                                        isErrorFlashing = false
                                        val updated = digits.dropLast(1)
                                        digits = updated
                                        onDigitChanged?.invoke(updated.length)
                                    },
                                    modifier = Modifier.testTag("pin_backspace")
                                )
                            }
                            else -> {
                                PinDigitKey(
                                    digit = key,
                                    size = keySize,
                                    compact = compact,
                                    enabled = inputEnabled && digits.length < pinLength,
                                    rowIdx = rowIdx,
                                    colIdx = colIdx,
                                    lightRowProvider = { lastLightRow },
                                    lightColProvider = { lastLightCol },
                                    lightPulseProvider = { ambientPulse.value },
                                    lightSpreadProvider = { ambientSpread.value },
                                    onPressChanged = { pressed ->
                                        if (pressed) startSustainedLight(rowIdx, colIdx)
                                        else releaseSustainedLight(rowIdx, colIdx)
                                    },
                                    onClick = {
                                        if (digits.length < pinLength && inputEnabled) {
                                            emitKeyTapFallback(rowIdx, colIdx)
                                            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                            view.playSoundEffect(SoundEffectConstants.CLICK)
                                            isErrorFlashing = false
                                            val updated = digits + key
                                            digits = updated
                                            onDigitChanged?.invoke(updated.length)
                                            if (updated.length == pinLength) {
                                                onPinComplete(updated)
                                            }
                                        }
                                    },
                                    modifier = Modifier.testTag("pin_key_$key")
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
private fun RunwayPinIndicator(
    pinLength: Int,
    filledCount: Int,
    accentColor: Color,
    isError: Boolean,
    isSuccess: Boolean,
    modifier: Modifier = Modifier
) {
    val trackColor = LocalFlightLogColors.current.hairlineBorder
    val progressRatioState = animateFloatAsState(
        targetValue = if (pinLength <= 1) 0f else ((filledCount - 1).coerceAtLeast(0).toFloat() / (pinLength - 1).toFloat()),
        animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow),
        label = "runway_line"
    )
    val trackWidth = 224.dp

    Box(
        modifier = modifier
            .width(trackWidth)
            .height(28.dp),
        contentAlignment = Alignment.Center
    ) {
        // Horizontal runway guide line behind beacons
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp)
                .height(3.dp)
        ) {
            val y = size.height / 2f
            drawLine(
                color = trackColor.copy(alpha = 0.8f),
                start = Offset(0f, y),
                end = Offset(size.width, y),
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round
            )
            if (filledCount >= 2 || isSuccess) {
                val endX = size.width * if (isSuccess) 1f else progressRatioState.value
                drawLine(
                    color = accentColor.copy(alpha = 0.85f),
                    start = Offset(0f, y),
                    end = Offset(endX, y),
                    strokeWidth = 2.4.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
        }

        val hasActiveBeacon = filledCount < pinLength && !isError && !isSuccess
        val beaconPulseState = if (hasActiveBeacon) {
            val infinite = rememberInfiniteTransition(label = "runway_beacon")
            infinite.animateFloat(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(1_050, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "beacon_pulse"
            )
        } else null

        // 6 glowing runway beacon dots
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            for (i in 0 until pinLength) {
                val filled = i < filledCount
                val isCurrent = i == filledCount && hasActiveBeacon
                val dotScaleState = animateFloatAsState(
                    targetValue = when {
                        isSuccess -> 1.15f
                        filled -> 1.18f
                        isCurrent -> 1.0f
                        else -> 0.88f
                    },
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMedium
                    ),
                    label = "beacon_scale_$i"
                )
                val fillColor by animateColorAsState(
                    targetValue = when {
                        filled -> accentColor
                        else -> MaterialTheme.colorScheme.surface
                    },
                    animationSpec = tween(160),
                    label = "beacon_fill_$i"
                )
                val borderColor by animateColorAsState(
                    targetValue = when {
                        filled || isCurrent -> accentColor
                        else -> trackColor
                    },
                    animationSpec = tween(160),
                    label = "beacon_border_$i"
                )

                Box(
                    modifier = Modifier.size(22.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (isCurrent && beaconPulseState != null) {
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .graphicsLayer {
                                    val p = beaconPulseState.value
                                    val s = 0.85f + p * 0.42f
                                    scaleX = s
                                    scaleY = s
                                    alpha = 0.34f * (1f - p * 0.55f)
                                }
                                .clip(CircleShape)
                                .background(accentColor)
                        )
                    }
                    if (filled) {
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .graphicsLayer {
                                    val s = dotScaleState.value
                                    scaleX = s
                                    scaleY = s
                                }
                                .clip(CircleShape)
                                .background(accentColor.copy(alpha = 0.24f))
                        )
                    }
                    Surface(
                        modifier = Modifier
                            .size(13.dp)
                            .graphicsLayer {
                                val s = dotScaleState.value
                                scaleX = s
                                scaleY = s
                            },
                        shape = CircleShape,
                        color = fillColor,
                        border = BorderStroke(if (isCurrent || filled) 2.dp else 1.5.dp, borderColor)
                    ) {}
                }
            }
        }
    }
}

private const val KEY_LIGHT_MAX_DIST = 2.45f

private fun computeKeyLightFactor(
    rowIdx: Int,
    colIdx: Int,
    srcRow: Int,
    srcCol: Int,
    lightLevel: Float,
    spread: Float
): Float {
    if (lightLevel <= 0.005f || srcRow < 0 || srcCol < 0) return 0f
    val dx = (srcCol - colIdx).toFloat()
    val dy = (srcRow - rowIdx).toFloat()
    val dist = hypot(dx, dy)
    if (dist < 0.1f || dist > KEY_LIGHT_MAX_DIST) return 0f
    // Sustained distance falloff that blooms outward smoothly on press and fades cohesively on release
    val falloff = ((KEY_LIGHT_MAX_DIST - dist) / (KEY_LIGHT_MAX_DIST - 1f)).coerceIn(0f, 1f).pow(1.45f)
    val threshold = ((dist - 1f) * 0.22f).coerceIn(0f, 0.35f)
    val spreadFactor = ((spread - threshold) / (1f - threshold)).coerceIn(0f, 1f)
    return (falloff * spreadFactor * lightLevel).coerceIn(0f, 1f)
}

/**
 * Renders an understated optical specular rim arc and whisper-soft internal glass caustic
 * on the edge of a Liquid Glass button facing the pressed or recently released neighbor key.
 */
private fun DrawScope.drawNeighborLightRim(
    rowIdx: Int,
    colIdx: Int,
    srcRow: Int,
    srcCol: Int,
    lightLevel: Float,
    spread: Float,
    specColor: Color,
    glowColor: Color,
    isDark: Boolean
) {
    val intensity = computeKeyLightFactor(rowIdx, colIdx, srcRow, srcCol, lightLevel, spread)
    if (intensity <= 0.005f) return
    val dx = (srcCol - colIdx).toFloat()
    val dy = (srcRow - rowIdx).toFloat()
    val dist = hypot(dx, dy)
    if (dist < 0.1f) return
    val ux = dx / dist
    val uy = dy / dist
    val radius = size.minDimension * 0.5f
    val edgeCenter = Offset(center.x + ux * radius, center.y + uy * radius)
    val rimAlpha = (if (isDark) 0.66f else 0.76f) * intensity
    val causticAlpha = (if (isDark) 0.16f else 0.19f) * intensity
    val rimStrokePx = 1.7.dp.toPx()

    // Whisper-soft internal caustic spilling into the curved glass edge facing the active digit
    val causticBrush = Brush.radialGradient(
        0.0f to specColor.copy(alpha = causticAlpha),
        0.58f to glowColor.copy(alpha = causticAlpha * 0.38f),
        1.0f to Color.Transparent,
        center = edgeCenter,
        radius = radius * 0.92f
    )
    drawCircle(brush = causticBrush, radius = radius)

    // Fine directional specular highlight rim right along the facing circumference
    val rimBrush = Brush.radialGradient(
        0.0f to specColor.copy(alpha = rimAlpha),
        0.48f to glowColor.copy(alpha = rimAlpha * 0.44f),
        0.84f to glowColor.copy(alpha = rimAlpha * 0.10f),
        1.0f to Color.Transparent,
        center = edgeCenter,
        radius = radius * 1.18f
    )
    drawCircle(
        brush = rimBrush,
        radius = radius - rimStrokePx * 0.5f,
        style = Stroke(width = rimStrokePx)
    )
}

@Composable
private fun PinDigitKey(
    digit: String,
    size: Dp,
    compact: Boolean,
    enabled: Boolean,
    rowIdx: Int,
    colIdx: Int,
    lightRowProvider: () -> Int,
    lightColProvider: () -> Int,
    lightPulseProvider: () -> Float,
    lightSpreadProvider: () -> Float,
    onPressChanged: (Boolean) -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extended = LocalFlightLogColors.current
    val scope = rememberCoroutineScope()
    val interactionSource = remember { MutableInteractionSource() }
    val keyGlow = remember { Animatable(0f) }
    var glowAnimJob by remember { mutableStateOf<Job?>(null) }

    val latestOnPressChanged by androidx.compose.runtime.rememberUpdatedState(onPressChanged)
    val latestEnabled by androidx.compose.runtime.rememberUpdatedState(enabled)

    LaunchedEffect(interactionSource) {
        interactionSource.interactions.collect { interaction ->
            when (interaction) {
                is androidx.compose.foundation.interaction.PressInteraction.Press -> {
                    if (latestEnabled) {
                        latestOnPressChanged(true)
                        glowAnimJob?.cancel()
                        glowAnimJob = scope.launch {
                            val remaining = (1f - keyGlow.value).coerceIn(0f, 1f)
                            if (remaining > 0.01f) {
                                keyGlow.animateTo(
                                    targetValue = 1f,
                                    animationSpec = tween(
                                        durationMillis = (85f * remaining).toInt().coerceAtLeast(35),
                                        easing = FlightMotion.EmphasizedDecelerate
                                    )
                                )
                            }
                        }
                    }
                }
                is androidx.compose.foundation.interaction.PressInteraction.Release,
                is androidx.compose.foundation.interaction.PressInteraction.Cancel -> {
                    latestOnPressChanged(false)
                    glowAnimJob?.cancel()
                    glowAnimJob = scope.launch {
                        if (keyGlow.value < 0.90f) {
                            keyGlow.animateTo(
                                targetValue = 1f,
                                animationSpec = tween(durationMillis = 55, easing = FlightMotion.EmphasizedDecelerate)
                            )
                        }
                        keyGlow.animateTo(
                            targetValue = 0f,
                            animationSpec = tween(durationMillis = 480, easing = FlightMotion.EmphasizedDecelerate)
                        )
                    }
                }
            }
        }
    }

    LaunchedEffect(enabled) {
        if (!enabled) {
            latestOnPressChanged(false)
        }
    }

    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScaleAnim = animateFloatAsState(
        targetValue = if (isPressed && enabled) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessHigh),
        label = "key_press_$digit"
    )
    val primary = MaterialTheme.colorScheme.primary
    val idleTint = if (extended.isDark) {
        MaterialTheme.colorScheme.surface.copy(alpha = 0.36f)
    } else {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.56f)
    }
    val pressedTint = MaterialTheme.colorScheme.primaryContainer.copy(
        alpha = if (extended.isDark) 0.68f else 0.84f
    )
    val pressedBorder = primary.copy(alpha = 0.85f)
    val neighborSpecColor = remember(primary, extended.isDark) {
        lerp(primary, Color.White, if (extended.isDark) 0.74f else 0.22f)
    }
    val idleTextColor = MaterialTheme.colorScheme.onSurface
    val pressedTextColor = MaterialTheme.colorScheme.onPrimaryContainer
    val keyRipple = remember(primary) { ripple(bounded = true, color = primary.copy(alpha = 0.22f)) }

    Box(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                val glow = keyGlow.value.coerceIn(0f, 1f)
                val press = maxOf(pressScaleAnim.value, glow * 0.42f).coerceIn(0f, 1f)
                val srcRow = lightRowProvider()
                val srcCol = lightColProvider()
                val wave = lightPulseProvider()
                val spread = lightSpreadProvider()
                val neighborIntensity = computeKeyLightFactor(rowIdx, colIdx, srcRow, srcCol, wave, spread)
                var tx = 0f
                var ty = 0f
                if (neighborIntensity > 0.005f) {
                    val dx = (srcCol - colIdx).toFloat()
                    val dy = (srcRow - rowIdx).toFloat()
                    val dist = hypot(dx, dy)
                    if (dist >= 0.1f) {
                        val bumpPx = 1.0.dp.toPx() * neighborIntensity
                        tx = -(dx / dist) * bumpPx
                        ty = -(dy / dist) * bumpPx
                    }
                }
                val s = 1f - 0.10f * press - 0.012f * neighborIntensity
                translationX = tx
                translationY = ty
                scaleX = s
                scaleY = s
            }
            .liquidGlass(
                shape = CircleShape,
                tier = LiquidGlassTier.KEY,
                tint = idleTint,
                borderWidth = 1.15.dp
            )
            .clip(CircleShape)
            .drawBehind {
                // Neighboring key sustained directional specular highlight & internal glass caustic
                drawNeighborLightRim(
                    rowIdx = rowIdx,
                    colIdx = colIdx,
                    srcRow = lightRowProvider(),
                    srcCol = lightColProvider(),
                    lightLevel = lightPulseProvider(),
                    spread = lightSpreadProvider(),
                    specColor = neighborSpecColor,
                    glowColor = primary,
                    isDark = extended.isDark
                )
                // Direct sustained key illumination (luminous core + frosted tint + specular rim)
                val glow = keyGlow.value.coerceIn(0f, 1f)
                if (glow > 0.005f) {
                    val strokePx = 1.8.dp.toPx()
                    val radius = this.size.minDimension * 0.5f
                    drawCircle(color = pressedTint.copy(alpha = pressedTint.alpha * glow))
                    val coreBrush = Brush.radialGradient(
                        0.0f to neighborSpecColor.copy(alpha = (if (extended.isDark) 0.24f else 0.30f) * glow),
                        0.68f to primary.copy(alpha = (if (extended.isDark) 0.10f else 0.12f) * glow),
                        1.0f to Color.Transparent,
                        center = center,
                        radius = radius
                    )
                    drawCircle(brush = coreBrush, radius = radius)
                    drawCircle(
                        color = pressedBorder.copy(alpha = pressedBorder.alpha * glow),
                        radius = radius - strokePx * 0.5f,
                        style = Stroke(width = strokePx)
                    )
                }
            }
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = keyRipple,
                onClick = {
                    if (keyGlow.value < 0.6f) {
                        glowAnimJob?.cancel()
                        glowAnimJob = scope.launch {
                            keyGlow.snapTo(maxOf(keyGlow.value, 0.85f))
                            keyGlow.animateTo(
                                targetValue = 1f,
                                animationSpec = tween(durationMillis = 45, easing = FlightMotion.EmphasizedDecelerate)
                            )
                            keyGlow.animateTo(
                                targetValue = 0f,
                                animationSpec = tween(durationMillis = 480, easing = FlightMotion.EmphasizedDecelerate)
                            )
                        }
                    }
                    onClick()
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = digit,
            style = MonoMetricStyle.copy(
                fontSize = if (compact) 21.sp else 25.sp,
                fontWeight = FontWeight.SemiBold
            ),
            color = idleTextColor,
            modifier = Modifier.graphicsLayer {
                alpha = 1f - keyGlow.value.coerceIn(0f, 1f) * 0.85f
            }
        )
        Text(
            text = digit,
            style = MonoMetricStyle.copy(
                fontSize = if (compact) 21.sp else 25.sp,
                fontWeight = FontWeight.SemiBold
            ),
            color = pressedTextColor,
            modifier = Modifier.graphicsLayer {
                alpha = keyGlow.value.coerceIn(0f, 1f)
            }
        )
    }
}

@Composable
private fun PinActionKey(
    icon: ImageVector,
    contentDescription: String,
    size: Dp,
    visible: Boolean,
    enabled: Boolean,
    rowIdx: Int,
    colIdx: Int,
    lightRowProvider: () -> Int,
    lightColProvider: () -> Int,
    lightPulseProvider: () -> Float,
    lightSpreadProvider: () -> Float,
    onPressChanged: (Boolean) -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val alphaState = animateFloatAsState(
        targetValue = if (visible) (if (enabled) 1f else 0.36f) else 0f,
        animationSpec = tween(160),
        label = "action_key_alpha"
    )
    val scope = rememberCoroutineScope()
    val interactionSource = remember { MutableInteractionSource() }
    val keyGlow = remember { Animatable(0f) }
    var glowAnimJob by remember { mutableStateOf<Job?>(null) }

    val latestOnPressChanged by androidx.compose.runtime.rememberUpdatedState(onPressChanged)
    val latestInteractive by androidx.compose.runtime.rememberUpdatedState(visible && enabled)

    LaunchedEffect(interactionSource) {
        interactionSource.interactions.collect { interaction ->
            when (interaction) {
                is androidx.compose.foundation.interaction.PressInteraction.Press -> {
                    if (latestInteractive) {
                        latestOnPressChanged(true)
                        glowAnimJob?.cancel()
                        glowAnimJob = scope.launch {
                            val remaining = (1f - keyGlow.value).coerceIn(0f, 1f)
                            if (remaining > 0.01f) {
                                keyGlow.animateTo(
                                    targetValue = 1f,
                                    animationSpec = tween(
                                        durationMillis = (85f * remaining).toInt().coerceAtLeast(35),
                                        easing = FlightMotion.EmphasizedDecelerate
                                    )
                                )
                            }
                        }
                    }
                }
                is androidx.compose.foundation.interaction.PressInteraction.Release,
                is androidx.compose.foundation.interaction.PressInteraction.Cancel -> {
                    latestOnPressChanged(false)
                    glowAnimJob?.cancel()
                    glowAnimJob = scope.launch {
                        if (keyGlow.value < 0.90f) {
                            keyGlow.animateTo(
                                targetValue = 1f,
                                animationSpec = tween(durationMillis = 55, easing = FlightMotion.EmphasizedDecelerate)
                            )
                        }
                        keyGlow.animateTo(
                            targetValue = 0f,
                            animationSpec = tween(durationMillis = 480, easing = FlightMotion.EmphasizedDecelerate)
                        )
                    }
                }
            }
        }
    }

    LaunchedEffect(visible, enabled) {
        if (!visible || !enabled) {
            latestOnPressChanged(false)
        }
    }

    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScaleAnim = animateFloatAsState(
        targetValue = if (isPressed && enabled) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessHigh),
        label = "action_key_press"
    )
    val isDark = LocalFlightLogColors.current.isDark
    val primary = MaterialTheme.colorScheme.primary
    val idleBg = if (isDark) {
        MaterialTheme.colorScheme.surface.copy(alpha = 0.24f)
    } else {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f)
    }
    val pressedBg = MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (isDark) 0.68f else 0.82f)
    val pressedBorder = primary.copy(alpha = 0.78f)
    val neighborSpecColor = remember(primary, isDark) {
        lerp(primary, Color.White, if (isDark) 0.74f else 0.22f)
    }
    val idleIconColor = MaterialTheme.colorScheme.onSurfaceVariant
    val keyRipple = remember(primary) { ripple(bounded = true, color = primary.copy(alpha = 0.22f)) }

    Box(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                alpha = alphaState.value
                val glow = keyGlow.value.coerceIn(0f, 1f)
                val press = maxOf(pressScaleAnim.value, glow * 0.42f).coerceIn(0f, 1f)
                val srcRow = lightRowProvider()
                val srcCol = lightColProvider()
                val wave = lightPulseProvider()
                val spread = lightSpreadProvider()
                val neighborIntensity = computeKeyLightFactor(rowIdx, colIdx, srcRow, srcCol, wave, spread)
                var tx = 0f
                var ty = 0f
                if (visible && neighborIntensity > 0.005f) {
                    val dx = (srcCol - colIdx).toFloat()
                    val dy = (srcRow - rowIdx).toFloat()
                    val dist = hypot(dx, dy)
                    if (dist >= 0.1f) {
                        val bumpPx = 1.0.dp.toPx() * neighborIntensity
                        tx = -(dx / dist) * bumpPx
                        ty = -(dy / dist) * bumpPx
                    }
                }
                val s = 1f - 0.10f * press - 0.012f * (if (visible) neighborIntensity else 0f)
                translationX = tx
                translationY = ty
                scaleX = s
                scaleY = s
            }
            .then(
                if (visible) {
                    Modifier.liquidGlass(
                        shape = CircleShape,
                        tier = LiquidGlassTier.KEY,
                        tint = idleBg
                    )
                } else {
                    Modifier
                }
            )
            .clip(CircleShape)
            .drawBehind {
                if (visible) {
                    drawNeighborLightRim(
                        rowIdx = rowIdx,
                        colIdx = colIdx,
                        srcRow = lightRowProvider(),
                        srcCol = lightColProvider(),
                        lightLevel = lightPulseProvider(),
                        spread = lightSpreadProvider(),
                        specColor = neighborSpecColor,
                        glowColor = primary,
                        isDark = isDark
                    )
                }
                val glow = keyGlow.value.coerceIn(0f, 1f)
                if (visible && glow > 0.005f) {
                    val strokePx = 1.6.dp.toPx()
                    val radius = this.size.minDimension * 0.5f
                    drawCircle(color = pressedBg.copy(alpha = pressedBg.alpha * glow))
                    val coreBrush = Brush.radialGradient(
                        0.0f to neighborSpecColor.copy(alpha = (if (isDark) 0.22f else 0.28f) * glow),
                        0.68f to primary.copy(alpha = (if (isDark) 0.08f else 0.10f) * glow),
                        1.0f to Color.Transparent,
                        center = center,
                        radius = radius
                    )
                    drawCircle(brush = coreBrush, radius = radius)
                    drawCircle(
                        color = pressedBorder.copy(alpha = pressedBorder.alpha * glow),
                        radius = radius - strokePx * 0.5f,
                        style = Stroke(width = strokePx)
                    )
                }
            }
            .clickable(
                enabled = visible && enabled,
                interactionSource = interactionSource,
                indication = keyRipple,
                onClick = {
                    if (keyGlow.value < 0.6f) {
                        glowAnimJob?.cancel()
                        glowAnimJob = scope.launch {
                            keyGlow.snapTo(maxOf(keyGlow.value, 0.85f))
                            keyGlow.animateTo(
                                targetValue = 1f,
                                animationSpec = tween(durationMillis = 45, easing = FlightMotion.EmphasizedDecelerate)
                            )
                            keyGlow.animateTo(
                                targetValue = 0f,
                                animationSpec = tween(durationMillis = 480, easing = FlightMotion.EmphasizedDecelerate)
                            )
                        }
                    }
                    onClick()
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = idleIconColor,
            modifier = Modifier
                .size(22.dp)
                .graphicsLayer {
                    alpha = 1f - keyGlow.value.coerceIn(0f, 1f) * 0.85f
                }
        )
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = primary,
            modifier = Modifier
                .size(22.dp)
                .graphicsLayer {
                    alpha = keyGlow.value.coerceIn(0f, 1f)
                }
        )
    }
}

private fun DrawScope.drawUnlockTakeoffFx(
    t: Float,
    origin: Offset,
    primary: Color,
    secondary: Color,
    gold: Color,
    bright: Color,
    flashBrush: Brush,
    flashRadius: Float,
    planeHaloBrush: Brush,
    planeHaloRadius: Float,
    upperPath: Path,
    lowerPath: Path,
    creasePath: Path,
    starPath: Path
) {
    // Ignition bloom flash (cached radial brush)
    val flashT = (t / 0.42f).coerceIn(0f, 1f)
    if (flashT < 1f) {
        val flashAlpha = (1f - flashT).pow(1.8f) * 0.78f
        val flashScale = 0.45f + 0.65f * (1f - (1f - flashT).pow(2))
        drawCircle(
            brush = flashBrush,
            radius = flashRadius * flashScale,
            center = origin,
            alpha = flashAlpha
        )
    }

    // Triple staggered shockwave rings
    val rMax = 165.dp.toPx()
    val w1 = (t / 0.72f).coerceIn(0f, 1f)
    if (w1 < 1f) {
        drawCircle(
            color = primary.copy(alpha = (1f - w1).pow(1.5f) * 0.75f),
            radius = 36.dp.toPx() + rMax * (1f - (1f - w1).pow(2)),
            center = origin,
            style = Stroke(width = 3.dp.toPx())
        )
    }
    val w2 = ((t - 0.09f) / 0.70f).coerceIn(0f, 1f)
    if (w2 > 0f && w2 < 1f) {
        drawCircle(
            color = secondary.copy(alpha = (1f - w2).pow(1.5f) * 0.68f),
            radius = 30.dp.toPx() + rMax * 0.88f * (1f - (1f - w2).pow(2)),
            center = origin,
            style = Stroke(width = 2.2.dp.toPx())
        )
    }
    val w3 = ((t - 0.18f) / 0.68f).coerceIn(0f, 1f)
    if (w3 > 0f && w3 < 1f) {
        drawCircle(
            color = bright.copy(alpha = (1f - w3).pow(1.6f) * 0.56f),
            radius = 26.dp.toPx() + rMax * 0.72f * (1f - (1f - w3).pow(2)),
            center = origin,
            style = Stroke(width = 1.4.dp.toPx())
        )
    }

    // 16 precomputed sparks: alternating 4-point diamond stars & dots
    val sparkEased = 1f - (1f - t).pow(2.25f)
    val sparkAlpha = (1f - t).pow(1.35f) * 0.92f
    if (sparkAlpha > 0.02f) {
        for (i in 0 until 16) {
            val dist = (66f + (i % 4) * 24f).dp.toPx() * sparkEased
            val pos = Offset(
                origin.x + UNLOCK_SPARK_TRIG[i * 2] * dist,
                origin.y + UNLOCK_SPARK_TRIG[i * 2 + 1] * dist
            )
            val tint = when {
                i % 5 == 0 -> gold
                i % 2 == 0 -> primary
                else -> secondary
            }.copy(alpha = sparkAlpha)
            if (i % 3 == 0) {
                val r = (4.8f + (i % 2) * 1.4f).dp.toPx() * (1f - t * 0.45f)
                drawFourPointStar(starPath, pos, r, tint)
            } else {
                val r = (2.1f + (i % 3) * 0.75f).dp.toPx() * (1f - t * 0.42f)
                drawCircle(color = tint, radius = r, center = pos)
            }
        }
    }

    // Soaring curved takeoff arc + triple-layer tapered contrail
    val ctrl = Offset(origin.x + 56.dp.toPx(), origin.y - 44.dp.toPx())
    val end = Offset(origin.x + 218.dp.toPx(), origin.y - 196.dp.toPx())
    val eased = if (t < 0.5f) 4f * t * t * t else 1f - (-2f * t + 2f).pow(3) / 2f
    val tail = (eased - 0.54f).coerceIn(0f, 1f)
    val fade = if (t < 0.62f) 1f else (1f - (t - 0.62f) / 0.38f).coerceIn(0f, 1f)

    var prev = lockQuad(origin, ctrl, end, tail)
    val steps = 18
    for (i in 1..steps) {
        val frac = i.toFloat() / steps.toFloat()
        val u = tail + (eased - tail) * frac
        val curr = lockQuad(origin, ctrl, end, u)
        val a = frac.pow(1.6f) * fade
        drawLine(
            color = secondary.copy(alpha = a * 0.28f),
            start = prev,
            end = curr,
            strokeWidth = (4.dp.toPx() + frac * 14.dp.toPx()),
            cap = StrokeCap.Round
        )
        drawLine(
            color = lerp(secondary, primary, frac).copy(alpha = a * 0.56f),
            start = prev,
            end = curr,
            strokeWidth = (2.dp.toPx() + frac * 7.5.dp.toPx()),
            cap = StrokeCap.Round
        )
        drawLine(
            color = lerp(primary, bright, frac).copy(alpha = a * 0.94f),
            start = prev,
            end = curr,
            strokeWidth = (1.dp.toPx() + frac * 3.0.dp.toPx()),
            cap = StrokeCap.Round
        )
        prev = curr
    }

    val pos = lockQuad(origin, ctrl, end, eased)
    val dx = 2f * (1f - eased) * (ctrl.x - origin.x) + 2f * eased * (end.x - ctrl.x)
    val dy = 2f * (1f - eased) * (ctrl.y - origin.y) + 2f * eased * (end.y - ctrl.y)
    val angle = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat()
    val s = 17.5.dp.toPx()
    translate(pos.x, pos.y) {
        drawCircle(
            brush = planeHaloBrush,
            radius = planeHaloRadius,
            center = Offset.Zero,
            alpha = fade * 0.78f
        )
        rotate(angle, pivot = Offset.Zero) {
            upperPath.reset()
            upperPath.moveTo(s * 1.24f, 0f)
            upperPath.lineTo(-s * 0.92f, -s * 0.74f)
            upperPath.lineTo(-s * 0.34f, 0f)
            upperPath.close()

            lowerPath.reset()
            lowerPath.moveTo(s * 1.24f, 0f)
            lowerPath.lineTo(-s * 0.34f, 0f)
            lowerPath.lineTo(-s * 0.92f, s * 0.74f)
            lowerPath.close()

            creasePath.reset()
            creasePath.moveTo(s * 1.24f, 0f)
            creasePath.lineTo(-s * 0.34f, 0f)
            creasePath.lineTo(-s * 0.52f, s * 0.24f)
            creasePath.close()

            drawPath(upperPath, color = bright.copy(alpha = fade))
            drawPath(lowerPath, color = primary.copy(alpha = fade))
            drawPath(creasePath, color = lerp(primary, Color.Black, 0.32f).copy(alpha = fade * 0.85f))
        }
    }
}

private fun DrawScope.drawUnlockExcavatorCrystalFx(
    t: Float,
    origin: Offset,
    primary: Color,
    secondary: Color,
    gold: Color,
    bright: Color,
    flashBrush: Brush,
    flashRadius: Float,
    gemHaloBrush: Brush,
    gemHaloRadius: Float,
    gemPath: Path,
    starPath: Path
) {
    val clamped = t.coerceIn(0f, 1f)

    // Luminous sakura + emerald unlock bloom flash
    val flashT = (clamped / 0.44f).coerceIn(0f, 1f)
    if (flashT < 1f) {
        val flashAlpha = (1f - flashT).pow(1.75f) * 0.84f
        val flashScale = 0.48f + 0.68f * (1f - (1f - flashT).pow(2))
        drawCircle(
            brush = flashBrush,
            radius = flashRadius * flashScale,
            center = origin,
            alpha = flashAlpha
        )
    }

    // Triple staggered prism shockwaves (sakura pink -> emerald unlock -> bright gold)
    val rMax = 168.dp.toPx()
    val w1 = (clamped / 0.72f).coerceIn(0f, 1f)
    if (w1 < 1f) {
        drawCircle(
            color = primary.copy(alpha = (1f - w1).pow(1.45f) * 0.78f),
            radius = 36.dp.toPx() + rMax * (1f - (1f - w1).pow(2)),
            center = origin,
            style = Stroke(width = 3.2.dp.toPx())
        )
    }
    val w2 = ((clamped - 0.09f) / 0.70f).coerceIn(0f, 1f)
    if (w2 > 0f && w2 < 1f) {
        drawCircle(
            color = secondary.copy(alpha = (1f - w2).pow(1.5f) * 0.72f),
            radius = 30.dp.toPx() + rMax * 0.88f * (1f - (1f - w2).pow(2)),
            center = origin,
            style = Stroke(width = 2.3.dp.toPx())
        )
    }
    val w3 = ((clamped - 0.18f) / 0.68f).coerceIn(0f, 1f)
    if (w3 > 0f && w3 < 1f) {
        drawCircle(
            color = gold.copy(alpha = (1f - w3).pow(1.55f) * 0.62f),
            radius = 26.dp.toPx() + rMax * 0.74f * (1f - (1f - w3).pow(2)),
            center = origin,
            style = Stroke(width = 1.6.dp.toPx())
        )
    }

    // 16 bursting crystal shards, golden nuggets & sparkling diamond stars
    val sparkEased = 1f - (1f - clamped).pow(2.2f)
    val sparkAlpha = (1f - clamped).pow(1.30f) * 0.94f
    if (sparkAlpha > 0.02f) {
        for (i in 0 until 16) {
            val dist = (64f + (i % 4) * 26f).dp.toPx() * sparkEased
            val pos = Offset(
                origin.x + UNLOCK_SPARK_TRIG[i * 2] * dist,
                origin.y + UNLOCK_SPARK_TRIG[i * 2 + 1] * dist
            )
            when (i % 3) {
                0 -> {
                    val r = (5.4f + (i % 2) * 1.8f).dp.toPx() * (1f - clamped * 0.35f)
                    drawFacetedCrystalGem(
                        path = gemPath,
                        center = pos,
                        radiusPx = r,
                        rotationDeg = clamped * (if (i % 2 == 0) 210f else -210f) + i * 24f,
                        primaryColor = if (i % 6 == 0) gold else primary,
                        highlightColor = bright,
                        edgeColor = if (i % 6 == 0) Color(0xFFB45309) else Color(0xFF9D174D),
                        alpha = sparkAlpha
                    )
                }
                1 -> {
                    val r = (5.0f + (i % 2) * 1.6f).dp.toPx() * (1f - clamped * 0.42f)
                    drawFourPointStar(starPath, pos, r, lerp(primary, bright, 0.45f).copy(alpha = sparkAlpha))
                }
                else -> {
                    val r = (2.4f + (i % 3) * 0.9f).dp.toPx() * (1f - clamped * 0.40f)
                    drawCircle(color = secondary.copy(alpha = sparkAlpha * 0.88f), radius = r, center = pos)
                }
            }
        }
    }

    // Hero faceted crystal gem blossoming upward on a luminous sakura-emerald ribbon
    val ctrl = Offset(origin.x - 16.dp.toPx(), origin.y - 38.dp.toPx())
    val end = Offset(origin.x + 8.dp.toPx(), origin.y - 104.dp.toPx())
    val eased = 1f - (1f - clamped).pow(3)
    val fade = if (clamped < 0.65f) 1f else (1f - (clamped - 0.65f) / 0.35f).coerceIn(0f, 1f)

    // Sparkling curved rise trail
    val tail = (eased - 0.52f).coerceIn(0f, 1f)
    var prev = lockQuad(origin, ctrl, end, tail)
    val steps = 14
    for (i in 1..steps) {
        val frac = i.toFloat() / steps.toFloat()
        val u = tail + (eased - tail) * frac
        val curr = lockQuad(origin, ctrl, end, u)
        val a = frac.pow(1.6f) * fade
        drawLine(
            color = primary.copy(alpha = a * 0.36f),
            start = prev,
            end = curr,
            strokeWidth = 3.dp.toPx() + frac * 12.dp.toPx(),
            cap = StrokeCap.Round
        )
        drawLine(
            color = lerp(secondary, bright, frac).copy(alpha = a * 0.82f),
            start = prev,
            end = curr,
            strokeWidth = 1.2.dp.toPx() + frac * 3.8.dp.toPx(),
            cap = StrokeCap.Round
        )
        prev = curr
    }

    // Giant spinning radiant pink-gold crystal gem with flanking star glints
    val gemPos = lockQuad(origin, ctrl, end, eased)
    val gemScale = (0.55f + 0.65f * sin(clamped.coerceAtMost(0.82f) * PI).toFloat()).coerceAtLeast(0.45f)
    val gemR = 16.5.dp.toPx() * gemScale
    translate(gemPos.x, gemPos.y) {
        drawCircle(
            brush = gemHaloBrush,
            radius = gemHaloRadius * (0.9f + 0.4f * gemScale),
            center = Offset.Zero,
            alpha = fade * 0.88f
        )
        drawFacetedCrystalGem(
            path = gemPath,
            center = Offset.Zero,
            radiusPx = gemR,
            rotationDeg = -22f + clamped * 195f,
            primaryColor = primary,
            highlightColor = bright,
            edgeColor = Color(0xFF9D174D),
            alpha = fade
        )
        val twinkle = sin(clamped * PI).toFloat()
        drawFourPointStar(
            path = starPath,
            center = Offset(-gemR * 1.15f, -gemR * 0.72f),
            outerRadius = 7.5.dp.toPx() * twinkle,
            color = gold.copy(alpha = fade * twinkle)
        )
        drawFourPointStar(
            path = starPath,
            center = Offset(gemR * 1.08f, -gemR * 0.35f),
            outerRadius = 5.5.dp.toPx() * twinkle,
            color = bright.copy(alpha = fade * twinkle)
        )
    }
}


private fun lockQuad(p0: Offset, p1: Offset, p2: Offset, t: Float): Offset {
    val inv = 1f - t
    return Offset(
        x = inv * inv * p0.x + 2f * inv * t * p1.x + t * t * p2.x,
        y = inv * inv * p0.y + 2f * inv * t * p1.y + t * t * p2.y
    )
}
