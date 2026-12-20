package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalFlightLogColors
import kotlin.math.PI
import kotlin.math.sin

private val SegmentedTrackMinHeight = 54.dp
private val SegmentedThumbPadding = 4.dp

/**
 * Tactile two-option liquid-glass segmented sliding pill matching [LiquidGlassSwitch].
 *
 * Supports both tapping either option and smoothly dragging/sliding the elastic crystal-glass
 * thumb horizontally across the frosted capsule track, with midpoint haptic feedback and all
 * optical animations evaluated strictly inside draw/graphicsLayer phases.
 */
@Composable
fun LiquidGlassSegmentedSlider(
    leftLabel: String,
    rightLabel: String,
    isLeftSelected: Boolean,
    onSelectionChange: (isLeft: Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leftTestTag: String? = null,
    rightTestTag: String? = null
) {
    val view = LocalView.current
    val isDark = LocalFlightLogColors.current.isDark
    val colorScheme = MaterialTheme.colorScheme
    val primary = colorScheme.primary
    val secondary = LocalFlightLogColors.current.glowSecondary
    val primaryContainer = colorScheme.primaryContainer
    val surfaceVariant = colorScheme.surfaceVariant
    val onSurface = colorScheme.onSurface
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl

    val currentIsLeft by rememberUpdatedState(isLeftSelected)
    val currentOnChange by rememberUpdatedState(onSelectionChange)
    val currentEnabled by rememberUpdatedState(enabled)

    val leftInteraction = remember { MutableInteractionSource() }
    val rightInteraction = remember { MutableInteractionSource() }
    val leftPressed by leftInteraction.collectIsPressedAsState()
    val rightPressed by rightInteraction.collectIsPressedAsState()

    var trackWidthPx by remember { mutableFloatStateOf(0f) }
    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(if (isLeftSelected) 0f else 1f) }
    var lastDragSideLeft by remember { mutableStateOf(isLeftSelected) }

    // 0f = left option, 1f = right option
    val targetProgress = when {
        isDragging -> dragFraction
        isLeftSelected -> 0f
        else -> 1f
    }

    val progressState = animateFloatAsState(
        targetValue = targetProgress,
        animationSpec = if (isDragging) {
            spring(dampingRatio = 0.92f, stiffness = 1_450f)
        } else {
            spring(dampingRatio = 0.68f, stiffness = 360f)
        },
        label = "liquid_segmented_progress"
    )

    val pressState = animateFloatAsState(
        targetValue = if ((leftPressed || rightPressed || isDragging) && enabled) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.66f, stiffness = 480f),
        label = "liquid_segmented_press"
    )

    val visualLeftSelected = if (isDragging) dragFraction < 0.5f else isLeftSelected

    val baseTrackTint = if (isDark) {
        surfaceVariant.copy(alpha = 0.44f)
    } else {
        onSurface.copy(alpha = 0.065f)
    }
    val baseTrackBorder = if (isDark) {
        Color.White.copy(alpha = 0.16f)
    } else {
        Color.White.copy(alpha = 0.80f)
    }
    val activeAccent = remember(primary, secondary, isDark) {
        lerp(primary, secondary, if (isDark) 0.28f else 0.16f)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = SegmentedTrackMinHeight)
            .onSizeChanged { trackWidthPx = it.width.toFloat() }
            .graphicsLayer {
                val p = pressState.value
                scaleX = 1f + 0.010f * p
                scaleY = 1f - 0.010f * p
                alpha = if (enabled) 1f else 0.48f
            }
            .liquidGlass(
                shape = CircleShape,
                tier = LiquidGlassTier.CHIP,
                tint = baseTrackTint,
                borderColor = baseTrackBorder,
                borderWidth = 1.dp
            )
            .clip(CircleShape)
            .pointerInput(isRtl) {
                detectHorizontalDragGestures(
                    onDragStart = {
                        if (!currentEnabled) return@detectHorizontalDragGestures
                        isDragging = true
                        dragFraction = if (currentIsLeft) 0f else 1f
                        lastDragSideLeft = currentIsLeft
                    },
                    onDragCancel = {
                        isDragging = false
                    },
                    onDragEnd = {
                        if (!isDragging) return@detectHorizontalDragGestures
                        val desiredLeft = dragFraction < 0.5f
                        isDragging = false
                        if (currentEnabled && desiredLeft != currentIsLeft) {
                            currentOnChange(desiredLeft)
                        }
                    },
                    onHorizontalDrag = { change, dragAmount ->
                        if (!isDragging || !currentEnabled) return@detectHorizontalDragGestures
                        change.consume()
                        val travelPx = (trackWidthPx * 0.5f).coerceAtLeast(1f)
                        val signedDelta = if (isRtl) -dragAmount else dragAmount
                        val next = (dragFraction + signedDelta / travelPx).coerceIn(0f, 1f)
                        dragFraction = next
                        val nowLeft = next < 0.5f
                        if (nowLeft != lastDragSideLeft) {
                            lastDragSideLeft = nowLeft
                            view.performTickHaptic()
                        }
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        // Recessed liquid-glass well + elastic gliding crystal thumb (draw phase only)
        Canvas(modifier = Modifier.matchParentSize()) {
            val w = size.width
            val h = size.height
            if (w <= 1f || h <= 1f) return@Canvas

            val rawProgress = progressState.value
            val pClamped = rawProgress.coerceIn(0f, 1f)
            val visualProgress = if (isRtl) 1f - rawProgress else rawProgress
            val press = pressState.value.coerceIn(0f, 1f)
            val trackRadius = h * 0.5f
            val trackCorner = CornerRadius(trackRadius, trackRadius)

            // 1. Recessed glass well shading for optical depth
            drawRoundRect(
                brush = Brush.verticalGradient(
                    0.0f to Color.Black.copy(alpha = if (isDark) 0.26f else 0.08f),
                    0.34f to Color.Transparent,
                    0.76f to Color.Transparent,
                    1.0f to Color.White.copy(alpha = if (isDark) 0.07f else 0.30f)
                ),
                cornerRadius = trackCorner
            )

            // 2. Elastic thumb geometry with subtle droplet stretch while pressed or gliding
            val pad = SegmentedThumbPadding.toPx()
            val innerW = (w - pad * 2f).coerceAtLeast(2f)
            val innerH = (h - pad * 2f).coerceAtLeast(2f)
            val baseThumbW = innerW * 0.5f
            val motionStretch = sin(pClamped * PI).toFloat().coerceIn(0f, 1f)
            val stretchPx = (6.dp.toPx() * press + 10.dp.toPx() * motionStretch)
                .coerceAtMost(innerW * 0.14f)
            val squashPx = (1.1.dp.toPx() * motionStretch + 0.6.dp.toPx() * press)
                .coerceAtMost(2.2.dp.toPx())
            val thumbW = (baseThumbW + stretchPx).coerceAtMost(innerW)
            val thumbH = (innerH - squashPx).coerceAtLeast(innerH * 0.88f)
            val minCenterX = pad + thumbW * 0.5f
            val maxCenterX = (w - pad - thumbW * 0.5f).coerceAtLeast(minCenterX)
            val thumbCenterX = (minCenterX + (maxCenterX - minCenterX) * visualProgress)
                .coerceIn(minCenterX - 1.5.dp.toPx(), maxCenterX + 1.5.dp.toPx())
            val thumbCenterY = h * 0.5f
            val thumbLeft = thumbCenterX - thumbW * 0.5f
            val thumbTop = thumbCenterY - thumbH * 0.5f
            val thumbCorner = CornerRadius(thumbH * 0.5f, thumbH * 0.5f)

            // 3. Soft tinted ambient bloom following the gliding thumb inside the track
            val bloomRadius = (thumbW * 0.86f).coerceAtLeast(h)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        lerp(primary, activeAccent, pClamped).copy(
                            alpha = if (isDark) 0.28f + 0.10f * press else 0.20f + 0.08f * press
                        ),
                        Color.Transparent
                    ),
                    center = Offset(thumbCenterX, thumbCenterY),
                    radius = bloomRadius
                ),
                radius = bloomRadius,
                center = Offset(thumbCenterX, thumbCenterY)
            )

            // 4. Outer track diagonal Fresnel rim
            val trackStrokePx = 1.1.dp.toPx()
            val halfStroke = trackStrokePx * 0.5f
            drawRoundRect(
                brush = Brush.linearGradient(
                    0.0f to Color.White.copy(alpha = if (isDark) 0.30f else 0.90f),
                    0.5f to Color.White.copy(alpha = if (isDark) 0.10f else 0.36f),
                    1.0f to if (isDark) primary.copy(alpha = 0.28f) else onSurface.copy(alpha = 0.12f),
                    start = Offset.Zero,
                    end = Offset(w, h)
                ),
                topLeft = Offset(halfStroke, halfStroke),
                size = Size(w - trackStrokePx, h - trackStrokePx),
                cornerRadius = CornerRadius(trackRadius - halfStroke, trackRadius - halfStroke),
                style = Stroke(width = trackStrokePx)
            )

            // 5. Soft elevated drop shadow under the crystal thumb
            val shadowOffsetY = 1.6.dp.toPx() + 0.7.dp.toPx() * press
            drawRoundRect(
                color = Color.Black.copy(alpha = if (isDark) 0.38f else 0.14f),
                topLeft = Offset(thumbLeft, thumbTop + shadowOffsetY),
                size = Size(thumbW, thumbH),
                cornerRadius = thumbCorner
            )

            // 6. Crystal liquid-glass thumb body (grows subtly more crystalline while gliding)
            val clarity = (press * 0.36f + motionStretch * 0.30f).coerceIn(0f, 0.48f)
            val sideTint = lerp(primary, activeAccent, pClamped)
            if (isDark) {
                val topGlass = lerp(primaryContainer, sideTint, 0.34f)
                    .copy(alpha = (0.94f - 0.24f * clarity).coerceIn(0.66f, 0.96f))
                val bottomGlass = lerp(primaryContainer, Color.Black, 0.14f)
                    .copy(alpha = (0.92f - 0.26f * clarity).coerceIn(0.62f, 0.94f))
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        0.0f to topGlass,
                        1.0f to bottomGlass,
                        startY = thumbTop,
                        endY = thumbTop + thumbH
                    ),
                    topLeft = Offset(thumbLeft, thumbTop),
                    size = Size(thumbW, thumbH),
                    cornerRadius = thumbCorner
                )
            } else {
                val topAlpha = (0.97f - 0.22f * clarity).coerceIn(0.70f, 0.98f)
                val bottomAlpha = (0.90f - 0.26f * clarity).coerceIn(0.60f, 0.92f)
                val bottomTint = lerp(Color.White, sideTint, 0.10f + 0.08f * clarity)
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        0.0f to Color.White.copy(alpha = topAlpha),
                        0.68f to Color.White.copy(alpha = (topAlpha + bottomAlpha) * 0.5f),
                        1.0f to bottomTint.copy(alpha = bottomAlpha),
                        startY = thumbTop,
                        endY = thumbTop + thumbH
                    ),
                    topLeft = Offset(thumbLeft, thumbTop),
                    size = Size(thumbW, thumbH),
                    cornerRadius = thumbCorner
                )
            }

            // 7. Subtle lower caustic reflection sheen inside the glass thumb
            drawRoundRect(
                brush = Brush.verticalGradient(
                    0.0f to Color.Transparent,
                    0.56f to Color.Transparent,
                    1.0f to lerp(sideTint, Color.White, 0.35f).copy(
                        alpha = (if (isDark) 0.28f else 0.18f) + 0.12f * clarity
                    ),
                    startY = thumbTop,
                    endY = thumbTop + thumbH
                ),
                topLeft = Offset(thumbLeft, thumbTop),
                size = Size(thumbW, thumbH),
                cornerRadius = thumbCorner
            )

            // 8. Crisp upper specular glass highlight band
            val specInsetX = thumbH * 0.36f
            val specInsetY = thumbH * 0.10f
            val specW = (thumbW - specInsetX * 2f).coerceAtLeast(4f)
            val specH = (thumbH * 0.28f).coerceAtLeast(2f)
            drawRoundRect(
                brush = Brush.verticalGradient(
                    0.0f to Color.White.copy(alpha = if (isDark) 0.34f else 0.88f),
                    1.0f to Color.White.copy(alpha = 0.02f),
                    startY = thumbTop + specInsetY,
                    endY = thumbTop + specInsetY + specH
                ),
                topLeft = Offset(thumbLeft + specInsetX, thumbTop + specInsetY),
                size = Size(specW, specH),
                cornerRadius = CornerRadius(specH * 0.5f, specH * 0.5f)
            )

            // 9. Fine diagonal Fresnel edge rim around the gliding glass pill
            val rimPx = 1.1.dp.toPx()
            val halfRim = rimPx * 0.5f
            drawRoundRect(
                brush = Brush.linearGradient(
                    0.0f to Color.White.copy(alpha = if (isDark) 0.62f else 0.96f),
                    0.48f to Color.White.copy(alpha = if (isDark) 0.22f else 0.44f),
                    1.0f to sideTint.copy(alpha = if (isDark) 0.64f else 0.34f),
                    start = Offset(thumbLeft, thumbTop),
                    end = Offset(thumbLeft + thumbW, thumbTop + thumbH)
                ),
                topLeft = Offset(thumbLeft + halfRim, thumbTop + halfRim),
                size = Size(thumbW - rimPx, thumbH - rimPx),
                cornerRadius = CornerRadius(thumbH * 0.5f - halfRim, thumbH * 0.5f - halfRim),
                style = Stroke(width = rimPx)
            )
        }

        // Interactive two-column labels layered above the gliding thumb
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
                .padding(SegmentedThumbPadding)
                .selectableGroup(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SegmentedSliderLabel(
                label = leftLabel,
                selected = visualLeftSelected,
                isDark = isDark,
                enabled = enabled,
                interactionSource = leftInteraction,
                testTag = leftTestTag,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                onClick = {
                    if (!isDragging && !isLeftSelected) {
                        view.performTickHaptic()
                        onSelectionChange(true)
                    }
                }
            )
            SegmentedSliderLabel(
                label = rightLabel,
                selected = !visualLeftSelected,
                isDark = isDark,
                enabled = enabled,
                interactionSource = rightInteraction,
                testTag = rightTestTag,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                onClick = {
                    if (!isDragging && isLeftSelected) {
                        view.performTickHaptic()
                        onSelectionChange(false)
                    }
                }
            )
        }
    }
}

@Composable
private fun SegmentedSliderLabel(
    label: String,
    selected: Boolean,
    isDark: Boolean,
    enabled: Boolean,
    interactionSource: MutableInteractionSource,
    testTag: String?,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val textColor by animateColorAsState(
        targetValue = if (selected) {
            if (isDark) colorScheme.onPrimaryContainer else colorScheme.primary
        } else {
            colorScheme.onSurfaceVariant
        },
        animationSpec = tween(durationMillis = 190, easing = FastOutSlowInEasing),
        label = "liquid_segmented_label_color"
    )
    val scaleState = animateFloatAsState(
        targetValue = if (selected) 1f else 0.97f,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 420f),
        label = "liquid_segmented_label_scale"
    )

    Box(
        modifier = modifier
            .heightIn(min = 46.dp)
            .clip(CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                role = Role.RadioButton,
                onClick = onClick
            )
            .semantics {
                this.selected = selected
                this.role = Role.RadioButton
            }
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = textColor,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.graphicsLayer {
                val s = scaleState.value
                scaleX = s
                scaleY = s
            }
        )
    }
}

/**
 * Multi-option liquid-glass segmented sliding pill (e.g. 3-option app theme bar or 4-option
 * widget theme bar) matching [LiquidGlassSegmentedSlider] with elastic gliding crystal thumb,
 * haptic ticks across segments, Fresnel rim lighting, and specular meniscus highlights.
 */
@Composable
fun LiquidGlassMultiSegmentedSlider(
    options: List<String>,
    selectedIndex: Int,
    onSelectIndex: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    testTags: List<String?> = emptyList(),
    singleLineLabels: Boolean = true
) {
    if (options.isEmpty()) return
    val view = LocalView.current
    val isDark = LocalFlightLogColors.current.isDark
    val colorScheme = MaterialTheme.colorScheme
    val primary = colorScheme.primary
    val secondary = LocalFlightLogColors.current.glowSecondary
    val primaryContainer = colorScheme.primaryContainer
    val surfaceVariant = colorScheme.surfaceVariant
    val onSurface = colorScheme.onSurface
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl

    val count = options.size
    val safeSelected = selectedIndex.coerceIn(0, count - 1)
    val maxIdx = (count - 1).coerceAtLeast(1)

    val currentSelected by rememberUpdatedState(safeSelected)
    val currentOnSelect by rememberUpdatedState(onSelectIndex)
    val currentEnabled by rememberUpdatedState(enabled)

    val interactions = remember(count) { List(count) { MutableInteractionSource() } }
    val pressedStates = interactions.map { it.collectIsPressedAsState().value }
    val anyPressed = pressedStates.any { it }

    var trackWidthPx by remember { mutableFloatStateOf(0f) }
    var isDragging by remember { mutableStateOf(false) }
    var dragIndexFloat by remember { mutableFloatStateOf(safeSelected.toFloat()) }
    var lastHapticIndex by remember { mutableStateOf(safeSelected) }

    val targetIndexFloat = if (isDragging) dragIndexFloat else safeSelected.toFloat()

    val animatedIndexState = animateFloatAsState(
        targetValue = targetIndexFloat,
        animationSpec = if (isDragging) {
            spring(dampingRatio = 0.92f, stiffness = 1_450f)
        } else {
            spring(dampingRatio = 0.70f, stiffness = 360f)
        },
        label = "liquid_multi_segmented_pos"
    )

    val pressState = animateFloatAsState(
        targetValue = if ((anyPressed || isDragging) && enabled) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.66f, stiffness = 480f),
        label = "liquid_multi_segmented_press"
    )

    val visualSelectedIndex = if (isDragging) {
        dragIndexFloat.toInt().let { base ->
            val rounded = kotlin.math.round(dragIndexFloat).toInt()
            rounded.coerceIn(0, count - 1)
        }
    } else {
        safeSelected
    }

    val baseTrackTint = if (isDark) {
        surfaceVariant.copy(alpha = 0.44f)
    } else {
        onSurface.copy(alpha = 0.065f)
    }
    val baseTrackBorder = if (isDark) {
        Color.White.copy(alpha = 0.16f)
    } else {
        Color.White.copy(alpha = 0.80f)
    }
    val activeAccent = remember(primary, secondary, isDark) {
        lerp(primary, secondary, if (isDark) 0.28f else 0.16f)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 50.dp)
            .onSizeChanged { trackWidthPx = it.width.toFloat() }
            .graphicsLayer {
                val p = pressState.value
                scaleX = 1f + 0.008f * p
                scaleY = 1f - 0.008f * p
                alpha = if (enabled) 1f else 0.48f
            }
            .liquidGlass(
                shape = CircleShape,
                tier = LiquidGlassTier.CHIP,
                tint = baseTrackTint,
                borderColor = baseTrackBorder,
                borderWidth = 1.dp
            )
            .clip(CircleShape)
            .pointerInput(isRtl, count) {
                if (count <= 1) return@pointerInput
                detectHorizontalDragGestures(
                    onDragStart = {
                        if (!currentEnabled) return@detectHorizontalDragGestures
                        isDragging = true
                        dragIndexFloat = currentSelected.toFloat()
                        lastHapticIndex = currentSelected
                    },
                    onDragCancel = {
                        isDragging = false
                    },
                    onDragEnd = {
                        if (!isDragging) return@detectHorizontalDragGestures
                        val desired = kotlin.math.round(dragIndexFloat).toInt().coerceIn(0, count - 1)
                        isDragging = false
                        if (currentEnabled && desired != currentSelected) {
                            currentOnSelect(desired)
                        }
                    },
                    onHorizontalDrag = { change, dragAmount ->
                        if (!isDragging || !currentEnabled) return@detectHorizontalDragGestures
                        change.consume()
                        val segWidth = (trackWidthPx / count).coerceAtLeast(1f)
                        val signedDelta = if (isRtl) -dragAmount else dragAmount
                        val next = (dragIndexFloat + signedDelta / segWidth).coerceIn(0f, maxIdx.toFloat())
                        dragIndexFloat = next
                        val rounded = kotlin.math.round(next).toInt().coerceIn(0, count - 1)
                        if (rounded != lastHapticIndex) {
                            lastHapticIndex = rounded
                            view.performTickHaptic()
                        }
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val w = size.width
            val h = size.height
            if (w <= 1f || h <= 1f) return@Canvas

            val rawIdx = animatedIndexState.value
            val pNorm = (rawIdx / maxIdx).coerceIn(0f, 1f)
            val visualIdx = if (isRtl) (maxIdx - rawIdx) else rawIdx
            val press = pressState.value.coerceIn(0f, 1f)
            val trackRadius = h * 0.5f
            val trackCorner = CornerRadius(trackRadius, trackRadius)

            // Recessed liquid-glass track shading
            drawRoundRect(
                brush = Brush.verticalGradient(
                    0.0f to Color.Black.copy(alpha = if (isDark) 0.26f else 0.08f),
                    0.34f to Color.Transparent,
                    0.76f to Color.Transparent,
                    1.0f to Color.White.copy(alpha = if (isDark) 0.07f else 0.30f)
                ),
                cornerRadius = trackCorner
            )

            // Elastic gliding crystal thumb across N segments
            val pad = SegmentedThumbPadding.toPx()
            val innerW = (w - pad * 2f).coerceAtLeast(2f)
            val innerH = (h - pad * 2f).coerceAtLeast(2f)
            val baseThumbW = innerW / count
            val fractionalMotion = sin((rawIdx % 1f).let { if (it < 0f) it + 1f else it } * PI).toFloat().coerceIn(0f, 1f)
            val stretchPx = (4.dp.toPx() * press + 7.dp.toPx() * fractionalMotion)
                .coerceAtMost(baseThumbW * 0.18f)
            val squashPx = (1.dp.toPx() * fractionalMotion + 0.5.dp.toPx() * press)
                .coerceAtMost(2.dp.toPx())
            val thumbW = (baseThumbW + stretchPx).coerceAtMost(innerW)
            val thumbH = (innerH - squashPx).coerceAtLeast(innerH * 0.88f)
            val minCenterX = pad + baseThumbW * 0.5f
            val maxCenterX = (w - pad - baseThumbW * 0.5f).coerceAtLeast(minCenterX)
            val rawCenterX = minCenterX + (maxCenterX - minCenterX) * (visualIdx / maxIdx)
            val thumbCenterX = rawCenterX.coerceIn(pad + thumbW * 0.5f - 1.dp.toPx(), w - pad - thumbW * 0.5f + 1.dp.toPx())
            val thumbCenterY = h * 0.5f
            val thumbLeft = thumbCenterX - thumbW * 0.5f
            val thumbTop = thumbCenterY - thumbH * 0.5f
            val thumbCorner = CornerRadius(thumbH * 0.5f, thumbH * 0.5f)

            // Soft tinted ambient bloom following the gliding thumb
            val sideTint = lerp(primary, activeAccent, pNorm)
            val bloomRadius = (thumbW * 0.92f).coerceAtLeast(h)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        sideTint.copy(alpha = if (isDark) 0.28f + 0.10f * press else 0.20f + 0.08f * press),
                        Color.Transparent
                    ),
                    center = Offset(thumbCenterX, thumbCenterY),
                    radius = bloomRadius
                ),
                radius = bloomRadius,
                center = Offset(thumbCenterX, thumbCenterY)
            )

            // Outer track Fresnel rim
            val trackStrokePx = 1.1.dp.toPx()
            val halfStroke = trackStrokePx * 0.5f
            drawRoundRect(
                brush = Brush.linearGradient(
                    0.0f to Color.White.copy(alpha = if (isDark) 0.30f else 0.90f),
                    0.5f to Color.White.copy(alpha = if (isDark) 0.10f else 0.36f),
                    1.0f to if (isDark) primary.copy(alpha = 0.28f) else onSurface.copy(alpha = 0.12f),
                    start = Offset.Zero,
                    end = Offset(w, h)
                ),
                topLeft = Offset(halfStroke, halfStroke),
                size = Size(w - trackStrokePx, h - trackStrokePx),
                cornerRadius = CornerRadius(trackRadius - halfStroke, trackRadius - halfStroke),
                style = Stroke(width = trackStrokePx)
            )

            // Soft shadow under thumb
            val shadowOffsetY = 1.5.dp.toPx() + 0.6.dp.toPx() * press
            drawRoundRect(
                color = Color.Black.copy(alpha = if (isDark) 0.38f else 0.14f),
                topLeft = Offset(thumbLeft, thumbTop + shadowOffsetY),
                size = Size(thumbW, thumbH),
                cornerRadius = thumbCorner
            )

            // Crystal liquid-glass thumb body
            val clarity = (press * 0.34f + fractionalMotion * 0.26f).coerceIn(0f, 0.45f)
            if (isDark) {
                val topGlass = lerp(primaryContainer, sideTint, 0.34f)
                    .copy(alpha = (0.94f - 0.24f * clarity).coerceIn(0.66f, 0.96f))
                val bottomGlass = lerp(primaryContainer, Color.Black, 0.14f)
                    .copy(alpha = (0.92f - 0.26f * clarity).coerceIn(0.62f, 0.94f))
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        0.0f to topGlass,
                        1.0f to bottomGlass,
                        startY = thumbTop,
                        endY = thumbTop + thumbH
                    ),
                    topLeft = Offset(thumbLeft, thumbTop),
                    size = Size(thumbW, thumbH),
                    cornerRadius = thumbCorner
                )
            } else {
                val topAlpha = (0.97f - 0.22f * clarity).coerceIn(0.70f, 0.98f)
                val bottomAlpha = (0.90f - 0.26f * clarity).coerceIn(0.60f, 0.92f)
                val bottomTint = lerp(Color.White, sideTint, 0.10f + 0.08f * clarity)
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        0.0f to Color.White.copy(alpha = topAlpha),
                        0.68f to Color.White.copy(alpha = (topAlpha + bottomAlpha) * 0.5f),
                        1.0f to bottomTint.copy(alpha = bottomAlpha),
                        startY = thumbTop,
                        endY = thumbTop + thumbH
                    ),
                    topLeft = Offset(thumbLeft, thumbTop),
                    size = Size(thumbW, thumbH),
                    cornerRadius = thumbCorner
                )
            }

            // Specular highlight band
            val specInsetX = thumbH * 0.32f
            val specInsetY = thumbH * 0.10f
            val specW = (thumbW - specInsetX * 2f).coerceAtLeast(4f)
            val specH = (thumbH * 0.28f).coerceAtLeast(2f)
            drawRoundRect(
                brush = Brush.verticalGradient(
                    0.0f to Color.White.copy(alpha = if (isDark) 0.34f else 0.88f),
                    1.0f to Color.White.copy(alpha = 0.02f),
                    startY = thumbTop + specInsetY,
                    endY = thumbTop + specInsetY + specH
                ),
                topLeft = Offset(thumbLeft + specInsetX, thumbTop + specInsetY),
                size = Size(specW, specH),
                cornerRadius = CornerRadius(specH * 0.5f, specH * 0.5f)
            )

            // Fresnel rim around gliding crystal thumb
            val rimPx = 1.1.dp.toPx()
            val halfRim = rimPx * 0.5f
            drawRoundRect(
                brush = Brush.linearGradient(
                    0.0f to Color.White.copy(alpha = if (isDark) 0.62f else 0.96f),
                    0.48f to Color.White.copy(alpha = if (isDark) 0.22f else 0.44f),
                    1.0f to sideTint.copy(alpha = if (isDark) 0.64f else 0.34f),
                    start = Offset(thumbLeft, thumbTop),
                    end = Offset(thumbLeft + thumbW, thumbTop + thumbH)
                ),
                topLeft = Offset(thumbLeft + halfRim, thumbTop + halfRim),
                size = Size(thumbW - rimPx, thumbH - rimPx),
                cornerRadius = CornerRadius(thumbH * 0.5f - halfRim, thumbH * 0.5f - halfRim),
                style = Stroke(width = rimPx)
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
                .padding(SegmentedThumbPadding)
                .selectableGroup(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            options.forEachIndexed { idx, label ->
                val isSelected = idx == visualSelectedIndex
                val textColor by animateColorAsState(
                    targetValue = if (isSelected) {
                        if (isDark) colorScheme.onPrimaryContainer else colorScheme.primary
                    } else {
                        colorScheme.onSurfaceVariant
                    },
                    animationSpec = tween(durationMillis = 190, easing = FastOutSlowInEasing),
                    label = "liquid_multi_seg_color_$idx"
                )
                val scaleState = animateFloatAsState(
                    targetValue = if (isSelected) 1f else 0.96f,
                    animationSpec = spring(dampingRatio = 0.78f, stiffness = 420f),
                    label = "liquid_multi_seg_scale_$idx"
                )
                val tag = testTags.getOrNull(idx)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .heightIn(min = 42.dp)
                        .clip(CircleShape)
                        .clickable(
                            interactionSource = interactions[idx],
                            indication = null,
                            enabled = enabled,
                            role = Role.RadioButton,
                            onClick = {
                                if (!isDragging && idx != safeSelected) {
                                    view.performTickHaptic()
                                    onSelectIndex(idx)
                                }
                            }
                        )
                        .semantics {
                            this.selected = isSelected
                            this.role = Role.RadioButton
                        }
                        .then(if (tag != null) Modifier.testTag(tag) else Modifier)
                        .padding(horizontal = 6.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        color = textColor,
                        textAlign = TextAlign.Center,
                        maxLines = if (singleLineLabels) 1 else 2,
                        softWrap = !singleLineLabels,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.graphicsLayer {
                            val s = scaleState.value
                            scaleX = s
                            scaleY = s
                        }
                    )
                }
            }
        }
    }
}
