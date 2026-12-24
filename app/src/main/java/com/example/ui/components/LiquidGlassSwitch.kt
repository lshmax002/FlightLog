package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalFlightLogColors
import kotlin.math.PI
import kotlin.math.sin

private val SwitchTrackWidth = 58.dp
private val SwitchTrackHeight = 32.dp
private val SwitchThumbPadding = 3.dp
private val SwitchThumbRestSize = 26.dp

/**
 * Tactile liquid-glass toggle switch matching the app's optical glass language.
 *
 * Features a frosted live-backdrop capsule track with a luminous sweeping active fill,
 * subtle inner Fresnel meniscus highlights, and an elastic crystal-glass thumb that
 * stretches into a translucent droplet while pressed, dragged, or gliding between states.
 *
 * All animated values are read strictly inside draw/graphicsLayer phases for silky
 * 60/120Hz performance, with no square-inside-rounded ripple artifacts and a guaranteed
 * 48.dp minimum interactive touch target.
 */
@Composable
fun LiquidGlassSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() }
) {
    val isDark = LocalFlightLogColors.current.isDark
    val primary = MaterialTheme.colorScheme.primary
    val secondary = LocalFlightLogColors.current.glowSecondary
    val surfaceVariant = MaterialTheme.colorScheme.surfaceVariant
    val onSurface = MaterialTheme.colorScheme.onSurface
    val density = LocalDensity.current
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl

    val currentChecked by rememberUpdatedState(checked)
    val currentOnCheckedChange by rememberUpdatedState(onCheckedChange)
    val currentEnabled by rememberUpdatedState(enabled)

    val isPressed by interactionSource.collectIsPressedAsState()
    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(if (checked) 1f else 0f) }

    val travelPx = with(density) {
        (SwitchTrackWidth - SwitchThumbPadding * 2 - SwitchThumbRestSize).toPx().coerceAtLeast(1f)
    }

    val targetProgress = when {
        isDragging -> dragFraction
        checked -> 1f
        else -> 0f
    }

    val progressState = animateFloatAsState(
        targetValue = targetProgress,
        animationSpec = if (isDragging) {
            spring(dampingRatio = 0.92f, stiffness = 1_400f)
        } else {
            spring(dampingRatio = 0.70f, stiffness = 360f)
        },
        label = "liquid_switch_progress"
    )

    val pressState = animateFloatAsState(
        targetValue = if ((isPressed || isDragging) && enabled) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.66f, stiffness = 480f),
        label = "liquid_switch_press"
    )

    // Static base glass tint so Modifier.liquidGlass never recomposes during animation
    val baseTrackTint = if (isDark) {
        surfaceVariant.copy(alpha = 0.46f)
    } else {
        onSurface.copy(alpha = 0.08f)
    }
    val baseTrackBorder = if (isDark) {
        Color.White.copy(alpha = 0.16f)
    } else {
        Color.White.copy(alpha = 0.76f)
    }
    val activeAccentEnd = remember(primary, secondary, isDark) {
        lerp(primary, if (isDark) secondary else Color.White, if (isDark) 0.24f else 0.12f)
    }

    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .defaultMinSize(minWidth = SwitchTrackWidth, minHeight = 48.dp)
            .pointerInput(isRtl, travelPx) {
                detectHorizontalDragGestures(
                    onDragStart = {
                        if (!currentEnabled) return@detectHorizontalDragGestures
                        isDragging = true
                        dragFraction = if (currentChecked) 1f else 0f
                    },
                    onDragCancel = {
                        isDragging = false
                    },
                    onDragEnd = {
                        if (!isDragging) return@detectHorizontalDragGestures
                        val desired = dragFraction >= 0.5f
                        isDragging = false
                        if (currentEnabled && desired != currentChecked) {
                            currentOnCheckedChange(desired)
                        }
                    },
                    onHorizontalDrag = { _, dragAmount ->
                        if (!isDragging || !currentEnabled) return@detectHorizontalDragGestures
                        val signedDelta = if (isRtl) -dragAmount else dragAmount
                        dragFraction = (dragFraction + signedDelta / travelPx).coerceIn(0f, 1f)
                    }
                )
            }
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                interactionSource = interactionSource,
                indication = null,
                onValueChange = { next ->
                    if (!isDragging) {
                        onCheckedChange(next)
                    }
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        // Capsule liquid glass track + animated optical fill & thumb
        Box(
            modifier = Modifier
                .size(width = SwitchTrackWidth, height = SwitchTrackHeight)
                .graphicsLayer {
                    val p = pressState.value
                    scaleX = 1f + 0.025f * p
                    scaleY = 1f - 0.015f * p
                    alpha = if (enabled) 1f else 0.45f
                }
                .liquidGlass(
                    shape = CircleShape,
                    tier = LiquidGlassTier.CHIP,
                    tint = baseTrackTint,
                    borderColor = baseTrackBorder,
                    borderWidth = 1.dp
                )
                .clip(CircleShape)
                .drawWithCache {
                    val w = size.width
                    val h = size.height
                    if (w <= 1f || h <= 1f) return@drawWithCache onDrawBehind {}

                    val trackRadius = h * 0.5f
                    val corner = CornerRadius(trackRadius, trackRadius)
                    val trackStrokePx = 1.15.dp.toPx()
                    val halfStroke = trackStrokePx * 0.5f
                    val trackInnerTopLeft = Offset(halfStroke, halfStroke)
                    val trackInnerSize = Size(w - trackStrokePx, h - trackStrokePx)
                    val trackInnerCorner = CornerRadius(trackRadius - halfStroke, trackRadius - halfStroke)
                    val trackStroke = Stroke(width = trackStrokePx)
                    val offGlyphStroke = Stroke(width = 1.4.dp.toPx())
                    val offGlyphRadius = 3.6.dp.toPx()
                    val onGlyphHalfLen = 4.2.dp.toPx()
                    val onGlyphStrokePx = 1.65.dp.toPx()
                    val onGlyphX = if (isRtl) w - 12.5.dp.toPx() else 12.5.dp.toPx()
                    val offGlyphX = if (isRtl) 13.dp.toPx() else w - 13.dp.toPx()
                    val pad = SwitchThumbPadding.toPx()
                    val baseThumb = SwitchThumbRestSize.toPx()
                    val pressStretchPx = 5.8.dp.toPx()
                    val motionStretchPx = 5.2.dp.toPx()
                    val maxStretchPx = 8.2.dp.toPx()
                    val motionSquashPx = 1.1.dp.toPx()
                    val pressSquashPx = 0.8.dp.toPx()
                    val minSquashPx = -1.2.dp.toPx()
                    val maxSquashPx = 1.4.dp.toPx()
                    val clampOvershootPx = 1.5.dp.toPx()
                    val shadowBaseY = 1.4.dp.toPx()
                    val shadowPressY = 0.6.dp.toPx()
                    val thumbRimPx = 1.05.dp.toPx()
                    val halfThumbRim = thumbRimPx * 0.5f
                    val thumbRimStroke = Stroke(width = thumbRimPx)

                    val wellBrush = Brush.verticalGradient(
                        0.0f to Color.Black.copy(alpha = if (isDark) 0.24f else 0.09f),
                        0.34f to Color.Transparent,
                        0.76f to Color.Transparent,
                        1.0f to Color.White.copy(alpha = if (isDark) 0.07f else 0.26f)
                    )
                    val fullFillAlpha = (if (isDark) 0.86f else 0.90f).coerceIn(0f, 0.94f)
                    val fullActiveFillBrush = Brush.horizontalGradient(
                        colors = listOf(
                            primary.copy(alpha = fullFillAlpha),
                            activeAccentEnd.copy(alpha = fullFillAlpha * 0.92f)
                        )
                    )
                    val fullActiveGlowBrush = Brush.verticalGradient(
                        0.0f to Color.White.copy(alpha = 0.24f),
                        0.48f to Color.Transparent,
                        1.0f to Color.Black.copy(alpha = 0.08f)
                    )
                    val restingOffRimBrush = Brush.linearGradient(
                        0.0f to (if (isDark) Color.White.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.88f)),
                        0.5f to (if (isDark) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.44f)),
                        1.0f to (if (isDark) Color.White.copy(alpha = 0.10f) else onSurface.copy(alpha = 0.14f)),
                        start = Offset.Zero,
                        end = Offset(w, h)
                    )
                    val restingOnRimBrush = Brush.linearGradient(
                        0.0f to Color.White.copy(alpha = if (isDark) 0.56f else 0.78f),
                        0.5f to Color.White.copy(alpha = if (isDark) 0.28f else 0.39f),
                        1.0f to primary.copy(alpha = if (isDark) 0.68f else 0.52f),
                        start = Offset.Zero,
                        end = Offset(w, h)
                    )

                    onDrawBehind {
                        val rawProgress = progressState.value
                        val pClamped = rawProgress.coerceIn(0f, 1f)
                        val visualProgress = if (isRtl) 1f - rawProgress else rawProgress
                        val press = pressState.value.coerceIn(0f, 1f)

                        // 1. Subtle recessed glass well shading for depth
                        drawRoundRect(brush = wellBrush, cornerRadius = corner)

                        // 2. Luminous active glass tint fill (sweeps + fades smoothly with progress)
                        if (pClamped > 0.004f) {
                            if (pClamped >= 0.996f) {
                                drawRoundRect(brush = fullActiveFillBrush, cornerRadius = corner)
                                drawRoundRect(brush = fullActiveGlowBrush, cornerRadius = corner)
                            } else {
                                val fillAlpha = (pClamped * (if (isDark) 0.86f else 0.90f)).coerceIn(0f, 0.94f)
                                drawRoundRect(
                                    brush = Brush.horizontalGradient(
                                        colors = listOf(
                                            primary.copy(alpha = fillAlpha),
                                            activeAccentEnd.copy(alpha = fillAlpha * 0.92f)
                                        )
                                    ),
                                    cornerRadius = corner
                                )
                                val glowSpan = (h + (w - h) * pClamped).coerceIn(h, w)
                                val glowLeft = if (isRtl) w - glowSpan else 0f
                                drawRoundRect(
                                    brush = Brush.verticalGradient(
                                        0.0f to Color.White.copy(alpha = 0.24f * pClamped),
                                        0.48f to Color.Transparent,
                                        1.0f to Color.Black.copy(alpha = 0.08f * pClamped)
                                    ),
                                    topLeft = Offset(glowLeft, 0f),
                                    size = Size(glowSpan, h),
                                    cornerRadius = corner
                                )
                            }
                        }

                        // 3. Subtle accessible track state glyphs ('|' when on, 'o' when off)
                        val onGlyphAlpha = ((pClamped - 0.35f) / 0.65f).coerceIn(0f, 1f) * 0.54f
                        if (onGlyphAlpha > 0.01f) {
                            drawLine(
                                color = Color.White.copy(alpha = onGlyphAlpha),
                                start = Offset(onGlyphX, h * 0.5f - onGlyphHalfLen),
                                end = Offset(onGlyphX, h * 0.5f + onGlyphHalfLen),
                                strokeWidth = onGlyphStrokePx,
                                cap = StrokeCap.Round
                            )
                        }
                        val offGlyphAlpha = ((0.65f - pClamped) / 0.65f).coerceIn(0f, 1f) *
                            (if (isDark) 0.28f else 0.24f)
                        if (offGlyphAlpha > 0.01f) {
                            drawCircle(
                                color = (if (isDark) Color.White else onSurface).copy(alpha = offGlyphAlpha),
                                radius = offGlyphRadius,
                                center = Offset(offGlyphX, h * 0.5f),
                                style = offGlyphStroke
                            )
                        }

                        // 4. Crisp animated Fresnel rim along the capsule track edge
                        val trackRimBrush = when {
                            pClamped <= 0.004f -> restingOffRimBrush
                            pClamped >= 0.996f -> restingOnRimBrush
                            else -> {
                                val rimTopColor = lerp(
                                    if (isDark) Color.White.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.88f),
                                    Color.White.copy(alpha = if (isDark) 0.56f else 0.78f),
                                    pClamped
                                )
                                val rimBottomColor = lerp(
                                    if (isDark) Color.White.copy(alpha = 0.10f) else onSurface.copy(alpha = 0.14f),
                                    primary.copy(alpha = if (isDark) 0.68f else 0.52f),
                                    pClamped
                                )
                                Brush.linearGradient(
                                    0.0f to rimTopColor,
                                    0.5f to rimTopColor.copy(alpha = rimTopColor.alpha * 0.35f),
                                    1.0f to rimBottomColor,
                                    start = Offset.Zero,
                                    end = Offset(w, h)
                                )
                            }
                        }
                        drawRoundRect(
                            brush = trackRimBrush,
                            topLeft = trackInnerTopLeft,
                            size = trackInnerSize,
                            cornerRadius = trackInnerCorner,
                            style = trackStroke
                        )

                        // 5. Compute elastic liquid-glass thumb dimensions & clamped center position
                        val motionStretch = sin(pClamped * PI).toFloat().coerceIn(0f, 1f)
                        val stretchPx = (pressStretchPx * press + motionStretchPx * motionStretch)
                            .coerceAtMost(maxStretchPx)
                        val squashPx = (motionSquashPx * motionStretch - pressSquashPx * press)
                            .coerceIn(minSquashPx, maxSquashPx)
                        val thumbW = baseThumb + stretchPx
                        val thumbH = (baseThumb - squashPx).coerceIn(baseThumb * 0.88f, h - pad * 1.4f)
                        val minCenterX = pad + thumbW * 0.5f
                        val maxCenterX = (w - pad - thumbW * 0.5f).coerceAtLeast(minCenterX)
                        val thumbCenterX = (minCenterX + (maxCenterX - minCenterX) * visualProgress)
                            .coerceIn(minCenterX - clampOvershootPx, maxCenterX + clampOvershootPx)
                        val thumbCenterY = h * 0.5f
                        val thumbLeft = thumbCenterX - thumbW * 0.5f
                        val thumbTop = thumbCenterY - thumbH * 0.5f
                        val thumbCorner = CornerRadius(thumbH * 0.5f, thumbH * 0.5f)

                        // Soft bloom inside track trailing the thumb when active
                        if (pClamped > 0.05f || press > 0.05f) {
                            val haloAlpha = (0.20f * pClamped + 0.14f * press).coerceAtMost(0.28f)
                            val haloR = thumbW * 0.95f
                            val haloCenter = Offset(thumbCenterX, thumbCenterY)
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(Color.White.copy(alpha = haloAlpha), Color.Transparent),
                                    center = haloCenter,
                                    radius = haloR
                                ),
                                radius = haloR,
                                center = haloCenter
                            )
                        }

                        // 6. Soft elevated drop shadow under the glass droplet
                        val shadowOffsetY = shadowBaseY + shadowPressY * press
                        val shadowColor = lerp(
                            Color.Black.copy(alpha = if (isDark) 0.38f else 0.18f),
                            Color.Black.copy(alpha = if (isDark) 0.32f else 0.22f),
                            pClamped
                        )
                        drawRoundRect(
                            color = shadowColor,
                            topLeft = Offset(thumbLeft, thumbTop + shadowOffsetY),
                            size = Size(thumbW, thumbH),
                            cornerRadius = thumbCorner
                        )

                        // 7. Crystal liquid-glass thumb body
                        val clarity = (press * 0.44f + motionStretch * 0.30f).coerceIn(0f, 0.52f)
                        val topAlpha = (0.98f - 0.30f * clarity).coerceIn(0.62f, 0.99f)
                        val bottomAlpha = (0.90f - 0.34f * clarity).coerceIn(0.52f, 0.95f)
                        val bodyBottomTint = lerp(
                            Color.White,
                            primary,
                            0.06f + 0.14f * pClamped + 0.08f * clarity
                        )
                        drawRoundRect(
                            brush = Brush.verticalGradient(
                                0.0f to Color.White.copy(alpha = topAlpha),
                                0.62f to Color.White.copy(alpha = (topAlpha + bottomAlpha) * 0.5f),
                                1.0f to bodyBottomTint.copy(alpha = bottomAlpha),
                                startY = thumbTop,
                                endY = thumbTop + thumbH
                            ),
                            topLeft = Offset(thumbLeft, thumbTop),
                            size = Size(thumbW, thumbH),
                            cornerRadius = thumbCorner
                        )

                        // Subtle lower caustic reflection tint when active or in motion
                        val causticAlpha = (0.18f * pClamped + 0.16f * clarity).coerceAtMost(0.28f)
                        if (causticAlpha > 0.01f) {
                            drawRoundRect(
                                brush = Brush.verticalGradient(
                                    0.0f to Color.Transparent,
                                    0.58f to Color.Transparent,
                                    1.0f to lerp(primary, Color.White, 0.35f).copy(alpha = causticAlpha),
                                    startY = thumbTop,
                                    endY = thumbTop + thumbH
                                ),
                                topLeft = Offset(thumbLeft, thumbTop),
                                size = Size(thumbW, thumbH),
                                cornerRadius = thumbCorner
                            )
                        }

                        // Crisp upper specular glass highlight pill
                        val specInsetX = thumbW * 0.20f
                        val specInsetY = thumbH * 0.11f
                        val specW = (thumbW - specInsetX * 2f).coerceAtLeast(2f)
                        val specH = (thumbH * 0.30f).coerceAtLeast(2f)
                        drawRoundRect(
                            brush = Brush.verticalGradient(
                                0.0f to Color.White.copy(alpha = 0.88f),
                                1.0f to Color.White.copy(alpha = 0.04f),
                                startY = thumbTop + specInsetY,
                                endY = thumbTop + specInsetY + specH
                            ),
                            topLeft = Offset(thumbLeft + specInsetX, thumbTop + specInsetY),
                            size = Size(specW, specH),
                            cornerRadius = CornerRadius(specH * 0.5f, specH * 0.5f)
                        )

                        // Fine diagonal Fresnel edge rim around the droplet
                        drawRoundRect(
                            brush = Brush.linearGradient(
                                0.0f to Color.White.copy(alpha = 0.96f),
                                0.48f to Color.White.copy(alpha = 0.42f),
                                1.0f to lerp(
                                    Color.White.copy(alpha = 0.28f),
                                    primary.copy(alpha = 0.36f),
                                    pClamped
                                ),
                                start = Offset(thumbLeft, thumbTop),
                                end = Offset(thumbLeft + thumbW, thumbTop + thumbH)
                            ),
                            topLeft = Offset(thumbLeft + halfThumbRim, thumbTop + halfThumbRim),
                            size = Size(thumbW - thumbRimPx, thumbH - thumbRimPx),
                            cornerRadius = CornerRadius(
                                thumbH * 0.5f - halfThumbRim,
                                thumbH * 0.5f - halfThumbRim
                            ),
                            style = thumbRimStroke
                        )
                    }
                }
        )
    }
}
