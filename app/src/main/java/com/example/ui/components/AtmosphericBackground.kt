package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

private data class SkyStarSeed(
    val xFrac: Float,
    val yFrac: Float,
    val radiusDp: Float,
    val baseAlpha: Float,
    val twinkleSpeed: Float,
    val twinklePhase: Float,
    val twinkleDepth: Float,
    val color: Color,
    val isDiamond: Boolean,
    val hasHalo: Boolean
)

private data class SkyMeteorSeed(
    val startXFrac: Float,
    val startYFrac: Float,
    val dxFrac: Float,
    val dyFrac: Float,
    val periodSec: Float,
    val phaseOffsetSec: Float,
    val durationSec: Float,
    val trailFrac: Float,
    val tint: Color
)

private data class SkyCloudSeed(
    val baseXFrac: Float,
    val yFrac: Float,
    val widthFrac: Float,
    val heightDp: Float,
    val speedFracPerSec: Float,
    val alpha: Float,
    val shadeAlpha: Float,
    val puffs: Int
)

private data class SkySunbeamSeed(
    val angleOffsetRad: Float,
    val halfWidthRad: Float,
    val lengthFrac: Float,
    val pulseSpeed: Float,
    val pulsePhase: Float,
    val baseAlpha: Float,
    val layer: Int
)

// Deep midnight palette
private val NightSkyTop = Color(0xFF010206)
private val NightSkyUpper = Color(0xFF03050C)
private val NightSkyMid = Color(0xFF050914)
private val NightSkyBottom = Color(0xFF02040A)
private val NightNebulaBlue = Color(0xFF1D4ED8)
private val NightNebulaIndigo = Color(0xFF4338CA)
private val NightNebulaCyan = Color(0xFF0E7490)

// Star tints (white, ice-blue, cyan, warm champagne)
private val StarWhite = Color(0xFFF8FAFC)
private val StarIce = Color(0xFFDBEAFE)
private val StarCyan = Color(0xFFCFFAFE)
private val StarChampagne = Color(0xFFFEF3C7)

// Morning sky-blue palette
private val DaySkyTop = Color(0xFF49A8F6)
private val DaySkyUpper = Color(0xFF7BC8FA)
private val DaySkyMid = Color(0xFFB7E1FF)
private val DaySkyBottom = Color(0xFFE7F5FF)

// Sun & cloud tones
private val SunCore = Color(0xFFFFFEF4)
private val SunInner = Color(0xFFFFF4B8)
private val SunMid = Color(0xFFFFE082)
private val SunOuter = Color(0xFFFFD166)
private val CloudTop = Color(0xFFFFFFFF)
private val CloudMid = Color(0xFFF3F9FF)
private val CloudShadow = Color(0xFFC4DFF6)

private val StarField: List<SkyStarSeed> = buildList {
    val palette = arrayOf(StarWhite, StarWhite, StarIce, StarIce, StarCyan, StarChampagne)
    var seed = 0x5F3759DFL
    fun nextFloat(): Float {
        seed = (seed * 6364136223846793005L + 1442695040888963407L)
        val bits = ((seed ushr 33) and 0x7FFFFFFFL).toInt()
        return bits / 2147483647f
    }

    // 58 deterministic stars across 3 visual depth layers
    for (i in 0 until 58) {
        val layer = when {
            i < 34 -> 0 // faint distant dust
            i < 50 -> 1 // mid-field stars
            else -> 2   // 8 hero four-point diamond stars
        }
        val x = 0.03f + nextFloat() * 0.94f
        // Slightly denser toward the upper 75% of the sky
        val rawY = nextFloat()
        val y = 0.02f + (rawY * 0.78f + rawY * rawY * 0.16f)
        val radiusDp = when (layer) {
            0 -> 0.7f + nextFloat() * 0.55f
            1 -> 1.15f + nextFloat() * 0.65f
            else -> 2.1f + nextFloat() * 1.15f
        }
        val baseAlpha = when (layer) {
            0 -> 0.24f + nextFloat() * 0.26f
            1 -> 0.45f + nextFloat() * 0.30f
            else -> 0.72f + nextFloat() * 0.24f
        }
        val speed = when (layer) {
            0 -> 0.45f + nextFloat() * 0.55f
            1 -> 0.65f + nextFloat() * 0.65f
            else -> 0.85f + nextFloat() * 0.65f
        }
        add(
            SkyStarSeed(
                xFrac = x,
                yFrac = y,
                radiusDp = radiusDp,
                baseAlpha = baseAlpha,
                twinkleSpeed = speed,
                twinklePhase = nextFloat() * (2f * PI.toFloat()),
                twinkleDepth = if (layer == 2) 0.44f else 0.36f + nextFloat() * 0.24f,
                color = palette[(nextFloat() * palette.size).toInt().coerceIn(0, palette.lastIndex)],
                isDiamond = layer == 2,
                hasHalo = layer >= 1 && (layer == 2 || i % 3 == 0)
            )
        )
    }
}

private val SkyMeteorSeeds: List<SkyMeteorSeed> = listOf(
    SkyMeteorSeed(
        startXFrac = 0.08f,
        startYFrac = 0.04f,
        dxFrac = 0.64f,
        dyFrac = 0.32f,
        periodSec = 8.8f,
        phaseOffsetSec = 1.2f,
        durationSec = 1.20f,
        trailFrac = 0.36f,
        tint = Color(0xFFE0F2FE)
    ),
    SkyMeteorSeed(
        startXFrac = 0.42f,
        startYFrac = 0.02f,
        dxFrac = 0.52f,
        dyFrac = 0.28f,
        periodSec = 12.4f,
        phaseOffsetSec = 5.1f,
        durationSec = 1.10f,
        trailFrac = 0.30f,
        tint = Color(0xFFF8FAFC)
    ),
    SkyMeteorSeed(
        startXFrac = 0.18f,
        startYFrac = 0.28f,
        dxFrac = 0.60f,
        dyFrac = 0.30f,
        periodSec = 15.6f,
        phaseOffsetSec = 9.8f,
        durationSec = 1.35f,
        trailFrac = 0.32f,
        tint = Color(0xFFBAE6FD)
    ),
    SkyMeteorSeed(
        startXFrac = 0.62f,
        startYFrac = 0.12f,
        dxFrac = 0.55f,
        dyFrac = 0.27f,
        periodSec = 18.2f,
        phaseOffsetSec = 14.3f,
        durationSec = 1.15f,
        trailFrac = 0.28f,
        tint = Color(0xFFFEF3C7)
    ),
    SkyMeteorSeed(
        startXFrac = 0.02f,
        startYFrac = 0.14f,
        dxFrac = 0.68f,
        dyFrac = 0.34f,
        periodSec = 22.0f,
        phaseOffsetSec = 4.6f,
        durationSec = 1.40f,
        trailFrac = 0.38f,
        tint = Color(0xFFE0F2FE)
    )
)

private val SkyCloudSeeds: List<SkyCloudSeed> = listOf(
    // Far slow translucent clouds
    SkyCloudSeed(0.12f, 0.16f, 0.52f, 52f, 0.0052f, 0.52f, 0.28f, 4),
    SkyCloudSeed(0.68f, 0.28f, 0.60f, 58f, 0.0044f, 0.44f, 0.24f, 5),
    SkyCloudSeed(0.32f, 0.62f, 0.58f, 54f, 0.0038f, 0.34f, 0.20f, 4),
    // Nearer slightly faster fluffy clouds
    SkyCloudSeed(0.46f, 0.21f, 0.48f, 56f, 0.0092f, 0.72f, 0.38f, 5),
    SkyCloudSeed(0.05f, 0.43f, 0.54f, 60f, 0.0078f, 0.58f, 0.32f, 5),
    SkyCloudSeed(0.76f, 0.79f, 0.64f, 64f, 0.0068f, 0.48f, 0.28f, 5)
)

private val SkySunbeamSeeds: List<SkySunbeamSeed> = listOf(
    // Slow sweeping layer 0 (wide volumetric rays radiating down-left from upper-right sun)
    SkySunbeamSeed(angleOffsetRad = 2.02f, halfWidthRad = 0.095f, lengthFrac = 1.05f, pulseSpeed = 0.52f, pulsePhase = 0.0f, baseAlpha = 0.13f, layer = 0),
    SkySunbeamSeed(angleOffsetRad = 2.34f, halfWidthRad = 0.080f, lengthFrac = 1.18f, pulseSpeed = 0.41f, pulsePhase = 1.4f, baseAlpha = 0.15f, layer = 0),
    SkySunbeamSeed(angleOffsetRad = 2.68f, halfWidthRad = 0.105f, lengthFrac = 1.10f, pulseSpeed = 0.48f, pulsePhase = 2.7f, baseAlpha = 0.12f, layer = 0),
    SkySunbeamSeed(angleOffsetRad = 3.00f, halfWidthRad = 0.085f, lengthFrac = 0.96f, pulseSpeed = 0.56f, pulsePhase = 4.1f, baseAlpha = 0.11f, layer = 0),
    // Counter-drifting layer 1 (crisp narrow shimmer shafts)
    SkySunbeamSeed(angleOffsetRad = 1.88f, halfWidthRad = 0.042f, lengthFrac = 0.92f, pulseSpeed = 0.74f, pulsePhase = 0.8f, baseAlpha = 0.12f, layer = 1),
    SkySunbeamSeed(angleOffsetRad = 2.20f, halfWidthRad = 0.036f, lengthFrac = 1.24f, pulseSpeed = 0.66f, pulsePhase = 2.2f, baseAlpha = 0.14f, layer = 1),
    SkySunbeamSeed(angleOffsetRad = 2.52f, halfWidthRad = 0.045f, lengthFrac = 1.20f, pulseSpeed = 0.79f, pulsePhase = 3.6f, baseAlpha = 0.13f, layer = 1),
    SkySunbeamSeed(angleOffsetRad = 2.86f, halfWidthRad = 0.038f, lengthFrac = 1.02f, pulseSpeed = 0.62f, pulsePhase = 5.0f, baseAlpha = 0.11f, layer = 1)
)

private fun hasActiveSkyMeteor(elapsedSec: Float): Boolean {
    for (i in SkyMeteorSeeds.indices) {
        val m = SkyMeteorSeeds[i]
        if (elapsedSec < m.phaseOffsetSec) continue
        val phase = (elapsedSec - m.phaseOffsetSec) % m.periodSec
        if (phase in 0f..m.durationSec) return true
    }
    return false
}

/**
 * Full-screen atmospheric backdrop that smoothly cross-fades between:
 * - Dark mode: deep black starry night with slow organic twinkle and periodic meteors.
 * - Light mode: sky-blue gradient with a radiant sun, flowing sunbeams, and drifting clouds.
 *
 * The animation clock advances strictly while the host lifecycle is [Lifecycle.State.RESUMED]
 * and elapsed time is read exclusively inside [drawWithCache]'s draw phase to achieve zero
 * recompositions per frame and zero background wakeups.
 */
@Composable
fun AtmosphericSkyBackground(
    isDark: Boolean,
    modifier: Modifier = Modifier
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    var elapsedSeconds by remember { mutableFloatStateOf(0f) }

    val darkMixState = animateFloatAsState(
        targetValue = if (isDark) 1f else 0f,
        animationSpec = tween(durationMillis = 550, easing = FastOutSlowInEasing),
        label = "sky_theme_mix"
    )

    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            var lastCommitNanos = 0L
            while (true) {
                withFrameNanos { frameNanos ->
                    if (lastCommitNanos == 0L) {
                        lastCommitNanos = frameNanos
                    } else {
                        val deltaNanos = frameNanos - lastCommitNanos
                        val mix = darkMixState.value
                        val needsFullRate = (mix > 0.001f && mix < 0.999f) ||
                            (mix >= 0.05f && hasActiveSkyMeteor(elapsedSeconds))
                        val minIntervalNanos = if (needsFullRate) 0L else 33_000_000L
                        if (deltaNanos >= minIntervalNanos) {
                            val dt = (deltaNanos * 1e-9).toFloat().coerceIn(0f, 0.08f)
                            elapsedSeconds += dt
                            lastCommitNanos = frameNanos
                        }
                    }
                }
            }
        }
    }

    Box(
        modifier = modifier.drawWithCache {
            val w = size.width
            val h = size.height
            if (w <= 16f || h <= 16f) {
                return@drawWithCache onDrawBehind {}
            }
            val minDim = minOf(w, h)
            val diag = sqrt(w * w + h * h)
            val reusablePath = Path()

            // Night sky cached brushes
            val nightSkyBrush = Brush.verticalGradient(
                colorStops = arrayOf(
                    0.00f to NightSkyTop,
                    0.34f to NightSkyUpper,
                    0.70f to NightSkyMid,
                    1.00f to NightSkyBottom
                ),
                startY = 0f,
                endY = h
            )
            val nebula1Center = Offset(w * 0.22f, h * 0.24f)
            val nebula1Radius = diag * 0.42f
            val nebula1Brush = Brush.radialGradient(
                colors = listOf(NightNebulaIndigo.copy(alpha = 0.055f), Color.Transparent),
                center = nebula1Center,
                radius = nebula1Radius
            )
            val nebula2Center = Offset(w * 0.80f, h * 0.56f)
            val nebula2Radius = diag * 0.46f
            val nebula2Brush = Brush.radialGradient(
                colors = listOf(NightNebulaBlue.copy(alpha = 0.05f), Color.Transparent),
                center = nebula2Center,
                radius = nebula2Radius
            )
            val nebula3Center = Offset(w * 0.45f, h * 0.86f)
            val nebula3Radius = diag * 0.38f
            val nebula3Brush = Brush.radialGradient(
                colors = listOf(NightNebulaCyan.copy(alpha = 0.04f), Color.Transparent),
                center = nebula3Center,
                radius = nebula3Radius
            )

            // Day sky cached brushes
            val daySkyBrush = Brush.verticalGradient(
                colorStops = arrayOf(
                    0.00f to DaySkyTop,
                    0.30f to DaySkyUpper,
                    0.66f to DaySkyMid,
                    1.00f to DaySkyBottom
                ),
                startY = 0f,
                endY = h
            )
            val sunCenter = Offset(w * 0.84f, h * 0.11f)
            val sunCoronaOuterR = minDim * 0.62f
            val sunCoronaMidR = minDim * 0.30f
            val sunDiscR = minDim * 0.105f
            val sunCoronaOuterBrush = Brush.radialGradient(
                colorStops = arrayOf(
                    0.00f to SunInner.copy(alpha = 0.40f),
                    0.36f to SunOuter.copy(alpha = 0.18f),
                    0.72f to SunOuter.copy(alpha = 0.05f),
                    1.00f to Color.Transparent
                ),
                center = sunCenter,
                radius = sunCoronaOuterR
            )
            val sunCoronaMidBrush = Brush.radialGradient(
                colorStops = arrayOf(
                    0.00f to SunCore.copy(alpha = 0.82f),
                    0.42f to SunInner.copy(alpha = 0.48f),
                    0.78f to SunMid.copy(alpha = 0.14f),
                    1.00f to Color.Transparent
                ),
                center = sunCenter,
                radius = sunCoronaMidR
            )
            val sunDiscBrush = Brush.radialGradient(
                colorStops = arrayOf(
                    0.00f to SunCore,
                    0.68f to SunInner,
                    1.00f to SunMid.copy(alpha = 0.90f)
                ),
                center = sunCenter,
                radius = sunDiscR
            )
            val sunbeamGradientBrush = Brush.radialGradient(
                colorStops = arrayOf(
                    0.00f to SunCore.copy(alpha = 0.95f),
                    0.22f to SunInner.copy(alpha = 0.65f),
                    0.62f to SunInner.copy(alpha = 0.18f),
                    1.00f to Color.Transparent
                ),
                center = sunCenter,
                radius = diag * 0.95f
            )

            onDrawBehind {
                val t = elapsedSeconds
                val darkMix = darkMixState.value.coerceIn(0f, 1f)
                val lightMix = 1f - darkMix

                if (lightMix > 0.001f) {
                    drawDaySky(
                        t = t,
                        alpha = lightMix,
                        skyBrush = daySkyBrush,
                        sunCenter = sunCenter,
                        sunCoronaOuterBrush = sunCoronaOuterBrush,
                        sunCoronaOuterR = sunCoronaOuterR,
                        sunCoronaMidBrush = sunCoronaMidBrush,
                        sunCoronaMidR = sunCoronaMidR,
                        sunDiscBrush = sunDiscBrush,
                        sunDiscR = sunDiscR,
                        sunbeamBrush = sunbeamGradientBrush,
                        diag = diag,
                        reusablePath = reusablePath
                    )
                }

                if (darkMix > 0.001f) {
                    drawNightSky(
                        t = t,
                        alpha = darkMix,
                        skyBrush = nightSkyBrush,
                        nebula1Brush = nebula1Brush,
                        nebula1Center = nebula1Center,
                        nebula1Radius = nebula1Radius,
                        nebula2Brush = nebula2Brush,
                        nebula2Center = nebula2Center,
                        nebula2Radius = nebula2Radius,
                        nebula3Brush = nebula3Brush,
                        nebula3Center = nebula3Center,
                        nebula3Radius = nebula3Radius,
                        reusablePath = reusablePath
                    )
                }
            }
        }
    )
}

private fun DrawScope.drawNightSky(
    t: Float,
    alpha: Float,
    skyBrush: Brush,
    nebula1Brush: Brush,
    nebula1Center: Offset,
    nebula1Radius: Float,
    nebula2Brush: Brush,
    nebula2Center: Offset,
    nebula2Radius: Float,
    nebula3Brush: Brush,
    nebula3Center: Offset,
    nebula3Radius: Float,
    reusablePath: Path
) {
    val w = size.width
    val h = size.height

    drawRect(brush = skyBrush, alpha = alpha)
    drawCircle(brush = nebula1Brush, radius = nebula1Radius, center = nebula1Center, alpha = alpha)
    drawCircle(brush = nebula2Brush, radius = nebula2Radius, center = nebula2Center, alpha = alpha)
    drawCircle(brush = nebula3Brush, radius = nebula3Radius, center = nebula3Center, alpha = alpha)

    // Twinkling stars
    for (i in StarField.indices) {
        val star = StarField[i]
        // Organic dual-harmonic twinkle
        val waveA = sin(t * star.twinkleSpeed + star.twinklePhase)
        val waveB = sin(t * (star.twinkleSpeed * 0.43f) - star.twinklePhase * 0.7f)
        val twinkle = ((waveA * 0.72f + waveB * 0.28f) * 0.5f + 0.5f)
        val starAlpha = (star.baseAlpha * (1f - star.twinkleDepth + star.twinkleDepth * twinkle) * alpha)
            .coerceIn(0f, 1f)
        val radiusPx = star.radiusDp.dp.toPx() * (0.88f + 0.22f * twinkle)
        val center = Offset(w * star.xFrac, h * star.yFrac)

        if (star.hasHalo) {
            drawCircle(
                color = star.color.copy(alpha = starAlpha * 0.20f),
                radius = radiusPx * (if (star.isDiamond) 3.1f else 2.4f),
                center = center
            )
        }
        if (star.isDiamond) {
            drawFourPointStar(
                path = reusablePath,
                center = center,
                outerRadius = radiusPx * 1.9f,
                color = star.color.copy(alpha = starAlpha),
                innerRatio = 0.22f
            )
            drawCircle(
                color = StarWhite.copy(alpha = (starAlpha * 0.95f).coerceIn(0f, 1f)),
                radius = radiusPx * 0.46f,
                center = center
            )
        } else {
            drawCircle(
                color = star.color.copy(alpha = starAlpha),
                radius = radiusPx,
                center = center
            )
        }
    }

    // Periodic staggered meteors (at most 1 typically active at a time)
    for (i in SkyMeteorSeeds.indices) {
        val m = SkyMeteorSeeds[i]
        val local = (t + m.phaseOffsetSec) % m.periodSec
        if (local > m.durationSec) continue
        val p = (local / m.durationSec).coerceIn(0f, 1f)
        // Smooth ease-out flight with bright mid-arc fade
        val headT = 1f - (1f - p).pow(1.45f)
        val tailLen = m.trailFrac * (0.55f + 0.45f * sin(p * PI.toFloat()))
        val tailT = (headT - tailLen).coerceAtLeast(0f)
        val envelope = sin(p * PI.toFloat()).pow(0.75f) * alpha
        if (envelope <= 0.01f) continue

        val startX = w * m.startXFrac
        val startY = h * m.startYFrac
        val spanX = w * m.dxFrac
        val spanY = h * m.dyFrac

        val head = Offset(startX + spanX * headT, startY + spanY * headT)
        val tail = Offset(startX + spanX * tailT, startY + spanY * tailT)
        val mid = Offset((head.x + tail.x) * 0.5f, (head.y + tail.y) * 0.5f)

        // Outer luminous wake (tail -> head)
        drawLine(
            color = m.tint.copy(alpha = 0.14f * envelope),
            start = tail,
            end = head,
            strokeWidth = 3.8.dp.toPx(),
            cap = StrokeCap.Round
        )
        // Mid tapered trail
        drawLine(
            color = m.tint.copy(alpha = 0.42f * envelope),
            start = mid,
            end = head,
            strokeWidth = 2.0.dp.toPx(),
            cap = StrokeCap.Round
        )
        // Crisp hot streak core
        val hotStart = Offset(head.x - (head.x - tail.x) * 0.30f, head.y - (head.y - tail.y) * 0.30f)
        drawLine(
            color = StarWhite.copy(alpha = 0.90f * envelope),
            start = hotStart,
            end = head,
            strokeWidth = 1.25.dp.toPx(),
            cap = StrokeCap.Round
        )

        // Glowing meteor head + peak flare
        drawCircle(
            color = m.tint.copy(alpha = 0.32f * envelope),
            radius = 6.5.dp.toPx(),
            center = head
        )
        drawCircle(
            color = StarWhite.copy(alpha = 0.95f * envelope),
            radius = 1.8.dp.toPx(),
            center = head
        )
        val flare = sin(p * PI.toFloat()).pow(2f)
        if (flare > 0.25f) {
            drawFourPointStar(
                path = reusablePath,
                center = head,
                outerRadius = 6.0.dp.toPx() * flare,
                color = StarWhite.copy(alpha = 0.72f * flare * alpha),
                innerRatio = 0.18f
            )
        }
    }
}

private fun DrawScope.drawDaySky(
    t: Float,
    alpha: Float,
    skyBrush: Brush,
    sunCenter: Offset,
    sunCoronaOuterBrush: Brush,
    sunCoronaOuterR: Float,
    sunCoronaMidBrush: Brush,
    sunCoronaMidR: Float,
    sunDiscBrush: Brush,
    sunDiscR: Float,
    sunbeamBrush: Brush,
    diag: Float,
    reusablePath: Path
) {
    val w = size.width
    val h = size.height

    drawRect(brush = skyBrush, alpha = alpha)

    // Flowing volumetric sunbeams (2 gently counter-sweeping layers)
    val sweepLayer0 = sin(t * 0.14f) * 0.085f
    val sweepLayer1 = -sin(t * 0.19f + 1.1f) * 0.095f
    for (i in SkySunbeamSeeds.indices) {
        val beam = SkySunbeamSeeds[i]
        val pulse = 0.62f + 0.38f * sin(t * beam.pulseSpeed + beam.pulsePhase)
        val beamAlpha = (beam.baseAlpha * pulse * alpha).coerceIn(0f, 1f)
        if (beamAlpha <= 0.004f) continue

        val sweep = if (beam.layer == 0) sweepLayer0 else sweepLayer1
        val centerAngle = beam.angleOffsetRad + sweep
        val a1 = centerAngle - beam.halfWidthRad
        val a2 = centerAngle + beam.halfWidthRad
        val rayLen = diag * beam.lengthFrac * (0.90f + 0.10f * pulse)

        reusablePath.reset()
        reusablePath.moveTo(sunCenter.x, sunCenter.y)
        reusablePath.lineTo(
            sunCenter.x + cos(a1) * rayLen,
            sunCenter.y + sin(a1) * rayLen
        )
        reusablePath.lineTo(
            sunCenter.x + cos(a2) * rayLen,
            sunCenter.y + sin(a2) * rayLen
        )
        reusablePath.close()
        drawPath(path = reusablePath, brush = sunbeamBrush, alpha = beamAlpha)
    }

    // Far layer clouds (behind the brightest sun core glow for airy depth)
    for (i in 0 until 3) {
        drawDriftingCloud(SkyCloudSeeds[i], t, w, h, alpha)
    }

    // Multi-layer breathing sun glow + glowing disc
    val sunPulse = 1f + 0.045f * sin(t * 0.65f)
    drawCircle(
        brush = sunCoronaOuterBrush,
        radius = sunCoronaOuterR * sunPulse,
        center = sunCenter,
        alpha = alpha
    )
    drawCircle(
        brush = sunCoronaMidBrush,
        radius = sunCoronaMidR * (0.98f + 0.03f * sin(t * 0.95f + 0.9f)),
        center = sunCenter,
        alpha = alpha
    )
    drawCircle(
        brush = sunDiscBrush,
        radius = sunDiscR,
        center = sunCenter,
        alpha = alpha
    )

    // Near layer drifting fluffy clouds
    for (i in 3 until SkyCloudSeeds.size) {
        drawDriftingCloud(SkyCloudSeeds[i], t, w, h, alpha)
    }
}

private fun DrawScope.drawDriftingCloud(
    cloud: SkyCloudSeed,
    t: Float,
    w: Float,
    h: Float,
    globalAlpha: Float
) {
    val cloudW = w * cloud.widthFrac
    val cloudH = cloud.heightDp.dp.toPx()
    val wrapSpan = w + cloudW * 1.45f
    val rawX = (cloud.baseXFrac * wrapSpan + t * cloud.speedFracPerSec * w) % wrapSpan
    val cx = rawX - cloudW * 0.72f
    val cy = h * cloud.yFrac + sin(t * 0.32f + cloud.baseXFrac * 9f) * 3.dp.toPx()

    val aMain = (cloud.alpha * globalAlpha).coerceIn(0f, 1f)
    val aShade = (cloud.shadeAlpha * globalAlpha).coerceIn(0f, 1f)
    val rBase = cloudH * 0.44f

    // Soft sky-tinted underside shadow
    val shadeColor = CloudShadow.copy(alpha = aShade)
    drawCircle(shadeColor, rBase * 0.92f, Offset(cx - cloudW * 0.24f, cy + rBase * 0.30f))
    drawCircle(shadeColor, rBase * 1.12f, Offset(cx, cy + rBase * 0.26f))
    drawCircle(shadeColor, rBase * 0.90f, Offset(cx + cloudW * 0.24f, cy + rBase * 0.30f))

    // Main mid-body puffs
    val midColor = CloudMid.copy(alpha = aMain)
    drawCircle(midColor, rBase * 0.86f, Offset(cx - cloudW * 0.29f, cy + rBase * 0.14f))
    drawCircle(midColor, rBase * 1.18f, Offset(cx - cloudW * 0.10f, cy - rBase * 0.08f))
    drawCircle(midColor, rBase * 1.08f, Offset(cx + cloudW * 0.12f, cy - rBase * 0.02f))
    drawCircle(midColor, rBase * 0.80f, Offset(cx + cloudW * 0.29f, cy + rBase * 0.16f))
    if (cloud.puffs >= 5) {
        drawCircle(midColor, rBase * 0.92f, Offset(cx + cloudW * 0.02f, cy + rBase * 0.18f))
    }

    // Bright sunlit crown highlights (slightly shifted toward upper-right sun)
    val topColor = CloudTop.copy(alpha = (aMain * 0.92f).coerceIn(0f, 1f))
    drawCircle(topColor, rBase * 0.72f, Offset(cx - cloudW * 0.25f, cy + rBase * 0.04f))
    drawCircle(topColor, rBase * 1.02f, Offset(cx - cloudW * 0.08f, cy - rBase * 0.18f))
    drawCircle(topColor, rBase * 0.96f, Offset(cx + cloudW * 0.13f, cy - rBase * 0.12f))
    drawCircle(topColor, rBase * 0.68f, Offset(cx + cloudW * 0.28f, cy + rBase * 0.06f))
}
