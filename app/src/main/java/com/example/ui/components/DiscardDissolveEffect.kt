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
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalFlightLogColors
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

internal const val DISCARD_DISSOLVE_DURATION_MS = 960
internal enum class EditorExitMode { NONE, SAVE, DISCARD }
private const val ASH_WAVE_SWEEP_END_FRAC = 0.72f
private const val TWO_PI = (PI * 2.0).toFloat()
private const val DEG_TO_RAD = (PI / 180.0).toFloat()

private const val ASH_KIND_FLAKE = 0
private const val ASH_KIND_EMBER = 1
private const val ASH_KIND_CINDER = 2
private const val ASH_KIND_DUST = 3

/**
 * Shared normalized sweep Y (0 = top, 1 = bottom) for the upward ash-disintegration wavefront.
 * Both [ashDissolveSheetContent] and [DiscardDissolveOverlay] evaluate this so the crumbling
 * sheet edge and rising ash/ember eruption stay locked together on every frame.
 */
internal fun ashWaveCenterYFrac(progress: Float): Float {
    val p = progress.coerceIn(0f, 1f)
    val sweepP = (p / ASH_WAVE_SWEEP_END_FRAC).coerceIn(0f, 1f)
    // Gentle ease-in ignition, brisk organic mid-sweep, feathered release at the top edge
    val eased = sweepP * sweepP * (3f - 2f * sweepP)
    return 1.03f - eased * 1.12f
}

/**
 * Multi-harmonic organic wave displacement along X so the dissolving boundary looks like
 * a crumbling paper edge turning to dust rather than a flat straight clip line.
 */
private fun ashEdgeOffsetPx(xFrac: Float, progress: Float, maxAmpPx: Float): Float {
    val w1 = sin(xFrac * PI.toFloat() * 3.1f + progress * 8.2f) * 0.50f
    val w2 = cos(xFrac * PI.toFloat() * 7.5f - progress * 12.6f) * 0.30f
    val w3 = sin(xFrac * PI.toFloat() * 14.2f + progress * 16.4f) * 0.20f
    return (w1 + w2 + w3) * maxAmpPx
}

/**
 * Progressively disintegrates a bottom sheet from bottom to top along an organic undulating
 * ash-and-ember edge. Because the sheet surface is clipped inside this modifier (with zero
 * opaque backdrop), the underlying app screen is cleanly visible immediately below the rising
 * disintegration line on every frame.
 *
 * Reads [progressProvider] strictly inside layout/draw phases for zero per-frame recompositions.
 */
fun Modifier.ashDissolveSheetContent(
    isDissolving: Boolean,
    progressProvider: () -> Float
): Modifier = if (!isDissolving) {
    this
} else {
    composed {
        val colors = LocalFlightLogColors.current
        val isDark = colors.isDark
        val emberOuter = if (isDark) Color(0xFFF97316) else Color(0xFFEA580C)
        val emberCore = if (isDark) Color(0xFFFDE68A) else Color(0xFFF59E0B)
        val ashTint = if (isDark) Color(0xFF94A3B8) else Color(0xFF64748B)
        val edgeClipPath = remember { Path() }

        this
            .graphicsLayer {
                val p = progressProvider().coerceIn(0f, 1f)
                val sweepP = (p / ASH_WAVE_SWEEP_END_FRAC).coerceIn(0f, 1f)
                val eased = sweepP * sweepP * (3f - 2f * sweepP)
                val fadeOut = 1f - ((p - 0.54f) / 0.19f).coerceIn(0f, 1f)
                alpha = fadeOut
                scaleX = 1f - eased * 0.032f
                scaleY = 1f - eased * 0.026f
                translationY = -eased * 18.dp.toPx()
            }
            .drawWithCache {
                val seamHeightPx = 44.dp.toPx()
                val ampMaxPx = 11.dp.toPx()
                // Translucent scorched-ash & ember inner glow right above the crumbling edge (never black!)
                val seamBrush = Brush.verticalGradient(
                    0.00f to Color.Transparent,
                    0.46f to ashTint.copy(alpha = if (isDark) 0.18f else 0.14f),
                    0.78f to emberOuter.copy(alpha = if (isDark) 0.42f else 0.34f),
                    0.94f to emberCore.copy(alpha = if (isDark) 0.78f else 0.62f),
                    1.00f to Color.White.copy(alpha = if (isDark) 0.60f else 0.38f),
                    startY = 0f,
                    endY = seamHeightPx
                )
                onDrawWithContent {
                    val p = progressProvider().coerceIn(0f, 1f)
                    val w = size.width
                    val h = size.height
                    val centerY = ashWaveCenterYFrac(p) * h
                    val ampPx = ampMaxPx * (1f - p * 0.35f)
                    val highestClipY = centerY + ampPx + 4.dp.toPx()
                    if (highestClipY > 0.5f && w > 1f) {
                        val segments = 28
                        edgeClipPath.rewind()
                        edgeClipPath.moveTo(0f, 0f)
                        edgeClipPath.lineTo(w, 0f)
                        for (s in segments downTo 0) {
                            val xf = s.toFloat() / segments
                            val px = xf * w
                            val py = (centerY + ashEdgeOffsetPx(xf, p, ampPx)).coerceIn(-ampPx, h + ampPx)
                            edgeClipPath.lineTo(px, py)
                        }
                        edgeClipPath.close()

                        clipPath(edgeClipPath) {
                            this@onDrawWithContent.drawContent()
                            val seamAlpha = when {
                                p < 0.08f -> p / 0.08f
                                p < 0.58f -> 1f
                                else -> (1f - (p - 0.58f) / 0.16f).coerceIn(0f, 1f)
                            }
                            if (seamAlpha > 0.01f) {
                                translate(top = centerY - seamHeightPx + ampPx * 0.75f) {
                                    drawRect(
                                        brush = seamBrush,
                                        size = Size(w, seamHeightPx),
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

private class AshParticleSeed(
    val xFrac: Float,
    val yFrac: Float,
    val spawnProgress: Float,
    val lifeFrac: Float,
    val vxDp: Float,
    val vyDp: Float,
    val liftAccelDp: Float,
    val swayFreq: Float,
    val swayAmpDp: Float,
    val phase: Float,
    val sizeDp: Float,
    val rot0Deg: Float,
    val spinDeg: Float,
    val flickerSpeed: Float,
    val kind: Int,
    val ashColorIndex: Int,
    val emberColorIndex: Int,
    val hasHalo: Boolean
)

private class SmokeWispSeed(
    val xFrac: Float,
    val spawnProgress: Float,
    val lifeFrac: Float,
    val lengthDp: Float,
    val riseDp: Float,
    val swayAmpDp: Float,
    val strokeWidthDp: Float,
    val phase: Float,
    val colorIndex: Int
)

// Dark-theme luminous silver-slate ash & warm dying embers (crisp over midnight UI without blackening)
private val DarkAshPalette = arrayOf(
    Color(0xFFE2E8F0),
    Color(0xFFCBD5E1),
    Color(0xFF94A3B8),
    Color(0xFF64748B)
)
private val DarkEmberPalette = arrayOf(
    Color(0xFFFDE68A),
    Color(0xFFFB923C),
    Color(0xFFF97316),
    Color(0xFFFDA4AF)
)

// Light-theme architectural slate ash & warm burnt-copper embers (vivid over pure white UI)
private val LightAshPalette = arrayOf(
    Color(0xFF334155),
    Color(0xFF475569),
    Color(0xFF64748B),
    Color(0xFF94A3B8)
)
private val LightEmberPalette = arrayOf(
    Color(0xFFD97706),
    Color(0xFFEA580C),
    Color(0xFFDC2626),
    Color(0xFFB45309)
)

/**
 * Poetic bottom-to-top **Ash & Ember Disintegration** ("灰飞烟灭") overlay for discarding edits.
 *
 * Visual & technical design:
 * - Completely transparent backdrop: zero dimming slab or black screen, revealing the live screen
 *   immediately beneath the ascending disintegration front.
 * - Distinct from the emerald/blue/gold Save aurora ribbons and the radial Crimson Shatter Delete FX.
 * - Combines fluttering paper-ash flakes, cooling ember sparks that shift from incandescent gold
 *   to warm copper to silver ash, drifting mineral dust motes, wind-swept cinder streaks, and sheer
 *   translucent smoke wisps.
 * - Reads [progressProvider] strictly inside the draw phase with pre-allocated paths and brushes
 *   for zero per-frame recompositions and zero draw-phase heap allocations.
 */
@Composable
fun DiscardDissolveOverlay(
    progressProvider: () -> Float,
    modifier: Modifier = Modifier,
    particleCount: Int = 260
) {
    val colors = LocalFlightLogColors.current
    val isDark = colors.isDark
    val ashPalette = if (isDark) DarkAshPalette else LightAshPalette
    val emberPalette = if (isDark) DarkEmberPalette else LightEmberPalette

    val (seeds, wisps) = remember(particleCount) {
        val particles = ArrayList<AshParticleSeed>(particleCount)
        val smokeList = ArrayList<SmokeWispSeed>(16)
        var rng = 4281973L
        fun nextFloat(): Float {
            rng = (rng * 1664525L + 1013904223L) and 0xFFFFFFFFL
            return (rng shr 8).toFloat() / 16777216.0f
        }

        // Approximate inverse smoothstep so ash erupts right as the rising front crosses yFrac
        fun approxSpawnForY(yFrac: Float): Float {
            val targetEased = ((1.03f - yFrac) / 1.12f).coerceIn(0f, 1f)
            var t = targetEased
            repeat(2) {
                val f = t * t * (3f - 2f * t) - targetEased
                val df = (6f * t * (1f - t)).coerceAtLeast(0.15f)
                t = (t - f / df).coerceIn(0f, 1f)
            }
            return t * ASH_WAVE_SWEEP_END_FRAC
        }

        for (i in 0 until particleCount) {
            val x = nextFloat()
            val y = nextFloat()
            val jitter = (nextFloat() - 0.35f) * 0.08f
            val spawn = (approxSpawnForY(y) + jitter).coerceIn(0f, 0.72f)
            val life = (0.30f + nextFloat() * 0.38f).coerceAtMost(1f - spawn + 0.04f).coerceAtLeast(0.20f)
            // Gentle thermal updraft curving slightly to the right like a passing breeze
            val windBias = 18f + (x - 0.5f) * 48f
            val vx = windBias + (nextFloat() - 0.5f) * 76f
            val vy = -54f - nextFloat() * 128f
            val liftAccel = -38f - nextFloat() * 76f

            val roll = i % 20
            val kind = when {
                roll < 5 -> ASH_KIND_FLAKE
                roll < 10 -> ASH_KIND_EMBER
                roll < 13 -> ASH_KIND_CINDER
                else -> ASH_KIND_DUST
            }
            val sizeDp = when (kind) {
                ASH_KIND_FLAKE -> 2.8f + nextFloat() * 4.8f
                ASH_KIND_EMBER -> 1.3f + nextFloat() * 2.2f
                ASH_KIND_CINDER -> 1.1f + nextFloat() * 1.5f
                else -> 0.9f + nextFloat() * 2.1f
            }
            val hasHalo = kind == ASH_KIND_EMBER || (kind == ASH_KIND_DUST && nextFloat() < 0.25f)

            particles.add(
                AshParticleSeed(
                    xFrac = x,
                    yFrac = y,
                    spawnProgress = spawn,
                    lifeFrac = life,
                    vxDp = vx,
                    vyDp = vy,
                    liftAccelDp = liftAccel,
                    swayFreq = 1.6f + nextFloat() * 2.8f,
                    swayAmpDp = 6f + nextFloat() * 20f,
                    phase = nextFloat() * TWO_PI,
                    sizeDp = sizeDp,
                    rot0Deg = nextFloat() * 360f,
                    spinDeg = (if (nextFloat() < 0.5f) -1f else 1f) * (160f + nextFloat() * 380f),
                    flickerSpeed = 9f + nextFloat() * 15f,
                    kind = kind,
                    ashColorIndex = i % 4,
                    emberColorIndex = (i * 3) % 4,
                    hasHalo = hasHalo
                )
            )
        }

        for (i in 0 until 16) {
            val x = (i + 0.2f + nextFloat() * 0.6f) / 16f
            val spawn = 0.03f + nextFloat() * 0.48f
            smokeList.add(
                SmokeWispSeed(
                    xFrac = x,
                    spawnProgress = spawn,
                    lifeFrac = (0.34f + nextFloat() * 0.30f).coerceAtMost(1f - spawn),
                    lengthDp = 42f + nextFloat() * 72f,
                    riseDp = 82f + nextFloat() * 124f,
                    swayAmpDp = 8f + nextFloat() * 16f,
                    strokeWidthDp = 6f + nextFloat() * 8f,
                    phase = nextFloat() * TWO_PI,
                    colorIndex = i % 4
                )
            )
        }
        particles to smokeList
    }

    val flakePath = remember { Path() }
    val wavePath = remember { Path() }
    val wispPath = remember { Path() }

    Canvas(
        modifier = modifier.drawWithCache {
            val w = size.width
            val h = size.height
            val d = density
            val veilH = 82.dp.toPx()
            val puffH = 98.dp.toPx()
            val ampMaxPx = 11.dp.toPx()

            val emberOuterColor = if (isDark) Color(0xFFF97316) else Color(0xFFEA580C)
            val emberMidColor = if (isDark) Color(0xFFFDE68A) else Color(0xFFF59E0B)
            val ashMistColor = if (isDark) Color(0xFF94A3B8) else Color(0xFF64748B)
            val glintColor = Color(0xFFFFFFFF)

            val veilBrush = Brush.verticalGradient(
                0.00f to Color.Transparent,
                0.38f to ashMistColor.copy(alpha = if (isDark) 0.14f else 0.12f),
                0.76f to emberOuterColor.copy(alpha = if (isDark) 0.24f else 0.19f),
                0.94f to emberMidColor.copy(alpha = if (isDark) 0.32f else 0.22f),
                1.00f to Color.Transparent,
                startY = 0f,
                endY = veilH
            )
            val ignitionBrush = Brush.radialGradient(
                0.00f to emberMidColor.copy(alpha = if (isDark) 0.56f else 0.34f),
                0.38f to emberOuterColor.copy(alpha = if (isDark) 0.30f else 0.22f),
                0.74f to ashMistColor.copy(alpha = if (isDark) 0.12f else 0.09f),
                1.00f to Color.Transparent,
                center = Offset(w * 0.5f, puffH * 0.90f),
                radius = (w * 0.58f).coerceAtLeast(1f)
            )
            val waveOuterStroke = Stroke(width = 22.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            val waveMidStroke = Stroke(width = 9.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            val waveHotStroke = Stroke(width = 2.8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            val waveCoreStroke = Stroke(width = 1.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            val flakeRimStroke = Stroke(width = 0.85.dp.toPx(), join = StrokeJoin.Round)
            val wispOuterStrokes = Array(wisps.size) { idx ->
                Stroke(width = wisps[idx].strokeWidthDp * d * 1.1f, cap = StrokeCap.Round)
            }
            val wispGlowStrokes = Array(wisps.size) { idx ->
                Stroke(width = wisps[idx].strokeWidthDp * 0.36f * d, cap = StrokeCap.Round)
            }

            onDrawBehind {
                if (w <= 1f || h <= 1f) return@onDrawBehind
                val p = progressProvider().coerceIn(0f, 1f)
                if (p <= 0.001f || p >= 0.999f) return@onDrawBehind

                val waveCenterY = ashWaveCenterYFrac(p) * h
                val ampPx = ampMaxPx * (1f - p * 0.35f)

                // 1. Soft bottom-edge ignition puff as the sheet begins turning to ash
                if (p < 0.26f) {
                    val t = p / 0.26f
                    val env = if (t < 0.24f) t / 0.24f else (1f - (t - 0.24f) / 0.76f)
                    val smooth = env * env
                    if (smooth > 0.01f) {
                        translate(top = h - puffH) {
                            drawRect(brush = ignitionBrush, size = Size(w, puffH), alpha = smooth)
                        }
                    }
                }

                // 2. Sheer rising smoke wisps drifting off the ascending burn line (never opaque black!)
                for (i in 0 until wisps.size) {
                    val r = wisps[i]
                    val local = (p - r.spawnProgress) / r.lifeFrac
                    if (local <= 0f || local >= 1f) continue
                    val env = sin(local * PI.toFloat())
                    val alpha = env * env * (if (isDark) 0.22f else 0.17f)
                    if (alpha < 0.01f) continue

                    val baseX = r.xFrac * w + 16f * d * local
                    val startY = ashWaveCenterYFrac(r.spawnProgress) * h - (r.riseDp * d) * local
                    val lenPx = (r.lengthDp * d) * (0.6f + 0.4f * env)
                    val swayPx = r.swayAmpDp * d

                    wispPath.rewind()
                    val x0 = baseX + sin(local * 5.2f + r.phase) * swayPx
                    val x1 = baseX + sin(local * 5.2f + r.phase + 1.5f) * swayPx * 0.85f
                    val x2 = baseX + sin(local * 5.2f + r.phase + 2.8f) * swayPx * 1.15f
                    wispPath.moveTo(x0, startY)
                    wispPath.quadraticTo(x1, startY - lenPx * 0.52f, x2, startY - lenPx)

                    val smokeColor = ashPalette[r.colorIndex]
                    drawPath(
                        path = wispPath,
                        color = smokeColor.copy(alpha = alpha),
                        style = wispOuterStrokes[i]
                    )
                    // Subtle warm ember backlight caught near the wisp root
                    if (local < 0.45f) {
                        val glowA = (1f - local / 0.45f) * alpha * 0.9f
                        drawPath(
                            path = wispPath,
                            color = emberOuterColor.copy(alpha = glowA),
                            style = wispGlowStrokes[i]
                        )
                    }
                }

                // 3. Organic jagged ember burn-front locked to the clipped sheet contour
                val waveEnv = when {
                    p < 0.08f -> p / 0.08f
                    p < ASH_WAVE_SWEEP_END_FRAC -> 1f
                    else -> (1f - (p - ASH_WAVE_SWEEP_END_FRAC) / 0.14f).coerceIn(0f, 1f)
                }
                if (waveEnv > 0.01f && waveCenterY in -veilH..(h + veilH)) {
                    translate(top = waveCenterY - veilH * 0.72f) {
                        drawRect(brush = veilBrush, size = Size(w, veilH), alpha = waveEnv)
                    }
                    wavePath.rewind()
                    val segments = 28
                    for (s in 0..segments) {
                        val xf = s.toFloat() / segments
                        val sx = xf * w
                        val sy = waveCenterY + ashEdgeOffsetPx(xf, p, ampPx)
                        if (s == 0) wavePath.moveTo(sx, sy) else wavePath.lineTo(sx, sy)
                    }
                    drawPath(wavePath, color = ashMistColor.copy(alpha = waveEnv * (if (isDark) 0.22f else 0.18f)), style = waveOuterStroke)
                    drawPath(wavePath, color = emberOuterColor.copy(alpha = waveEnv * (if (isDark) 0.42f else 0.32f)), style = waveMidStroke)
                    drawPath(wavePath, color = emberMidColor.copy(alpha = waveEnv * (if (isDark) 0.85f else 0.70f)), style = waveHotStroke)
                    drawPath(wavePath, color = glintColor.copy(alpha = waveEnv * (if (isDark) 0.90f else 0.60f)), style = waveCoreStroke)
                }

                // 4. 260 fluttering paper-ash flakes, cooling ember sparks, cinder streaks & dust motes
                for (i in 0 until seeds.size) {
                    val s = seeds[i]
                    val local = (p - s.spawnProgress) / s.lifeFrac
                    if (local <= 0f || local >= 1f) continue

                    val inv = 1f - local
                    val fade = if (local < 0.08f) {
                        local / 0.08f
                    } else {
                        ((inv / 0.92f).coerceIn(0f, 1f)).pow(1.35f)
                    }
                    val flicker = if (s.kind == ASH_KIND_EMBER) {
                        0.64f + 0.36f * sin(local * s.flickerSpeed + s.phase)
                    } else {
                        0.82f + 0.18f * sin(local * (s.flickerSpeed * 0.5f) + s.phase)
                    }
                    val alpha = (fade * flicker).coerceIn(0f, 1f)
                    if (alpha < 0.015f) continue

                    val localSq = local * local
                    val sway = sin(local * PI.toFloat() * s.swayFreq + s.phase) * (s.swayAmpDp * d) * local
                    val px = s.xFrac * w + (s.vxDp * d) * local + sway
                    val py = s.yFrac * h +
                        ashEdgeOffsetPx(s.xFrac, s.spawnProgress, ampPx) * inv +
                        (s.vyDp * d) * local +
                        (s.liftAccelDp * d) * localSq

                    val pad = 38f * d
                    if (px < -pad || px > w + pad || py < -pad * 1.8f || py > h + pad) continue

                    val sz = (s.sizeDp * d) * (0.58f + 0.42f * inv)
                    // Cooling effect: embers transition smoothly from glowing amber/coral into silver slate ash
                    val coolT = (local * 1.25f).coerceIn(0f, 1f)
                    val ashColor = ashPalette[s.ashColorIndex]
                    val emberColor = emberPalette[s.emberColorIndex]

                    when (s.kind) {
                        ASH_KIND_FLAKE -> {
                            val rotRad = (s.rot0Deg + s.spinDeg * local) * DEG_TO_RAD
                            val cr = cos(rotRad)
                            val sr = sin(rotRad)
                            // Fluttering 3D tumble foreshortening like light burned paper flakes
                            val tumble = 0.28f + 0.72f * abs(cos(local * 6.8f + s.phase))
                            val rx = sz * 1.25f
                            val ry = sz * 0.74f * tumble
                            val skew = sin(s.phase) * sz * 0.35f

                            flakePath.rewind()
                            flakePath.moveTo(px + cr * rx, py + sr * rx)
                            flakePath.lineTo(px - sr * ry + cr * skew, py + cr * ry + sr * skew)
                            flakePath.lineTo(px - cr * (rx * 0.85f), py - sr * (rx * 0.85f))
                            flakePath.lineTo(px + sr * (ry * 0.90f) - cr * skew * 0.6f, py - cr * (ry * 0.90f) - sr * skew * 0.6f)
                            flakePath.close()

                            // Slight ember glow on the leading edge of freshly charred flakes
                            val flakeColor = if (local < 0.35f) {
                                lerp(emberColor, ashColor, (local / 0.35f).coerceIn(0f, 1f))
                            } else {
                                ashColor
                            }
                            drawPath(flakePath, color = flakeColor.copy(alpha = alpha * (if (isDark) 0.78f else 0.72f)))
                            if (local < 0.42f) {
                                drawPath(
                                    flakePath,
                                    color = emberMidColor.copy(alpha = alpha * (1f - local / 0.42f) * 0.70f),
                                    style = flakeRimStroke
                                )
                            } else if (isDark) {
                                drawPath(
                                    flakePath,
                                    color = glintColor.copy(alpha = alpha * 0.26f),
                                    style = flakeRimStroke
                                )
                            }
                        }
                        ASH_KIND_EMBER -> {
                            val liveColor = lerp(emberColor, ashColor, coolT * 0.55f)
                            if (s.hasHalo) {
                                drawCircle(
                                    color = emberColor.copy(alpha = alpha * (1f - coolT * 0.65f) * 0.30f),
                                    radius = sz * (2.6f + local * 1.1f),
                                    center = Offset(px, py)
                                )
                            }
                            drawCircle(
                                color = liveColor.copy(alpha = alpha * 0.96f),
                                radius = sz.coerceAtLeast(0.95f),
                                center = Offset(px, py)
                            )
                            if (coolT < 0.65f) {
                                drawCircle(
                                    color = glintColor.copy(alpha = alpha * (1f - coolT) * 0.88f),
                                    radius = (sz * 0.40f).coerceAtLeast(0.65f),
                                    center = Offset(px, py)
                                )
                            }
                        }
                        ASH_KIND_CINDER -> {
                            val tailScale = 0.088f * (0.45f + 0.55f * inv)
                            val instVx = s.vxDp * d + cos(local * PI.toFloat() * s.swayFreq + s.phase) * (s.swayAmpDp * d) * 0.6f
                            val instVy = (s.vyDp + 2f * s.liftAccelDp * local) * d
                            val head = Offset(px, py)
                            val tail = Offset(px - instVx * tailScale, py - instVy * tailScale)
                            val streakColor = lerp(emberColor, ashColor, coolT * 0.5f)
                            drawLine(
                                color = streakColor.copy(alpha = alpha * 0.62f),
                                start = tail,
                                end = head,
                                strokeWidth = (sz * 1.65f).coerceAtLeast(1f),
                                cap = StrokeCap.Round
                            )
                            drawLine(
                                color = glintColor.copy(alpha = alpha * (1f - coolT * 0.5f) * 0.85f),
                                start = Offset((px + tail.x) * 0.5f, (py + tail.y) * 0.5f),
                                end = head,
                                strokeWidth = (sz * 0.72f).coerceAtLeast(0.8f),
                                cap = StrokeCap.Round
                            )
                        }
                        else -> {
                            val dustColor = if (s.ashColorIndex == 0 && local < 0.30f) {
                                lerp(emberMidColor, ashColor, local / 0.30f)
                            } else {
                                ashColor
                            }
                            if (s.hasHalo) {
                                drawCircle(
                                    color = dustColor.copy(alpha = alpha * 0.20f),
                                    radius = sz * 2.2f,
                                    center = Offset(px, py)
                                )
                            }
                            drawCircle(
                                color = dustColor.copy(alpha = alpha * (if (isDark) 0.80f else 0.70f)),
                                radius = sz.coerceAtLeast(0.75f),
                                center = Offset(px, py)
                            )
                        }
                    }
                }
            }
        }
    ) {}
}
