package com.example.ui.components

import android.os.SystemClock
import androidx.compose.foundation.Canvas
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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

/**
 * Exquisite looping empty-state diorama for the Female Miner edition ("尚未挖掘").
 * A centered bright-yellow/amber ore dump truck laden with shimmering crystals rushes rightward
 * while a multi-layer sakura-pink mining landscape scrolls smoothly backward (right-to-left).
 *
 * Advances strictly while lifecycle is RESUMED and reads clock inside draw phase for zero
 * per-frame recompositions.
 */
@Composable
fun OreTruckEmptyStateCard(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier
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
                    .height(144.dp)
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
 */
@Composable
fun OreTruckJourneyIllustration(
    modifier: Modifier = Modifier
) {
    val extended = LocalFlightLogColors.current
    val isDark = extended.isDark
    val primary = MaterialTheme.colorScheme.primary
    val lifecycleOwner = LocalLifecycleOwner.current
    var elapsedSec by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            var lastNanos = SystemClock.elapsedRealtimeNanos()
            while (true) {
                withFrameNanos { nowNanos ->
                    val dt = ((nowNanos - lastNanos) * 1e-9).toFloat().coerceIn(0f, 0.05f)
                    elapsedSec += dt
                    lastNanos = nowNanos
                }
            }
        }
    }

    val sceneCd = stringResource(R.string.ore_truck_animation_cd)
    val reusablePath = remember { Path() }
    val mountainPath = remember { Path() }

    Canvas(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .semantics { contentDescription = sceneCd }
    ) {
        val w = size.width
        val h = size.height
        if (w <= 8f || h <= 8f) return@Canvas
        val t = elapsedSec
        val roadY = h * 0.78f

        clipRect {
                    // 1. Sakura twilight sky gradient
                    val skyBrush = if (isDark) {
                        Brush.verticalGradient(
                            0.00f to Color(0xFF1A0716),
                            0.48f to Color(0xFF33102B),
                            0.80f to Color(0xFF561D42),
                            1.00f to Color(0xFF702854)
                        )
                    } else {
                        Brush.verticalGradient(
                            0.00f to Color(0xFFFFF5FA),
                            0.52f to Color(0xFFFCE7F3),
                            1.00f to Color(0xFFF9CBE1)
                        )
                    }
                    drawRect(brush = skyBrush)

                    // Horizon celestial glow + moon/sun
                    val orbCenter = Offset(w * 0.78f, h * 0.28f)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                (if (isDark) SakuraStarPearl else Color.White).copy(alpha = if (isDark) 0.34f else 0.70f),
                                (if (isDark) SakuraStarRose else Color(0xFFFBCFE8)).copy(alpha = if (isDark) 0.20f else 0.36f),
                                Color.Transparent
                            ),
                            center = orbCenter,
                            radius = h * 0.46f
                        ),
                        radius = h * 0.46f,
                        center = orbCenter
                    )
                    drawCircle(
                        color = if (isDark) SakuraStarPearl else Color.White.copy(alpha = 0.92f),
                        radius = 12.dp.toPx(),
                        center = orbCenter
                    )
                    if (isDark) {
                        // Delicate crescent cutout
                        drawCircle(
                            color = Color(0xFF2B0E24),
                            radius = 10.dp.toPx(),
                            center = Offset(orbCenter.x + 4.5.dp.toPx(), orbCenter.y - 2.5.dp.toPx())
                        )
                    }

                    // Twinkling stars (dark) or soft pink drifting clouds (light)
                    if (isDark) {
                        for (s in TRUCK_STARS) {
                            val tw = 0.38f + 0.62f * ((sin(t * 2.4f + s.phase) + 1f) * 0.5f)
                            val sx = ((s.xFrac - t * 0.014f) % 1f + 1f) % 1f * w
                            val sy = s.yFrac * h
                            drawFourPointStar(
                                path = reusablePath,
                                center = Offset(sx, sy),
                                outerRadius = s.rDp.dp.toPx() * (0.9f + 0.3f * tw),
                                color = SakuraStarBlush.copy(alpha = 0.85f * tw)
                            )
                        }
                    } else {
                        for (c in 0..2) {
                            val cw = 64.dp.toPx()
                            val cx = ((1.2f + c * 0.42f - t * (0.045f + c * 0.008f)) % 1.45f + 1.45f) % 1.45f * w - cw * 0.4f
                            val cy = h * (0.20f + (c % 2) * 0.14f)
                            val cloudTint = Color.White.copy(alpha = 0.72f)
                            drawCircle(cloudTint, 12.dp.toPx(), Offset(cx, cy))
                            drawCircle(cloudTint, 16.dp.toPx(), Offset(cx + 15.dp.toPx(), cy - 4.dp.toPx()))
                            drawCircle(cloudTint, 11.dp.toPx(), Offset(cx + 30.dp.toPx(), cy + 1.dp.toPx()))
                        }
                    }

                    // 2. Parallax Layer 1 — Distant mountain ridge scrolling backward
                    drawScrollingRidge(
                        path = mountainPath,
                        w = w,
                        baseY = roadY,
                        peakHeight = h * 0.36f,
                        scrollPx = t * 18.dp.toPx(),
                        period = w * 0.65f,
                        color = if (isDark) Color(0xFF2B0F26) else Color(0xFFF3BDD8)
                    )

                    // 3. Parallax Layer 2 — Closer hills + mining headframe towers & glowing lanterns
                    drawScrollingRidge(
                        path = mountainPath,
                        w = w,
                        baseY = roadY,
                        peakHeight = h * 0.22f,
                        scrollPx = t * 44.dp.toPx(),
                        period = w * 0.50f,
                        color = if (isDark) Color(0xFF3E1635) else Color(0xFFE89DC2)
                    )

                    // Distant mining lanterns / signpost poles zooming backward
                    val poleSpacing = 128.dp.toPx()
                    val poleScroll = (t * 92.dp.toPx()) % poleSpacing
                    var px = w + poleSpacing - poleScroll
                    while (px > -poleSpacing) {
                        val poleTop = roadY - 29.dp.toPx()
                        // Subtle signpost / mine lamp pole
                        drawLine(
                            color = if (isDark) Color(0xFF6B3258) else Color(0xFFAD4778),
                            start = Offset(px, roadY),
                            end = Offset(px, poleTop),
                            strokeWidth = 2.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                        drawLine(
                            color = if (isDark) Color(0xFF6B3258) else Color(0xFFAD4778),
                            start = Offset(px - 5.dp.toPx(), poleTop + 1.dp.toPx()),
                            end = Offset(px + 2.dp.toPx(), poleTop + 1.dp.toPx()),
                            strokeWidth = 1.6.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                        // Warm lantern halo
                        val lanternPos = Offset(px - 4.dp.toPx(), poleTop + 4.dp.toPx())
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    ExcavatorSoilGold.copy(alpha = if (isDark) 0.55f else 0.42f),
                                    primary.copy(alpha = if (isDark) 0.16f else 0.08f),
                                    Color.Transparent
                                ),
                                center = lanternPos,
                                radius = 14.dp.toPx()
                            ),
                            radius = 14.dp.toPx(),
                            center = lanternPos
                        )
                        drawCircle(
                            color = ExcavatorYellow,
                            radius = 2.2.dp.toPx(),
                            center = lanternPos
                        )
                        px -= poleSpacing
                    }

                    // 4. Parallax Layer 3 — Scrolling mineral haul road
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = if (isDark) {
                                listOf(Color(0xFF281223), Color(0xFF150812))
                            } else {
                                listOf(Color(0xFF7D3B5E), Color(0xFF56233E))
                            },
                            startY = roadY,
                            endY = h
                        ),
                        topLeft = Offset(0f, roadY),
                        size = Size(w, h - roadY)
                    )
                    // Glowing sakura-pink road edge trim
                    drawLine(
                        color = if (isDark) SakuraStarRose.copy(alpha = 0.55f) else Color(0xFFFBCFE8).copy(alpha = 0.85f),
                        start = Offset(0f, roadY),
                        end = Offset(w, roadY),
                        strokeWidth = 1.5.dp.toPx()
                    )

                    // Fast dashed lane markers moving right -> left
                    val dashStep = 38.dp.toPx()
                    val dashLen = 19.dp.toPx()
                    val dashY = roadY + (h - roadY) * 0.48f
                    val dashOffset = (t * 210.dp.toPx()) % dashStep
                    var dx = w + dashStep - dashOffset
                    while (dx > -dashStep) {
                        drawLine(
                            color = ExcavatorSoilGold.copy(alpha = if (isDark) 0.62f else 0.72f),
                            start = Offset(dx, dashY),
                            end = Offset(dx - dashLen, dashY),
                            strokeWidth = 2.4.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                        dx -= dashStep
                    }

                    // Foreground tiny pebbles whizzing by
                    val pebbleStep = 64.dp.toPx()
                    val pebbleOffset = (t * 245.dp.toPx()) % pebbleStep
                    var gx = w + pebbleStep - pebbleOffset
                    var pebbleIdx = 0
                    while (gx > -pebbleStep) {
                        val py = roadY + (h - roadY) * (if (pebbleIdx % 2 == 0) 0.25f else 0.78f)
                        drawCircle(
                            color = if (isDark) Color(0xFF5E2B4A) else Color(0xFF9F537B),
                            radius = (1.4f + (pebbleIdx % 2) * 0.7f).dp.toPx(),
                            center = Offset(gx, py)
                        )
                        gx -= pebbleStep
                        pebbleIdx++
                    }

                    // Drifting sakura petals blowing backward past the truck
                    for (p in TRUCK_PETALS) {
                        val pxPos = ((p.xOffset - t * p.speed) % 1.1f + 1.1f) % 1.1f * w - w * 0.05f
                        val pyPos = p.yBase * h + sin(t * 3.8f + p.phase) * p.sway.dp.toPx()
                        rotate(degrees = t * 90f + p.phase * 57f, pivot = Offset(pxPos, pyPos)) {
                            drawOval(
                                color = (if (isDark) SakuraStarBlush else Color(0xFFEC4899)).copy(alpha = 0.78f),
                                topLeft = Offset(pxPos - p.sizeDp.dp.toPx(), pyPos - p.sizeDp.dp.toPx() * 0.55f),
                                size = Size(p.sizeDp.dp.toPx() * 2f, p.sizeDp.dp.toPx() * 1.1f)
                            )
                        }
                    }

                    // 5. Centered rushing Ore Transport Truck + headlight + dust puffs + speed lines
                    val truckCenterX = w * 0.50f
                    val bounceY = sin(t * 17f) * 1.35.dp.toPx() + sin(t * 9.5f) * 0.7.dp.toPx()
                    val truckBaseY = roadY + 2.dp.toPx()

                    // Soft ground shadow directly beneath the centered truck
                    drawOval(
                        color = Color.Black.copy(alpha = if (isDark) 0.52f else 0.30f),
                        topLeft = Offset(truckCenterX - 52.dp.toPx(), roadY - 1.dp.toPx()),
                        size = Size(104.dp.toPx(), 7.dp.toPx())
                    )

                    // Headlight cone slicing forward into the night/dusk
                    val lampTip = Offset(truckCenterX + 46.dp.toPx(), truckBaseY - 18.dp.toPx() + bounceY)
                    reusablePath.rewind()
                    reusablePath.moveTo(lampTip.x, lampTip.y - 3.dp.toPx())
                    reusablePath.lineTo(lampTip.x + 115.dp.toPx(), roadY - 26.dp.toPx())
                    reusablePath.lineTo(lampTip.x + 115.dp.toPx(), roadY + 12.dp.toPx())
                    reusablePath.lineTo(lampTip.x, lampTip.y + 4.dp.toPx())
                    reusablePath.close()
                    drawPath(
                        path = reusablePath,
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                ExcavatorSoilGold.copy(alpha = if (isDark) 0.42f else 0.24f),
                                SakuraStarBlush.copy(alpha = if (isDark) 0.14f else 0.08f),
                                Color.Transparent
                            ),
                            startX = lampTip.x,
                            endX = lampTip.x + 115.dp.toPx()
                        )
                    )

                    // Trailing billowing exhaust & pink sparkle dust puffs behind the wheels
                    for (i in 0..4) {
                        val life = (t * 2.1f + i * 0.2f) % 1f
                        val puffX = truckCenterX - 42.dp.toPx() - life * 56.dp.toPx()
                        val puffY = truckBaseY - 7.dp.toPx() - life * 13.dp.toPx() - sin(life * PI.toFloat()) * 4.dp.toPx()
                        val puffR = (3.5f + life * 8.5f).dp.toPx()
                        val puffAlpha = (1f - life) * (if (isDark) 0.36f else 0.30f)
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
                        val len = (14f + (i % 2) * 14f).dp.toPx()
                        val alpha = sin(u * PI.toFloat()).coerceIn(0f, 1f) * (if (isDark) 0.32f else 0.38f)
                        drawLine(
                            color = (if (i % 2 == 0) SakuraStarPearl else primary).copy(alpha = alpha),
                            start = Offset(lineX, lineY),
                            end = Offset(lineX + len, lineY),
                            strokeWidth = 1.2.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                    }

                    // Draw the articulated bright-yellow/amber Ore Dump Truck!
                    drawOreDumpTruck(
                        centerX = truckCenterX,
                        groundY = truckBaseY,
                        bounceY = bounceY,
                        wheelAngleDeg = t * 560f,
                        sparklePhase = t,
                        isDark = isDark,
                        accentPink = primary,
                        path = reusablePath
                    )
        }
    }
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

private fun DrawScope.drawOreDumpTruck(
    centerX: Float,
    groundY: Float,
    bounceY: Float,
    wheelAngleDeg: Float,
    sparklePhase: Float,
    isDark: Boolean,
    accentPink: Color,
    path: Path
) {
    val d = density
    val cabColorDark = Color(0xFF331426)
    val wheelR = 11.2f * d
    val rearWheelX = centerX - 24f * d
    val frontWheelX = centerX + 27f * d
    val wheelY = groundY - wheelR

    // Subtle chassis pitch vibration for energetic forward rush
    rotate(degrees = sin(sparklePhase * 17f) * 0.9f, pivot = Offset(centerX, groundY - 22f * d)) {
        val bodyY = bounceY

        // Smokestack pipe behind cab
        val stackX = centerX + 8.5f * d
        drawRoundRect(
            color = if (isDark) Color(0xFF94A3B8) else Color(0xFF64748B),
            topLeft = Offset(stackX, groundY - 46f * d + bodyY),
            size = Size(3.6f * d, 20f * d),
            cornerRadius = CornerRadius(1.5f * d)
        )
        // Little exhaust cap flare
        drawCircle(
            color = SakuraStarPearl.copy(alpha = 0.72f),
            radius = (2.6f + sin(sparklePhase * 12f) * 0.8f) * d,
            center = Offset(stackX - 1.5f * d, groundY - 47.5f * d + bodyY)
        )

        // Heaped shimmering ore & crystal mound inside the dump bed
        val bedBottomY = groundY - 38f * d + bodyY
        path.rewind()
        path.moveTo(centerX - 42f * d, bedBottomY)
        path.lineTo(centerX - 31f * d, bedBottomY - 12f * d)
        path.lineTo(centerX - 18f * d, bedBottomY - 16f * d)
        path.lineTo(centerX - 6f * d, bedBottomY - 10f * d)
        path.lineTo(centerX + 5f * d, bedBottomY)
        path.close()
        drawPath(
            path = path,
            brush = Brush.verticalGradient(
                colors = listOf(Color(0xFF5D2646), Color(0xFF341428)),
                startY = bedBottomY - 16f * d,
                endY = bedBottomY
            )
        )

        // Glittering pink quartz & golden amber crystal nuggets poking out of the ore mound!
        val crystal1 = Offset(centerX - 28f * d, bedBottomY - 9f * d)
        val crystal2 = Offset(centerX - 17f * d, bedBottomY - 13.5f * d)
        val crystal3 = Offset(centerX - 8f * d, bedBottomY - 7.5f * d)
        drawDiamondOre(path, crystal1, 5.2f * d, 7.2f * d, SakuraStarRose)
        drawDiamondOre(path, crystal2, 5.8f * d, 8.2f * d, ExcavatorYellow)
        drawDiamondOre(path, crystal3, 4.6f * d, 6.2f * d, Color(0xFF7DD3FC))

        // Twinkling sparkle stars atop the ore load
        val tw1 = 0.4f + 0.6f * ((sin(sparklePhase * 5.2f) + 1f) * 0.5f)
        val tw2 = 0.4f + 0.6f * ((sin(sparklePhase * 6.4f + 2.1f) + 1f) * 0.5f)
        drawFourPointStar(
            path = path,
            center = Offset(crystal2.x - 1f * d, crystal2.y - 6f * d),
            outerRadius = 4.6f * d * tw1,
            color = SakuraStarPearl.copy(alpha = tw1)
        )
        drawFourPointStar(
            path = path,
            center = Offset(crystal1.x + 2f * d, crystal1.y - 5f * d),
            outerRadius = 3.4f * d * tw2,
            color = SakuraStarBlush.copy(alpha = tw2)
        )

        // Slanted heavy dump bed (bright yellow/amber engineering body)
        path.rewind()
        path.moveTo(centerX - 46f * d, groundY - 40f * d + bodyY)
        path.lineTo(centerX + 7f * d, groundY - 38f * d + bodyY)
        path.lineTo(centerX + 7f * d, groundY - 15f * d + bodyY)
        path.lineTo(centerX - 38f * d, groundY - 15f * d + bodyY)
        path.lineTo(centerX - 46f * d, groundY - 24f * d + bodyY)
        path.close()
        drawPath(
            path = path,
            brush = Brush.verticalGradient(
                colors = listOf(ExcavatorYellow, ExcavatorAmber),
                startY = groundY - 40f * d + bodyY,
                endY = groundY - 15f * d + bodyY
            )
        )
        // Bed horizontal structural ribs & pink trim stripe
        drawLine(
            color = ExcavatorBronze,
            start = Offset(centerX - 42f * d, groundY - 32f * d + bodyY),
            end = Offset(centerX + 5f * d, groundY - 31f * d + bodyY),
            strokeWidth = 1.6f * d,
            cap = StrokeCap.Round
        )
        drawLine(
            color = accentPink,
            start = Offset(centerX - 41f * d, groundY - 24f * d + bodyY),
            end = Offset(centerX + 5f * d, groundY - 23.5f * d + bodyY),
            strokeWidth = 2.6f * d,
            cap = StrokeCap.Round
        )
        // Dump bed rim lip
        drawLine(
            color = ExcavatorSoilGold,
            start = Offset(centerX - 47f * d, groundY - 40f * d + bodyY),
            end = Offset(centerX + 8f * d, groundY - 38f * d + bodyY),
            strokeWidth = 2.4f * d,
            cap = StrokeCap.Round
        )

        // Cab chassis base
        drawRoundRect(
            color = cabColorDark,
            topLeft = Offset(centerX - 36f * d, groundY - 16f * d + bodyY),
            size = Size(78f * d, 6.5f * d),
            cornerRadius = CornerRadius(3f * d)
        )

        // Sleek driver cab + visor overhang
        path.rewind()
        path.moveTo(centerX + 11f * d, groundY - 15f * d + bodyY)
        path.lineTo(centerX + 11f * d, groundY - 38f * d + bodyY)
        path.lineTo(centerX + 29f * d, groundY - 38f * d + bodyY)
        path.lineTo(centerX + 37f * d, groundY - 27f * d + bodyY)
        path.lineTo(centerX + 46f * d, groundY - 25f * d + bodyY)
        path.lineTo(centerX + 46f * d, groundY - 15f * d + bodyY)
        path.close()
        drawPath(
            path = path,
            brush = Brush.verticalGradient(
                colors = listOf(ExcavatorYellow, ExcavatorAmber),
                startY = groundY - 38f * d + bodyY,
                endY = groundY - 15f * d + bodyY
            )
        )
        // Pink cab racing stripe
        drawLine(
            color = accentPink,
            start = Offset(centerX + 12f * d, groundY - 21f * d + bodyY),
            end = Offset(centerX + 45f * d, groundY - 21f * d + bodyY),
            strokeWidth = 2.4f * d,
            cap = StrokeCap.Round
        )

        // Panoramic cab window
        path.rewind()
        path.moveTo(centerX + 15f * d, groundY - 24f * d + bodyY)
        path.lineTo(centerX + 15f * d, groundY - 35f * d + bodyY)
        path.lineTo(centerX + 27.5f * d, groundY - 35f * d + bodyY)
        path.lineTo(centerX + 33.5f * d, groundY - 24f * d + bodyY)
        path.close()
        drawPath(path = path, color = cabColorDark)
        // Window specular gleam
        drawLine(
            color = SakuraStarPearl.copy(alpha = 0.68f),
            start = Offset(centerX + 19f * d, groundY - 33.5f * d + bodyY),
            end = Offset(centerX + 17f * d, groundY - 25.5f * d + bodyY),
            strokeWidth = 2.1f * d,
            cap = StrokeCap.Round
        )

        // Roof safety beacon blinking softly
        val beaconPulse = 0.45f + 0.55f * ((sin(sparklePhase * 11f) + 1f) * 0.5f)
        val beaconPos = Offset(centerX + 21f * d, groundY - 40.5f * d + bodyY)
        drawCircle(
            color = accentPink.copy(alpha = 0.35f * beaconPulse),
            radius = 7.5f * d * beaconPulse,
            center = beaconPos
        )
        drawCircle(color = ExcavatorSoilGold, radius = 2.4f * d, center = beaconPos)

        // Glowing front headlight & rear ruby taillight
        drawCircle(
            color = ExcavatorSoilGold,
            radius = 3.1f * d,
            center = Offset(centerX + 46f * d, groundY - 18f * d + bodyY)
        )
        drawCircle(
            color = Color(0xFFFB7185),
            radius = 2.2f * d,
            center = Offset(centerX - 38f * d, groundY - 17f * d + bodyY)
        )
    }

    // Dual heavy-duty spinning tires with golden hubcaps & spokes
    drawSpinningTruckWheel(Offset(rearWheelX, wheelY), wheelR, wheelAngleDeg, accentPink)
    drawSpinningTruckWheel(Offset(frontWheelX, wheelY), wheelR, wheelAngleDeg, accentPink)
}

private fun DrawScope.drawDiamondOre(
    path: Path,
    center: Offset,
    halfW: Float,
    halfH: Float,
    color: Color
) {
    path.rewind()
    path.moveTo(center.x, center.y - halfH)
    path.lineTo(center.x + halfW, center.y)
    path.lineTo(center.x, center.y + halfH * 0.7f)
    path.lineTo(center.x - halfW, center.y)
    path.close()
    drawPath(path = path, color = color)
    drawPath(
        path = path,
        color = Color.White.copy(alpha = 0.55f),
        style = Stroke(width = 0.8f * density, join = StrokeJoin.Round)
    )
}

private fun DrawScope.drawSpinningTruckWheel(
    center: Offset,
    radius: Float,
    angleDeg: Float,
    accentPink: Color
) {
    // Rubber tire
    drawCircle(color = Color(0xFF1F0C18), radius = radius, center = center)
    drawCircle(
        color = Color(0xFF4A253B),
        radius = radius * 0.84f,
        center = center,
        style = Stroke(width = 1.6f * density)
    )
    // Inner yellow rim
    drawCircle(color = ExcavatorAmber, radius = radius * 0.52f, center = center)
    rotate(degrees = angleDeg, pivot = center) {
        for (i in 0 until 3) {
            val a = i * (PI / 3.0)
            val dx = (cos(a) * radius * 0.44f).toFloat()
            val dy = (sin(a) * radius * 0.44f).toFloat()
            drawLine(
                color = Color(0xFF331426),
                start = Offset(center.x - dx, center.y - dy),
                end = Offset(center.x + dx, center.y + dy),
                strokeWidth = 1.8f * density,
                cap = StrokeCap.Round
            )
        }
    }
    // Pink hub bolt
    drawCircle(color = accentPink, radius = radius * 0.18f, center = center)
}
