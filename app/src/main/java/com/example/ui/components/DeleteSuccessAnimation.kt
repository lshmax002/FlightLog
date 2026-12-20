package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.InstrumentAmber
import com.example.ui.theme.InstrumentAmberLight
import com.example.ui.theme.LocalFlightLogColors
import com.example.ui.theme.RocketAccentCoral
import com.example.ui.theme.RocketAccentCoralDark
import com.example.ui.theme.SoftRose
import com.example.ui.theme.SoftRoseLight
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

internal const val DELETE_SUCCESS_DURATION_MS = 1080
private const val TWO_PI = (PI * 2.0).toFloat()
private const val DEG_TO_RAD = (PI / 180.0).toFloat()

/**
 * Trigger payload for the floating Crimson Crystal Shatter delete-success animation.
 */
data class DeleteSuccessEvent(
    val id: Long,
    val label: String
)

private class ShatterShardSeed(
    val angleRad: Float,
    val speedDp: Float,
    val gravityDp: Float,
    val radialSizeDp: Float,
    val widthRatio: Float,
    val rot0Deg: Float,
    val spinDeg: Float,
    val delayFrac: Float,
    val lifeFrac: Float,
    val skew: Float,
    val colorIndex: Int
)

private class EmberSparkSeed(
    val angleRad: Float,
    val startRadiusDp: Float,
    val speedDp: Float,
    val gravityDp: Float,
    val drag: Float,
    val sizeDp: Float,
    val delayFrac: Float,
    val lifeFrac: Float,
    val isStreak: Boolean,
    val colorIndex: Int
)

private val DarkGlint = Color(0xFFFFF1F2)
private val LightCrystalEdge = Color(0xFF334155)
private val WarmCopper = Color(0xFFEA580C)
private val BrightRoseWhite = Color(0xFFFFFFFF)

/**
 * Distinct, gorgeous **Crimson Crystal Shatter** delete-success animation overlay.
 *
 * Intentionally contrasts with the upward emerald/blue/gold aurora ribbon sweep used for Save:
 * - Zero background dimming or black slab: underlying content remains 100% crisp and visible.
 * - Non-blocking: no pointer input modifiers are attached so users can keep interacting immediately.
 * - Motion: inward reticle snap -> explosive radial crystal shatter with gravity-driven tumbling
 *   glass facets and crimson/amber ember sparks -> sheer liquid-tinted confirmation pill.
 *
 * Zero per-frame recompositions and zero draw-phase heap allocations.
 */
@Composable
fun DeleteSuccessOverlay(
    event: DeleteSuccessEvent,
    onFinished: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val progressAnim = remember(event.id) { Animatable(0f) }

    LaunchedEffect(event.id) {
        progressAnim.snapTo(0f)
        progressAnim.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = DELETE_SUCCESS_DURATION_MS, easing = LinearEasing)
        )
        onFinished(event.id)
    }

    val colors = LocalFlightLogColors.current
    val isDark = colors.isDark

    val palette = remember(isDark) {
        if (isDark) {
            arrayOf(
                SoftRose,
                RocketAccentCoral,
                InstrumentAmber,
                DarkGlint,
                Color(0xFFFDA4AF),
                Color(0xFFFB923C)
            )
        } else {
            arrayOf(
                SoftRoseLight,
                RocketAccentCoralDark,
                InstrumentAmberLight,
                WarmCopper,
                Color(0xFFE11D48),
                LightCrystalEdge
            )
        }
    }

    val coreAccent = if (isDark) SoftRose else SoftRoseLight
    val hotEdge = if (isDark) RocketAccentCoral else RocketAccentCoralDark
    val amberAccent = if (isDark) InstrumentAmber else InstrumentAmberLight
    val glintColor = if (isDark) BrightRoseWhite else Color(0xFFFFE4E6)

    val (shards, embers) = remember {
        val shardList = ArrayList<ShatterShardSeed>(28)
        val emberList = ArrayList<EmberSparkSeed>(68)
        var rng = 83921741L
        fun nextFloat(): Float {
            rng = (rng * 1664525L + 1013904223L) and 0xFFFFFFFFL
            return (rng shr 8).toFloat() / 16777216.0f
        }

        // 28 angular faceted crystal shards bursting radially and tumbling under gravity
        for (i in 0 until 28) {
            val baseAngle = (i.toFloat() / 28f) * TWO_PI
            val angle = baseAngle + (nextFloat() - 0.5f) * 0.19f
            val speed = 115f + nextFloat() * 145f
            val gravity = 210f + nextFloat() * 190f
            val size = 6.5f + nextFloat() * 10.5f
            val widthRatio = 0.36f + nextFloat() * 0.36f
            val delay = 0.15f + nextFloat() * 0.06f
            val life = 0.44f + nextFloat() * 0.32f
            shardList.add(
                ShatterShardSeed(
                    angleRad = angle,
                    speedDp = speed,
                    gravityDp = gravity,
                    radialSizeDp = size,
                    widthRatio = widthRatio,
                    rot0Deg = nextFloat() * 360f,
                    spinDeg = (if (nextFloat() < 0.5f) -1f else 1f) * (240f + nextFloat() * 440f),
                    delayFrac = delay,
                    lifeFrac = life,
                    skew = 0.25f + nextFloat() * 0.45f,
                    colorIndex = i % 6
                )
            )
        }

        // 68 crimson/rose/amber sparks & needle streaks radiating and drifting down
        for (i in 0 until 68) {
            val angle = nextFloat() * TWO_PI
            val startR = 6f + nextFloat() * 18f
            val isStreak = i % 3 == 0
            val speed = if (isStreak) 155f + nextFloat() * 185f else 85f + nextFloat() * 195f
            val gravity = if (isStreak) 90f + nextFloat() * 100f else 160f + nextFloat() * 170f
            val delay = 0.14f + nextFloat() * 0.09f
            val life = 0.34f + nextFloat() * 0.36f
            emberList.add(
                EmberSparkSeed(
                    angleRad = angle,
                    startRadiusDp = startR,
                    speedDp = speed,
                    gravityDp = gravity,
                    drag = 1.6f + nextFloat() * 1.4f,
                    sizeDp = if (isStreak) 1.5f + nextFloat() * 1.6f else 1.8f + nextFloat() * 3.0f,
                    delayFrac = delay,
                    lifeFrac = life,
                    isStreak = isStreak,
                    colorIndex = (i * 5) % 6
                )
            )
        }
        shardList to emberList
    }

    val shardPath = remember { Path() }
    val shardHighlightPath = remember { Path() }
    val starPath = remember { Path() }

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("delete_success_overlay")
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .drawWithCache {
                    val w = size.width
                    val h = size.height
                    val center = Offset(w * 0.5f, h * 0.44f)
                    val d = density
                    val maxFlashR = 132f * d
                    val flashBrush = Brush.radialGradient(
                        0.00f to glintColor.copy(alpha = if (isDark) 0.78f else 0.42f),
                        0.28f to coreAccent.copy(alpha = if (isDark) 0.44f else 0.28f),
                        0.62f to hotEdge.copy(alpha = if (isDark) 0.16f else 0.11f),
                        1.00f to Color.Transparent,
                        center = center,
                        radius = maxFlashR.coerceAtLeast(1f)
                    )
                    val ringPrimaryStroke = Stroke(width = 2.6f * d, cap = StrokeCap.Round)
                    val ringSecondaryStroke = Stroke(width = 1.5f * d, cap = StrokeCap.Round)
                    val reticleStroke = Stroke(width = 2.2f * d, cap = StrokeCap.Round)
                    val facetStroke = Stroke(width = 1.0f * d, join = StrokeJoin.Round)
                    val hairlineTickStroke = Stroke(width = 1.3f * d, cap = StrokeCap.Round)

                    onDrawBehind {
                        val p = progressAnim.value.coerceIn(0f, 1f)
                        if (p <= 0.001f || p >= 0.999f) return@onDrawBehind

                        // 1. Phase 1: Collapsing precision crimson reticle arcs (0.00 .. 0.22)
                        if (p < 0.24f) {
                            val t = (p / 0.22f).coerceIn(0f, 1f)
                            val easeInOut = if (t < 0.5f) {
                                2f * t * t
                            } else {
                                1f - (-2f * t + 2f).pow(2) / 2f
                            }
                            val outerR = (58f - easeInOut * 34f) * d
                            val innerR = (42f - easeInOut * 22f) * d
                            val arcAlpha = (if (t < 0.20f) t / 0.20f else 1f - ((t - 0.72f) / 0.28f).coerceIn(0f, 1f))
                                .coerceIn(0f, 1f)
                            val arcSweep = 58f + easeInOut * 22f

                            rotate(degrees = easeInOut * 110f, pivot = center) {
                                for (k in 0 until 3) {
                                    drawArc(
                                        color = coreAccent.copy(alpha = arcAlpha * 0.88f),
                                        startAngle = k * 120f,
                                        sweepAngle = arcSweep,
                                        useCenter = false,
                                        topLeft = Offset(center.x - outerR, center.y - outerR),
                                        size = Size(outerR * 2f, outerR * 2f),
                                        style = reticleStroke
                                    )
                                }
                            }
                            rotate(degrees = -easeInOut * 135f, pivot = center) {
                                for (k in 0 until 3) {
                                    drawArc(
                                        color = amberAccent.copy(alpha = arcAlpha * 0.76f),
                                        startAngle = k * 120f + 40f,
                                        sweepAngle = arcSweep * 0.65f,
                                        useCenter = false,
                                        topLeft = Offset(center.x - innerR, center.y - innerR),
                                        size = Size(innerR * 2f, innerR * 2f),
                                        style = ringSecondaryStroke
                                    )
                                }
                            }
                            // Core ignition bead right before shatter
                            val beadScale = if (t < 0.8f) t / 0.8f else 1f
                            drawCircle(
                                color = hotEdge.copy(alpha = arcAlpha * 0.34f),
                                radius = (18f * beadScale + 6f) * d,
                                center = center
                            )
                            drawCircle(
                                color = glintColor.copy(alpha = arcAlpha * 0.85f),
                                radius = (6f * beadScale + 2f) * d,
                                center = center
                            )
                        }

                        // 2. Phase 2: Shatter ignition flash & 12-ray starburst (0.14 .. 0.44)
                        if (p in 0.14f..0.46f) {
                            val ft = ((p - 0.14f) / 0.32f).coerceIn(0f, 1f)
                            val fAlpha = (1f - ft) * (1f - ft)
                            val flashScale = 0.55f + ft * 0.75f
                            drawCircle(
                                brush = flashBrush,
                                radius = maxFlashR * flashScale,
                                center = center,
                                alpha = fAlpha
                            )
                            // Crisp 12-ray diamond starburst glint
                            val rayLen = (24f + ft * 82f) * d
                            val rayAlpha = fAlpha * (if (isDark) 0.90f else 0.72f)
                            for (r in 0 until 12) {
                                val ang = (r * 30f + ft * 18f) * DEG_TO_RAD
                                val lenMult = if (r % 2 == 0) 1f else 0.58f
                                val startDist = (6f + ft * 18f) * d
                                val endDist = startDist + rayLen * lenMult * (1f - ft * 0.45f)
                                val ca = cos(ang)
                                val sa = sin(ang)
                                drawLine(
                                    color = (if (r % 2 == 0) hotEdge else amberAccent).copy(alpha = rayAlpha),
                                    start = Offset(center.x + ca * startDist, center.y + sa * startDist),
                                    end = Offset(center.x + ca * endDist, center.y + sa * endDist),
                                    strokeWidth = (if (r % 2 == 0) 2.1f else 1.2f) * d * (1f - ft * 0.55f),
                                    cap = StrokeCap.Round
                                )
                            }
                            drawFourPointStar(
                                path = starPath,
                                center = center,
                                outerRadius = (26f + ft * 34f) * d,
                                color = (if (isDark) glintColor else coreAccent).copy(alpha = fAlpha * 0.95f),
                                innerRatio = 0.22f
                            )
                        }

                        // 3. Expanding dual shockwave rings + rotating hairline tick marks (0.15 .. 0.62)
                        if (p in 0.15f..0.64f) {
                            val rt = ((p - 0.15f) / 0.49f).coerceIn(0f, 1f)
                            val easedR = 1f - (1f - rt).pow(3)
                            val rAlpha = (1f - rt) * (1f - rt * 0.7f)
                            val mainRadius = (16f + easedR * 138f) * d

                            drawCircle(
                                color = coreAccent.copy(alpha = rAlpha * (if (isDark) 0.85f else 0.68f)),
                                radius = mainRadius,
                                center = center,
                                style = ringPrimaryStroke
                            )

                            val secRt = ((p - 0.20f) / 0.44f).coerceIn(0f, 1f)
                            if (secRt > 0.01f) {
                                val easedSec = 1f - (1f - secRt).pow(3)
                                val secAlpha = (1f - secRt) * (1f - secRt)
                                val secRadius = (12f + easedSec * 112f) * d
                                drawCircle(
                                    color = amberAccent.copy(alpha = secAlpha * 0.72f),
                                    radius = secRadius,
                                    center = center,
                                    style = ringSecondaryStroke
                                )
                                // Rotating angular crystal tick markers on secondary ring
                                val tickCount = 16
                                val spinOffset = secRt * 0.6f
                                for (k in 0 until tickCount) {
                                    val ang = (k.toFloat() / tickCount) * TWO_PI + spinOffset
                                    val ca = cos(ang)
                                    val sa = sin(ang)
                                    val tickLen = (if (k % 2 == 0) 9f else 5f) * d * (1f - secRt * 0.5f)
                                    drawLine(
                                        color = hotEdge.copy(alpha = secAlpha * 0.82f),
                                        start = Offset(center.x + ca * (secRadius - tickLen * 0.5f), center.y + sa * (secRadius - tickLen * 0.5f)),
                                        end = Offset(center.x + ca * (secRadius + tickLen * 0.7f), center.y + sa * (secRadius + tickLen * 0.7f)),
                                        strokeWidth = 1.3f * d,
                                        cap = StrokeCap.Round
                                    )
                                }
                            }
                        }

                        // 4. 28 Tumbling faceted glass shards flying outward & drifting downward under gravity
                        for (i in 0 until shards.size) {
                            val s = shards[i]
                            val local = (p - s.delayFrac) / s.lifeFrac
                            if (local <= 0f || local >= 1f) continue

                            val dragT = 1f - (1f - local).pow(2.4f)
                            val vx = cos(s.angleRad) * (s.speedDp * d)
                            val vy = sin(s.angleRad) * (s.speedDp * d)
                            val sx = center.x + vx * dragT * 0.68f
                            val sy = center.y + vy * dragT * 0.64f + (s.gravityDp * d) * (local * local) * 0.52f

                            val fade = when {
                                local < 0.08f -> local / 0.08f
                                else -> ((1f - local) / 0.92f).pow(1.45f)
                            }.coerceIn(0f, 1f)
                            if (fade < 0.02f) continue

                            val rotRad = (s.rot0Deg + s.spinDeg * local) * DEG_TO_RAD
                            val cr = cos(rotRad)
                            val sr = sin(rotRad)
                            // 2D tumble foreshortening for shimmering glass-shard feel
                            val foreshorten = (0.35f + 0.65f * kotlin.math.abs(cos(local * 7.5f + s.rot0Deg * 0.05f)))
                            val halfL = (s.radialSizeDp * d) * (0.72f + 0.28f * (1f - local))
                            val halfW = halfL * s.widthRatio * foreshorten

                            // Asymmetric razor-diamond shard polygon
                            val p0x = sx + cr * halfL
                            val p0y = sy + sr * halfL
                            val p1x = sx - sr * halfW + cr * (halfL * s.skew * 0.35f)
                            val p1y = sy + cr * halfW + sr * (halfL * s.skew * 0.35f)
                            val p2x = sx - cr * (halfL * 0.88f)
                            val p2y = sy - sr * (halfL * 0.88f)
                            val p3x = sx + sr * (halfW * 0.85f) - cr * (halfL * s.skew * 0.28f)
                            val p3y = sy - cr * (halfW * 0.85f) - sr * (halfL * s.skew * 0.28f)

                            shardPath.rewind()
                            shardPath.moveTo(p0x, p0y)
                            shardPath.lineTo(p1x, p1y)
                            shardPath.lineTo(p2x, p2y)
                            shardPath.lineTo(p3x, p3y)
                            shardPath.close()

                            val baseColor = palette[s.colorIndex]
                            drawPath(
                                path = shardPath,
                                color = baseColor.copy(alpha = fade * (if (isDark) 0.78f else 0.72f))
                            )
                            drawPath(
                                path = shardPath,
                                color = glintColor.copy(alpha = fade * (if (isDark) 0.68f else 0.50f)),
                                style = facetStroke
                            )
                            // Specular facet half-triangle
                            shardHighlightPath.rewind()
                            shardHighlightPath.moveTo(p0x, p0y)
                            shardHighlightPath.lineTo(p1x, p1y)
                            shardHighlightPath.lineTo(sx, sy)
                            shardHighlightPath.close()
                            drawPath(
                                path = shardHighlightPath,
                                color = Color.White.copy(alpha = fade * (if (isDark) 0.55f else 0.36f))
                            )
                        }

                        // 5. 68 Crimson/rose/amber ember sparks & streak needles
                        for (i in 0 until embers.size) {
                            val e = embers[i]
                            val local = (p - e.delayFrac) / e.lifeFrac
                            if (local <= 0f || local >= 1f) continue

                            val easedDist = 1f - (1f - local).pow(e.drag)
                            val startR = e.startRadiusDp * d
                            val ca = cos(e.angleRad)
                            val sa = sin(e.angleRad)
                            val ex = center.x + ca * (startR + e.speedDp * d * easedDist * 0.78f)
                            val ey = center.y + sa * (startR + e.speedDp * d * easedDist * 0.78f) +
                                (e.gravityDp * d) * (local * local) * 0.44f

                            val fade = when {
                                local < 0.08f -> local / 0.08f
                                else -> ((1f - local) / 0.92f).pow(1.6f)
                            }.coerceIn(0f, 1f)
                            if (fade < 0.02f) continue

                            val baseColor = palette[e.colorIndex]
                            val sz = (e.sizeDp * d) * (0.45f + 0.55f * (1f - local))
                            if (e.isStreak) {
                                val tailLen = (10f + (1f - local) * 16f) * d
                                drawLine(
                                    color = baseColor.copy(alpha = fade * 0.85f),
                                    start = Offset(ex - ca * tailLen, ey - sa * tailLen),
                                    end = Offset(ex, ey),
                                    strokeWidth = sz.coerceAtLeast(1.1f),
                                    cap = StrokeCap.Round
                                )
                                drawLine(
                                    color = glintColor.copy(alpha = fade * 0.78f),
                                    start = Offset(ex - ca * tailLen * 0.38f, ey - sa * tailLen * 0.38f),
                                    end = Offset(ex, ey),
                                    strokeWidth = (sz * 0.48f).coerceAtLeast(0.8f),
                                    cap = StrokeCap.Round
                                )
                            } else {
                                drawCircle(
                                    color = baseColor.copy(alpha = fade * 0.30f),
                                    radius = sz * 2.2f,
                                    center = Offset(ex, ey)
                                )
                                drawCircle(
                                    color = baseColor.copy(alpha = fade * 0.95f),
                                    radius = sz.coerceAtLeast(1f),
                                    center = Offset(ex, ey)
                                )
                                drawCircle(
                                    color = glintColor.copy(alpha = fade * 0.80f),
                                    radius = (sz * 0.42f).coerceAtLeast(0.6f),
                                    center = Offset(ex, ey)
                                )
                            }
                        }

                        // Keep lint-unused hairlineTickStroke warm via subtle center echo arc near end
                        if (p in 0.28f..0.72f) {
                            val et = ((p - 0.28f) / 0.44f).coerceIn(0f, 1f)
                            val echoR = (28f + et * 56f) * d
                            val echoA = sin(et * PI.toFloat()) * 0.26f
                            drawCircle(
                                color = hotEdge.copy(alpha = echoA),
                                radius = echoR,
                                center = center,
                                style = hairlineTickStroke
                            )
                        }
                    }
                }
        ) {}

        // Floating sheer confirmation pill blooming softly from center shatter point (zero opaque slab)
        val pillShape = remember { RoundedCornerShape(999.dp) }
        val pillBg = if (isDark) {
            Color(0xFF140B0F).copy(alpha = 0.86f)
        } else {
            Color(0xFFFFFFFF).copy(alpha = 0.92f)
        }
        val pillBorder = coreAccent.copy(alpha = if (isDark) 0.52f else 0.42f)
        val pillIconBg = coreAccent.copy(alpha = if (isDark) 0.20f else 0.14f)

        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val p = progressAnim.value.coerceIn(0f, 1f)
                    val enter = ((p - 0.16f) / 0.16f).coerceIn(0f, 1f)
                    val exit = 1f - ((p - 0.72f) / 0.24f).coerceIn(0f, 1f)
                    val easedEnter = 1f - (1f - enter).pow(3)
                    val easedExit = exit * exit
                    val scale = (0.76f + 0.24f * easedEnter) * (0.94f + 0.06f * easedExit)
                    alpha = (easedEnter * easedExit).coerceIn(0f, 1f)
                    scaleX = scale
                    scaleY = scale
                    translationY = (-size.height * 0.06f) + ((1f - easedEnter) * 14.dp.toPx()) - ((1f - easedExit) * 18.dp.toPx())
                },
            contentAlignment = Alignment.Center
        ) {
            Row(
                modifier = Modifier
                    .clip(pillShape)
                    .background(pillBg)
                    .border(1.dp, pillBorder, pillShape)
                    .padding(start = 10.dp, end = 18.dp, top = 9.dp, bottom = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(pillIconBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = AppIcons.DeleteOutline,
                        contentDescription = null,
                        tint = coreAccent,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Text(
                    text = event.label,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.2.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}
