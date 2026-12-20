package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.ExcavatorSoilGold
import com.example.ui.theme.ExcavatorYellow
import com.example.ui.theme.GeyserPrismPink
import com.example.ui.theme.GeyserPrismViolet
import com.example.ui.theme.GeyserSkyRoseMist
import com.example.ui.theme.GeyserWaterAqua
import com.example.ui.theme.GeyserWaterBlue
import com.example.ui.theme.GeyserWaterCore
import com.example.ui.theme.GeyserWaterLight
import com.example.ui.theme.SakuraGeyserSkyBottom
import com.example.ui.theme.SakuraGeyserSkyMid
import com.example.ui.theme.SakuraGeyserSkyZenith
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

private const val GEYSER_DROP_COUNT = 84
private const val GEYSER_FIREFLY_COUNT = 52
private const val GEYSER_COLUMN_STREAK_COUNT = 14
private const val GEYSER_GEM_COUNT = 10

private data class GeyserDropSeed(
    val side: Float,
    val vxFactor: Float,
    val vyFactor: Float,
    val gravityFactor: Float,
    val delay: Float,
    val life: Float,
    val sizeDp: Float,
    val kind: Int // 0 = velocity-aligned water teardrop, 1 = pearl mist orb, 2 = diamond star, 3 = pink quartz glint
)

private data class GeyserFireflySeed(
    val nx: Float,
    val ny: Float,
    val sizeDp: Float,
    val speed: Float,
    val phase: Float,
    val tintIndex: Int
)

private data class GeyserStreakSeed(
    val xFrac: Float,
    val phase: Float,
    val speed: Float,
    val lenFrac: Float,
    val widthDp: Float
)

private data class GeyserGemSeed(
    val side: Float,
    val vxFactor: Float,
    val vyFactor: Float,
    val delay: Float,
    val life: Float,
    val sizeDp: Float,
    val spinDeg: Float,
    val tintIndex: Int
)

private val GEYSER_DROP_SEEDS: List<GeyserDropSeed> = run {
    val rng = Random(20260520)
    List(GEYSER_DROP_COUNT) { idx ->
        val side = if (idx % 2 == 0) 1f else -1f
        val isTallCrown = idx % 3 == 0
        GeyserDropSeed(
            side = side,
            vxFactor = if (isTallCrown) 0.04f + rng.nextFloat() * 0.22f else 0.14f + rng.nextFloat() * 0.34f,
            vyFactor = if (isTallCrown) 0.16f + rng.nextFloat() * 0.20f else 0.08f + rng.nextFloat() * 0.20f,
            gravityFactor = 0.56f + rng.nextFloat() * 0.34f,
            delay = 0.08f + rng.nextFloat() * 0.56f,
            life = 0.32f + rng.nextFloat() * 0.28f,
            sizeDp = 2.6f + rng.nextFloat() * 4.8f,
            kind = when {
                idx % 7 == 0 -> 3
                idx % 5 == 0 -> 2
                idx % 2 == 0 -> 0
                else -> 1
            }
        )
    }
}

private val GEYSER_GEM_SEEDS: List<GeyserGemSeed> = run {
    val rng = Random(775520)
    List(GEYSER_GEM_COUNT) { idx ->
        GeyserGemSeed(
            side = if (idx % 2 == 0) 1f else -1f,
            vxFactor = 0.10f + rng.nextFloat() * 0.24f,
            vyFactor = 0.14f + rng.nextFloat() * 0.14f,
            delay = 0.12f + rng.nextFloat() * 0.42f,
            life = 0.40f + rng.nextFloat() * 0.22f,
            sizeDp = 5.5f + rng.nextFloat() * 4.5f,
            spinDeg = (if (idx % 2 == 0) 1f else -1f) * (180f + rng.nextFloat() * 200f),
            tintIndex = idx % 3
        )
    }
}

private val GEYSER_STREAK_SEEDS: List<GeyserStreakSeed> = run {
    val rng = Random(314159)
    List(GEYSER_COLUMN_STREAK_COUNT) { idx ->
        GeyserStreakSeed(
            xFrac = -0.85f + (idx.toFloat() / (GEYSER_COLUMN_STREAK_COUNT - 1)) * 1.70f,
            phase = rng.nextFloat(),
            speed = 1.6f + rng.nextFloat() * 1.6f,
            lenFrac = 0.10f + rng.nextFloat() * 0.14f,
            widthDp = 1.2f + rng.nextFloat() * 2.2f
        )
    }
}

private val GEYSER_FIREFLY_SEEDS: List<GeyserFireflySeed> = run {
    val rng = Random(918273)
    List(GEYSER_FIREFLY_COUNT) { idx ->
        GeyserFireflySeed(
            nx = rng.nextFloat(),
            ny = rng.nextFloat(),
            sizeDp = if (idx % 6 == 0) 2.8f + rng.nextFloat() * 2.2f else 1.2f + rng.nextFloat() * 1.6f,
            speed = 0.6f + rng.nextFloat() * 1.8f,
            phase = rng.nextFloat() * (2.0 * PI).toFloat(),
            tintIndex = idx % 4
        )
    }
}

/**
 * Dreamy full-screen Starlight Groundwater Crystal Geyser Easter egg triggered by long-pressing
 * the Female Miner excavator dial. Shares [RocketEasterEggState] so charge/cancel/abort logic is
 * 100% consistent with zero code duplication.
 */
@Composable
fun CrystalGeyserOverlay(
    state: RocketEasterEggState,
    modifier: Modifier = Modifier
) {
    val launchCd = stringResource(R.string.geyser_launch_cd)
    val excPath = remember { Path() }
    val starPath = remember { Path() }
    val plumePath = remember { Path() }

    val blockInputModifier = if (state.isLaunching) {
        Modifier.pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent()
                    if (state.launchProgress.value < 0.84f) {
                        event.changes.forEach { it.consume() }
                    }
                }
            }
        }
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .then(blockInputModifier)
            .semantics {
                if (state.isLaunching) {
                    contentDescription = launchCd
                }
            }
            .testTag("crystal_geyser_overlay")
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawWithCache {
                    val skyBrush = Brush.verticalGradient(
                        0.00f to SakuraGeyserSkyZenith,
                        0.36f to SakuraGeyserSkyMid,
                        0.72f to GeyserSkyRoseMist,
                        1.00f to SakuraGeyserSkyBottom
                    )
                    val rockBrush = Brush.verticalGradient(
                        colors = listOf(Color(0xFF331830), Color(0xFF190C18)),
                        startY = size.height * 0.78f,
                        endY = size.height
                    )
                    onDrawBehind {
                        val charge = state.chargeAnim.value
                        val t = state.launchProgress.value
                        val phase = state.phaseSeconds

                        if (state.isLaunching) {
                            val fade = when {
                                t < 0.08f -> t / 0.08f
                                t > 0.80f -> ((1f - t) / 0.20f).coerceIn(0f, 1f)
                                else -> 1f
                            }
                            drawCrystalGeyserScene(
                                t = t,
                                fade = fade,
                                phase = phase,
                                skyBrush = skyBrush,
                                rockBrush = rockBrush,
                                excPath = excPath,
                                starPath = starPath,
                                plumePath = plumePath
                            )
                        } else if (charge > 0.004f) {
                            // Dreamy rising water-resonance mist while holding the excavator dial
                            val origin = if (state.dialCenterInRoot != Offset.Unspecified) {
                                state.dialCenterInRoot - state.overlayTopLeftInRoot
                            } else {
                                Offset(size.width * 0.5f, size.height * 0.52f)
                            }
                            drawRect(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        GeyserPrismPink.copy(alpha = 0.34f * charge),
                                        GeyserWaterAqua.copy(alpha = 0.16f * charge),
                                        SakuraGeyserSkyZenith.copy(alpha = 0.62f * charge)
                                    ),
                                    center = origin,
                                    radius = maxOf(size.width, size.height) * 0.85f
                                )
                            )
                            // Gentle shimmering rising starlight bubbles around dial
                            for (i in 0 until 14) {
                                val angle = i * (2f * PI.toFloat() / 14f) + phase * 1.15f
                                val dist = (108.dp.toPx() + sin(phase * 3f + i) * 14.dp.toPx()) * (0.8f + charge * 0.35f)
                                val bx = origin.x + cos(angle) * dist
                                val by = origin.y + sin(angle) * dist - charge * 26.dp.toPx()
                                drawFourPointStar(
                                    path = starPath,
                                    center = Offset(bx, by),
                                    outerRadius = (4.dp.toPx() + charge * 3.5.dp.toPx()),
                                    color = if (i % 2 == 0) GeyserWaterLight.copy(alpha = charge * 0.9f)
                                    else GeyserPrismPink.copy(alpha = charge * 0.85f)
                                )
                            }
                        }
                    }
                }
        )

        // Dreamy celebration banner floating above the sparkling prism arch
        if (state.isLaunching) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 104.dp)
                    .graphicsLayer {
                        val t = state.launchProgress.value
                        val a = when {
                            t < 0.14f -> 0f
                            t < 0.24f -> (t - 0.14f) / 0.10f
                            t > 0.76f -> ((1f - t) / 0.24f).coerceIn(0f, 1f)
                            else -> 1f
                        }
                        val s = when {
                            t < 0.26f -> 0.82f + 0.22f * ((t - 0.14f) / 0.12f).coerceIn(0f, 1f)
                            else -> 1.04f - ((t - 0.26f) / 0.6f).coerceIn(0f, 1f) * 0.04f
                        }
                        alpha = a
                        scaleX = s
                        scaleY = s
                        translationY = (1f - a) * 18.dp.toPx()
                    }
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = stringResource(R.string.geyser_launch_title),
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontWeight = FontWeight.ExtraBold,
                            shadow = Shadow(
                                color = GeyserPrismPink.copy(alpha = 0.85f),
                                offset = Offset.Zero,
                                blurRadius = 24f
                            )
                        ),
                        color = GeyserWaterCore,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = Color.White.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, GeyserPrismPink.copy(alpha = 0.68f))
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                        ) {
                            Icon(
                                imageVector = AppIcons.Star,
                                contentDescription = null,
                                tint = ExcavatorYellow,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = stringResource(R.string.geyser_launch_badge),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = GeyserWaterCore
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun DrawScope.drawCrystalGeyserScene(
    t: Float,
    fade: Float,
    phase: Float,
    skyBrush: Brush,
    rockBrush: Brush,
    excPath: Path,
    starPath: Path,
    plumePath: Path
) {
    val w = size.width
    val h = size.height
    val cx = w * 0.5f
    val groundY = h * 0.80f

    // 1. Dreamy twilight rose-indigo backdrop + luminous aurora curtains
    drawRect(brush = skyBrush, alpha = fade)
    for (band in 0..2) {
        val sway = sin(phase * 1.15f + band * 1.7f) * w * 0.09f
        val auroraColor = when (band) {
            0 -> GeyserPrismPink
            1 -> GeyserWaterAqua
            else -> GeyserPrismViolet
        }
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(auroraColor.copy(alpha = 0.28f * fade), Color.Transparent),
                center = Offset(cx + sway + (band - 1) * w * 0.26f, h * (0.28f + band * 0.08f)),
                radius = w * 0.60f
            ),
            radius = w * 0.60f,
            center = Offset(cx + sway + (band - 1) * w * 0.26f, h * (0.28f + band * 0.08f))
        )
    }

    // 2. Floating starlight fireflies & prism dust motes
    for (seed in GEYSER_FIREFLY_SEEDS) {
        val py = ((seed.ny - t * 0.24f * seed.speed) % 1f + 1f) % 1f * h * 0.86f
        val px = seed.nx * w + sin(phase * seed.speed + seed.phase) * 11.dp.toPx()
        val twinkle = 0.40f + 0.60f * sin(phase * 3.3f + seed.phase)
        val tint = when (seed.tintIndex) {
            0 -> GeyserWaterCore
            1 -> GeyserWaterLight
            2 -> GeyserPrismPink
            else -> ExcavatorSoilGold
        }
        if (seed.sizeDp > 2.6f) {
            drawFourPointStar(
                path = starPath,
                center = Offset(px, py),
                outerRadius = seed.sizeDp.dp.toPx() * (0.85f + 0.35f * twinkle),
                color = tint.copy(alpha = fade * twinkle * 0.90f)
            )
        } else {
            drawCircle(
                color = tint.copy(alpha = fade * twinkle * 0.72f),
                radius = seed.sizeDp.dp.toPx(),
                center = Offset(px, py)
            )
        }
    }

    // 3. Eruption timeline height envelope
    val riseU = when {
        t < 0.16f -> 1f - (1f - t / 0.16f).pow(3)
        t < 0.70f -> 1f + 0.032f * sin(phase * 9.5f)
        else -> (1f - (t - 0.70f) / 0.30f).coerceIn(0f, 1f).pow(0.85f)
    }
    val crownEnv = when {
        t < 0.10f -> 0f
        t < 0.24f -> 1f - (1f - (t - 0.10f) / 0.14f).pow(2)
        t > 0.72f -> (1f - (t - 0.72f) / 0.28f).coerceIn(0f, 1f)
        else -> 1f
    }
    val maxPlumeH = h * 0.54f
    val plumeH = maxPlumeH * riseU.coerceAtLeast(0f)
    val topY = groundY - plumeH

    // 4. Prismatic mist rainbow arc curving softly across the fountain crown
    if (crownEnv > 0.02f) {
        val rainbowAlpha = crownEnv * fade * 0.26f
        val rColors = listOf(GeyserPrismPink, ExcavatorSoilGold, GeyserWaterAqua, GeyserPrismViolet)
        rColors.forEachIndexed { idx, col ->
            val rw = w * (0.40f + idx * 0.024f)
            val rh = 112.dp.toPx() + idx * 9.dp.toPx()
            drawArc(
                color = col.copy(alpha = rainbowAlpha),
                startAngle = 195f,
                sweepAngle = 150f,
                useCenter = false,
                topLeft = Offset(cx - rw, topY - rh * 0.26f),
                size = Size(rw * 2f, rh * 1.45f),
                style = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round)
            )
        }
    }

    // 5. Layered volumetric crystal water column + flanking side jets + internal rushing shimmer streaks
    if (plumeH > 8f) {
        // Outer luminous rose-aqua atmospheric glow
        drawOval(
            brush = Brush.verticalGradient(
                colors = listOf(
                    GeyserPrismPink.copy(alpha = 0.30f * fade),
                    GeyserWaterAqua.copy(alpha = 0.38f * fade),
                    Color.Transparent
                ),
                startY = topY - 46.dp.toPx(),
                endY = groundY + 30.dp.toPx()
            ),
            topLeft = Offset(cx - 88.dp.toPx(), topY - 32.dp.toPx()),
            size = Size(176.dp.toPx(), plumeH + 54.dp.toPx())
        )

        // Flanking secondary jets arching gently outward from the fissure
        for (side in listOf(-1f, 1f)) {
            val sideH = plumeH * 0.68f
            val sideTopY = groundY - sideH
            plumePath.rewind()
            plumePath.moveTo(cx + side * 14.dp.toPx(), groundY + 4.dp.toPx())
            plumePath.cubicTo(
                cx + side * 26.dp.toPx(), groundY - sideH * 0.45f,
                cx + side * 44.dp.toPx(), sideTopY + sideH * 0.14f,
                cx + side * 66.dp.toPx(), sideTopY + 12.dp.toPx()
            )
            drawPath(
                path = plumePath,
                brush = Brush.verticalGradient(
                    colors = listOf(GeyserWaterCore.copy(alpha = 0.62f * fade), GeyserWaterAqua.copy(alpha = 0.48f * fade)),
                    startY = sideTopY,
                    endY = groundY
                ),
                style = Stroke(width = 16.dp.toPx() * riseU.coerceAtLeast(0.3f), cap = StrokeCap.Round)
            )
        }

        // Outer translucent aqua-violet plume
        drawStreamRibbon(
            path = plumePath,
            cx = cx,
            baseY = groundY + 4.dp.toPx(),
            topY = topY,
            baseHalfW = 34.dp.toPx(),
            topHalfW = 58.dp.toPx() * (0.72f + 0.28f * riseU),
            waveAmp = 6.5.dp.toPx(),
            phase = phase * 5.6f,
            brush = Brush.verticalGradient(
                colors = listOf(
                    GeyserPrismViolet.copy(alpha = 0.42f * fade),
                    GeyserWaterAqua.copy(alpha = 0.76f * fade),
                    GeyserWaterBlue.copy(alpha = 0.90f * fade)
                ),
                startY = topY,
                endY = groundY
            )
        )

        // Mid glistening pink-pearl-aqua prism column
        drawStreamRibbon(
            path = plumePath,
            cx = cx,
            baseY = groundY + 4.dp.toPx(),
            topY = topY + 4.dp.toPx(),
            baseHalfW = 22.dp.toPx(),
            topHalfW = 36.dp.toPx(),
            waveAmp = 5.dp.toPx(),
            phase = -phase * 7.2f,
            brush = Brush.verticalGradient(
                colors = listOf(
                    GeyserPrismPink.copy(alpha = 0.68f * fade),
                    GeyserWaterLight.copy(alpha = 0.90f * fade),
                    GeyserWaterAqua.copy(alpha = 0.94f * fade)
                ),
                startY = topY,
                endY = groundY
            )
        )

        // Bright pearlescent white high-pressure core stream
        drawStreamRibbon(
            path = plumePath,
            cx = cx,
            baseY = groundY + 2.dp.toPx(),
            topY = topY + 10.dp.toPx(),
            baseHalfW = 11.dp.toPx(),
            topHalfW = 17.dp.toPx(),
            waveAmp = 3.2.dp.toPx(),
            phase = phase * 9.0f,
            brush = Brush.verticalGradient(
                colors = listOf(
                    GeyserWaterCore.copy(alpha = 0.85f * fade),
                    GeyserWaterCore.copy(alpha = 0.98f * fade),
                    GeyserWaterLight.copy(alpha = 0.95f * fade)
                ),
                startY = topY,
                endY = groundY
            )
        )

        // High-speed vertical shimmering water streaks surging upward inside the jet
        for (st in GEYSER_STREAK_SEEDS) {
            val u = (st.phase + phase * st.speed * 0.45f) % 1f
            val yStart = groundY - plumeH * u
            val yEnd = (yStart - plumeH * st.lenFrac).coerceAtLeast(topY)
            val spreadW = (20.dp.toPx() + u * 26.dp.toPx()) * riseU
            val sx = cx + st.xFrac * spreadW
            val sAlpha = sin(u * PI).toFloat() * fade * 0.72f
            drawLine(
                color = GeyserWaterCore.copy(alpha = sAlpha),
                start = Offset(sx, yStart),
                end = Offset(sx + st.xFrac * 5.dp.toPx(), yEnd),
                strokeWidth = st.widthDp.dp.toPx(),
                cap = StrokeCap.Round
            )
        }

        // 6. EXTRAORDINARY MULTI-LAYERED WATER-TOP SPLASH CROWN at `topY`!
        if (crownEnv > 0.02f) {
            // Sweeping symmetrical parabolic fountain arch fans erupting out of the peak
            val archTiers = 4
            for (side in listOf(-1f, 1f)) {
                for (tier in 0 until archTiers) {
                    val tierFrac = tier.toFloat() / (archTiers - 1)
                    val spanX = w * (0.19f + tierFrac * 0.25f) * (0.78f + 0.22f * crownEnv)
                    val apexLift = (52f + (1f - tierFrac) * 58f + sin(phase * 6.5f + tier * 1.1f) * 8f).dp.toPx() * crownEnv
                    val dropY = topY + (110f + tierFrac * 185f).dp.toPx() * crownEnv
                    val startX = cx + side * (6f + tier * 6f).dp.toPx()
                    val ctrlX = cx + side * spanX * 0.48f
                    val endX = cx + side * spanX

                    // Outer soft translucent aqua-pink spray ribbon
                    plumePath.rewind()
                    plumePath.moveTo(startX, topY + 6.dp.toPx())
                    plumePath.quadraticTo(ctrlX, topY - apexLift, endX, dropY)
                    val tint = when (tier % 3) {
                        0 -> GeyserWaterLight
                        1 -> GeyserPrismPink
                        else -> GeyserWaterAqua
                    }
                    drawPath(
                        path = plumePath,
                        brush = Brush.linearGradient(
                            colors = listOf(
                                GeyserWaterCore.copy(alpha = 0.88f * crownEnv * fade),
                                tint.copy(alpha = 0.56f * crownEnv * fade),
                                Color.Transparent
                            ),
                            start = Offset(startX, topY),
                            end = Offset(endX, dropY)
                        ),
                        style = Stroke(width = (10f - tier * 1.4f).dp.toPx(), cap = StrokeCap.Round)
                    )
                    // Inner crisp foaming highlight filament
                    drawPath(
                        path = plumePath,
                        brush = Brush.linearGradient(
                            colors = listOf(
                                GeyserWaterCore.copy(alpha = 0.96f * crownEnv * fade),
                                GeyserWaterCore.copy(alpha = 0.42f * crownEnv * fade),
                                Color.Transparent
                            ),
                            start = Offset(startX, topY),
                            end = Offset(endX, dropY)
                        ),
                        style = Stroke(width = (3.4f - tier * 0.5f).dp.toPx(), cap = StrokeCap.Round)
                    )
                }
            }

            // Sharp upward crown spray spikes shooting straight above the apex
            for (i in 0 until 9) {
                val spread = (i - 4) / 4f
                val pulse = 0.72f + 0.28f * sin(phase * 11f + i * 1.3f)
                val spikeLen = (68f - kotlin.math.abs(spread) * 28f).dp.toPx() * crownEnv * pulse
                val bx = cx + spread * 28.dp.toPx()
                val tx = cx + spread * 66.dp.toPx()
                drawLine(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            GeyserWaterCore.copy(alpha = 0.92f * crownEnv * fade),
                            (if (i % 2 == 0) GeyserWaterLight else GeyserPrismPink).copy(alpha = 0.48f * crownEnv * fade),
                            Color.Transparent
                        ),
                        start = Offset(bx, topY + 6.dp.toPx()),
                        end = Offset(tx, topY - spikeLen)
                    ),
                    start = Offset(bx, topY + 6.dp.toPx()),
                    end = Offset(tx, topY - spikeLen),
                    strokeWidth = (5.2f - kotlin.math.abs(spread) * 2.2f).dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            // Radiant pearlescent crown mist aura behind foaming lobes
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        GeyserWaterCore.copy(alpha = 0.95f * crownEnv * fade),
                        GeyserPrismPink.copy(alpha = 0.54f * crownEnv * fade),
                        GeyserWaterAqua.copy(alpha = 0.28f * crownEnv * fade),
                        Color.Transparent
                    ),
                    center = Offset(cx, topY - 8.dp.toPx()),
                    radius = 112.dp.toPx() * crownEnv.coerceAtLeast(0.25f)
                ),
                radius = 112.dp.toPx() * crownEnv.coerceAtLeast(0.25f),
                center = Offset(cx, topY - 8.dp.toPx())
            )

            // Layered sculpted foaming blossom puffs crowning the peak
            for (lobe in -4..4) {
                val frac = lobe / 4f
                val bob = sin(phase * 9f + lobe * 1.4f) * 6.dp.toPx()
                val lx = cx + frac * 54.dp.toPx() * crownEnv
                val ly = topY - (14f - kotlin.math.abs(frac) * 18f).dp.toPx() + bob
                val lr = (30f - kotlin.math.abs(frac) * 9f).dp.toPx() * crownEnv
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            GeyserWaterCore.copy(alpha = 0.95f * crownEnv * fade),
                            (if (lobe % 2 == 0) GeyserWaterLight else GeyserPrismPink).copy(alpha = 0.56f * crownEnv * fade),
                            Color.Transparent
                        ),
                        center = Offset(lx, ly - lr * 0.16f),
                        radius = lr
                    ),
                    radius = lr,
                    center = Offset(lx, ly)
                )
            }
        }
    }

    // 7. 84 velocity-aligned sparkling water teardrops, prism glints & stars erupting directly from `topY`!
    for (drop in GEYSER_DROP_SEEDS) {
        val local = (t - drop.delay) / drop.life
        if (local <= 0f || local >= 1f) continue
        val dAlpha = fade * crownEnv.coerceAtLeast(0.25f) * when {
            local < 0.10f -> local / 0.10f
            else -> (1f - (local - 0.10f) / 0.90f).pow(1.3f)
        }
        val vx = drop.side * drop.vxFactor * w
        val vy0 = -drop.vyFactor * h
        val gravity = drop.gravityFactor * h
        val px = cx + vx * local
        val py = topY + 6.dp.toPx() + vy0 * local + 0.5f * gravity * local * local
        val dr = drop.sizeDp.dp.toPx() * (0.72f + 0.34f * sin(local * PI).toFloat())

        when (drop.kind) {
            0 -> {
                // Elongated teardrop streak aligned along velocity vector
                val vyNow = vy0 + gravity * local
                val angDeg = Math.toDegrees(atan2(vyNow.toDouble(), vx.toDouble())).toFloat()
                val streakLen = dr * 3.1f
                val dx = cos(Math.toRadians(angDeg.toDouble())).toFloat() * streakLen
                val dy = sin(Math.toRadians(angDeg.toDouble())).toFloat() * streakLen
                drawLine(
                    color = GeyserWaterLight.copy(alpha = dAlpha * 0.72f),
                    start = Offset(px - dx, py - dy),
                    end = Offset(px, py),
                    strokeWidth = dr * 0.92f,
                    cap = StrokeCap.Round
                )
                drawCircle(
                    color = GeyserWaterCore.copy(alpha = dAlpha * 0.96f),
                    radius = dr * 0.54f,
                    center = Offset(px, py)
                )
            }
            1 -> {
                drawCircle(
                    color = GeyserWaterLight.copy(alpha = dAlpha * 0.65f),
                    radius = dr * 1.15f,
                    center = Offset(px, py)
                )
                drawCircle(
                    color = GeyserWaterCore.copy(alpha = dAlpha * 0.96f),
                    radius = dr * 0.50f,
                    center = Offset(px, py)
                )
            }
            2 -> {
                drawFourPointStar(
                    path = starPath,
                    center = Offset(px, py),
                    outerRadius = dr * 1.6f,
                    color = GeyserWaterCore.copy(alpha = dAlpha * 0.96f)
                )
            }
            else -> {
                drawFourPointStar(
                    path = starPath,
                    center = Offset(px, py),
                    outerRadius = dr * 1.45f,
                    color = GeyserPrismPink.copy(alpha = dAlpha * 0.95f)
                )
            }
        }
    }

    // 8. Soaring tumbling faceted crystal gems launched sky-high from the fountain peak!
    for (gem in GEYSER_GEM_SEEDS) {
        val local = (t - gem.delay) / gem.life
        if (local <= 0f || local >= 1f) continue
        val gAlpha = fade * when {
            local < 0.14f -> local / 0.14f
            local > 0.72f -> (1f - (local - 0.72f) / 0.28f).coerceIn(0f, 1f)
            else -> 1f
        }
        val gx = cx + gem.side * gem.vxFactor * w * local
        val gy = topY - 4.dp.toPx() - gem.vyFactor * h * local + 0.42f * h * local * local
        val gPrimary = when (gem.tintIndex) {
            0 -> GeyserPrismPink
            1 -> ExcavatorYellow
            else -> GeyserWaterAqua
        }
        val gEdge = when (gem.tintIndex) {
            0 -> Color(0xFF9D174D)
            1 -> Color(0xFFB45309)
            else -> Color(0xFF0369A1)
        }
        drawCircle(
            color = gPrimary.copy(alpha = gAlpha * 0.28f),
            radius = gem.sizeDp.dp.toPx() * 2.1f,
            center = Offset(gx, gy)
        )
        drawFacetedCrystalGem(
            path = starPath,
            center = Offset(gx, gy),
            radiusPx = gem.sizeDp.dp.toPx(),
            rotationDeg = local * gem.spinDeg,
            primaryColor = gPrimary,
            highlightColor = GeyserWaterCore,
            edgeColor = gEdge,
            alpha = gAlpha
        )
    }

    // 9. Mineral rock shelf & glowing crystal pool collar at eruption base
    drawRect(
        brush = rockBrush,
        topLeft = Offset(0f, groundY),
        size = Size(w, h - groundY),
        alpha = fade
    )
    drawOval(
        brush = Brush.radialGradient(
            colors = listOf(
                GeyserWaterCore.copy(alpha = 0.94f * fade),
                GeyserWaterAqua.copy(alpha = 0.68f * fade),
                GeyserPrismPink.copy(alpha = 0.24f * fade),
                Color.Transparent
            ),
            center = Offset(cx, groundY + 4.dp.toPx()),
            radius = 136.dp.toPx()
        ),
        topLeft = Offset(cx - 136.dp.toPx(), groundY - 24.dp.toPx()),
        size = Size(272.dp.toPx(), 56.dp.toPx())
    )
    for (r in 0..3) {
        val waveU = ((phase * 0.95f + r * 0.25f) % 1f)
        val rw = 42.dp.toPx() + waveU * 118.dp.toPx()
        val rh = 9.dp.toPx() + waveU * 24.dp.toPx()
        drawOval(
            color = (if (r % 2 == 0) GeyserWaterLight else GeyserPrismPink).copy(alpha = (1f - waveU) * 0.68f * fade),
            topLeft = Offset(cx - rw, groundY + 4.dp.toPx() - rh),
            size = Size(rw * 2f, rh * 2f),
            style = Stroke(width = 1.7.dp.toPx())
        )
    }

    // Cute glowing amber & quartz pebbles scattered beside the fissure
    drawRoundRect(
        color = ExcavatorYellow.copy(alpha = 0.62f * fade),
        topLeft = Offset(cx - 88.dp.toPx(), groundY + 12.dp.toPx()),
        size = Size(12.dp.toPx(), 7.dp.toPx()),
        cornerRadius = CornerRadius(4.dp.toPx())
    )
    drawRoundRect(
        color = GeyserPrismPink.copy(alpha = 0.66f * fade),
        topLeft = Offset(cx + 76.dp.toPx(), groundY + 16.dp.toPx()),
        size = Size(10.dp.toPx(), 6.dp.toPx()),
        cornerRadius = CornerRadius(3.dp.toPx())
    )

    // 10. Articulated excavator proudly admiring the prism geyser with crystals heaped in bucket!
    val excBob = sin(phase * 10f) * 2.2.dp.toPx() * riseU
    val boomSurprise = -54f + sin(phase * 5.2f) * 7f
    drawVectorExcavator(
        center = Offset(cx - 76.dp.toPx(), groundY - 12.dp.toPx() + excBob),
        scalePx = 68.dp.toPx(),
        boomAngleDeg = boomSurprise,
        stickAngleDeg = 76f + sin(phase * 6.0f) * 8f,
        bucketAngleDeg = 98f,
        treadPhase = phase,
        beaconGlow = 0.72f + 0.28f * sin(phase * 12f),
        chassisPitchDeg = -2.2f + sin(phase * 5f) * 1.1f,
        scoopFill = 1f,
        path = excPath
    )
}

private fun DrawScope.drawStreamRibbon(
    path: Path,
    cx: Float,
    baseY: Float,
    topY: Float,
    baseHalfW: Float,
    topHalfW: Float,
    waveAmp: Float,
    phase: Float,
    brush: Brush
) {
    val midY = (baseY + topY) * 0.5f
    val w1 = sin(phase) * waveAmp
    val w2 = cos(phase * 1.3f) * waveAmp
    path.rewind()
    path.moveTo(cx - baseHalfW, baseY)
    path.cubicTo(
        cx - baseHalfW - w1, midY + (baseY - topY) * 0.16f,
        cx - topHalfW + w2, midY - (baseY - topY) * 0.18f,
        cx - topHalfW * 0.88f, topY
    )
    path.quadraticTo(cx, topY - 22.dp.toPx(), cx + topHalfW * 0.88f, topY)
    path.cubicTo(
        cx + topHalfW + w1, midY - (baseY - topY) * 0.18f,
        cx + baseHalfW - w2, midY + (baseY - topY) * 0.16f,
        cx + baseHalfW, baseY
    )
    path.close()
    drawPath(path = path, brush = brush)
}
