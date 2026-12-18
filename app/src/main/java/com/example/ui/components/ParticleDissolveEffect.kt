package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.pow
import kotlin.math.sin

/**
 * Pre-seeded seed for a single dissipation particle to avoid any allocations in DrawScope.
 */
private class DissolveParticleSeed(
    val xFrac: Float,
    val yFrac: Float,
    val delayFrac: Float,
    val vxPx: Float,
    val vyPx: Float,
    val turbFreq: Float,
    val turbAmpPx: Float,
    val sizePx: Float,
    val isDiamond: Boolean,
    val hasHalo: Boolean,
    val color: Color
)

private val DISSOLVE_PALETTE = arrayOf(
    Color(0xFFFBBF24), // Amber/gold
    Color(0xFFFCD34D), // Light gold
    Color(0xFF38BDF8), // Sky cyan
    Color(0xFF7DD3FC), // Pale cyan
    Color(0xFFC084FC), // Lavender
    Color(0xFFFFFFFF), // Pure star white
    Color(0xFFE2E8F0)  // Stardust slate
)

/**
 * High-performance cosmic particle dissipation effect that disintegrates the sheet into
 * glowing ascending stardust, embers, and an ethereal upward-sweeping vaporization wavefront.
 */
@Composable
fun ParticleDissolveOverlay(
    progress: Float,
    modifier: Modifier = Modifier,
    particleCount: Int = 120
) {
    val seeds = remember(particleCount) {
        val list = ArrayList<DissolveParticleSeed>(particleCount)
        // Deterministic pseudo-random generation to ensure repeatable, organic beauty
        var rng = 1337119L
        fun nextFloat(): Float {
            rng = (rng * 1664525L + 1013904223L) and 0xFFFFFFFFL
            return (rng shr 8).toFloat() / 16777216.0f
        }

        for (i in 0 until particleCount) {
            val x = nextFloat()
            // Bias Y distribution slightly towards bottom-middle where card is dense
            val y = nextFloat()
            // Delay starts earlier for lower particles so the disintegration sweeps upward
            val delay = (1f - y) * 0.35f + nextFloat() * 0.25f
            val vx = (nextFloat() - 0.5f) * 240f // -120 to +120 px horizontal drift
            val vy = -160f - nextFloat() * 320f // -160 to -480 px upward lift
            val turbFreq = 1.5f + nextFloat() * 2.5f
            val turbAmp = 8f + nextFloat() * 20f
            val size = 3f + nextFloat() * 7.5f
            val isDiamond = (i % 3 == 0)
            val hasHalo = (i % 2 == 0)
            val color = DISSOLVE_PALETTE[i % DISSOLVE_PALETTE.size]

            list.add(
                DissolveParticleSeed(
                    xFrac = x,
                    yFrac = y,
                    delayFrac = delay.coerceIn(0f, 0.55f),
                    vxPx = vx,
                    vyPx = vy,
                    turbFreq = turbFreq,
                    turbAmpPx = turbAmp,
                    sizePx = size,
                    isDiamond = isDiamond,
                    hasHalo = hasHalo,
                    color = color
                )
            )
        }
        list
    }

    val diamondPath = remember { Path() }

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        val clampedProgress = progress.coerceIn(0f, 1f)

        // 1. Ethereal upward-sweeping energy wavefront beam
        val beamY = (1f - clampedProgress * 1.25f) * h
        if (beamY in -100f..(h + 100f)) {
            val beamAlpha = (1f - clampedProgress).coerceIn(0f, 0.75f) * (if (clampedProgress < 0.2f) clampedProgress * 5f else 1f)
            if (beamAlpha > 0.01f) {
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color(0x6638BDF8).copy(alpha = beamAlpha * 0.40f),
                            Color(0xCCFBBF24).copy(alpha = beamAlpha * 0.70f),
                            Color(0x88FFFFFF).copy(alpha = beamAlpha * 0.85f),
                            Color(0x44FBBF24).copy(alpha = beamAlpha * 0.45f),
                            Color.Transparent
                        ),
                        startY = beamY - 32.dp.toPx(),
                        endY = beamY + 42.dp.toPx()
                    ),
                    topLeft = Offset(0f, beamY - 32.dp.toPx()),
                    size = Size(w, 74.dp.toPx())
                )
            }
        }

        // 2. Dissolving stardust particles
        for (i in seeds.indices) {
            val s = seeds[i]
            if (clampedProgress < s.delayFrac) continue
            val localP = ((clampedProgress - s.delayFrac) / (1f - s.delayFrac)).coerceIn(0f, 1f)
            if (localP <= 0f || localP >= 1f) continue

            // Quick ignition flash up to 1f, followed by graceful exponential fadeout
            val alpha = (if (localP < 0.12f) {
                localP / 0.12f
            } else {
                (1f - localP).pow(1.35f)
            }).coerceIn(0f, 1f)

            if (alpha < 0.01f) continue

            val turb = sin(localP * PI.toFloat() * s.turbFreq) * s.turbAmpPx
            val px = s.xFrac * w + s.vxPx * localP + turb
            val py = s.yFrac * h + s.vyPx * localP.pow(1.15f)

            if (px < -20f || px > w + 20f || py < -60f || py > h + 20f) continue

            val pColor = s.color.copy(alpha = alpha)

            // Optional halo glow
            if (s.hasHalo) {
                val haloRadius = s.sizePx * (1.8f + localP * 1.2f)
                drawCircle(
                    color = pColor.copy(alpha = alpha * 0.28f),
                    radius = haloRadius,
                    center = Offset(px, py)
                )
            }

            if (s.isDiamond) {
                val dSize = s.sizePx * (1f - localP * 0.3f)
                diamondPath.rewind()
                diamondPath.moveTo(px, py - dSize * 1.3f)
                diamondPath.lineTo(px + dSize * 0.75f, py)
                diamondPath.lineTo(px, py + dSize * 1.3f)
                diamondPath.lineTo(px - dSize * 0.75f, py)
                diamondPath.close()
                drawPath(diamondPath, color = pColor)
            } else {
                val r = (s.sizePx * 0.5f) * (1f - localP * 0.35f)
                drawCircle(color = pColor, radius = r.coerceAtLeast(1f), center = Offset(px, py))
            }
        }
    }
}
