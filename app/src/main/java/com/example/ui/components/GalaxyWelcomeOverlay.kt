package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.LocalFlightLogColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random
import kotlinx.coroutines.launch

private const val GALAXY_WELCOME_DURATION_MS = 8_000
private const val AMBIENT_STAR_COUNT = 96
private const val WARP_STREAK_COUNT = 84
private const val VORTEX_PARTICLE_COUNT = 180
private const val BURST_SPARK_COUNT = 76
private const val GOLDEN_RAY_COUNT = 18

private class WarpStreakSeed(
    val angleRad: Float,
    val phase: Float,
    val speedScale: Float,
    val widthDp: Float,
    val colorMix: Float
)

private class GalaxyVortexSeed(
    val armIndex: Int,
    val baseAngleRad: Float,
    val startRadiusFrac: Float,
    val spiralTurns: Float,
    val speedScale: Float,
    val lateralJitter: Float,
    val sizeDp: Float,
    val colorMix: Float,
    val isDiamond: Boolean,
    val phaseOffset: Float,
    val releaseDelay: Float
)

private class GoldenBurstSeed(
    val angleRad: Float,
    val speedFrac: Float,
    val sizeDp: Float,
    val colorMix: Float,
    val isDiamond: Boolean,
    val swirlOffset: Float,
    val fadeRate: Float
)

/**
 * Full-screen cinematic first-launch welcome animation (~8.0s) unfolding in four distinct acts:
 * - Act I (0.0–2.0s): Cosmic starfield ignition & radial hyperspace warp streaks.
 * - Act II (1.8–4.2s): Swirling four-arm nebula vortex, celestial astrolabe & converging comet streams.
 * - Act III (4.0–5.8s): Singularity compression, supernova bloom, triple concentric shockwaves & golden starlight bursts.
 * - Act IV (5.5–8.0s): Luminous emblem & title crystallization inside a drifting stardust halo before dissolving smoothly.
 *
 * Pure draw-phase rendering with pre-allocated paths and seeded arrays (zero per-frame heap allocations).
 */
@Composable
fun GalaxyWelcomeOverlay(
    onFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extended = LocalFlightLogColors.current
    val isDark = extended.isDark
    val isFemale = extended.isFemale
    val primary = MaterialTheme.colorScheme.primary
    val secondary = extended.glowSecondary
    val tertiary = MaterialTheme.colorScheme.tertiary
    val description = stringResource(R.string.galaxy_welcome_cd)

    val currentOnFinished by rememberUpdatedState(onFinished)
    val scope = rememberCoroutineScope()
    val progress = remember { Animatable(0f) }
    val exitAlpha = remember { Animatable(1f) }
    var hasTriggeredFinish by remember { mutableStateOf(false) }

    fun finishOnce(animateOut: Boolean) {
        if (hasTriggeredFinish) return
        hasTriggeredFinish = true
        if (animateOut) {
            scope.launch {
                exitAlpha.animateTo(
                    targetValue = 0f,
                    animationSpec = tween(
                        durationMillis = 280,
                        easing = FlightMotion.EmphasizedAccelerate
                    )
                )
                currentOnFinished()
            }
        } else {
            currentOnFinished()
        }
    }

    LaunchedEffect(Unit) {
        progress.snapTo(0f)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = GALAXY_WELCOME_DURATION_MS,
                easing = LinearEasing
            )
        )
        finishOnce(animateOut = false)
    }

    val ambientStars = remember {
        val rng = Random(551209)
        FloatArray(AMBIENT_STAR_COUNT * 4) { i ->
            when (i % 4) {
                0 -> rng.nextFloat() // x frac
                1 -> rng.nextFloat() // y frac
                2 -> 0.65f + rng.nextFloat() * 1.75f // radius dp
                else -> rng.nextFloat() * (2f * PI.toFloat()) // twinkle phase
            }
        }
    }

    val warpStreaks = remember {
        val rng = Random(774123)
        Array(WARP_STREAK_COUNT) { idx ->
            WarpStreakSeed(
                angleRad = (idx.toFloat() / WARP_STREAK_COUNT) * (2f * PI.toFloat()) + (rng.nextFloat() - 0.5f) * 0.08f,
                phase = rng.nextFloat(),
                speedScale = 0.72f + rng.nextFloat() * 0.68f,
                widthDp = 0.85f + rng.nextFloat() * 1.55f,
                colorMix = rng.nextFloat()
            )
        }
    }

    val vortexParticles = remember {
        val rng = Random(20261219)
        Array(VORTEX_PARTICLE_COUNT) { idx ->
            val arm = idx % 4
            val armBase = (arm * (2.0 * PI / 4.0)).toFloat()
            val spread = (rng.nextFloat() - 0.5f) * 0.92f
            GalaxyVortexSeed(
                armIndex = arm,
                baseAngleRad = armBase + spread,
                startRadiusFrac = 0.44f + rng.nextFloat() * 0.76f,
                spiralTurns = 1.25f + rng.nextFloat() * 1.15f,
                speedScale = 0.82f + rng.nextFloat() * 0.36f,
                lateralJitter = (rng.nextFloat() - 0.5f) * 0.07f,
                sizeDp = 1.0f + rng.nextFloat() * 2.5f,
                colorMix = rng.nextFloat(),
                isDiamond = idx % 6 == 0,
                phaseOffset = rng.nextFloat() * (2f * PI.toFloat()),
                releaseDelay = (idx.toFloat() / VORTEX_PARTICLE_COUNT) * 0.14f
            )
        }
    }

    val burstSparks = remember {
        val rng = Random(91827364)
        Array(BURST_SPARK_COUNT) { idx ->
            GoldenBurstSeed(
                angleRad = rng.nextFloat() * (2f * PI.toFloat()),
                speedFrac = 0.18f + rng.nextFloat() * 0.68f,
                sizeDp = 1.1f + rng.nextFloat() * 2.9f,
                colorMix = rng.nextFloat(),
                isDiamond = idx % 3 == 0,
                swirlOffset = (rng.nextFloat() - 0.5f) * 0.35f,
                fadeRate = 0.82f + rng.nextFloat() * 0.52f
            )
        }
    }

    val reusableStarPath = remember { Path() }
    val reusableRibbonPath = remember { Path() }
    val excavatorPath = remember { Path() }

    // Palette tuned for deep cosmic velvet in dark mode and luminous pastel dawn in light mode
    val deepBgCenter = when {
        isFemale && isDark -> Color(0xFF211345)
        isFemale -> Color(0xFFFFF5F8)
        isDark -> Color(0xFF102447)
        else -> Color(0xFFE3F2FF)
    }
    val deepBgMid = when {
        isFemale && isDark -> Color(0xFF120A2A)
        isFemale -> Color(0xFFFCE9F0)
        isDark -> Color(0xFF071124)
        else -> Color(0xFFCDE1FD)
    }
    val deepBgEdge = when {
        isFemale && isDark -> Color(0xFF070412)
        isFemale -> Color(0xFFF5D3DF)
        isDark -> Color(0xFF020612)
        else -> Color(0xFFA0C7F8)
    }

    val streamColorA = when {
        isFemale && isDark -> Color(0xFFC4B5FD)
        isFemale -> Color(0xFFBE4B76)
        isDark -> Color(0xFF38BDF8)
        else -> Color(0xFF0284C7)
    }
    val streamColorB = when {
        isFemale && isDark -> Color(0xFFF4A8C7)
        isFemale -> Color(0xFFE489AA)
        isDark -> Color(0xFF818CF8)
        else -> Color(0xFF6366F1)
    }
    val streamColorGold = if (isDark) Color(0xFFFDE68A) else Color(0xFFF59E0B)
    val warmGold = if (isDark) Color(0xFFFCD34D) else Color(0xFFD97706)
    val coreWhite = if (isDark) Color(0xFFFFFFFF) else Color(0xFFFFFDF9)
    val accentCyan = lerp(primary, streamColorA, 0.55f)
    val accentViolet = lerp(secondary, streamColorB, 0.65f)
    val accentGold = lerp(tertiary, streamColorGold, 0.72f)

    Box(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer { alpha = exitAlpha.value }
            .semantics { contentDescription = description }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {
                    if (!hasTriggeredFinish && progress.value >= 0.08f) {
                        finishOnce(animateOut = true)
                    }
                }
            )
            .testTag("galaxy_welcome_overlay")
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val t = progress.value.coerceIn(0f, 1f)
            val w = size.width
            val h = size.height
            if (w <= 0f || h <= 0f) return@Canvas
            val cx = w * 0.5f
            val cy = (h * 0.5f - 28.dp.toPx()).coerceAtLeast(h * 0.30f)
            val minDim = min(w, h)
            val maxDim = max(w, h)
            val halfDiag = hypot(w * 0.5f, h * 0.5f).coerceAtLeast(1f)

            // Final graceful veil dissolve (0.86 -> 1.00)
            val veilAlpha = if (t < 0.86f) 1f else {
                val ft = ((t - 0.86f) / 0.14f).coerceIn(0f, 1f)
                (1f - ft * ft * (3f - 2f * ft)).coerceIn(0f, 1f)
            }
            if (veilAlpha <= 0.004f) return@Canvas

            // 1. Deep cosmic sky gradient
            drawRect(
                brush = Brush.radialGradient(
                    colorStops = arrayOf(
                        0.0f to deepBgCenter.copy(alpha = veilAlpha * (if (isDark) 0.995f else 0.975f)),
                        0.46f to deepBgMid.copy(alpha = veilAlpha * (if (isDark) 0.99f else 0.96f)),
                        1.0f to deepBgEdge.copy(alpha = veilAlpha * (if (isDark) 0.998f else 0.95f))
                    ),
                    center = Offset(cx, cy),
                    radius = (halfDiag * 1.18f).coerceAtLeast(1f)
                )
            )

            // 2. Ambient twinkling starfield (visible throughout Acts I–IV)
            val fieldFadeIn = (t / 0.10f).coerceIn(0f, 1f)
            val fieldAlpha = fieldFadeIn * veilAlpha
            for (i in 0 until AMBIENT_STAR_COUNT) {
                val base = i * 4
                val sx = ambientStars[base] * w
                val sy = ambientStars[base + 1] * h
                val sr = ambientStars[base + 2].dp.toPx()
                val phase = ambientStars[base + 3]
                val twinkle = 0.35f + 0.65f * sin(t * 28f + phase)
                val starColor = when (i % 4) {
                    0 -> coreWhite
                    1 -> accentCyan
                    2 -> accentViolet
                    else -> accentGold
                }
                drawCircle(
                    color = starColor.copy(alpha = fieldAlpha * twinkle * (if (isDark) 0.72f else 0.50f)),
                    radius = sr,
                    center = Offset(sx, sy)
                )
            }

            // 3. ACT I & II: Hyperspace warp starfield streaks accelerating outward (t: 0.00 -> 0.60)
            val warpIn = (t / 0.08f).coerceIn(0f, 1f)
            val warpOut = 1f - ((t - 0.44f) / 0.14f).coerceIn(0f, 1f)
            val warpIntensity = warpIn * warpOut * veilAlpha
            if (warpIntensity > 0.01f) {
                // Warp velocity peaks right before singularity collapse
                val velocity = 0.35f + 1.65f * (t / 0.48f).coerceIn(0f, 1f).pow(1.4f)
                for (i in warpStreaks.indices) {
                    val ws = warpStreaks[i]
                    val cycle = (ws.phase + t * 2.8f * ws.speedScale * (0.6f + 0.4f * velocity)) % 1f
                    val headFrac = cycle.pow(1.85f)
                    val tailFrac = (cycle - (0.055f + 0.09f * velocity * cycle)).coerceAtLeast(0f).pow(1.85f)
                    val rStart = halfDiag * (0.03f + tailFrac * 1.12f)
                    val rEnd = halfDiag * (0.03f + headFrac * 1.12f)
                    val cosA = cos(ws.angleRad)
                    val sinA = sin(ws.angleRad)
                    val startPt = Offset(cx + cosA * rStart, cy + sinA * rStart)
                    val endPt = Offset(cx + cosA * rEnd, cy + sinA * rEnd)
                    val color = when {
                        ws.colorMix < 0.42f -> accentCyan
                        ws.colorMix < 0.72f -> coreWhite
                        ws.colorMix < 0.88f -> accentViolet
                        else -> accentGold
                    }
                    val alpha = sin(cycle * PI).toFloat().coerceIn(0f, 1f) * warpIntensity * (if (isDark) 0.74f else 0.56f)
                    drawLine(
                        brush = Brush.linearGradient(
                            colors = listOf(Color.Transparent, color.copy(alpha = alpha)),
                            start = startPt,
                            end = endPt
                        ),
                        start = startPt,
                        end = endPt,
                        strokeWidth = (ws.widthDp * (0.6f + cycle * 0.9f)).dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
            }

            // 4. ACT II: Swirling 4-arm Nebula Vortex ribbons rotating gracefully inward (t: 0.16 -> 0.62)
            val vortexIn = ((t - 0.15f) / 0.14f).coerceIn(0f, 1f)
            val vortexOut = 1f - ((t - 0.50f) / 0.14f).coerceIn(0f, 1f)
            val vortexProgress = ((t - 0.15f) / 0.42f).coerceIn(0f, 1f)
            val easedCollapse = vortexProgress.pow(1.55f)
            val nebulaAlpha = vortexIn * vortexOut * veilAlpha
            if (nebulaAlpha > 0.01f) {
                val spinDeg = t * 255f
                rotate(degrees = spinDeg, pivot = Offset(cx, cy)) {
                    for (arm in 0 until 4) {
                        val armAngleDeg = arm * 90f
                        val armColor = when (arm) {
                            0 -> accentCyan
                            1 -> accentViolet
                            2 -> accentGold
                            else -> lerp(accentCyan, accentViolet, 0.5f)
                        }
                        rotate(degrees = armAngleDeg, pivot = Offset(cx, cy)) {
                            val outerSpan = (maxDim * (0.68f - easedCollapse * 0.48f)).coerceAtLeast(1f)
                            reusableRibbonPath.rewind()
                            reusableRibbonPath.moveTo(cx + outerSpan * 0.98f, cy - outerSpan * 0.18f)
                            reusableRibbonPath.cubicTo(
                                cx + outerSpan * 0.72f, cy + outerSpan * 0.54f,
                                cx + outerSpan * 0.24f, cy + outerSpan * 0.36f,
                                cx, cy
                            )
                            // Broad misty nebula arm
                            drawPath(
                                path = reusableRibbonPath,
                                brush = Brush.linearGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        armColor.copy(alpha = nebulaAlpha * (if (isDark) 0.22f else 0.24f)),
                                        coreWhite.copy(alpha = nebulaAlpha * (if (isDark) 0.30f else 0.26f))
                                    ),
                                    start = Offset(cx + outerSpan, cy),
                                    end = Offset(cx, cy)
                                ),
                                style = Stroke(
                                    width = (32.dp.toPx() * (1f - easedCollapse * 0.52f)).coerceAtLeast(4.dp.toPx()),
                                    cap = StrokeCap.Round
                                )
                            )
                            // Luminous glowing filament tracing the arm spine
                            drawPath(
                                path = reusableRibbonPath,
                                brush = Brush.linearGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        armColor.copy(alpha = nebulaAlpha * (if (isDark) 0.58f else 0.48f)),
                                        coreWhite.copy(alpha = nebulaAlpha * 0.80f)
                                    ),
                                    start = Offset(cx + outerSpan, cy),
                                    end = Offset(cx, cy)
                                ),
                                style = Stroke(
                                    width = (2.6.dp.toPx() * (1f - easedCollapse * 0.2f)).coerceAtLeast(1.dp.toPx()),
                                    cap = StrokeCap.Round
                                )
                            )
                        }
                    }
                }
            }

            // 5. ACT II: Celestial astrolabe rings with rotating starlight ticks
            val astroIn = ((t - 0.20f) / 0.14f).coerceIn(0f, 1f)
            val astroOut = 1f - ((t - 0.56f) / 0.14f).coerceIn(0f, 1f)
            val astroAlpha = astroIn * astroOut * veilAlpha
            if (astroAlpha > 0.01f) {
                val rInner = minDim * (0.26f - 0.05f * easedCollapse + 0.02f * sin(t * 14f))
                val rOuter = minDim * (0.40f - 0.11f * easedCollapse)
                drawCircle(
                    color = accentCyan.copy(alpha = astroAlpha * (if (isDark) 0.28f else 0.30f)),
                    radius = rInner,
                    center = Offset(cx, cy),
                    style = Stroke(width = 1.dp.toPx())
                )
                drawCircle(
                    color = accentGold.copy(alpha = astroAlpha * (if (isDark) 0.24f else 0.26f)),
                    radius = rOuter,
                    center = Offset(cx, cy),
                    style = Stroke(width = 0.9.dp.toPx())
                )
                rotate(degrees = -t * 48f, pivot = Offset(cx, cy)) {
                    val tickCount = 24
                    val stepRad = (2.0 * PI / tickCount).toFloat()
                    for (k in 0 until tickCount) {
                        val a = k * stepRad
                        val isMajor = k % 6 == 0
                        val len = (if (isMajor) 10f else 5f).dp.toPx()
                        val sx = cx + cos(a) * (rOuter - len * 0.5f)
                        val sy = cy + sin(a) * (rOuter - len * 0.5f)
                        val ex = cx + cos(a) * (rOuter + len * 0.5f)
                        val ey = cy + sin(a) * (rOuter + len * 0.5f)
                        drawLine(
                            color = (if (isMajor) warmGold else coreWhite).copy(
                                alpha = astroAlpha * (if (isMajor) 0.58f else 0.26f)
                            ),
                            start = Offset(sx, sy),
                            end = Offset(ex, ey),
                            strokeWidth = (if (isMajor) 1.6f else 0.9f).dp.toPx(),
                            cap = StrokeCap.Round
                        )
                    }
                }
            }

            // 6. ACT II: 180 converging comet vortex particles spiraling into the singularity (t: 0.16 -> 0.58)
            for (i in vortexParticles.indices) {
                val p = vortexParticles[i]
                val pStart = 0.15f + p.releaseDelay
                val localT = (((t - pStart) / (0.39f - p.releaseDelay * 0.4f)) * p.speedScale)
                    .coerceIn(0f, 1.12f)
                if (localT <= 0.005f || localT > 1.03f) continue

                val lifeT = localT.coerceIn(0f, 1f)
                val radCurve = (1f - lifeT).pow(1.65f)
                val currentR = maxDim * p.startRadiusFrac * radCurve
                val angle = p.baseAngleRad + lifeT * p.spiralTurns * (2f * PI.toFloat()) * 0.65f +
                    p.lateralJitter * sin(lifeT * 14f + p.phaseOffset)

                val px = cx + cos(angle) * currentR
                val py = cy + sin(angle) * currentR * 0.90f

                val prevLife = (lifeT - 0.048f - 0.032f * (1f - radCurve)).coerceAtLeast(0f)
                val prevR = maxDim * p.startRadiusFrac * (1f - prevLife).pow(1.65f)
                val prevAngle = p.baseAngleRad + prevLife * p.spiralTurns * (2f * PI.toFloat()) * 0.65f +
                    p.lateralJitter * sin(prevLife * 14f + p.phaseOffset)
                val prevX = cx + cos(prevAngle) * prevR
                val prevY = cy + sin(prevAngle) * prevR * 0.90f

                val fadeIn = (lifeT / 0.14f).coerceIn(0f, 1f)
                val fadeOut = 1f - ((lifeT - 0.86f) / 0.14f).coerceIn(0f, 1f)
                val pAlpha = fadeIn * fadeOut * veilAlpha
                if (pAlpha <= 0.01f) continue

                val pColor = when {
                    p.colorMix < 0.36f -> accentCyan
                    p.colorMix < 0.64f -> accentViolet
                    p.colorMix < 0.82f -> coreWhite
                    else -> accentGold
                }
                val headR = (p.sizeDp * (0.76f + 0.62f * (1f - radCurve))).dp.toPx()

                drawLine(
                    brush = Brush.linearGradient(
                        colors = listOf(Color.Transparent, pColor.copy(alpha = pAlpha * 0.78f)),
                        start = Offset(prevX, prevY),
                        end = Offset(px, py)
                    ),
                    start = Offset(prevX, prevY),
                    end = Offset(px, py),
                    strokeWidth = headR * 1.2f,
                    cap = StrokeCap.Round
                )

                if (p.sizeDp > 2.1f || p.isDiamond) {
                    drawCircle(
                        color = pColor.copy(alpha = pAlpha * (if (isDark) 0.25f else 0.18f)),
                        radius = headR * 3.1f,
                        center = Offset(px, py)
                    )
                }

                if (p.isDiamond) {
                    drawFourPointStar(
                        path = reusableStarPath,
                        center = Offset(px, py),
                        outerRadius = headR * 2.25f,
                        color = lerp(pColor, coreWhite, 0.50f).copy(alpha = pAlpha * 0.96f)
                    )
                } else {
                    drawCircle(
                        color = lerp(pColor, coreWhite, 0.42f).copy(alpha = pAlpha),
                        radius = headR,
                        center = Offset(px, py)
                    )
                }
            }

            // 7. ACT II->III: Growing luminous singularity heart charging up before detonation
            val chargeBuild = ((t - 0.18f) / 0.34f).coerceIn(0f, 1f)
            val preBloomFade = 1f - ((t - 0.58f) / 0.22f).coerceIn(0f, 1f)
            if (chargeBuild > 0.01f && preBloomFade > 0.01f) {
                val squeeze = if (t in 0.46f..0.52f) {
                    val sq = ((t - 0.46f) / 0.06f).coerceIn(0f, 1f)
                    1f - 0.28f * sin(sq * PI).toFloat()
                } else {
                    1f
                }
                val coreGlowR = minDim * (0.07f + chargeBuild * 0.28f) * squeeze
                val coreIntensity = chargeBuild * 0.90f * preBloomFade * veilAlpha
                drawCircle(
                    brush = Brush.radialGradient(
                        colorStops = arrayOf(
                            0.0f to coreWhite.copy(alpha = coreIntensity * 0.92f),
                            0.24f to accentGold.copy(alpha = coreIntensity * 0.56f),
                            0.52f to accentCyan.copy(alpha = coreIntensity * 0.34f),
                            0.80f to accentViolet.copy(alpha = coreIntensity * 0.16f),
                            1.0f to Color.Transparent
                        ),
                        center = Offset(cx, cy),
                        radius = coreGlowR * 1.55f
                    ),
                    radius = coreGlowR * 1.55f,
                    center = Offset(cx, cy)
                )
            }

            // 8. ACT III: Supernova detonation, triple concentric shockwaves & golden starlight burst (t >= 0.51)
            if (t >= 0.51f) {
                val bt = ((t - 0.51f) / 0.32f).coerceIn(0f, 1f)
                val waveEased = 1f - (1f - bt).pow(2.5f)
                val waveAlpha = (1f - bt).pow(1.4f) * veilAlpha

                // Radiant warm-white flash bloom
                val flashT = ((t - 0.51f) / 0.14f).coerceIn(0f, 1f)
                val flashAlpha = sin(flashT * PI).toFloat().coerceIn(0f, 1f) * veilAlpha
                if (flashAlpha > 0.01f) {
                    val flashR = minDim * (0.18f + flashT * 0.56f)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colorStops = arrayOf(
                                0.0f to coreWhite.copy(alpha = flashAlpha * (if (isDark) 0.88f else 0.72f)),
                                0.30f to accentGold.copy(alpha = flashAlpha * 0.42f),
                                0.64f to accentCyan.copy(alpha = flashAlpha * 0.22f),
                                1.0f to Color.Transparent
                            ),
                            center = Offset(cx, cy),
                            radius = flashR
                        ),
                        radius = flashR,
                        center = Offset(cx, cy)
                    )
                }

                // Golden starlight burst rays radiating outward
                val rayAlpha = (sin(bt * PI).toFloat().coerceIn(0f, 1f)) * (1f - bt * 0.35f) * veilAlpha
                if (rayAlpha > 0.01f) {
                    rotate(degrees = (t - 0.51f) * 32f, pivot = Offset(cx, cy)) {
                        for (r in 0 until GOLDEN_RAY_COUNT) {
                            val angle = r * (2f * PI.toFloat() / GOLDEN_RAY_COUNT)
                            val isPrimaryRay = r % 2 == 0
                            val rayLen = minDim * (if (isPrimaryRay) 0.62f else 0.40f) * (0.30f + waveEased * 0.85f)
                            val endPt = Offset(cx + cos(angle) * rayLen, cy + sin(angle) * rayLen)
                            val rayColor = if (isPrimaryRay) warmGold else accentCyan
                            drawLine(
                                brush = Brush.linearGradient(
                                    colors = listOf(
                                        coreWhite.copy(alpha = rayAlpha * (if (isPrimaryRay) 0.78f else 0.46f)),
                                        rayColor.copy(alpha = rayAlpha * 0.32f),
                                        Color.Transparent
                                    ),
                                    start = Offset(cx, cy),
                                    end = endPt
                                ),
                                start = Offset(cx, cy),
                                end = endPt,
                                strokeWidth = (if (isPrimaryRay) 2.8f else 1.4f).dp.toPx(),
                                cap = StrokeCap.Round
                            )
                        }
                    }
                }

                // Triple staggered concentric shockwave rings (white, golden, cyan/violet)
                val ringConfigs = arrayOf(
                    Triple(0.0f, 0.74f, coreWhite),
                    Triple(0.08f, 0.60f, warmGold),
                    Triple(0.16f, 0.48f, accentCyan)
                )
                for (ringIdx in ringConfigs.indices) {
                    val (delayFrac, maxRFrac, ringColor) = ringConfigs[ringIdx]
                    val rt = ((bt - delayFrac) / (1f - delayFrac)).coerceIn(0f, 1f)
                    if (rt <= 0.005f || rt >= 0.995f) continue
                    val re = 1f - (1f - rt).pow(2.4f)
                    val ra = (1f - rt).pow(1.45f) * veilAlpha * (if (ringIdx == 0) 0.86f else 0.68f)
                    drawCircle(
                        color = ringColor.copy(alpha = ra),
                        radius = minDim * (0.06f + re * maxRFrac),
                        center = Offset(cx, cy),
                        style = Stroke(width = ((3.8f - ringIdx * 0.8f) * (1f - rt * 0.72f)).dp.toPx())
                    )
                }

                // 76 golden & iridescent starlight sparks bursting outward with graceful drift
                for (i in burstSparks.indices) {
                    val sp = burstSparks[i]
                    val spT = (bt * sp.fadeRate).coerceIn(0f, 1f)
                    if (spT >= 0.99f) continue
                    val easeOut = 1f - (1f - spT).pow(2.15f)
                    val dist = minDim * sp.speedFrac * easeOut
                    val driftAngle = sp.angleRad + sp.swirlOffset * easeOut
                    val sx = cx + cos(driftAngle) * dist
                    val sy = cy + sin(driftAngle) * dist - spT * spT * 22.dp.toPx()
                    val spAlpha = (1f - spT).pow(1.25f) * veilAlpha
                    val spColor = when {
                        sp.colorMix < 0.34f -> warmGold
                        sp.colorMix < 0.62f -> coreWhite
                        sp.colorMix < 0.84f -> accentCyan
                        else -> accentViolet
                    }
                    val spR = (sp.sizeDp * (1f - spT * 0.45f)).dp.toPx()
                    if (sp.isDiamond) {
                        drawFourPointStar(
                            path = reusableStarPath,
                            center = Offset(sx, sy),
                            outerRadius = spR * 2.25f,
                            color = lerp(spColor, coreWhite, 0.35f).copy(alpha = spAlpha * 0.95f)
                        )
                    } else {
                        drawCircle(
                            color = spColor.copy(alpha = spAlpha * 0.90f),
                            radius = spR,
                            center = Offset(sx, sy)
                        )
                    }
                }
            }

            // 9. ACT IV: Soft drifting golden halo behind crystallized emblem (t: 0.64 -> 0.96)
            val haloIn = ((t - 0.62f) / 0.12f).coerceIn(0f, 1f)
            val haloOut = 1f - ((t - 0.85f) / 0.13f).coerceIn(0f, 1f)
            val haloAlpha = haloIn * haloOut * veilAlpha
            if (haloAlpha > 0.01f) {
                val pulse = 1f + 0.06f * sin(t * 18f)
                val haloR = minDim * 0.25f * pulse
                drawCircle(
                    brush = Brush.radialGradient(
                        colorStops = arrayOf(
                            0.0f to coreWhite.copy(alpha = haloAlpha * (if (isDark) 0.22f else 0.36f)),
                            0.38f to accentGold.copy(alpha = haloAlpha * 0.18f),
                            0.72f to accentCyan.copy(alpha = haloAlpha * 0.12f),
                            1.0f to Color.Transparent
                        ),
                        center = Offset(cx, cy),
                        radius = haloR * 1.45f
                    ),
                    radius = haloR * 1.45f,
                    center = Offset(cx, cy)
                )
                drawCircle(
                    color = warmGold.copy(alpha = haloAlpha * 0.28f),
                    radius = haloR * 0.72f,
                    center = Offset(cx, cy),
                    style = Stroke(width = 1.dp.toPx())
                )
            }
        }

        // Center born emblem + title emerging from the golden supernova (t: 0.64 -> 1.00)
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .graphicsLayer {
                    val t = progress.value
                    val riseT = ((t - 0.63f) / 0.12f).coerceIn(0f, 1f)
                    val easedRise = FlightMotion.EmphasizedDecelerate.transform(riseT)
                    val exitT = ((t - 0.86f) / 0.13f).coerceIn(0f, 1f)
                    val a = easedRise * (1f - exitT)
                    alpha = a
                    val s = (0.62f + easedRise * 0.38f) + exitT * 0.06f
                    scaleX = s
                    scaleY = s
                    translationY = -hOffsetDp(density, 28f) +
                        (1f - easedRise) * 24.dp.toPx() -
                        exitT * 14.dp.toPx()
                },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(92.dp)
                    .liquidGlass(
                        shape = CircleShape,
                        tier = LiquidGlassTier.KEY,
                        tint = if (isDark) {
                            Color.White.copy(alpha = 0.14f)
                        } else {
                            Color.White.copy(alpha = 0.80f)
                        },
                        borderColor = if (isDark) {
                            lerp(accentCyan, accentGold, 0.35f).copy(alpha = 0.80f)
                        } else {
                            primary.copy(alpha = 0.62f)
                        },
                        borderWidth = 1.5.dp
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (isFemale) {
                    Canvas(modifier = Modifier.size(58.dp)) {
                        drawVectorExcavator(
                            center = Offset(size.width * 0.44f, size.height * 0.56f),
                            scalePx = size.minDimension * 0.88f,
                            boomAngleDeg = -34f,
                            stickAngleDeg = 60f,
                            bucketAngleDeg = 46f,
                            beaconGlow = 0.90f,
                            path = excavatorPath
                        )
                    }
                } else {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Send,
                        contentDescription = null,
                        tint = if (isDark) Color.White else primary,
                        modifier = Modifier
                            .size(40.dp)
                            .graphicsLayer { rotationZ = -35f }
                    )
                }
            }
            Spacer(modifier = Modifier.height(20.dp))
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.displaySmall.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 7.sp
                ),
                color = when {
                    isDark -> Color.White
                    isFemale -> Color(0xFF2B1B22)
                    else -> Color(0xFF0F172A)
                },
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.galaxy_welcome_subtitle),
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 2.8.sp
                ),
                color = when {
                    isFemale && isDark -> Color(0xFFDDD6FE)
                    isFemale -> Color(0xFFA63B64)
                    isDark -> Color(0xFFFDE68A)
                    else -> Color(0xFF0369A1)
                },
                textAlign = TextAlign.Center
            )
        }

        // Discreet frosted-glass skip pill with guaranteed 48.dp touch target
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 26.dp)
                .minimumInteractiveComponentSize()
                .graphicsLayer {
                    val t = progress.value
                    val fadeIn = ((t - 0.06f) / 0.08f).coerceIn(0f, 1f)
                    val fadeOut = 1f - ((t - 0.82f) / 0.10f).coerceIn(0f, 1f)
                    alpha = fadeIn * fadeOut
                }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {
                        val t = progress.value
                        if (!hasTriggeredFinish && t in 0.04f..0.94f) {
                            finishOnce(animateOut = true)
                        }
                    }
                )
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .testTag("galaxy_welcome_skip_button"),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .liquidGlass(
                        shape = RoundedCornerShape(999.dp),
                        tier = LiquidGlassTier.CHIP,
                        tint = if (isDark) Color.White.copy(alpha = 0.10f) else Color.White.copy(alpha = 0.58f),
                        borderColor = if (isDark) Color.White.copy(alpha = 0.22f) else primary.copy(alpha = 0.26f)
                    )
                    .padding(horizontal = 18.dp, vertical = 8.dp)
            ) {
                Text(
                    text = stringResource(R.string.galaxy_welcome_skip),
                    style = MaterialTheme.typography.labelMedium,
                    color = when {
                        isDark -> Color.White.copy(alpha = 0.84f)
                        isFemale -> Color(0xFF2B1B22).copy(alpha = 0.80f)
                        else -> Color(0xFF0F172A).copy(alpha = 0.78f)
                    }
                )
            }
        }
    }
}

private fun hOffsetDp(density: Float, dp: Float): Float = dp * density
