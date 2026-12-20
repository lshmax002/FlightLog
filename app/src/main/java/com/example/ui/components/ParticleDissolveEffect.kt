package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalFlightLogColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

internal const val DISSOLVE_DURATION_MS = 860
private const val WAVE_SWEEP_END_FRAC = 0.70f
private const val TWO_PI = (PI * 2.0).toFloat()

private const val KIND_STAR = 0
private const val KIND_COMET = 1
private const val KIND_SHARD = 2
private const val KIND_ORB = 3

/**
 * Shared normalized sweep Y position (0 = top, 1 = bottom) of the upward vaporization wavefront.
 * Both [dissolveSheetContent] and [ParticleDissolveOverlay] call this so the content clip line
 * and particle eruption edge stay locked together on every frame.
 */
internal fun dissolveWaveCenterYFrac(progress: Float): Float {
    val p = progress.coerceIn(0f, 1f)
    val sweepP = (p / WAVE_SWEEP_END_FRAC).coerceIn(0f, 1f)
    // Smoothstep for poised ignition, brisk mid-sweep, and graceful top-edge release
    val eased = sweepP * sweepP * (3f - 2f * sweepP)
    return 1.03f - eased * 1.11f
}

private fun waveUndulationOffsetPx(xFrac: Float, progress: Float, maxAmpPx: Float): Float {
    val primary = sin(xFrac * PI.toFloat() * 2.8f + progress * 9.5f) * 0.65f
    val secondary = cos(xFrac * PI.toFloat() * 6.4f - progress * 13.0f) * 0.35f
    return (primary + secondary) * maxAmpPx
}

/**
 * Progressively clips and vaporizes a bottom sheet (including its own rounded surface drawn
 * inside this modifier) from bottom to top in lockstep with [ParticleDissolveOverlay].
 * Because the sheet container itself is transparent during dissolve, the underlying screen is
 * cleanly revealed right below the sweeping ribbon wavefront with zero black slab.
 *
 * Reads [progressProvider] strictly inside layout/draw phases for zero per-frame recompositions.
 */
fun Modifier.dissolveSheetContent(
    isDissolving: Boolean,
    progressProvider: () -> Float
): Modifier = if (!isDissolving) {
    this
} else {
    composed {
        val colors = LocalFlightLogColors.current
        val primary = MaterialTheme.colorScheme.primary
        val success = MaterialTheme.colorScheme.secondary
        val seamHighlight = if (colors.isDark) Color.White else success
        this
            .graphicsLayer {
                val p = progressProvider().coerceIn(0f, 1f)
                val sweepP = (p / WAVE_SWEEP_END_FRAC).coerceIn(0f, 1f)
                val eased = sweepP * sweepP * (3f - 2f * sweepP)
                val fadeOut = 1f - ((p - 0.56f) / 0.16f).coerceIn(0f, 1f)
                alpha = fadeOut
                scaleX = 1f - eased * 0.024f
                scaleY = 1f - eased * 0.024f
                translationY = -eased * 14.dp.toPx()
            }
            .drawWithCache {
                val seamHeightPx = 38.dp.toPx()
                val seamBrush = Brush.verticalGradient(
                    0.00f to Color.Transparent,
                    0.42f to primary.copy(alpha = if (colors.isDark) 0.22f else 0.18f),
                    0.76f to success.copy(alpha = if (colors.isDark) 0.54f else 0.44f),
                    0.95f to seamHighlight.copy(alpha = if (colors.isDark) 0.92f else 0.65f),
                    1.00f to seamHighlight.copy(alpha = 0.28f),
                    startY = 0f,
                    endY = seamHeightPx
                )
                onDrawWithContent {
                    val p = progressProvider().coerceIn(0f, 1f)
                    val h = size.height
                    val waveY = dissolveWaveCenterYFrac(p) * h
                    val clipBottom = (waveY + 3.dp.toPx()).coerceIn(0f, h)
                    if (clipBottom > 0.5f) {
                        clipRect(left = 0f, top = 0f, right = size.width, bottom = clipBottom) {
                            this@onDrawWithContent.drawContent()
                            val seamAlpha = (if (p < 0.10f) p / 0.10f else 1f - ((p - 0.52f) / 0.18f).coerceIn(0f, 1f))
                                .coerceIn(0f, 1f)
                            if (seamAlpha > 0.01f) {
                                translate(top = clipBottom - seamHeightPx) {
                                    drawRect(
                                        brush = seamBrush,
                                        size = Size(size.width, seamHeightPx),
                                        alpha = seamAlpha
                                    )
                                }
                            }
                        }
                    }
                }
            }
    }
}

private class DissolveParticleSeed(
    val xFrac: Float,
    val yFrac: Float,
    val spawnProgress: Float,
    val lifeFrac: Float,
    val vxDp: Float,
    val vyDp: Float,
    val liftAccelDp: Float,
    val turbFreq: Float,
    val turbAmpDp: Float,
    val turbPhase: Float,
    val sizeDp: Float,
    val rotationDeg0: Float,
    val spinDeg: Float,
    val twinkleSpeed: Float,
    val kind: Int,
    val colorIndex: Int,
    val hasHalo: Boolean
)

private class DissolveRibbonSeed(
    val xFrac: Float,
    val spawnProgress: Float,
    val lifeFrac: Float,
    val lengthDp: Float,
    val riseDp: Float,
    val swayAmpDp: Float,
    val phase: Float,
    val colorIndex: Int
)

private val StarWhite = Color(0xFFFFFFFF)
private val WarmGold = Color(0xFFFDE68A)
private val MoltenAmber = Color(0xFFFBBF24)
private val RoseStarlight = Color(0xFFFDA4AF)
private val AuroraViolet = Color(0xFFC4B5FD)
private val SaveEmeraldGlow = Color(0xFF34D399)

// Light-theme saturated jewel tones so ribbons & stardust sparkle vividly over pure white UI
private val LightEmeraldJewel = Color(0xFF059669)
private val LightSapphireJewel = Color(0xFF2563EB)
private val LightGoldJewel = Color(0xFFD97706)
private val LightCyanJewel = Color(0xFF0284C7)
private val LightVioletJewel = Color(0xFF7C3AED)
private val LightRoseJewel = Color(0xFFE11D48)

/**
 * Multi-layered aurora ribbon and stardust celebration overlay that sweeps upward from an
 * undulating curved wavefront when a record is saved, smoothly revealing the underlying screen
 * directly beneath the ribbons with zero opaque backdrop.
 *
 * Reads [progressProvider] exclusively in the draw phase with pre-cached brushes and reusable
 * paths for zero per-frame recompositions and zero draw-phase heap allocations.
 */
@Composable
fun ParticleDissolveOverlay(
    progressProvider: () -> Float,
    modifier: Modifier = Modifier,
    particleCount: Int = 220
) {
    val colors = LocalFlightLogColors.current
    val isDark = colors.isDark
    val primary = MaterialTheme.colorScheme.primary
    val secondary = colors.glowSecondary
    val tertiary = MaterialTheme.colorScheme.tertiary

    val isFemale = colors.isFemale
    val palette = remember(isDark, isFemale, primary, secondary, tertiary) {
        when {
            isFemale && isDark -> arrayOf(
                StarWhite,
                WarmGold,
                MoltenAmber,
                SaveEmeraldGlow,
                primary,
                secondary,
                Color(0xFFF9A8D4),
                RoseStarlight
            )
            isFemale -> arrayOf(
                LightEmeraldJewel,
                LightGoldJewel,
                Color(0xFFDB2777),
                Color(0xFFF472B6),
                primary,
                tertiary,
                Color(0xFFEC4899),
                LightRoseJewel
            )
            isDark -> arrayOf(
                StarWhite,
                WarmGold,
                MoltenAmber,
                SaveEmeraldGlow,
                primary,
                secondary,
                AuroraViolet,
                RoseStarlight
            )
            else -> arrayOf(
                LightEmeraldJewel,
                LightGoldJewel,
                LightSapphireJewel,
                LightCyanJewel,
                primary,
                tertiary,
                LightVioletJewel,
                LightRoseJewel
            )
        }
    }

    val (seeds, ribbons) = remember(particleCount) {
        val particles = ArrayList<DissolveParticleSeed>(particleCount)
        val wispList = ArrayList<DissolveRibbonSeed>(12)
        var rng = 1973521L
        fun nextFloat(): Float {
            rng = (rng * 1664525L + 1013904223L) and 0xFFFFFFFFL
            return (rng shr 8).toFloat() / 16777216.0f
        }

        // Approximate inverse smoothstep so particles spawn right as the curved wave hits yFrac
        fun approxSpawnForY(yFrac: Float): Float {
            val targetEased = ((1.03f - yFrac) / 1.11f).coerceIn(0f, 1f)
            // Single Newton-like refinement from linear guess (good to ~0.015)
            var t = targetEased
            repeat(2) {
                val f = t * t * (3f - 2f * t) - targetEased
                val df = (6f * t * (1f - t)).coerceAtLeast(0.15f)
                t = (t - f / df).coerceIn(0f, 1f)
            }
            return t * WAVE_SWEEP_END_FRAC
        }

        for (i in 0 until particleCount) {
            val x = nextFloat()
            val y = nextFloat()
            val jitter = (nextFloat() - 0.3f) * 0.09f
            val spawn = (approxSpawnForY(y) + jitter).coerceIn(0f, 0.72f)
            val life = (0.30f + nextFloat() * 0.34f).coerceAtMost(1f - spawn + 0.02f).coerceAtLeast(0.18f)
            // Subtle outward fan from horizontal center plus organic spread
            val radialBias = (x - 0.5f) * 70f
            val vx = radialBias + (nextFloat() - 0.5f) * 110f
            val vy = -58f - nextFloat() * 140f
            val liftAccel = -40f - nextFloat() * 90f
            val kindRoll = i % 20
            val kind = when {
                kindRoll < 5 -> KIND_STAR
                kindRoll < 9 -> KIND_COMET
                kindRoll < 13 -> KIND_SHARD
                else -> KIND_ORB
            }
            val sizeDp = when (kind) {
                KIND_STAR -> 2.8f + nextFloat() * 4.4f
                KIND_COMET -> 1.3f + nextFloat() * 1.9f
                KIND_SHARD -> 2.0f + nextFloat() * 3.2f
                else -> 1.2f + nextFloat() * 2.8f
            }
            val hasHalo = kind == KIND_STAR || (kind == KIND_ORB && nextFloat() < 0.58f) || nextFloat() < 0.25f

            particles.add(
                DissolveParticleSeed(
                    xFrac = x,
                    yFrac = y,
                    spawnProgress = spawn,
                    lifeFrac = life,
                    vxDp = vx,
                    vyDp = vy,
                    liftAccelDp = liftAccel,
                    turbFreq = 1.4f + nextFloat() * 2.8f,
                    turbAmpDp = 4f + nextFloat() * 16f,
                    turbPhase = nextFloat() * TWO_PI,
                    sizeDp = sizeDp,
                    rotationDeg0 = nextFloat() * 360f,
                    spinDeg = (nextFloat() - 0.5f) * 420f,
                    twinkleSpeed = 8f + nextFloat() * 14f,
                    kind = kind,
                    colorIndex = i % 8,
                    hasHalo = hasHalo
                )
            )
        }

        for (i in 0 until 12) {
            val x = (i + 0.25f + nextFloat() * 0.5f) / 12f
            val spawn = (0.04f + nextFloat() * 0.44f)
            wispList.add(
                DissolveRibbonSeed(
                    xFrac = x,
                    spawnProgress = spawn,
                    lifeFrac = (0.36f + nextFloat() * 0.28f).coerceAtMost(1f - spawn),
                    lengthDp = 46f + nextFloat() * 68f,
                    riseDp = 90f + nextFloat() * 130f,
                    swayAmpDp = 6f + nextFloat() * 12f,
                    phase = nextFloat() * TWO_PI,
                    colorIndex = (i * 3) % 8
                )
            )
        }
        particles to wispList
    }

    val starPath = remember { Path() }
    val shardPath = remember { Path() }
    val wavePath = remember { Path() }
    val ribbonPath = remember { Path() }

    Canvas(
        modifier = modifier.drawWithCache {
            val w = size.width
            val h = size.height
            val veilH = 92.dp.toPx()
            val flareH = 110.dp.toPx()
            val veilMid = when {
                isFemale && isDark -> Color(0xFFF472B6)
                isFemale -> Color(0xFFDB2777)
                isDark -> AuroraViolet
                else -> LightSapphireJewel
            }
            val veilPeak = if (isDark) SaveEmeraldGlow else LightEmeraldJewel
            val flareCore = if (isDark) StarWhite else LightEmeraldJewel
            val flareMid = if (isDark) WarmGold else LightGoldJewel
            val waveMidColor = if (isDark) SaveEmeraldGlow else LightEmeraldJewel
            val waveInnerColor = if (isDark) MoltenAmber else LightGoldJewel
            val waveCoreColor = if (isDark) StarWhite else Color(0xFFFFFFFF)
            val ribbonCoreColor = if (isDark) StarWhite else Color(0xFFFFFFFF)

            val veilBrush = Brush.verticalGradient(
                0.00f to Color.Transparent,
                0.35f to veilMid.copy(alpha = if (isDark) 0.14f else 0.11f),
                0.68f to primary.copy(alpha = if (isDark) 0.22f else 0.18f),
                0.90f to veilPeak.copy(alpha = if (isDark) 0.34f else 0.24f),
                1.00f to Color.Transparent,
                startY = 0f,
                endY = veilH
            )
            val ignitionBrush = Brush.radialGradient(
                0.00f to flareCore.copy(alpha = if (isDark) 0.72f else 0.36f),
                0.35f to flareMid.copy(alpha = if (isDark) 0.42f else 0.24f),
                0.70f to primary.copy(alpha = if (isDark) 0.18f else 0.12f),
                1.00f to Color.Transparent,
                center = Offset(w * 0.5f, flareH * 0.92f),
                radius = (w * 0.62f).coerceAtLeast(1f)
            )
            val waveOuterStroke = Stroke(width = 28.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            val waveMidStroke = Stroke(width = 13.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            val waveInnerStroke = Stroke(width = 4.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            val waveCoreStroke = Stroke(width = 1.7.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            val ribbonGlowStroke = Stroke(width = 5.5.dp.toPx(), cap = StrokeCap.Round)
            val ribbonCoreStroke = Stroke(width = 1.4.dp.toPx(), cap = StrokeCap.Round)

            onDrawBehind {
                if (w <= 1f || h <= 1f) return@onDrawBehind
                val p = progressProvider().coerceIn(0f, 1f)
                if (p <= 0.001f || p >= 0.999f) return@onDrawBehind

                val waveCenterY = dissolveWaveCenterYFrac(p) * h
                val waveAmpPx = 8.5.dp.toPx() * (1f - (p * 0.5f))

                // 1. Initial bottom-edge ignition flare
                if (p < 0.28f) {
                    val flareT = p / 0.28f
                    val flareAlpha = if (flareT < 0.25f) flareT / 0.25f else (1f - (flareT - 0.25f) / 0.75f)
                    val smoothFlare = flareAlpha * flareAlpha
                    if (smoothFlare > 0.01f) {
                        translate(top = h - flareH) {
                            drawRect(brush = ignitionBrush, size = Size(w, flareH), alpha = smoothFlare)
                        }
                    }
                }

                // 2. Luminous rising aurora energy ribbons trailing behind the wavefront
                for (i in 0 until ribbons.size) {
                    val r = ribbons[i]
                    val local = (p - r.spawnProgress) / r.lifeFrac
                    if (local <= 0f || local >= 1f) continue
                    val env = sin(local * PI.toFloat())
                    val rAlpha = env * env * (if (isDark) 0.50f else 0.44f)
                    if (rAlpha < 0.015f) continue

                    val baseX = r.xFrac * w
                    val startY = dissolveWaveCenterYFrac(r.spawnProgress) * h - r.riseDp.dp.toPx() * local
                    val lenPx = r.lengthDp.dp.toPx() * (0.65f + 0.35f * env)
                    val swayPx = r.swayAmpDp.dp.toPx()
                    val c = palette[r.colorIndex]

                    ribbonPath.rewind()
                    val x0 = baseX + sin(local * 6f + r.phase) * swayPx
                    val x1 = baseX + sin(local * 6f + r.phase + 1.4f) * swayPx * 0.7f
                    val x2 = baseX + sin(local * 6f + r.phase + 2.7f) * swayPx
                    ribbonPath.moveTo(x0, startY)
                    ribbonPath.quadraticTo(x1, startY - lenPx * 0.5f, x2, startY - lenPx)
                    drawPath(ribbonPath, color = c.copy(alpha = rAlpha * (if (isDark) 0.45f else 0.56f)), style = ribbonGlowStroke)
                    drawPath(ribbonPath, color = ribbonCoreColor.copy(alpha = rAlpha * 0.80f), style = ribbonCoreStroke)
                }

                // 3. Undulating curved vaporization wavefront + glowing aura veil
                val waveEnv = when {
                    p < 0.09f -> p / 0.09f
                    p < WAVE_SWEEP_END_FRAC -> 1f
                    else -> (1f - (p - WAVE_SWEEP_END_FRAC) / 0.14f).coerceIn(0f, 1f)
                }
                if (waveEnv > 0.01f && waveCenterY in -veilH..(h + veilH)) {
                    translate(top = waveCenterY - veilH * 0.72f) {
                        drawRect(brush = veilBrush, size = Size(w, veilH), alpha = waveEnv)
                    }
                    wavePath.rewind()
                    val segments = 24
                    for (s in 0..segments) {
                        val xf = s.toFloat() / segments
                        val sx = xf * w
                        val sy = waveCenterY + waveUndulationOffsetPx(xf, p, waveAmpPx)
                        if (s == 0) wavePath.moveTo(sx, sy) else wavePath.lineTo(sx, sy)
                    }
                    drawPath(wavePath, color = primary.copy(alpha = waveEnv * (if (isDark) 0.24f else 0.20f)), style = waveOuterStroke)
                    drawPath(wavePath, color = waveMidColor.copy(alpha = waveEnv * (if (isDark) 0.30f else 0.26f)), style = waveMidStroke)
                    drawPath(wavePath, color = waveInnerColor.copy(alpha = waveEnv * 0.78f), style = waveInnerStroke)
                    drawPath(wavePath, color = waveCoreColor.copy(alpha = waveEnv * 0.94f), style = waveCoreStroke)
                }

                // 4. Multi-type erupting stardust, comet embers, crystalline shards, and bokeh orbs
                val d = density
                for (i in 0 until seeds.size) {
                    val s = seeds[i]
                    val local = (p - s.spawnProgress) / s.lifeFrac
                    if (local <= 0f || local >= 1f) continue

                    val inv = 1f - local
                    val fade = if (local < 0.10f) {
                        local / 0.10f
                    } else {
                        val t = (inv / 0.90f).coerceIn(0f, 1f)
                        t * t
                    }
                    val twinkle = 0.72f + 0.28f * sin(local * s.twinkleSpeed + s.turbPhase)
                    val alpha = (fade * twinkle).coerceIn(0f, 1f)
                    if (alpha < 0.015f) continue

                    val localSq = local * local
                    val turb = sin(local * PI.toFloat() * s.turbFreq + s.turbPhase) * (s.turbAmpDp * d) * local
                    val px = s.xFrac * w + (s.vxDp * d) * local + turb
                    val py = s.yFrac * h +
                        waveUndulationOffsetPx(s.xFrac, s.spawnProgress, waveAmpPx) * inv +
                        (s.vyDp * d) * local +
                        (s.liftAccelDp * d) * localSq

                    val pad = 36f * d
                    if (px < -pad || px > w + pad || py < -pad * 1.5f || py > h + pad) continue

                    val baseColor = palette[s.colorIndex]
                    val sz = (s.sizeDp * d) * (0.55f + 0.45f * inv)

                    if (s.hasHalo) {
                        val haloR = sz * (2.1f + local * 1.3f)
                        drawCircle(
                            color = baseColor.copy(alpha = alpha * 0.24f),
                            radius = haloR,
                            center = Offset(px, py)
                        )
                    }

                    when (s.kind) {
                        KIND_STAR -> {
                            val starR = sz * (0.95f + 0.35f * twinkle)
                            drawFourPointStar(
                                path = starPath,
                                center = Offset(px, py),
                                outerRadius = starR * 1.65f,
                                color = baseColor.copy(alpha = alpha),
                                innerRatio = 0.24f
                            )
                            drawCircle(
                                color = StarWhite.copy(alpha = (alpha * 0.95f).coerceAtMost(1f)),
                                radius = (starR * 0.36f).coerceAtLeast(0.8f),
                                center = Offset(px, py)
                            )
                        }
                        KIND_COMET -> {
                            // Align tail opposite instantaneous velocity
                            val tailScale = 0.095f * (0.5f + 0.5f * inv)
                            val instVx = s.vxDp * d
                            val instVy = (s.vyDp + 2f * s.liftAccelDp * local) * d
                            val head = Offset(px, py)
                            val tail = Offset(px - instVx * tailScale, py - instVy * tailScale)
                            drawLine(
                                color = baseColor.copy(alpha = alpha * 0.38f),
                                start = tail,
                                end = head,
                                strokeWidth = sz * 2.1f,
                                cap = StrokeCap.Round
                            )
                            drawLine(
                                color = StarWhite.copy(alpha = alpha * 0.92f),
                                start = Offset((px + tail.x) * 0.5f, (py + tail.y) * 0.5f),
                                end = head,
                                strokeWidth = (sz * 0.85f).coerceAtLeast(1f),
                                cap = StrokeCap.Round
                            )
                        }
                        KIND_SHARD -> {
                            val angleRad = (s.rotationDeg0 + s.spinDeg * local) * (PI.toFloat() / 180f)
                            val ca = cos(angleRad)
                            val sa = sin(angleRad)
                            val rx = sz * 1.35f
                            val ry = sz * 0.58f
                            shardPath.rewind()
                            shardPath.moveTo(px + ca * rx, py + sa * rx)
                            shardPath.lineTo(px - sa * ry, py + ca * ry)
                            shardPath.lineTo(px - ca * rx * 0.85f, py - sa * rx * 0.85f)
                            shardPath.lineTo(px + sa * ry * 0.85f, py - ca * ry * 0.85f)
                            shardPath.close()
                            drawPath(shardPath, color = baseColor.copy(alpha = alpha * 0.90f))
                            drawCircle(
                                color = StarWhite.copy(alpha = alpha * 0.65f),
                                radius = (sz * 0.32f).coerceAtLeast(0.7f),
                                center = Offset(px + ca * rx * 0.35f, py + sa * rx * 0.35f)
                            )
                        }
                        else -> {
                            drawCircle(
                                color = baseColor.copy(alpha = alpha * 0.92f),
                                radius = sz.coerceAtLeast(0.9f),
                                center = Offset(px, py)
                            )
                            if (sz > 1.8f * d) {
                                drawCircle(
                                    color = StarWhite.copy(alpha = alpha * 0.72f),
                                    radius = sz * 0.42f,
                                    center = Offset(px, py)
                                )
                            }
                        }
                    }
                }
            }
        }
    ) {}
}
