package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationEndReason
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.util.RocketHaptics
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

val DissolveProgressKey = SemanticsPropertyKey<Float>("DissolveProgress")

private data class DissolveParticle(
    val nx: Float,
    val ny: Float,
    val spawnT: Float,
    val life: Float,
    val driftXDp: Float,
    val driftYDp: Float,
    val sizeDp: Float,
    val flutterFreq: Float,
    val flutterPhase: Float,
    val flutterAmpDp: Float,
    val isDiamond: Boolean,
    val colorSlot: Int
)

private fun buildDissolveParticles(seed: Int, count: Int = 132): List<DissolveParticle> {
    val rng = Random(seed)
    return List(count) {
        val nx = rng.nextFloat()
        val ny = rng.nextFloat()
        // Align particle emergence strictly with the slender slanted card scan front.
        val sweepCoord = (nx + (ny - 0.5f) * 0.04f).coerceIn(0f, 1f)
        val spawnT = (0.06f + sweepCoord * 0.64f + (rng.nextFloat() - 0.5f) * 0.045f)
            .coerceIn(0.03f, 0.74f)
        val maxLife = (0.99f - spawnT).coerceAtLeast(0.22f)
        val life = (0.26f + rng.nextFloat() * 0.18f).coerceAtMost(maxLife)
        val isAccentSpark = rng.nextFloat() < 0.30f
        DissolveParticle(
            nx = nx,
            ny = ny,
            spawnT = spawnT,
            life = life,
            driftXDp = 18f + rng.nextFloat() * 52f,
            driftYDp = -(14f + rng.nextFloat() * 48f),
            sizeDp = if (isAccentSpark) 1.5f + rng.nextFloat() * 2.2f else 1.1f + rng.nextFloat() * 2.5f,
            flutterFreq = 2.0f + rng.nextFloat() * 3.0f,
            flutterPhase = rng.nextFloat() * (2f * PI.toFloat()),
            flutterAmpDp = 2.8f + rng.nextFloat() * 7.2f,
            isDiamond = isAccentSpark && rng.nextFloat() < 0.72f,
            colorSlot = when {
                isAccentSpark && rng.nextFloat() < 0.45f -> 2
                rng.nextFloat() < 0.38f -> 0
                rng.nextFloat() < 0.66f -> 1
                else -> 3
            }
        )
    }
}

private fun smoothStep(edge0: Float, edge1: Float, x: Float): Float {
    val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

/**
 * Wraps a list card and plays a ~2-second diagonal disintegration dissolve while held:
 * - Escalating yet overall gentle tremor (visual + physical tactile pulses)
 * - Slender luminous scan beam strictly clipped inside the card's rounded-rectangle bounds
 * - Smooth reverse-playback rewind if released before completion
 * - Persistent composition hierarchy so child pointer gestures are never torn down mid-hold
 */
@Composable
fun DissolvingRecordContainer(
    seedKey: String,
    isDissolving: Boolean,
    onDissolveFinished: () -> Unit,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 18.dp,
    isFavorite: Boolean = false,
    accentPrimary: Color = MaterialTheme.colorScheme.primary,
    accentSecondary: Color = MaterialTheme.colorScheme.secondary,
    accentHighlight: Color = MaterialTheme.colorScheme.tertiary,
    inkColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    durationMillis: Int = 2000,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val currentOnFinished by rememberUpdatedState(onDissolveFinished)
    val progressAnim = remember(seedKey) { Animatable(0f) }
    var holdCompleted by remember(seedKey) { mutableStateOf(false) }
    val particles = remember(seedKey) { buildDissolveParticles(seedKey.hashCode()) }
    val diamondPath = remember { Path() }
    val cardShape = remember(cornerRadius) { RoundedCornerShape(cornerRadius) }

    // Smooth tremor envelope so shake settles immediately & calmly when finger lifts to rewind.
    val tremorWeight by animateFloatAsState(
        targetValue = if (isDissolving) 1f else 0f,
        animationSpec = tween(durationMillis = if (isDissolving) 120 else 140),
        label = "dissolve_tremor_weight"
    )

    LaunchedEffect(isDissolving, seedKey) {
        if (isDissolving) {
            holdCompleted = false
            val current = progressAnim.value.coerceIn(0f, 1f)
            val remainingMs = ((1f - current) * durationMillis).roundToInt().coerceAtLeast(1)
            val result = progressAnim.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = remainingMs, easing = LinearEasing)
            )
            if (result.endReason == AnimationEndReason.Finished) {
                holdCompleted = true
                currentOnFinished()
            }
        } else if (!holdCompleted) {
            val current = progressAnim.value.coerceIn(0f, 1f)
            if (current > 0.002f) {
                val rewindMs = (current * 950f).roundToInt().coerceIn(150, 950)
                progressAnim.animateTo(
                    targetValue = 0f,
                    animationSpec = tween(durationMillis = rewindMs, easing = LinearEasing)
                )
            } else {
                progressAnim.snapTo(0f)
            }
        }
    }

    // Gentle, escalating micro-haptic pulses while holding to dissolve; stops immediately on release.
    LaunchedEffect(isDissolving, seedKey) {
        if (isDissolving) {
            try {
                while (isActive) {
                    val p = progressAnim.value.coerceIn(0f, 1f)
                    if (p >= 0.992f || holdCompleted) break
                    val nextDelay = RocketHaptics.pulseGentleDissolve(context, p)
                    delay(nextDelay)
                }
            } finally {
                RocketHaptics.cancel(context)
            }
        } else {
            RocketHaptics.cancel(context)
        }
    }

    // Single stable composition tree prevents pointerInput detachment when dissolve begins or rewinds.
    Box(
        modifier = modifier
            .fillMaxWidth()
            .testTag("dissolve_container_$seedKey")
            .semantics { set(DissolveProgressKey, progressAnim.value) }
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    val p = progressAnim.value
                    if (p > 0.001f || tremorWeight > 0.001f) {
                        compositingStrategy = CompositingStrategy.Offscreen
                        val lift = sin((p / 0.14f).coerceIn(0f, 1f) * PI.toFloat()) * 0.012f
                        val settle = smoothStep(0.14f, 0.92f, p)
                        val s = (1f + lift) - settle * 0.030f
                        scaleX = s
                        scaleY = s

                        // Gradually intensifying yet overall gentle harmonic tremor
                        val ramp = smoothStep(0.02f, 0.88f, p).pow(1.25f) *
                            (1f - smoothStep(0.86f, 0.99f, p) * 0.45f) *
                            tremorWeight
                        val phase = p * 2f * PI.toFloat() * 26f
                        val waveX = sin(phase) * 0.66f + sin(phase * 1.63f + 0.8f) * 0.34f
                        val waveY = cos(phase * 1.29f + 0.3f) * 0.62f + sin(phase * 2.11f) * 0.38f
                        translationX = waveX * 1.35.dp.toPx() * ramp
                        translationY = (waveY * 0.78.dp.toPx() * ramp) - 6.dp.toPx() * settle
                        rotationZ = (waveX * 0.72f + waveY * 0.28f) * 0.38f * ramp
                    } else {
                        compositingStrategy = CompositingStrategy.Auto
                        scaleX = 1f
                        scaleY = 1f
                        translationX = 0f
                        translationY = 0f
                        rotationZ = 0f
                    }
                }
                .clip(cardShape)
                .drawWithContent {
                    val p = progressAnim.value
                    if (p <= 0.001f) {
                        drawContent()
                        return@drawWithContent
                    }
                    val tailFade = 1f - smoothStep(0.78f, 0.95f, p)
                    if (tailFade <= 0.004f) return@drawWithContent

                    drawContent()

                    val w = size.width
                    val h = size.height
                    val slantPx = h * 0.14f
                    val frontX = (-0.10f + smoothStep(0.02f, 0.84f, p) * 1.20f) * w

                    // Unit normal perpendicular to the slanted disintegration line
                    val len = hypot(h.toDouble(), slantPx.toDouble()).toFloat().coerceAtLeast(1f)
                    val nx = h / len
                    val ny = slantPx / len

                    // 1. Crisp slanted erosion mask (transparent left -> intact card right)
                    val maskHalfPx = 14.dp.toPx()
                    val maskBrush = Brush.linearGradient(
                        0.0f to Color.Transparent,
                        0.20f to Color.Transparent,
                        0.80f to Color.Black.copy(alpha = tailFade),
                        1.0f to Color.Black.copy(alpha = tailFade),
                        start = Offset(frontX - nx * maskHalfPx, h * 0.5f - ny * maskHalfPx),
                        end = Offset(frontX + nx * maskHalfPx, h * 0.5f + ny * maskHalfPx)
                    )
                    drawRect(brush = maskBrush, blendMode = BlendMode.DstIn)

                    // 2. Slender luminous scan streak drawn strictly onto intact rounded card alpha
                    val edgeStrength = sin(smoothStep(0.01f, 0.10f, p) * PI.toFloat() * 0.5f) *
                        (1f - smoothStep(0.74f, 0.90f, p))
                    if (edgeStrength > 0.01f) {
                        val rimColor = if (isFavorite) {
                            lerp(accentHighlight, accentPrimary, 0.35f)
                        } else {
                            lerp(accentPrimary, accentSecondary, 0.40f)
                        }
                        val beamCenterX = frontX + nx * 1.8.dp.toPx()
                        val beamCenterY = h * 0.5f + ny * 1.8.dp.toPx()
                        val scanHalfPx = 4.5.dp.toPx()
                        val rimBrush = Brush.linearGradient(
                            0.0f to Color.Transparent,
                            0.28f to rimColor.copy(alpha = 0.22f * edgeStrength),
                            0.50f to lerp(rimColor, Color.White, 0.65f).copy(alpha = 0.78f * edgeStrength),
                            0.72f to accentSecondary.copy(alpha = 0.18f * edgeStrength),
                            1.0f to Color.Transparent,
                            start = Offset(beamCenterX - nx * scanHalfPx, beamCenterY - ny * scanHalfPx),
                            end = Offset(beamCenterX + nx * scanHalfPx, beamCenterY + ny * scanHalfPx)
                        )
                        drawRect(brush = rimBrush, blendMode = BlendMode.SrcAtop)
                    }
                }
        ) {
            content()
        }

        // Unclipped drifting stardust motes & sparks only (no wide glow block over surrounding space).
        Canvas(modifier = Modifier.matchParentSize()) {
            val p = progressAnim.value
            if (p <= 0.005f || p >= 1f) return@Canvas

            val w = size.width
            val h = size.height
            val primaryTone = if (isFavorite) accentHighlight else accentPrimary
            val secondaryTone = accentSecondary
            val highlightTone = lerp(if (isFavorite) accentHighlight else accentPrimary, Color.White, 0.45f)

            for (i in particles.indices) {
                val pt = particles[i]
                val u = (p - pt.spawnT) / pt.life
                if (u <= 0f || u >= 1f) continue

                val easeOut = 1f - (1f - u) * (1f - u)
                val alpha = smoothStep(0f, 0.12f, u) * (1f - smoothStep(0.32f, 1f, u))
                if (alpha <= 0.01f) continue

                val flutterX = sin(u * pt.flutterFreq * PI.toFloat() + pt.flutterPhase) * pt.flutterAmpDp.dp.toPx() * u
                val flutterY = cos(u * pt.flutterFreq * PI.toFloat() * 0.8f + pt.flutterPhase) * (pt.flutterAmpDp * 0.65f).dp.toPx() * u

                val px = pt.nx * w + pt.driftXDp.dp.toPx() * easeOut + flutterX
                val py = pt.ny * h + pt.driftYDp.dp.toPx() * easeOut + flutterY
                val radius = pt.sizeDp.dp.toPx() * (1f - u * 0.52f) * (0.78f + 0.35f * smoothStep(0f, 0.18f, u))

                val baseColor = when (pt.colorSlot) {
                    0 -> primaryTone
                    1 -> secondaryTone
                    2 -> highlightTone
                    else -> inkColor
                }

                if (pt.colorSlot != 3) {
                    drawCircle(
                        color = baseColor.copy(alpha = alpha * 0.28f),
                        radius = radius * 2.2f,
                        center = Offset(px, py)
                    )
                }

                if (pt.isDiamond) {
                    val r = radius * 1.38f
                    diamondPath.reset()
                    diamondPath.moveTo(px, py - r)
                    diamondPath.lineTo(px + r * 0.68f, py)
                    diamondPath.lineTo(px, py + r)
                    diamondPath.lineTo(px - r * 0.68f, py)
                    diamondPath.close()
                    drawPath(
                        path = diamondPath,
                        color = baseColor.copy(alpha = alpha * 0.92f)
                    )
                } else {
                    drawCircle(
                        color = baseColor.copy(alpha = alpha * (if (pt.colorSlot == 3) 0.52f else 0.88f)),
                        radius = radius,
                        center = Offset(px, py)
                    )
                }
            }
        }
    }
}
