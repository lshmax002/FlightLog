package com.example.ui.components

import android.os.SystemClock
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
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
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.example.R
import com.example.ui.theme.ExcavatorAmber
import com.example.ui.theme.ExcavatorBronze
import com.example.ui.theme.ExcavatorSoilGold
import com.example.ui.theme.ExcavatorYellow
import com.example.ui.theme.LocalFlightLogColors
import com.example.ui.theme.SakuraStarBlush
import com.example.ui.theme.SakuraStarPearl
import com.example.ui.theme.SakuraStarRose
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private data class TruckStarSeed(val xFrac: Float, val yFrac: Float, val rDp: Float, val phase: Float)
private data class PetalSeed(val xOffset: Float, val yBase: Float, val speed: Float, val sway: Float, val sizeDp: Float, val phase: Float)

private val TRUCK_STARS = listOf(
    TruckStarSeed(0.08f, 0.14f, 2.2f, 0.2f),
    TruckStarSeed(0.21f, 0.26f, 1.3f, 1.4f),
    TruckStarSeed(0.35f, 0.11f, 1.8f, 2.1f),
    TruckStarSeed(0.49f, 0.22f, 1.2f, 0.8f),
    TruckStarSeed(0.62f, 0.13f, 2.4f, 3.0f),
    TruckStarSeed(0.76f, 0.25f, 1.4f, 4.1f),
    TruckStarSeed(0.89f, 0.16f, 2.0f, 5.2f),
    TruckStarSeed(0.16f, 0.34f, 1.1f, 2.7f),
    TruckStarSeed(0.71f, 0.33f, 1.2f, 1.9f),
    TruckStarSeed(0.42f, 0.31f, 1.5f, 3.8f)
)

private val TRUCK_PETALS = listOf(
    PetalSeed(0.12f, 0.22f, 0.16f, 10f, 3.2f, 0.0f),
    PetalSeed(0.34f, 0.38f, 0.21f, 12f, 2.6f, 1.3f),
    PetalSeed(0.56f, 0.28f, 0.18f, 9f, 3.5f, 2.6f),
    PetalSeed(0.79f, 0.44f, 0.24f, 11f, 2.8f, 3.9f),
    PetalSeed(0.91f, 0.19f, 0.19f, 8f, 3.0f, 5.1f)
)

private val WHEEL_SPOKE_COS = floatArrayOf(1f, 0.5f, -0.5f)
private val WHEEL_SPOKE_SIN = floatArrayOf(0f, 0.8660254f, 0.8660254f)

/**
 * Exquisite looping empty-state diorama for the Female Miner edition ("尚未挖掘").
 * A centered bright-yellow/amber ore dump truck laden with shimmering crystals rushes rightward
 * while a multi-layer sakura-pink mining landscape scrolls smoothly backward (right-to-left).
 *
 * Advances strictly while lifecycle is RESUMED and [isActive] is true, and reads clock only
 * inside draw phase with cached Skia brushes/paths for zero per-frame recompositions or GC churn.
 */
@Composable
fun OreTruckEmptyStateCard(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    isActive: Boolean = LocalPageActive.current
) {
    AvionicsCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("ore_truck_empty_state"),
        cornerRadius = 22.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            OreTruckJourneyIllustration(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(144.dp),
                isActive = isActive
            )

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(4.dp))
        }
    }
}

/**
 * Reusable dynamic ore-truck journey diorama for Female mode empty states
 * (Counter, History, Trends, and Detail screens).
 *
 * All [Brush] shaders, static truck [Path] shapes, and pixel metrics are pre-built once in
 * `drawWithCache`; frame progression only invalidates the draw phase when [isActive] & RESUMED.
 */
@Composable
fun OreTruckJourneyIllustration(
    modifier: Modifier = Modifier,
    isActive: Boolean = LocalPageActive.current
) {
    val extended = LocalFlightLogColors.current
    val isDark = extended.isDark
    val primary = MaterialTheme.colorScheme.primary
    val lifecycleOwner = LocalLifecycleOwner.current
    // Intentional non-delegated state: read strictly inside onDrawBehind so frames never recompose.
    val elapsedSecState = remember { mutableFloatStateOf(0f) }

    LaunchedEffect(lifecycleOwner, isActive) {
        if (!isActive) return@LaunchedEffect
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            var lastNanos = SystemClock.elapsedRealtimeNanos()
            while (true) {
                withFrameNanos { nowNanos ->
                    val dt = ((nowNanos - lastNanos) * 1e-9).toFloat().coerceIn(0f, 0.05f)
                    elapsedSecState.floatValue += dt
                    lastNanos = nowNanos
                }
            }
        }
    }

    val sceneCd = stringResource(R.string.ore_truck_animation_cd)
    val shape = remember { RoundedCornerShape(16.dp) }

    Spacer(
        modifier = modifier
            .clip(shape)
            .semantics { contentDescription = sceneCd }
            .drawWithCache {
                val w = size.width
                val h = size.height
                if (w <= 8f || h <= 8f) {
                    return@drawWithCache onDrawBehind { }
                }

                val d = density
                val roadY = h * 0.78f

                // Pre-cached Brushes (zero per-frame gradient allocations)
                val skyBrush = if (isDark) {
                    Brush.verticalGradient(
                        0.00f to Color(0xFF0F0B22),
                        0.48f to Color(0xFF1E153A),
                        0.80f to Color(0xFF312054),
                        1.00f to Color(0xFF49285E),
                        startY = 0f,
                        endY = h
                    )
                } else {
                    Brush.verticalGradient(
                        0.00f to Color(0xFFFFF8FA),
                        0.52f to Color(0xFFFCEBF1),
                        1.00f to Color(0xFFF7DAE5),
                        startY = 0f,
                        endY = h
                    )
                }

                val orbCenter = Offset(w * 0.78f, h * 0.28f)
                val orbRadius = (h * 0.46f).coerceAtLeast(1f)
                val orbHaloBrush = Brush.radialGradient(
                    colors = listOf(
                        (if (isDark) SakuraStarPearl else Color.White).copy(alpha = if (isDark) 0.34f else 0.72f),
                        (if (isDark) Color(0xFFC4B5FD) else Color(0xFFF7D5E2)).copy(alpha = if (isDark) 0.22f else 0.42f),
                        Color.Transparent
                    ),
                    center = orbCenter,
                    radius = orbRadius
                )
                val orbColor = if (isDark) SakuraStarPearl else Color.White.copy(alpha = 0.92f)
                val orbSizePx = 12f * d
                val orbCutoutCenter = Offset(orbCenter.x + 4.5f * d, orbCenter.y - 2.5f * d)
                val orbCutoutRadius = 10f * d

                val lanternRadius = (14f * d).coerceAtLeast(1f)
                val lanternGlowBrush = Brush.radialGradient(
                    colors = listOf(
                        ExcavatorSoilGold.copy(alpha = if (isDark) 0.55f else 0.42f),
                        primary.copy(alpha = if (isDark) 0.16f else 0.08f),
                        Color.Transparent
                    ),
                    center = Offset.Zero,
                    radius = lanternRadius
                )

                val roadBrush = Brush.verticalGradient(
                    colors = if (isDark) {
                        listOf(Color(0xFF1F1733), Color(0xFF0E0A1B))
                    } else {
                        listOf(Color(0xFF705260), Color(0xFF4F3843))
                    },
                    startY = roadY,
                    endY = h
                )

                val headlightLen = (115f * d).coerceAtLeast(1f)
                val headlightBrush = Brush.horizontalGradient(
                    colors = listOf(
                        ExcavatorSoilGold.copy(alpha = if (isDark) 0.42f else 0.24f),
                        SakuraStarBlush.copy(alpha = if (isDark) 0.14f else 0.08f),
                        Color.Transparent
                    ),
                    startX = 0f,
                    endX = headlightLen
                )
                val headlightPath = Path().apply {
                    moveTo(0f, -3f * d)
                    lineTo(headlightLen, -10f * d)
                    lineTo(headlightLen, 28f * d)
                    lineTo(0f, 4f * d)
                    close()
                }

                // Pre-cached truck body brushes & static paths in truck-local space: (0, 0) == (truckCenterX, groundY)
                val oreBrush = Brush.verticalGradient(
                    colors = listOf(Color(0xFF5D2646), Color(0xFF341428)),
                    startY = -54f * d,
                    endY = -38f * d
                )
                val bedAndCabBrush = Brush.verticalGradient(
                    colors = listOf(ExcavatorYellow, ExcavatorAmber),
                    startY = -40f * d,
                    endY = -15f * d
                )

                val oreMoundPath = Path().apply {
                    val bedBottom = -38f * d
                    moveTo(-42f * d, bedBottom)
                    lineTo(-31f * d, bedBottom - 12f * d)
                    lineTo(-18f * d, bedBottom - 16f * d)
                    lineTo(-6f * d, bedBottom - 10f * d)
                    lineTo(5f * d, bedBottom)
                    close()
                }

                fun buildCrystalPath(cx: Float, cy: Float, halfW: Float, halfH: Float): Path = Path().apply {
                    moveTo(cx, cy - halfH)
                    lineTo(cx + halfW, cy)
                    lineTo(cx, cy + halfH * 0.7f)
                    lineTo(cx - halfW, cy)
                    close()
                }

                val crystal1Center = Offset(-28f * d, -47f * d)
                val crystal2Center = Offset(-17f * d, -51.5f * d)
                val crystal3Center = Offset(-8f * d, -45.5f * d)
                val crystal1Path = buildCrystalPath(crystal1Center.x, crystal1Center.y, 5.2f * d, 7.2f * d)
                val crystal2Path = buildCrystalPath(crystal2Center.x, crystal2Center.y, 5.8f * d, 8.2f * d)
                val crystal3Path = buildCrystalPath(crystal3Center.x, crystal3Center.y, 4.6f * d, 6.2f * d)
                val crystalEdgeColor = Color.White.copy(alpha = 0.55f)
                val crystalEdgeStroke = Stroke(width = 0.8f * d, join = StrokeJoin.Round)

                val dumpBedPath = Path().apply {
                    moveTo(-46f * d, -40f * d)
                    lineTo(7f * d, -38f * d)
                    lineTo(7f * d, -15f * d)
                    lineTo(-38f * d, -15f * d)
                    lineTo(-46f * d, -24f * d)
                    close()
                }

                val cabBodyPath = Path().apply {
                    moveTo(11f * d, -15f * d)
                    lineTo(11f * d, -38f * d)
                    lineTo(29f * d, -38f * d)
                    lineTo(37f * d, -27f * d)
                    lineTo(46f * d, -25f * d)
                    lineTo(46f * d, -15f * d)
                    close()
                }

                val cabWindowPath = Path().apply {
                    moveTo(15f * d, -24f * d)
                    lineTo(15f * d, -35f * d)
                    lineTo(27.5f * d, -35f * d)
                    lineTo(33.5f * d, -24f * d)
                    close()
                }

                // Reusable dynamic paths (allocated once per cache)
                val starPath = Path()
                val mountainPath = Path()

                // Pre-cached colors & dimension constants
                val skyCloudTint = Color.White.copy(alpha = 0.72f)
                val farRidgeColor = if (isDark) Color(0xFF1D1433) else Color(0xFFF0D2DE)
                val nearRidgeColor = if (isDark) Color(0xFF2C1D4A) else Color(0xFFE2B5C7)
                val poleColor = if (isDark) Color(0xFF503F75) else Color(0xFF9C7283)
                val roadTrimColor = if (isDark) Color(0xFFC4B5FD).copy(alpha = 0.45f) else Color(0xFFF8D8E4).copy(alpha = 0.85f)
                val dashColor = ExcavatorSoilGold.copy(alpha = if (isDark) 0.62f else 0.72f)
                val pebbleColor = if (isDark) Color(0xFF423462) else Color(0xFF8C6B79)
                val petalColor = (if (isDark) Color(0xFFF4A8C7) else Color(0xFFD46A92)).copy(alpha = 0.74f)
                val groundShadowColor = Color.Black.copy(alpha = if (isDark) 0.52f else 0.30f)
                val cabColorDark = Color(0xFF261C3B)
                val smokestackColor = if (isDark) Color(0xFF94A3B8) else Color(0xFF64748B)
                val tireOuterColor = Color(0xFF140F24)
                val tireSidewallColor = Color(0xFF3A2F54)
                val tireSidewallStroke = Stroke(width = 1.6f * d)
                val hubSpokeStroke = 1.8f * d

                val farPeriod = w * 0.65f
                val nearPeriod = w * 0.50f
                val farPeakH = h * 0.36f
                val nearPeakH = h * 0.22f
                val farSpeed = 18f * d
                val nearSpeed = 44f * d
                val poleSpacing = 128f * d
                val poleHeight = 29f * d
                val poleSpeed = 92f * d
                val dashStep = 38f * d
                val dashLen = 19f * d
                val dashY = roadY + (h - roadY) * 0.48f
                val dashSpeed = 210f * d
                val pebbleStep = 64f * d
                val pebbleSpeed = 245f * d
                val pebbleYEven = roadY + (h - roadY) * 0.25f
                val pebbleYOdd = roadY + (h - roadY) * 0.78f

                val truckCenterX = w * 0.50f
                val truckBaseY = roadY + 2f * d
                val wheelR = 11.2f * d
                val rearWheelCenter = Offset(-24f * d, -wheelR)
                val frontWheelCenter = Offset(27f * d, -wheelR)
                val truckPivot = Offset(0f, -22f * d)
                val puffBaseAlpha = if (isDark) 0.36f else 0.30f
                val speedLineBaseAlpha = if (isDark) 0.32f else 0.38f

                onDrawBehind {
                    val t = elapsedSecState.floatValue

                    clipRect {
                        // 1. Sakura twilight sky gradient
                        drawRect(brush = skyBrush)

                        // Horizon celestial glow + moon/sun
                        drawCircle(
                            brush = orbHaloBrush,
                            radius = orbRadius,
                            center = orbCenter
                        )
                        drawCircle(
                            color = orbColor,
                            radius = orbSizePx,
                            center = orbCenter
                        )
                        if (isDark) {
                            drawCircle(
                                color = Color(0xFF2B0E24),
                                radius = orbCutoutRadius,
                                center = orbCutoutCenter
                            )
                        }

                        // Twinkling stars (dark) or soft pink drifting clouds (light)
                        if (isDark) {
                            for (s in TRUCK_STARS) {
                                val tw = 0.38f + 0.62f * ((sin(t * 2.4f + s.phase) + 1f) * 0.5f)
                                val sx = ((s.xFrac - t * 0.014f) % 1f + 1f) % 1f * w
                                val sy = s.yFrac * h
                                drawFourPointStar(
                                    path = starPath,
                                    center = Offset(sx, sy),
                                    outerRadius = (s.rDp * d) * (0.9f + 0.3f * tw),
                                    color = SakuraStarBlush.copy(alpha = 0.85f * tw)
                                )
                            }
                        } else {
                            val cw = 64f * d
                            for (c in 0..2) {
                                val cx = ((1.2f + c * 0.42f - t * (0.045f + c * 0.008f)) % 1.45f + 1.45f) % 1.45f * w - cw * 0.4f
                                val cy = h * (0.20f + (c % 2) * 0.14f)
                                drawCircle(skyCloudTint, 12f * d, Offset(cx, cy))
                                drawCircle(skyCloudTint, 16f * d, Offset(cx + 15f * d, cy - 4f * d))
                                drawCircle(skyCloudTint, 11f * d, Offset(cx + 30f * d, cy + 1f * d))
                            }
                        }

                        // 2. Parallax Layer 1 — Distant mountain ridge scrolling backward
                        drawScrollingRidge(
                            path = mountainPath,
                            w = w,
                            baseY = roadY,
                            peakHeight = farPeakH,
                            scrollPx = t * farSpeed,
                            period = farPeriod,
                            color = farRidgeColor
                        )

                        // 3. Parallax Layer 2 — Closer hills + glowing mining lanterns
                        drawScrollingRidge(
                            path = mountainPath,
                            w = w,
                            baseY = roadY,
                            peakHeight = nearPeakH,
                            scrollPx = t * nearSpeed,
                            period = nearPeriod,
                            color = nearRidgeColor
                        )

                        val poleScroll = (t * poleSpeed) % poleSpacing
                        val poleTop = roadY - poleHeight
                        var px = w + poleSpacing - poleScroll
                        while (px > -poleSpacing) {
                            drawLine(
                                color = poleColor,
                                start = Offset(px, roadY),
                                end = Offset(px, poleTop),
                                strokeWidth = 2f * d,
                                cap = StrokeCap.Round
                            )
                            drawLine(
                                color = poleColor,
                                start = Offset(px - 5f * d, poleTop + 1f * d),
                                end = Offset(px + 2f * d, poleTop + 1f * d),
                                strokeWidth = 1.6f * d,
                                cap = StrokeCap.Round
                            )
                            val lx = px - 4f * d
                            val ly = poleTop + 4f * d
                            translate(lx, ly) {
                                drawCircle(
                                    brush = lanternGlowBrush,
                                    radius = lanternRadius,
                                    center = Offset.Zero
                                )
                            }
                            drawCircle(
                                color = ExcavatorYellow,
                                radius = 2.2f * d,
                                center = Offset(lx, ly)
                            )
                            px -= poleSpacing
                        }

                        // 4. Parallax Layer 3 — Scrolling mineral haul road
                        drawRect(
                            brush = roadBrush,
                            topLeft = Offset(0f, roadY),
                            size = Size(w, h - roadY)
                        )
                        drawLine(
                            color = roadTrimColor,
                            start = Offset(0f, roadY),
                            end = Offset(w, roadY),
                            strokeWidth = 1.5f * d
                        )

                        val dashOffset = (t * dashSpeed) % dashStep
                        var dx = w + dashStep - dashOffset
                        while (dx > -dashStep) {
                            drawLine(
                                color = dashColor,
                                start = Offset(dx, dashY),
                                end = Offset(dx - dashLen, dashY),
                                strokeWidth = 2.4f * d,
                                cap = StrokeCap.Round
                            )
                            dx -= dashStep
                        }

                        val pebbleOffset = (t * pebbleSpeed) % pebbleStep
                        var gx = w + pebbleStep - pebbleOffset
                        var pebbleIdx = 0
                        while (gx > -pebbleStep) {
                            val py = if (pebbleIdx % 2 == 0) pebbleYEven else pebbleYOdd
                            drawCircle(
                                color = pebbleColor,
                                radius = (1.4f + (pebbleIdx % 2) * 0.7f) * d,
                                center = Offset(gx, py)
                            )
                            gx -= pebbleStep
                            pebbleIdx++
                        }

                        // Drifting sakura petals
                        for (p in TRUCK_PETALS) {
                            val pxPos = ((p.xOffset - t * p.speed) % 1.1f + 1.1f) % 1.1f * w - w * 0.05f
                            val pyPos = p.yBase * h + sin(t * 3.8f + p.phase) * p.sway * d
                            val ps = p.sizeDp * d
                            rotate(degrees = t * 90f + p.phase * 57f, pivot = Offset(pxPos, pyPos)) {
                                drawOval(
                                    color = petalColor,
                                    topLeft = Offset(pxPos - ps, pyPos - ps * 0.55f),
                                    size = Size(ps * 2f, ps * 1.1f)
                                )
                            }
                        }

                        // 5. Centered rushing Ore Transport Truck + headlight + dust puffs + speed lines
                        val bounceY = (sin(t * 17f) * 1.35f + sin(t * 9.5f) * 0.7f) * d
                        val chassisTiltDeg = sin(t * 17f) * 0.9f

                        // Soft ground shadow directly beneath the centered truck
                        drawOval(
                            color = groundShadowColor,
                            topLeft = Offset(truckCenterX - 52f * d, roadY - 1f * d),
                            size = Size(104f * d, 7f * d)
                        )

                        // Headlight cone slicing forward into dusk/night
                        val lampX = truckCenterX + 46f * d
                        val lampY = truckBaseY - 18f * d + bounceY
                        translate(lampX, lampY) {
                            drawPath(path = headlightPath, brush = headlightBrush)
                        }

                        // Trailing billowing exhaust & pink sparkle dust puffs
                        for (i in 0..4) {
                            val life = (t * 2.1f + i * 0.2f) % 1f
                            val puffX = truckCenterX - 42f * d - life * 56f * d
                            val puffY = truckBaseY - 7f * d - life * 13f * d - sin(life * PI.toFloat()) * 4f * d
                            val puffR = (3.5f + life * 8.5f) * d
                            val puffAlpha = (1f - life) * puffBaseAlpha
                            drawCircle(
                                color = (if (i % 2 == 0) SakuraStarBlush else Color.White).copy(alpha = puffAlpha),
                                radius = puffR,
                                center = Offset(puffX, puffY)
                            )
                        }

                        // Dynamic wind speed lines sweeping past the truck
                        for (i in 0..3) {
                            val u = (t * 2.8f + i * 0.27f) % 1f
                            val lineX = w * (1.05f - u * 1.15f)
                            val lineY = h * (0.38f + i * 0.11f)
                            val len = (14f + (i % 2) * 14f) * d
                            val alpha = sin(u * PI.toFloat()).coerceIn(0f, 1f) * speedLineBaseAlpha
                            drawLine(
                                color = (if (i % 2 == 0) SakuraStarPearl else primary).copy(alpha = alpha),
                                start = Offset(lineX, lineY),
                                end = Offset(lineX + len, lineY),
                                strokeWidth = 1.2f * d,
                                cap = StrokeCap.Round
                            )
                        }

                        // Truck chassis & spinning wheels rendered via cached local transforms
                        translate(truckCenterX, truckBaseY) {
                            rotate(degrees = chassisTiltDeg, pivot = truckPivot) {
                                translate(0f, bounceY) {
                                    // Smokestack pipe & exhaust flare
                                    val stackX = 8.5f * d
                                    drawRoundRect(
                                        color = smokestackColor,
                                        topLeft = Offset(stackX, -46f * d),
                                        size = Size(3.6f * d, 20f * d),
                                        cornerRadius = CornerRadius(1.5f * d)
                                    )
                                    drawCircle(
                                        color = SakuraStarPearl.copy(alpha = 0.72f),
                                        radius = (2.6f + sin(t * 12f) * 0.8f) * d,
                                        center = Offset(stackX - 1.5f * d, -47.5f * d)
                                    )

                                    // Ore mound & crystal nuggets
                                    drawPath(path = oreMoundPath, brush = oreBrush)
                                    drawCachedGem(crystal1Path, SakuraStarRose, crystalEdgeColor, crystalEdgeStroke)
                                    drawCachedGem(crystal2Path, ExcavatorYellow, crystalEdgeColor, crystalEdgeStroke)
                                    drawCachedGem(crystal3Path, Color(0xFF7DD3FC), crystalEdgeColor, crystalEdgeStroke)

                                    val tw1 = 0.4f + 0.6f * ((sin(t * 5.2f) + 1f) * 0.5f)
                                    val tw2 = 0.4f + 0.6f * ((sin(t * 6.4f + 2.1f) + 1f) * 0.5f)
                                    drawFourPointStar(
                                        path = starPath,
                                        center = Offset(crystal2Center.x - 1f * d, crystal2Center.y - 6f * d),
                                        outerRadius = 4.6f * d * tw1,
                                        color = SakuraStarPearl.copy(alpha = tw1)
                                    )
                                    drawFourPointStar(
                                        path = starPath,
                                        center = Offset(crystal1Center.x + 2f * d, crystal1Center.y - 5f * d),
                                        outerRadius = 3.4f * d * tw2,
                                        color = SakuraStarBlush.copy(alpha = tw2)
                                    )

                                    // Heavy dump bed + structural ribs + rim
                                    drawPath(path = dumpBedPath, brush = bedAndCabBrush)
                                    drawLine(
                                        color = ExcavatorBronze,
                                        start = Offset(-42f * d, -32f * d),
                                        end = Offset(5f * d, -31f * d),
                                        strokeWidth = 1.6f * d,
                                        cap = StrokeCap.Round
                                    )
                                    drawLine(
                                        color = primary,
                                        start = Offset(-41f * d, -24f * d),
                                        end = Offset(5f * d, -23.5f * d),
                                        strokeWidth = 2.6f * d,
                                        cap = StrokeCap.Round
                                    )
                                    drawLine(
                                        color = ExcavatorSoilGold,
                                        start = Offset(-47f * d, -40f * d),
                                        end = Offset(8f * d, -38f * d),
                                        strokeWidth = 2.4f * d,
                                        cap = StrokeCap.Round
                                    )

                                    // Cab chassis base & body
                                    drawRoundRect(
                                        color = cabColorDark,
                                        topLeft = Offset(-36f * d, -16f * d),
                                        size = Size(78f * d, 6.5f * d),
                                        cornerRadius = CornerRadius(3f * d)
                                    )
                                    drawPath(path = cabBodyPath, brush = bedAndCabBrush)
                                    drawLine(
                                        color = primary,
                                        start = Offset(12f * d, -21f * d),
                                        end = Offset(45f * d, -21f * d),
                                        strokeWidth = 2.4f * d,
                                        cap = StrokeCap.Round
                                    )

                                    // Panoramic cab window + specular gleam
                                    drawPath(path = cabWindowPath, color = cabColorDark)
                                    drawLine(
                                        color = SakuraStarPearl.copy(alpha = 0.68f),
                                        start = Offset(19f * d, -33.5f * d),
                                        end = Offset(17f * d, -25.5f * d),
                                        strokeWidth = 2.1f * d,
                                        cap = StrokeCap.Round
                                    )

                                    // Roof beacon & lamps
                                    val beaconPulse = 0.45f + 0.55f * ((sin(t * 11f) + 1f) * 0.5f)
                                    val beaconPos = Offset(21f * d, -40.5f * d)
                                    drawCircle(
                                        color = primary.copy(alpha = 0.35f * beaconPulse),
                                        radius = 7.5f * d * beaconPulse,
                                        center = beaconPos
                                    )
                                    drawCircle(color = ExcavatorSoilGold, radius = 2.4f * d, center = beaconPos)
                                    drawCircle(color = ExcavatorSoilGold, radius = 3.1f * d, center = Offset(46f * d, -18f * d))
                                    drawCircle(color = Color(0xFFFB7185), radius = 2.2f * d, center = Offset(-38f * d, -17f * d))
                                }
                            }

                            // Heavy-duty spinning wheels anchored on road contact
                            val wheelAngle = t * 560f
                            drawSpinningTruckWheel(
                                center = rearWheelCenter,
                                radius = wheelR,
                                angleDeg = wheelAngle,
                                accentPink = primary,
                                tireOuterColor = tireOuterColor,
                                tireSidewallColor = tireSidewallColor,
                                sidewallStroke = tireSidewallStroke,
                                spokeStroke = hubSpokeStroke
                            )
                            drawSpinningTruckWheel(
                                center = frontWheelCenter,
                                radius = wheelR,
                                angleDeg = wheelAngle,
                                accentPink = primary,
                                tireOuterColor = tireOuterColor,
                                tireSidewallColor = tireSidewallColor,
                                sidewallStroke = tireSidewallStroke,
                                spokeStroke = hubSpokeStroke
                            )
                        }
                    }
                }
            }
    )
}

private fun DrawScope.drawScrollingRidge(
    path: Path,
    w: Float,
    baseY: Float,
    peakHeight: Float,
    scrollPx: Float,
    period: Float,
    color: Color
) {
    val offset = scrollPx % period
    path.rewind()
    path.moveTo(-10f, baseY + 2f)
    var x = -period - offset
    while (x <= w + period) {
        path.lineTo(x, baseY)
        path.cubicTo(
            x + period * 0.16f, baseY - peakHeight * 0.96f,
            x + period * 0.30f, baseY - peakHeight * 0.42f,
            x + period * 0.48f, baseY - peakHeight * 0.68f
        )
        path.cubicTo(
            x + period * 0.66f, baseY - peakHeight * 0.95f,
            x + period * 0.84f, baseY - peakHeight * 0.18f,
            x + period, baseY
        )
        x += period
    }
    path.lineTo(w + 10f, baseY + 2f)
    path.close()
    drawPath(path = path, color = color)
}

private fun DrawScope.drawCachedGem(
    path: Path,
    fillColor: Color,
    edgeColor: Color,
    edgeStroke: Stroke
) {
    drawPath(path = path, color = fillColor)
    drawPath(path = path, color = edgeColor, style = edgeStroke)
}

private fun DrawScope.drawSpinningTruckWheel(
    center: Offset,
    radius: Float,
    angleDeg: Float,
    accentPink: Color,
    tireOuterColor: Color,
    tireSidewallColor: Color,
    sidewallStroke: Stroke,
    spokeStroke: Float
) {
    drawCircle(color = tireOuterColor, radius = radius, center = center)
    drawCircle(
        color = tireSidewallColor,
        radius = radius * 0.84f,
        center = center,
        style = sidewallStroke
    )
    drawCircle(color = ExcavatorAmber, radius = radius * 0.52f, center = center)
    val spokeReach = radius * 0.44f
    rotate(degrees = angleDeg, pivot = center) {
        for (i in 0 until 3) {
            val dx = WHEEL_SPOKE_COS[i] * spokeReach
            val dy = WHEEL_SPOKE_SIN[i] * spokeReach
            drawLine(
                color = Color(0xFF331426),
                start = Offset(center.x - dx, center.y - dy),
                end = Offset(center.x + dx, center.y + dy),
                strokeWidth = spokeStroke,
                cap = StrokeCap.Round
            )
        }
    }
    drawCircle(color = accentPink, radius = radius * 0.18f, center = center)
}
