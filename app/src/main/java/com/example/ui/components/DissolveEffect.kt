package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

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
        // Match the slanted left-to-right sweep front so motes peel straight off the dissolving edge.
        val sweepCoord = (nx * 0.78f + (1f - ny) * 0.14f).coerceIn(0f, 1f)
        val spawnT = (0.04f + sweepCoord * 0.64f + (rng.nextFloat() - 0.5f) * 0.055f)
            .coerceIn(0.02f, 0.72f)
        val maxLife = (0.99f - spawnT).coerceAtLeast(0.22f)
        val life = (0.26f + rng.nextFloat() * 0.18f).coerceAtMost(maxLife)
        val isAccentSpark = rng.nextFloat() < 0.30f
        DissolveParticle(
            nx = nx,
            ny = ny,
            spawnT = spawnT,
            life = life,
            driftXDp = 20f + rng.nextFloat() * 58f,
            driftYDp = -(16f + rng.nextFloat() * 56f),
            sizeDp = if (isAccentSpark) 1.6f + rng.nextFloat() * 2.4f else 1.2f + rng.nextFloat() * 2.8f,
            flutterFreq = 2.0f + rng.nextFloat() * 3.0f,
            flutterPhase = rng.nextFloat() * (2f * PI.toFloat()),
            flutterAmpDp = 3f + rng.nextFloat() * 8f,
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
 * Wraps a list card and plays a graceful ~2-second diagonal disintegration dissolve
 * with a luminous sweeping erosion edge and drifting unclipped stardust motes.
 * Uses zero offscreen compositing overhead when [isDissolving] is false.
 */
@Composable
fun DissolvingRecordContainer(
    seedKey: String,
    isDissolving: Boolean,
    onDissolveFinished: () -> Unit,
    modifier: Modifier = Modifier,
    isFavorite: Boolean = false,
    accentPrimary: Color = MaterialTheme.colorScheme.primary,
    accentSecondary: Color = MaterialTheme.colorScheme.secondary,
    accentHighlight: Color = MaterialTheme.colorScheme.tertiary,
    inkColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    durationMillis: Int = 2000,
    content: @Composable () -> Unit
) {
    val currentOnFinished by rememberUpdatedState(onDissolveFinished)
    val progressAnim = remember(seedKey) { Animatable(0f) }
    val particles = remember(seedKey) { buildDissolveParticles(seedKey.hashCode()) }
    val diamondPath = remember { Path() }

    LaunchedEffect(isDissolving, seedKey) {
        if (isDissolving) {
            progressAnim.snapTo(0f)
            progressAnim.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = durationMillis, easing = LinearEasing)
            )
            currentOnFinished()
        } else {
            progressAnim.snapTo(0f)
        }
    }

    val activeDissolve = isDissolving || progressAnim.value > 0f
    if (!activeDissolve) {
        Box(modifier = modifier.fillMaxWidth()) {
            content()
        }
        return
    }

    Box(modifier = modifier.fillMaxWidth()) {
        // Offscreen-masked card content with sweeping diagonal fade + luminous erosion rim.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    val p = progressAnim.value
                    compositingStrategy = CompositingStrategy.Offscreen
                    val lift = sin((p / 0.14f).coerceIn(0f, 1f) * PI.toFloat()) * 0.014f
                    val settle = smoothStep(0.14f, 0.92f, p)
                    val s = (1f + lift) - settle * 0.035f
                    scaleX = s
                    scaleY = s
                    translationY = -8.dp.toPx() * settle
                }
                .drawWithContent {
                    val p = progressAnim.value
                    val tailFade = 1f - smoothStep(0.76f, 0.94f, p)
                    if (tailFade <= 0.004f) return@drawWithContent

                    drawContent()

                    val w = size.width
                    val h = size.height
                    // Sweeping tilted gradient front from left to right.
                    val frontNorm = -0.26f + smoothStep(0.02f, 0.84f, p) * 1.54f
                    val band = 0.24f
                    val slantPx = h * 0.18f
                    val startX = (frontNorm - band) * w
                    val endX = (frontNorm + band) * w

                    val maskBrush = Brush.linearGradient(
                        0.0f to Color.Transparent,
                        0.28f to Color.Transparent,
                        0.72f to Color.Black.copy(alpha = tailFade),
                        1.0f to Color.Black.copy(alpha = tailFade),
                        start = Offset(startX, h + slantPx),
                        end = Offset(endX, -slantPx)
                    )
                    drawRect(brush = maskBrush, blendMode = BlendMode.DstIn)

                    // Subtle glowing rim riding strictly across the disintegrating card surface.
                    val edgeStrength = sin(smoothStep(0.01f, 0.12f, p) * PI.toFloat() * 0.5f) *
                        (1f - smoothStep(0.72f, 0.90f, p))
                    if (edgeStrength > 0.01f) {
                        val rimColor = if (isFavorite) {
                            lerp(accentHighlight, accentPrimary, 0.35f)
                        } else {
                            lerp(accentPrimary, accentSecondary, 0.40f)
                        }
                        val rimBrush = Brush.linearGradient(
                            0.0f to Color.Transparent,
                            0.36f to rimColor.copy(alpha = 0.22f * edgeStrength),
                            0.52f to lerp(rimColor, Color.White, 0.48f).copy(alpha = 0.56f * edgeStrength),
                            0.68f to accentSecondary.copy(alpha = 0.18f * edgeStrength),
                            1.0f to Color.Transparent,
                            start = Offset(startX, h + slantPx),
                            end = Offset(endX, -slantPx)
                        )
                        drawRect(brush = rimBrush, blendMode = BlendMode.SrcAtop)
                    }
                }
        ) {
            content()
        }

        // Unclipped drifting dust & luminous spark overlay so motes float naturally past card bounds.
        Canvas(modifier = Modifier.matchParentSize()) {
            val p = progressAnim.value
            if (p <= 0.005f || p >= 1f) return@Canvas

            val w = size.width
            val h = size.height
            val primaryTone = if (isFavorite) accentHighlight else accentPrimary
            val secondaryTone = accentSecondary
            val highlightTone = lerp(if (isFavorite) accentHighlight else accentPrimary, Color.White, 0.45f)

            // Faint glowing vertical-diagonal wisp trailing the disintegration line.
            val frontNorm = -0.26f + smoothStep(0.02f, 0.84f, p) * 1.54f
            val wispAlpha = sin(smoothStep(0.02f, 0.14f, p) * PI.toFloat() * 0.5f) *
                (1f - smoothStep(0.68f, 0.88f, p)) * 0.18f
            if (wispAlpha > 0.005f && frontNorm in -0.05f..1.05f) {
                val wx = frontNorm * w
                drawRect(
                    brush = Brush.horizontalGradient(
                        0.0f to Color.Transparent,
                        0.5f to primaryTone.copy(alpha = wispAlpha),
                        1.0f to Color.Transparent,
                        startX = wx - 28.dp.toPx(),
                        endX = wx + 22.dp.toPx()
                    ),
                    topLeft = Offset(wx - 28.dp.toPx(), -6.dp.toPx()),
                    size = androidx.compose.ui.geometry.Size(50.dp.toPx(), h + 12.dp.toPx())
                )
            }

            for (i in particles.indices) {
                val pt = particles[i]
                val u = (p - pt.spawnT) / pt.life
                if (u <= 0f || u >= 1f) continue

                // Fast bright emergence, slow buoyant drift & graceful fade-out.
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
                        radius = radius * 2.35f,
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
