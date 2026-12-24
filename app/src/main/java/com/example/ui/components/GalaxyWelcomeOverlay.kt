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
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random
import kotlinx.coroutines.launch

private const val GALAXY_WELCOME_DURATION_MS = 3_150
private const val STAR_PARTICLE_COUNT = 160
private const val BURST_SPARK_COUNT = 44

private class GalaxyStarSeed(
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

private class BurstSparkSeed(
    val angleRad: Float,
    val speedFrac: Float,
    val sizeDp: Float,
    val colorMix: Float,
    val isDiamond: Boolean
)

/**
 * Full-screen first-launch welcome animation (~3.15s) styled as luminous twin galaxy rivers
 * swirling and converging into a radiant starlight core that blooms into the app emblem
 * before dissolving seamlessly into the onboarding screen beneath.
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
                        durationMillis = 220,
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

    val stars = remember {
        val rng = Random(20261219)
        Array(STAR_PARTICLE_COUNT) { idx ->
            val arm = idx % 3
            val armBase = (arm * (2.0 * PI / 3.0)).toFloat()
            val spread = (rng.nextFloat() - 0.5f) * 1.15f
            GalaxyStarSeed(
                armIndex = arm,
                baseAngleRad = armBase + spread,
                startRadiusFrac = 0.42f + rng.nextFloat() * 0.72f,
                spiralTurns = 1.05f + rng.nextFloat() * 0.85f,
                speedScale = 0.82f + rng.nextFloat() * 0.36f,
                lateralJitter = (rng.nextFloat() - 0.5f) * 0.08f,
                sizeDp = 1.1f + rng.nextFloat() * 2.5f,
                colorMix = rng.nextFloat(),
                isDiamond = idx % 7 == 0,
                phaseOffset = rng.nextFloat() * (2f * PI.toFloat()),
                releaseDelay = (idx.toFloat() / STAR_PARTICLE_COUNT) * 0.18f
            )
        }
    }

    val burstSparks = remember {
        val rng = Random(91827364)
        Array(BURST_SPARK_COUNT) { idx ->
            BurstSparkSeed(
                angleRad = (rng.nextFloat() * 2f * PI.toFloat()),
                speedFrac = 0.16f + rng.nextFloat() * 0.56f,
                sizeDp = 1.2f + rng.nextFloat() * 2.6f,
                colorMix = rng.nextFloat(),
                isDiamond = idx % 4 == 0
            )
        }
    }

    val ambientStars = remember {
        val rng = Random(551209)
        FloatArray(72 * 4) { i ->
            when (i % 4) {
                0 -> rng.nextFloat() // x frac
                1 -> rng.nextFloat() // y frac
                2 -> 0.7f + rng.nextFloat() * 1.5f // radius dp
                else -> rng.nextFloat() * (2f * PI.toFloat()) // twinkle phase
            }
        }
    }

    val reusableStarPath = remember { Path() }
    val reusableRibbonPath = remember { Path() }
    val excavatorPath = remember { Path() }

    // Palette tuned for deep cosmic velvet in dark mode and luminous aurora dawn in light mode
    val deepBgCenter = when {
        isFemale && isDark -> Color(0xFF1F1440)
        isFemale -> Color(0xFFFFF6F9)
        isDark -> Color(0xFF0F2142)
        else -> Color(0xFFE0F2FE)
    }
    val deepBgMid = when {
        isFemale && isDark -> Color(0xFF110B28)
        isFemale -> Color(0xFFFCEBF1)
        isDark -> Color(0xFF071022)
        else -> Color(0xFFCADFFD)
    }
    val deepBgEdge = when {
        isFemale && isDark -> Color(0xFF070511)
        isFemale -> Color(0xFFF5D4E0)
        isDark -> Color(0xFF030612)
        else -> Color(0xFF9EC5F8)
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
    val streamColorC = if (isDark) Color(0xFFFDE68A) else Color(0xFFF59E0B)
    val coreWhite = if (isDark) Color(0xFFFFFFFF) else Color(0xFFFFFDF7)
    val accentCyan = lerp(primary, streamColorA, 0.55f)
    val accentGold = lerp(tertiary, streamColorC, 0.65f)
    val accentViolet = lerp(secondary, streamColorB, 0.65f)

    Box(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer { alpha = exitAlpha.value }
            .semantics { contentDescription = description }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {
                    if (!hasTriggeredFinish && progress.value >= 0.16f) {
                        finishOnce(animateOut = true)
                    }
                }
            )
            .testTag("galaxy_welcome_overlay")
    ) {
        // Pure draw-phase cosmic river canvas
        Canvas(modifier = Modifier.fillMaxSize()) {
            val t = progress.value.coerceIn(0f, 1f)
            val w = size.width
            val h = size.height
            if (w <= 0f || h <= 0f) return@Canvas
            val cx = w * 0.5f
            val cy = (h * 0.5f - 32.dp.toPx()).coerceAtLeast(h * 0.30f)
            val minDim = min(w, h)
            val maxDim = kotlin.math.max(w, h)
            val halfDiag = kotlin.math.hypot(w * 0.5f, h * 0.5f).coerceAtLeast(1f)

            // Smooth veil fade-out during the final dissolve stage (0.76 -> 1.0)
            val veilAlpha = if (t < 0.76f) 1f else {
                val ft = ((t - 0.76f) / 0.24f).coerceIn(0f, 1f)
                (1f - ft * ft * (3f - 2f * ft)).coerceIn(0f, 1f)
            }
            if (veilAlpha <= 0.004f) return@Canvas

            // 1. Deep cosmic atmospheric sky backdrop
            drawRect(
                brush = Brush.radialGradient(
                    colorStops = arrayOf(
                        0.0f to deepBgCenter.copy(alpha = veilAlpha * (if (isDark) 0.99f else 0.97f)),
                        0.45f to deepBgMid.copy(alpha = veilAlpha * (if (isDark) 0.985f else 0.95f)),
                        1.0f to deepBgEdge.copy(alpha = veilAlpha * (if (isDark) 0.995f else 0.94f))
                    ),
                    center = Offset(cx, cy),
                    radius = (halfDiag * 1.15f).coerceAtLeast(1f)
                )
            )

            // 2. Soft twinkling background starfield
            val fieldFadeIn = (t / 0.16f).coerceIn(0f, 1f)
            val fieldAlpha = fieldFadeIn * veilAlpha
            for (i in 0 until 72) {
                val base = i * 4
                val sx = ambientStars[base] * w
                val sy = ambientStars[base + 1] * h
                val sr = ambientStars[base + 2].dp.toPx()
                val phase = ambientStars[base + 3]
                val twinkle = 0.45f + 0.55f * sin(t * 14f + phase)
                val starColor = when (i % 3) {
                    0 -> coreWhite
                    1 -> accentCyan
                    else -> accentGold
                }
                drawCircle(
                    color = starColor.copy(alpha = fieldAlpha * twinkle * (if (isDark) 0.65f else 0.48f)),
                    radius = sr,
                    center = Offset(sx, sy)
                )
            }

            // 3. Swirling luminous nebula aura ribbons rotating inward
            val convergeT = ((t - 0.02f) / 0.62f).coerceIn(0f, 1f)
            val easedConverge = convergeT.pow(1.45f)
            val nebulaAlpha = (
                ((t / 0.20f).coerceIn(0f, 1f)) *
                    (1f - ((t - 0.66f) / 0.28f).coerceIn(0f, 1f))
                ) * veilAlpha
            if (nebulaAlpha > 0.01f) {
                val ribbonSpin = t * 148f
                rotate(degrees = ribbonSpin, pivot = Offset(cx, cy)) {
                    for (arm in 0 until 3) {
                        val armAngleDeg = arm * 120f
                        val armColor = when (arm) {
                            0 -> accentCyan
                            1 -> accentViolet
                            else -> accentGold
                        }
                        rotate(degrees = armAngleDeg, pivot = Offset(cx, cy)) {
                            val outerSpan = (maxDim * (0.64f - easedConverge * 0.42f)).coerceAtLeast(1f)
                            reusableRibbonPath.rewind()
                            reusableRibbonPath.moveTo(cx + outerSpan * 0.96f, cy - outerSpan * 0.14f)
                            reusableRibbonPath.cubicTo(
                                cx + outerSpan * 0.72f, cy + outerSpan * 0.46f,
                                cx + outerSpan * 0.26f, cy + outerSpan * 0.34f,
                                cx, cy
                            )
                            drawPath(
                                path = reusableRibbonPath,
                                brush = Brush.linearGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        armColor.copy(alpha = nebulaAlpha * (if (isDark) 0.18f else 0.22f)),
                                        coreWhite.copy(alpha = nebulaAlpha * (if (isDark) 0.26f else 0.24f))
                                    ),
                                    start = Offset(cx + outerSpan, cy),
                                    end = Offset(cx, cy)
                                ),
                                style = Stroke(
                                    width = (26.dp.toPx() * (1f - easedConverge * 0.50f)).coerceAtLeast(4.dp.toPx()),
                                    cap = StrokeCap.Round
                                )
                            )
                            // Thin luminous core filament riding inside each nebula arm
                            drawPath(
                                path = reusableRibbonPath,
                                brush = Brush.linearGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        armColor.copy(alpha = nebulaAlpha * (if (isDark) 0.52f else 0.46f)),
                                        coreWhite.copy(alpha = nebulaAlpha * 0.72f)
                                    ),
                                    start = Offset(cx + outerSpan, cy),
                                    end = Offset(cx, cy)
                                ),
                                style = Stroke(
                                    width = (2.4.dp.toPx() * (1f - easedConverge * 0.2f)).coerceAtLeast(1.dp.toPx()),
                                    cap = StrokeCap.Round
                                )
                            )
                        }
                    }
                }
            }

            // 4. Delicate celestial astrolabe rings around the singularity
            val ringBuild = ((t - 0.14f) / 0.42f).coerceIn(0f, 1f)
            val ringFade = 1f - ((t - 0.70f) / 0.24f).coerceIn(0f, 1f)
            val ringAlpha = ringBuild * ringFade * veilAlpha
            if (ringAlpha > 0.01f) {
                val r1 = minDim * (0.28f + 0.04f * sin(t * 6f))
                val r2 = minDim * (0.39f - 0.09f * easedConverge)
                drawCircle(
                    color = accentCyan.copy(alpha = ringAlpha * (if (isDark) 0.24f else 0.26f)),
                    radius = r1,
                    center = Offset(cx, cy),
                    style = Stroke(width = 1.dp.toPx())
                )
                drawCircle(
                    color = accentGold.copy(alpha = ringAlpha * (if (isDark) 0.20f else 0.22f)),
                    radius = r2,
                    center = Offset(cx, cy),
                    style = Stroke(width = 0.85.dp.toPx())
                )
            }

            // 5. Flowing & converging galaxy river particles with luminous velocity trails
            for (i in stars.indices) {
                val s = stars[i]
                val localT = (((t - s.releaseDelay) / (0.64f - s.releaseDelay * 0.5f)) * s.speedScale)
                    .coerceIn(0f, 1.15f)
                if (localT <= 0.005f || localT > 1.04f) continue

                val lifeT = localT.coerceIn(0f, 1f)
                // Accelerate smoothly inward as particles approach the gravitational heart
                val radCurve = (1f - lifeT).pow(1.62f)
                val currentR = maxDim * s.startRadiusFrac * radCurve
                val angle = s.baseAngleRad + lifeT * s.spiralTurns * (2f * PI.toFloat()) * 0.65f +
                    s.lateralJitter * sin(lifeT * 12f + s.phaseOffset)

                val px = cx + cos(angle) * currentR
                val py = cy + sin(angle) * currentR * 0.90f // gentle orbital ellipse tilt

                // Previous position for velocity-stretched comet ribbon tail
                val prevLife = (lifeT - 0.042f - 0.028f * (1f - radCurve)).coerceAtLeast(0f)
                val prevR = maxDim * s.startRadiusFrac * (1f - prevLife).pow(1.62f)
                val prevAngle = s.baseAngleRad + prevLife * s.spiralTurns * (2f * PI.toFloat()) * 0.65f +
                    s.lateralJitter * sin(prevLife * 12f + s.phaseOffset)
                val prevX = cx + cos(prevAngle) * prevR
                val prevY = cy + sin(prevAngle) * prevR * 0.90f

                val fadeIn = (lifeT / 0.14f).coerceIn(0f, 1f)
                val fadeOut = (1f - ((lifeT - 0.86f) / 0.14f).coerceIn(0f, 1f))
                val pAlpha = fadeIn * fadeOut * veilAlpha
                if (pAlpha <= 0.01f) continue

                val particleColor = when {
                    s.colorMix < 0.42f -> accentCyan
                    s.colorMix < 0.72f -> accentViolet
                    s.colorMix < 0.90f -> coreWhite
                    else -> accentGold
                }
                val headR = (s.sizeDp * (0.78f + 0.55f * (1f - radCurve))).dp.toPx()

                // Soft luminous trail
                drawLine(
                    brush = Brush.linearGradient(
                        colors = listOf(Color.Transparent, particleColor.copy(alpha = pAlpha * 0.74f)),
                        start = Offset(prevX, prevY),
                        end = Offset(px, py)
                    ),
                    start = Offset(prevX, prevY),
                    end = Offset(px, py),
                    strokeWidth = headR * 1.15f,
                    cap = StrokeCap.Round
                )

                // Soft glow halo on brighter stars
                if (s.sizeDp > 2.2f || s.isDiamond) {
                    drawCircle(
                        color = particleColor.copy(alpha = pAlpha * (if (isDark) 0.24f else 0.18f)),
                        radius = headR * 3.1f,
                        center = Offset(px, py)
                    )
                }

                if (s.isDiamond) {
                    drawFourPointStar(
                        path = reusableStarPath,
                        center = Offset(px, py),
                        outerRadius = headR * 2.15f,
                        color = lerp(particleColor, coreWhite, 0.52f).copy(alpha = pAlpha * 0.95f)
                    )
                } else {
                    drawCircle(
                        color = lerp(particleColor, coreWhite, 0.40f).copy(alpha = pAlpha),
                        radius = headR,
                        center = Offset(px, py)
                    )
                }
            }

            // 6. Central growing starlight singularity feeding off the converging streams
            val chargeBuild = ((t - 0.10f) / 0.52f).coerceIn(0f, 1f)
            val coreGlowRadius = minDim * (0.08f + chargeBuild * 0.26f)
            val postBloomFade = 1f - ((t - 0.66f) / 0.30f).coerceIn(0f, 1f)
            if (chargeBuild > 0.01f && postBloomFade > 0.01f) {
                val coreIntensity = (chargeBuild * 0.85f * postBloomFade * veilAlpha)
                drawCircle(
                    brush = Brush.radialGradient(
                        colorStops = arrayOf(
                            0.0f to coreWhite.copy(alpha = coreIntensity * 0.85f),
                            0.28f to accentCyan.copy(alpha = coreIntensity * 0.52f),
                            0.62f to accentViolet.copy(alpha = coreIntensity * 0.22f),
                            1.0f to Color.Transparent
                        ),
                        center = Offset(cx, cy),
                        radius = coreGlowRadius * 1.45f
                    ),
                    radius = coreGlowRadius * 1.45f,
                    center = Offset(cx, cy)
                )
            }

            // 7. Supernova bloom shockwave & outward shimmering stardust burst (t >= 0.59)
            if (t >= 0.59f) {
                val bt = ((t - 0.59f) / 0.34f).coerceIn(0f, 1f)
                val waveEased = 1f - (1f - bt).pow(2.4f)
                val waveAlpha = (1f - bt).pow(1.45f) * veilAlpha

                // Soft radiant flash bloom
                val flashT = ((t - 0.59f) / 0.16f).coerceIn(0f, 1f)
                val flashAlpha = sin(flashT * PI).toFloat().coerceIn(0f, 1f) * veilAlpha
                if (flashAlpha > 0.01f) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                coreWhite.copy(alpha = flashAlpha * (if (isDark) 0.72f else 0.62f)),
                                accentCyan.copy(alpha = flashAlpha * 0.30f),
                                Color.Transparent
                            ),
                            center = Offset(cx, cy),
                            radius = minDim * (0.20f + flashT * 0.38f)
                        ),
                        radius = minDim * (0.20f + flashT * 0.38f),
                        center = Offset(cx, cy)
                    )
                }

                // Dual luminous shockwave rings
                drawCircle(
                    color = coreWhite.copy(alpha = waveAlpha * 0.76f),
                    radius = minDim * (0.09f + waveEased * 0.62f),
                    center = Offset(cx, cy),
                    style = Stroke(width = (3.4f * (1f - bt * 0.75f)).dp.toPx())
                )
                drawCircle(
                    color = accentCyan.copy(alpha = waveAlpha * 0.55f),
                    radius = minDim * (0.06f + waveEased * 0.48f),
                    center = Offset(cx, cy),
                    style = Stroke(width = (1.6f * (1f - bt * 0.6f)).dp.toPx())
                )

                // Outward exploding stardust sparks
                for (i in burstSparks.indices) {
                    val sp = burstSparks[i]
                    val dist = minDim * sp.speedFrac * (1f - (1f - bt).pow(2.1f))
                    val sx = cx + cos(sp.angleRad) * dist
                    val sy = cy + sin(sp.angleRad) * dist - bt * bt * 18.dp.toPx()
                    val spColor = when {
                        sp.colorMix < 0.38f -> coreWhite
                        sp.colorMix < 0.72f -> accentCyan
                        else -> accentGold
                    }
                    val spR = (sp.sizeDp * (1f - bt * 0.5f)).dp.toPx()
                    if (sp.isDiamond) {
                        drawFourPointStar(
                            path = reusableStarPath,
                            center = Offset(sx, sy),
                            outerRadius = spR * 2.0f,
                            color = spColor.copy(alpha = waveAlpha * 0.92f)
                        )
                    } else {
                        drawCircle(
                            color = spColor.copy(alpha = waveAlpha * 0.88f),
                            radius = spR,
                            center = Offset(sx, sy)
                        )
                    }
                }
            }
        }

        // Center born emblem + title emerging out of the supernova core (t: 0.58 -> 1.0)
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .graphicsLayer {
                    val t = progress.value
                    val riseT = ((t - 0.56f) / 0.17f).coerceIn(0f, 1f)
                    val easedRise = FlightMotion.EmphasizedDecelerate.transform(riseT)
                    val exitT = ((t - 0.78f) / 0.20f).coerceIn(0f, 1f)
                    val a = easedRise * (1f - exitT)
                    alpha = a
                    val s = (0.58f + easedRise * 0.42f) + exitT * 0.08f
                    scaleX = s
                    scaleY = s
                    translationY = -hOffsetDp(density, 32f) + (1f - easedRise) * 20.dp.toPx() - exitT * 14.dp.toPx()
                },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(84.dp)
                    .liquidGlass(
                        shape = CircleShape,
                        tier = LiquidGlassTier.KEY,
                        tint = if (isDark) {
                            Color.White.copy(alpha = 0.14f)
                        } else {
                            Color.White.copy(alpha = 0.76f)
                        },
                        borderColor = if (isDark) {
                            accentCyan.copy(alpha = 0.75f)
                        } else {
                            primary.copy(alpha = 0.62f)
                        },
                        borderWidth = 1.6.dp
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (isFemale) {
                    Canvas(modifier = Modifier.size(54.dp)) {
                        drawVectorExcavator(
                            center = Offset(size.width * 0.44f, size.height * 0.56f),
                            scalePx = size.minDimension * 0.88f,
                            boomAngleDeg = -34f,
                            stickAngleDeg = 60f,
                            bucketAngleDeg = 46f,
                            beaconGlow = 0.85f,
                            path = excavatorPath
                        )
                    }
                } else {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Send,
                        contentDescription = null,
                        tint = if (isDark) Color.White else primary,
                        modifier = Modifier
                            .size(38.dp)
                            .graphicsLayer { rotationZ = -35f }
                    )
                }
            }
            Spacer(modifier = Modifier.height(18.dp))
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.displaySmall.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 6.sp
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
                    letterSpacing = 2.6.sp
                ),
                color = when {
                    isFemale && isDark -> Color(0xFFDDD6FE)
                    isFemale -> Color(0xFFA63B64)
                    isDark -> Color(0xFFBAE6FD)
                    else -> Color(0xFF0369A1)
                },
                textAlign = TextAlign.Center
            )
        }

        // Subtle frosted liquid-glass skip pill with guaranteed 48.dp touch target
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 26.dp)
                .minimumInteractiveComponentSize()
                .graphicsLayer {
                    val t = progress.value
                    val fadeIn = ((t - 0.12f) / 0.14f).coerceIn(0f, 1f)
                    val fadeOut = 1f - ((t - 0.72f) / 0.14f).coerceIn(0f, 1f)
                    alpha = fadeIn * fadeOut
                }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {
                        val t = progress.value
                        if (!hasTriggeredFinish && t in 0.10f..0.86f) {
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
                        tint = if (isDark) Color.White.copy(alpha = 0.12f) else Color.White.copy(alpha = 0.56f),
                        borderColor = if (isDark) Color.White.copy(alpha = 0.24f) else primary.copy(alpha = 0.28f)
                    )
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Text(
                    text = stringResource(R.string.galaxy_welcome_skip),
                    style = MaterialTheme.typography.labelMedium,
                    color = when {
                        isDark -> Color.White.copy(alpha = 0.85f)
                        isFemale -> Color(0xFF2B1B22).copy(alpha = 0.80f)
                        else -> Color(0xFF0F172A).copy(alpha = 0.78f)
                    }
                )
            }
        }
    }
}

private fun hOffsetDp(density: Float, dp: Float): Float = dp * density
