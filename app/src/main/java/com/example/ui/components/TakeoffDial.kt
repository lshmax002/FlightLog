package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.example.R
import com.example.model.UserGender
import com.example.ui.theme.ExcavatorYellow
import com.example.ui.theme.GeyserPrismPink
import com.example.ui.theme.GeyserWaterAqua
import com.example.ui.theme.GeyserWaterCore
import com.example.ui.theme.GeyserWaterLight
import com.example.ui.theme.LocalFlightLogColors
import com.example.ui.theme.MonoMetricStyle
import com.example.ui.theme.RocketAccentGold
import com.example.ui.theme.RocketAuroraCyan
import com.example.ui.theme.RocketAuroraEmerald
import com.example.ui.theme.RocketAuroraRose
import com.example.ui.theme.RocketAuroraViolet
import com.example.ui.theme.RocketCosmosEmber
import com.example.ui.theme.RocketCosmosHorizon
import com.example.ui.theme.RocketCosmosMid
import com.example.ui.theme.RocketCosmosZenith
import com.example.ui.theme.RocketFlameAmber
import com.example.ui.theme.RocketFlameCore
import com.example.ui.theme.RocketFlameCrimson
import com.example.ui.theme.RocketFlameGold
import com.example.ui.theme.RocketSmokeCool
import com.example.ui.theme.RocketSmokeWarm
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.sin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private class StarSeed(
    val xFrac: Float,
    val yFrac: Float,
    val radiusDp: Float,
    val phase: Float,
    val speed: Float,
    val isCross: Boolean,
    val isEmerald: Boolean
)

private class SparkSeed(
    val cosA: Float,
    val sinA: Float,
    val speedMul: Float,
    val sizeDp: Float,
    val tintKind: Int, // 0 = primary, 1 = secondary, 2 = tertiary/gold
    val isStreak: Boolean,
    val delayFrac: Float
)

private class WakeGlint(
    val curveU: Float,
    val offsetPerpDp: Float,
    val radiusDp: Float,
    val isEmerald: Boolean
)

private val DIAL_TICK_TRIG = FloatArray(96).also { arr ->
    for (i in 0 until 48) {
        val angle = (i * 360.0 / 48.0 - 90.0) * (PI / 180.0)
        arr[i * 2] = cos(angle).toFloat()
        arr[i * 2 + 1] = sin(angle).toFloat()
    }
}

private val DIAL_STARS = arrayOf(
    StarSeed(0.07f, 0.16f, 1.5f, 0.2f, 1.0f, true, false),
    StarSeed(0.16f, 0.07f, 1.0f, 1.4f, 1.3f, false, true),
    StarSeed(0.28f, 0.20f, 1.2f, 2.7f, 0.8f, false, false),
    StarSeed(0.39f, 0.08f, 0.9f, 4.1f, 1.2f, false, false),
    StarSeed(0.61f, 0.09f, 1.0f, 1.9f, 1.1f, false, true),
    StarSeed(0.73f, 0.13f, 1.6f, 0.9f, 1.2f, true, false),
    StarSeed(0.87f, 0.08f, 1.1f, 3.1f, 1.0f, false, false),
    StarSeed(0.93f, 0.26f, 1.7f, 4.2f, 0.9f, true, true),
    StarSeed(0.11f, 0.54f, 1.1f, 2.1f, 1.4f, false, false),
    StarSeed(0.05f, 0.77f, 1.6f, 5.0f, 0.7f, true, false),
    StarSeed(0.21f, 0.88f, 1.2f, 3.8f, 1.1f, false, true),
    StarSeed(0.35f, 0.94f, 0.9f, 2.6f, 1.3f, false, false),
    StarSeed(0.66f, 0.93f, 1.0f, 0.8f, 0.9f, false, false),
    StarSeed(0.82f, 0.75f, 1.5f, 1.8f, 1.2f, true, true),
    StarSeed(0.94f, 0.61f, 1.0f, 4.7f, 1.0f, false, false),
    StarSeed(0.75f, 0.90f, 1.3f, 0.5f, 1.3f, false, false),
    StarSeed(0.49f, 0.03f, 1.2f, 2.4f, 0.9f, false, true),
    StarSeed(0.55f, 0.96f, 1.1f, 5.4f, 1.1f, false, false),
    StarSeed(0.22f, 0.35f, 0.9f, 1.1f, 1.5f, false, false),
    StarSeed(0.79f, 0.39f, 1.0f, 3.6f, 0.8f, false, false),
    StarSeed(0.14f, 0.69f, 1.0f, 5.9f, 1.0f, false, true),
    StarSeed(0.88f, 0.48f, 1.1f, 1.5f, 1.2f, false, false)
)

private val DIAL_SPARKS = Array(26) { i ->
    val angleDeg = i * (360f / 26f) + ((i * 31) % 11) - 5f
    val rad = angleDeg * (PI / 180.0)
    SparkSeed(
        cosA = cos(rad).toFloat(),
        sinA = sin(rad).toFloat(),
        speedMul = 0.58f + (i % 5) * 0.21f,
        sizeDp = 1.9f + (i % 3) * 1.1f,
        tintKind = when {
            i % 7 == 0 -> 2
            i % 2 == 1 -> 1
            else -> 0
        },
        isStreak = i % 3 != 0,
        delayFrac = (i % 4) * 0.022f
    )
}

private val WAKE_GLINTS = arrayOf(
    WakeGlint(0.14f, -7f, 2.2f, true),
    WakeGlint(0.24f, 6f, 1.7f, false),
    WakeGlint(0.35f, -9f, 2.6f, false),
    WakeGlint(0.46f, 8f, 2.0f, true),
    WakeGlint(0.57f, -6f, 2.8f, true),
    WakeGlint(0.68f, 7f, 1.9f, false),
    WakeGlint(0.79f, -5f, 2.3f, false),
    WakeGlint(0.88f, 5f, 1.8f, true)
)

/**
 * High-refresh-rate orbital takeoff launch dial.
 * All per-frame animation reads stay strictly inside drawWithCache / Canvas / graphicsLayer
 * with pre-cached shaders, paths, and trigonometry (0 idle or mid-launch recompositions).
 */
@Composable
fun OrbitalTakeoffDial(
    weekCount: Int,
    weeklyGoal: Int,
    isMutating: Boolean,
    pulseTrigger: Int,
    onQuickAdd: () -> Unit,
    modifier: Modifier = Modifier,
    showPlusOneBadge: Boolean = true,
    isTimerRunning: Boolean = false,
    lastPlayedPulse: Int = 0,
    returnPulse: Boolean = false,
    onPulseConsumed: (Int) -> Unit = {},
    onBlockedByTimer: () -> Unit = {},
    rocketState: RocketEasterEggState? = null,
    onRocketChargeStart: () -> Unit = {},
    onRocketChargeCancel: () -> Unit = {},
    onDialCenterChanged: (Offset) -> Unit = {},
    gender: UserGender = UserGender.MALE
) {
    val isFemale = gender == UserGender.FEMALE
    val haptic = LocalHapticFeedback.current
    val view = LocalView.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressProgressState = animateFloatAsState(
        targetValue = if (isPressed) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessMedium),
        label = "dial_press"
    )

    // Master takeoff choreography [0f -> 1f], strictly read in draw/graphicsLayer phases
    val launchProgress = remember { Animatable(1f) }
    LaunchedEffect(pulseTrigger) {
        if (pulseTrigger > 0 && pulseTrigger != lastPlayedPulse && !isTimerRunning) {
            onPulseConsumed(pulseTrigger)
            if (returnPulse) {
                delay(160L)
            }
            launchProgress.snapTo(0f)
            launchProgress.animateTo(1f, animationSpec = tween(durationMillis = 1_120, easing = LinearEasing))
        }
    }
    // Only recomposes twice per launch (start and end)
    val isLaunching by remember(pulseTrigger, isTimerRunning) {
        derivedStateOf { pulseTrigger > 0 && !isTimerRunning && launchProgress.value < 0.999f }
    }

    val isPageActive = LocalPageActive.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val dialAmbientTimeSec = remember { mutableFloatStateOf(0f) }
    val latestPressed by rememberUpdatedState(isPressed)
    val latestLaunching by rememberUpdatedState(isLaunching)
    val latestRocketState by rememberUpdatedState(rocketState)
    LaunchedEffect(isPageActive, lifecycleOwner) {
        if (!isPageActive) return@LaunchedEffect
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            var lastNanos = 0L
            var lastEmitNanos = 0L
            while (true) {
                withFrameNanos { now ->
                    if (lastNanos == 0L) {
                        lastNanos = now
                        lastEmitNanos = now
                    } else {
                        val highPrecision = latestPressed ||
                            latestLaunching ||
                            (latestRocketState?.chargeAnim?.value ?: 0f) > 0.004f
                        val minIntervalNanos = if (highPrecision) 0L else 32_000_000L
                        if ((now - lastEmitNanos) >= minIntervalNanos) {
                            val dt = ((now - lastNanos) * 1e-9).toFloat().coerceIn(0f, 0.08f)
                            dialAmbientTimeSec.floatValue += dt
                            lastNanos = now
                            lastEmitNanos = now
                        }
                    }
                }
            }
        }
    }
    val progressRatioState = animateFloatAsState(
        targetValue = if (weeklyGoal > 0) (weekCount.toFloat() / weeklyGoal.toFloat()).coerceIn(0f, 1f) else 0f,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow),
        label = "dial_goal_arc"
    )

    val extended = LocalFlightLogColors.current
    val takeoffPlaneScratch = remember { PaperPlane3DScratch() }
    val primary = MaterialTheme.colorScheme.primary
    val secondary = extended.glowSecondary
    val tertiary = MaterialTheme.colorScheme.tertiary
    val primaryContainer = MaterialTheme.colorScheme.primaryContainer
    val surface = MaterialTheme.colorScheme.surface
    val borderColor = extended.hairlineBorder
    val onBackground = MaterialTheme.colorScheme.onBackground
    val bright = if (extended.isDark) {
        if (isFemale) Color(0xFFFFF0F7) else Color(0xFFF0F9FF)
    } else Color.White
    val goalZone = resolveWeeklyGoalZone(weekCount = weekCount, weeklyGoal = weeklyGoal)
    val goalTargetColor = weeklyGoalProgressColor(weekCount = weekCount, weeklyGoal = weeklyGoal)
    val goalColorState = animateColorAsState(
        targetValue = goalTargetColor,
        animationSpec = tween(280),
        label = "goal_arc_color"
    )
    val goalTipColorState = animateColorAsState(
        targetValue = lerp(goalTargetColor, bright, 0.45f),
        animationSpec = tween(280),
        label = "goal_tip_color"
    )
    val goalTipAlphaState = animateFloatAsState(
        targetValue = if (goalZone == WeeklyGoalZone.UNDER) 1f else 0f,
        animationSpec = tween(220),
        label = "goal_tip_alpha"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(282.dp),
        contentAlignment = Alignment.Center
    ) {
        // 1. Background starfield, dual orbital radar, compass ticks, goal arc & shockwaves
        Spacer(
            modifier = Modifier
                .fillMaxSize()
                .drawWithCache {
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val dialMaxR = (minOf(size.width, size.height) / 2f) - 8.dp.toPx()
                    if (dialMaxR <= 28.dp.toPx()) return@drawWithCache onDrawBehind {}
                    val glowRadius = (dialMaxR * 1.18f).coerceAtLeast(1f)
                    val idleGlowBrush = Brush.radialGradient(
                        colors = listOf(primary, primary.copy(alpha = 0.25f), Color.Transparent),
                        center = center,
                        radius = glowRadius
                    )
                    val boostGlowBrush = Brush.radialGradient(
                        colors = listOf(secondary, primary.copy(alpha = 0.35f), Color.Transparent),
                        center = center,
                        radius = glowRadius
                    )
                    val chargeGlowBrush = Brush.radialGradient(
                        colors = if (isFemale) {
                            listOf(
                                GeyserPrismPink.copy(alpha = 0.62f),
                                GeyserWaterAqua.copy(alpha = 0.34f),
                                Color.Transparent
                            )
                        } else {
                            listOf(RocketFlameGold, RocketFlameAmber.copy(alpha = 0.52f), Color.Transparent)
                        },
                        center = center,
                        radius = (glowRadius * 1.12f).coerceAtLeast(1f)
                    )
                    val orbitR = dialMaxR - 11.dp.toPx()
                    val innerOrbitR = dialMaxR - 25.dp.toPx()
                    val orbitStroke = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round)
                    val dashedStroke = Stroke(
                        width = 1.dp.toPx(),
                        cap = StrokeCap.Round,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 10.dp.toPx()), 0f)
                    )
                    val orbitSweepBrush = Brush.sweepGradient(
                        0.0f to Color.Transparent,
                        0.66f to Color.Transparent,
                        0.88f to primary.copy(alpha = 0.42f),
                        0.98f to secondary.copy(alpha = 0.78f),
                        1.0f to bright.copy(alpha = 0.92f)
                    )
                    val radarConeBrush = Brush.sweepGradient(
                        0.0f to Color.Transparent,
                        0.82f to Color.Transparent,
                        1.0f to primary.copy(alpha = if (extended.isDark) 0.085f else 0.055f)
                    )
                    val cometHaloR = 8.dp.toPx().coerceAtLeast(1f)
                    val cometHaloBrush = Brush.radialGradient(
                        colors = listOf(secondary.copy(alpha = 0.72f), Color.Transparent),
                        center = Offset.Zero,
                        radius = cometHaloR
                    )
                    val tickOuter = dialMaxR - 1.dp.toPx()
                    val majorInner = tickOuter - 7.5.dp.toPx()
                    val minorInner = tickOuter - 3.5.dp.toPx()
                    val majorColor = primary.copy(alpha = 0.50f)
                    val minorColor = borderColor.copy(alpha = 0.72f)
                    val majorStroke = 1.7.dp.toPx()
                    val minorStroke = 1.dp.toPx()
                    val ringR = dialMaxR - 18.dp.toPx()
                    val ringTrackColor = borderColor.copy(alpha = 0.68f)
                    val ringTrackStroke = Stroke(width = 3.dp.toPx())
                    val goalArcStroke = Stroke(width = 3.8.dp.toPx(), cap = StrokeCap.Round)
                    val goalGlowStroke = Stroke(width = 9.5.dp.toPx(), cap = StrokeCap.Round)
                    val goalArcTopLeft = Offset(center.x - ringR, center.y - ringR)
                    val goalArcSize = Size(ringR * 2f, ringR * 2f)
                    val driftAmp = 3.2.dp.toPx()
                    val starRadii = FloatArray(DIAL_STARS.size) { DIAL_STARS[it].radiusDp.dp.toPx() }
                    val starPath = Path()
                    val dashTrackColor = primary.copy(alpha = if (extended.isDark) 0.22f else 0.16f)
                    val oneDpPx = 1.dp.toPx()
                    val cometCorePx = 2.4.dp.toPx()
                    val waveExtraPx = 3.dp.toPx()
                    val goalTipHaloPx = 6.5.dp.toPx()
                    val goalTipCorePx = 2.6.dp.toPx()
                    val chargeTipCorePx = 3.2.dp.toPx()
                    val shockStroke1Px = 3.4.dp.toPx()
                    val shockStroke2Px = 2.5.dp.toPx()
                    val shockStroke3Px = 1.3.dp.toPx()

                    onDrawBehind {
                        val ambientT = dialAmbientTimeSec.floatValue
                        val breathe = 0.22f - 0.08f * cos(ambientT * (PI.toFloat() / 2.8f))
                        val press = pressProgressState.value
                        val orbitAngle = (ambientT * 18f) % 360f
                        val counterAngle = 360f - ((ambientT * (360f / 38f)) % 360f)
                        val starPhase = ambientT * ((2.0 * PI).toFloat() / 6.2f)
                        val progressRatio = progressRatioState.value
                        val drawT = launchProgress.value
                        val drawLaunching = pulseTrigger > 0 && drawT < 0.999f
                        val charge = rocketState?.chargeAnim?.value ?: 0f

                        // Twinkling multi-tone starfield (bright stars render as 4-point sparkles)
                        for (i in DIAL_STARS.indices) {
                            val star = DIAL_STARS[i]
                            val drift = sin(starPhase * star.speed + star.phase) * driftAmp
                            val twinkle = 0.30f + 0.70f * ((sin(starPhase * star.speed * 1.45f + star.phase) + 1f) * 0.5f)
                            val launchSparkle = if (drawLaunching && drawT < 0.55f) {
                                1f + sin((drawT / 0.55f) * PI).toFloat() * 0.45f
                            } else 1f
                            val baseColor = if (isFemale) {
                                when {
                                    i % 3 == 0 -> Color(0xFFFFF0F7)
                                    star.isEmerald -> secondary
                                    else -> primary
                                }
                            } else if (extended.isDark) {
                                if (star.isEmerald) secondary else primary
                            } else {
                                if (star.isEmerald) Color(0xFFE0F2FE) else Color.White
                            }
                            val pos = Offset(size.width * star.xFrac, size.height * star.yFrac + drift)
                            val baseAlpha = if (extended.isDark) 0.34f else 0.42f
                            val a = (baseAlpha * twinkle * launchSparkle).coerceAtMost(0.9f)
                            if (star.isCross) {
                                drawFourPointStar(
                                    path = starPath,
                                    center = pos,
                                    outerRadius = starRadii[i] * (1.85f + twinkle * 0.85f),
                                    color = baseColor.copy(alpha = a),
                                    innerRatio = 0.24f
                                )
                            } else {
                                drawCircle(
                                    color = baseColor.copy(alpha = a * 0.9f),
                                    radius = starRadii[i],
                                    center = pos
                                )
                            }
                        }

                        // Ambient radial glow (intensifies on press charge & flares emerald on launch)
                        val launchBoost = if (drawLaunching && drawT < 0.48f) {
                            sin((drawT / 0.48f) * PI).toFloat() * 0.34f
                        } else 0f
                        val pressBoost = press * 0.14f
                        val totalGlow = (breathe + pressBoost + launchBoost).coerceAtMost(0.66f)
                        val boostMix = ((launchBoost * 2.3f) + press * 0.25f).coerceIn(0f, 1f)
                        drawCircle(
                            brush = idleGlowBrush,
                            radius = glowRadius,
                            center = center,
                            alpha = totalGlow * (1f - boostMix * 0.62f)
                        )
                        if (boostMix > 0.005f) {
                            drawCircle(
                                brush = boostGlowBrush,
                                radius = glowRadius * (1f + launchBoost * 0.18f),
                                center = center,
                                alpha = totalGlow * boostMix
                            )
                        }

                        if (charge > 0.004f) {
                            drawCircle(
                                brush = chargeGlowBrush,
                                radius = glowRadius * (0.88f + charge * 0.24f),
                                center = center,
                                alpha = (charge * 0.85f).coerceIn(0f, 0.85f)
                            )
                        }

                        // Soft rotating radar sweep cone + primary orbital arc + comet head
                        rotate(orbitAngle + charge * charge * 540f, pivot = center) {
                            drawCircle(brush = radarConeBrush, radius = orbitR, center = center)
                            drawCircle(brush = orbitSweepBrush, radius = orbitR, center = center, style = orbitStroke)
                            translate(center.x + orbitR, center.y) {
                                drawCircle(brush = cometHaloBrush, radius = cometHaloR, center = Offset.Zero)
                                drawCircle(color = bright.copy(alpha = 0.95f), radius = cometCorePx, center = Offset.Zero)
                            }
                        }

                        // Counter-rotating dashed inner telemetry track
                        rotate(counterAngle - charge * charge * 360f, pivot = center) {
                            drawCircle(
                                color = dashTrackColor,
                                radius = innerOrbitR,
                                center = center,
                                style = dashedStroke
                            )
                        }

                        // 48 precision compass tick marks with sweeping launch shimmer wave
                        val waveAngleFrac = if (drawLaunching && drawT < 0.65f) drawT / 0.65f else -1f
                        for (i in 0 until 48) {
                            val isMajor = i % 6 == 0
                            var tickColor = if (isMajor) majorColor else minorColor
                            var extraLen = 0f
                            if (waveAngleFrac >= 0f) {
                                // Wave originates near top-right takeoff azimuth and splits symmetrically
                                val frac = ((i - 6 + 48) % 48) / 48f
                                val dist = minOf(frac, 1f - frac) * 2f
                                val band = 1f - (abs(dist - waveAngleFrac) / 0.22f).coerceIn(0f, 1f)
                                if (band > 0.01f) {
                                    val pulse = band * band * (1f - waveAngleFrac * 0.35f)
                                    tickColor = lerp(tickColor, secondary.copy(alpha = 0.95f), pulse)
                                    extraLen = pulse * waveExtraPx
                                }
                            }
                            if (charge > 0.004f) {
                                val tickFrac = i / 48f
                                if (tickFrac <= charge) {
                                    val lit = ((charge - tickFrac) / 0.14f).coerceIn(0f, 1f)
                                    val headBoost = 1f - lit
                                    val chargeCol = if (isFemale) {
                                        lerp(GeyserPrismPink, GeyserWaterCore, headBoost * 0.72f + charge * 0.35f)
                                    } else {
                                        lerp(RocketAccentGold, RocketFlameCore, headBoost * 0.8f + charge * 0.25f)
                                    }
                                    tickColor = lerp(tickColor, chargeCol, 0.88f)
                                    extraLen = maxOf(extraLen, (2.2f + headBoost * 3.6f + charge * 2.0f) * oneDpPx)
                                }
                            }
                            val tickInner = if (isMajor) majorInner else minorInner
                            val cx = DIAL_TICK_TRIG[i * 2]
                            val sy = DIAL_TICK_TRIG[i * 2 + 1]
                            drawLine(
                                color = tickColor,
                                start = Offset(center.x + cx * tickInner, center.y + sy * tickInner),
                                end = Offset(center.x + cx * (tickOuter + extraLen), center.y + sy * (tickOuter + extraLen)),
                                strokeWidth = if (isMajor) majorStroke else minorStroke,
                                cap = StrokeCap.Round
                            )
                        }

                        // Track ring & luminous weekly goal arc with glowing endpoint bead
                        drawCircle(
                            color = ringTrackColor,
                            radius = ringR,
                            center = center,
                            style = ringTrackStroke
                        )
                        if (weeklyGoal > 0 && progressRatio > 0.005f) {
                            val goalColor = goalColorState.value
                            val goalTipColor = goalTipColorState.value
                            val sweep = 360f * progressRatio
                            drawArc(
                                color = goalColor.copy(alpha = 0.22f),
                                startAngle = -90f,
                                sweepAngle = sweep,
                                useCenter = false,
                                topLeft = goalArcTopLeft,
                                size = goalArcSize,
                                style = goalGlowStroke
                            )
                            drawArc(
                                color = goalColor,
                                startAngle = -90f,
                                sweepAngle = sweep,
                                useCenter = false,
                                topLeft = goalArcTopLeft,
                                size = goalArcSize,
                                style = goalArcStroke
                            )
                            val tipAlpha = goalTipAlphaState.value
                            if (tipAlpha > 0.01f) {
                                val endRad = ((sweep - 90f) * PI / 180.0)
                                val tip = Offset(
                                    center.x + (cos(endRad) * ringR).toFloat(),
                                    center.y + (sin(endRad) * ringR).toFloat()
                                )
                                drawCircle(
                                    color = goalTipColor.copy(alpha = 0.42f * tipAlpha),
                                    radius = goalTipHaloPx,
                                    center = tip
                                )
                                drawCircle(
                                    color = bright.copy(alpha = tipAlpha),
                                    radius = goalTipCorePx,
                                    center = tip
                                )
                            }
                        }

                        // Blazing plasma charge-up arc (or dreamy starlight crystal spring arc in Female mode)
                        if (charge > 0.004f) {
                            val sweep = 360f * charge.coerceIn(0f, 1f)
                            val arcColor = if (isFemale) {
                                lerp(GeyserWaterAqua, GeyserPrismPink, (charge * 1.15f).coerceIn(0f, 1f))
                            } else {
                                lerp(RocketAccentGold, RocketFlameCore, charge * 0.52f)
                            }
                            val arcGlow = if (isFemale) {
                                lerp(GeyserWaterLight, GeyserPrismPink, charge * 0.45f)
                            } else {
                                RocketFlameAmber
                            }
                            val tipOuter = if (isFemale) GeyserWaterAqua else RocketFlameGold
                            val tipCore = if (isFemale) GeyserWaterCore else RocketFlameCore
                            drawArc(
                                color = arcGlow.copy(alpha = 0.44f + charge * 0.34f),
                                startAngle = -90f,
                                sweepAngle = sweep,
                                useCenter = false,
                                topLeft = goalArcTopLeft,
                                size = goalArcSize,
                                style = Stroke(width = (10f + charge * 5f) * oneDpPx, cap = StrokeCap.Round)
                            )
                            drawArc(
                                color = arcColor,
                                startAngle = -90f,
                                sweepAngle = sweep,
                                useCenter = false,
                                topLeft = goalArcTopLeft,
                                size = goalArcSize,
                                style = Stroke(width = (4.2f + charge * 1.4f) * oneDpPx, cap = StrokeCap.Round)
                            )
                            val endRad = (sweep - 90f) * (PI / 180.0)
                            val tip = Offset(
                                center.x + (cos(endRad) * ringR).toFloat(),
                                center.y + (sin(endRad) * ringR).toFloat()
                            )
                            drawCircle(color = tipOuter.copy(alpha = 0.78f), radius = (7.5f + charge * 4f) * oneDpPx, center = tip)
                            drawCircle(color = tipCore, radius = chargeTipCorePx, center = tip)
                        }

                        // Triple staggered sonic shockwave rings on launch
                        if (drawLaunching) {
                            drawShockwave(center, dialMaxR, drawT, 0.00f, 0.62f, 0.66f, 0.62f, shockStroke1Px, primary, 0.84f)
                            drawShockwave(center, dialMaxR, drawT, 0.08f, 0.64f, 0.62f, 0.56f, shockStroke2Px, secondary, 0.74f)
                            drawShockwave(center, dialMaxR, drawT, 0.17f, 0.66f, 0.60f, 0.68f, shockStroke3Px, bright, 0.48f)
                        }
                    }
                }
        )

        // 2. Center tactile launch button (all border/flash/recoil rendered in draw/graphicsLayer)
        val tertiaryContainer = MaterialTheme.colorScheme.tertiaryContainer
        LaunchDialButton(
            isMutating = isMutating,
            isTimerRunning = isTimerRunning,
            interactionSource = interactionSource,
            pressProgressState = pressProgressState,
            launchProgress = launchProgress,
            pulseTrigger = pulseTrigger,
            primary = primary,
            secondary = secondary,
            tertiary = tertiary,
            primaryContainer = primaryContainer,
            tertiaryContainer = tertiaryContainer,
            surface = surface,
            bright = bright,
            isDark = extended.isDark,
            rocketState = rocketState,
            onRocketChargeStart = onRocketChargeStart,
            onRocketChargeCancel = onRocketChargeCancel,
            onDialCenterChanged = onDialCenterChanged,
            gender = gender,
            beaconPulseProvider = {
                val breathe = 0.22f - 0.08f * cos(dialAmbientTimeSec.floatValue * (PI.toFloat() / 2.8f))
                (breathe - 0.14f) / 0.16f
            },
            onClick = {
                if (isTimerRunning) {
                    view.performRejectHaptic()
                    onBlockedByTimer()
                } else {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onQuickAdd()
                }
            }
        )

        // 3. Foreground takeoff choreography: flash, sparks, triple contrail, wingtip vortices & the EXACT same 3D plane
        if (isLaunching) {
            Spacer(
                modifier = Modifier
                    .fillMaxSize()
                    .drawWithCache {
                        val starPath = Path()
                        val flashR = 88.dp.toPx().coerceAtLeast(1f)
                        val flashCoreBrush = Brush.radialGradient(
                            colors = listOf(bright, secondary.copy(alpha = 0.55f), Color.Transparent),
                            center = Offset.Zero,
                            radius = flashR
                        )
                        val planeHaloR = 32.dp.toPx().coerceAtLeast(1f)
                        val planeHaloBrush = Brush.radialGradient(
                            colors = listOf(bright.copy(alpha = 0.75f), primary.copy(alpha = 0.35f), Color.Transparent),
                            center = Offset.Zero,
                            radius = planeHaloR
                        )
                        val thrusterR = 16.dp.toPx().coerceAtLeast(1f)
                        val thrusterBrush = Brush.radialGradient(
                            colors = listOf(bright, secondary.copy(alpha = 0.85f), Color.Transparent),
                            center = Offset.Zero,
                            radius = thrusterR
                        )
                        val badgeAuraR = 30.dp.toPx().coerceAtLeast(1f)
                        val badgeAuraBrush = Brush.radialGradient(
                            colors = listOf(secondary.copy(alpha = 0.48f), Color.Transparent),
                            center = Offset.Zero,
                            radius = badgeAuraR
                        )
                        onDrawBehind {
                            if (isFemale) {
                                drawExcavatorDigChoreography(
                                    t = launchProgress.value,
                                    primary = primary,
                                    secondary = secondary,
                                    bright = bright,
                                    flashCoreBrush = flashCoreBrush,
                                    flashR = flashR,
                                    badgeAuraBrush = if (showPlusOneBadge) badgeAuraBrush else null,
                                    badgeAuraR = badgeAuraR,
                                    starPath = starPath
                                )
                            } else {
                                drawTakeoffChoreography(
                                    t = launchProgress.value,
                                    primary = primary,
                                    secondary = secondary,
                                    tertiary = tertiary,
                                    bright = bright,
                                    isDark = extended.isDark,
                                    planeScratch = takeoffPlaneScratch,
                                    flashCoreBrush = flashCoreBrush,
                                    flashR = flashR,
                                    planeHaloBrush = planeHaloBrush,
                                    planeHaloR = planeHaloR,
                                    thrusterBrush = thrusterBrush,
                                    thrusterR = thrusterR,
                                    badgeAuraBrush = if (showPlusOneBadge) badgeAuraBrush else null,
                                    badgeAuraR = badgeAuraR,
                                    starPath = starPath
                                )
                            }
                        }
                    }
            )
        }

        // 4. Floating glowing "+1" badge (pure graphicsLayer kinematics, 0 recompositions)
        if (isLaunching && showPlusOneBadge) {
            Text(
                text = "+1",
                style = MonoMetricStyle.copy(fontSize = 28.sp, fontWeight = FontWeight.ExtraBold),
                color = secondary,
                modifier = Modifier
                    .align(Alignment.Center)
                    .graphicsLayer {
                        val t = launchProgress.value
                        val badgeT = ((t - 0.05f) / 0.78f).coerceIn(0f, 1f)
                        val a = when {
                            badgeT <= 0f || badgeT >= 1f -> 0f
                            badgeT < 0.14f -> badgeT / 0.14f
                            badgeT > 0.62f -> (1f - (badgeT - 0.62f) / 0.38f).coerceIn(0f, 1f)
                            else -> 1f
                        }
                        // Crisp overshoot pop on entry
                        val s = when {
                            badgeT < 0.16f -> {
                                val u = badgeT / 0.16f
                                0.55f + 0.72f * (1f - (1f - u).pow(3))
                            }
                            badgeT < 0.32f -> {
                                val u = (badgeT - 0.16f) / 0.16f
                                1.27f - 0.24f * (1f - (1f - u).pow(2))
                            }
                            else -> 1.03f - (badgeT - 0.32f) * 0.08f
                        }
                        val lift = (-12f - 88f * (1f - (1f - badgeT).pow(2.2f))).dp.toPx()
                        alpha = a
                        scaleX = s
                        scaleY = s
                        translationY = lift
                    }
            )
        }
    }
}

@Composable
private fun LaunchDialButton(
    isMutating: Boolean,
    isTimerRunning: Boolean,
    interactionSource: MutableInteractionSource,
    pressProgressState: State<Float>,
    launchProgress: Animatable<Float, *>,
    pulseTrigger: Int,
    primary: Color,
    secondary: Color,
    tertiary: Color,
    primaryContainer: Color,
    tertiaryContainer: Color,
    surface: Color,
    bright: Color,
    isDark: Boolean,
    rocketState: RocketEasterEggState?,
    onRocketChargeStart: () -> Unit,
    onRocketChargeCancel: () -> Unit,
    onDialCenterChanged: (Offset) -> Unit,
    gender: UserGender = UserGender.MALE,
    beaconPulseProvider: () -> Float = { 0.5f },
    onClick: () -> Unit
) {
    val isFemale = gender == UserGender.FEMALE
    val coroutineScope = rememberCoroutineScope()
    val latestIsMutating by rememberUpdatedState(isMutating)
    val latestIsTimerRunning by rememberUpdatedState(isTimerRunning)
    val latestRocketState by rememberUpdatedState(rocketState)
    val latestOnClick by rememberUpdatedState(onClick)
    val latestOnChargeStart by rememberUpdatedState(onRocketChargeStart)
    val latestOnChargeCancel by rememberUpdatedState(onRocketChargeCancel)
    val chargeStage = rocketState?.chargeStage ?: 0
    val isRocketLaunching = rocketState?.isLaunching == true
    val buttonCd = stringResource(
        when {
            isTimerRunning && isFemale -> R.string.counter_timer_locked_title_female
            isTimerRunning -> R.string.counter_timer_locked_title
            isFemale -> R.string.counter_launch_action_female
            else -> R.string.counter_launch_action
        }
    )
    val excavatorPath = remember { Path() }
    val rocketMorphPaths = remember { RocketScratchPaths() }
    val heroPlaneScratch = remember { PaperPlane3DScratch() }

    Box(
        modifier = Modifier
            .size(186.dp)
            .onGloballyPositioned { coords ->
                onDialCenterChanged(coords.boundsInRoot().center)
            }
            .graphicsLayer {
                val press = pressProgressState.value
                val t = launchProgress.value
                val charge = rocketState?.chargeAnim?.value ?: 0f
                val recoil = if (pulseTrigger > 0 && t < 0.26f) {
                    sin((t / 0.26f) * PI).toFloat() * 0.042f
                } else 0f
                val s = (1f - press * 0.085f - charge * 0.032f + recoil).coerceIn(0.86f, 1.06f)
                scaleX = s
                scaleY = s
                if (charge > 0.004f) {
                    val phase = rocketState?.phaseSeconds ?: 0f
                    val tremor = charge.pow(1.45f)
                    translationX = sin(phase * 134f) * 3.8.dp.toPx() * tremor
                    translationY = cos(phase * 152f + 0.6f) * 3.2.dp.toPx() * tremor
                }
            }
            .clip(CircleShape)
            .drawWithCache {
                val r = size.minDimension / 2f
                if (r <= 1.dp.toPx()) return@drawWithCache onDrawBehind {}
                val center = Offset(r, r)
                val accent = if (isTimerRunning) tertiary else primary
                val accentContainer = if (isTimerRunning) tertiaryContainer else primaryContainer
                val restingBrush = Brush.radialGradient(
                    colors = listOf(accentContainer.copy(alpha = if (isDark) 0.92f else 0.96f), surface.copy(alpha = if (isDark) 0.90f else 0.94f)),
                    center = Offset(r * 0.88f, r * 0.76f),
                    radius = (r * 1.18f).coerceAtLeast(1f)
                )
                val flashBrush = Brush.radialGradient(
                    colors = listOf(secondary.copy(alpha = 0.42f), primary.copy(alpha = 0.18f), Color.Transparent),
                    center = center,
                    radius = r.coerceAtLeast(1f)
                )
                val chargeInnerBrush = Brush.radialGradient(
                    colors = if (isFemale) {
                        listOf(
                            GeyserWaterAqua.copy(alpha = 0.46f),
                            GeyserPrismPink.copy(alpha = 0.30f),
                            Color.Transparent
                        )
                    } else {
                        listOf(RocketFlameGold.copy(alpha = 0.56f), RocketFlameAmber.copy(alpha = 0.28f), Color.Transparent)
                    },
                    center = Offset(r, r * 1.12f),
                    radius = (r * 1.08f).coerceAtLeast(1f)
                )
                val specularRimBrush = Brush.linearGradient(
                    colors = listOf(
                        bright.copy(alpha = if (isDark) 0.34f else 0.72f),
                        Color.Transparent,
                        accent.copy(alpha = if (isDark) 0.16f else 0.12f)
                    ),
                    start = Offset(0f, 0f),
                    end = Offset(size.width, size.height)
                )
                val borderStroke = Stroke(width = 2.dp.toPx())
                val innerRimStroke = Stroke(width = 1.2.dp.toPx())
                val chargeStroke = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round)
                onDrawBehind {
                    val press = pressProgressState.value
                    val t = launchProgress.value
                    val charge = rocketState?.chargeAnim?.value ?: 0f
                    val flash = if (!isTimerRunning && pulseTrigger > 0 && t < 0.38f) (1f - t / 0.38f).pow(1.4f) else 0f

                    drawCircle(brush = restingBrush, radius = r, center = center)
                    val overlayAlpha = (flash * 0.9f + press * 0.32f).coerceIn(0f, 1f)
                    if (overlayAlpha > 0.005f) {
                        drawCircle(brush = flashBrush, radius = r, center = center, alpha = overlayAlpha)
                    }
                    if (charge > 0.004f) {
                        drawCircle(brush = chargeInnerBrush, radius = r, center = center, alpha = charge.coerceIn(0f, 1f))
                    }
                    // Machined inner glass specular highlight
                    drawCircle(
                        brush = specularRimBrush,
                        radius = r - 3.dp.toPx(),
                        center = center,
                        style = innerRimStroke
                    )
                    // Outer crisp ring shifting emerald/aqua on launch or glowing on charge
                    val baseRim = lerp(accent.copy(alpha = 0.65f + press * 0.35f), secondary, flash * 0.9f)
                    val rimColor = if (charge > 0.004f) {
                        val targetRim = if (isFemale) {
                            lerp(GeyserWaterAqua, GeyserPrismPink, charge * 0.65f)
                        } else {
                            lerp(RocketAccentGold, RocketFlameCore, charge * 0.65f)
                        }
                        lerp(baseRim, targetRim, charge.coerceIn(0f, 1f))
                    } else baseRim
                    drawCircle(
                        color = rimColor,
                        radius = r - 1.dp.toPx(),
                        center = center,
                        style = borderStroke
                    )
                    // Tightening charge-up halo while pressing
                    if (press > 0.02f || charge > 0.004f) {
                        val haloColor = if (charge > 0.004f) {
                            val hc = if (isFemale) {
                                lerp(GeyserWaterAqua, GeyserPrismPink, charge * 0.55f)
                            } else {
                                lerp(RocketAccentGold, RocketFlameCore, charge * 0.5f)
                            }
                            hc.copy(alpha = 0.38f + charge * 0.58f)
                        } else {
                            accent.copy(alpha = press * 0.48f)
                        }
                        val insetDp = 6f + (1f - press) * 14f - charge * 2f
                        drawCircle(
                            color = haloColor,
                            radius = (r - insetDp.coerceAtLeast(3f).dp.toPx()).coerceAtLeast(1f),
                            center = center,
                            style = chargeStroke
                        )
                    }
                }
            }
            .indication(
                interactionSource = interactionSource,
                indication = ripple(bounded = true, color = if (isTimerRunning) tertiary else primary)
            )
            .semantics(mergeDescendants = true) {
                role = Role.Button
                if (!isMutating && !isRocketLaunching) {
                    onClick(label = buttonCd) {
                        latestOnClick()
                        true
                    }
                }
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val rs = latestRocketState
                    if (latestIsMutating || rs?.isLaunching == true) {
                        waitForUpOrCancellation()
                        return@awaitEachGesture
                    }
                    val press = PressInteraction.Press(down.position)
                    interactionSource.tryEmit(press)
                    val seqAtDown = rs?.launchSeq ?: 0
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val maxHoldRadius = (size.width.coerceAtMost(size.height) * 0.78f).coerceAtLeast(120f)
                    val slop = viewConfiguration.touchSlop * 1.5f
                    var startedCharge = false
                    val chargeTimerJob = if (!latestIsTimerRunning && rs != null) {
                        coroutineScope.launch {
                            delay(RocketEasterEggState.CHARGE_HOLD_DELAY_MS)
                            startedCharge = true
                            latestOnChargeStart()
                        }
                    } else {
                        null
                    }
                    var cancelled = false
                    try {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Main)
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            val currentRs = latestRocketState
                            val launchedNow = currentRs != null &&
                                (currentRs.launchSeq != seqAtDown || currentRs.isLaunching)
                            if (launchedNow) {
                                break
                            }
                            if (!change.pressed || change.changedToUpIgnoreConsumed()) {
                                val dist = (change.position - down.position).getDistance()
                                if (!startedCharge && dist > slop) {
                                    cancelled = true
                                }
                                if (!cancelled && !startedCharge) {
                                    change.consume()
                                    latestOnClick()
                                }
                                break
                            }
                            if (!startedCharge) {
                                if (change.isConsumed || (change.position - down.position).getDistance() > slop) {
                                    cancelled = true
                                    break
                                }
                            } else {
                                if ((change.position - center).getDistance() > maxHoldRadius) {
                                    cancelled = true
                                    break
                                }
                                change.consume()
                            }
                        }
                    } finally {
                        chargeTimerJob?.cancel()
                        val currentRs = latestRocketState
                        val launchedNow = currentRs != null &&
                            (currentRs.launchSeq != seqAtDown || currentRs.isLaunching)
                        if ((startedCharge || currentRs?.isCharging == true) && !launchedNow) {
                            latestOnChargeCancel()
                        }
                        interactionSource.tryEmit(
                            if (cancelled) PressInteraction.Cancel(press) else PressInteraction.Release(press)
                        )
                    }
                }
            }
            .testTag("quick_add_button"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(top = if (!isFemale && !isTimerRunning) 0.dp else 2.dp)
        ) {
            if (isFemale && !isTimerRunning) {
                Canvas(
                    modifier = Modifier
                        .size(width = 62.dp, height = 44.dp)
                        .graphicsLayer {
                            val charge = rocketState?.chargeAnim?.value ?: 0f
                            val press = pressProgressState.value
                            val t = launchProgress.value
                            val launching = pulseTrigger > 0 && t < 0.999f
                            val bounce = if (launching && t < 0.36f) {
                                sin((t / 0.36f) * PI).toFloat() * 0.14f
                            } else 0f
                            val s = (1f - press * 0.06f * (1f - charge) + charge * 0.10f + bounce)
                            scaleX = s
                            scaleY = s
                            alpha = if (isRocketLaunching) 0f else 1f
                        }
                ) {
                    val t = launchProgress.value
                    val press = pressProgressState.value
                    val charge = rocketState?.chargeAnim?.value ?: 0f
                    val launching = pulseTrigger > 0 && t < 0.999f
                    val digPose = if (launching) {
                        sampleExcavatorDigPose(t)
                    } else {
                        null
                    }
                    val chargeVib = if (charge > 0.004f) {
                        sin((rocketState?.phaseSeconds ?: 0f) * 38f) * 8f * charge
                    } else 0f
                    val boomDeg = (digPose?.boomAngleDeg ?: -38f) + press * 10f + charge * 14f + chargeVib * 0.35f
                    val stickDeg = (digPose?.stickAngleDeg ?: 66f) - press * 12f - charge * 22f + chargeVib * 0.55f
                    val bucketDeg = (digPose?.bucketAngleDeg ?: 54f) + press * 14f + charge * 18f
                    val beaconGlow = (0.38f + beaconPulseProvider().coerceIn(0f, 1f) * 0.62f + charge * 0.5f).coerceIn(0f, 1f)
                    drawVectorExcavator(
                        center = Offset(size.width * 0.43f, size.height * 0.54f),
                        scalePx = 42.dp.toPx(),
                        boomAngleDeg = boomDeg,
                        stickAngleDeg = stickDeg,
                        bucketAngleDeg = bucketDeg,
                        treadPhase = digPose?.treadPhase ?: (charge * 3f),
                        beaconGlow = beaconGlow,
                        chassisPitchDeg = digPose?.chassisPitchDeg ?: (press * 1.8f),
                        cabLiftU = digPose?.cabLiftU ?: 0f,
                        scoopFill = digPose?.scoopFill ?: 0f,
                        showGroundSeam = launching || press > 0.15f,
                        path = excavatorPath
                    )
                }
            } else if (isTimerRunning) {
                Icon(
                    imageVector = AppIcons.Timer,
                    contentDescription = buttonCd,
                    modifier = Modifier
                        .size(38.dp)
                        .graphicsLayer {
                            val press = pressProgressState.value
                            val s = 1f - press * 0.06f
                            scaleX = s
                            scaleY = s
                        },
                    tint = tertiary
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(76.dp)
                        .drawWithCache {
                            val unitR = 100f
                            val glowCenter = Offset(size.width * 0.50f, size.height * 0.54f)
                            val shadowCenter = Offset(size.width * 0.50f, size.height * 0.80f)
                            val ambientBrush = Brush.radialGradient(
                                colors = if (isDark) {
                                    listOf(
                                        primary.copy(alpha = 0.34f),
                                        secondary.copy(alpha = 0.16f),
                                        Color.Transparent
                                    )
                                } else {
                                    listOf(
                                        Color(0xFF1D4ED8).copy(alpha = 0.16f),
                                        Color(0xFF0EA5E9).copy(alpha = 0.10f),
                                        Color.Transparent
                                    )
                                },
                                center = glowCenter,
                                radius = (size.width * 0.56f).coerceAtLeast(1f)
                            )
                            val contactShadowBrush = Brush.radialGradient(
                                colors = listOf(
                                    Color(0xFF0B1F3A).copy(alpha = if (isDark) 0.44f else 0.18f),
                                    Color.Transparent
                                ),
                                center = shadowCenter,
                                radius = (size.width * 0.36f).coerceAtLeast(1f)
                            )
                            val chargeBloomBrush = Brush.radialGradient(
                                colors = listOf(
                                    RocketFlameCore.copy(alpha = 0.90f),
                                    RocketFlameGold.copy(alpha = 0.65f),
                                    RocketFlameAmber.copy(alpha = 0.32f),
                                    Color.Transparent
                                ),
                                center = Offset(size.width * 0.50f, size.height * 0.54f),
                                radius = (size.width * 0.62f).coerceAtLeast(1f)
                            )
                            val morphBrushes = RocketCachedBrushes(
                                unitRadius = unitR,
                                cosmosBrush = Brush.verticalGradient(listOf(RocketCosmosZenith, RocketCosmosMid, RocketCosmosHorizon, RocketCosmosEmber)),
                                vignetteBrush = Brush.radialGradient(listOf(Color.Transparent, RocketCosmosZenith)),
                                unitGoldGlow = Brush.radialGradient(
                                    colors = listOf(RocketFlameGold, RocketAccentGold.copy(alpha = 0.42f), Color.Transparent),
                                    center = Offset.Zero,
                                    radius = unitR
                                ),
                                unitFlameGlow = Brush.radialGradient(
                                    colors = listOf(RocketFlameGold, RocketFlameAmber.copy(alpha = 0.62f), RocketFlameCrimson.copy(alpha = 0.22f), Color.Transparent),
                                    center = Offset.Zero,
                                    radius = unitR
                                ),
                                unitWhiteGlow = Brush.radialGradient(
                                    colors = listOf(RocketFlameCore, RocketFlameGold.copy(alpha = 0.55f), Color.Transparent),
                                    center = Offset.Zero,
                                    radius = unitR
                                ),
                                unitCyanGlow = Brush.radialGradient(
                                    colors = listOf(RocketAuroraCyan, RocketAuroraCyan.copy(alpha = 0.35f), Color.Transparent),
                                    center = Offset.Zero,
                                    radius = unitR
                                ),
                                unitRoseGlow = Brush.radialGradient(
                                    colors = listOf(RocketAuroraRose, RocketAuroraRose.copy(alpha = 0.35f), Color.Transparent),
                                    center = Offset.Zero,
                                    radius = unitR
                                ),
                                unitVioletGlow = Brush.radialGradient(
                                    colors = listOf(RocketAuroraViolet, RocketAuroraViolet.copy(alpha = 0.35f), Color.Transparent),
                                    center = Offset.Zero,
                                    radius = unitR
                                ),
                                unitSmokeWarm = Brush.radialGradient(
                                    colors = listOf(RocketSmokeWarm.copy(alpha = 0.85f), RocketFlameAmber.copy(alpha = 0.30f), Color.Transparent),
                                    center = Offset.Zero,
                                    radius = unitR
                                ),
                                unitSmokeCool = Brush.radialGradient(
                                    colors = listOf(RocketSmokeCool.copy(alpha = 0.55f), RocketCosmosMid.copy(alpha = 0.16f), Color.Transparent),
                                    center = Offset.Zero,
                                    radius = unitR
                                )
                            )
                            onDrawBehind {
                                val t = launchProgress.value
                                val press = pressProgressState.value
                                val launching = pulseTrigger > 0 && t < 0.999f
                                val charge = rocketState?.chargeAnim?.value ?: 0f
                                val phase = rocketState?.phaseSeconds ?: 0f
                                val floatNorm = beaconPulseProvider().coerceIn(0f, 1f)
                                val visibility = when {
                                    isRocketLaunching -> 0f
                                    !launching -> 1f
                                    t < 0.025f -> 1f - (t / 0.025f)
                                    t < 0.70f -> 0f
                                    else -> ((t - 0.70f) / 0.30f).coerceIn(0f, 1f)
                                }
                                if (visibility > 0.005f) {
                                    val cx = size.width * 0.50f
                                    val cyBase = size.height * 0.50f
                                    val liftY = -charge * 8.dp.toPx()
                                    val cy = cyBase + liftY
                                    val flicker = 0.86f + 0.18f * sin(phase * 84f)

                                    drawCircle(
                                        brush = ambientBrush,
                                        radius = size.width * (0.48f + floatNorm * 0.05f),
                                        center = glowCenter,
                                        alpha = visibility * (0.76f + floatNorm * 0.24f) * (1f - charge * 0.45f)
                                    )
                                    drawOval(
                                        brush = contactShadowBrush,
                                        topLeft = Offset(size.width * 0.20f, size.height * 0.76f),
                                        size = Size(
                                            size.width * (0.60f - floatNorm * 0.06f),
                                            size.height * 0.14f
                                        ),
                                        alpha = visibility * (1f - charge * 0.85f)
                                    )
                                    if (charge > 0.004f) {
                                        // Intense turbine aura turning cyan -> gold -> plasma white
                                        drawCircle(
                                            brush = chargeBloomBrush,
                                            radius = size.width * (0.42f + charge * 0.22f) * flicker,
                                            center = Offset(cx, cy + 8.dp.toPx() * charge),
                                            alpha = visibility * (charge.pow(1.1f) * 0.92f).coerceIn(0f, 1f)
                                        )
                                        // Spinning tightening energy lock ring around the rotating 3D plane
                                        val ringR = size.width * (0.62f - charge * 0.14f)
                                        rotate(phase * (140f + charge * 360f), pivot = Offset(cx, cy)) {
                                            drawArc(
                                                color = lerp(RocketAuroraCyan, RocketFlameGold, charge).copy(alpha = visibility * charge * 0.85f),
                                                startAngle = 0f,
                                                sweepAngle = 110f,
                                                useCenter = false,
                                                topLeft = Offset(cx - ringR, cy - ringR),
                                                size = Size(ringR * 2f, ringR * 2f),
                                                style = Stroke(width = 2.0.dp.toPx(), cap = StrokeCap.Round)
                                            )
                                            drawArc(
                                                color = lerp(primary, RocketFlameCore, charge).copy(alpha = visibility * charge * 0.72f),
                                                startAngle = 180f,
                                                sweepAngle = 110f,
                                                useCenter = false,
                                                topLeft = Offset(cx - ringR, cy - ringR),
                                                size = Size(ringR * 2f, ringR * 2f),
                                                style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
                                            )
                                        }
                                        // Pre-morph vertical ignition flame plume roaring beneath tail
                                        if (charge > 0.36f) {
                                            val ignT = ((charge - 0.36f) / 0.64f).coerceIn(0f, 1f)
                                            val flameLen = (14f + 36f * ignT) * dpScaleCompat(size.height) * flicker
                                            val flameW = (6f + 8f * ignT) * dpScaleCompat(size.height)
                                            val tailY = cy + 19.dp.toPx()
                                            drawLine(
                                                color = RocketFlameAmber.copy(alpha = visibility * ignT * 0.78f),
                                                start = Offset(cx, tailY),
                                                end = Offset(cx, tailY + flameLen),
                                                strokeWidth = flameW * 1.45f,
                                                cap = StrokeCap.Round
                                            )
                                            drawLine(
                                                color = RocketFlameGold.copy(alpha = visibility * ignT * 0.92f),
                                                start = Offset(cx, tailY),
                                                end = Offset(cx, tailY + flameLen * 0.76f),
                                                strokeWidth = flameW * 0.92f,
                                                cap = StrokeCap.Round
                                            )
                                            drawLine(
                                                color = RocketFlameCore.copy(alpha = visibility * ignT),
                                                start = Offset(cx, tailY),
                                                end = Offset(cx, tailY + flameLen * 0.44f),
                                                strokeWidth = flameW * 0.44f,
                                                cap = StrokeCap.Round
                                            )
                                        }
                                    }

                                    // Real-time 3D matte-ceramic paper dart with live rolling keel & folding rocket morph
                                    val morphFadeOut = 1f - smoothStep(0.68f, 0.88f, charge)
                                    val planeAlpha = visibility * morphFadeOut
                                    if (planeAlpha > 0.005f) {
                                        val returnU = if (launching && t >= 0.70f) {
                                            val u = ((t - 0.70f) / 0.30f).coerceIn(0f, 1f)
                                            1f - (1f - u).pow(3)
                                        } else 1f
                                        val returnOvershoot = if (launching && t >= 0.70f) {
                                            val u = ((t - 0.70f) / 0.30f).coerceIn(0f, 1f)
                                            sin(u * PI).toFloat() * 0.08f
                                        } else 0f
                                        val returnShift = (1f - returnU) * 32.dp.toPx()
                                        val idleWeight = if (!launching) {
                                            (1f - press * 8f).coerceIn(0f, 1f) * (1f - charge * 12f).coerceIn(0f, 1f)
                                        } else 0f
                                        val idleWave = floatNorm - 0.5f
                                        val idleSwell = sin(floatNorm * PI * 2.0).toFloat()
                                        val idleFloat = ((-idleWave * 6.8f) + idleSwell * 1.4f).dp.toPx() * idleWeight
                                        val idleDriftX = (idleSwell * 1.8f).dp.toPx() * idleWeight
                                        val crouch = if (!launching) press * 3.8.dp.toPx() * (1f - charge) else 0f

                                        val rotateVerticalU = smoothStep(0.0f, 0.56f, charge)
                                        val foldU = smoothStep(0.50f, 0.86f, charge)
                                        val spinU = smoothStep(0.52f, 0.90f, charge)

                                        val idleRoll = (-idleWave * 18.0f + idleSwell * 5.5f) * idleWeight
                                        val idlePitch = (idleWave * 9.5f + idleSwell * 2.8f) * idleWeight
                                        val idleHeading = (idleSwell * 3.8f) * idleWeight

                                        val headingDeg = if (!launching) {
                                            (48f + idleHeading - press * 5f * (1f - charge)) * (1f - rotateVerticalU)
                                        } else {
                                            48f - (1f - returnU) * 10f
                                        }
                                        val bankDeg = if (!launching) {
                                            (-14f + idleRoll - press * 6f * (1f - charge)) * (1f - rotateVerticalU) -
                                                sin(rotateVerticalU * PI).toFloat() * 18f +
                                                spinU * 360f
                                        } else {
                                            -14f - (1f - returnU) * 18f
                                        }
                                        val pitchDeg = if (!launching) {
                                            -34f + idlePitch - press * 4f * (1f - charge) - 8f * rotateVerticalU + 12f * foldU
                                        } else {
                                            -34f - (1f - returnU) * 10f
                                        }
                                        val planeScale = (0.72f + 0.28f * returnU + returnOvershoot) *
                                            (1f - (if (!launching) press * 0.06f * (1f - charge) else 0f) + rotateVerticalU * 0.14f) *
                                            (1f - smoothStep(0.70f, 0.90f, charge) * 0.16f)

                                        drawPaperPlane3D(
                                            center = Offset(
                                                cx - returnShift - crouch * 0.72f + idleDriftX,
                                                cy + returnShift * 0.72f + crouch + idleFloat
                                            ),
                                            radiusPx = 30.dp.toPx() * planeScale,
                                            headingDeg = headingDeg,
                                            bankDeg = bankDeg,
                                            pitchDeg = pitchDeg,
                                            isDark = isDark,
                                            primary = primary,
                                            secondary = secondary,
                                            scratch = heroPlaneScratch,
                                            wingFold = foldU * 0.85f,
                                            energyGlow = smoothStep(0.18f, 0.86f, charge),
                                            alpha = planeAlpha
                                        )
                                    }

                                    // Morph smoothly into the EXACT vertical heavy-lift rocket during final phase
                                    if (charge > 0.004f) {
                                        val morphU = smoothStep(0.66f, 0.94f, charge)
                                        if (morphU > 0.01f) {
                                            drawHeavyLiftRocket(
                                                center = Offset(cx, cy - 2.dp.toPx()),
                                                scaleFactor = 0.46f + 0.16f * morphU,
                                                tiltDeg = 0f,
                                                phase = phase,
                                                thrust = (0.55f + 0.65f * morphU) * flicker,
                                                hasBoosters = morphU > 0.45f,
                                                alpha = visibility * morphU,
                                                brushes = morphBrushes,
                                                paths = rocketMorphPaths
                                            )
                                        }
                                        // Dazzling electric-gold morph flash ring right at the swap peak
                                        if (charge in 0.64f..0.94f) {
                                            val flashU = ((charge - 0.64f) / 0.30f).coerceIn(0f, 1f)
                                            val burstA = sin(flashU * PI).toFloat().coerceIn(0f, 1f) * 0.88f
                                            drawCircle(
                                                color = RocketFlameCore.copy(alpha = visibility * burstA),
                                                radius = size.width * (0.20f + flashU * 0.56f),
                                                center = Offset(cx, cy),
                                                style = Stroke(width = (3.5f * (1f - flashU * 0.7f)).dp.toPx())
                                            )
                                            drawCircle(
                                                brush = morphBrushes.unitWhiteGlow,
                                                radius = size.width * (0.18f + flashU * 0.36f),
                                                center = Offset(cx, cy),
                                                alpha = visibility * burstA * 0.55f
                                            )
                                        }
                                    }
                                }
                            }
                        }
                )
            }
            Spacer(modifier = Modifier.height(when {
                isFemale && !isTimerRunning -> 6.dp
                isTimerRunning -> 10.dp
                else -> 0.dp
            }))
            Text(
                text = when {
                    chargeStage == 1 && isFemale -> stringResource(R.string.geyser_stage_title_1)
                    chargeStage == 2 && isFemale -> stringResource(R.string.geyser_stage_title_2)
                    chargeStage >= 3 && isFemale -> stringResource(R.string.geyser_stage_title_3)
                    chargeStage == 1 -> stringResource(R.string.rocket_stage_title_3)
                    chargeStage == 2 -> stringResource(R.string.rocket_stage_title_2)
                    chargeStage >= 3 -> stringResource(R.string.rocket_stage_title_1)
                    isTimerRunning && isFemale -> stringResource(R.string.counter_timer_locked_title_female)
                    isTimerRunning -> stringResource(R.string.counter_timer_locked_title)
                    isFemale -> stringResource(R.string.counter_launch_action_female)
                    else -> stringResource(R.string.counter_launch_action)
                },
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = when {
                    chargeStage > 0 && isFemale -> if (isDark) GeyserWaterCore else primary
                    chargeStage > 0 && isDark -> RocketFlameCore
                    else -> MaterialTheme.colorScheme.onSurface
                }
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = when {
                    chargeStage == 1 && isFemale -> stringResource(R.string.geyser_stage_sub_3)
                    chargeStage == 2 && isFemale -> stringResource(R.string.geyser_stage_sub_2)
                    chargeStage >= 3 && isFemale -> stringResource(R.string.geyser_stage_sub_1)
                    chargeStage == 1 -> stringResource(R.string.rocket_stage_sub_3)
                    chargeStage == 2 -> stringResource(R.string.rocket_stage_sub_2)
                    chargeStage >= 3 -> stringResource(R.string.rocket_stage_sub_1)
                    isTimerRunning && isFemale -> stringResource(R.string.counter_timer_locked_sub_female)
                    isTimerRunning -> stringResource(R.string.counter_timer_locked_sub)
                    else -> stringResource(R.string.counter_launch_sub)
                },
                style = MaterialTheme.typography.bodySmall,
                color = when {
                    chargeStage > 0 && isFemale -> if (isDark) GeyserWaterAqua else ExcavatorYellow
                    chargeStage > 0 -> if (isDark) RocketFlameGold else tertiary
                    isTimerRunning -> tertiary
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
        }
    }
}

private fun DrawScope.drawShockwave(
    center: Offset,
    dialMaxR: Float,
    t: Float,
    start: Float,
    duration: Float,
    fromMul: Float,
    spanMul: Float,
    strokePx: Float,
    color: Color,
    peakAlpha: Float
) {
    val w = ((t - start) / duration).coerceIn(0f, 1f)
    if (w > 0f && w < 1f) {
        val eased = 1f - (1f - w).pow(2.2f)
        drawCircle(
            color = color.copy(alpha = (1f - w).pow(1.6f) * peakAlpha),
            radius = dialMaxR * (fromMul + spanMul * eased),
            center = center,
            style = Stroke(width = (strokePx * (1f - w * 0.62f)).coerceAtLeast(0.6f))
        )
    }
}

private fun smoothStep(edge0: Float, edge1: Float, x: Float): Float {
    val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

private fun dpScaleCompat(heightPx: Float): Float = (heightPx / 200f).coerceAtLeast(0.6f)

private fun DrawScope.drawTakeoffChoreography(
    t: Float,
    primary: Color,
    secondary: Color,
    tertiary: Color,
    bright: Color,
    isDark: Boolean,
    planeScratch: PaperPlane3DScratch,
    flashCoreBrush: Brush,
    flashR: Float,
    planeHaloBrush: Brush,
    planeHaloR: Float,
    thrusterBrush: Brush,
    thrusterR: Float,
    badgeAuraBrush: Brush?,
    badgeAuraR: Float,
    starPath: Path
) {
    val start = Offset(size.width / 2f, size.height / 2f - 23.dp.toPx())
    val ctrl = Offset(size.width / 2f + 44.dp.toPx(), size.height / 2f - 78.dp.toPx())
    val end = Offset(size.width / 2f + 168.dp.toPx(), size.height / 2f - 172.dp.toPx())
    val maxBurstR = 128.dp.toPx()

    // 1. Ignition core bloom (0..0.28)
    if (t < 0.28f) {
        val ft = (t / 0.28f).coerceIn(0f, 1f)
        val eased = 1f - (1f - ft).pow(2.4f)
        val flashAlpha = (1f - ft).pow(1.7f) * 0.78f
        val r = flashR * (0.28f + 0.92f * eased)
        translate(start.x, start.y) {
            drawCircle(brush = flashCoreBrush, radius = r, center = Offset.Zero, alpha = flashAlpha)
        }
    }

    // 2. Soft halo traveling with the floating "+1" badge
    if (badgeAuraBrush != null) {
        val badgeT = ((t - 0.05f) / 0.78f).coerceIn(0f, 1f)
        if (badgeT > 0.01f && badgeT < 0.99f) {
            val ba = when {
                badgeT < 0.14f -> badgeT / 0.14f
                badgeT > 0.62f -> (1f - (badgeT - 0.62f) / 0.38f).coerceIn(0f, 1f)
                else -> 1f
            }
            val lift = (-12f - 88f * (1f - (1f - badgeT).pow(2.2f))).dp.toPx()
            translate(size.width / 2f, size.height / 2f + lift) {
                drawCircle(brush = badgeAuraBrush, radius = badgeAuraR, center = Offset.Zero, alpha = ba * 0.85f)
            }
        }
    }

    // 3. Burst sparks: elongated velocity streaks + 4-point diamond stars (zero trig per frame)
    for (spark in DIAL_SPARKS) {
        val pt = ((t - spark.delayFrac) / 0.62f).coerceIn(0f, 1f)
        if (pt > 0f && pt < 1f) {
            val eased = 1f - (1f - pt).pow(2.4f)
            val dist = maxBurstR * spark.speedMul * eased
            val px = start.x + spark.cosA * dist
            val py = start.y + spark.sinA * dist
            val alpha = (1f - pt).pow(1.45f) * 0.95f
            val baseColor = when (spark.tintKind) {
                2 -> tertiary
                1 -> secondary
                else -> primary
            }
            if (spark.isStreak) {
                val tailLen = (6f + spark.sizeDp * 4.2f).dp.toPx() * (1f - pt * 0.72f)
                val tx = start.x + spark.cosA * (dist - tailLen).coerceAtLeast(0f)
                val ty = start.y + spark.sinA * (dist - tailLen).coerceAtLeast(0f)
                drawLine(
                    color = baseColor.copy(alpha = alpha),
                    start = Offset(tx, ty),
                    end = Offset(px, py),
                    strokeWidth = (spark.sizeDp * 0.95f * (1f - pt * 0.45f)).dp.toPx(),
                    cap = StrokeCap.Round
                )
                drawCircle(
                    color = bright.copy(alpha = alpha * 0.85f),
                    radius = (spark.sizeDp * 0.42f * (1f - pt * 0.5f)).dp.toPx(),
                    center = Offset(px, py)
                )
            } else {
                val r = (spark.sizeDp * 1.9f * (1f - pt * 0.42f)).dp.toPx()
                drawFourPointStar(
                    path = starPath,
                    center = Offset(px, py),
                    outerRadius = r,
                    color = baseColor.copy(alpha = alpha),
                    innerRatio = 0.28f
                )
                drawCircle(
                    color = bright.copy(alpha = alpha * 0.9f),
                    radius = r * 0.28f,
                    center = Offset(px, py)
                )
            }
        }
    }

    // 4. Curved climb kinematics (smooth ease-in-out with energetic acceleration)
    val flightT = ((t - 0.025f) / 0.60f).coerceIn(0f, 1f)
    val eased = if (flightT < 0.45f) {
        val u = flightT / 0.45f
        0.45f * u * u * u
    } else {
        val u = (flightT - 0.45f) / 0.55f
        0.45f + 0.55f * (1f - (1f - u).pow(3))
    }
    val tailT = (eased - 0.52f).coerceIn(0f, 1f)
    val trailFade = if (t < 0.54f) 1f else (1f - (t - 0.54f) / 0.30f).coerceIn(0f, 1f)

    // 5. Gorgeous triple-layer luminous tapered contrail + twin delicate wingtip vortices
    if (eased > 0.02f && trailFade > 0.01f) {
        val steps = 28
        var prev = quadPoint(start, ctrl, end, tailT)
        var prevLeft = prev
        var prevRight = prev
        for (i in 1..steps) {
            val frac = i.toFloat() / steps.toFloat()
            val u = tailT + (eased - tailT) * frac
            val curr = quadPoint(start, ctrl, end, u)
            val dxu = 2f * (1f - u) * (ctrl.x - start.x) + 2f * u * (end.x - ctrl.x)
            val dyu = 2f * (1f - u) * (ctrl.y - start.y) + 2f * u * (end.y - ctrl.y)
            val lenu = hypot(dxu.toDouble(), dyu.toDouble()).toFloat().coerceAtLeast(1f)
            val nx = -dyu / lenu
            val ny = dxu / lenu
            val wingSpan = (12.dp.toPx() + frac * 10.dp.toPx()) * (0.75f + 0.25f * sin(flightT * PI).toFloat())
            val currLeft = Offset(curr.x + nx * wingSpan, curr.y + ny * wingSpan)
            val currRight = Offset(curr.x - nx * wingSpan, curr.y - ny * wingSpan)
            val a = frac.pow(1.45f) * trailFade
            // Outer aurora ribbon
            drawLine(
                color = lerp(secondary, primary, frac).copy(alpha = a * 0.34f),
                start = prev,
                end = curr,
                strokeWidth = (3.5.dp.toPx() + frac * 17.dp.toPx()),
                cap = StrokeCap.Round
            )
            // Mid luminous stream
            drawLine(
                color = lerp(primary, secondary, 1f - frac * 0.55f).copy(alpha = a * 0.78f),
                start = prev,
                end = curr,
                strokeWidth = (1.8.dp.toPx() + frac * 7.5.dp.toPx()),
                cap = StrokeCap.Round
            )
            // Razor-sharp hot plasma core
            drawLine(
                color = lerp(primary, bright, 0.5f + frac * 0.5f).copy(alpha = a * 0.98f),
                start = prev,
                end = curr,
                strokeWidth = (0.9.dp.toPx() + frac * 3.0.dp.toPx()),
                cap = StrokeCap.Round
            )
            // Twin wingtip vortex condensation wisps
            if (i > 1) {
                val va = frac.pow(2.0f) * trailFade * 0.52f
                val vortexColor = (if (isDark) RocketAuroraCyan else primary).copy(alpha = va)
                drawLine(
                    color = vortexColor,
                    start = prevLeft,
                    end = currLeft,
                    strokeWidth = (0.8.dp.toPx() + frac * 1.9.dp.toPx()),
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = vortexColor,
                    start = prevRight,
                    end = currRight,
                    strokeWidth = (0.8.dp.toPx() + frac * 1.9.dp.toPx()),
                    cap = StrokeCap.Round
                )
            }
            prev = curr
            prevLeft = currLeft
            prevRight = currRight
        }
    }

    // 6. Shimmering stardust glints left lingering along the contrail wake
    if (trailFade > 0.02f) {
        for (glint in WAKE_GLINTS) {
            if (eased > glint.curveU) {
                val age = ((eased - glint.curveU) / 0.55f).coerceIn(0f, 1f)
                val ga = sin((1f - age) * PI).toFloat().coerceIn(0f, 1f) * trailFade * 0.94f
                if (ga > 0.02f) {
                    val base = quadPoint(start, ctrl, end, glint.curveU)
                    val dx = 2f * (1f - glint.curveU) * (ctrl.x - start.x) + 2f * glint.curveU * (end.x - ctrl.x)
                    val dy = 2f * (1f - glint.curveU) * (ctrl.y - start.y) + 2f * glint.curveU * (end.y - ctrl.y)
                    val len = hypot(dx.toDouble(), dy.toDouble()).toFloat().coerceAtLeast(1f)
                    val drift = glint.offsetPerpDp.dp.toPx() * (0.4f + age * 0.9f)
                    val gx = base.x + (-dy / len) * drift
                    val gy = base.y + (dx / len) * drift
                    drawFourPointStar(
                        path = starPath,
                        center = Offset(gx, gy),
                        outerRadius = glint.radiusDp.dp.toPx() * (1.35f - age * 0.5f),
                        color = (if (glint.isEmerald) secondary else bright).copy(alpha = ga),
                        innerRatio = 0.25f
                    )
                }
            }
        }
    }

    // 7. THE EXACT SAME real-time 3D ceramic paper airplane soaring & banking along the flight arc!
    if (flightT < 0.99f) {
        val pos = quadPoint(start, ctrl, end, eased)
        val dx = 2f * (1f - eased) * (ctrl.x - start.x) + 2f * eased * (end.x - ctrl.x)
        val dy = 2f * (1f - eased) * (ctrl.y - start.y) + 2f * eased * (end.y - ctrl.y)
        val angleDeg = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat()
        val planeAlpha = if (flightT > 0.72f) {
            (1f - (flightT - 0.72f) / 0.28f).coerceIn(0f, 1f)
        } else 1f
        val perspectiveScale = (1f + 0.22f * sin((flightT * 0.85f).coerceIn(0f, 1f) * PI).toFloat()) *
            (1f - flightT * flightT * 0.50f)
        val flicker = 0.86f + 0.24f * sin(t * 62f)
        val rad = angleDeg * (PI / 180.0)
        val thrusterOffset = Offset(
            pos.x - (cos(rad) * 16.dp.toPx() * perspectiveScale).toFloat(),
            pos.y - (sin(rad) * 16.dp.toPx() * perspectiveScale).toFloat()
        )

        // Soft glowing aura trailing behind the soaring 3D plane
        translate(pos.x, pos.y) {
            drawCircle(
                brush = planeHaloBrush,
                radius = planeHaloR * (1.05f * perspectiveScale + 0.16f * sin(flightT * PI).toFloat()),
                center = Offset.Zero,
                alpha = planeAlpha * 0.82f
            )
        }
        // Pulsing afterburner thruster bloom right behind the keel
        translate(thrusterOffset.x, thrusterOffset.y) {
            drawCircle(
                brush = thrusterBrush,
                radius = thrusterR * flicker * (0.9f + 0.3f * perspectiveScale),
                center = Offset.Zero,
                alpha = planeAlpha * 0.96f
            )
        }
        // Exact same sculpted 3D ceramic paper plane banking dynamically through the climb
        val headingDeg = angleDeg + 90f
        val bankDeg = -14f - 32f * sin(flightT * PI).toFloat()
        val pitchDeg = -34f - 12f * flightT
        drawPaperPlane3D(
            center = pos,
            radiusPx = 30.dp.toPx() * perspectiveScale,
            headingDeg = headingDeg,
            bankDeg = bankDeg,
            pitchDeg = pitchDeg,
            isDark = isDark,
            primary = primary,
            secondary = secondary,
            scratch = planeScratch,
            wingFold = 0.08f * flightT,
            energyGlow = (0.34f + 0.44f * (1f - flightT * 0.4f)).coerceIn(0f, 0.85f),
            alpha = planeAlpha
        )
    }
}

private fun quadPoint(p0: Offset, p1: Offset, p2: Offset, t: Float): Offset {
    val inv = 1f - t
    return Offset(
        x = inv * inv * p0.x + 2f * inv * t * p1.x + t * t * p2.x,
        y = inv * inv * p0.y + 2f * inv * t * p1.y + t * t * p2.y
    )
}
