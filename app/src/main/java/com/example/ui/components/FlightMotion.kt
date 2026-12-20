package com.example.ui.components

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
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
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.AviationBlueDark
import com.example.ui.theme.AviationBlueLight
import com.example.ui.theme.CalmEmerald
import com.example.ui.theme.CalmEmeraldLight
import com.example.ui.theme.LocalFlightLogColors
import com.example.ui.theme.SoftRose
import com.example.ui.theme.SoftRoseLight
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Shared motion tokens tuned for high-refresh-rate (60/120/144Hz) displays.
 */
object FlightMotion {
    val EmphasizedDecelerate = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1.0f)
    val EmphasizedAccelerate = CubicBezierEasing(0.3f, 0.0f, 0.8f, 0.15f)
    val StandardEasing = CubicBezierEasing(0.2f, 0.0f, 0.0f, 1.0f)

    fun <T> bouncySpring() = spring<T>(
        dampingRatio = 0.56f,
        stiffness = Spring.StiffnessMedium
    )

    fun <T> snappySpring() = spring<T>(
        dampingRatio = 0.76f,
        stiffness = Spring.StiffnessMedium
    )

    fun <T> gentleSpring() = spring<T>(
        dampingRatio = 0.84f,
        stiffness = Spring.StiffnessMediumLow
    )
}

/**
 * Smooth GPU-only press compression driven by [MutableInteractionSource] without recomposing content.
 */
fun Modifier.pressScale(
    interactionSource: MutableInteractionSource,
    pressedScale: Float = 0.96f
): Modifier = composed {
    val isPressed by interactionSource.collectIsPressedAsState()
    val scaleState = animateFloatAsState(
        targetValue = if (isPressed) pressedScale else 1f,
        animationSpec = FlightMotion.snappySpring(),
        label = "press_scale"
    )
    this.graphicsLayer {
        val s = scaleState.value
        scaleX = s
        scaleY = s
    }
}

/**
 * Version-safe, zero-permission tactile feedback helpers compatible with Android 7 through future releases.
 */
fun View.performTapHaptic() {
    performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
}

fun View.performTickHaptic() {
    performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
}

fun View.performConfirmHaptic() {
    val code = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        HapticFeedbackConstants.CONFIRM
    } else {
        HapticFeedbackConstants.KEYBOARD_TAP
    }
    performHapticFeedback(code)
}

fun View.performRejectHaptic() {
    val code = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        HapticFeedbackConstants.REJECT
    } else {
        HapticFeedbackConstants.LONG_PRESS
    }
    performHapticFeedback(code)
}

/**
 * Material 3 [IconButton] preserving the 48.dp touch target and ripple while adding crisp
 * GPU-only press compression and subtle haptic feedback on every tap.
 */
@Composable
fun TactileIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    pressedScale: Float = 0.86f,
    hapticTick: Boolean = false,
    content: @Composable () -> Unit
) {
    val view = LocalView.current
    val interactionSource = remember { MutableInteractionSource() }
    IconButton(
        onClick = {
            if (hapticTick) view.performTickHaptic() else view.performTapHaptic()
            onClick()
        },
        modifier = modifier.pressScale(interactionSource, pressedScale = pressedScale),
        enabled = enabled,
        interactionSource = interactionSource,
        content = content
    )
}

/**
 * Subtle one-shot staggered entrance (rise + fade + micro-scale) executed purely in graphicsLayer.
 */
fun Modifier.staggeredEntrance(
    index: Int,
    stepDelayMs: Int = 38,
    durationMs: Int = 360,
    offsetY: Dp = 14.dp
): Modifier = composed {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        val wait = (index.coerceIn(0, 10) * stepDelayMs).toLong()
        if (wait > 0L) delay(wait)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = durationMs, easing = FlightMotion.EmphasizedDecelerate)
        )
    }
    this.graphicsLayer {
        val p = progress.value
        alpha = p
        translationY = (1f - p) * offsetY.toPx()
        val s = 0.975f + 0.025f * p
        scaleX = s
        scaleY = s
    }
}

private val STAR_BURST_TRIG = FloatArray(16).also { arr ->
    for (i in 0 until 8) {
        val rad = (i * 45.0 - 90.0) * (PI / 180.0)
        arr[i * 2] = cos(rad).toFloat()
        arr[i * 2 + 1] = sin(rad).toFloat()
    }
}

/**
 * Expressive favorite star toggle with spring overshoot bounce, gentle spin, and a golden
 * radial starburst ring + 8 micro-sparks when toggling ON. Zero idle animations or allocations.
 */
@Composable
fun AnimatedFavoriteStarButton(
    isFavorite: Boolean,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    iconSize: Dp = 21.dp,
    inactiveTint: Color = LocalFlightLogColors.current.mutedText.copy(alpha = 0.72f)
) {
    val activeTint = MaterialTheme.colorScheme.tertiary
    val brightTint = MaterialTheme.colorScheme.onTertiaryContainer
    val tint by animateColorAsState(
        targetValue = if (isFavorite) activeTint else inactiveTint,
        animationSpec = tween(220, easing = FlightMotion.StandardEasing),
        label = "fav_star_tint"
    )

    val view = LocalView.current
    val interactionSource = remember { MutableInteractionSource() }
    var prevFavorite by remember { mutableStateOf(isFavorite) }
    val scaleAnim = remember { Animatable(1f) }
    val rotAnim = remember { Animatable(0f) }
    val burstAnim = remember { Animatable(1f) }
    var showBurst by remember { mutableStateOf(false) }

    LaunchedEffect(isFavorite) {
        if (isFavorite != prevFavorite) {
            prevFavorite = isFavorite
            if (isFavorite) {
                showBurst = true
                burstAnim.snapTo(0f)
                scaleAnim.snapTo(0.72f)
                rotAnim.snapTo(-22f)
                launch {
                    rotAnim.animateTo(
                        targetValue = 0f,
                        animationSpec = spring(dampingRatio = 0.48f, stiffness = Spring.StiffnessMediumLow)
                    )
                }
                scaleAnim.animateTo(
                    targetValue = 1f,
                    animationSpec = spring(dampingRatio = 0.36f, stiffness = Spring.StiffnessMedium)
                )
            } else {
                showBurst = false
                burstAnim.snapTo(1f)
                scaleAnim.snapTo(0.84f)
                rotAnim.snapTo(12f)
                launch {
                    rotAnim.animateTo(
                        targetValue = 0f,
                        animationSpec = spring(dampingRatio = 0.48f, stiffness = Spring.StiffnessMediumLow)
                    )
                }
                scaleAnim.animateTo(
                    targetValue = 1f,
                    animationSpec = FlightMotion.snappySpring()
                )
            }
        }
    }
    LaunchedEffect(showBurst) {
        if (showBurst) {
            burstAnim.animateTo(1f, tween(durationMillis = 440, easing = LinearEasing))
            showBurst = false
        }
    }

    IconButton(
        onClick = {
            view.performTickHaptic()
            onClick()
        },
        enabled = enabled,
        interactionSource = interactionSource,
        modifier = modifier.pressScale(interactionSource, pressedScale = 0.86f)
    ) {
        Box(
            modifier = Modifier.size(40.dp),
            contentAlignment = Alignment.Center
        ) {
            if (showBurst) {
                Canvas(modifier = Modifier.size(40.dp)) {
                    val t = burstAnim.value
                    if (t > 0.005f && t < 0.995f) {
                        val center = Offset(size.width / 2f, size.height / 2f)
                        val maxR = size.minDimension * 0.48f
                        val ringT = (t / 0.58f).coerceIn(0f, 1f)
                        if (ringT < 1f) {
                            val eased = 1f - (1f - ringT).pow(2)
                            drawCircle(
                                color = activeTint.copy(alpha = (1f - ringT).pow(1.4f) * 0.68f),
                                radius = 6.dp.toPx() + (maxR * 0.72f) * eased,
                                center = center,
                                style = Stroke(width = (2.2f * (1f - ringT * 0.65f)).dp.toPx())
                            )
                        }
                        val sparkEased = 1f - (1f - t).pow(2.3f)
                        val sparkAlpha = (1f - t).pow(1.35f) * 0.95f
                        for (i in 0 until 8) {
                            val isMajor = i % 2 == 0
                            val dist = (if (isMajor) maxR else maxR * 0.76f) * sparkEased
                            val px = center.x + STAR_BURST_TRIG[i * 2] * dist
                            val py = center.y + STAR_BURST_TRIG[i * 2 + 1] * dist
                            val r = (if (isMajor) 2.2f else 1.5f).dp.toPx() * (1f - t * 0.55f)
                            drawCircle(
                                color = (if (isMajor) activeTint else brightTint).copy(alpha = sparkAlpha),
                                radius = r,
                                center = Offset(px, py)
                            )
                        }
                    }
                }
            }
            Icon(
                imageVector = if (isFavorite) AppIcons.Star else AppIcons.StarOutline,
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier
                    .size(iconSize)
                    .graphicsLayer {
                        val s = scaleAnim.value
                        scaleX = s
                        scaleY = s
                        rotationZ = rotAnim.value
                    }
            )
        }
    }
}

/**
 * Draw-phase gradient capsule progress bar with spring fill, glowing tip bead,
 * and zero per-frame layout passes.
 */
@Composable
fun AvionicsProgressBar(
    progress: Float,
    accentColor: Color,
    modifier: Modifier = Modifier,
    height: Dp = 8.dp,
    trackColor: Color = MaterialTheme.colorScheme.surfaceVariant,
    animateFromZero: Boolean = false,
    delayMs: Int = 0,
    showTipDot: Boolean = true
) {
    val clamped = progress.coerceIn(0f, 1f)
    val animatedColor by animateColorAsState(
        targetValue = accentColor,
        animationSpec = tween(260, easing = FlightMotion.StandardEasing),
        label = "bar_accent"
    )
    val tipDotAlphaState = animateFloatAsState(
        targetValue = if (showTipDot) 1f else 0f,
        animationSpec = tween(220, easing = FlightMotion.StandardEasing),
        label = "bar_tip_alpha"
    )
    val fillAnim = remember { Animatable(if (animateFromZero) 0f else clamped) }
    LaunchedEffect(clamped, delayMs) {
        if (animateFromZero && delayMs > 0 && fillAnim.value == 0f) {
            delay(delayMs.toLong())
        }
        fillAnim.animateTo(
            targetValue = clamped,
            animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow)
        )
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .drawWithCache {
                val r = size.height / 2f
                val corner = CornerRadius(r, r)
                val tipHaloR = (size.height * 1.15f).coerceAtLeast(1f)
                val bright = lerp(animatedColor, Color.White, 0.45f)
                val fillBrush = Brush.horizontalGradient(
                    colors = listOf(animatedColor.copy(alpha = 0.52f), animatedColor, bright)
                )
                val tipGlowBrush = Brush.radialGradient(
                    colors = listOf(animatedColor.copy(alpha = 0.55f), Color.Transparent),
                    center = Offset.Zero,
                    radius = tipHaloR
                )
                onDrawBehind {
                    drawRoundRect(
                        color = trackColor,
                        size = size,
                        cornerRadius = corner
                    )
                    val frac = fillAnim.value.coerceIn(0f, 1f)
                    if (frac > 0.008f) {
                        val fillW = (size.width * frac).coerceAtLeast(size.height)
                        drawRoundRect(
                            brush = fillBrush,
                            size = Size(fillW, size.height),
                            cornerRadius = corner
                        )
                        val tipAlpha = tipDotAlphaState.value
                        if (tipAlpha > 0.01f) {
                            val tipX = (fillW - r).coerceIn(r, size.width - r)
                            drawContext.transform.translate(tipX, r)
                            drawCircle(
                                brush = tipGlowBrush,
                                radius = tipHaloR,
                                center = Offset.Zero,
                                alpha = tipAlpha
                            )
                            drawCircle(
                                color = bright.copy(alpha = 0.92f * tipAlpha),
                                radius = r * 0.52f,
                                center = Offset.Zero
                            )
                            drawContext.transform.translate(-tipX, -r)
                        }
                    }
                }
            }
    )
}

/**
 * Aviation radar sweep spinner rendered purely in draw phase (0 idle recompositions).
 */
@Composable
fun RadarLoadingIndicator(
    modifier: Modifier = Modifier,
    size: Dp = 56.dp
) {
    val primary = MaterialTheme.colorScheme.primary
    val secondary = LocalFlightLogColors.current.glowSecondary
    val track = LocalFlightLogColors.current.hairlineBorder
    val infinite = rememberInfiniteTransition(label = "radar_loader")
    val angleState = infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(1_350, easing = LinearEasing), RepeatMode.Restart),
        label = "radar_angle"
    )
    val pulseState = infinite.animateFloat(
        initialValue = 0.55f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(850, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "radar_pulse"
    )

    Box(
        modifier = modifier
            .size(size)
            .drawWithCache {
                val center = Offset(this.size.width / 2f, this.size.height / 2f)
                val outerR = this.size.minDimension / 2f - 2.dp.toPx()
                val innerR = outerR * 0.58f
                val outerStroke = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round)
                val thinStroke = Stroke(width = 1.dp.toPx())
                val sweepBrush = Brush.sweepGradient(
                    0.0f to Color.Transparent,
                    0.48f to Color.Transparent,
                    0.82f to primary.copy(alpha = 0.55f),
                    1.0f to secondary
                )
                val wedgeBrush = Brush.sweepGradient(
                    0.0f to Color.Transparent,
                    0.68f to Color.Transparent,
                    1.0f to primary.copy(alpha = 0.22f)
                )
                onDrawBehind {
                    val angle = angleState.value
                    val pulse = pulseState.value
                    drawCircle(color = track.copy(alpha = 0.55f), radius = outerR, center = center, style = thinStroke)
                    drawCircle(color = track.copy(alpha = 0.35f), radius = innerR, center = center, style = thinStroke)
                    rotate(angle, pivot = center) {
                        drawCircle(brush = wedgeBrush, radius = outerR, center = center)
                        drawCircle(brush = sweepBrush, radius = outerR, center = center, style = outerStroke)
                        drawCircle(
                            color = secondary,
                            radius = 2.8.dp.toPx(),
                            center = Offset(center.x + outerR, center.y)
                        )
                    }
                    drawCircle(
                        color = primary.copy(alpha = 0.22f * pulse),
                        radius = 6.dp.toPx() * pulse,
                        center = center
                    )
                    drawCircle(
                        color = primary,
                        radius = 2.6.dp.toPx(),
                        center = center
                    )
                }
            }
    )
}

/**
 * Draws a crisp 4-point diamond sparkle reusing [path] to avoid per-frame allocations.
 */
fun DrawScope.drawFourPointStar(
    path: Path,
    center: Offset,
    outerRadius: Float,
    color: Color,
    innerRatio: Float = 0.28f
) {
    val inner = outerRadius * innerRatio
    path.rewind()
    path.moveTo(center.x, center.y - outerRadius)
    path.lineTo(center.x + inner, center.y - inner)
    path.lineTo(center.x + outerRadius, center.y)
    path.lineTo(center.x + inner, center.y + inner)
    path.lineTo(center.x, center.y + outerRadius)
    path.lineTo(center.x - inner, center.y + inner)
    path.lineTo(center.x - outerRadius, center.y)
    path.lineTo(center.x - inner, center.y - inner)
    path.close()
    drawPath(path, color = color)
}

/**
 * Progress threshold zone for the weekly reference goal.
 */
enum class WeeklyGoalZone {
    UNDER,
    REACHED,
    OVER
}

fun resolveWeeklyGoalZone(weekCount: Int, weeklyGoal: Int): WeeklyGoalZone = when {
    weeklyGoal > 0 && weekCount > weeklyGoal -> WeeklyGoalZone.OVER
    weeklyGoal > 0 && weekCount == weeklyGoal -> WeeklyGoalZone.REACHED
    else -> WeeklyGoalZone.UNDER
}

/**
 * Returns green before reaching [weeklyGoal], blue on exact reach, and red when exceeded.
 */
@Composable
fun weeklyGoalProgressColor(weekCount: Int, weeklyGoal: Int): Color {
    val isDark = LocalFlightLogColors.current.isDark
    return when (resolveWeeklyGoalZone(weekCount, weeklyGoal)) {
        WeeklyGoalZone.UNDER -> if (isDark) CalmEmerald else CalmEmeraldLight
        WeeklyGoalZone.REACHED -> if (isDark) AviationBlueDark else AviationBlueLight
        WeeklyGoalZone.OVER -> if (isDark) SoftRose else SoftRoseLight
    }
}
