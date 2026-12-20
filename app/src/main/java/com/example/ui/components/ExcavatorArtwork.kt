package com.example.ui.components

import androidx.compose.runtime.Immutable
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
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.ExcavatorAmber
import com.example.ui.theme.ExcavatorBronze
import com.example.ui.theme.ExcavatorCabDark
import com.example.ui.theme.ExcavatorCabGlass
import com.example.ui.theme.ExcavatorSoilGold
import com.example.ui.theme.ExcavatorYellow
import com.example.ui.theme.GeyserPrismPink
import com.example.ui.theme.GeyserWaterAqua
import com.example.ui.theme.GeyserWaterCore
import com.example.ui.theme.GeyserWaterLight
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

private const val DIG_PARTICLE_COUNT = 28

private val SteelBarrelDark = Color(0xFF1F2937)
private val SteelBarrelHighlight = Color(0xFF475569)
private val ChromeRodLight = Color(0xFFF8FAFC)
private val ChromeRodShadow = Color(0xFF94A3B8)
private val OreEarthDark = Color(0xFF4A2533)
private val OreEarthMid = Color(0xFF703B4A)
private val SoilDustWarm = Color(0xFFFDE68A)
private val HydraulicHoseColor = Color(0xFF111827)

/**
 * Sampled mechanical pose for a realistic 4-phase hydraulic excavator dig cycle:
 * Reach & Plunge -> Bite & Curl -> Heavy Hoist & Triumph -> Release & Settle.
 */
@Immutable
data class ExcavatorDigPose(
    val boomAngleDeg: Float,
    val stickAngleDeg: Float,
    val bucketAngleDeg: Float,
    val chassisPitchDeg: Float,
    val cabLiftU: Float,
    val scoopFill: Float,
    val treadPhase: Float,
    val groundBump: Float
)

private fun smoothstep(edge: Float): Float {
    val c = edge.coerceIn(0f, 1f)
    return c * c * (3f - 2f * c)
}

private fun easeOutCubic(edge: Float): Float {
    val c = edge.coerceIn(0f, 1f)
    return 1f - (1f - c).pow(3)
}

private fun lerpFloat(a: Float, b: Float, t: Float): Float = a + (b - a) * t

/**
 * Samples a fluid, weighted hydraulic digging motion over normalized progress [t] in `0f..1f`.
 * Idle poised stance is `(-38f, 66f, 54f)`.
 */
fun sampleExcavatorDigPose(t: Float): ExcavatorDigPose {
    val p = t.coerceIn(0f, 1f)
    return when {
        // Phase 1: Reach forward & plunge teeth down into the mineral seam
        p < 0.22f -> {
            val u = smoothstep(p / 0.22f)
            ExcavatorDigPose(
                boomAngleDeg = lerpFloat(-38f, -12f, u),
                stickAngleDeg = lerpFloat(66f, 34f, u),
                bucketAngleDeg = lerpFloat(54f, 22f, u),
                chassisPitchDeg = lerpFloat(0f, 3.4f, u),
                cabLiftU = lerpFloat(0f, 0.5f, u),
                scoopFill = 0f,
                treadPhase = u * 0.4f,
                groundBump = u
            )
        }
        // Phase 2: Bite hard into ground & curl bucket full of ore/crystals
        p < 0.46f -> {
            val u = smoothstep((p - 0.22f) / 0.24f)
            val resistance = sin(u * PI).toFloat() * 1.1f
            ExcavatorDigPose(
                boomAngleDeg = lerpFloat(-12f, -20f, u) - resistance * 1.6f,
                stickAngleDeg = lerpFloat(34f, 94f, u),
                bucketAngleDeg = lerpFloat(22f, 122f, u),
                chassisPitchDeg = lerpFloat(3.4f, -1.6f, u) + resistance * 0.8f,
                cabLiftU = lerpFloat(0.5f, -0.7f, u),
                scoopFill = smoothstep((u - 0.12f) / 0.72f),
                treadPhase = 0.4f + u * 0.6f,
                groundBump = 1f - u * 0.25f
            )
        }
        // Phase 3: Heavy hoist lifting the brimming crystal-filled bucket high
        p < 0.72f -> {
            val u = easeOutCubic((p - 0.46f) / 0.26f)
            ExcavatorDigPose(
                boomAngleDeg = lerpFloat(-20f, -54f, u),
                stickAngleDeg = lerpFloat(94f, 70f, u),
                bucketAngleDeg = lerpFloat(122f, 104f, u),
                chassisPitchDeg = lerpFloat(-1.6f, -2.8f, u),
                cabLiftU = lerpFloat(-0.7f, -1.1f, u),
                scoopFill = 1f,
                treadPhase = 1.0f + u * 0.4f,
                groundBump = lerpFloat(0.75f, 0.2f, u)
            )
        }
        // Phase 4: Triumph flick/release loot & settle smoothly back to idle
        else -> {
            val u = smoothstep((p - 0.72f) / 0.28f)
            val settleBounce = sin(u * PI).toFloat() * (1f - u) * 1.8f
            ExcavatorDigPose(
                boomAngleDeg = lerpFloat(-54f, -38f, u) + settleBounce,
                stickAngleDeg = lerpFloat(70f, 66f, u),
                bucketAngleDeg = lerpFloat(104f, 54f, u),
                chassisPitchDeg = lerpFloat(-2.8f, 0f, u),
                cabLiftU = lerpFloat(-1.1f, 0f, u),
                scoopFill = (1f - smoothstep(u / 0.55f)).coerceIn(0f, 1f),
                treadPhase = 1.4f + u * 0.6f,
                groundBump = lerpFloat(0.2f, 0f, u)
            )
        }
    }
}

private data class DigParticleSeed(
    val angleRad: Float,
    val speedDp: Float,
    val gravityDp: Float,
    val sizeDp: Float,
    val spawnDelay: Float,
    val lifeSpan: Float,
    val spinDeg: Float,
    val kind: Int // 0 = pink quartz diamond, 1 = gold amber nugget, 2 = earth/rock clod, 3 = dust puff, 4 = crystal dewdrop
)

private val DIG_PARTICLE_SEEDS: List<DigParticleSeed> = run {
    val rng = Random(880520)
    List(DIG_PARTICLE_COUNT) { idx ->
        val kind = when {
            idx % 5 == 0 -> 0
            idx % 5 == 1 -> 1
            idx % 5 == 2 -> 2
            idx % 5 == 3 -> 3
            else -> 4
        }
        val spread = (-1.15f + (idx.toFloat() / (DIG_PARTICLE_COUNT - 1)) * 2.30f)
        val jitter = (rng.nextFloat() - 0.5f) * 0.22f
        val isEarlyClod = kind == 2 || kind == 3
        DigParticleSeed(
            angleRad = -PI.toFloat() / 2f + spread * 0.78f + jitter,
            speedDp = when (kind) {
                3 -> 42f + rng.nextFloat() * 44f
                2 -> 64f + rng.nextFloat() * 68f
                else -> 82f + rng.nextFloat() * 92f
            },
            gravityDp = when (kind) {
                3 -> 28f + rng.nextFloat() * 34f
                2 -> 185f + rng.nextFloat() * 65f
                else -> 126f + rng.nextFloat() * 72f
            },
            sizeDp = when (kind) {
                3 -> 5.0f + rng.nextFloat() * 4.5f
                2 -> 2.8f + rng.nextFloat() * 2.8f
                else -> 3.6f + rng.nextFloat() * 4.2f
            },
            spawnDelay = if (isEarlyClod) 0.16f + rng.nextFloat() * 0.16f else 0.34f + rng.nextFloat() * 0.22f,
            lifeSpan = 0.44f + rng.nextFloat() * 0.26f,
            spinDeg = (if (idx % 2 == 0) 1f else -1f) * (120f + rng.nextFloat() * 240f),
            kind = kind
        )
    }
}

private fun rotatePoint(p: Offset, angleRad: Float): Offset {
    val c = cos(angleRad)
    val s = sin(angleRad)
    return Offset(p.x * c - p.y * s, p.x * s + p.y * c)
}

/**
 * Draws a real telescoping hydraulic cylinder locked strictly between [anchor] (barrel pin)
 * and [target] (rod pin), with a dark steel barrel, chrome piston rod, and pin caps.
 */
private fun DrawScope.drawHydraulicCylinder(
    anchor: Offset,
    target: Offset,
    barrelLength: Float,
    barrelWidth: Float,
    rodWidth: Float,
    pinRadius: Float
) {
    val dx = target.x - anchor.x
    val dy = target.y - anchor.y
    val dist = hypot(dx, dy).coerceAtLeast(0.001f)
    val ux = dx / dist
    val uy = dy / dist
    val actualBarrel = barrelLength.coerceAtMost(dist * 0.88f)
    val barrelEnd = Offset(anchor.x + ux * actualBarrel, anchor.y + uy * actualBarrel)

    // Gleaming chrome piston rod (drawn full pin-to-pin underneath barrel sleeve)
    drawLine(
        color = ChromeRodShadow,
        start = anchor,
        end = target,
        strokeWidth = rodWidth.coerceAtLeast(0.9f),
        cap = StrokeCap.Round
    )
    drawLine(
        color = ChromeRodLight,
        start = Offset(anchor.x - uy * (rodWidth * 0.22f), anchor.y + ux * (rodWidth * 0.22f)),
        end = Offset(target.x - uy * (rodWidth * 0.22f), target.y + ux * (rodWidth * 0.22f)),
        strokeWidth = (rodWidth * 0.42f).coerceAtLeast(0.6f),
        cap = StrokeCap.Round
    )
    // Dark steel hydraulic barrel housing
    drawLine(
        color = SteelBarrelDark,
        start = anchor,
        end = barrelEnd,
        strokeWidth = barrelWidth.coerceAtLeast(1.8f),
        cap = StrokeCap.Butt
    )
    // Metallic barrel specular stripe
    drawLine(
        color = SteelBarrelHighlight,
        start = Offset(anchor.x - uy * (barrelWidth * 0.24f), anchor.y + ux * (barrelWidth * 0.24f)),
        end = Offset(barrelEnd.x - uy * (barrelWidth * 0.24f), barrelEnd.y + ux * (barrelWidth * 0.24f)),
        strokeWidth = (barrelWidth * 0.24f).coerceAtLeast(0.6f),
        cap = StrokeCap.Butt
    )
    // Collar seal ring at barrel mouth
    drawCircle(
        color = Color(0xFF64748B),
        radius = barrelWidth * 0.56f,
        center = barrelEnd
    )
    // Pin joint caps
    drawCircle(color = ExcavatorCabDark, radius = pinRadius, center = anchor)
    drawCircle(color = ChromeRodLight.copy(alpha = 0.85f), radius = pinRadius * 0.42f, center = anchor)
    drawCircle(color = ExcavatorCabDark, radius = pinRadius, center = target)
    drawCircle(color = ChromeRodLight.copy(alpha = 0.85f), radius = pinRadius * 0.42f, center = target)
}

/**
 * Draws a radiant multi-faceted crystal gem centered at [center] — reused by dial loot,
 * top-bar logo tap, and Female PIN unlock celebration.
 */
fun DrawScope.drawFacetedCrystalGem(
    path: Path,
    center: Offset,
    radiusPx: Float,
    rotationDeg: Float,
    primaryColor: Color,
    highlightColor: Color,
    edgeColor: Color,
    alpha: Float = 1f
) {
    if (radiusPx <= 0.4f || alpha <= 0.01f) return
    withTransform({
        translate(left = center.x, top = center.y)
        rotate(degrees = rotationDeg, pivot = Offset.Zero)
    }) {
        val h = radiusPx * 1.18f
        val w = radiusPx * 0.82f
        val crownY = -h * 0.32f

        // Outer full silhouette
        path.rewind()
        path.moveTo(0f, -h)
        path.lineTo(w, crownY)
        path.lineTo(0f, h * 0.92f)
        path.lineTo(-w, crownY)
        path.close()
        drawPath(
            path = path,
            brush = Brush.linearGradient(
                colors = listOf(highlightColor.copy(alpha = alpha), primaryColor.copy(alpha = alpha), edgeColor.copy(alpha = alpha)),
                start = Offset(-w, -h),
                end = Offset(w, h)
            )
        )

        // Bright upper-left crown facet
        path.rewind()
        path.moveTo(0f, -h)
        path.lineTo(-w, crownY)
        path.lineTo(0f, crownY + h * 0.16f)
        path.close()
        drawPath(path = path, color = Color.White.copy(alpha = alpha * 0.62f))

        // Deeper lower-right pavilion facet for crisp gem depth
        path.rewind()
        path.moveTo(w, crownY)
        path.lineTo(0f, h * 0.92f)
        path.lineTo(0f, crownY + h * 0.16f)
        path.close()
        drawPath(path = path, color = edgeColor.copy(alpha = alpha * 0.48f))

        // Crisp rim highlight
        path.rewind()
        path.moveTo(0f, -h)
        path.lineTo(w, crownY)
        path.lineTo(0f, h * 0.92f)
        path.lineTo(-w, crownY)
        path.close()
        drawPath(
            path = path,
            color = Color.White.copy(alpha = alpha * 0.78f),
            style = Stroke(width = (radiusPx * 0.12f).coerceAtLeast(0.8f), join = StrokeJoin.Round)
        )
    }
}

/**
 * Draws a realistic, glossy bright-yellow/amber articulated excavator centered around [center],
 * featuring a curved gooseneck boom, tapered dipper stick, 3 real pin-to-pin telescoping hydraulic
 * cylinders, a draped hydraulic hose, weighted chassis recoil, optional ground mineral seam,
 * and visible heaped ore/crystals inside the bucket controlled by [scoopFill].
 */
fun DrawScope.drawVectorExcavator(
    center: Offset,
    scalePx: Float,
    boomAngleDeg: Float = -38f,
    stickAngleDeg: Float = 66f,
    bucketAngleDeg: Float = 54f,
    treadPhase: Float = 0f,
    beaconGlow: Float = 0f,
    flipHorizontal: Boolean = false,
    chassisPitchDeg: Float = 0f,
    cabLiftU: Float = 0f,
    scoopFill: Float = 0f,
    showGroundSeam: Boolean = false,
    path: Path
) {
    val u = scalePx / 48f
    val degToRad = PI.toFloat() / 180f

    withTransform({
        translate(left = center.x, top = center.y)
        if (flipHorizontal) {
            scale(scaleX = -1f, scaleY = 1f, pivot = Offset.Zero)
        }
    }) {
        // Optional ground mineral seam under bucket digging zone
        if (showGroundSeam) {
            val seamTop = 14.2f * u
            drawOval(
                brush = Brush.verticalGradient(
                    colors = listOf(OreEarthMid.copy(alpha = 0.85f), OreEarthDark.copy(alpha = 0.4f)),
                    startY = seamTop - 2.4f * u,
                    endY = seamTop + 5.0f * u
                ),
                topLeft = Offset(10f * u, seamTop - 2.2f * u),
                size = Size(24f * u, 6.4f * u)
            )
            // Sparkling mineral flecks embedded inside the seam
            drawCircle(color = GeyserPrismPink.copy(alpha = 0.88f), radius = 1.25f * u, center = Offset(17f * u, seamTop + 0.6f * u))
            drawCircle(color = ExcavatorYellow.copy(alpha = 0.90f), radius = 1.05f * u, center = Offset(23.5f * u, seamTop + 0.1f * u))
            drawCircle(color = GeyserWaterAqua.copy(alpha = 0.82f), radius = 1.0f * u, center = Offset(28.0f * u, seamTop + 1.2f * u))
        }

        // Ground contact shadow
        drawOval(
            color = Color.Black.copy(alpha = 0.24f),
            topLeft = Offset(-20f * u, 13.5f * u),
            size = Size(34f * u, 4.6f * u)
        )

        // Caterpillar tracks
        drawRoundRect(
            color = ExcavatorCabDark,
            topLeft = Offset(-18.5f * u, 7.5f * u),
            size = Size(29f * u, 8.2f * u),
            cornerRadius = CornerRadius(4.1f * u, 4.1f * u)
        )
        // Animated outer tread cleat ticks
        val treadOffset = ((treadPhase % 1f) + 1f) % 1f
        for (i in 0..5) {
            val tx = -15.6f * u + ((i + treadOffset) % 6f) * 4.2f * u
            drawLine(
                color = Color.White.copy(alpha = 0.16f),
                start = Offset(tx, 7.9f * u),
                end = Offset(tx, 9.2f * u),
                strokeWidth = (1.1f * u).coerceAtLeast(0.8f),
                cap = StrokeCap.Round
            )
        }
        drawRoundRect(
            color = Color.White.copy(alpha = 0.18f),
            topLeft = Offset(-18.5f * u, 7.5f * u),
            size = Size(29f * u, 8.2f * u),
            cornerRadius = CornerRadius(4.1f * u, 4.1f * u),
            style = Stroke(width = (1.1f * u).coerceAtLeast(1f))
        )
        // Roller wheels
        for (i in 0..3) {
            val wx = -14f * u + i * 6.6f * u
            val hubShift = sin((treadPhase * PI * 2.0 + i * 0.9)).toFloat() * 0.35f * u
            drawCircle(
                color = ExcavatorAmber.copy(alpha = 0.88f),
                radius = 2.05f * u,
                center = Offset(wx + hubShift * 0.35f, 11.6f * u)
            )
            drawCircle(
                color = ExcavatorCabDark,
                radius = 0.92f * u,
                center = Offset(wx + hubShift * 0.35f, 11.6f * u)
            )
        }

        // Turntable swing ring
        drawRoundRect(
            color = ExcavatorBronze,
            topLeft = Offset(-12f * u, 5.2f * u),
            size = Size(16f * u, 3.0f * u),
            cornerRadius = CornerRadius(1.2f * u, 1.2f * u)
        )

        // Upper chassis + articulated boom/stick/bucket pitch together for authentic weight transfer
        val chassisPivot = Offset(-4f * u, 5.6f * u)
        withTransform({
            translate(left = 0f, top = cabLiftU * u)
            rotate(degrees = chassisPitchDeg, pivot = chassisPivot)
        }) {
            // Exact kinematics in chassis-local coordinates
            val boomPivot = Offset(2.8f * u, 0.2f * u)
            val boomLen = 18.8f * u
            val stickLen = 14.2f * u
            val boomRad = boomAngleDeg * degToRad
            val stickWorldRad = (boomAngleDeg + stickAngleDeg) * degToRad
            val bucketWorldRad = (boomAngleDeg + stickAngleDeg + bucketAngleDeg) * degToRad

            val stickPivot = boomPivot + rotatePoint(Offset(boomLen, 0f), boomRad)
            val bucketPivot = stickPivot + rotatePoint(Offset(stickLen, 0f), stickWorldRad)

            // 1. Boom lift hydraulic cylinder (cab base -> underside of gooseneck elbow)
            val boomCylAnchor = Offset(4.8f * u, 3.4f * u)
            val boomCylTarget = boomPivot + rotatePoint(Offset(9.2f * u, 1.8f * u), boomRad)
            drawHydraulicCylinder(
                anchor = boomCylAnchor,
                target = boomCylTarget,
                barrelLength = 5.4f * u,
                barrelWidth = 2.4f * u,
                rodWidth = 1.15f * u,
                pinRadius = 1.05f * u
            )

            // 2. Draped flexible hydraulic rubber hose across cab->boom elbow
            val hoseMid = boomPivot + rotatePoint(Offset(7.6f * u, -4.6f * u), boomRad)
            val hoseEnd = boomPivot + rotatePoint(Offset(14.5f * u, -2.5f * u), boomRad)
            path.rewind()
            path.moveTo(boomPivot.x - 1.2f * u, boomPivot.y - 2.2f * u)
            path.quadraticTo(hoseMid.x, hoseMid.y, hoseEnd.x, hoseEnd.y)
            drawPath(
                path = path,
                color = HydraulicHoseColor.copy(alpha = 0.88f),
                style = Stroke(width = (1.15f * u).coerceAtLeast(0.8f), cap = StrokeCap.Round)
            )

            // 3. Stick crowd hydraulic cylinder (top of boom hump -> stick rear ear bracket)
            val stickCylAnchor = boomPivot + rotatePoint(Offset(8.2f * u, -4.8f * u), boomRad)
            val stickCylTarget = stickPivot + rotatePoint(Offset(-3.1f * u, -1.5f * u), stickWorldRad)
            drawHydraulicCylinder(
                anchor = stickCylAnchor,
                target = stickCylTarget,
                barrelLength = 7.4f * u,
                barrelWidth = 2.1f * u,
                rodWidth = 1.0f * u,
                pinRadius = 0.95f * u
            )

            // 4. Curved Gooseneck Boom (tapered steel box section with elbow arch)
            withTransform({
                translate(left = boomPivot.x, top = boomPivot.y)
                rotate(degrees = boomAngleDeg, pivot = Offset.Zero)
            }) {
                path.rewind()
                path.moveTo(-2.0f * u, 2.3f * u)
                path.quadraticTo(6.8f * u, -6.2f * u, 11.4f * u, -4.4f * u)
                path.lineTo(boomLen + 0.8f * u, -1.4f * u)
                path.lineTo(boomLen + 0.8f * u, 1.5f * u)
                path.lineTo(10.0f * u, 2.1f * u)
                path.quadraticTo(5.6f * u, 1.4f * u, -1.6f * u, 2.3f * u)
                path.close()
                drawPath(
                    path = path,
                    brush = Brush.verticalGradient(
                        colors = listOf(ExcavatorYellow, ExcavatorAmber),
                        startY = -5.5f * u,
                        endY = 2.5f * u
                    )
                )
                drawPath(
                    path = path,
                    color = ExcavatorBronze,
                    style = Stroke(width = (1.1f * u).coerceAtLeast(0.8f), join = StrokeJoin.Round)
                )
                // Glossy top-edge bevel highlight
                path.rewind()
                path.moveTo(1.2f * u, -0.8f * u)
                path.quadraticTo(7.4f * u, -4.8f * u, 12.2f * u, -3.1f * u)
                drawPath(
                    path = path,
                    color = ExcavatorSoilGold.copy(alpha = 0.72f),
                    style = Stroke(width = (0.85f * u).coerceAtLeast(0.6f), cap = StrokeCap.Round)
                )
                // Boom-to-stick steel pin cap
                drawCircle(color = ExcavatorCabDark, radius = 1.9f * u, center = Offset(boomLen, 0f))
                drawCircle(color = ChromeRodLight.copy(alpha = 0.8f), radius = 0.78f * u, center = Offset(boomLen, 0f))
            }

            // 5. Bucket curl hydraulic cylinder (along back of dipper stick -> bucket linkage ear)
            val bucketCylAnchor = stickPivot + rotatePoint(Offset(1.8f * u, -2.5f * u), stickWorldRad)
            val bucketCylTarget = bucketPivot + rotatePoint(Offset(-2.2f * u, -2.1f * u), bucketWorldRad)
            drawHydraulicCylinder(
                anchor = bucketCylAnchor,
                target = bucketCylTarget,
                barrelLength = 6.2f * u,
                barrelWidth = 1.85f * u,
                rodWidth = 0.9f * u,
                pinRadius = 0.85f * u
            )

            // 6. Tapered Dipper Stick with rear ear bracket
            withTransform({
                translate(left = stickPivot.x, top = stickPivot.y)
                rotate(degrees = boomAngleDeg + stickAngleDeg, pivot = Offset.Zero)
            }) {
                path.rewind()
                path.moveTo(-3.6f * u, -1.6f * u)
                path.lineTo(1.4f * u, -2.6f * u)
                path.lineTo(stickLen + 0.6f * u, -1.1f * u)
                path.lineTo(stickLen + 0.6f * u, 1.2f * u)
                path.lineTo(-0.4f * u, 2.2f * u)
                path.lineTo(-3.6f * u, -0.4f * u)
                path.close()
                drawPath(
                    path = path,
                    brush = Brush.verticalGradient(
                        colors = listOf(ExcavatorYellow, ExcavatorAmber),
                        startY = -2.6f * u,
                        endY = 2.2f * u
                    )
                )
                drawPath(
                    path = path,
                    color = ExcavatorBronze,
                    style = Stroke(width = (1.0f * u).coerceAtLeast(0.75f), join = StrokeJoin.Round)
                )
                // Stick-to-bucket pin cap
                drawCircle(color = ExcavatorCabDark, radius = 1.55f * u, center = Offset(stickLen, 0f))
                drawCircle(color = ChromeRodLight.copy(alpha = 0.8f), radius = 0.65f * u, center = Offset(stickLen, 0f))
            }

            // 7. Sculpted Curved Bucket + visible heaped crystals/ore when scoopFill > 0.05f
            withTransform({
                translate(left = bucketPivot.x, top = bucketPivot.y)
                rotate(degrees = boomAngleDeg + stickAngleDeg + bucketAngleDeg, pivot = Offset.Zero)
            }) {
                val fill = scoopFill.coerceIn(0f, 1f)
                if (fill > 0.05f) {
                    // Heaped ore mound protruding out of bucket mouth
                    val bulge = (1.0f + fill * 2.4f) * u
                    path.rewind()
                    path.moveTo(-0.2f * u, -1.3f * u)
                    path.quadraticTo(4.0f * u, -1.4f * u - bulge, 7.0f * u, -0.6f * u)
                    path.lineTo(6.0f * u, 4.8f * u)
                    path.lineTo(-0.2f * u, 3.6f * u)
                    path.close()
                    drawPath(path = path, color = OreEarthDark.copy(alpha = (fill * 1.15f).coerceAtMost(0.95f)))

                    // Glowing pink quartz crystal peeking out of the heaped ore
                    drawFacetedCrystalGem(
                        path = path,
                        center = Offset(3.4f * u, -0.6f * u - bulge * 0.55f),
                        radiusPx = (1.8f + fill * 1.5f) * u,
                        rotationDeg = -14f,
                        primaryColor = GeyserPrismPink,
                        highlightColor = Color.White,
                        edgeColor = Color(0xFFBE185D),
                        alpha = fill
                    )
                    // Golden amber nugget + aqua shard beside it
                    drawFacetedCrystalGem(
                        path = path,
                        center = Offset(5.4f * u, 0.2f * u - bulge * 0.28f),
                        radiusPx = (1.25f + fill * 1.0f) * u,
                        rotationDeg = 22f,
                        primaryColor = ExcavatorYellow,
                        highlightColor = Color.White,
                        edgeColor = ExcavatorBronze,
                        alpha = fill
                    )
                    drawCircle(
                        color = GeyserWaterAqua.copy(alpha = fill * 0.92f),
                        radius = (0.95f + fill * 0.4f) * u,
                        center = Offset(1.8f * u, -0.4f * u - bulge * 0.18f)
                    )
                }

                // Deep sculpted steel bucket shell
                path.rewind()
                path.moveTo(-2.5f * u, -2.5f * u)
                path.lineTo(6.4f * u, -1.8f * u)
                path.quadraticTo(9.4f * u, 2.3f * u, 5.2f * u, 6.4f * u)
                path.lineTo(-0.8f * u, 5.6f * u)
                path.quadraticTo(-2.9f * u, 2.0f * u, -2.5f * u, -2.5f * u)
                path.close()
                drawPath(
                    path = path,
                    brush = Brush.linearGradient(
                        colors = listOf(ExcavatorYellow, ExcavatorAmber, ExcavatorBronze),
                        start = Offset(-2f * u, -2f * u),
                        end = Offset(8f * u, 6f * u)
                    )
                )
                drawPath(
                    path = path,
                    color = ExcavatorBronze,
                    style = Stroke(width = (1.1f * u).coerceAtLeast(0.8f), join = StrokeJoin.Round)
                )
                // 4 gleaming chisel teeth along cutting edge
                for (tooth in 0..3) {
                    val ty = 0.6f * u + tooth * 1.65f * u
                    drawLine(
                        color = ChromeRodLight,
                        start = Offset(6.2f * u - tooth * 0.42f * u, ty),
                        end = Offset(9.4f * u - tooth * 0.55f * u, ty + 0.72f * u),
                        strokeWidth = (1.15f * u).coerceAtLeast(0.85f),
                        cap = StrokeCap.Round
                    )
                }
            }

            // 8. Main Cab Body (rounded glossy yellow/amber shell)
            val bodyBrush = Brush.verticalGradient(
                colors = listOf(ExcavatorYellow, ExcavatorAmber),
                startY = -10f * u,
                endY = 6.2f * u
            )
            path.rewind()
            path.moveTo(-17f * u, 5.8f * u)
            path.lineTo(-17f * u, -2.4f * u)
            path.quadraticTo(-17f * u, -5.2f * u, -13.5f * u, -5.2f * u)
            path.lineTo(-7.2f * u, -5.2f * u)
            path.lineTo(-5.0f * u, -11.6f * u)
            path.quadraticTo(-4.4f * u, -13.2f * u, -2.4f * u, -13.2f * u)
            path.lineTo(4.0f * u, -13.2f * u)
            path.quadraticTo(6.2f * u, -13.2f * u, 6.8f * u, -10.8f * u)
            path.lineTo(8.5f * u, 5.8f * u)
            path.close()
            drawPath(path = path, brush = bodyBrush)
            drawPath(
                path = path,
                color = ExcavatorBronze.copy(alpha = 0.76f),
                style = Stroke(width = (1.1f * u).coerceAtLeast(0.8f), join = StrokeJoin.Round)
            )

            // Boom base mounting bracket cap
            drawCircle(color = ExcavatorCabDark, radius = 1.95f * u, center = boomPivot)
            drawCircle(color = ChromeRodLight.copy(alpha = 0.85f), radius = 0.82f * u, center = boomPivot)

            // Cab glass window
            path.rewind()
            path.moveTo(-4.2f * u, -5.0f * u)
            path.lineTo(-2.6f * u, -10.8f * u)
            path.lineTo(3.8f * u, -10.8f * u)
            path.lineTo(5.2f * u, -5.0f * u)
            path.close()
            drawPath(
                path = path,
                brush = Brush.linearGradient(
                    colors = listOf(ExcavatorCabGlass.copy(alpha = 0.95f), GeyserWaterAqua.copy(alpha = 0.72f))
                )
            )
            // Diagonal window reflection highlight
            drawLine(
                color = Color.White.copy(alpha = 0.82f),
                start = Offset(-1.2f * u, -9.8f * u),
                end = Offset(1.2f * u, -6.0f * u),
                strokeWidth = (1.2f * u).coerceAtLeast(0.8f),
                cap = StrokeCap.Round
            )

            // Warning counterweight stripe
            drawRoundRect(
                color = ExcavatorCabDark.copy(alpha = 0.88f),
                topLeft = Offset(-15.5f * u, -2.0f * u),
                size = Size(5.6f * u, 3.0f * u),
                cornerRadius = CornerRadius(1.0f * u, 1.0f * u)
            )

            // Cute roof beacon with pulsing warm halo
            val beaconCenter = Offset(-0.2f * u, -14.8f * u)
            if (beaconGlow > 0.01f) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            ExcavatorSoilGold.copy(alpha = 0.85f * beaconGlow),
                            ExcavatorAmber.copy(alpha = 0.35f * beaconGlow),
                            Color.Transparent
                        ),
                        center = beaconCenter,
                        radius = 7.5f * u * (0.7f + 0.4f * beaconGlow)
                    ),
                    radius = 7.5f * u * (0.7f + 0.4f * beaconGlow),
                    center = beaconCenter
                )
            }
            drawCircle(
                color = if (beaconGlow > 0.25f) ExcavatorSoilGold else ExcavatorAmber,
                radius = 1.6f * u,
                center = beaconCenter
            )
        }
    }
}

/**
 * Celebratory hydraulic digging choreography for Female mode:
 * emits tumbling soil/rock clods & dust puffs when the bucket strikes,
 * bursts pink quartz diamonds, golden amber nuggets & crystal dewdrops,
 * and launches one radiant spinning faceted crystal gem upward at the hoist apex.
 */
fun DrawScope.drawExcavatorDigChoreography(
    t: Float,
    primary: Color,
    secondary: Color,
    bright: Color,
    flashCoreBrush: Brush,
    flashR: Float,
    badgeAuraBrush: Brush?,
    badgeAuraR: Float,
    starPath: Path
) {
    val clamped = t.coerceIn(0f, 1f)
    val center = Offset(size.width / 2f, size.height / 2f)
    val maxR = size.minDimension * 0.50f
    val scoopOrigin = Offset(center.x + 22.dp.toPx(), center.y + 10.dp.toPx())

    // Soft rose-gold + crystal flash timed right with the bucket bite & breakout
    val flashWindow = when {
        clamped < 0.16f -> 0f
        clamped < 0.30f -> (clamped - 0.16f) / 0.14f
        clamped < 0.64f -> (1f - (clamped - 0.30f) / 0.34f).pow(1.6f)
        else -> 0f
    }
    if (flashWindow > 0.01f) {
        withTransform({ translate(left = scoopOrigin.x, top = scoopOrigin.y) }) {
            drawCircle(
                brush = flashCoreBrush,
                radius = flashR * (0.58f + 0.52f * clamped),
                center = Offset.Zero,
                alpha = flashWindow * 0.78f
            )
        }
    }

    // Staggered sakura, aqua crystal & amber shockwave rings
    drawDigRipple(center, maxR, clamped, 0.16f, 0.58f, primary, 3.0.dp.toPx(), 0.74f)
    drawDigRipple(center, maxR, clamped, 0.28f, 0.60f, GeyserWaterAqua, 2.2.dp.toPx(), 0.66f)
    drawDigRipple(center, maxR, clamped, 0.40f, 0.58f, ExcavatorYellow, 1.5.dp.toPx(), 0.56f)

    // Luminous rising "+1" aura halo
    if (badgeAuraBrush != null && clamped in 0.12f..0.88f) {
        val u = ((clamped - 0.12f) / 0.76f).coerceIn(0f, 1f)
        val a = when {
            u < 0.2f -> u / 0.2f
            u > 0.65f -> (1f - (u - 0.65f) / 0.35f).coerceIn(0f, 1f)
            else -> 1f
        }
        val lift = (-14f - 84f * (1f - (1f - u).pow(2.2f))).dp.toPx()
        withTransform({ translate(left = center.x, top = center.y + lift) }) {
            drawCircle(brush = badgeAuraBrush, radius = badgeAuraR, center = Offset.Zero, alpha = a * 0.8f)
        }
    }

    // 28 ballistic particles: pink quartz diamonds, amber nuggets, soil clods, dust puffs & crystal dewdrops
    for (seed in DIG_PARTICLE_SEEDS) {
        val local = (clamped - seed.spawnDelay) / seed.lifeSpan
        if (local <= 0f || local >= 1f) continue
        val easeAlpha = when {
            local < 0.14f -> local / 0.14f
            else -> (1f - (local - 0.14f) / 0.86f).pow(1.45f)
        }
        val vx = cos(seed.angleRad) * seed.speedDp.dp.toPx()
        val vy = sin(seed.angleRad) * seed.speedDp.dp.toPx()
        val px = scoopOrigin.x + vx * local
        val py = scoopOrigin.y + vy * local + 0.5f * seed.gravityDp.dp.toPx() * local * local
        val r = seed.sizeDp.dp.toPx() * (0.78f + 0.30f * sin(local * PI).toFloat())

        when (seed.kind) {
            0 -> {
                // Tumbling pink quartz diamond crystal
                drawFacetedCrystalGem(
                    path = starPath,
                    center = Offset(px, py),
                    radiusPx = r * 1.15f,
                    rotationDeg = seed.spinDeg * local,
                    primaryColor = GeyserPrismPink,
                    highlightColor = GeyserWaterCore,
                    edgeColor = Color(0xFFBE185D),
                    alpha = easeAlpha * 0.96f
                )
            }
            1 -> {
                // Golden amber mineral nugget
                drawFacetedCrystalGem(
                    path = starPath,
                    center = Offset(px, py),
                    radiusPx = r * 0.98f,
                    rotationDeg = seed.spinDeg * local,
                    primaryColor = ExcavatorYellow,
                    highlightColor = ChromeRodLight,
                    edgeColor = ExcavatorBronze,
                    alpha = easeAlpha * 0.95f
                )
            }
            2 -> {
                // Earth/rock clod kicked up by the bucket teeth
                rotate(degrees = seed.spinDeg * local, pivot = Offset(px, py)) {
                    drawRoundRect(
                        color = lerp(OreEarthDark, OreEarthMid, 0.45f).copy(alpha = easeAlpha * 0.9f),
                        topLeft = Offset(px - r * 0.85f, py - r * 0.65f),
                        size = Size(r * 1.7f, r * 1.3f),
                        cornerRadius = CornerRadius(r * 0.4f, r * 0.4f)
                    )
                }
            }
            3 -> {
                // Soft warm dust puff drifting from impact
                val puffR = r * (0.85f + local * 0.75f)
                drawCircle(
                    color = SoilDustWarm.copy(alpha = easeAlpha * 0.30f),
                    radius = puffR,
                    center = Offset(px, py)
                )
            }
            else -> {
                // Shimmering aqua crystal dewdrop
                drawCircle(
                    color = GeyserWaterLight.copy(alpha = easeAlpha * 0.52f),
                    radius = r * 1.15f,
                    center = Offset(px, py)
                )
                drawCircle(
                    color = GeyserWaterCore.copy(alpha = easeAlpha * 0.96f),
                    radius = r * 0.56f,
                    center = Offset(px, py)
                )
            }
        }
    }

    // Hero unearthed spinning faceted crystal gem popping high at hoist apex
    if (clamped in 0.38f..0.94f) {
        val u = (clamped - 0.38f) / 0.56f
        val popAlpha = when {
            u < 0.16f -> u / 0.16f
            u > 0.72f -> (1f - (u - 0.72f) / 0.28f).coerceIn(0f, 1f)
            else -> 1f
        }
        val rise = easeOutCubic(u) * 54.dp.toPx()
        val driftX = (u - 0.5f) * -12.dp.toPx()
        val gemCenter = Offset(scoopOrigin.x - 10.dp.toPx() + driftX, center.y - 8.dp.toPx() - rise)
        val gemR = (9.5f + sin(u * PI).toFloat() * 4.5f).dp.toPx()

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    GeyserWaterCore.copy(alpha = popAlpha * 0.65f),
                    primary.copy(alpha = popAlpha * 0.32f),
                    Color.Transparent
                ),
                center = gemCenter,
                radius = gemR * 2.4f
            ),
            radius = gemR * 2.4f,
            center = gemCenter
        )
        drawFacetedCrystalGem(
            path = starPath,
            center = gemCenter,
            radiusPx = gemR,
            rotationDeg = u * 165f - 28f,
            primaryColor = primary,
            highlightColor = bright,
            edgeColor = Color(0xFF9D174D),
            alpha = popAlpha
        )
        // Crown sparkle beside the unearthed hero gem
        val tw = sin(u * PI).toFloat()
        drawFourPointStar(
            path = starPath,
            center = Offset(gemCenter.x - gemR * 1.15f, gemCenter.y - gemR * 0.85f),
            outerRadius = 6.5.dp.toPx() * tw,
            color = ExcavatorYellow.copy(alpha = tw * 0.94f)
        )
        drawFourPointStar(
            path = starPath,
            center = Offset(gemCenter.x + gemR * 1.05f, gemCenter.y - gemR * 0.45f),
            outerRadius = 5.0.dp.toPx() * tw,
            color = secondary.copy(alpha = tw * 0.88f)
        )
    }
}

private fun DrawScope.drawDigRipple(
    center: Offset,
    maxR: Float,
    t: Float,
    start: Float,
    duration: Float,
    color: Color,
    strokePx: Float,
    peakAlpha: Float
) {
    val u = ((t - start) / duration).coerceIn(0f, 1f)
    if (u <= 0f || u >= 1f) return
    val eased = 1f - (1f - u).pow(3)
    drawCircle(
        color = color.copy(alpha = (1f - u).pow(1.4f) * peakAlpha),
        radius = (maxR * (0.48f + 0.52f * eased)).coerceAtLeast(1f),
        center = center,
        style = Stroke(width = (strokePx * (1f - u * 0.55f)).coerceAtLeast(0.8f))
    )
}
