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
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

private const val GEYSER_DROP_COUNT = 52
private const val GEYSER_FIREFLY_COUNT = 44

private data class GeyserDropSeed(
    val side: Float,
    val vxFactor: Float,
    val vyFactor: Float,
    val delay: Float,
    val life: Float,
    val sizeDp: Float,
    val isDiamond: Boolean,
    val isPink: Boolean
)

private data class GeyserFireflySeed(
    val nx: Float,
    val ny: Float,
    val sizeDp: Float,
    val speed: Float,
    val phase: Float,
    val tintIndex: Int
)

private val GEYSER_DROP_SEEDS: List<GeyserDropSeed> = run {
    val rng = Random(20260520)
    List(GEYSER_DROP_COUNT) { idx ->
        val side = if (idx % 2 == 0) 1f else -1f
        GeyserDropSeed(
            side = side,
            vxFactor = 0.08f + rng.nextFloat() * 0.36f,
            vyFactor = 0.42f + rng.nextFloat() * 0.44f,
            delay = 0.08f + rng.nextFloat() * 0.44f,
            life = 0.36f + rng.nextFloat() * 0.28f,
            sizeDp = 2.8f + rng.nextFloat() * 4.8f,
            isDiamond = idx % 3 == 0,
            isPink = idx % 5 == 0
        )
    }
}

private val GEYSER_FIREFLY_SEEDS: List<GeyserFireflySeed> = run {
    val rng = Random(918273)
    List(GEYSER_FIREFLY_COUNT) { idx ->
        GeyserFireflySeed(
            nx = rng.nextFloat(),
            ny = rng.nextFloat(),
            sizeDp = if (idx % 7 == 0) 2.8f + rng.nextFloat() * 1.8f else 1.2f + rng.nextFloat() * 1.6f,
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
                        0.38f to SakuraGeyserSkyMid,
                        0.72f to GeyserSkyRoseMist,
                        1.00f to SakuraGeyserSkyBottom
                    )
                    val rockBrush = Brush.verticalGradient(
                        colors = listOf(Color(0xFF2D192B), Color(0xFF190C18)),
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

        // Dreamy celebration banner floating inside the shimmering sky
        if (state.isLaunching) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 128.dp)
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
                                color = GeyserPrismPink.copy(alpha = 0.80f),
                                offset = Offset.Zero,
                                blurRadius = 22f
                            )
                        ),
                        color = GeyserWaterCore,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = Color.White.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, GeyserPrismPink.copy(alpha = 0.65f))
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

    // 1. Dreamy twilight rose-indigo backdrop
    drawRect(brush = skyBrush, alpha = fade)

    // Soft aurora ribbons swaying gently behind the geyser
    for (band in 0..2) {
        val sway = sin(phase * 1.1f + band * 1.7f) * w * 0.08f
        val auroraColor = when (band) {
            0 -> GeyserPrismPink
            1 -> GeyserWaterAqua
            else -> GeyserPrismViolet
        }
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(auroraColor.copy(alpha = 0.24f * fade), Color.Transparent),
                center = Offset(cx + sway + (band - 1) * w * 0.28f, h * (0.28f + band * 0.08f)),
                radius = w * 0.58f
            ),
            radius = w * 0.58f,
            center = Offset(cx + sway + (band - 1) * w * 0.28f, h * (0.28f + band * 0.08f))
        )
    }

    // 2. Floating starlight fireflies & crystal motes rising softly
    for (seed in GEYSER_FIREFLY_SEEDS) {
        val py = ((seed.ny - t * 0.22f * seed.speed) % 1f + 1f) % 1f * h * 0.86f
        val px = seed.nx * w + sin(phase * seed.speed + seed.phase) * 10.dp.toPx()
        val twinkle = 0.45f + 0.55f * sin(phase * 3.1f + seed.phase)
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
                outerRadius = seed.sizeDp.dp.toPx() * (0.85f + 0.3f * twinkle),
                color = tint.copy(alpha = fade * twinkle * 0.88f)
            )
        } else {
            drawCircle(
                color = tint.copy(alpha = fade * twinkle * 0.72f),
                radius = seed.sizeDp.dp.toPx(),
                center = Offset(px, py)
            )
        }
    }

    // 3. Eruption timeline height envelope (graceful surge up, dreamy sustain, gentle lower)
    val riseU = when {
        t < 0.16f -> 1f - (1f - t / 0.16f).pow(3)
        t < 0.68f -> 1f + 0.03f * sin(phase * 9f)
        else -> (1f - (t - 0.68f) / 0.32f).coerceIn(0f, 1f).pow(0.8f)
    }
    val maxPlumeH = h * 0.62f
    val plumeH = maxPlumeH * riseU.coerceAtLeast(0f)
    val topY = groundY - plumeH

    // 4. Layered volumetric crystal water column
    if (plumeH > 8f) {
        // Outer soft luminous mist glow
        drawOval(
            brush = Brush.verticalGradient(
                colors = listOf(
                    GeyserPrismPink.copy(alpha = 0.24f * fade),
                    GeyserWaterAqua.copy(alpha = 0.34f * fade),
                    Color.Transparent
                ),
                startY = topY - 40.dp.toPx(),
                endY = groundY + 30.dp.toPx()
            ),
            topLeft = Offset(cx - 72.dp.toPx(), topY - 24.dp.toPx()),
            size = Size(144.dp.toPx(), plumeH + 44.dp.toPx())
        )

        // Outer translucent aqua stream
        drawStreamRibbon(
            path = plumePath,
            cx = cx,
            baseY = groundY + 4.dp.toPx(),
            topY = topY,
            baseHalfW = 36.dp.toPx(),
            topHalfW = 54.dp.toPx() * (0.75f + 0.25f * riseU),
            waveAmp = 6.dp.toPx(),
            phase = phase * 5.2f,
            brush = Brush.verticalGradient(
                colors = listOf(
                    GeyserWaterLight.copy(alpha = 0.32f * fade),
                    GeyserWaterAqua.copy(alpha = 0.72f * fade),
                    GeyserWaterBlue.copy(alpha = 0.88f * fade)
                ),
                startY = topY,
                endY = groundY
            )
        )

        // Mid glistening cyan-pink prism column
        drawStreamRibbon(
            path = plumePath,
            cx = cx,
            baseY = groundY + 4.dp.toPx(),
            topY = topY + 6.dp.toPx(),
            baseHalfW = 22.dp.toPx(),
            topHalfW = 32.dp.toPx(),
            waveAmp = 4.5.dp.toPx(),
            phase = -phase * 6.8f,
            brush = Brush.verticalGradient(
                colors = listOf(
                    GeyserPrismPink.copy(alpha = 0.56f * fade),
                    GeyserWaterLight.copy(alpha = 0.86f * fade),
                    GeyserWaterAqua.copy(alpha = 0.92f * fade)
                ),
                startY = topY,
                endY = groundY
            )
        )

        // Bright pearlescent white core stream
        drawStreamRibbon(
            path = plumePath,
            cx = cx,
            baseY = groundY + 2.dp.toPx(),
            topY = topY + 14.dp.toPx(),
            baseHalfW = 10.dp.toPx(),
            topHalfW = 14.dp.toPx(),
            waveAmp = 3.dp.toPx(),
            phase = phase * 8.4f,
            brush = Brush.verticalGradient(
                colors = listOf(
                    GeyserWaterCore.copy(alpha = 0.72f * fade),
                    GeyserWaterCore.copy(alpha = 0.96f * fade),
                    GeyserWaterLight.copy(alpha = 0.95f * fade)
                ),
                startY = topY,
                endY = groundY
            )
        )

        // Shimmering foaming crown mist right at the top of the geyser
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    GeyserWaterCore.copy(alpha = 0.90f * fade),
                    GeyserWaterLight.copy(alpha = 0.55f * fade),
                    GeyserPrismPink.copy(alpha = 0.28f * fade),
                    Color.Transparent
                ),
                center = Offset(cx, topY),
                radius = 78.dp.toPx() * riseU.coerceAtLeast(0.2f)
            ),
            radius = 78.dp.toPx() * riseU.coerceAtLeast(0.2f),
            center = Offset(cx, topY)
        )
    }

    // 5. Cascading ballistic dewdrops & starlight water mist arcing outward
    for (drop in GEYSER_DROP_SEEDS) {
        val local = (t - drop.delay) / drop.life
        if (local <= 0f || local >= 1f) continue
        val dAlpha = fade * when {
            local < 0.12f -> local / 0.12f
            else -> (1f - (local - 0.12f) / 0.88f).pow(1.4f)
        }
        val dx = drop.side * drop.vxFactor * w * local
        val dy = -drop.vyFactor * h * local + 0.55f * h * local * local
        val px = cx + dx
        val py = groundY - plumeH * 0.42f + dy
        val dr = drop.sizeDp.dp.toPx() * (0.7f + 0.3f * sin(local * PI).toFloat())
        val color = when {
            drop.isPink -> GeyserPrismPink
            drop.isDiamond -> GeyserWaterCore
            else -> GeyserWaterLight
        }
        if (drop.isDiamond) {
            drawFourPointStar(
                path = starPath,
                center = Offset(px, py),
                outerRadius = dr * 1.45f,
                color = color.copy(alpha = dAlpha * 0.95f)
            )
        } else {
            drawCircle(
                color = color.copy(alpha = dAlpha * 0.82f),
                radius = dr,
                center = Offset(px, py)
            )
            drawCircle(
                color = GeyserWaterCore.copy(alpha = dAlpha * 0.96f),
                radius = dr * 0.42f,
                center = Offset(px, py)
            )
        }
    }

    // 6. Mineral rock shelf & glowing crystal pool collar at the eruption base
    drawRect(
        brush = rockBrush,
        topLeft = Offset(0f, groundY),
        size = Size(w, h - groundY),
        alpha = fade
    )
    // Glowing water pool top surface + concentric ripples
    drawOval(
        brush = Brush.radialGradient(
            colors = listOf(
                GeyserWaterCore.copy(alpha = 0.92f * fade),
                GeyserWaterAqua.copy(alpha = 0.65f * fade),
                Color.Transparent
            ),
            center = Offset(cx, groundY + 4.dp.toPx()),
            radius = 128.dp.toPx()
        ),
        topLeft = Offset(cx - 128.dp.toPx(), groundY - 22.dp.toPx()),
        size = Size(256.dp.toPx(), 52.dp.toPx())
    )
    for (r in 0..3) {
        val waveU = ((phase * 0.9f + r * 0.25f) % 1f)
        val rw = 42.dp.toPx() + waveU * 110.dp.toPx()
        val rh = 9.dp.toPx() + waveU * 22.dp.toPx()
        drawOval(
            color = GeyserWaterLight.copy(alpha = (1f - waveU) * 0.68f * fade),
            topLeft = Offset(cx - rw, groundY + 4.dp.toPx() - rh),
            size = Size(rw * 2f, rh * 2f),
            style = Stroke(width = 1.6.dp.toPx())
        )
    }

    // Cute glowing amber rock pebbles scattered on either side of the fissure
    drawRoundRect(
        color = ExcavatorYellow.copy(alpha = 0.55f * fade),
        topLeft = Offset(cx - 86.dp.toPx(), groundY + 12.dp.toPx()),
        size = Size(12.dp.toPx(), 7.dp.toPx()),
        cornerRadius = CornerRadius(4.dp.toPx())
    )
    drawRoundRect(
        color = GeyserPrismPink.copy(alpha = 0.6f * fade),
        topLeft = Offset(cx + 76.dp.toPx(), groundY + 16.dp.toPx()),
        size = Size(10.dp.toPx(), 6.dp.toPx()),
        cornerRadius = CornerRadius(3.dp.toPx())
    )

    // 7. Articulated bright-yellow/amber excavator perched proudly beside the erupting crystal spring!
    val excBob = sin(phase * 10f) * 2.2.dp.toPx() * riseU
    val boomSurprise = -54f + sin(phase * 5.4f) * 8f
    drawVectorExcavator(
        center = Offset(cx - 72.dp.toPx(), groundY - 12.dp.toPx() + excBob),
        scalePx = 68.dp.toPx(),
        boomAngleDeg = boomSurprise,
        stickAngleDeg = 76f + sin(phase * 6.2f) * 9f,
        bucketAngleDeg = 42f,
        treadPhase = phase,
        beaconGlow = 0.7f + 0.3f * sin(phase * 12f),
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
    path.quadraticTo(cx, topY - 18.dp.toPx(), cx + topHalfW * 0.88f, topY)
    path.cubicTo(
        cx + topHalfW + w1, midY - (baseY - topY) * 0.18f,
        cx + baseHalfW - w2, midY + (baseY - topY) * 0.16f,
        cx + baseHalfW, baseY
    )
    path.close()
    drawPath(path = path, brush = brush)
}
