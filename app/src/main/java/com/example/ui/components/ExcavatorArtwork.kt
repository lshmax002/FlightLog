package com.example.ui.components

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.dp
import com.example.ui.theme.ExcavatorAmber
import com.example.ui.theme.ExcavatorBronze
import com.example.ui.theme.ExcavatorCabDark
import com.example.ui.theme.ExcavatorCabGlass
import com.example.ui.theme.ExcavatorSoilGold
import com.example.ui.theme.ExcavatorYellow
import com.example.ui.theme.GeyserPrismPink
import com.example.ui.theme.GeyserWaterAqua
import com.example.ui.theme.GeyserWaterCore
import com.example.ui.theme.GeyserWaterLight
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

private const val DIG_PARTICLE_COUNT = 24

private data class DigParticleSeed(
    val angleRad: Float,
    val speedDp: Float,
    val gravityDp: Float,
    val sizeDp: Float,
    val spawnDelay: Float,
    val lifeSpan: Float,
    val kind: Int // 0 = crystal diamond star, 1 = amber gem, 2 = water dewdrop, 3 = sakura petal dot
)

private val DIG_PARTICLE_SEEDS: List<DigParticleSeed> = run {
    val rng = Random(880520)
    List(DIG_PARTICLE_COUNT) { idx ->
        val spread = (-1.18f + (idx.toFloat() / (DIG_PARTICLE_COUNT - 1)) * 2.36f)
        val jitter = (rng.nextFloat() - 0.5f) * 0.24f
        DigParticleSeed(
            angleRad = -PI.toFloat() / 2f + spread * 0.85f + jitter,
            speedDp = 78f + rng.nextFloat() * 88f,
            gravityDp = 120f + rng.nextFloat() * 75f,
            sizeDp = 3.2f + rng.nextFloat() * 4.4f,
            spawnDelay = rng.nextFloat() * 0.14f,
            lifeSpan = 0.58f + rng.nextFloat() * 0.30f,
            kind = idx % 4
        )
    }
}

/**
 * Draws an articulated, glossy bright-yellow/amber miniature excavator centered around [center].
 * Used inside the Female mode dial button, digging choreography, and crystal geyser overlay.
 */
fun DrawScope.drawVectorExcavator(
    center: Offset,
    scalePx: Float,
    boomAngleDeg: Float = -38f,
    stickAngleDeg: Float = 66f,
    bucketAngleDeg: Float = 54f,
    treadPhase: Float = 0f,
    beaconGlow: Float = 0f,
    flipHorizontal: Boolean = false,
    path: Path
) {
    val u = scalePx / 48f
    withTransform({
        translate(left = center.x, top = center.y)
        if (flipHorizontal) {
            scale(scaleX = -1f, scaleY = 1f, pivot = Offset.Zero)
        }
    }) {
        // Ground contact shadow
        drawOval(
            color = Color.Black.copy(alpha = 0.22f),
            topLeft = Offset(-20f * u, 13.5f * u),
            size = Size(34f * u, 4.5f * u)
        )

        // Caterpillar tracks
        drawRoundRect(
            color = ExcavatorCabDark,
            topLeft = Offset(-18.5f * u, 7.5f * u),
            size = Size(29f * u, 8.2f * u),
            cornerRadius = CornerRadius(4.1f * u, 4.1f * u)
        )
        drawRoundRect(
            color = Color.White.copy(alpha = 0.18f),
            topLeft = Offset(-18.5f * u, 7.5f * u),
            size = Size(29f * u, 8.2f * u),
            cornerRadius = CornerRadius(4.1f * u, 4.1f * u),
            style = Stroke(width = (1.1f * u).coerceAtLeast(1f))
        )
        // Roller wheels
        for (i in 0..3) {
            val wx = -14f * u + i * 6.6f * u
            val phaseShift = sin((treadPhase * PI * 2.0 + i * 0.9)).toFloat() * 0.45f * u
            drawCircle(
                color = ExcavatorAmber.copy(alpha = 0.85f),
                radius = 2.0f * u,
                center = Offset(wx + phaseShift * 0.4f, 11.6f * u)
            )
            drawCircle(
                color = ExcavatorCabDark,
                radius = 0.9f * u,
                center = Offset(wx + phaseShift * 0.4f, 11.6f * u)
            )
        }

        // Turntable base
        drawRoundRect(
            color = ExcavatorBronze,
            topLeft = Offset(-12f * u, 5.2f * u),
            size = Size(16f * u, 3f * u),
            cornerRadius = CornerRadius(1.2f * u, 1.2f * u)
        )

        // Articulated Boom + Stick + Bucket anchored on front of cab
        val boomPivot = Offset(2.5f * u, 0.5f * u)
        val boomLen = 18.5f * u
        val stickLen = 14.5f * u
        withTransform({
            translate(left = boomPivot.x, top = boomPivot.y)
            rotate(degrees = boomAngleDeg, pivot = Offset.Zero)
        }) {
            // Hydraulic piston rod
            drawLine(
                color = Color.White.copy(alpha = 0.72f),
                start = Offset(1f * u, 3.8f * u),
                end = Offset(boomLen * 0.56f, 1.6f * u),
                strokeWidth = (1.5f * u).coerceAtLeast(1f),
                cap = StrokeCap.Round
            )
            // Boom body
            drawLine(
                color = ExcavatorBronze,
                start = Offset.Zero,
                end = Offset(boomLen, 0f),
                strokeWidth = (5.4f * u).coerceAtLeast(2.2f),
                cap = StrokeCap.Round
            )
            drawLine(
                color = ExcavatorYellow,
                start = Offset.Zero,
                end = Offset(boomLen, 0f),
                strokeWidth = (3.8f * u).coerceAtLeast(1.8f),
                cap = StrokeCap.Round
            )
            drawLine(
                color = ExcavatorSoilGold.copy(alpha = 0.75f),
                start = Offset(2f * u, -0.9f * u),
                end = Offset(boomLen - 2f * u, -0.9f * u),
                strokeWidth = (0.9f * u).coerceAtLeast(0.7f),
                cap = StrokeCap.Round
            )
            drawCircle(
                color = ExcavatorCabDark,
                radius = 1.9f * u,
                center = Offset(boomLen, 0f)
            )

            // Dipper Stick
            withTransform({
                translate(left = boomLen, top = 0f)
                rotate(degrees = stickAngleDeg, pivot = Offset.Zero)
            }) {
                drawLine(
                    color = ExcavatorBronze,
                    start = Offset.Zero,
                    end = Offset(stickLen, 0f),
                    strokeWidth = (4.2f * u).coerceAtLeast(2f),
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = ExcavatorAmber,
                    start = Offset.Zero,
                    end = Offset(stickLen, 0f),
                    strokeWidth = (2.8f * u).coerceAtLeast(1.5f),
                    cap = StrokeCap.Round
                )
                drawCircle(
                    color = ExcavatorCabDark,
                    radius = 1.6f * u,
                    center = Offset(stickLen, 0f)
                )

                // Sculpted Bucket with gleaming teeth
                withTransform({
                    translate(left = stickLen, top = 0f)
                    rotate(degrees = bucketAngleDeg, pivot = Offset.Zero)
                }) {
                    path.rewind()
                    path.moveTo(-1.2f * u, -2.0f * u)
                    path.lineTo(6.4f * u, -1.8f * u)
                    path.quadraticTo(9.2f * u, 2.2f * u, 5.2f * u, 6.2f * u)
                    path.lineTo(-0.8f * u, 5.4f * u)
                    path.quadraticTo(-2.6f * u, 2.0f * u, -1.2f * u, -2.0f * u)
                    path.close()
                    drawPath(path = path, color = ExcavatorYellow)
                    drawPath(
                        path = path,
                        color = ExcavatorBronze,
                        style = Stroke(width = (1.1f * u).coerceAtLeast(0.8f), join = StrokeJoin.Round)
                    )
                    // Bucket teeth
                    for (t in 0..2) {
                        val ty = 1.4f * u + t * 1.9f * u
                        drawLine(
                            color = ExcavatorSoilGold,
                            start = Offset(6.2f * u - t * 0.5f * u, ty),
                            end = Offset(9.2f * u - t * 0.6f * u, ty + 0.8f * u),
                            strokeWidth = (1.2f * u).coerceAtLeast(0.9f),
                            cap = StrokeCap.Round
                        )
                    }
                }
            }
        }

        // Main Cab body (rounded bright yellow/amber shell)
        val bodyBrush = Brush.verticalGradient(
            colors = listOf(ExcavatorYellow, ExcavatorAmber),
            startY = -10f * u,
            endY = 6.2f * u
        )
        path.rewind()
        path.moveTo(-17f * u, 5.8f * u)
        path.lineTo(-17f * u, -2.4f * u)
        path.quadraticTo(-17f * u, -5.2f * u, -13.5f * u, -5.2f * u)
        path.lineTo(-7.2f * u, -5.2f * u)
        path.lineTo(-5.0f * u, -11.6f * u)
        path.quadraticTo(-4.4f * u, -13.2f * u, -2.4f * u, -13.2f * u)
        path.lineTo(4.0f * u, -13.2f * u)
        path.quadraticTo(6.2f * u, -13.2f * u, 6.8f * u, -10.8f * u)
        path.lineTo(8.5f * u, 5.8f * u)
        path.close()
        drawPath(path = path, brush = bodyBrush)
        drawPath(
            path = path,
            color = ExcavatorBronze.copy(alpha = 0.72f),
            style = Stroke(width = (1.1f * u).coerceAtLeast(0.8f), join = StrokeJoin.Round)
        )

        // Cab glass window
        path.rewind()
        path.moveTo(-4.2f * u, -5.0f * u)
        path.lineTo(-2.6f * u, -10.8f * u)
        path.lineTo(3.8f * u, -10.8f * u)
        path.lineTo(5.2f * u, -5.0f * u)
        path.close()
        drawPath(
            path = path,
            brush = Brush.linearGradient(
                colors = listOf(ExcavatorCabGlass.copy(alpha = 0.95f), GeyserWaterAqua.copy(alpha = 0.72f))
            )
        )
        // Diagonal window reflection highlight
        drawLine(
            color = Color.White.copy(alpha = 0.78f),
            start = Offset(-1.2f * u, -9.8f * u),
            end = Offset(1.2f * u, -6.0f * u),
            strokeWidth = (1.2f * u).coerceAtLeast(0.8f),
            cap = StrokeCap.Round
        )

        // Warning counterweight stripe
        drawRoundRect(
            color = ExcavatorCabDark.copy(alpha = 0.85f),
            topLeft = Offset(-15.5f * u, -2.0f * u),
            size = Size(5.6f * u, 3.0f * u),
            cornerRadius = CornerRadius(1.0f * u, 1.0f * u)
        )

        // Cute tiny roof beacon with pulsing warm halo
        val beaconCenter = Offset(-0.2f * u, -14.8f * u)
        if (beaconGlow > 0.01f) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        ExcavatorSoilGold.copy(alpha = 0.85f * beaconGlow),
                        ExcavatorAmber.copy(alpha = 0.35f * beaconGlow),
                        Color.Transparent
                    ),
                    center = beaconCenter,
                    radius = 7.5f * u * (0.7f + 0.4f * beaconGlow)
                ),
                radius = 7.5f * u * (0.7f + 0.4f * beaconGlow),
                center = beaconCenter
            )
        }
        drawCircle(
            color = if (beaconGlow > 0.25f) ExcavatorSoilGold else ExcavatorAmber,
            radius = 1.6f * u,
            center = beaconCenter
        )
    }
}

/**
 * Silky-smooth celebratory digging choreography for Female mode:
 * emits pink-and-amber shockwaves, shimmering crystal shards, golden soil sparks,
 * and dreamy spring dewdrop particles bursting cleanly from the dial bucket point.
 */
fun DrawScope.drawExcavatorDigChoreography(
    t: Float,
    primary: Color,
    secondary: Color,
    bright: Color,
    flashCoreBrush: Brush,
    flashR: Float,
    badgeAuraBrush: Brush?,
    badgeAuraR: Float,
    starPath: Path
) {
    val clamped = t.coerceIn(0f, 1f)
    val center = Offset(size.width / 2f, size.height / 2f)
    val maxR = size.minDimension * 0.50f
    val scoopOrigin = Offset(center.x + 18.dp.toPx(), center.y + 8.dp.toPx())

    // Soft rose-gold + crystal flash right at shovel impact
    val flashWindow = when {
        clamped < 0.14f -> (clamped / 0.14f)
        clamped < 0.50f -> (1f - (clamped - 0.14f) / 0.36f).pow(1.6f)
        else -> 0f
    }
    if (flashWindow > 0.01f) {
        withTransform({ translate(left = scoopOrigin.x, top = scoopOrigin.y) }) {
            drawCircle(
                brush = flashCoreBrush,
                radius = flashR * (0.65f + 0.48f * clamped),
                center = Offset.Zero,
                alpha = flashWindow * 0.72f
            )
        }
    }

    // Dual dreamy sakura & crystal shockwave arcs
    drawDigRipple(center, maxR, clamped, 0.02f, 0.62f, primary, 3.0.dp.toPx(), 0.75f)
    drawDigRipple(center, maxR, clamped, 0.11f, 0.64f, GeyserWaterAqua, 2.2.dp.toPx(), 0.68f)
    drawDigRipple(center, maxR, clamped, 0.20f, 0.66f, ExcavatorYellow, 1.4.dp.toPx(), 0.56f)

    // Luminous rising "+1" aura halo
    if (badgeAuraBrush != null && clamped in 0.06f..0.82f) {
        val u = ((clamped - 0.06f) / 0.76f).coerceIn(0f, 1f)
        val a = when {
            u < 0.2f -> u / 0.2f
            u > 0.65f -> (1f - (u - 0.65f) / 0.35f).coerceIn(0f, 1f)
            else -> 1f
        }
        val lift = (-12f - 84f * (1f - (1f - u).pow(2.2f))).dp.toPx()
        withTransform({ translate(left = center.x, top = center.y + lift) }) {
            drawCircle(brush = badgeAuraBrush, radius = badgeAuraR, center = Offset.Zero, alpha = a * 0.8f)
        }
    }

    // 24 ballistic sparkling particles (diamond stars, amber gems, crystal water drops, sakura dots)
    for (seed in DIG_PARTICLE_SEEDS) {
        val local = ((clamped - seed.spawnDelay) / seed.lifeSpan)
        if (local <= 0f || local >= 1f) continue
        val easeAlpha = when {
            local < 0.14f -> local / 0.14f
            else -> (1f - (local - 0.14f) / 0.86f).pow(1.45f)
        }
        val vx = cos(seed.angleRad) * seed.speedDp.dp.toPx()
        val vy = sin(seed.angleRad) * seed.speedDp.dp.toPx()
        val px = scoopOrigin.x + vx * local
        val py = scoopOrigin.y + vy * local + 0.5f * seed.gravityDp.dp.toPx() * local * local
        val r = seed.sizeDp.dp.toPx() * (0.75f + 0.35f * sin(local * PI).toFloat())

        when (seed.kind) {
            0 -> {
                drawFourPointStar(
                    path = starPath,
                    center = Offset(px, py),
                    outerRadius = r * 1.35f,
                    color = GeyserWaterCore.copy(alpha = easeAlpha * 0.96f)
                )
                drawFourPointStar(
                    path = starPath,
                    center = Offset(px, py),
                    outerRadius = r * 0.72f,
                    color = GeyserPrismPink.copy(alpha = easeAlpha)
                )
            }
            1 -> {
                drawFourPointStar(
                    path = starPath,
                    center = Offset(px, py),
                    outerRadius = r * 1.15f,
                    color = ExcavatorYellow.copy(alpha = easeAlpha * 0.92f),
                    innerRatio = 0.42f
                )
            }
            2 -> {
                drawCircle(
                    color = GeyserWaterLight.copy(alpha = easeAlpha * 0.55f),
                    radius = r * 1.15f,
                    center = Offset(px, py)
                )
                drawCircle(
                    color = GeyserWaterCore.copy(alpha = easeAlpha * 0.95f),
                    radius = r * 0.55f,
                    center = Offset(px, py)
                )
            }
            else -> {
                drawCircle(
                    color = primary.copy(alpha = easeAlpha * 0.88f),
                    radius = r * 0.78f,
                    center = Offset(px, py)
                )
                drawCircle(
                    color = bright.copy(alpha = easeAlpha * 0.72f),
                    radius = r * 0.36f,
                    center = Offset(px, py)
                )
            }
        }
    }

    // Extra subtle crown sparkle near top of arc
    if (clamped in 0.22f..0.78f) {
        val u = (clamped - 0.22f) / 0.56f
        val tw = sin(u * PI).toFloat()
        drawFourPointStar(
            path = starPath,
            center = Offset(center.x - 30.dp.toPx(), center.y - 36.dp.toPx() - u * 18.dp.toPx()),
            outerRadius = 7.dp.toPx() * tw,
            color = secondary.copy(alpha = tw * 0.88f)
        )
    }
}

private fun DrawScope.drawDigRipple(
    center: Offset,
    maxR: Float,
    t: Float,
    start: Float,
    duration: Float,
    color: Color,
    strokePx: Float,
    peakAlpha: Float
) {
    val u = ((t - start) / duration).coerceIn(0f, 1f)
    if (u <= 0f || u >= 1f) return
    val eased = 1f - (1f - u).pow(3)
    drawCircle(
        color = color.copy(alpha = (1f - u).pow(1.4f) * peakAlpha),
        radius = (maxR * (0.48f + 0.52f * eased)).coerceAtLeast(1f),
        center = center,
        style = Stroke(width = (strokePx * (1f - u * 0.55f)).coerceAtLeast(0.8f))
    )
}
