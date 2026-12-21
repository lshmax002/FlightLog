package com.example.ui.components

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.RocketAccentCoral
import com.example.ui.theme.RocketAccentCoralDark
import com.example.ui.theme.RocketAccentGold
import com.example.ui.theme.RocketAuroraCyan
import com.example.ui.theme.RocketAuroraEmerald
import com.example.ui.theme.RocketAuroraRose
import com.example.ui.theme.RocketAuroraViolet
import com.example.ui.theme.RocketFlameAmber
import com.example.ui.theme.RocketFlameCore
import com.example.ui.theme.RocketFlameCrimson
import com.example.ui.theme.RocketFlameGold
import com.example.ui.theme.RocketHullLight
import com.example.ui.theme.RocketHullMid
import com.example.ui.theme.RocketHullShadow
import com.example.ui.theme.RocketNozzleDark
import com.example.ui.theme.RocketNozzleRim
import com.example.ui.theme.RocketPortholeCore
import com.example.ui.theme.RocketPortholeGlow
import com.example.ui.theme.RocketSmokeCool
import com.example.ui.theme.RocketSmokeWarm
import com.example.ui.theme.RocketVaporCyan
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.sin

internal class RocketScratchPaths {
    val body = Path()
    val shade = Path()
    val nose = Path()
    val fin = Path()
    val flame = Path()
    val booster = Path()
    val star = Path()
    val aurora = Path()
    val vapor = Path()
}

internal class RocketCachedBrushes(
    val unitRadius: Float,
    val cosmosBrush: Brush,
    val vignetteBrush: Brush,
    val unitGoldGlow: Brush,
    val unitFlameGlow: Brush,
    val unitWhiteGlow: Brush,
    val unitCyanGlow: Brush,
    val unitRoseGlow: Brush,
    val unitVioletGlow: Brush,
    val unitSmokeWarm: Brush,
    val unitSmokeCool: Brush
)

private class InwardStreakSeed(
    val cosA: Float,
    val sinA: Float,
    val phaseOffset: Float,
    val speed: Float,
    val lengthDp: Float,
    val widthDp: Float,
    val isGold: Boolean
)

private class WarpStarSeed(
    val xFrac: Float,
    val yFrac: Float,
    val speed: Float,
    val radiusDp: Float,
    val phase: Float,
    val tintIdx: Int,
    val isCross: Boolean
)

private class PadCloudSeed(
    val side: Float,
    val angleRad: Float,
    val distDp: Float,
    val baseRadiusDp: Float,
    val growthMul: Float,
    val warmth: Float,
    val delayFrac: Float
)

private class EmberSeed(
    val cosA: Float,
    val sinA: Float,
    val speedMul: Float,
    val driftDp: Float,
    val sizeDp: Float,
    val spawnFrac: Float,
    val lifeFrac: Float,
    val tintIdx: Int,
    val isStar: Boolean
)

private class FireworkBurstSeed(
    val startT: Float,
    val durationT: Float,
    val xFrac: Float,
    val yFrac: Float,
    val radiusDp: Float,
    val rayCount: Int,
    val primaryColor: Color,
    val secondaryColor: Color,
    val glowKind: Int,
    val angleOffset: Float
)

private class RaySeed(
    val cosA: Float,
    val sinA: Float,
    val speedMul: Float,
    val widthMul: Float,
    val isTipStar: Boolean,
    val useSecondary: Boolean
)

private fun hashFloat(seed: Int): Float {
    var x = seed * 747796405 + 289133645
    x = ((x ushr ((x ushr 28) + 4)) xor x) * 277803737
    x = (x ushr 22) xor x
    return (x and 0x7FFFFFFF).toFloat() / 2147483647f
}

private val INWARD_STREAKS = Array(38) { i ->
    val angle = (i * (2.0 * PI / 38.0)) + (hashFloat(i + 11) - 0.5) * 0.14
    InwardStreakSeed(
        cosA = cos(angle).toFloat(),
        sinA = sin(angle).toFloat(),
        phaseOffset = hashFloat(i + 101),
        speed = 0.72f + hashFloat(i + 203) * 0.95f,
        lengthDp = 16f + hashFloat(i + 307) * 32f,
        widthDp = 1.2f + hashFloat(i + 409) * 1.4f,
        isGold = i % 3 != 0
    )
}

private val WARP_STARS = Array(76) { i ->
    WarpStarSeed(
        xFrac = hashFloat(i * 7 + 19),
        yFrac = hashFloat(i * 13 + 43),
        speed = 0.55f + hashFloat(i * 17 + 71) * 1.65f,
        radiusDp = 0.9f + hashFloat(i * 23 + 97) * 1.6f,
        phase = hashFloat(i * 29 + 131) * (2f * PI.toFloat()),
        tintIdx = i % 5,
        isCross = i % 6 == 0
    )
}

private val PAD_CLOUDS = Array(30) { i ->
    val side = if (i % 2 == 0) 1f else -1f
    val spread = hashFloat(i * 11 + 53)
    val angle = if (side > 0f) {
        -0.28f + spread * 0.92f
    } else {
        PI.toFloat() + 0.28f - spread * 0.92f
    }
    PadCloudSeed(
        side = side,
        angleRad = angle,
        distDp = 36f + hashFloat(i * 19 + 83) * 195f,
        baseRadiusDp = 24f + hashFloat(i * 31 + 113) * 38f,
        growthMul = 1.15f + hashFloat(i * 37 + 149) * 1.25f,
        warmth = 0.25f + hashFloat(i * 41 + 173) * 0.75f,
        delayFrac = hashFloat(i * 43 + 199) * 0.14f
    )
}

private val EXHAUST_EMBERS = Array(88) { i ->
    val spread = (hashFloat(i * 5 + 17) - 0.5f) * 2.5f
    val angle = (PI / 2.0) + spread * 0.72
    EmberSeed(
        cosA = cos(angle).toFloat(),
        sinA = sin(angle).toFloat(),
        speedMul = 0.45f + hashFloat(i * 11 + 29) * 1.35f,
        driftDp = (hashFloat(i * 13 + 61) - 0.5f) * 58f,
        sizeDp = 1.6f + hashFloat(i * 19 + 89) * 2.6f,
        spawnFrac = hashFloat(i * 23 + 127) * 0.50f,
        lifeFrac = 0.22f + hashFloat(i * 29 + 157) * 0.30f,
        tintIdx = i % 5,
        isStar = i % 3 == 0
    )
}

private val FIREWORK_BURSTS = arrayOf(
    FireworkBurstSeed(0.41f, 0.44f, 0.50f, 0.22f, 138f, 28, RocketFlameGold, RocketFlameCore, 0, 0.08f),
    FireworkBurstSeed(0.49f, 0.39f, 0.22f, 0.29f, 96f, 20, RocketAuroraCyan, RocketVaporCyan, 1, 0.24f),
    FireworkBurstSeed(0.53f, 0.40f, 0.79f, 0.27f, 102f, 22, RocketAuroraRose, RocketAccentGold, 2, 0.41f),
    FireworkBurstSeed(0.60f, 0.35f, 0.30f, 0.16f, 84f, 18, RocketAuroraViolet, RocketFlameCore, 3, 0.17f),
    FireworkBurstSeed(0.64f, 0.34f, 0.72f, 0.17f, 88f, 18, RocketAuroraEmerald, RocketFlameGold, 1, 0.52f)
)

private val FIREWORK_RAYS = Array(28) { i ->
    val angle = i * (2.0 * PI / 28.0) + (hashFloat(i * 7 + 311) - 0.5) * 0.08
    RaySeed(
        cosA = cos(angle).toFloat(),
        sinA = sin(angle).toFloat(),
        speedMul = 0.62f + hashFloat(i * 13 + 347) * 0.48f,
        widthMul = 0.75f + hashFloat(i * 17 + 383) * 0.55f,
        isTipStar = i % 2 == 0,
        useSecondary = i % 3 == 1
    )
}

internal fun DrawScope.drawScaledGlow(
    brush: Brush,
    unitRadius: Float,
    center: Offset,
    radius: Float,
    alpha: Float
) {
    if (alpha <= 0.004f || radius <= 0.5f) return
    val factor = radius / unitRadius
    translate(center.x, center.y) {
        scale(factor, factor, pivot = Offset.Zero) {
            drawCircle(brush = brush, radius = unitRadius, center = Offset.Zero, alpha = alpha.coerceIn(0f, 1f))
        }
    }
}

internal fun DrawScope.drawChargeAtmosphere(
    charge: Float,
    phase: Float,
    origin: Offset,
    isDark: Boolean,
    brushes: RocketCachedBrushes,
    paths: RocketScratchPaths
) {
    val c = charge.coerceIn(0f, 1f)
    if (c <= 0.002f) return
    val ease = c * c * (3f - 2f * c)

    // 1. Subtle dramatic twilight vignette focusing attention on the launch dial (keeps center crisp)
    drawRect(
        brush = brushes.cosmosBrush,
        size = size,
        alpha = ease * (if (isDark) 0.16f else 0.22f)
    )
    drawRect(
        brush = brushes.vignetteBrush,
        size = size,
        alpha = ease * (if (isDark) 0.72f else 0.68f)
    )

    // 2. Soft thermal halo around the launch button (kept translucent over center so T-3/T-2/T-1 stays crisp)
    val pulse = 0.94f + 0.06f * sin(phase * (10f + c * 22f))
    val glowR = (132f + 205f * ease).dp.toPx() * pulse
    drawScaledGlow(
        brush = brushes.unitFlameGlow,
        unitRadius = brushes.unitRadius,
        center = origin,
        radius = glowR,
        alpha = (0.06f + 0.20f * c.pow(1.4f))
    )

    // 3. Converging starlight streaks being pulled into the charging thruster
    val maxDist = (maxOf(size.width, size.height) * 0.48f).coerceAtLeast(180.dp.toPx())
    val minDist = 76.dp.toPx()
    val streakAlphaBase = (c * 1.15f).coerceIn(0f, 0.92f)
    for (s in INWARD_STREAKS) {
        val cycle = ((phase * s.speed * (0.48f + c * 1.15f) + s.phaseOffset) % 1f)
        val inv = 1f - cycle
        val headDist = minDist + (maxDist - minDist) * inv.pow(1.35f)
        val segLen = s.lengthDp.dp.toPx() * (0.55f + c * 0.95f) * (0.35f + inv * 0.65f)
        val tailDist = headDist + segLen
        val fade = sin(cycle * PI).toFloat().coerceIn(0f, 1f) * streakAlphaBase
        if (fade > 0.015f) {
            val col = if (s.isGold) {
                lerp(RocketAccentGold, RocketFlameCore, c * 0.6f)
            } else {
                lerp(RocketAuroraCyan, RocketFlameCore, c * 0.45f)
            }
            drawLine(
                color = col.copy(alpha = fade),
                start = Offset(origin.x + s.cosA * tailDist, origin.y + s.sinA * tailDist),
                end = Offset(origin.x + s.cosA * headDist, origin.y + s.sinA * headDist),
                strokeWidth = s.widthDp.dp.toPx() * (0.7f + c * 0.55f),
                cap = StrokeCap.Round
            )
        }
    }

    // 4. Soft pre-ignition cryo-steam drifting sideways once thrust starts building
    if (c > 0.30f) {
        val steamC = ((c - 0.30f) / 0.70f).coerceIn(0f, 1f)
        for (i in 0 until 12) {
            val seed = PAD_CLOUDS[i]
            val cycle = ((phase * (0.55f + steamC * 0.65f) + i * 0.083f) % 1f)
            val dist = (64f + seed.distDp * 0.42f * cycle).dp.toPx()
            val px = origin.x + seed.side * dist * 0.92f
            val py = origin.y + 42.dp.toPx() + sin(cycle * 3.1f + i) * 14.dp.toPx() + cycle * 22.dp.toPx()
            val r = (18f + seed.baseRadiusDp * 0.68f * (0.4f + cycle * 0.9f)).dp.toPx()
            val a = sin(cycle * PI).toFloat().coerceIn(0f, 1f) * steamC * 0.34f
            drawScaledGlow(
                brush = if (i % 3 == 0) brushes.unitSmokeWarm else brushes.unitSmokeCool,
                unitRadius = brushes.unitRadius,
                center = Offset(px, py),
                radius = r,
                alpha = a
            )
        }
    }
    // Tiny shimmering 4-point spark glints around button perimeter at high charge
    if (c > 0.62f) {
        val hi = ((c - 0.62f) / 0.38f).coerceIn(0f, 1f)
        val ringR = 104.dp.toPx()
        for (i in 0 until 6) {
            val ang = phase * 3.4f + i * (PI.toFloat() / 3f)
            val twinkle = 0.4f + 0.6f * ((sin(phase * 14f + i * 1.9f) + 1f) * 0.5f)
            val px = origin.x + cos(ang) * ringR
            val py = origin.y + sin(ang) * ringR
            drawFourPointStar(
                path = paths.star,
                center = Offset(px, py),
                outerRadius = (4.5f + hi * 5.5f).dp.toPx() * twinkle,
                color = RocketFlameCore.copy(alpha = hi * twinkle * 0.9f),
                innerRatio = 0.24f
            )
        }
    }
}

internal fun DrawScope.drawRocketLaunchScene(
    t: Float,
    phase: Float,
    origin: Offset,
    brushes: RocketCachedBrushes,
    paths: RocketScratchPaths
) {
    if (t <= 0f || t >= 1f) return
    val overallFadeOut = if (t < 0.78f) 1f else (1f - (t - 0.78f) / 0.22f).coerceIn(0f, 1f).pow(1.45f)
    val cosmosIn = (t / 0.08f).coerceIn(0f, 1f)
    val cosmosAlpha = cosmosIn * overallFadeOut * 0.94f

    // 1. Deep velvet twilight-to-cosmos backdrop
    drawRect(brush = brushes.cosmosBrush, size = size, alpha = cosmosAlpha)

    // 2. Warm ember horizon glow near launch pad during early ascent
    if (t < 0.58f) {
        val hFade = (1f - t / 0.58f).pow(1.3f)
        drawScaledGlow(
            brush = brushes.unitFlameGlow,
            unitRadius = brushes.unitRadius,
            center = Offset(origin.x, origin.y + 40.dp.toPx()),
            radius = maxOf(size.width, size.height) * (0.48f + t * 0.35f),
            alpha = hFade * 0.58f
        )
    }

    // 3. Sweeping luminous aurora curtains across the upper sky (Act III)
    if (t > 0.28f) {
        val auroraIn = ((t - 0.28f) / 0.20f).coerceIn(0f, 1f)
        val auroraAlpha = auroraIn * overallFadeOut * 0.52f
        if (auroraAlpha > 0.01f) {
            drawAuroraCurtain(paths.aurora, phase, 0.14f, 28.dp.toPx(), 42.dp.toPx(), RocketAuroraEmerald, auroraAlpha * 0.72f, 0.0f)
            drawAuroraCurtain(paths.aurora, phase, 0.20f, 34.dp.toPx(), 54.dp.toPx(), RocketAuroraCyan, auroraAlpha * 0.64f, 1.4f)
            drawAuroraCurtain(paths.aurora, phase, 0.27f, 26.dp.toPx(), 46.dp.toPx(), RocketAuroraViolet, auroraAlpha * 0.52f, 2.9f)
            drawAuroraCurtain(paths.aurora, phase, 0.17f, 22.dp.toPx(), 32.dp.toPx(), RocketAuroraRose, auroraAlpha * 0.30f, 4.2f)
        }
    }

    // 4. Hypersonic starfield: stretches into vertical warp streaks during ascent, twinkles at apogee
    val warpFactor = when {
        t < 0.06f -> t / 0.06f
        t < 0.44f -> 1f
        t < 0.64f -> (1f - (t - 0.44f) / 0.20f).pow(1.6f)
        else -> 0f
    }
    val scrollDist = t * size.height * 2.15f
    val starBaseAlpha = ((t / 0.12f).coerceIn(0f, 1f)) * overallFadeOut
    for (s in WARP_STARS) {
        val x = s.xFrac * size.width
        val y = ((s.yFrac * size.height + scrollDist * s.speed) % (size.height + 40.dp.toPx())) - 20.dp.toPx()
        val twinkle = 0.45f + 0.55f * ((sin(phase * (2.6f + s.speed * 2f) + s.phase) + 1f) * 0.5f)
        val col = when (s.tintIdx) {
            0 -> RocketFlameCore
            1 -> RocketVaporCyan
            2 -> RocketAccentGold
            3 -> RocketAuroraViolet
            else -> RocketHullLight
        }
        val a = (starBaseAlpha * twinkle * 0.88f).coerceIn(0f, 1f)
        val streakLen = warpFactor * s.speed * 44.dp.toPx()
        if (streakLen > 3.dp.toPx()) {
            drawLine(
                color = col.copy(alpha = a * 0.82f),
                start = Offset(x, y - streakLen),
                end = Offset(x, y),
                strokeWidth = s.radiusDp.dp.toPx() * 0.95f,
                cap = StrokeCap.Round
            )
            drawCircle(color = RocketFlameCore.copy(alpha = a), radius = s.radiusDp.dp.toPx() * 0.65f, center = Offset(x, y))
        } else if (s.isCross) {
            drawFourPointStar(
                path = paths.star,
                center = Offset(x, y),
                outerRadius = s.radiusDp.dp.toPx() * (2.1f + twinkle * 0.9f),
                color = col.copy(alpha = a),
                innerRatio = 0.24f
            )
        } else {
            drawCircle(color = col.copy(alpha = a * 0.85f), radius = s.radiusDp.dp.toPx(), center = Offset(x, y))
        }
    }

    // 5. Four staggered sonic shockwave rings from the launch pad
    val maxWaveR = hypot(size.width.toDouble(), size.height.toDouble()).toFloat() * 0.58f
    drawLaunchRing(origin, t, 0.00f, 0.34f, 44.dp.toPx(), maxWaveR * 0.92f, 5.5.dp.toPx(), RocketFlameCore, 0.92f)
    drawLaunchRing(origin, t, 0.03f, 0.38f, 38.dp.toPx(), maxWaveR, 4.0.dp.toPx(), RocketFlameGold, 0.82f)
    drawLaunchRing(origin, t, 0.07f, 0.42f, 34.dp.toPx(), maxWaveR * 1.05f, 3.0.dp.toPx(), RocketAuroraRose, 0.62f)
    drawLaunchRing(origin, t, 0.11f, 0.44f, 32.dp.toPx(), maxWaveR * 1.08f, 2.0.dp.toPx(), RocketVaporCyan, 0.50f)

    // Compute rocket kinematic position (heavy dramatic liftoff -> explosive acceleration into orbit)
    val rocketT = ((t - 0.02f) / 0.50f).coerceIn(0f, 1f)
    val climbEase = if (rocketT < 0.28f) {
        val u = rocketT / 0.28f
        0.10f * u * u * u
    } else {
        val u = (rocketT - 0.28f) / 0.72f
        0.10f + 0.90f * u.pow(2.15f)
    }
    val topExitY = -160.dp.toPx()
    val rocketY = origin.y + (topExitY - origin.y) * climbEase
    val swayAmp = 7.dp.toPx() * sin(rocketT * PI).toFloat()
    val rocketX = origin.x + sin(rocketT * PI * 2.0).toFloat() * swayAmp
    val rocketPos = Offset(rocketX, rocketY)
    val dSway = (cos(rocketT * PI * 2.0) * 2.0 * PI * swayAmp).toFloat()
    val rocketTiltDeg = (dSway / 18.dp.toPx()).coerceIn(-5.5f, 5.5f)
    val rocketScale = when {
        rocketT < 0.14f -> 0.88f + 0.26f * (rocketT / 0.14f)
        else -> (1.14f - 0.56f * ((rocketT - 0.14f) / 0.86f).pow(1.1f)).coerceAtLeast(0.46f)
    }

    // 6. Luminous volumetric exhaust contrail ribbon (origin -> rocket nozzle)
    val trailFade = when {
        t < 0.42f -> 1f
        t < 0.78f -> (1f - (t - 0.42f) / 0.36f).pow(1.55f)
        else -> 0f
    }
    if (climbEase > 0.004f && trailFade > 0.01f) {
        val steps = 28
        val nozzleY = rocketY + 38.dp.toPx() * rocketScale
        val startY = origin.y + 18.dp.toPx()
        var prev = Offset(origin.x, startY)
        for (i in 1..steps) {
            val frac = i.toFloat() / steps.toFloat()
            val u = rocketT * frac
            val cy = startY + (nozzleY - startY) * frac
            val cx = origin.x + sin(u * PI * 2.0).toFloat() * 7.dp.toPx() * sin(u * PI).toFloat()
            val curr = Offset(cx, cy)
            val widthGrowth = (0.45f + (1f - frac) * 1.45f) * (1f + (1f - trailFade) * 1.15f)
            val a = (0.28f + 0.72f * frac.pow(0.75f)) * trailFade
            val outerCol = lerp(RocketAuroraCyan, RocketFlameAmber, frac.pow(0.65f))
            val midCol = lerp(RocketAuroraRose, RocketFlameGold, frac)
            drawLine(
                color = outerCol.copy(alpha = a * 0.26f),
                start = prev,
                end = curr,
                strokeWidth = (20.dp.toPx() * widthGrowth),
                cap = StrokeCap.Round
            )
            drawLine(
                color = midCol.copy(alpha = a * 0.56f),
                start = prev,
                end = curr,
                strokeWidth = (9.5.dp.toPx() * widthGrowth * 0.85f),
                cap = StrokeCap.Round
            )
            drawLine(
                color = RocketFlameCore.copy(alpha = a * 0.90f),
                start = prev,
                end = curr,
                strokeWidth = (3.4.dp.toPx() * (0.5f + frac * 0.7f)),
                cap = StrokeCap.Round
            )
            prev = curr
        }
    }

    // 7. Twin booster-separation golden spark arcs at t = 0.29..0.52
    if (t in 0.28f..0.54f) {
        val sepT = ((t - 0.28f) / 0.26f).coerceIn(0f, 1f)
        val sepFade = (1f - sepT).pow(1.4f)
        val sepOriginY = origin.y + (topExitY - origin.y) * 0.36f
        for (side in intArrayOf(-1, 1)) {
            val sx = origin.x + side * (22f + 108f * sepT.pow(0.85f)).dp.toPx()
            val sy = sepOriginY - 28.dp.toPx() * sepT + 140.dp.toPx() * sepT * sepT
            drawScaledGlow(brushes.unitGoldGlow, brushes.unitRadius, Offset(sx, sy), 18.dp.toPx() * sepFade, sepFade * 0.85f)
            drawFourPointStar(
                path = paths.star,
                center = Offset(sx, sy),
                outerRadius = (8.dp.toPx() * (0.4f + sepFade * 0.8f)),
                color = RocketFlameCore.copy(alpha = sepFade),
                innerRatio = 0.22f
            )
        }
    }

    // 8. Rising & swirling embers + 4-point diamond sparks
    for (e in EXHAUST_EMBERS) {
        val age = ((t - e.spawnFrac) / e.lifeFrac)
        if (age > 0f && age < 1f) {
            val spawnClimb = ((e.spawnFrac - 0.02f) / 0.50f).coerceIn(0f, 1f)
            val syEase = if (spawnClimb < 0.28f) {
                val u = spawnClimb / 0.28f
                0.10f * u * u * u
            } else {
                val u = (spawnClimb - 0.28f) / 0.72f
                0.10f + 0.90f * u.pow(2.15f)
            }
            val startX = origin.x + (e.driftDp * 0.22f).dp.toPx()
            val startY = (origin.y + (topExitY - origin.y) * syEase + 28.dp.toPx()).coerceAtMost(size.height + 20.dp.toPx())
            val dist = (155f * e.speedMul * (1f - (1f - age).pow(1.9f))).dp.toPx()
            val px = startX + e.cosA * dist + sin(age * 6f + e.driftDp) * e.driftDp.dp.toPx() * 0.35f
            val py = startY + e.sinA * dist + age * age * 46.dp.toPx()
            val a = (1f - age).pow(1.35f) * overallFadeOut * 0.95f
            val col = when (e.tintIdx) {
                0 -> RocketFlameGold
                1 -> RocketFlameAmber
                2 -> RocketAuroraRose
                3 -> RocketAuroraCyan
                else -> RocketFlameCore
            }
            if (e.isStar) {
                drawFourPointStar(
                    path = paths.star,
                    center = Offset(px, py),
                    outerRadius = e.sizeDp.dp.toPx() * (1.8f - age * 0.8f),
                    color = col.copy(alpha = a),
                    innerRatio = 0.26f
                )
            } else {
                drawCircle(
                    color = col.copy(alpha = a),
                    radius = e.sizeDp.dp.toPx() * (1f - age * 0.45f),
                    center = Offset(px, py)
                )
            }
        }
    }

    // 9. Billowing launch-pad exhaust smoke clouds
    if (t < 0.72f) {
        val cloudBaseY = origin.y + 34.dp.toPx()
        for (c in PAD_CLOUDS) {
            val ct = ((t - c.delayFrac) / 0.58f).coerceIn(0f, 1f)
            if (ct > 0f && ct < 1f) {
                val eased = 1f - (1f - ct).pow(2.3f)
                val dist = c.distDp.dp.toPx() * eased
                val px = origin.x + cos(c.angleRad) * dist
                val py = cloudBaseY + sin(c.angleRad) * dist * 0.62f - ct * 18.dp.toPx()
                val r = c.baseRadiusDp.dp.toPx() * (0.55f + c.growthMul * eased)
                val fade = sin(ct.coerceAtMost(0.2f) / 0.2f * (PI / 2.0)).toFloat() * (1f - ct).pow(1.5f)
                val warmFade = ((1f - t * 2.1f) * c.warmth).coerceIn(0f, 1f)
                drawScaledGlow(brushes.unitSmokeCool, brushes.unitRadius, Offset(px, py), r, fade * 0.62f)
                if (warmFade > 0.02f) {
                    drawScaledGlow(brushes.unitSmokeWarm, brushes.unitRadius, Offset(px, py - r * 0.14f), r * 0.86f, fade * warmFade * 0.82f)
                }
            }
        }
    }

    // 10. Heroic sculpted 3-core heavy-lift rocket + layered plasma flame + Mach vapor cone
    if (t < 0.54f) {
        val jetJitterX = if (rocketT < 0.25f) sin(phase * 92f) * (1f - rocketT / 0.25f) * 2.4.dp.toPx() else 0f
        val drawPos = Offset(rocketPos.x + jetJitterX, rocketPos.y)
        val hasBoosters = t < 0.29f
        val rocketFadeIn = (t / 0.045f).coerceIn(0f, 1f)
        drawHeavyLiftRocket(
            center = drawPos,
            scaleFactor = rocketScale,
            tiltDeg = rocketTiltDeg,
            phase = phase,
            thrust = (0.75f + 0.45f * rocketT).coerceIn(0.75f, 1.25f),
            hasBoosters = hasBoosters,
            alpha = rocketFadeIn,
            brushes = brushes,
            paths = paths
        )

        // Prandtl-Glauert transonic vapor cone (breaking the sound barrier at t = 0.21..0.34)
        if (t in 0.20f..0.34f) {
            val vt = ((t - 0.20f) / 0.14f).coerceIn(0f, 1f)
            val va = sin(vt * PI).toFloat().pow(1.1f) * 0.78f
            val coneW = (34f + vt * 52f).dp.toPx() * rocketScale
            val coneH = (22f + vt * 16f).dp.toPx() * rocketScale
            translate(drawPos.x, drawPos.y - 10.dp.toPx() * rocketScale) {
                rotate(rocketTiltDeg, pivot = Offset.Zero) {
                    paths.vapor.rewind()
                    paths.vapor.moveTo(0f, -coneH * 0.55f)
                    paths.vapor.quadraticTo(coneW * 0.52f, coneH * 0.1f, coneW, coneH)
                    paths.vapor.quadraticTo(0f, coneH * 0.62f, -coneW, coneH)
                    paths.vapor.quadraticTo(-coneW * 0.52f, coneH * 0.1f, 0f, -coneH * 0.55f)
                    paths.vapor.close()
                    drawPath(paths.vapor, color = RocketVaporCyan.copy(alpha = va * 0.44f))
                    drawPath(
                        paths.vapor,
                        color = RocketFlameCore.copy(alpha = va * 0.85f),
                        style = Stroke(width = 1.6.dp.toPx())
                    )
                }
            }
        }
    }

    // 11. Five grand staggered orbital willow/chrysanthemum fireworks (Act III)
    for (burst in FIREWORK_BURSTS) {
        val bt = (t - burst.startT) / burst.durationT
        if (bt > 0f && bt < 1f) {
            drawFireworkBurst(burst, bt, overallFadeOut, brushes, paths)
        }
    }

    // 12. Blindingly crisp golden-white ignition core flash + soft full-screen veil flash (0..0.18)
    if (t < 0.18f) {
        val ft = (t / 0.18f).coerceIn(0f, 1f)
        val coreAlpha = (1f - ft).pow(1.8f) * 0.96f
        val flashR = (96f + 280f * (1f - (1f - ft).pow(2.4f))).dp.toPx()
        drawScaledGlow(brushes.unitWhiteGlow, brushes.unitRadius, origin, flashR, coreAlpha)
        if (t < 0.11f) {
            val veilAlpha = (1f - t / 0.11f).pow(1.9f) * 0.42f
            drawRect(color = RocketFlameCore.copy(alpha = veilAlpha), size = size)
        }
    }
}

internal fun DrawScope.drawHeavyLiftRocket(
    center: Offset,
    scaleFactor: Float,
    tiltDeg: Float,
    phase: Float,
    thrust: Float,
    hasBoosters: Boolean,
    alpha: Float,
    brushes: RocketCachedBrushes,
    paths: RocketScratchPaths
) {
    val u = 1.dp.toPx() * scaleFactor
    val flickerA = 0.88f + 0.18f * sin(phase * 78f)
    val flickerB = 0.90f + 0.15f * cos(phase * 114f + 0.8f)

    translate(center.x, center.y) {
        rotate(tiltDeg, pivot = Offset.Zero) {
            // Wide luminous thermal aura around the whole engine block
            drawScaledGlow(
                brush = brushes.unitFlameGlow,
                unitRadius = brushes.unitRadius,
                center = Offset(0f, 52f * u),
                radius = 96f * u * flickerA * thrust,
                alpha = 0.72f * alpha
            )
            drawScaledGlow(
                brush = brushes.unitGoldGlow,
                unitRadius = brushes.unitRadius,
                center = Offset(0f, 40f * u),
                radius = 52f * u * flickerB,
                alpha = 0.82f * alpha
            )

            // Main layered fluttering plasma flame
            val mainLen = (118f + 56f * thrust) * u * flickerA
            drawFlameTongue(paths.flame, 0f, 36f * u, 21f * u * flickerB, mainLen, RocketFlameCrimson.copy(alpha = 0.82f * alpha))
            drawFlameTongue(paths.flame, 0f, 36f * u, 15.5f * u, mainLen * 0.82f, RocketFlameAmber.copy(alpha = 0.94f * alpha))
            drawFlameTongue(paths.flame, 0f, 36f * u, 10.5f * u * flickerB, mainLen * 0.62f, RocketFlameGold.copy(alpha = 0.98f * alpha))
            drawFlameTongue(paths.flame, 0f, 36f * u, 6.0f * u, mainLen * 0.38f, RocketFlameCore.copy(alpha = alpha))

            // 5 glowing Mach shock diamonds dancing inside the exhaust plume
            for (d in 0 until 5) {
                val dy = (48f + d * 19f) * u * (0.94f + 0.06f * flickerB)
                val dr = (5.2f - d * 0.75f).coerceAtLeast(1.8f) * u
                val da = (0.92f - d * 0.14f) * alpha
                drawFourPointStar(
                    path = paths.star,
                    center = Offset(0f, dy),
                    outerRadius = dr,
                    color = lerp(RocketFlameCore, RocketVaporCyan, d * 0.14f).copy(alpha = da),
                    innerRatio = 0.44f
                )
            }

            // Twin slender side boosters (before stage separation)
            if (hasBoosters) {
                for (side in intArrayOf(-1, 1)) {
                    val bx = side * 19.5f * u
                    // Booster mini flame
                    val bLen = (62f + 26f * thrust) * u * flickerB
                    drawFlameTongue(paths.flame, bx, 36f * u, 7.2f * u, bLen, RocketFlameAmber.copy(alpha = 0.88f * alpha))
                    drawFlameTongue(paths.flame, bx, 36f * u, 4.0f * u, bLen * 0.56f, RocketFlameCore.copy(alpha = 0.95f * alpha))

                    // Booster nozzle
                    drawRect(
                        color = RocketNozzleDark.copy(alpha = alpha),
                        topLeft = Offset(bx - 3.6f * u, 31f * u),
                        size = Size(7.2f * u, 5.5f * u)
                    )
                    // Booster cylindrical body (lit/shaded)
                    drawRect(
                        color = (if (side < 0) RocketHullLight else RocketHullMid).copy(alpha = alpha),
                        topLeft = Offset(bx - 4.4f * u, -6f * u),
                        size = Size(8.8f * u, 37f * u)
                    )
                    drawRect(
                        color = RocketHullShadow.copy(alpha = 0.55f * alpha),
                        topLeft = Offset(bx + 0.8f * u, -6f * u),
                        size = Size(3.6f * u, 37f * u)
                    )
                    // Booster golden accent band
                    drawRect(
                        color = RocketAccentGold.copy(alpha = alpha),
                        topLeft = Offset(bx - 4.4f * u, 20f * u),
                        size = Size(8.8f * u, 3.2f * u)
                    )
                    // Booster pointed nose cone
                    paths.booster.rewind()
                    paths.booster.moveTo(bx, -17.5f * u)
                    paths.booster.quadraticTo(bx + 4.4f * u, -11f * u, bx + 4.4f * u, -6f * u)
                    paths.booster.lineTo(bx - 4.4f * u, -6f * u)
                    paths.booster.quadraticTo(bx - 4.4f * u, -11f * u, bx, -17.5f * u)
                    paths.booster.close()
                    drawPath(paths.booster, color = RocketAccentCoral.copy(alpha = alpha))

                    // Strut connector to core fuselage
                    drawLine(
                        color = RocketNozzleRim.copy(alpha = alpha),
                        start = Offset(bx - side * 4.4f * u, 4f * u),
                        end = Offset(side * 12.5f * u, 4f * u),
                        strokeWidth = 2f * u
                    )
                }
            }

            // Swept delta side fins
            for (side in intArrayOf(-1, 1)) {
                paths.fin.rewind()
                paths.fin.moveTo(side * 12.2f * u, 11f * u)
                paths.fin.quadraticTo(side * 25f * u, 20f * u, side * 24f * u, 36.5f * u)
                paths.fin.lineTo(side * 10.5f * u, 30f * u)
                paths.fin.close()
                drawPath(paths.fin, color = (if (side < 0) RocketAccentCoral else RocketAccentCoralDark).copy(alpha = alpha))
                // Bright gold leading-edge bevel
                drawLine(
                    color = RocketAccentGold.copy(alpha = 0.85f * alpha),
                    start = Offset(side * 12.6f * u, 11.8f * u),
                    end = Offset(side * 23.6f * u, 35.6f * u),
                    strokeWidth = 1.4f * u,
                    cap = StrokeCap.Round
                )
            }

            // Main flared titanium engine nozzle
            paths.booster.rewind()
            paths.booster.moveTo(-7.8f * u, 29f * u)
            paths.booster.lineTo(7.8f * u, 29f * u)
            paths.booster.lineTo(10.8f * u, 37.5f * u)
            paths.booster.lineTo(-10.8f * u, 37.5f * u)
            paths.booster.close()
            drawPath(paths.booster, color = RocketNozzleDark.copy(alpha = alpha))
            drawLine(
                color = RocketFlameGold.copy(alpha = 0.85f * alpha),
                start = Offset(-9.6f * u, 37.2f * u),
                end = Offset(9.6f * u, 37.2f * u),
                strokeWidth = 2.0f * u,
                cap = StrokeCap.Round
            )

            // Main aerodynamic fuselage (smooth ogive silhouette)
            paths.body.rewind()
            paths.body.moveTo(0f, -49f * u)
            paths.body.cubicTo(11f * u, -34f * u, 14f * u, -12f * u, 13.4f * u, 18f * u)
            paths.body.quadraticTo(13f * u, 26f * u, 9.5f * u, 30.5f * u)
            paths.body.lineTo(-9.5f * u, 30.5f * u)
            paths.body.quadraticTo(-13f * u, 26f * u, -13.4f * u, 18f * u)
            paths.body.cubicTo(-14f * u, -12f * u, -11f * u, -34f * u, 0f, -49f * u)
            paths.body.close()
            drawPath(paths.body, color = RocketHullLight.copy(alpha = alpha))

            // Right-side cylindrical metallic shading facet
            paths.shade.rewind()
            paths.shade.moveTo(0f, -49f * u)
            paths.shade.cubicTo(11f * u, -34f * u, 14f * u, -12f * u, 13.4f * u, 18f * u)
            paths.shade.quadraticTo(13f * u, 26f * u, 9.5f * u, 30.5f * u)
            paths.shade.lineTo(1.5f * u, 30.5f * u)
            paths.shade.cubicTo(4.2f * u, 8f * u, 3.8f * u, -20f * u, 0f, -49f * u)
            paths.shade.close()
            drawPath(paths.shade, color = RocketHullShadow.copy(alpha = 0.52f * alpha))

            // Crisp crimson-coral nose cone
            paths.nose.rewind()
            paths.nose.moveTo(0f, -49f * u)
            paths.nose.cubicTo(7.4f * u, -39f * u, 10.6f * u, -29f * u, 11.4f * u, -23f * u)
            paths.nose.lineTo(-11.4f * u, -23f * u)
            paths.nose.cubicTo(-10.6f * u, -29f * u, -7.4f * u, -39f * u, 0f, -49f * u)
            paths.nose.close()
            drawPath(paths.nose, color = RocketAccentCoral.copy(alpha = alpha))

            // Gold collar band below nose cone & dark titanium lower ring
            drawLine(
                color = RocketAccentGold.copy(alpha = alpha),
                start = Offset(-11.4f * u, -22.2f * u),
                end = Offset(11.4f * u, -22.2f * u),
                strokeWidth = 3.0f * u
            )
            drawLine(
                color = RocketNozzleDark.copy(alpha = alpha),
                start = Offset(-11.6f * u, 24.5f * u),
                end = Offset(11.6f * u, 24.5f * u),
                strokeWidth = 3.8f * u
            )

            // Subtle vertical specular highlight ribbon on lit left hull
            drawLine(
                color = Color.White.copy(alpha = 0.85f * alpha),
                start = Offset(-6.2f * u, -17f * u),
                end = Offset(-7.0f * u, 19f * u),
                strokeWidth = 2.2f * u,
                cap = StrokeCap.Round
            )

            // Glowing circular cockpit porthole
            val portCenter = Offset(0f, -5.5f * u)
            drawCircle(color = RocketNozzleDark.copy(alpha = alpha), radius = 7.4f * u, center = portCenter)
            drawCircle(color = RocketPortholeGlow.copy(alpha = alpha), radius = 5.4f * u, center = portCenter)
            drawCircle(
                color = RocketPortholeCore.copy(alpha = 0.92f * alpha),
                radius = 2.6f * u,
                center = Offset(portCenter.x - 1.4f * u, portCenter.y - 1.4f * u)
            )
            drawCircle(
                color = Color.White.copy(alpha = alpha),
                radius = 1.1f * u,
                center = Offset(portCenter.x + 1.8f * u, portCenter.y + 1.6f * u)
            )

            // Center vertical stabilizing fin
            paths.fin.rewind()
            paths.fin.moveTo(0f, 17f * u)
            paths.fin.lineTo(2.4f * u, 32f * u)
            paths.fin.lineTo(0f, 35.5f * u)
            paths.fin.lineTo(-2.4f * u, 32f * u)
            paths.fin.close()
            drawPath(paths.fin, color = RocketAccentCoralDark.copy(alpha = alpha))

            // Subtle needle antenna glint at tip
            drawFourPointStar(
                path = paths.star,
                center = Offset(0f, -50f * u),
                outerRadius = 6.5f * u * flickerB,
                color = RocketFlameCore.copy(alpha = 0.85f * alpha),
                innerRatio = 0.22f
            )
        }
    }
}

private fun DrawScope.drawFlameTongue(
    path: Path,
    cx: Float,
    topY: Float,
    halfW: Float,
    length: Float,
    color: Color
) {
    path.rewind()
    path.moveTo(cx - halfW * 0.62f, topY)
    path.cubicTo(
        cx - halfW * 1.18f, topY + length * 0.28f,
        cx - halfW * 0.42f, topY + length * 0.72f,
        cx, topY + length
    )
    path.cubicTo(
        cx + halfW * 0.42f, topY + length * 0.72f,
        cx + halfW * 1.18f, topY + length * 0.28f,
        cx + halfW * 0.62f, topY
    )
    path.close()
    drawPath(path, color = color)
}

private fun DrawScope.drawFireworkBurst(
    burst: FireworkBurstSeed,
    bt: Float,
    overallFade: Float,
    brushes: RocketCachedBrushes,
    paths: RocketScratchPaths
) {
    val center = Offset(size.width * burst.xFrac, size.height * burst.yFrac)
    val maxR = burst.radiusDp.dp.toPx()
    val eased = 1f - (1f - bt).pow(2.55f)
    val fade = (1f - bt).pow(1.45f) * overallFade
    if (fade <= 0.008f) return

    // Luminous burst flash core
    val glowBrush = when (burst.glowKind) {
        0 -> brushes.unitGoldGlow
        1 -> brushes.unitCyanGlow
        2 -> brushes.unitRoseGlow
        else -> brushes.unitVioletGlow
    }
    if (bt < 0.36f) {
        val coreA = (1f - bt / 0.36f).pow(1.6f) * 0.86f * overallFade
        drawScaledGlow(glowBrush, brushes.unitRadius, center, maxR * (0.28f + 0.68f * (bt / 0.36f)), coreA)
    }

    // Expanding delicate halo ring
    if (bt < 0.55f) {
        val rt = bt / 0.55f
        drawCircle(
            color = burst.primaryColor.copy(alpha = (1f - rt).pow(1.8f) * 0.48f * overallFade),
            radius = maxR * (0.18f + 0.76f * (1f - (1f - rt).pow(2.2f))),
            center = center,
            style = Stroke(width = (2.2f * (1f - rt * 0.65f)).dp.toPx())
        )
    }

    // Graceful willow-drooping trails with twinkling 4-point star tips
    val gravity = 46.dp.toPx() * bt * bt
    val cosOff = cos(burst.angleOffset)
    val sinOff = sin(burst.angleOffset)
    val tailSpan = (0.34f * (1f - bt * 0.55f)).coerceAtLeast(0.08f)
    val tailEased = (eased - tailSpan).coerceAtLeast(0f)
    val tailGravity = gravity * (tailEased / eased.coerceAtLeast(0.01f)).pow(1.6f)

    val count = burst.rayCount.coerceAtMost(FIREWORK_RAYS.size)
    for (i in 0 until count) {
        val ray = FIREWORK_RAYS[i]
        val rx = ray.cosA * cosOff - ray.sinA * sinOff
        val ry = ray.sinA * cosOff + ray.cosA * sinOff
        val dist = maxR * ray.speedMul * eased
        val tailDist = maxR * ray.speedMul * tailEased
        val hx = center.x + rx * dist
        val hy = center.y + ry * dist + gravity
        val tx = center.x + rx * tailDist
        val ty = center.y + ry * tailDist + tailGravity
        val col = if (ray.useSecondary) burst.secondaryColor else burst.primaryColor
        val shimmer = if (bt > 0.48f) 0.55f + 0.45f * sin(bt * 42f + i * 2.1f) else 1f
        val a = (fade * shimmer).coerceIn(0f, 1f)
        drawLine(
            color = col.copy(alpha = a * 0.88f),
            start = Offset(tx, ty),
            end = Offset(hx, hy),
            strokeWidth = (2.1f * ray.widthMul * (1f - bt * 0.48f)).dp.toPx(),
            cap = StrokeCap.Round
        )
        if (ray.isTipStar) {
            drawFourPointStar(
                path = paths.star,
                center = Offset(hx, hy),
                outerRadius = (4.2f * ray.widthMul * (1.1f - bt * 0.45f)).dp.toPx(),
                color = RocketFlameCore.copy(alpha = a),
                innerRatio = 0.25f
            )
        } else {
            drawCircle(
                color = RocketFlameCore.copy(alpha = a * 0.92f),
                radius = (1.5f * ray.widthMul * (1f - bt * 0.4f)).dp.toPx(),
                center = Offset(hx, hy)
            )
        }
    }
}

private fun DrawScope.drawAuroraCurtain(
    path: Path,
    phase: Float,
    yFrac: Float,
    ampPx: Float,
    bandPx: Float,
    color: Color,
    alpha: Float,
    seed: Float
) {
    val baseY = size.height * yFrac
    val steps = 16
    val dx = size.width / steps
    path.rewind()
    for (i in 0..steps) {
        val x = i * dx
        val u = i.toFloat() / steps
        val y = baseY +
            sin(u * PI * 2.0 + phase * 0.9f + seed).toFloat() * ampPx +
            cos(u * PI * 3.2 - phase * 0.6f + seed * 1.4f).toFloat() * (ampPx * 0.35f)
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    drawPath(
        path = path,
        color = color.copy(alpha = alpha * 0.42f),
        style = Stroke(width = bandPx, cap = StrokeCap.Round)
    )
    drawPath(
        path = path,
        color = lerp(color, RocketFlameCore, 0.35f).copy(alpha = alpha * 0.72f),
        style = Stroke(width = bandPx * 0.36f, cap = StrokeCap.Round)
    )
}

private fun DrawScope.drawLaunchRing(
    center: Offset,
    t: Float,
    start: Float,
    duration: Float,
    fromR: Float,
    toR: Float,
    strokePx: Float,
    color: Color,
    peakAlpha: Float
) {
    val w = ((t - start) / duration).coerceIn(0f, 1f)
    if (w > 0f && w < 1f) {
        val eased = 1f - (1f - w).pow(2.4f)
        drawCircle(
            color = color.copy(alpha = (1f - w).pow(1.65f) * peakAlpha),
            radius = fromR + (toR - fromR) * eased,
            center = center,
            style = Stroke(width = (strokePx * (1f - w * 0.68f)).coerceAtLeast(0.8f))
        )
    }
}
