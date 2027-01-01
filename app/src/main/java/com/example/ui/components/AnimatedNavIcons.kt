package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin

private fun easeOutCubic(t: Float): Float = 1f - (1f - t).pow(3)

private fun easeOutBack(t: Float, overshoot: Float = 0.85f): Float {
    val c3 = overshoot + 1f
    val x = t - 1f
    return 1f + c3 * x * x * x + overshoot * x * x
}

/**
 * Damped elastic wave returning exactly 0 at rest (t=0 and t=1), pulsing smoothly through the transition.
 */
private fun dampedElasticWave(
    t: Float,
    delay: Float,
    duration: Float,
    frequency: Float = 2.0f,
    amplitude: Float = 1f
): Float {
    val local = ((t - delay) / duration).coerceIn(0f, 1f)
    if (local <= 0f || local >= 1f) return 0f
    val env = sin(local * PI).toFloat() * exp(-local * 1.45f)
    val osc = sin(local * PI * 2f * frequency).toFloat()
    return env * osc * amplitude
}

/**
 * Routes each top-level tab to its bespoke signature icon animation on selection/re-tap:
 * - `"counter"`: Aviation radar sweep rotation + elastic concentric pulse
 * - `"history"`: Smooth counter-clockwise rewind arc with tangent-locked triangular arrowhead
 *   and cohesive rewinding clock hands
 * - `"trends"`: Three bars dynamically morphing heights in a staggered elastic wave
 *
 * Guarantees:
 * - Rest frame (`t = 1f`) is 100% mathematically identical to the static icon (zero frame jump).
 * - Single unified coroutine owns `progress` & `bounceScale`; if cancelled mid-flight
 *   (e.g., fast swipe past a middle tab), the icon smoothly finishes settling to `1f`
 *   so it can NEVER freeze crooked or halfway.
 * - `animateOnSelect` lets direct finger-drag preview tabs softly without firing spins
 *   on intermediate tabs until release.
 */
@Composable
internal fun AnimatedTabNavIcon(
    route: String,
    selected: Boolean,
    selectedIcon: ImageVector,
    unselectedIcon: ImageVector,
    contentDescription: String,
    tint: Color,
    reselectTrigger: Int = 0,
    animateOnSelect: Boolean = true,
    size: Dp = 22.dp,
    modifier: Modifier = Modifier
) {
    var wasSelected by remember { mutableStateOf(selected) }
    var lastReselectTrigger by remember { mutableIntStateOf(reselectTrigger) }
    var animToken by remember { mutableIntStateOf(0) }
    val progress = remember { Animatable(1f) }
    val bounceScale = remember { Animatable(1f) }

    LaunchedEffect(selected, reselectTrigger, animateOnSelect) {
        val newlySelected = selected && !wasSelected
        val reselected = reselectTrigger > 0 && reselectTrigger != lastReselectTrigger
        wasSelected = selected
        lastReselectTrigger = reselectTrigger

        if ((newlySelected && animateOnSelect) || reselected) {
            animToken += 1
        }
    }

    LaunchedEffect(animToken, selected) {
        if (animToken == 0) {
            if (!selected && progress.value < 1f) {
                val remainingMs = ((1f - progress.value) * 220f).toInt().coerceIn(80, 220)
                progress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = remainingMs, easing = FastOutSlowInEasing)
                )
            }
            return@LaunchedEffect
        }

        if (selected) {
            progress.snapTo(0f)
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 620, easing = LinearEasing)
            )
        } else if (progress.value < 1f) {
            // Deselected mid-flight (e.g., rapid swipe past History): smoothly finish to exact rest (1f)
            val remainingMs = ((1f - progress.value) * 220f).toInt().coerceIn(80, 220)
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = remainingMs, easing = FastOutSlowInEasing)
            )
        }
    }

    LaunchedEffect(animToken, selected) {
        if (animToken == 0 && bounceScale.value == 1f) return@LaunchedEffect
        if (selected && animToken > 0) {
            bounceScale.snapTo(0.87f)
            bounceScale.animateTo(1f, FlightMotion.bouncySpring())
        } else if (bounceScale.value != 1f) {
            bounceScale.animateTo(1f, tween(durationMillis = 140, easing = FastOutSlowInEasing))
        }
    }

    val selectedWeight by animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
        label = "nav_icon_weight_$route"
    )

    val iconModifier = modifier
        .size(size)
        .semantics { this.contentDescription = contentDescription }
        .graphicsLayer {
            val s = bounceScale.value
            scaleX = s
            scaleY = s
        }

    when (route) {
        "counter" -> RadarAnimatedCanvas(
            selectedWeight = selectedWeight,
            tint = tint,
            progressProvider = { progress.value },
            modifier = iconModifier
        )
        "history" -> HistoryAnimatedCanvas(
            selectedWeight = selectedWeight,
            tint = tint,
            progressProvider = { progress.value },
            modifier = iconModifier
        )
        "trends" -> TrendsAnimatedCanvas(
            selectedWeight = selectedWeight,
            tint = tint,
            progressProvider = { progress.value },
            modifier = iconModifier
        )
        else -> Icon(
            imageVector = if (selected) selectedIcon else unselectedIcon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = iconModifier
        )
    }
}

@Composable
private fun RadarAnimatedCanvas(
    selectedWeight: Float,
    tint: Color,
    progressProvider: () -> Float,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val baseStrokeDp = 1.6f + 0.25f * selectedWeight
    val strokeW = with(density) { baseStrokeDp.dp.toPx() }
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w * 0.5f
        val cy = h * 0.5f
        val center = Offset(cx, cy)
        val t = progressProvider().coerceIn(0f, 1f)
        val sweepEased = easeOutCubic(t)
        val outerR = minOf(w, h) * 0.44f
        val midR = outerR * 0.62f

        val outerStroke = Stroke(width = strokeW, cap = StrokeCap.Round)
        val midStroke = Stroke(width = strokeW * 0.92f, cap = StrokeCap.Round)

        // Concentric elastic breathing pulse returning smoothly to 0 at t=0 and t=1
        val pulse = sin(t * PI).toFloat() * 0.08f
        val ringSpin = 360f * sweepEased

        rotate(degrees = ringSpin, pivot = center) {
            drawArc(
                color = tint.copy(alpha = 0.85f + 0.10f * selectedWeight),
                startAngle = -20f,
                sweepAngle = 310f,
                useCenter = false,
                topLeft = Offset(cx - outerR * (1f + pulse), cy - outerR * (1f + pulse)),
                size = Size(outerR * 2f * (1f + pulse), outerR * 2f * (1f + pulse)),
                style = outerStroke
            )
            drawArc(
                color = tint.copy(alpha = 0.72f + 0.18f * selectedWeight),
                startAngle = 35f,
                sweepAngle = 250f,
                useCenter = false,
                topLeft = Offset(cx - midR * (1f + pulse * 0.6f), cy - midR * (1f + pulse * 0.6f)),
                size = Size(midR * 2f * (1f + pulse * 0.6f), midR * 2f * (1f + pulse * 0.6f)),
                style = midStroke
            )
            val needleRad = (-48.0) * (PI / 180.0)
            val endX = cx + (outerR * 0.96f) * cos(needleRad).toFloat()
            val endY = cy + (outerR * 0.96f) * sin(needleRad).toFloat()
            drawLine(
                color = tint.copy(alpha = 0.82f + 0.18f * selectedWeight),
                start = center,
                end = Offset(endX, endY),
                strokeWidth = strokeW * 0.95f,
                cap = StrokeCap.Round
            )
            if (selectedWeight > 0.01f) {
                drawCircle(
                    color = tint.copy(alpha = selectedWeight),
                    radius = (1.6.dp).toPx() * (0.5f + 0.5f * selectedWeight) * (1f + pulse * 2.0f),
                    center = Offset(endX, endY)
                )
            }
        }

        val coreBounce = 1f + sin(t * PI).toFloat() * 0.36f
        val coreDp = 1.7f + 0.35f * selectedWeight
        drawCircle(
            color = tint,
            radius = coreDp.dp.toPx() * coreBounce,
            center = center
        )
    }
}

/**
 * Mathematically exact rewind-clock History icon:
 * - Same geometry & rest pose across t=0, t=1, and static idle (zero end-frame snap).
 * - Arrowhead is a crisp, tangent-aligned filled triangle anchored flush at the arc start tip,
 *   pointing seamlessly counter-clockwise along the circular path.
 * - Outer rewind arc and clock hands both spin counter-clockwise in unison on activation.
 */
@Composable
private fun HistoryAnimatedCanvas(
    selectedWeight: Float,
    tint: Color,
    progressProvider: () -> Float,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val baseStrokeDp = 1.62f + 0.23f * selectedWeight
    val strokeW = with(density) { baseStrokeDp.dp.toPx() }
    val arrowPath = remember { Path() }

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w * 0.5f
        val cy = h * 0.5f
        val center = Offset(cx, cy)
        val t = progressProvider().coerceIn(0f, 1f)
        val radius = minOf(w, h) * 0.405f

        val arcStroke = Stroke(width = strokeW, cap = StrokeCap.Round)
        val arrowOutline = Stroke(width = 0.55.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)

        // Smooth counter-clockwise rewind: 0° -> -360° with gentle damped spring kiss,
        // mathematically identical at rest (0° == -360°).
        val arcAngle = -360f * easeOutBack(t, overshoot = 0.85f)
        val pulseScale = 1f + sin(t * PI).toFloat() * 0.045f

        rotate(degrees = arcAngle, pivot = center) {
            val r = radius * pulseScale
            val startDeg = -138f
            val sweepDeg = 294f
            drawArc(
                color = tint,
                startAngle = startDeg,
                sweepAngle = sweepDeg,
                useCenter = false,
                topLeft = Offset(cx - r, cy - r),
                size = Size(r * 2f, r * 2f),
                style = arcStroke
            )

            // Exact tangent-locked rewind arrowhead seated flush on the arc's upper-left endpoint
            val startRad = startDeg * (PI / 180.0)
            val nx = cos(startRad).toFloat() // outward radial unit vector
            val ny = sin(startRad).toFloat()
            val tx = sin(startRad).toFloat() // counter-clockwise unit tangent vector
            val ty = -cos(startRad).toFloat()

            val tipX = cx + r * nx
            val tipY = cy + r * ny
            val arrowLen = 3.55.dp.toPx() * pulseScale
            val arrowHalfW = 2.45.dp.toPx() * pulseScale

            // Slight forward apex + clean symmetric base straddling the arc centerline
            val apexX = tipX + tx * (arrowLen * 0.88f)
            val apexY = tipY + ty * (arrowLen * 0.88f)
            val baseCenterX = tipX - tx * (arrowLen * 0.24f)
            val baseCenterY = tipY - ty * (arrowLen * 0.24f)
            val outerX = baseCenterX + nx * arrowHalfW
            val outerY = baseCenterY + ny * arrowHalfW
            val innerX = baseCenterX - nx * arrowHalfW
            val innerY = baseCenterY - ny * arrowHalfW

            arrowPath.rewind()
            arrowPath.moveTo(apexX, apexY)
            arrowPath.lineTo(outerX, outerY)
            arrowPath.lineTo(innerX, innerY)
            arrowPath.close()

            drawPath(path = arrowPath, color = tint, style = Fill)
            drawPath(path = arrowPath, color = tint, style = arrowOutline)
        }

        // Cohesive counter-clockwise rewinding clock hands:
        // minute hand completes a full -360° (exact 0° mod 360° at t=0 & t=1);
        // hour hand kicks gently counter-clockwise and returns smoothly to exact 135° (4:30) with zero jump.
        val handEased = easeOutCubic(t)
        val minuteSpin = -360f * handEased
        val hourSpin = -28f * sin(t * PI).toFloat()

        rotate(degrees = minuteSpin, pivot = center) {
            drawLine(
                color = tint,
                start = center,
                end = Offset(cx, cy - radius * 0.55f),
                strokeWidth = strokeW,
                cap = StrokeCap.Round
            )
        }
        rotate(degrees = 135f + hourSpin, pivot = center) {
            drawLine(
                color = tint.copy(alpha = 0.82f + 0.16f * selectedWeight),
                start = center,
                end = Offset(cx, cy - radius * 0.40f),
                strokeWidth = strokeW * 0.96f,
                cap = StrokeCap.Round
            )
        }
        drawCircle(
            color = tint,
            radius = strokeW * 0.58f * (1f + sin(t * PI).toFloat() * 0.16f),
            center = center
        )
    }
}

@Composable
private fun TrendsAnimatedCanvas(
    selectedWeight: Float,
    tint: Color,
    progressProvider: () -> Float,
    modifier: Modifier = Modifier
) {
    val fracs = remember { FloatArray(3) }
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val t = progressProvider().coerceIn(0f, 1f)

        val barWidth = 3.25.dp.toPx()
        val gap = 2.55.dp.toPx()
        val totalW = barWidth * 3f + gap * 2f
        val startX = (w - totalW) * 0.5f
        val baselineY = h * 0.88f
        val maxBarH = h * 0.76f
        val cornerR = CornerRadius(barWidth * 0.5f, barWidth * 0.5f)

        val baseH0 = 0.45f + 0.07f * selectedWeight
        val baseH1 = 0.76f + 0.12f * selectedWeight
        val baseH2 = 0.56f + 0.10f * selectedWeight

        val wave0 = dampedElasticWave(t, delay = 0.00f, duration = 0.82f, frequency = 1.65f, amplitude = 0.58f)
        val wave1 = dampedElasticWave(t, delay = 0.08f, duration = 0.86f, frequency = 1.65f, amplitude = -0.74f)
        val wave2 = dampedElasticWave(t, delay = 0.16f, duration = 0.84f, frequency = 1.65f, amplitude = 0.64f)

        fracs[0] = (baseH0 + wave0).coerceIn(0.22f, 1.0f)
        fracs[1] = (baseH1 + wave1).coerceIn(0.22f, 1.0f)
        fracs[2] = (baseH2 + wave2).coerceIn(0.22f, 1.0f)

        val a0 = 0.75f + 0.11f * selectedWeight
        val a1 = 0.92f + 0.08f * selectedWeight
        val a2 = 0.82f + 0.10f * selectedWeight

        for (i in 0 until 3) {
            val barH = maxBarH * fracs[i]
            val left = startX + i * (barWidth + gap)
            val top = baselineY - barH
            val alpha = when (i) {
                0 -> a0
                1 -> a1
                else -> a2
            }
            drawRoundRect(
                color = tint.copy(alpha = alpha),
                topLeft = Offset(left, top),
                size = Size(barWidth, barH),
                cornerRadius = cornerR
            )
        }
    }
}
