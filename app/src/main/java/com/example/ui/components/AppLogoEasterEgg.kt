package com.example.ui.components

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.display.DisplayManager
import android.view.Display
import android.view.Surface
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.util.AppLocaleHelper
import com.example.util.RocketHaptics
import com.example.domain.DateTimeUtils
import com.example.model.FlightEntry
import com.example.model.UserGender
import com.example.ui.theme.GeyserPrismPink
import com.example.ui.theme.MonoReadoutStyle
import com.example.ui.theme.SakuraBadgeDim
import com.example.ui.theme.SakuraBadgeMuted
import com.example.ui.theme.SakuraBadgeNightBottom
import com.example.ui.theme.SakuraBadgeNightMid
import com.example.ui.theme.SakuraBadgeNightTop
import com.example.ui.theme.SakuraStarBlush
import com.example.ui.theme.SakuraStarPearl
import com.example.ui.theme.SakuraStarRose
import com.kyant.backdrop.Backdrop
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

private const val TWO_PI_F = (2.0 * PI).toFloat()
private const val ORBIT_TILT_RAD = -0.28f // ~ -16 deg tilted ellipse
private const val ORBIT_SPARK_COUNT = 18
private const val BADGE_STAR_COUNT = 56

// Intentional celestial night-sky palette for the secret star-track badge card.
private val NightSkyTop = Color(0xFF0A1228)
private val NightSkyMid = Color(0xFF101C3A)
private val NightSkyBottom = Color(0xFF070C1B)
private val StarWhite = Color(0xFFF6FAFF)
private val StarIce = Color(0xFF9EDBFF)
private val StarCyan = Color(0xFF4FD8FF)
private val StarIndigo = Color(0xFF7D8FFF)
private val StarGold = Color(0xFFFFD875)
private val StarMint = Color(0xFF6EF0C8)
private val StarRose = Color(0xFFFF9EC7)
private val NightMuted = Color(0xFFB3C3E2)
private val NightDim = Color(0xFF7C8FB5)

@Immutable
private data class OrbitSparkSeed(
    val spawnT: Float,
    val radialDrift: Float,
    val normalDrift: Float,
    val sizeDp: Float,
    val twinklePhase: Float,
    val isGold: Boolean
)

@Immutable
private data class NightStarSeed(
    val nx: Float,
    val ny: Float,
    val radiusDp: Float,
    val phase: Float,
    val speed: Float,
    val depth: Float,
    val isDiamond: Boolean,
    val tintIndex: Int
)

private val ORBIT_SPARK_SEEDS: List<OrbitSparkSeed> = run {
    val rng = Random(20261220)
    List(ORBIT_SPARK_COUNT) { idx ->
        OrbitSparkSeed(
            spawnT = 0.08f + (idx.toFloat() / ORBIT_SPARK_COUNT.toFloat()) * 0.78f,
            radialDrift = rng.nextFloat() * 11f - 3f,
            normalDrift = rng.nextFloat() * 12f - 6f,
            sizeDp = 2.6f + rng.nextFloat() * 3.4f,
            twinklePhase = rng.nextFloat() * TWO_PI_F,
            isGold = idx % 3 == 0
        )
    }
}

private val BADGE_STAR_SEEDS: List<NightStarSeed> = run {
    val rng = Random(420199)
    List(BADGE_STAR_COUNT) { idx ->
        NightStarSeed(
            nx = rng.nextFloat(),
            ny = rng.nextFloat(),
            radiusDp = if (idx % 9 == 0) 2.2f + rng.nextFloat() * 1.4f else 0.7f + rng.nextFloat() * 1.2f,
            phase = rng.nextFloat() * TWO_PI_F,
            speed = 1f + rng.nextFloat() * 2.2f,
            depth = 0.35f + rng.nextFloat() * 0.9f,
            isDiamond = idx % 9 == 0,
            tintIndex = idx % 4
        )
    }
}

private val BADGE_MOTTO_RES = intArrayOf(
    R.string.star_badge_motto_1,
    R.string.star_badge_motto_2,
    R.string.star_badge_motto_3,
    R.string.star_badge_motto_4,
    R.string.star_badge_motto_5
)

private val BADGE_MOTTO_RES_FEMALE = intArrayOf(
    R.string.star_badge_motto_1_female,
    R.string.star_badge_motto_2_female,
    R.string.star_badge_motto_3_female,
    R.string.star_badge_motto_4_female,
    R.string.star_badge_motto_5_female
)

/**
 * Interactive top-bar liquid-glass app logo.
 * - Tap: paper plane bounces out, orbits one tilted luminous loop around the badge with starlight
 *   sparks, and settles smoothly back at -35 deg.
 * - Long-press: triggers the secret night star-track flight badge dialog.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun InteractiveTopBarLogo(
    isDark: Boolean,
    backdrop: Backdrop?,
    pulseTrigger: Int,
    orbitTrigger: Int,
    onTapLogo: () -> Unit,
    onLongPressLogo: () -> Unit,
    modifier: Modifier = Modifier,
    gender: UserGender = UserGender.MALE
) {
    val isFemale = gender == UserGender.FEMALE
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val tertiary = MaterialTheme.colorScheme.tertiary
    val logoContainerTint = MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (isDark) 0.56f else 0.72f)
    val logoCd = stringResource(if (isFemale) R.string.cd_app_logo_female else R.string.cd_app_logo)

    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.90f else 1f,
        animationSpec = FlightMotion.snappySpring(),
        label = "logo_press_scale"
    )
    val pressHalo by animateFloatAsState(
        targetValue = if (isPressed) 1f else 0f,
        animationSpec = tween(durationMillis = if (isPressed) 280 else 160),
        label = "logo_press_halo"
    )

    val logoPulse = remember { Animatable(0f) }
    LaunchedEffect(pulseTrigger) {
        if (pulseTrigger > 0) {
            logoPulse.snapTo(0f)
            logoPulse.animateTo(1f, tween(170, easing = FastOutSlowInEasing))
            logoPulse.animateTo(0f, tween(340, easing = FlightMotion.EmphasizedDecelerate))
        }
    }

    val orbitProgress = remember { Animatable(0f) }
    LaunchedEffect(orbitTrigger) {
        if (orbitTrigger > 0) {
            orbitProgress.snapTo(0f)
            orbitProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 1_020, easing = LinearEasing)
            )
            orbitProgress.snapTo(0f)
        }
    }

    val logoShape = remember { RoundedCornerShape(11.dp) }
    val sparkPath = remember { Path() }
    val planePath = remember { Path() }

    val wakeCoreColor = if (isDark) (if (isFemale) SakuraStarPearl else StarWhite) else Color.White
    val wakeMidColor = if (isFemale) GeyserPrismPink else if (isDark) StarCyan else primary
    val wakeTailColor = if (isFemale) SakuraStarRose else if (isDark) StarIndigo else secondary
    val sparkGoldColor = if (isDark) StarGold else tertiary
    val excavatorPath = remember { Path() }

    Box(
        modifier = modifier
            .size(48.dp)
            .semantics { contentDescription = logoCd }
            .testTag("top_bar_logo_button")
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onTapLogo,
                onLongClick = onLongPressLogo
            ),
        contentAlignment = Alignment.Center
    ) {
        // Inner 36.dp liquid glass badge
        val orbitVal = orbitProgress.value
        val badgeDip = when {
            orbitVal <= 0f -> 0f
            orbitVal < 0.12f -> -0.10f * sin((orbitVal / 0.12f) * PI).toFloat()
            orbitVal > 0.84f -> {
                val u = ((orbitVal - 0.84f) / 0.16f).coerceIn(0f, 1f)
                0.08f * sin(u * PI).toFloat()
            }
            else -> 0f
        }
        val badgeGlowAlpha = when {
            orbitVal <= 0f -> 0f
            orbitVal < 0.25f -> (orbitVal / 0.25f)
            else -> (1f - (orbitVal - 0.25f) / 0.75f).coerceIn(0f, 1f)
        }
        val borderHighlight = primary.copy(
            alpha = (0.45f + badgeGlowAlpha * 0.48f + pressHalo * 0.35f).coerceAtMost(0.95f)
        )

        Box(
            modifier = Modifier
                .size(36.dp)
                .graphicsLayer {
                    val s = (1f + logoPulse.value * 0.12f + badgeDip) * pressScale
                    scaleX = s
                    scaleY = s
                }
                .liquidGlass(
                    shape = logoShape,
                    tier = LiquidGlassTier.KEY,
                    tint = logoContainerTint,
                    borderColor = borderHighlight,
                    backdropOverride = backdrop
                ),
            contentAlignment = Alignment.Center
        ) {
            if (isFemale) {
                // Female mode: excavator stays in the badge and performs a joyful digging scoop while launching a crystal gem
                val scoopPhase = if (orbitVal in 0.001f..0.999f) sin(orbitVal * TWO_PI_F) else 0f
                val scoopBounce = if (orbitVal in 0.001f..0.999f) {
                    (sin(orbitVal * PI.toFloat()) * 2.2f).coerceAtLeast(0f)
                } else 0f
                val digPulse = logoPulse.value
                Canvas(
                    modifier = Modifier
                        .size(28.dp)
                        .graphicsLayer {
                            translationY = -(digPulse * 2.5.dp.toPx() + scoopBounce.dp.toPx() * 0.45f)
                            rotationZ = scoopPhase * 4.5f
                        }
                ) {
                    drawVectorExcavator(
                        center = Offset(size.width * 0.44f, size.height * 0.54f),
                        scalePx = 22.dp.toPx(),
                        boomAngleDeg = -34f - digPulse * 20f + scoopPhase * 22f,
                        stickAngleDeg = 66f + digPulse * 16f - scoopPhase * 26f,
                        bucketAngleDeg = 52f - digPulse * 26f + scoopPhase * 32f,
                        beaconGlow = (0.55f + digPulse * 0.45f + kotlin.math.abs(scoopPhase) * 0.45f).coerceAtMost(1f),
                        path = excavatorPath
                    )
                }
            } else if (orbitVal <= 0.001f || orbitVal >= 0.999f) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Send,
                    contentDescription = null,
                    modifier = Modifier
                        .size(16.dp)
                        .graphicsLayer {
                            val shift = logoPulse.value * 3.5.dp.toPx()
                            translationX = shift
                            translationY = -shift
                        }
                        .rotate(-35f),
                    tint = primary
                )
            }
        }

        // Unclipped starlight orbit, ribbon wake, hold-charge ring & free-flying paper plane overlay.
        Canvas(
            modifier = Modifier.size(48.dp)
        ) {
            val center = Offset(size.width / 2f, size.height / 2f)

            // Long-press tactile charge halo ring
            if (pressHalo > 0.01f) {
                val r = 20.dp.toPx() + pressHalo * 4.dp.toPx()
                drawCircle(
                    color = primary.copy(alpha = 0.26f * pressHalo),
                    radius = r,
                    center = center,
                    style = Stroke(width = 1.6.dp.toPx())
                )
            }

            if (orbitVal <= 0.001f || orbitVal >= 0.999f) return@Canvas

            // Expanding launch ripple ring
            if (orbitVal < 0.45f) {
                val u = orbitVal / 0.45f
                val ease = 1f - (1f - u).pow(3)
                drawRoundRect(
                    color = wakeMidColor.copy(alpha = (1f - u) * 0.55f),
                    topLeft = Offset(
                        center.x - (18.dp.toPx() + ease * 14.dp.toPx()),
                        center.y - (18.dp.toPx() + ease * 14.dp.toPx())
                    ),
                    size = Size(
                        (18.dp.toPx() + ease * 14.dp.toPx()) * 2f,
                        (18.dp.toPx() + ease * 14.dp.toPx()) * 2f
                    ),
                    cornerRadius = CornerRadius(11.dp.toPx() + ease * 6.dp.toPx()),
                    style = Stroke(width = (2.dp.toPx() * (1f - u * 0.5f)).coerceAtLeast(0.6f))
                )
            }

            val rx = 25.dp.toPx()
            val ry = 19.5.dp.toPx()
            val orbitCenter = Offset(center.x + 1.5.dp.toPx(), center.y - 0.5.dp.toPx())

            // Smooth position + tangent sampling across full 0..1 flight
            val samplePos = sampleOrbitPosition(
                t = orbitVal,
                restCenter = center,
                orbitCenter = orbitCenter,
                rx = rx,
                ry = ry
            )
            val prevSample = sampleOrbitPosition(
                t = (orbitVal - 0.015f).coerceAtLeast(0f),
                restCenter = center,
                orbitCenter = orbitCenter,
                rx = rx,
                ry = ry
            )
            val nextSample = sampleOrbitPosition(
                t = (orbitVal + 0.015f).coerceAtMost(1f),
                restCenter = center,
                orbitCenter = orbitCenter,
                rx = rx,
                ry = ry
            )

            // Draw luminous curved wake ribbon behind the plane
            val trailLen = 0.28f
            val trailStart = (orbitVal - trailLen).coerceAtLeast(0.02f)
            val steps = 22
            if (orbitVal > 0.04f) {
                for (i in 0 until steps) {
                    val f0 = i.toFloat() / steps.toFloat()
                    val f1 = (i + 1).toFloat() / steps.toFloat()
                    val t0 = trailStart + (orbitVal - trailStart) * f0
                    val t1 = trailStart + (orbitVal - trailStart) * f1
                    val p0 = sampleOrbitPosition(t0, center, orbitCenter, rx, ry)
                    val p1 = sampleOrbitPosition(t1, center, orbitCenter, rx, ry)
                    val segAlpha = (f1 * f1) * (if (orbitVal > 0.85f) (1f - orbitVal) / 0.15f else 1f)
                    val outerColor = if (f1 > 0.65f) wakeMidColor else wakeTailColor
                    drawLine(
                        color = outerColor.copy(alpha = (segAlpha * 0.52f).coerceIn(0f, 1f)),
                        start = p0,
                        end = p1,
                        strokeWidth = (1.2.dp.toPx() + f1 * 4.4.dp.toPx()),
                        cap = StrokeCap.Round
                    )
                    if (f1 > 0.35f) {
                        drawLine(
                            color = wakeCoreColor.copy(alpha = (segAlpha * 0.88f).coerceIn(0f, 1f)),
                            start = p0,
                            end = p1,
                            strokeWidth = (0.5.dp.toPx() + f1 * 1.6.dp.toPx()),
                            cap = StrokeCap.Round
                        )
                    }
                }
            }

            // Twinkling 4-point diamond starlight sparks fading along the wake
            val cosTilt = cos(ORBIT_TILT_RAD)
            val sinTilt = sin(ORBIT_TILT_RAD)
            for (seed in ORBIT_SPARK_SEEDS) {
                val age = orbitVal - seed.spawnT
                if (age < 0f || age > 0.44f) continue
                val life = age / 0.44f
                val basePt = sampleOrbitPosition(seed.spawnT, center, orbitCenter, rx, ry)
                val driftDist = life * seed.radialDrift.dp.toPx()
                val perpDist = life * seed.normalDrift.dp.toPx()
                val sx = basePt.x + driftDist * cosTilt - perpDist * sinTilt
                val sy = basePt.y + driftDist * sinTilt + perpDist * cosTilt
                val twinkle = 0.55f + 0.45f * sin(age * 28f + seed.twinklePhase)
                val alpha = ((1f - life).pow(1.45f) * twinkle).coerceIn(0f, 1f)
                val starR = (seed.sizeDp.dp.toPx() * (1f - life * 0.45f) * (0.75f + 0.25f * twinkle))
                val sparkColor = if (seed.isGold) sparkGoldColor else wakeMidColor
                drawFourPointStar(
                    path = sparkPath,
                    center = Offset(sx, sy),
                    outerRadius = starR * 1.2f,
                    color = sparkColor.copy(alpha = alpha * 0.65f)
                )
                drawFourPointStar(
                    path = sparkPath,
                    center = Offset(sx, sy),
                    outerRadius = starR * 0.65f,
                    color = wakeCoreColor.copy(alpha = alpha)
                )
            }

            // Tangent orientation blending smoothly back to resting -35 deg
            val rawAngleDeg = Math.toDegrees(
                atan2((nextSample.y - prevSample.y).toDouble(), (nextSample.x - prevSample.x).toDouble())
            ).toFloat()
            val planeAngleDeg = when {
                orbitVal < 0.08f -> lerpAngleDeg(-35f, rawAngleDeg, orbitVal / 0.08f)
                orbitVal > 0.86f -> {
                    val u = ((orbitVal - 0.86f) / 0.14f).coerceIn(0f, 1f)
                    val eased = 1f - (1f - u).pow(3)
                    lerpAngleDeg(rawAngleDeg, -35f, eased)
                }
                else -> rawAngleDeg
            }
            val flightScale = when {
                orbitVal < 0.14f -> 1f + 0.24f * sin((orbitVal / 0.14f) * PI * 0.5).toFloat()
                orbitVal > 0.82f -> 1.24f - 0.24f * ((orbitVal - 0.82f) / 0.18f).coerceIn(0f, 1f)
                else -> 1.24f + 0.08f * sin((orbitVal - 0.14f) * PI / 0.68f).toFloat()
            }

            // Subtle halo under the flying paper plane
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(wakeMidColor.copy(alpha = 0.42f), Color.Transparent),
                    center = samplePos,
                    radius = 12.dp.toPx() * flightScale
                ),
                radius = 12.dp.toPx() * flightScale,
                center = samplePos
            )

            // Orbiting craft (Male) or sparkling faceted crystal gem unearthed by excavator (Female)
            if (isFemale) {
                val gemSpinDeg = -22f + orbitVal * 360f * 1.25f
                drawCrystalGem(
                    path = sparkPath,
                    center = samplePos,
                    sizePx = 11.5.dp.toPx() * flightScale,
                    angleDeg = gemSpinDeg,
                    outerColor = wakeMidColor,
                    midColor = if (isDark) SakuraStarBlush else primary,
                    highlightColor = SakuraStarPearl,
                    accentColor = sparkGoldColor
                )
            } else {
                drawOrigamiPlane(
                    path = planePath,
                    center = samplePos,
                    sizePx = 15.5.dp.toPx() * flightScale,
                    angleDeg = planeAngleDeg,
                    topWingColor = if (isDark) StarWhite else primary,
                    bottomWingColor = if (isDark) StarIce else wakeMidColor.copy(alpha = 0.78f),
                    creaseColor = if (isDark) StarCyan else Color.White.copy(alpha = 0.9f)
                )
            }
        }
    }
}

private fun sampleOrbitPosition(
    t: Float,
    restCenter: Offset,
    orbitCenter: Offset,
    rx: Float,
    ry: Float
): Offset {
    val clamped = t.coerceIn(0f, 1f)
    val theta = -0.62f + clamped * TWO_PI_F
    val lx = cos(theta) * rx
    val ly = sin(theta) * ry
    val cosTilt = cos(ORBIT_TILT_RAD)
    val sinTilt = sin(ORBIT_TILT_RAD)
    val ellipsePt = Offset(
        x = orbitCenter.x + lx * cosTilt - ly * sinTilt,
        y = orbitCenter.y + lx * sinTilt + ly * cosTilt
    )
    return when {
        clamped < 0.14f -> {
            val u = clamped / 0.14f
            val ease = 1f - (1f - u).pow(3)
            Offset(
                x = restCenter.x + (ellipsePt.x - restCenter.x) * ease,
                y = restCenter.y + (ellipsePt.y - restCenter.y) * ease
            )
        }
        clamped > 0.82f -> {
            val u = (clamped - 0.82f) / 0.18f
            val ease = u * u * (3f - 2f * u)
            Offset(
                x = ellipsePt.x + (restCenter.x - ellipsePt.x) * ease,
                y = ellipsePt.y + (restCenter.y - ellipsePt.y) * ease
            )
        }
        else -> ellipsePt
    }
}

private fun lerpAngleDeg(from: Float, to: Float, fraction: Float): Float {
    var diff = (to - from) % 360f
    if (diff > 180f) diff -= 360f
    if (diff < -180f) diff += 360f
    return from + diff * fraction.coerceIn(0f, 1f)
}

private fun DrawScope.drawOrigamiPlane(
    path: Path,
    center: Offset,
    sizePx: Float,
    angleDeg: Float,
    topWingColor: Color,
    bottomWingColor: Color,
    creaseColor: Color
) {
    val half = sizePx * 0.56f
    withTransform({
        translate(left = center.x, top = center.y)
        rotate(degrees = angleDeg, pivot = Offset.Zero)
    }) {
        // Lower shaded wing
        path.rewind()
        path.moveTo(half, 0f)
        path.lineTo(-half * 0.82f, half * 0.68f)
        path.lineTo(-half * 0.48f, 0f)
        path.close()
        drawPath(path, color = bottomWingColor)

        // Upper bright wing
        path.rewind()
        path.moveTo(half, 0f)
        path.lineTo(-half * 0.82f, -half * 0.68f)
        path.lineTo(-half * 0.48f, 0f)
        path.close()
        drawPath(path, color = topWingColor)

        // Center keel highlight line
        drawLine(
            color = creaseColor,
            start = Offset(-half * 0.48f, 0f),
            end = Offset(half * 0.94f, 0f),
            strokeWidth = (sizePx * 0.08f).coerceAtLeast(1f),
            cap = StrokeCap.Round
        )
    }
}

private fun DrawScope.drawCrystalGem(
    path: Path,
    center: Offset,
    sizePx: Float,
    angleDeg: Float,
    outerColor: Color,
    midColor: Color,
    highlightColor: Color,
    accentColor: Color
) {
    val rx = sizePx * 0.48f
    val ry = sizePx * 0.62f
    withTransform({
        translate(left = center.x, top = center.y)
        rotate(degrees = angleDeg, pivot = Offset.Zero)
    }) {
        // Outer crystal diamond silhouette
        path.rewind()
        path.moveTo(0f, -ry)
        path.lineTo(rx, -ry * 0.16f)
        path.lineTo(rx * 0.68f, ry * 0.44f)
        path.lineTo(0f, ry)
        path.lineTo(-rx * 0.68f, ry * 0.44f)
        path.lineTo(-rx, -ry * 0.16f)
        path.close()
        drawPath(path, color = outerColor)

        // Bright upper-left crown facet
        path.rewind()
        path.moveTo(0f, -ry)
        path.lineTo(0f, -ry * 0.12f)
        path.lineTo(-rx, -ry * 0.16f)
        path.close()
        drawPath(path, color = highlightColor.copy(alpha = 0.92f))

        // Mid right facet
        path.rewind()
        path.moveTo(0f, -ry)
        path.lineTo(rx, -ry * 0.16f)
        path.lineTo(0f, -ry * 0.12f)
        path.close()
        drawPath(path, color = midColor.copy(alpha = 0.85f))

        // Inner pavilion shimmer
        path.rewind()
        path.moveTo(-rx * 0.56f, -ry * 0.10f)
        path.lineTo(0f, -ry * 0.12f)
        path.lineTo(0f, ry * 0.88f)
        path.close()
        drawPath(path, color = highlightColor.copy(alpha = 0.42f))

        // Delicate facet outline & gold corner glint
        path.rewind()
        path.moveTo(0f, -ry)
        path.lineTo(rx, -ry * 0.16f)
        path.lineTo(0f, ry)
        path.lineTo(-rx, -ry * 0.16f)
        path.close()
        drawPath(
            path,
            color = accentColor.copy(alpha = 0.72f),
            style = Stroke(width = (sizePx * 0.08f).coerceAtLeast(0.8f), join = StrokeJoin.Round)
        )
        drawCircle(
            color = highlightColor,
            radius = (sizePx * 0.12f).coerceAtLeast(1f),
            center = Offset(-rx * 0.24f, -ry * 0.44f)
        )
    }
}

internal const val BADGE_DRAG_SENSITIVITY = 0.055f
internal const val BADGE_DRAG_MAX_TILT_DEG = 10.5f
internal const val BADGE_GYRO_SENSITIVITY = 0.42f
internal const val BADGE_GYRO_DEADZONE_RAD = 0.014f
internal const val BADGE_GYRO_MAX_TILT_DEG = 12.5f
internal const val BADGE_GYRO_SMOOTH_ALPHA = 0.22f
private const val BADGE_GYRO_BASELINE_DRIFT = 0.002f
private const val BADGE_COMBINED_MAX_TILT_DEG = 18.0f

internal val BadgeTiltXKey = SemanticsPropertyKey<Float>("BadgeTiltX")
internal val BadgeTiltYKey = SemanticsPropertyKey<Float>("BadgeTiltY")

/**
 * Converts a relative orientation angle delta (radians) into a responsive, smoothly damped badge
 * tilt angle in degrees using a symmetric deadzone and comfortable clamp.
 */
internal fun mapGyroDeltaToTiltDeg(
    deltaRad: Float,
    deadzoneRad: Float = BADGE_GYRO_DEADZONE_RAD,
    sensitivity: Float = BADGE_GYRO_SENSITIVITY,
    maxDeg: Float = BADGE_GYRO_MAX_TILT_DEG
): Float {
    val mag = abs(deltaRad)
    if (mag <= deadzoneRad) return 0f
    val adjusted = sign(deltaRad) * (mag - deadzoneRad)
    val degrees = adjusted * (180f / PI.toFloat())
    return (degrees * sensitivity).coerceIn(-maxDeg, maxDeg)
}

private fun wrapAngleRad(angle: Float): Float {
    var a = angle
    val pi = PI.toFloat()
    val twoPi = TWO_PI_F
    while (a > pi) a -= twoPi
    while (a < -pi) a += twoPi
    return a
}

/**
 * Secret Night Star-Track / Flight Badge commemorative card triggered by long-pressing the top-left
 * app logo. Strictly read-only, offline, and derived from real on-device records.
 */
@Composable
fun FlightBadgeEasterEggDialog(
    entries: List<FlightEntry>,
    nickname: String,
    onDismiss: () -> Unit,
    gender: UserGender = UserGender.MALE
) {
    val isFemale = gender == UserGender.FEMALE
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val summary = remember(entries) { computeFlightBadgeSummary(entries) }
    val mottoIndex = remember { (0 until BADGE_MOTTO_RES.size).random() }
    val mottoRes = if (isFemale) BADGE_MOTTO_RES_FEMALE[mottoIndex] else BADGE_MOTTO_RES[mottoIndex]
    val displayCaptain = nickname.trim().ifBlank {
        stringResource(if (isFemale) R.string.star_badge_default_captain_female else R.string.star_badge_default_captain)
    }
    val activeLanguage by AppLocaleHelper.languageFlow.collectAsStateWithLifecycle()
    val firstFlightText = remember(summary.firstFlightMillis, activeLanguage) {
        summary.firstFlightMillis?.let { DateTimeUtils.formatFullDate(it) }
    } ?: stringResource(if (isFemale) R.string.star_badge_first_empty_female else R.string.star_badge_first_empty)

    val tierAccent = if (isFemale) {
        when (summary.tier.level) {
            0 -> SakuraStarBlush
            1 -> GeyserPrismPink
            2 -> SakuraStarRose
            3 -> SakuraStarPearl
            4 -> StarGold
            else -> StarRose
        }
    } else {
        when (summary.tier.level) {
            0 -> StarIce
            1 -> StarCyan
            2 -> StarMint
            3 -> StarIndigo
            4 -> StarGold
            else -> StarRose
        }
    }

    val scope = rememberCoroutineScope()
    val scrollState = rememberScrollState()
    val dragTiltX = remember { mutableFloatStateOf(0f) }
    val dragTiltY = remember { mutableFloatStateOf(0f) }
    val gyroTiltX = remember { mutableFloatStateOf(0f) }
    val gyroTiltY = remember { mutableFloatStateOf(0f) }
    var isDragging by remember { mutableIntStateOf(0) }
    var cardHeightPx by remember { mutableFloatStateOf(0f) }
    val springReturnJob = remember { arrayOfNulls<Job>(1) }

    val enterScale = remember { Animatable(0.90f) }
    val enterAlpha = remember { Animatable(0f) }
    val exitShiftDp = remember { Animatable(0f) }
    val exitTiltX = remember { Animatable(0f) }
    var isDismissing by remember { mutableStateOf(false) }
    val currentOnDismiss by rememberUpdatedState(onDismiss)
    LaunchedEffect(Unit) {
        launch {
            enterAlpha.animateTo(1f, tween(260, easing = FlightMotion.EmphasizedDecelerate))
        }
        enterScale.animateTo(1f, FlightMotion.bouncySpring())
    }

    val triggerDismiss: () -> Unit = {
        if (!isDismissing) {
            isDismissing = true
            springReturnJob[0]?.cancel()
            RocketHaptics.playBadgeClose(context)
            scope.launch {
                coroutineScope {
                    launch {
                        enterAlpha.animateTo(0f, tween(210, easing = FastOutSlowInEasing))
                    }
                    launch {
                        enterScale.animateTo(0.80f, tween(240, easing = FastOutSlowInEasing))
                    }
                    launch {
                        exitShiftDp.animateTo(38f, tween(240, easing = FastOutSlowInEasing))
                    }
                    launch {
                        exitTiltX.animateTo(14f, tween(240, easing = FastOutSlowInEasing))
                    }
                }
                currentOnDismiss()
            }
        }
    }

    // Low-sensitivity gyroscope / rotation parallax (zero permissions; pauses in background)
    DisposableEffect(context, lifecycleOwner) {
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val displayManager = context.getSystemService(DisplayManager::class.java)
        val rotationVectorSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR)
            ?: sensorManager?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        val gyroFallbackSensor = if (rotationVectorSensor == null) {
            sensorManager?.getDefaultSensor(Sensor.TYPE_GYROSCOPE)
        } else {
            null
        }
        val accelFallbackSensor = if (rotationVectorSensor == null && gyroFallbackSensor == null) {
            sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        } else {
            null
        }
        val activeSensor = rotationVectorSensor ?: gyroFallbackSensor ?: accelFallbackSensor

        val rotationMatrix = FloatArray(9)
        val remappedMatrix = FloatArray(9)
        val orientation = FloatArray(3)
        var hasBaseline = false
        var baselinePitch = 0f
        var baselineRoll = 0f
        var lastGyroTimestampNs = 0L
        var gyroAccumX = 0f
        var gyroAccumY = 0f

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val rotation = displayManager?.getDisplay(Display.DEFAULT_DISPLAY)?.rotation ?: Surface.ROTATION_0
                when (event.sensor.type) {
                    Sensor.TYPE_GAME_ROTATION_VECTOR,
                    Sensor.TYPE_ROTATION_VECTOR -> {
                        SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
                        when (rotation) {
                            Surface.ROTATION_90 ->
                                SensorManager.remapCoordinateSystem(
                                    rotationMatrix,
                                    SensorManager.AXIS_Y,
                                    SensorManager.AXIS_MINUS_X,
                                    remappedMatrix
                                )
                            Surface.ROTATION_180 ->
                                SensorManager.remapCoordinateSystem(
                                    rotationMatrix,
                                    SensorManager.AXIS_MINUS_X,
                                    SensorManager.AXIS_MINUS_Y,
                                    remappedMatrix
                                )
                            Surface.ROTATION_270 ->
                                SensorManager.remapCoordinateSystem(
                                    rotationMatrix,
                                    SensorManager.AXIS_MINUS_Y,
                                    SensorManager.AXIS_X,
                                    remappedMatrix
                                )
                            else -> System.arraycopy(rotationMatrix, 0, remappedMatrix, 0, 9)
                        }
                        SensorManager.getOrientation(remappedMatrix, orientation)
                        val pitch = orientation[1]
                        val roll = orientation[2]
                        if (!hasBaseline) {
                            baselinePitch = pitch
                            baselineRoll = roll
                            hasBaseline = true
                            return
                        }
                        val dPitch = wrapAngleRad(pitch - baselinePitch)
                        val dRoll = wrapAngleRad(roll - baselineRoll)
                        // Very gentle baseline adaptation so changing posture re-zeros automatically
                        baselinePitch = wrapAngleRad(baselinePitch + dPitch * BADGE_GYRO_BASELINE_DRIFT)
                        baselineRoll = wrapAngleRad(baselineRoll + dRoll * BADGE_GYRO_BASELINE_DRIFT)

                        val targetX = mapGyroDeltaToTiltDeg(dPitch)
                        val targetY = mapGyroDeltaToTiltDeg(dRoll)
                        gyroTiltX.floatValue += (targetX - gyroTiltX.floatValue) * BADGE_GYRO_SMOOTH_ALPHA
                        gyroTiltY.floatValue += (targetY - gyroTiltY.floatValue) * BADGE_GYRO_SMOOTH_ALPHA
                    }

                    Sensor.TYPE_GYROSCOPE -> {
                        if (lastGyroTimestampNs == 0L) {
                            lastGyroTimestampNs = event.timestamp
                            return
                        }
                        val dt = ((event.timestamp - lastGyroTimestampNs) * 1e-9f).coerceIn(0f, 0.08f)
                        lastGyroTimestampNs = event.timestamp
                        val rawX = event.values[0]
                        val rawY = event.values[1]
                        val ratePitch: Float
                        val rateRoll: Float
                        when (rotation) {
                            Surface.ROTATION_90 -> {
                                ratePitch = -rawY
                                rateRoll = rawX
                            }
                            Surface.ROTATION_180 -> {
                                ratePitch = -rawX
                                rateRoll = -rawY
                            }
                            Surface.ROTATION_270 -> {
                                ratePitch = rawY
                                rateRoll = -rawX
                            }
                            else -> {
                                ratePitch = rawX
                                rateRoll = rawY
                            }
                        }
                        gyroAccumX = (gyroAccumX * 0.985f + ratePitch * dt).coerceIn(-0.9f, 0.9f)
                        gyroAccumY = (gyroAccumY * 0.985f + rateRoll * dt).coerceIn(-0.9f, 0.9f)
                        val targetX = mapGyroDeltaToTiltDeg(gyroAccumX)
                        val targetY = mapGyroDeltaToTiltDeg(gyroAccumY)
                        gyroTiltX.floatValue += (targetX - gyroTiltX.floatValue) * BADGE_GYRO_SMOOTH_ALPHA
                        gyroTiltY.floatValue += (targetY - gyroTiltY.floatValue) * BADGE_GYRO_SMOOTH_ALPHA
                    }

                    Sensor.TYPE_ACCELEROMETER -> {
                        val ax = event.values[0]
                        val ay = event.values[1]
                        val az = event.values[2]
                        val norm = sqrt(ax * ax + ay * ay + az * az).coerceAtLeast(1f)
                        val gx = ax / norm
                        val gy = ay / norm
                        val gz = az / norm
                        val rx: Float
                        val ry: Float
                        when (rotation) {
                            Surface.ROTATION_90 -> {
                                rx = -gy
                                ry = gx
                            }
                            Surface.ROTATION_180 -> {
                                rx = -gx
                                ry = -gy
                            }
                            Surface.ROTATION_270 -> {
                                rx = gy
                                ry = -gx
                            }
                            else -> {
                                rx = gx
                                ry = gy
                            }
                        }
                        val pitch = atan2(ry, sqrt(rx * rx + gz * gz))
                        val roll = atan2(-rx, sqrt(ry * ry + gz * gz))
                        if (!hasBaseline) {
                            baselinePitch = pitch
                            baselineRoll = roll
                            hasBaseline = true
                            return
                        }
                        val dPitch = pitch - baselinePitch
                        val dRoll = roll - baselineRoll
                        baselinePitch += dPitch * BADGE_GYRO_BASELINE_DRIFT
                        baselineRoll += dRoll * BADGE_GYRO_BASELINE_DRIFT
                        val targetX = mapGyroDeltaToTiltDeg(-dPitch)
                        val targetY = mapGyroDeltaToTiltDeg(dRoll)
                        gyroTiltX.floatValue += (targetX - gyroTiltX.floatValue) * BADGE_GYRO_SMOOTH_ALPHA
                        gyroTiltY.floatValue += (targetY - gyroTiltY.floatValue) * BADGE_GYRO_SMOOTH_ALPHA
                    }
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        fun register() {
            if (sensorManager != null && activeSensor != null) {
                hasBaseline = false
                lastGyroTimestampNs = 0L
                sensorManager.registerListener(listener, activeSensor, SensorManager.SENSOR_DELAY_GAME)
            }
        }

        fun unregister() {
            sensorManager?.unregisterListener(listener)
        }

        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> register()
                Lifecycle.Event.ON_PAUSE -> unregister()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            register()
        }
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            unregister()
            springReturnJob[0]?.cancel()
        }
    }

    val effectiveTiltX: () -> Float = {
        (dragTiltX.floatValue + gyroTiltX.floatValue).coerceIn(-BADGE_COMBINED_MAX_TILT_DEG, BADGE_COMBINED_MAX_TILT_DEG)
    }
    val effectiveTiltY: () -> Float = {
        (dragTiltY.floatValue + gyroTiltY.floatValue).coerceIn(-BADGE_COMBINED_MAX_TILT_DEG, BADGE_COMBINED_MAX_TILT_DEG)
    }

    val infinite = rememberInfiniteTransition(label = "star_badge_orbit")
    val slowPhaseState = infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(24_000, easing = LinearEasing), RepeatMode.Restart),
        label = "star_badge_phase"
    )
    val twinklePhaseState = infinite.animateFloat(
        initialValue = 0f,
        targetValue = TWO_PI_F,
        animationSpec = infiniteRepeatable(tween(4_200, easing = LinearEasing), RepeatMode.Restart),
        label = "star_badge_twinkle"
    )

    val cardShape = remember { RoundedCornerShape(30.dp) }
    val starPath = remember { Path() }
    val planePath = remember { Path() }
    val emblemCd = stringResource(if (isFemale) R.string.star_badge_cd_emblem_female else R.string.star_badge_cd_emblem)

    Dialog(
        onDismissRequest = triggerDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        CompositionLocalProvider(LocalLiquidBackdrop provides null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp, vertical = 20.dp)
                    .widthIn(max = 420.dp)
                    .onSizeChanged { cardHeightPx = it.height.toFloat() }
                    .semantics {
                        this[BadgeTiltXKey] = effectiveTiltX()
                        this[BadgeTiltYKey] = effectiveTiltY()
                    }
                    .graphicsLayer {
                        alpha = enterAlpha.value
                        scaleX = enterScale.value
                        scaleY = enterScale.value
                        translationY = exitShiftDp.value.dp.toPx()
                        rotationX = effectiveTiltX() + exitTiltX.value
                        rotationY = effectiveTiltY()
                        cameraDistance = 14f * density
                    }
                    // Observe on Initial pass so verticalScroll or child tiles never swallow drag-to-rotate.
                    // Pure taps (movement < touchSlop) pass through untouched so the Close button works reliably.
                    .pointerInput(Unit) {
                        val dragSlop = viewConfiguration.touchSlop * 0.65f
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                            springReturnJob[0]?.cancel()
                            val downPos = down.position
                            var totalDx = 0f
                            var totalDy = 0f
                            var lastPos = downPos
                            var capturedForTilt = false
                            var yieldedToScroll = false
                            try {
                                while (true) {
                                    val event = awaitPointerEvent(PointerEventPass.Initial)
                                    val activeChange = event.changes.firstOrNull { it.id == down.id }
                                        ?: event.changes.firstOrNull()
                                        ?: break
                                    if (!activeChange.pressed) {
                                        if (capturedForTilt) {
                                            activeChange.consume()
                                        }
                                        break
                                    }
                                    val delta = activeChange.position - lastPos
                                    lastPos = activeChange.position
                                    totalDx += delta.x
                                    totalDy += delta.y

                                    if (!capturedForTilt && !yieldedToScroll) {
                                        val dist = hypot(totalDx, totalDy)
                                        if (dist >= dragSlop) {
                                            val canScroll = scrollState.maxValue > 0
                                            val inEmblemZone = cardHeightPx <= 0f || downPos.y <= cardHeightPx * 0.56f
                                            val tiltPreferred = !canScroll || inEmblemZone || abs(totalDx) >= abs(totalDy) * 0.65f
                                            if (tiltPreferred) {
                                                capturedForTilt = true
                                                isDragging = 1
                                                activeChange.consume()
                                                val nextY = (dragTiltY.floatValue + totalDx * BADGE_DRAG_SENSITIVITY)
                                                    .coerceIn(-BADGE_DRAG_MAX_TILT_DEG, BADGE_DRAG_MAX_TILT_DEG)
                                                val nextX = (dragTiltX.floatValue - totalDy * BADGE_DRAG_SENSITIVITY)
                                                    .coerceIn(-BADGE_DRAG_MAX_TILT_DEG, BADGE_DRAG_MAX_TILT_DEG)
                                                dragTiltY.floatValue = nextY
                                                dragTiltX.floatValue = nextX
                                            } else {
                                                yieldedToScroll = true
                                            }
                                        }
                                    } else if (capturedForTilt) {
                                        activeChange.consume()
                                        val nextY = (dragTiltY.floatValue + delta.x * BADGE_DRAG_SENSITIVITY)
                                            .coerceIn(-BADGE_DRAG_MAX_TILT_DEG, BADGE_DRAG_MAX_TILT_DEG)
                                        val nextX = (dragTiltX.floatValue - delta.y * BADGE_DRAG_SENSITIVITY)
                                            .coerceIn(-BADGE_DRAG_MAX_TILT_DEG, BADGE_DRAG_MAX_TILT_DEG)
                                        dragTiltY.floatValue = nextY
                                        dragTiltX.floatValue = nextX
                                    }
                                }
                            } finally {
                                isDragging = 0
                                val startX = dragTiltX.floatValue
                                val startY = dragTiltY.floatValue
                                if (abs(startX) > 0.01f || abs(startY) > 0.01f) {
                                    springReturnJob[0] = scope.launch {
                                        val returnSpec = spring<Float>(
                                            dampingRatio = 0.60f,
                                            stiffness = Spring.StiffnessMediumLow
                                        )
                                        coroutineScope {
                                            launch {
                                                animate(startX, 0f, animationSpec = returnSpec) { value, _ ->
                                                    dragTiltX.floatValue = value
                                                }
                                            }
                                            launch {
                                                animate(startY, 0f, animationSpec = returnSpec) { value, _ ->
                                                    dragTiltY.floatValue = value
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    .clip(cardShape)
                    .background(
                        Brush.verticalGradient(
                            0.0f to if (isFemale) SakuraBadgeNightTop else NightSkyTop,
                            0.52f to if (isFemale) SakuraBadgeNightMid else NightSkyMid,
                            1.0f to if (isFemale) SakuraBadgeNightBottom else NightSkyBottom
                        )
                    )
                    .border(
                        width = 1.dp,
                        brush = Brush.linearGradient(
                            0.0f to tierAccent.copy(alpha = 0.58f),
                            0.45f to Color.White.copy(alpha = 0.24f),
                            1.0f to (if (isFemale) SakuraStarRose else StarIndigo).copy(alpha = 0.44f)
                        ),
                        shape = cardShape
                    )
                    .testTag("star_badge_card")
            ) {
                // Full-card subtle starfield + interactive specular sheen driven by drag & gyro parallax
                Canvas(modifier = Modifier.matchParentSize()) {
                    val tx = effectiveTiltX()
                    val ty = effectiveTiltY()
                    val twinklePhase = twinklePhaseState.value
                    val shiftX = ty * 2.2.dp.toPx()
                    val shiftY = -tx * 2.2.dp.toPx()
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(tierAccent.copy(alpha = 0.20f), Color.Transparent),
                            center = Offset(size.width * 0.5f + shiftX, size.height * 0.23f + shiftY),
                            radius = size.width * 0.72f
                        )
                    )
                    for (star in BADGE_STAR_SEEDS) {
                        val px = ((star.nx * size.width) + shiftX * star.depth * 0.35f + size.width) % size.width
                        val py = ((star.ny * size.height) + shiftY * star.depth * 0.35f + size.height) % size.height
                        val tw = 0.42f + 0.58f * (0.5f + 0.5f * sin(twinklePhase * star.speed + star.phase))
                        val tint = when (star.tintIndex) {
                            0 -> if (isFemale) SakuraStarPearl else StarWhite
                            1 -> if (isFemale) SakuraStarBlush else StarIce
                            2 -> tierAccent
                            else -> StarGold
                        }
                        if (star.isDiamond) {
                            drawFourPointStar(
                                path = starPath,
                                center = Offset(px, py),
                                outerRadius = star.radiusDp.dp.toPx() * (0.85f + 0.25f * tw),
                                color = tint.copy(alpha = 0.65f * tw)
                            )
                        } else {
                            drawCircle(
                                color = tint.copy(alpha = 0.58f * tw),
                                radius = star.radiusDp.dp.toPx(),
                                center = Offset(px, py)
                            )
                        }
                    }
                    // Diagonal specular glass sheen swept by tilt
                    val sheenOffset = (ty / BADGE_COMBINED_MAX_TILT_DEG) * size.width * 0.30f
                    drawRect(
                        brush = Brush.linearGradient(
                            0.0f to Color.Transparent,
                            0.44f to Color.Transparent,
                            0.50f to Color.White.copy(alpha = 0.09f),
                            0.56f to Color.Transparent,
                            1.0f to Color.Transparent,
                            start = Offset(sheenOffset - size.width * 0.3f, 0f),
                            end = Offset(size.width + sheenOffset + size.width * 0.2f, size.height)
                        )
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(scrollState)
                        .padding(horizontal = 22.dp, vertical = 22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Eyebrow pill
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color.White.copy(alpha = 0.08f))
                            .border(0.75.dp, tierAccent.copy(alpha = 0.42f), RoundedCornerShape(999.dp))
                            .padding(horizontal = 12.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = stringResource(if (isFemale) R.string.star_badge_eyebrow_female else R.string.star_badge_eyebrow),
                            style = MonoReadoutStyle.copy(
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 1.2.sp
                            ),
                            color = tierAccent
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Celestial star-track emblem canvas (reads animated/tilt state strictly in draw phase)
                    StarTrackEmblem(
                        tierLevel = summary.tier.level,
                        tierAccent = tierAccent,
                        slowPhaseProvider = { slowPhaseState.value },
                        twinklePhaseProvider = { twinklePhaseState.value },
                        tiltXProvider = effectiveTiltX,
                        tiltYProvider = effectiveTiltY,
                        planePath = planePath,
                        starPath = starPath,
                        isFemale = isFemale,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(176.dp)
                            .semantics { contentDescription = emblemCd }
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    // Captain callsign
                    Text(
                        text = displayCaptain,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = (if (isFemale) SakuraStarBlush else StarIce).copy(alpha = 0.94f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Spacer(modifier = Modifier.height(2.dp))

                    // Rank title
                    Text(
                        text = stringResource(summary.tier.titleResFor(gender)),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (isFemale) SakuraStarPearl else StarWhite,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    Text(
                        text = stringResource(summary.tier.subtitleResFor(gender)),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isFemale) SakuraBadgeMuted else NightMuted,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    // 5-star rank indicator row
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        for (starIdx in 1..5) {
                            val lit = summary.tier.level >= starIdx
                            Canvas(modifier = Modifier.size(16.dp)) {
                                drawFourPointStar(
                                    path = starPath,
                                    center = Offset(size.width / 2f, size.height / 2f),
                                    outerRadius = if (lit) 7.2.dp.toPx() else 5.2.dp.toPx(),
                                    color = if (lit) tierAccent else Color.White.copy(alpha = 0.18f),
                                    innerRatio = if (lit) 0.30f else 0.34f
                                )
                                if (lit) {
                                    drawFourPointStar(
                                        path = starPath,
                                        center = Offset(size.width / 2f, size.height / 2f),
                                        outerRadius = 3.4.dp.toPx(),
                                        color = StarWhite.copy(alpha = 0.92f),
                                        innerRatio = 0.32f
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Slim progress track toward the next celestial rank
                    val progressLabel = if (summary.nextTier != null) {
                        stringResource(
                            R.string.star_badge_progress_fmt,
                            stringResource(summary.nextTier.titleResFor(gender)),
                            summary.flightsToNext
                        )
                    } else {
                        stringResource(if (isFemale) R.string.star_badge_progress_max_female else R.string.star_badge_progress_max)
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color.White.copy(alpha = 0.10f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(summary.progressToNext.coerceIn(0.03f, 1f))
                                .height(5.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(
                                    Brush.horizontalGradient(
                                        colors = listOf(tierAccent.copy(alpha = 0.75f), StarWhite)
                                    )
                                )
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = progressLabel,
                        style = MonoReadoutStyle.copy(fontSize = 11.sp),
                        color = if (isFemale) SakuraBadgeDim else NightDim
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    // 2x2 real stats grid
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            BadgeStatTile(
                                label = stringResource(if (isFemale) R.string.star_badge_stat_total_female else R.string.star_badge_stat_total),
                                value = stringResource(R.string.star_badge_unit_flights, summary.totalFlights),
                                accent = tierAccent,
                                isFemale = isFemale,
                                modifier = Modifier.weight(1f)
                            )
                            BadgeStatTile(
                                label = stringResource(R.string.star_badge_stat_calm),
                                value = stringResource(R.string.star_badge_unit_days, summary.longestCalmDays),
                                accent = StarMint,
                                isFemale = isFemale,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            BadgeStatTile(
                                label = stringResource(if (isFemale) R.string.star_badge_stat_favorites_female else R.string.star_badge_stat_favorites),
                                value = stringResource(R.string.star_badge_unit_flights, summary.favoriteCount),
                                accent = StarGold,
                                isFemale = isFemale,
                                modifier = Modifier.weight(1f)
                            )
                            BadgeStatTile(
                                label = stringResource(if (isFemale) R.string.star_badge_stat_first_female else R.string.star_badge_stat_first),
                                value = firstFlightText,
                                accent = if (isFemale) SakuraStarBlush else StarIce,
                                isFemale = isFemale,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Text(
                        text = stringResource(mottoRes),
                        style = MaterialTheme.typography.bodySmall,
                        color = (if (isFemale) SakuraBadgeMuted else NightMuted).copy(alpha = 0.88f),
                        textAlign = TextAlign.Center,
                        lineHeight = 19.sp
                    )

                    Spacer(modifier = Modifier.height(18.dp))

                    LiquidGlassButton(
                        onClick = triggerDismiss,
                        enabled = !isDismissing,
                        shape = RoundedCornerShape(999.dp),
                        tier = LiquidGlassTier.BAR,
                        tint = Color.White.copy(alpha = 0.14f),
                        borderColor = tierAccent.copy(alpha = 0.45f),
                        contentColor = StarWhite,
                        rippleColor = tierAccent,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("star_badge_close_button")
                    ) {
                        Text(
                            text = stringResource(R.string.star_badge_close),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = StarWhite
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StarTrackEmblem(
    tierLevel: Int,
    tierAccent: Color,
    slowPhaseProvider: () -> Float,
    twinklePhaseProvider: () -> Float,
    tiltXProvider: () -> Float,
    tiltYProvider: () -> Float,
    planePath: Path,
    starPath: Path,
    isFemale: Boolean = false,
    modifier: Modifier = Modifier
) {
    val dashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f) }
    val innerDash = remember { PathEffect.dashPathEffect(floatArrayOf(5f, 8f), 0f) }
    Canvas(modifier = modifier) {
        val slowPhase = slowPhaseProvider()
        val twinklePhase = twinklePhaseProvider()
        val tiltXDeg = tiltXProvider()
        val tiltYDeg = tiltYProvider()
        val center = Offset(
            x = size.width / 2f + tiltYDeg * 1.4.dp.toPx(),
            y = size.height / 2f - tiltXDeg * 1.4.dp.toPx()
        )
        val outerR = (size.minDimension / 2f) - 10.dp.toPx()
        val midR = outerR * 0.72f
        val innerR = outerR * 0.44f

        // Deep glowing core aura
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    tierAccent.copy(alpha = 0.34f),
                    (if (isFemale) SakuraStarRose else StarIndigo).copy(alpha = 0.16f),
                    Color.Transparent
                ),
                center = center,
                radius = outerR * 1.15f
            ),
            radius = outerR * 1.15f,
            center = center
        )

        // 36 precision compass ticks around the outer dial
        for (i in 0 until 36) {
            val deg = i * 10f + slowPhase * 360f * 0.25f
            val rad = Math.toRadians(deg.toDouble())
            val isMajor = i % 9 == 0
            val len = if (isMajor) 7.dp.toPx() else 3.2.dp.toPx()
            val startR = outerR - len
            val sx = center.x + cos(rad).toFloat() * startR
            val sy = center.y + sin(rad).toFloat() * startR
            val ex = center.x + cos(rad).toFloat() * outerR
            val ey = center.y + sin(rad).toFloat() * outerR
            drawLine(
                color = if (isMajor) StarWhite.copy(alpha = 0.62f) else Color.White.copy(alpha = 0.22f),
                start = Offset(sx, sy),
                end = Offset(ex, ey),
                strokeWidth = if (isMajor) 1.5.dp.toPx() else 0.9.dp.toPx(),
                cap = StrokeCap.Round
            )
        }

        // Dual counter-rotating dashed orbital rings
        rotate(degrees = slowPhase * 360f, pivot = center) {
            drawCircle(
                color = Color.White.copy(alpha = 0.22f),
                radius = midR,
                center = center,
                style = Stroke(width = 1.dp.toPx(), pathEffect = dashEffect)
            )
        }
        rotate(degrees = -slowPhase * 360f * 1.4f, pivot = center) {
            drawCircle(
                color = tierAccent.copy(alpha = 0.34f),
                radius = innerR,
                center = center,
                style = Stroke(width = 1.1.dp.toPx(), pathEffect = innerDash)
            )
        }

        // Tier-scaled glowing star-track arcs
        val arcCount = (tierLevel + 1).coerceIn(1, 5)
        for (a in 0 until arcCount) {
            val startAngle = a * (360f / arcCount) + slowPhase * 360f * (if (a % 2 == 0) 1f else -1f)
            val sweep = 52f + tierLevel * 10f
            val r = if (a % 2 == 0) outerR * 0.86f else midR * 0.86f
            drawArc(
                brush = Brush.sweepGradient(
                    0.0f to Color.Transparent,
                    0.5f to tierAccent.copy(alpha = 0.72f),
                    1.0f to StarWhite.copy(alpha = 0.92f)
                ),
                startAngle = startAngle,
                sweepAngle = sweep,
                useCenter = false,
                topLeft = Offset(center.x - r, center.y - r),
                size = Size(r * 2f, r * 2f),
                style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }

        // Tilted elliptical orbit path with 3 luminous beads
        val tiltRad = -0.36f
        val ex = outerR * 1.04f
        val ey = outerR * 0.44f
        rotate(degrees = Math.toDegrees(tiltRad.toDouble()).toFloat(), pivot = center) {
            drawOval(
                color = (if (isFemale) SakuraStarBlush else StarIce).copy(alpha = 0.24f),
                topLeft = Offset(center.x - ex, center.y - ey),
                size = Size(ex * 2f, ey * 2f),
                style = Stroke(width = 1.dp.toPx())
            )
            for (b in 0 until 3) {
                val theta = slowPhase * TWO_PI_F * (1f + b * 0.25f) + b * (TWO_PI_F / 3f)
                val bx = center.x + cos(theta) * ex
                val by = center.y + sin(theta) * ey
                val pulse = 0.75f + 0.25f * sin(twinklePhase + b * 2f)
                drawFourPointStar(
                    path = starPath,
                    center = Offset(bx, by),
                    outerRadius = (4.8.dp.toPx() + b * 0.6.dp.toPx()) * pulse,
                    color = if (b == 0) StarGold else tierAccent
                )
                drawCircle(
                    color = StarWhite,
                    radius = 1.6.dp.toPx(),
                    center = Offset(bx, by)
                )
            }
        }

        // Central frosted emblem disc + gently hovering origami paper plane
        val hoverY = sin(twinklePhase) * 2.2.dp.toPx()
        val planeCenter = Offset(center.x, center.y + hoverY)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color.White.copy(alpha = 0.16f), tierAccent.copy(alpha = 0.08f)),
                center = center,
                radius = innerR * 0.86f
            ),
            radius = innerR * 0.86f,
            center = center
        )
        drawCircle(
            color = tierAccent.copy(alpha = 0.50f),
            radius = innerR * 0.86f,
            center = center,
            style = Stroke(width = 1.dp.toPx())
        )
        if (isFemale) {
            drawVectorExcavator(
                center = Offset(center.x - 4.dp.toPx(), planeCenter.y + 4.dp.toPx()),
                scalePx = 38.dp.toPx(),
                boomAngleDeg = -36f + sin(twinklePhase) * 6f,
                stickAngleDeg = 64f - sin(twinklePhase * 0.7f) * 8f,
                bucketAngleDeg = 52f + sin(twinklePhase) * 6f,
                beaconGlow = 0.6f + 0.4f * sin(twinklePhase),
                path = planePath
            )
        } else {
            drawOrigamiPlane(
                path = planePath,
                center = planeCenter,
                sizePx = 28.dp.toPx(),
                angleDeg = -34f + sin(twinklePhase * 0.5f) * 4f,
                topWingColor = StarWhite,
                bottomWingColor = tierAccent,
                creaseColor = StarCyan
            )
        }
    }
}

@Composable
private fun BadgeStatTile(
    label: String,
    value: String,
    accent: Color,
    isFemale: Boolean = false,
    modifier: Modifier = Modifier
) {
    val tileShape = remember { RoundedCornerShape(16.dp) }
    Column(
        modifier = modifier
            .clip(tileShape)
            .background(Color.White.copy(alpha = 0.07f))
            .border(0.75.dp, accent.copy(alpha = 0.24f), tileShape)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.Start
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (isFemale) SakuraBadgeDim else NightDim,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = value,
            style = MonoReadoutStyle.copy(
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Bold
            ),
            color = StarWhite,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
