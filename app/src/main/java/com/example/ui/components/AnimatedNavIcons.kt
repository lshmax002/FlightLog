package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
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

private fun easeOutBack(t: Float, overshoot: Float = 1.65f): Float {
    val c3 = overshoot + 1f
    val x = t - 1f
    return 1f + c3 * x * x * x + overshoot * x * x
}

/**
 * Damped elastic wave returning 0 at rest (t=0 and t=1), pulsing smoothly through the transition.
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
 * - `"history"`: Rewind arc counter-clockwise kick + sweeping clock hands
 * - `"trends"`: Three bars dynamically morphing heights in a staggered elastic wave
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
    size: Dp = 22.dp,
    modifier: Modifier = Modifier
) {
    var wasSelected by remember { mutableStateOf(selected) }
    val progress = remember { Animatable(1f) }
    val bounceScale = remember { Animatable(1f) }

    LaunchedEffect(selected) {
        if (selected && !wasSelected) {
            progress.snapTo(0f)
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 640, easing = LinearEasing)
            )
        }
        wasSelected = selected
    }

    LaunchedEffect(reselectTrigger) {
        if (reselectTrigger > 0) {
            progress.snapTo(0f)
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 640, easing = LinearEasing)
            )
        }
    }

    LaunchedEffect(selected, reselectTrigger) {
        if (selected || reselectTrigger > 0) {
            bounceScale.snapTo(0.86f)
            bounceScale.animateTo(1f, FlightMotion.bouncySpring())
        }
    }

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
            selected = selected,
            tint = tint,
            progressProvider = { progress.value },
            modifier = iconModifier
        )
        "history" -> HistoryAnimatedCanvas(
            selected = selected,
            tint = tint,
            progressProvider = { progress.value },
            modifier = iconModifier
        )
        "trends" -> TrendsAnimatedCanvas(
            selected = selected,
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
    selected: Boolean,
    tint: Color,
    progressProvider: () -> Float,
    modifier: Modifier = Modifier
) {
    val density = androidx.compose.ui.platform.LocalDensity.current
    val strokeW = remember(selected, density) { with(density) { (if (selected) 1.85.dp else 1.6.dp).toPx() } }
    val outerStroke = remember(strokeW) { Stroke(width = strokeW, cap = StrokeCap.Round) }
    val midStroke = remember(strokeW) { Stroke(width = strokeW * 0.92f, cap = StrokeCap.Round) }
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w * 0.5f
        val cy = h * 0.5f
        val center = Offset(cx, cy)
        val t = progressProvider()
        val sweepEased = easeOutCubic(t)
        val outerR = (minOf(w, h) * 0.44f)
        val midR = outerR * 0.62f

        // Concentric elastic breathing pulse on selection
        val pulse = if (t < 1f) sin(t * PI).toFloat() * 0.08f else 0f

        // Outer ring with crisp aviation radar notch opening at upper-right
        val ringSpin = if (t < 1f) 360f * sweepEased else 0f
        rotate(degrees = ringSpin, pivot = center) {
            drawArc(
                color = tint.copy(alpha = if (selected) 0.95f else 0.85f),
                startAngle = -20f,
                sweepAngle = 310f,
                useCenter = false,
                topLeft = Offset(cx - outerR * (1f + pulse), cy - outerR * (1f + pulse)),
                size = Size(outerR * 2f * (1f + pulse), outerR * 2f * (1f + pulse)),
                style = outerStroke
            )
            // Inner radar arc slightly counter-paced
            drawArc(
                color = tint.copy(alpha = if (selected) 0.90f else 0.72f),
                startAngle = 35f,
                sweepAngle = 250f,
                useCenter = false,
                topLeft = Offset(cx - midR * (1f + pulse * 0.6f), cy - midR * (1f + pulse * 0.6f)),
                size = Size(midR * 2f * (1f + pulse * 0.6f), midR * 2f * (1f + pulse * 0.6f)),
                style = midStroke
            )
            // Rotating sweep needle & beacon dot along outer-to-inner radius
            val needleRad = (-48.0) * (PI / 180.0)
            val endX = cx + (outerR * 0.96f) * cos(needleRad).toFloat()
            val endY = cy + (outerR * 0.96f) * sin(needleRad).toFloat()
            drawLine(
                color = tint.copy(alpha = if (selected) 1f else 0.82f),
                start = center,
                end = Offset(endX, endY),
                strokeWidth = strokeW * 0.95f,
                cap = StrokeCap.Round
            )
            if (selected) {
                drawCircle(
                    color = tint,
                    radius = (1.6.dp).toPx() * (1f + pulse * 2.2f),
                    center = Offset(endX, endY)
                )
            }
        }

        // Elastic central core dot
        val coreBounce = if (t < 1f) 1f + sin(t * PI).toFloat() * 0.42f else 1f
        drawCircle(
            color = tint,
            radius = (if (selected) 2.05.dp else 1.7.dp).toPx() * coreBounce,
            center = center
        )
    }
}

@Composable
private fun HistoryAnimatedCanvas(
    selected: Boolean,
    tint: Color,
    progressProvider: () -> Float,
    modifier: Modifier = Modifier
) {
    val density = androidx.compose.ui.platform.LocalDensity.current
    val strokeW = remember(selected, density) { with(density) { (if (selected) 1.85.dp else 1.6.dp).toPx() } }
    val arcStroke = remember(strokeW) { Stroke(width = strokeW, cap = StrokeCap.Round) }
    val arrowStroke = remember(strokeW) { Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round) }
    val arrowPath = remember { Path() }
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w * 0.5f
        val cy = h * 0.5f
        val center = Offset(cx, cy)
        val t = progressProvider()
        val radius = minOf(w, h) * 0.41f

        // Rewind outer arrow spins counter-clockwise 360° smoothly into place with slight overshoot
        val arcAngle = if (t < 1f) 360f * (1f - easeOutBack(t, 1.05f)) else 0f
        rotate(degrees = arcAngle, pivot = center) {
            val startDeg = -138f
            drawArc(
                color = tint,
                startAngle = startDeg,
                sweepAngle = 296f,
                useCenter = false,
                topLeft = Offset(cx - radius, cy - radius),
                size = Size(radius * 2f, radius * 2f),
                style = arcStroke
            )
            // Crisp triangular rewind arrowhead anchored cleanly at the upper-left endpoint
            val endRad = startDeg * (PI / 180.0)
            val tipX = cx + radius * cos(endRad).toFloat()
            val tipY = cy + radius * sin(endRad).toFloat()
            val head = 3.1.dp.toPx()
            arrowPath.rewind()
            arrowPath.moveTo(tipX - head * 0.18f, tipY - head * 1.02f)
            arrowPath.lineTo(tipX - head * 0.08f, tipY + head * 0.08f)
            arrowPath.lineTo(tipX + head * 1.02f, tipY + head * 0.02f)
            drawPath(
                path = arrowPath,
                color = tint,
                style = arrowStroke
            )
        }

        // Sweeping minute hand & gently ticking hour hand
        val minuteSpin = if (t < 1f) 360f * easeOutCubic(t) else 0f
        val hourSpin = if (t < 1f) 30f * easeOutCubic(t) else 0f

        rotate(degrees = minuteSpin, pivot = center) {
            drawLine(
                color = tint,
                start = center,
                end = Offset(cx, cy - radius * 0.56f),
                strokeWidth = strokeW,
                cap = StrokeCap.Round
            )
        }
        rotate(degrees = 132f + hourSpin, pivot = center) {
            drawLine(
                color = tint.copy(alpha = if (selected) 0.95f else 0.80f),
                start = center,
                end = Offset(cx, cy - radius * 0.42f),
                strokeWidth = strokeW * 0.95f,
                cap = StrokeCap.Round
            )
        }
        drawCircle(
            color = tint,
            radius = strokeW * 0.55f,
            center = center
        )
    }
}

@Composable
private fun TrendsAnimatedCanvas(
    selected: Boolean,
    tint: Color,
    progressProvider: () -> Float,
    modifier: Modifier = Modifier
) {
    val fracs = remember { FloatArray(3) }
    val selectedAlphas = remember { floatArrayOf(0.86f, 1.0f, 0.92f) }
    val unselectedAlphas = remember { floatArrayOf(0.75f, 0.92f, 0.82f) }
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val t = progressProvider()

        val barWidth = 3.25.dp.toPx()
        val gap = 2.55.dp.toPx()
        val totalW = barWidth * 3f + gap * 2f
        val startX = (w - totalW) * 0.5f
        val baselineY = h * 0.88f
        val maxBarH = h * 0.76f
        val cornerR = CornerRadius(barWidth * 0.5f, barWidth * 0.5f)

        val baseH0 = if (selected) 0.52f else 0.45f
        val baseH1 = if (selected) 0.88f else 0.76f
        val baseH2 = if (selected) 0.66f else 0.56f

        // Staggered elastic height waves: three bars dynamically rise/dip out of phase and settle cleanly
        val wave0 = dampedElasticWave(t, delay = 0.00f, duration = 0.82f, frequency = 1.65f, amplitude = 0.58f)
        val wave1 = dampedElasticWave(t, delay = 0.08f, duration = 0.86f, frequency = 1.65f, amplitude = -0.74f)
        val wave2 = dampedElasticWave(t, delay = 0.16f, duration = 0.84f, frequency = 1.65f, amplitude = 0.64f)

        fracs[0] = (baseH0 + wave0).coerceIn(0.22f, 1.0f)
        fracs[1] = (baseH1 + wave1).coerceIn(0.22f, 1.0f)
        fracs[2] = (baseH2 + wave2).coerceIn(0.22f, 1.0f)

        val alphas = if (selected) selectedAlphas else unselectedAlphas

        for (i in 0 until 3) {
            val barH = maxBarH * fracs[i]
            val left = startX + i * (barWidth + gap)
            val top = baselineY - barH
            drawRoundRect(
                color = tint.copy(alpha = alphas[i]),
                topLeft = Offset(left, top),
                size = Size(barWidth, barH),
                cornerRadius = cornerR
            )
        }
    }
}
