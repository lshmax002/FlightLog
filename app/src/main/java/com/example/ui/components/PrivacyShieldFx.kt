package com.example.ui.components

import androidx.compose.runtime.Immutable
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
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

internal const val SHIELD_UNIT_GLOW_RADIUS = 256f

private const val TWO_PI = (PI * 2.0).toFloat()
private const val DEG_TO_RAD = (PI / 180.0).toFloat()

@Immutable
internal data class ShieldStarSeed(
    val xFrac: Float,
    val yFrac: Float,
    val radiusDp: Float,
    val phase: Float,
    val speed: Float,
    val isDiamond: Boolean,
    val pullWeight: Float,
    val swirlSign: Float,
    val tintBucket: Int
)

@Immutable
internal data class ShieldBurstSeed(
    val cosA: Float,
    val sinA: Float,
    val baseAngleDeg: Float,
    val distanceFrac: Float,
    val radiusDp: Float,
    val spinDeg: Float,
    val delay: Float,
    val kind: Int, // 0 = diamond star, 1 = light streak, 2 = luminous mote
    val tintBucket: Int
)

@Immutable
internal data class ShieldPalette(
    val isDark: Boolean,
    val primary: Color,
    val secondary: Color,
    val tertiary: Color,
    val starlight: Color,
    val primaryGlowBrush: Brush,
    val secondaryGlowBrush: Brush,
    val tertiaryGlowBrush: Brush,
    val flashGlowBrush: Brush,
    val sweepBrush: Brush,
    val counterSweepBrush: Brush,
    val progressArcBrush: Brush
)

internal fun createShieldPalette(
    isDark: Boolean,
    primary: Color,
    secondary: Color,
    tertiary: Color
): ShieldPalette {
    val starlight = lerp(primary, Color.White, if (isDark) 0.88f else 0.94f)
    val warmGold = lerp(tertiary, Color.White, if (isDark) 0.34f else 0.18f)
    return ShieldPalette(
        isDark = isDark,
        primary = primary,
        secondary = secondary,
        tertiary = tertiary,
        starlight = starlight,
        primaryGlowBrush = Brush.radialGradient(
            colorStops = arrayOf(
                0.0f to primary.copy(alpha = 0.62f),
                0.42f to primary.copy(alpha = 0.24f),
                1.0f to Color.Transparent
            ),
            center = Offset.Zero,
            radius = SHIELD_UNIT_GLOW_RADIUS
        ),
        secondaryGlowBrush = Brush.radialGradient(
            colorStops = arrayOf(
                0.0f to secondary.copy(alpha = 0.54f),
                0.45f to secondary.copy(alpha = 0.18f),
                1.0f to Color.Transparent
            ),
            center = Offset.Zero,
            radius = SHIELD_UNIT_GLOW_RADIUS
        ),
        tertiaryGlowBrush = Brush.radialGradient(
            colorStops = arrayOf(
                0.0f to warmGold.copy(alpha = 0.72f),
                0.38f to tertiary.copy(alpha = 0.26f),
                1.0f to Color.Transparent
            ),
            center = Offset.Zero,
            radius = SHIELD_UNIT_GLOW_RADIUS
        ),
        flashGlowBrush = Brush.radialGradient(
            colorStops = arrayOf(
                0.0f to Color.White.copy(alpha = 0.96f),
                0.28f to starlight.copy(alpha = 0.72f),
                0.62f to secondary.copy(alpha = 0.24f),
                1.0f to Color.Transparent
            ),
            center = Offset.Zero,
            radius = SHIELD_UNIT_GLOW_RADIUS
        ),
        sweepBrush = Brush.sweepGradient(
            colorStops = arrayOf(
                0.0f to Color.Transparent,
                0.64f to Color.Transparent,
                0.90f to primary.copy(alpha = 0.44f),
                0.985f to secondary.copy(alpha = 0.76f),
                1.0f to Color.Transparent
            ),
            center = Offset.Zero
        ),
        counterSweepBrush = Brush.sweepGradient(
            colorStops = arrayOf(
                0.0f to Color.Transparent,
                0.76f to Color.Transparent,
                0.94f to tertiary.copy(alpha = 0.34f),
                0.99f to starlight.copy(alpha = 0.62f),
                1.0f to Color.Transparent
            ),
            center = Offset.Zero
        ),
        progressArcBrush = Brush.sweepGradient(
            colorStops = arrayOf(
                0.0f to primary,
                0.04f to primary,
                0.44f to secondary,
                0.82f to tertiary,
                0.965f to starlight,
                1.0f to primary
            ),
            center = Offset.Zero
        )
    )
}

internal val SHIELD_STAR_SEEDS: List<ShieldStarSeed> = List(38) { i ->
    // Golden-angle Vogel distribution keeps stars airy and evenly separated without overlap.
    val frac = (i + 0.5f) / 38f
    val r = 0.20f + 0.39f * sqrt(frac)
    val angle = i * 2.3999632f + 0.37f
    val x = (0.5f + cos(angle) * r * 1.12f).coerceIn(0.05f, 0.95f)
    val y = (0.46f + sin(angle) * r * 1.24f).coerceIn(0.06f, 0.93f)
    ShieldStarSeed(
        xFrac = x,
        yFrac = y,
        radiusDp = when {
            i % 7 == 0 -> 3.6f
            i % 3 == 0 -> 2.1f
            else -> 1.4f
        },
        phase = (i * 1.73f) % TWO_PI,
        speed = 0.85f + (i % 5) * 0.24f,
        isDiamond = i % 5 == 0,
        pullWeight = 0.42f + (i % 6) * 0.085f,
        swirlSign = if (i % 2 == 0) 1f else -1f,
        tintBucket = i % 4
    )
}

internal val SHIELD_BURST_SEEDS: List<ShieldBurstSeed> = List(36) { i ->
    val jitter = ((i * 37) % 11 - 5) * 1.35f
    val angleDeg = i * (360f / 36f) + jitter
    val rad = angleDeg * DEG_TO_RAD
    ShieldBurstSeed(
        cosA = cos(rad),
        sinA = sin(rad),
        baseAngleDeg = angleDeg,
        distanceFrac = 0.54f + (i % 7) * 0.11f,
        radiusDp = when (i % 3) {
            0 -> 5.2f + (i % 2) * 1.8f
            1 -> 2.8f + (i % 3) * 0.9f
            else -> 2.1f + (i % 4) * 0.65f
        },
        spinDeg = (if (i % 2 == 0) 1f else -1f) * (95f + (i % 5) * 38f),
        delay = (i % 6) * 0.022f,
        kind = i % 3,
        tintBucket = i % 4
    )
}

private fun ShieldPalette.pickTint(bucket: Int): Color = when (bucket) {
    0 -> starlight
    1 -> primary
    2 -> secondary
    else -> tertiary
}

internal fun DrawScope.drawScaledGlow(
    brush: Brush,
    center: Offset,
    radius: Float,
    alpha: Float
) {
    if (radius <= 0.5f || alpha <= 0.004f) return
    val factor = radius / SHIELD_UNIT_GLOW_RADIUS
    translate(center.x, center.y) {
        scale(factor, factor, pivot = Offset.Zero) {
            drawCircle(
                brush = brush,
                radius = SHIELD_UNIT_GLOW_RADIUS,
                center = Offset.Zero,
                alpha = alpha.coerceIn(0f, 1f)
            )
        }
    }
}

/**
 * Draws the veil's internal aurora clouds, twinkling starfield (which gently streams inward
 * during long-press charge), calibrated dual-ring aviation astrolabe, and fingertip ripple.
 * Rendered inside the offscreen aperture-masked backdrop layer so the opening iris parts it cleanly.
 */
internal fun DrawScope.drawShieldVeilAtmosphere(
    palette: ShieldPalette,
    emblemCenter: Offset,
    hold: Float,
    sweepDeg: Float,
    counterDeg: Float,
    breathe: Float,
    twinklePhase: Float,
    touchOrigin: Offset,
    touchAlpha: Float,
    starPath: Path,
    tetherPath: Path
) {
    val isDark = palette.isDark
    val minDim = size.minDimension
    val driftX = sin(twinklePhase) * minDim * 0.10f
    val driftY = cos(twinklePhase * 0.7f) * size.height * 0.045f

    // 1. Slow-drifting aurora clouds warming & intensifying during hold
    val auroraScale = 1f + hold * 0.22f
    val auroraAlpha = (if (isDark) 0.34f else 0.22f) + hold * (if (isDark) 0.28f else 0.16f)
    drawScaledGlow(
        brush = palette.primaryGlowBrush,
        center = Offset(size.width * 0.26f + driftX, size.height * 0.24f + driftY),
        radius = minDim * 0.72f * auroraScale,
        alpha = auroraAlpha
    )
    drawScaledGlow(
        brush = palette.secondaryGlowBrush,
        center = Offset(size.width * 0.78f - driftX * 0.8f, size.height * 0.68f - driftY),
        radius = minDim * 0.68f * auroraScale,
        alpha = auroraAlpha * 0.88f
    )
    if (hold > 0.02f) {
        drawScaledGlow(
            brush = palette.tertiaryGlowBrush,
            center = emblemCenter,
            radius = minDim * (0.28f + 0.36f * hold),
            alpha = hold.pow(1.35f) * (if (isDark) 0.56f else 0.34f)
        )
    }

    // 2. Twinkling celestial starfield converging gracefully toward the emblem on hold
    val pull = hold.pow(1.75f)
    val baseStarAlpha = if (isDark) 0.86f else 0.52f
    for (seed in SHIELD_STAR_SEEDS) {
        val homeX = seed.xFrac * size.width
        val homeY = seed.yFrac * size.height
        val dx = emblemCenter.x - homeX
        val dy = emblemCenter.y - homeY
        val p = (pull * seed.pullWeight).coerceIn(0f, 0.88f)
        // Subtle spiral bend adds elegance instead of rigid straight-line collapse
        val swirl = sin(p * PI.toFloat()) * 0.14f * seed.swirlSign
        val cx = homeX + dx * p - dy * swirl
        val cy = homeY + dy * p + dx * swirl
        val twinkle = 0.42f + 0.58f * (0.5f + 0.5f * sin(twinklePhase * seed.speed + seed.phase))
        val alpha = (baseStarAlpha * twinkle * (1f - p * 0.45f) + hold * 0.18f).coerceIn(0f, 1f)
        val tint = if (isDark) {
            palette.pickTint(seed.tintBucket).copy(alpha = alpha)
        } else {
            lerp(palette.primary, palette.tertiary, (seed.tintBucket % 2) * 0.55f).copy(alpha = alpha)
        }

        if (hold > 0.10f) {
            val tailP = (p - 0.09f * hold).coerceAtLeast(0f)
            val tailSwirl = sin(tailP * PI.toFloat()) * 0.14f * seed.swirlSign
            val tx = homeX + dx * tailP - dy * tailSwirl
            val ty = homeY + dy * tailP + dx * tailSwirl
            drawLine(
                color = tint.copy(alpha = alpha * hold * 0.52f),
                start = Offset(tx, ty),
                end = Offset(cx, cy),
                strokeWidth = (seed.radiusDp * 0.58f).dp.toPx(),
                cap = StrokeCap.Round
            )
        }

        val rPx = seed.radiusDp.dp.toPx() * (0.85f + 0.35f * twinkle)
        if (seed.isDiamond) {
            drawFourPointStar(starPath, Offset(cx, cy), rPx * 1.45f, tint)
        } else {
            drawCircle(color = tint, radius = rPx, center = Offset(cx, cy))
        }
    }

    // 3. Calibrated aviation astrolabe rings that gently tighten and brighten on hold
    val squeeze = 1f - hold * 0.09f
    val ringTint = lerp(palette.primary, palette.secondary, hold * 0.65f)
    val baseR = minDim * 0.25f * squeeze
    for (i in 1..4) {
        val pulse = if (i % 2 == 1) breathe else (2f - breathe)
        val r = baseR * (0.68f + i * 0.34f) * (1f + (pulse - 1f) * (1f - hold * 0.45f))
        val a = ((if (isDark) 0.18f else 0.16f) / i) + hold * (0.09f / i)
        drawCircle(
            color = ringTint.copy(alpha = a.coerceIn(0f, 0.55f)),
            radius = r,
            center = emblemCenter,
            style = Stroke(width = (if (i == 2) 1.5f else 1.0f).dp.toPx())
        )
    }

    // Outer degree ticks (60 crisp ticks, 12 major compass marks)
    val tickRingR = (88.dp.toPx() + minDim * 0.06f) * squeeze
    val tickAlpha = (if (isDark) 0.30f else 0.26f) + hold * 0.36f
    val tickColor = lerp(palette.primary, palette.tertiary, hold * 0.72f)
    val acceleratedSweep = sweepDeg + hold * hold * 190f
    translate(emblemCenter.x, emblemCenter.y) {
        rotate(acceleratedSweep * 0.45f, pivot = Offset.Zero) {
            val minorLen = 4.5.dp.toPx()
            val majorLen = 9.5.dp.toPx()
            val minorW = 1.dp.toPx()
            val majorW = 1.7.dp.toPx()
            for (i in 0 until 60) {
                val isMajor = i % 5 == 0
                val rad = i * 6f * DEG_TO_RAD
                val ca = cos(rad)
                val sa = sin(rad)
                val inner = tickRingR - (if (isMajor) majorLen else minorLen)
                drawLine(
                    color = tickColor.copy(alpha = if (isMajor) tickAlpha else tickAlpha * 0.48f),
                    start = Offset(ca * inner, sa * inner),
                    end = Offset(ca * tickRingR, sa * tickRingR),
                    strokeWidth = if (isMajor) majorW else minorW,
                    cap = StrokeCap.Round
                )
            }
        }

        // Primary clockwise radar sweep arc + beacon dot
        val orbitR1 = tickRingR + 14.dp.toPx()
        rotate(acceleratedSweep, pivot = Offset.Zero) {
            drawCircle(
                brush = palette.sweepBrush,
                radius = orbitR1,
                center = Offset.Zero,
                alpha = 0.72f + hold * 0.28f,
                style = Stroke(width = (1.8f + hold * 0.9f).dp.toPx(), cap = StrokeCap.Round)
            )
            drawCircle(
                color = lerp(palette.secondary, palette.starlight, 0.5f),
                radius = (2.8f + hold * 1.1f).dp.toPx(),
                center = Offset(orbitR1, 0f)
            )
        }

        // Secondary counter-rotating orbital arc
        val orbitR2 = tickRingR * 0.80f
        rotate(counterDeg - hold * hold * 240f, pivot = Offset.Zero) {
            drawCircle(
                brush = palette.counterSweepBrush,
                radius = orbitR2,
                center = Offset.Zero,
                alpha = 0.55f + hold * 0.40f,
                style = Stroke(width = 1.4.dp.toPx(), cap = StrokeCap.Round)
            )
            drawCircle(
                color = palette.tertiary.copy(alpha = 0.65f + hold * 0.30f),
                radius = 2.1.dp.toPx(),
                center = Offset(orbitR2, 0f)
            )
        }
    }

    // 4. Interactive fingertip aura, harmonic ripples & twin energy tether arcs to the emblem
    if (touchAlpha > 0.01f && touchOrigin != Offset.Unspecified) {
        val tAlpha = touchAlpha.coerceIn(0f, 1f)
        val glowR = (54f + hold * 42f).dp.toPx()
        drawScaledGlow(
            brush = palette.primaryGlowBrush,
            center = touchOrigin,
            radius = glowR,
            alpha = tAlpha * (if (isDark) 0.52f else 0.34f)
        )
        for (rIdx in 0 until 3) {
            val cycle = (hold * 2.1f + rIdx / 3f) % 1f
            val eased = 1f - (1f - cycle).pow(2)
            val rr = 14.dp.toPx() + 62.dp.toPx() * eased
            val ra = (1f - cycle).pow(1.45f) * tAlpha * 0.52f
            drawCircle(
                color = lerp(palette.primary, palette.secondary, rIdx * 0.35f).copy(alpha = ra),
                radius = rr,
                center = touchOrigin,
                style = Stroke(width = (1.8f * (1f - cycle * 0.55f)).dp.toPx())
            )
        }
        val dist = hypot(emblemCenter.x - touchOrigin.x, emblemCenter.y - touchOrigin.y)
        if (dist > 68.dp.toPx() && hold > 0.02f) {
            val midX = (touchOrigin.x + emblemCenter.x) * 0.5f
            val midY = (touchOrigin.y + emblemCenter.y) * 0.5f
            val nx = -(emblemCenter.y - touchOrigin.y) / dist
            val ny = (emblemCenter.x - touchOrigin.x) / dist
            val bend = (dist * 0.20f).coerceAtMost(86.dp.toPx())
            for (s in -1..1 step 2) {
                val ctrlX = midX + nx * bend * s
                val ctrlY = midY + ny * bend * s
                tetherPath.rewind()
                tetherPath.moveTo(touchOrigin.x, touchOrigin.y)
                tetherPath.quadraticTo(ctrlX, ctrlY, emblemCenter.x, emblemCenter.y)
                val lineColor = if (s > 0) palette.primary else palette.secondary
                drawPath(
                    path = tetherPath,
                    color = lineColor.copy(alpha = tAlpha * hold * (if (isDark) 0.42f else 0.30f)),
                    style = Stroke(width = (1.2f + hold * 1.1f).dp.toPx(), cap = StrokeCap.Round)
                )
                // Two traveling starlight motes gliding along each filament toward the core
                for (m in 0 until 2) {
                    val u = (hold * 2.6f + m * 0.5f + if (s > 0) 0f else 0.25f) % 1f
                    val inv = 1f - u
                    val mx = inv * inv * touchOrigin.x + 2f * inv * u * ctrlX + u * u * emblemCenter.x
                    val my = inv * inv * touchOrigin.y + 2f * inv * u * ctrlY + u * u * emblemCenter.y
                    val moteAlpha = sin(u * PI.toFloat()) * tAlpha * hold * 0.92f
                    drawCircle(
                        color = palette.starlight.copy(alpha = moteAlpha),
                        radius = (2.0f + hold * 1.1f).dp.toPx(),
                        center = Offset(mx, my)
                    )
                }
            }
        }
    }
}

/**
 * Draws the multi-layered jewel charge ring around the central emblem with a rotating
 * 4-point comet star at the leading edge.
 */
internal fun DrawScope.drawShieldProgressRing(
    palette: ShieldPalette,
    progress: Float,
    unlockT: Float,
    starPath: Path
) {
    val p = progress.coerceIn(0f, 1f)
    val fadeOut = (1f - (unlockT / 0.26f).coerceIn(0f, 1f)).pow(1.4f)
    val center = Offset(size.width / 2f, size.height / 2f)
    val ringR = size.minDimension / 2f - 7.dp.toPx()

    // Subtle resting groove ring
    drawCircle(
        color = palette.primary.copy(alpha = (0.14f + 0.14f * p) * fadeOut),
        radius = ringR,
        center = center,
        style = Stroke(width = 2.dp.toPx())
    )

    if (p <= 0.005f || fadeOut <= 0.005f) return

    // Soft radiant aura behind the emblem
    drawScaledGlow(
        brush = if (p > 0.72f) palette.tertiaryGlowBrush else palette.primaryGlowBrush,
        center = center,
        radius = size.minDimension * (0.58f + 0.34f * p),
        alpha = (0.28f + 0.42f * p) * fadeOut
    )

    val sweep = p * 360f
    val arcTopLeft = Offset(-ringR, -ringR)
    val arcSize = Size(ringR * 2f, ringR * 2f)
    val mainWidth = 4.8.dp.toPx()

    translate(center.x, center.y) {
        rotate(-90f, pivot = Offset.Zero) {
            // Wide soft bloom halo arc
            drawArc(
                brush = palette.progressArcBrush,
                startAngle = 0f,
                sweepAngle = sweep,
                useCenter = false,
                topLeft = arcTopLeft,
                size = arcSize,
                alpha = 0.28f * fadeOut,
                style = Stroke(width = mainWidth * 2.7f, cap = StrokeCap.Round)
            )
            // Primary luminous jewel arc
            drawArc(
                brush = palette.progressArcBrush,
                startAngle = 0f,
                sweepAngle = sweep,
                useCenter = false,
                topLeft = arcTopLeft,
                size = arcSize,
                alpha = fadeOut,
                style = Stroke(width = mainWidth, cap = StrokeCap.Round)
            )
            // Clean matching start-cap dot prevents sweep-gradient wrap seam at 12 o'clock
            drawCircle(
                color = palette.primary.copy(alpha = fadeOut),
                radius = mainWidth * 0.5f,
                center = Offset(ringR, 0f)
            )
        }
    }

    // Brilliant comet tip bead + rotating diamond sparkle
    val tipRad = (-90f + sweep) * DEG_TO_RAD
    val tip = Offset(center.x + cos(tipRad) * ringR, center.y + sin(tipRad) * ringR)
    drawScaledGlow(
        brush = palette.flashGlowBrush,
        center = tip,
        radius = (13f + 7f * p).dp.toPx(),
        alpha = (0.58f + 0.40f * p) * fadeOut
    )
    rotate(sweep * 1.4f, pivot = tip) {
        drawFourPointStar(
            path = starPath,
            center = tip,
            outerRadius = (6.2f + 2.8f * p).dp.toPx(),
            color = palette.starlight.copy(alpha = 0.96f * fadeOut),
            innerRatio = 0.30f
        )
    }
}

/**
 * Draws the luminous foreground celebration on top of the parting iris aperture:
 * ignition star-flash, refracting aperture rim with 8 gliding shutter-petal arcs,
 * triple staggered shockwaves, and 36 cascading diamond stars & light streaks.
 */
internal fun DrawScope.drawShieldUnlockForegroundFx(
    palette: ShieldPalette,
    origin: Offset,
    apertureRadius: Float,
    maxRadius: Float,
    t: Float,
    starPath: Path
) {
    if (t <= 0.001f || t >= 0.999f) return

    // 1. Crisp ignition bloom + crossed diffraction flare at emblem center
    val flashT = (t / 0.36f).coerceIn(0f, 1f)
    if (flashT < 1f) {
        val flashAlpha = (1f - flashT).pow(1.9f) * (if (palette.isDark) 0.88f else 0.76f)
        val flashR = 52.dp.toPx() + 185.dp.toPx() * (1f - (1f - flashT).pow(2.2f))
        drawScaledGlow(
            brush = palette.flashGlowBrush,
            center = origin,
            radius = flashR,
            alpha = flashAlpha
        )
        rotate(flashT * 32f, pivot = origin) {
            val flareR = (28f + 132f * sin(flashT * PI.toFloat())).dp.toPx()
            drawFourPointStar(
                path = starPath,
                center = origin,
                outerRadius = flareR,
                color = palette.starlight.copy(alpha = flashAlpha * 0.92f),
                innerRatio = 0.08f
            )
        }
    }

    // 2. Glowing refracting iris rim + 8 gliding shutter-blade arcs hugging the parting edge
    val rimFade = (1f - ((t - 0.14f) / 0.72f).coerceIn(0f, 1f)).pow(1.35f)
    if (apertureRadius > 4f && apertureRadius < maxRadius * 1.06f && rimFade > 0.01f) {
        val rimRectTopLeft = Offset(-apertureRadius, -apertureRadius)
        val rimRectSize = Size(apertureRadius * 2f, apertureRadius * 2f)
        translate(origin.x, origin.y) {
            rotate(t * 78f, pivot = Offset.Zero) {
                drawCircle(
                    brush = palette.progressArcBrush,
                    radius = apertureRadius,
                    center = Offset.Zero,
                    alpha = rimFade * 0.34f,
                    style = Stroke(width = (18f * (0.45f + 0.55f * rimFade)).dp.toPx())
                )
                drawCircle(
                    brush = palette.progressArcBrush,
                    radius = apertureRadius,
                    center = Offset.Zero,
                    alpha = rimFade * 0.86f,
                    style = Stroke(width = (3.6f * (0.5f + 0.5f * rimFade)).dp.toPx())
                )
                drawCircle(
                    color = palette.starlight.copy(alpha = rimFade * 0.92f),
                    radius = apertureRadius,
                    center = Offset.Zero,
                    style = Stroke(width = 1.4.dp.toPx())
                )
                // 8 iris shutter petal highlights rotating outward along the rim
                val petalAlpha = (1f - (t / 0.58f).coerceIn(0f, 1f)).pow(1.5f)
                if (petalAlpha > 0.02f) {
                    val petalSweep = 24f * (0.4f + 0.6f * petalAlpha)
                    for (b in 0 until 8) {
                        val color = if (b % 2 == 0) palette.starlight else palette.tertiary
                        drawArc(
                            color = color.copy(alpha = petalAlpha * 0.88f),
                            startAngle = b * 45f,
                            sweepAngle = petalSweep,
                            useCenter = false,
                            topLeft = rimRectTopLeft,
                            size = rimRectSize,
                            style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }
                }
            }
        }
    }

    // 3. Triple staggered shockwave ripples
    val waveSpan = size.minDimension * 0.72f
    drawShockwave(origin, t, 0.00f, 0.64f, 40.dp.toPx(), waveSpan * 0.92f, 3.0.dp.toPx(), palette.primary, 0.72f)
    drawShockwave(origin, t, 0.07f, 0.66f, 34.dp.toPx(), waveSpan * 1.12f, 2.2.dp.toPx(), palette.secondary, 0.62f)
    drawShockwave(origin, t, 0.14f, 0.68f, 28.dp.toPx(), waveSpan * 1.28f, 1.5.dp.toPx(), palette.tertiary, 0.54f)

    // 4. 36 cascading starburst sparks (diamond stars, luminous streaks, stardust motes)
    val burstMax = size.minDimension * 0.66f
    for (seed in SHIELD_BURST_SEEDS) {
        val local = ((t - seed.delay) / (1f - seed.delay)).coerceIn(0f, 1f)
        if (local <= 0.005f || local >= 0.995f) continue
        val eased = 1f - (1f - local).pow(2.55f)
        val dist = 36.dp.toPx() + burstMax * seed.distanceFrac * eased
        // Gentle buoyant lift on the tail of the drift
        val lift = -22.dp.toPx() * local * local
        val px = origin.x + seed.cosA * dist
        val py = origin.y + seed.sinA * dist + lift
        val alpha = (1f - local).pow(1.45f) * 0.96f
        val tint = palette.pickTint(seed.tintBucket).copy(alpha = alpha)

        when (seed.kind) {
            0 -> {
                val r = seed.radiusDp.dp.toPx() * (1.15f - local * 0.62f)
                rotate(seed.baseAngleDeg + seed.spinDeg * local, pivot = Offset(px, py)) {
                    drawFourPointStar(starPath, Offset(px, py), r, tint, innerRatio = 0.26f)
                }
            }
            1 -> {
                val tailLen = (24f * (1f - local) * (0.65f + 0.55f * seed.distanceFrac)).dp.toPx()
                val tx = px - seed.cosA * tailLen
                val ty = py - seed.sinA * tailLen
                drawLine(
                    color = tint,
                    start = Offset(tx, ty),
                    end = Offset(px, py),
                    strokeWidth = (seed.radiusDp * (1f - local * 0.5f)).dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
            else -> {
                val r = seed.radiusDp.dp.toPx() * (1f - local * 0.45f)
                drawCircle(color = tint, radius = r, center = Offset(px, py))
            }
        }
    }
}

private fun DrawScope.drawShockwave(
    origin: Offset,
    t: Float,
    delay: Float,
    duration: Float,
    startR: Float,
    spanR: Float,
    strokeW: Float,
    color: Color,
    peakAlpha: Float
) {
    val u = ((t - delay) / duration).coerceIn(0f, 1f)
    if (u <= 0.001f || u >= 0.999f) return
    val eased = 1f - (1f - u).pow(2.2f)
    drawCircle(
        color = color.copy(alpha = (1f - u).pow(1.6f) * peakAlpha),
        radius = startR + spanR * eased,
        center = origin,
        style = Stroke(width = strokeW * (1f - u * 0.55f))
    )
}
