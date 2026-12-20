package com.example.ui.components

import android.os.SystemClock
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalFlightLogColors
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

private const val TWO_PI = (PI * 2.0).toFloat()
private const val FLIGHT_CYCLE_MS = 7_600
private const val PATH_TILT_RAD = -0.14f
private const val TRAIL_SEGMENTS = 28
private const val TRAIL_SPAN_RAD = 2.65f
private const val GUIDE_DOT_COUNT = 42

@Immutable
private data class AmbientSparkle(
    val xFrac: Float,
    val yFrac: Float,
    val radiusDp: Float,
    val phase: Float,
    val speedMul: Float,
    val isAccent: Boolean
)

@Immutable
private data class AmbientCloud(
    val baseXFrac: Float,
    val yFrac: Float,
    val widthDp: Float,
    val heightDp: Float,
    val driftDp: Float,
    val phase: Float
)

private val AMBIENT_SPARKLES = listOf(
    AmbientSparkle(xFrac = 0.14f, yFrac = 0.24f, radiusDp = 4.2f, phase = 0.2f, speedMul = 2f, isAccent = false),
    AmbientSparkle(xFrac = 0.85f, yFrac = 0.20f, radiusDp = 5.0f, phase = 1.9f, speedMul = 2f, isAccent = true),
    AmbientSparkle(xFrac = 0.26f, yFrac = 0.78f, radiusDp = 3.2f, phase = 3.4f, speedMul = 3f, isAccent = true),
    AmbientSparkle(xFrac = 0.76f, yFrac = 0.80f, radiusDp = 3.8f, phase = 4.8f, speedMul = 2f, isAccent = false),
    AmbientSparkle(xFrac = 0.50f, yFrac = 0.13f, radiusDp = 2.8f, phase = 2.5f, speedMul = 3f, isAccent = false),
    AmbientSparkle(xFrac = 0.91f, yFrac = 0.58f, radiusDp = 2.6f, phase = 0.9f, speedMul = 2f, isAccent = true)
)

private val AMBIENT_CLOUDS = listOf(
    AmbientCloud(baseXFrac = 0.22f, yFrac = 0.34f, widthDp = 34f, heightDp = 10f, driftDp = 7f, phase = 0.0f),
    AmbientCloud(baseXFrac = 0.78f, yFrac = 0.68f, widthDp = 40f, heightDp = 11f, driftDp = 8f, phase = 2.4f),
    AmbientCloud(baseXFrac = 0.56f, yFrac = 0.28f, widthDp = 26f, heightDp = 8f, driftDp = 6f, phase = 4.1f)
)

private class PaperPlanePathCache {
    val leftWing = Path()
    val rightWing = Path()
    val centerCrease = Path()
    val shadow = Path()
    val outline = Path()
    val star = Path()
}

/**
 * Animated origami paper plane gliding along a smooth, tilted looping flight path with a
 * glowing tapered contrail, faint guide track, soft sky clouds, and twinkling sparkles.
 *
 * All [Path] instances and radial [Brush]es are reused across frames to avoid GC churn,
 * and contrast is tuned for both dark starry and bright daytime themes.
 */
@Composable
fun FlyingPaperPlaneIllustration(
    modifier: Modifier = Modifier,
    isActive: Boolean = LocalPageActive.current
) {
    val isDark = LocalFlightLogColors.current.isDark
    val primary = MaterialTheme.colorScheme.primary
    val secondary = LocalFlightLogColors.current.glowSecondary
    val tertiary = MaterialTheme.colorScheme.tertiary
    val primaryContainer = MaterialTheme.colorScheme.primaryContainer
    val lifecycleOwner = LocalLifecycleOwner.current

    val phaseState = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(lifecycleOwner, isActive) {
        if (!isActive) return@LaunchedEffect
        val radPerSec = TWO_PI / (FLIGHT_CYCLE_MS / 1_000f)
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            var lastNanos = SystemClock.elapsedRealtimeNanos()
            while (true) {
                withFrameNanos { nowNanos ->
                    val dt = ((nowNanos - lastNanos) * 1e-9).toFloat().coerceIn(0f, 0.05f)
                    phaseState.floatValue = (phaseState.floatValue + dt * radPerSec) % TWO_PI
                    lastNanos = nowNanos
                }
            }
        }
    }

    val pathCache = remember { PaperPlanePathCache() }

    Spacer(
        modifier = modifier
            .widthIn(max = 268.dp)
            .fillMaxWidth()
            .height(144.dp)
            .drawWithCache {
                val w = size.width
                val h = size.height
                val cx = w * 0.5f
                val cy = h * 0.52f
                val rx = (w * 0.365f).coerceAtLeast(1f)
                val ry = (h * 0.275f).coerceAtLeast(1f)
                val tiltCos = cos(PATH_TILT_RAD)
                val tiltSin = sin(PATH_TILT_RAD)

                fun flightX(t: Float): Float {
                    val lx = rx * sin(t)
                    val ly = ry * sin(2f * t)
                    return cx + lx * tiltCos - ly * tiltSin
                }

                fun flightY(t: Float): Float {
                    val lx = rx * sin(t)
                    val ly = ry * sin(2f * t)
                    return cy + lx * tiltSin + ly * tiltCos
                }

                val auraLeftR = (size.minDimension * 0.64f).coerceAtLeast(1f)
                val auraLeftCenter = Offset(w * 0.38f, h * 0.50f)
                val auraLeftBrush = Brush.radialGradient(
                    colors = listOf(
                        primary.copy(alpha = if (isDark) 0.22f else 0.16f),
                        Color.Transparent
                    ),
                    center = auraLeftCenter,
                    radius = auraLeftR
                )

                val auraRightR = (size.minDimension * 0.52f).coerceAtLeast(1f)
                val auraRightCenter = Offset(w * 0.66f, h * 0.44f)
                val auraRightBrush = Brush.radialGradient(
                    colors = listOf(
                        secondary.copy(alpha = if (isDark) 0.14f else 0.10f),
                        Color.Transparent
                    ),
                    center = auraRightCenter,
                    radius = auraRightR
                )

                val planeGlowR = 30.dp.toPx().coerceAtLeast(1f)
                val planeGlowBrush = Brush.radialGradient(
                    colors = listOf(
                        (if (isDark) Color.White else primary).copy(alpha = if (isDark) 0.24f else 0.18f),
                        primary.copy(alpha = if (isDark) 0.12f else 0.06f),
                        Color.Transparent
                    ),
                    center = Offset.Zero,
                    radius = planeGlowR
                )

                // Precompute static guide dots along the full closed loop
                val guideXs = FloatArray(GUIDE_DOT_COUNT)
                val guideYs = FloatArray(GUIDE_DOT_COUNT)
                for (i in 0 until GUIDE_DOT_COUNT) {
                    val gt = TWO_PI * (i.toFloat() / GUIDE_DOT_COUNT)
                    guideXs[i] = flightX(gt)
                    guideYs[i] = flightY(gt)
                }

                // Plane origami palette adapted for dark/light legibility
                val wingBright = if (isDark) Color.White.copy(alpha = 0.97f) else Color.White
                val wingMid = if (isDark) {
                    lerp(Color.White, primary, 0.30f)
                } else {
                    lerp(Color.White, primary, 0.44f)
                }
                val creaseColor = if (isDark) {
                    lerp(primary, primaryContainer, 0.28f)
                } else {
                    primary.copy(alpha = 0.88f)
                }
                val outlineColor = if (isDark) {
                    Color.White.copy(alpha = 0.45f)
                } else {
                    primary.copy(alpha = 0.72f)
                }
                val shadowColor = if (isDark) {
                    Color.Black.copy(alpha = 0.30f)
                } else {
                    primary.copy(alpha = 0.20f)
                }
                val cloudColor = if (isDark) {
                    Color.White.copy(alpha = 0.065f)
                } else {
                    primary.copy(alpha = 0.085f)
                }
                val guideDotColor = if (isDark) {
                    Color.White.copy(alpha = 0.11f)
                } else {
                    primary.copy(alpha = 0.13f)
                }
                val trailHeadColor = if (isDark) lerp(primary, Color.White, 0.42f) else primary
                val trailTailColor = if (isDark) secondary else lerp(primary, secondary, 0.35f)
                val basePlaneSize = 20.5.dp.toPx()
                val outlineStroke = Stroke(
                    width = (if (isDark) 0.9.dp else 1.2.dp).toPx(),
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                )
                val ribStroke = Stroke(
                    width = 0.9.dp.toPx(),
                    cap = StrokeCap.Round
                )
                val guideDotRadius = 1.2.dp.toPx()
                val shadowOffsetX = 2.5.dp.toPx()
                val shadowOffsetY = 6.5.dp.toPx()

                // Populate normalized reusable origami geometry pointing toward +X
                buildPaperPlaneGeometry(pathCache, basePlaneSize)

                onDrawBehind {
                    val t = phaseState.floatValue

                    // 1. Soft atmospheric glows
                    drawCircle(brush = auraLeftBrush, radius = auraLeftR, center = auraLeftCenter)
                    drawCircle(brush = auraRightBrush, radius = auraRightR, center = auraRightCenter)

                    // 2. Gently drifting translucent sky wisps
                    for (cloud in AMBIENT_CLOUDS) {
                        val driftPx = cloud.driftDp.dp.toPx() * sin(t + cloud.phase)
                        val cw = cloud.widthDp.dp.toPx()
                        val ch = cloud.heightDp.dp.toPx()
                        val cloudCx = w * cloud.baseXFrac + driftPx
                        val cloudCy = h * cloud.yFrac
                        drawLine(
                            color = cloudColor,
                            start = Offset(cloudCx - cw * 0.5f, cloudCy),
                            end = Offset(cloudCx + cw * 0.5f, cloudCy),
                            strokeWidth = ch,
                            cap = StrokeCap.Round
                        )
                        drawCircle(
                            color = cloudColor,
                            radius = ch * 0.62f,
                            center = Offset(cloudCx - cw * 0.14f, cloudCy - ch * 0.34f)
                        )
                    }

                    // 3. Faint dotted looping route reference
                    for (i in 0 until GUIDE_DOT_COUNT) {
                        drawCircle(
                            color = guideDotColor,
                            radius = guideDotRadius,
                            center = Offset(guideXs[i], guideYs[i])
                        )
                    }

                    // 4. Twinkling ambient 4-point stars / light motes
                    for (sparkle in AMBIENT_SPARKLES) {
                        val pulse = 0.5f + 0.5f * sin(t * sparkle.speedMul + sparkle.phase)
                        val alpha = if (isDark) 0.18f + 0.66f * pulse else 0.14f + 0.44f * pulse
                        val r = sparkle.radiusDp.dp.toPx() * (0.68f + 0.42f * pulse)
                        val sx = w * sparkle.xFrac
                        val sy = h * sparkle.yFrac
                        val tint = when {
                            sparkle.isAccent && isDark -> lerp(primary, tertiary, 0.35f)
                            sparkle.isAccent -> secondary
                            isDark -> Color.White
                            else -> primary
                        }
                        drawFourPointStar(
                            path = pathCache.star,
                            cx = sx,
                            cy = sy,
                            radius = r,
                            color = tint.copy(alpha = alpha)
                        )
                    }

                    // 5. Tapered glowing contrail ribbon + spaced vapor beads
                    var prevX = flightX(t - 0.08f)
                    var prevY = flightY(t - 0.08f)
                    for (i in 1..TRAIL_SEGMENTS) {
                        val frac = i.toFloat() / TRAIL_SEGMENTS
                        val sampleT = t - 0.08f - TRAIL_SPAN_RAD * frac
                        val curX = flightX(sampleT)
                        val curY = flightY(sampleT)
                        val fade = (1f - frac) * (1f - frac)
                        val segColor = lerp(trailHeadColor, trailTailColor, frac)

                        // Soft outer vapor bloom
                        drawLine(
                            color = segColor.copy(alpha = fade * (if (isDark) 0.24f else 0.16f)),
                            start = Offset(prevX, prevY),
                            end = Offset(curX, curY),
                            strokeWidth = (1.2f + 4.4f * fade).dp.toPx(),
                            cap = StrokeCap.Round
                        )

                        // Crisp dashed inner stream
                        if (i % 2 == 1) {
                            drawLine(
                                color = segColor.copy(alpha = fade * (if (isDark) 0.78f else 0.62f)),
                                start = Offset(prevX, prevY),
                                end = Offset(curX, curY),
                                strokeWidth = (0.7f + 2.0f * fade).dp.toPx(),
                                cap = StrokeCap.Round
                            )
                        }

                        prevX = curX
                        prevY = curY
                    }

                    // 6. Current plane position, heading tangent, and gentle banking/depth
                    val px = flightX(t)
                    val py = flightY(t)
                    val dlx = rx * cos(t)
                    val dly = 2f * ry * cos(2f * t)
                    val dx = dlx * tiltCos - dly * tiltSin
                    val dy = dlx * tiltSin + dly * tiltCos
                    val speed = hypot(dx.toDouble(), dy.toDouble()).toFloat().coerceAtLeast(0.001f)
                    val headingRad = atan2(dy, dx)
                    val headingDeg = headingRad * (180f / PI.toFloat())

                    // Subtle depth perception and wing banking on tighter apex curves
                    val depth = cos(t) // [-1, 1]
                    val planeScale = 0.92f + 0.11f * depth
                    val turnRatio = abs(sin(t)) // tighter turn at outer loops
                    val wingRollScaleY = 1f - 0.16f * turnRatio

                    // Shift sunlight smoothly between the two wings based on orientation
                    val sunFactor = (0.5f + 0.5f * sin(headingRad)).coerceIn(0f, 1f)
                    val leftWingColor = lerp(wingBright, wingMid, sunFactor * 0.85f)
                    val rightWingColor = lerp(wingMid, wingBright, sunFactor * 0.85f)

                    // 7. Soft luminous halo following the plane
                    withTransform({
                        translate(left = px, top = py)
                    }) {
                        drawCircle(
                            brush = planeGlowBrush,
                            radius = planeGlowR * planeScale,
                            center = Offset.Zero
                        )
                    }

                    // 8. Soft floating drop shadow offset below plane
                    val altitudeLift = 0.85f + 0.35f * depth
                    withTransform({
                        translate(
                            left = px + shadowOffsetX * altitudeLift,
                            top = py + shadowOffsetY * altitudeLift
                        )
                        rotate(degrees = headingDeg, pivot = Offset.Zero)
                        scale(
                            scaleX = planeScale * 0.92f,
                            scaleY = planeScale * wingRollScaleY * 0.92f,
                            pivot = Offset.Zero
                        )
                    }) {
                        drawPath(path = pathCache.shadow, color = shadowColor)
                    }

                    // 9. Multi-facet 3D origami paper plane
                    withTransform({
                        translate(left = px, top = py)
                        rotate(degrees = headingDeg, pivot = Offset.Zero)
                        scale(
                            scaleX = planeScale,
                            scaleY = planeScale * wingRollScaleY,
                            pivot = Offset.Zero
                        )
                    }) {
                        // Left & right folded wings
                        drawPath(path = pathCache.leftWing, color = leftWingColor)
                        drawPath(path = pathCache.rightWing, color = rightWingColor)
                        // Recessed center keel crease for crisp origami depth
                        drawPath(path = pathCache.centerCrease, color = creaseColor)
                        // Delicate center spine highlight
                        drawLine(
                            color = Color.White.copy(alpha = if (isDark) 0.72f else 0.88f),
                            start = Offset(basePlaneSize * 1.12f, 0f),
                            end = Offset(-basePlaneSize * 0.82f, 0f),
                            strokeWidth = ribStroke.width,
                            cap = StrokeCap.Round
                        )
                        // Crisp perimeter edge so plane remains sharp against bright cards
                        drawPath(
                            path = pathCache.outline,
                            color = outlineColor,
                            style = outlineStroke
                        )
                    }

                    // Subtle sparkling speed glints near the wingtip on fast center crossover
                    val speedBoost = ((speed / (rx * 1.4f)) - 0.85f).coerceIn(0f, 1f)
                    if (speedBoost > 0.05f) {
                        val nx = -dy / speed
                        val ny = dx / speed
                        val bx = px - (dx / speed) * 18.dp.toPx() + nx * 10.dp.toPx()
                        val by = py - (dy / speed) * 18.dp.toPx() + ny * 10.dp.toPx()
                        drawCircle(
                            color = (if (isDark) Color.White else primary).copy(alpha = 0.55f * speedBoost),
                            radius = (1.6f * speedBoost).dp.toPx(),
                            center = Offset(bx, by)
                        )
                    }
                }
            }
    )
}

private fun buildPaperPlaneGeometry(cache: PaperPlanePathCache, r: Float) {
    val noseX = r * 1.16f
    val noseY = 0f
    val wingTipX = -r * 0.84f
    val wingTipY = r * 0.82f
    val innerX = -r * 0.44f
    val innerY = r * 0.17f
    val tailX = -r * 0.90f

    cache.leftWing.apply {
        reset()
        moveTo(noseX, noseY)
        lineTo(wingTipX, -wingTipY)
        lineTo(innerX, -innerY)
        close()
    }
    cache.rightWing.apply {
        reset()
        moveTo(noseX, noseY)
        lineTo(innerX, innerY)
        lineTo(wingTipX, wingTipY)
        close()
    }
    cache.centerCrease.apply {
        reset()
        moveTo(noseX, noseY)
        lineTo(innerX, -innerY)
        lineTo(tailX, 0f)
        lineTo(innerX, innerY)
        close()
    }
    cache.shadow.apply {
        reset()
        moveTo(noseX, noseY)
        lineTo(wingTipX, -wingTipY)
        lineTo(innerX, -innerY)
        lineTo(tailX, 0f)
        lineTo(innerX, innerY)
        lineTo(wingTipX, wingTipY)
        close()
    }
    cache.outline.apply {
        reset()
        moveTo(noseX, noseY)
        lineTo(wingTipX, -wingTipY)
        lineTo(innerX, -innerY)
        lineTo(tailX, 0f)
        lineTo(innerX, innerY)
        lineTo(wingTipX, wingTipY)
        close()
    }
}

private fun DrawScope.drawFourPointStar(
    path: Path,
    cx: Float,
    cy: Float,
    radius: Float,
    color: Color
) {
    val inner = radius * 0.28f
    path.reset()
    path.moveTo(cx, cy - radius)
    path.quadraticTo(cx + inner * 0.25f, cy - inner * 0.25f, cx + radius, cy)
    path.quadraticTo(cx + inner * 0.25f, cy + inner * 0.25f, cx, cy + radius)
    path.quadraticTo(cx - inner * 0.25f, cy + inner * 0.25f, cx - radius, cy)
    path.quadraticTo(cx - inner * 0.25f, cy - inner * 0.25f, cx, cy - radius)
    path.close()
    drawPath(path = path, color = color)
}
