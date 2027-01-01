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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.Path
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
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

private val SegmentedTrackMinHeight = 52.dp
private val SegmentedThumbPadding = 4.dp

private class SegmentedSliderDrawCache {
    var width: Float = -1f
    var height: Float = -1f
    var isDark: Boolean = false
    var density: Float = -1f
    var wellBrush: Brush? = null
    var outerRimBrush: Brush? = null
    var trackStroke: Stroke = Stroke(width = 1f)
    var thumbRimStroke: Stroke = Stroke(width = 1f)

    fun ensure(w: Float, h: Float, dark: Boolean, d: Float) {
        if (width == w && height == h && isDark == dark && density == d) return
        width = w
        height = h
        isDark = dark
        density = d
        wellBrush = Brush.verticalGradient(
            0.0f to Color.Black.copy(alpha = if (dark) 0.36f else 0.08f),
            0.28f to Color.Black.copy(alpha = if (dark) 0.10f else 0.02f),
            0.68f to Color.Transparent,
            1.0f to Color.White.copy(alpha = if (dark) 0.06f else 0.32f)
        )
        outerRimBrush = Brush.verticalGradient(
            0.0f to if (dark) Color.White.copy(alpha = 0.13f) else Color.Black.copy(alpha = 0.08f),
            0.52f to if (dark) Color.White.copy(alpha = 0.05f) else Color.Black.copy(alpha = 0.04f),
            1.0f to if (dark) Color.White.copy(alpha = 0.11f) else Color.White.copy(alpha = 0.82f)
        )
        trackStroke = Stroke(width = 0.85f * d)
        thumbRimStroke = Stroke(width = 0.95f * d)
    }
}

/**
 * Shared optical renderer for both two-option and multi-option liquid-glass segmented sliders.
 *
 * Dark mode uses a recessed smoked-obsidian well with a floating, luminous translucent frosted
 * glass lens (pure white optical highlights + whisper of [primary], zero muddy secondary-color
 * mixing or duplicate outer rings). Light mode renders a crisp porcelain-frost well with a glossy
 * pearl thumb. All animated reads occur strictly in the draw phase.
 */
private fun DrawScope.drawSegmentedGlassTrackAndThumb(
    thumbClipPath: Path,
    cache: SegmentedSliderDrawCache,
    count: Int,
    rawIndex: Float,
    isRtl: Boolean,
    isDark: Boolean,
    primary: Color,
    surfaceTintBase: Color,
    press: Float,
    fractionalMotion: Float
) {
    val w = size.width
    val h = size.height
    if (w <= 1f || h <= 1f || count <= 0) return

    cache.ensure(w, h, isDark, density)

    val maxIdx = (count - 1).coerceAtLeast(1)
    val visualIdx = if (isRtl) (maxIdx - rawIndex) else rawIndex
    val trackRadius = h * 0.5f
    val trackCorner = CornerRadius(trackRadius, trackRadius)

    // 1. Recessed glass well shading (top inner shadow + whisper bottom bounce light)
    cache.wellBrush?.let { drawRoundRect(brush = it, cornerRadius = trackCorner) }

    // 2. Thumb geometry with restrained elastic droplet stretch while pressed or gliding
    val pad = SegmentedThumbPadding.toPx()
    val innerW = (w - pad * 2f).coerceAtLeast(2f)
    val innerH = (h - pad * 2f).coerceAtLeast(2f)
    val baseThumbW = innerW / count
    val stretchCap = (baseThumbW * 0.12f).coerceAtMost(8.dp.toPx())
    val stretchPx = (3.5.dp.toPx() * press + 6.dp.toPx() * fractionalMotion)
        .coerceAtMost(stretchCap)
    val squashPx = (0.8.dp.toPx() * fractionalMotion + 0.4.dp.toPx() * press)
        .coerceAtMost(1.6.dp.toPx())
    val thumbW = (baseThumbW + stretchPx).coerceAtMost(innerW)
    val thumbH = (innerH - squashPx).coerceAtLeast(innerH * 0.90f)
    val minCenterX = pad + baseThumbW * 0.5f
    val maxCenterX = (w - pad - baseThumbW * 0.5f).coerceAtLeast(minCenterX)
    val rawCenterX = minCenterX + (maxCenterX - minCenterX) * (visualIdx / maxIdx)
    val thumbCenterX = rawCenterX.coerceIn(
        pad + thumbW * 0.5f - 0.5.dp.toPx(),
        w - pad - thumbW * 0.5f + 0.5.dp.toPx()
    )
    val thumbCenterY = h * 0.5f
    val thumbLeft = thumbCenterX - thumbW * 0.5f
    val thumbTop = thumbCenterY - thumbH * 0.5f
    val thumbRadius = thumbH * 0.5f
    val thumbCorner = CornerRadius(thumbRadius, thumbRadius)

    // 3. Subtle hairline dividers between inactive adjacent segments (fades cleanly under thumb)
    if (count >= 3) {
        val divHalfH = innerH * 0.19f
        val divStrokePx = 0.9.dp.toPx()
        val divBaseAlpha = if (isDark) 0.11f else 0.08f
        val divColor = if (isDark) Color.White else Color.Black
        val thumbPadHalf = thumbW * 0.5f + 4.dp.toPx()
        for (i in 1 until count) {
            val divX = pad + baseThumbW * i
            val dist = abs(divX - thumbCenterX)
            val fade = ((dist - thumbPadHalf * 0.65f) / (baseThumbW * 0.40f)).coerceIn(0f, 1f)
            if (fade > 0.02f) {
                drawLine(
                    color = divColor.copy(alpha = divBaseAlpha * fade),
                    start = Offset(divX, thumbCenterY - divHalfH),
                    end = Offset(divX, thumbCenterY + divHalfH),
                    strokeWidth = divStrokePx,
                    cap = StrokeCap.Round
                )
            }
        }
    }

    // 4. Soft single outer track hairline rim (replaces previous heavy double border)
    val trackStrokePx = 0.85.dp.toPx()
    val halfTrackStroke = trackStrokePx * 0.5f
    cache.outerRimBrush?.let {
        drawRoundRect(
            brush = it,
            topLeft = Offset(halfTrackStroke, halfTrackStroke),
            size = Size(w - trackStrokePx, h - trackStrokePx),
            cornerRadius = CornerRadius(trackRadius - halfTrackStroke, trackRadius - halfTrackStroke),
            style = cache.trackStroke
        )
    }

    // 5. Layered soft elevation shadow under the floating glass lens
    val shadowY1 = 0.9.dp.toPx() + 0.4.dp.toPx() * press
    val shadowY2 = 2.2.dp.toPx() + 0.9.dp.toPx() * press
    drawRoundRect(
        color = Color.Black.copy(alpha = if (isDark) 0.24f else 0.06f),
        topLeft = Offset(thumbLeft - 0.5.dp.toPx(), thumbTop + shadowY2),
        size = Size(thumbW + 1.dp.toPx(), thumbH),
        cornerRadius = thumbCorner
    )
    drawRoundRect(
        color = Color.Black.copy(alpha = if (isDark) 0.32f else 0.10f),
        topLeft = Offset(thumbLeft, thumbTop + shadowY1),
        size = Size(thumbW, thumbH),
        cornerRadius = thumbCorner
    )

    // 6. Luminous translucent crystal pill body (clipped so all reflections hug pill contour)
    val lift = (press * 0.55f + fractionalMotion * 0.45f).coerceIn(0f, 1f)
    thumbClipPath.rewind()
    thumbClipPath.addRoundRect(
        androidx.compose.ui.geometry.RoundRect(
            left = thumbLeft,
            top = thumbTop,
            right = thumbLeft + thumbW,
            bottom = thumbTop + thumbH,
            cornerRadius = thumbCorner
        )
    )

    val glassAccent = lerp(primary, Color.White, if (isDark) 0.36f else 0.18f)
    clipPath(thumbClipPath) {
        if (isDark) {
            // Smoked-silver luminous frosted glass — bright enough to float effortlessly over
            // obsidian wells without turning into an opaque dark navy/plum sticker.
            val topTint = lerp(Color.White, surfaceTintBase, 0.20f)
                .copy(alpha = 0.22f + 0.06f * lift)
            val midTint = lerp(surfaceTintBase, primary, 0.14f)
                .copy(alpha = 0.16f + 0.04f * lift)
            val bottomTint = lerp(surfaceTintBase, primary, 0.24f)
                .copy(alpha = 0.20f + 0.05f * lift)
            drawRect(
                brush = Brush.verticalGradient(
                    0.0f to topTint,
                    0.48f to midTint,
                    1.0f to bottomTint,
                    startY = thumbTop,
                    endY = thumbTop + thumbH
                ),
                topLeft = Offset(thumbLeft, thumbTop),
                size = Size(thumbW, thumbH)
            )

            // Contained subtle inner optical refraction glow tinted strictly by primary
            val glowRadius = (thumbW * 0.62f).coerceAtLeast(thumbH * 0.85f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        glassAccent.copy(alpha = 0.16f + 0.08f * lift),
                        Color.Transparent
                    ),
                    center = Offset(thumbCenterX, thumbTop + thumbH * 0.86f),
                    radius = glowRadius
                ),
                radius = glowRadius,
                center = Offset(thumbCenterX, thumbTop + thumbH * 0.86f)
            )

            // Delicate top meniscus sheen (fades smoothly inside the upper 22% of the lens)
            drawRect(
                brush = Brush.verticalGradient(
                    0.0f to Color.White.copy(alpha = 0.22f + 0.08f * lift),
                    0.55f to Color.White.copy(alpha = 0.05f),
                    1.0f to Color.Transparent,
                    startY = thumbTop,
                    endY = thumbTop + thumbH * 0.28f
                ),
                topLeft = Offset(thumbLeft, thumbTop),
                size = Size(thumbW, thumbH * 0.28f)
            )
        } else {
            val topAlpha = (0.98f - 0.10f * lift).coerceIn(0.84f, 0.99f)
            val bottomAlpha = (0.92f - 0.12f * lift).coerceIn(0.76f, 0.95f)
            val bottomTint = lerp(Color.White, primary, 0.07f + 0.05f * lift)
            drawRect(
                brush = Brush.verticalGradient(
                    0.0f to Color.White.copy(alpha = topAlpha),
                    0.65f to Color.White.copy(alpha = (topAlpha + bottomAlpha) * 0.5f),
                    1.0f to bottomTint.copy(alpha = bottomAlpha),
                    startY = thumbTop,
                    endY = thumbTop + thumbH
                ),
                topLeft = Offset(thumbLeft, thumbTop),
                size = Size(thumbW, thumbH)
            )

            // Soft bottom caustic tint inside the pearl thumb
            val glowRadius = (thumbW * 0.65f).coerceAtLeast(thumbH * 0.85f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        primary.copy(alpha = 0.09f + 0.06f * lift),
                        Color.Transparent
                    ),
                    center = Offset(thumbCenterX, thumbTop + thumbH * 0.92f),
                    radius = glowRadius
                ),
                radius = glowRadius,
                center = Offset(thumbCenterX, thumbTop + thumbH * 0.92f)
            )
        }
    }

    // 7. Precision Fresnel specular rim hugging the entire glass pill
    val rimPx = 0.95.dp.toPx()
    val halfRim = rimPx * 0.5f
    drawRoundRect(
        brush = Brush.linearGradient(
            0.0f to Color.White.copy(alpha = if (isDark) 0.46f + 0.14f * lift else 0.98f),
            0.38f to Color.White.copy(alpha = if (isDark) 0.14f else 0.52f),
            0.72f to if (isDark) glassAccent.copy(alpha = 0.16f) else Color.Black.copy(alpha = 0.04f),
            1.0f to if (isDark) glassAccent.copy(alpha = 0.42f + 0.12f * lift) else primary.copy(alpha = 0.22f),
            start = Offset(thumbLeft, thumbTop),
            end = Offset(thumbLeft + thumbW, thumbTop + thumbH)
        ),
        topLeft = Offset(thumbLeft + halfRim, thumbTop + halfRim),
        size = Size(thumbW - rimPx, thumbH - rimPx),
        cornerRadius = CornerRadius(thumbRadius - halfRim, thumbRadius - halfRim),
        style = cache.thumbRimStroke
    )
}

/**
 * Tactile two-option liquid-glass segmented sliding pill matching [LiquidGlassSwitch].
 *
 * Supports both tapping either option and smoothly dragging/sliding the elastic crystal-glass
 * thumb horizontally across the smoked-obsidian (dark) or porcelain-frost (light) capsule well,
 * with midpoint haptic feedback and zero recompositions during glide animations.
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
            spring(dampingRatio = 0.72f, stiffness = 380f)
        },
        label = "liquid_segmented_progress"
    )

    val pressState = animateFloatAsState(
        targetValue = if ((leftPressed || rightPressed || isDragging) && enabled) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.68f, stiffness = 480f),
        label = "liquid_segmented_press"
    )

    val visualLeftSelected = if (isDragging) dragFraction < 0.5f else isLeftSelected
    val baseTrackTint = if (isDark) {
        Color.Black.copy(alpha = 0.34f)
    } else {
        onSurface.copy(alpha = 0.055f)
    }
    val thumbClipPath = remember { Path() }
    val drawCache = remember { SegmentedSliderDrawCache() }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = SegmentedTrackMinHeight)
            .onSizeChanged { trackWidthPx = it.width.toFloat() }
            .graphicsLayer {
                val p = pressState.value
                scaleX = 1f + 0.008f * p
                scaleY = 1f - 0.006f * p
                alpha = if (enabled) 1f else 0.42f
            }
            .liquidGlass(
                shape = CircleShape,
                tier = LiquidGlassTier.CHIP,
                tint = baseTrackTint,
                borderColor = Color.Transparent,
                borderWidth = 0.dp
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
        Canvas(modifier = Modifier.matchParentSize()) {
            val rawProgress = progressState.value
            val pClamped = rawProgress.coerceIn(0f, 1f)
            val motionStretch = sin(pClamped * PI).toFloat().coerceIn(0f, 1f)
            drawSegmentedGlassTrackAndThumb(
                thumbClipPath = thumbClipPath,
                cache = drawCache,
                count = 2,
                rawIndex = rawProgress,
                isRtl = isRtl,
                isDark = isDark,
                primary = primary,
                surfaceTintBase = surfaceVariant,
                press = pressState.value.coerceIn(0f, 1f),
                fractionalMotion = motionStretch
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
                    if (!isDragging && currentEnabled && !currentIsLeft) {
                        view.performTickHaptic()
                        currentOnChange(true)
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
                    if (!isDragging && currentEnabled && currentIsLeft) {
                        view.performTickHaptic()
                        currentOnChange(false)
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
    val isFemale = LocalFlightLogColors.current.isFemale
    val textColor by animateColorAsState(
        targetValue = when {
            selected && isDark -> Color.White
            selected -> colorScheme.primary
            isDark && !isFemale -> Color.White.copy(alpha = 0.62f)
            isDark -> colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
            else -> colorScheme.onSurfaceVariant.copy(alpha = 0.78f)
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
            .heightIn(min = 44.dp)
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
            .padding(horizontal = 10.dp, vertical = 9.dp),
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
 * Multi-option liquid-glass segmented sliding pill (e.g. 3-option app theme bar or 3-option
 * widget theme bar) matching [LiquidGlassSegmentedSlider] with elastic gliding crystal lens,
 * subtle inactive segment dividers, haptic ticks across segments, and precision Fresnel rims.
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
    val isFemale = LocalFlightLogColors.current.isFemale
    val colorScheme = MaterialTheme.colorScheme
    val primary = colorScheme.primary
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
            spring(dampingRatio = 0.72f, stiffness = 380f)
        },
        label = "liquid_multi_segmented_pos"
    )

    val pressState = animateFloatAsState(
        targetValue = if ((anyPressed || isDragging) && enabled) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.68f, stiffness = 480f),
        label = "liquid_multi_segmented_press"
    )

    val visualSelectedIndex = if (isDragging) {
        dragIndexFloat.roundToInt().coerceIn(0, count - 1)
    } else {
        safeSelected
    }

    val baseTrackTint = if (isDark) {
        Color.Black.copy(alpha = 0.34f)
    } else {
        onSurface.copy(alpha = 0.055f)
    }
    val thumbClipPath = remember { Path() }
    val drawCache = remember { SegmentedSliderDrawCache() }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 50.dp)
            .onSizeChanged { trackWidthPx = it.width.toFloat() }
            .graphicsLayer {
                val p = pressState.value
                scaleX = 1f + 0.007f * p
                scaleY = 1f - 0.005f * p
                alpha = if (enabled) 1f else 0.42f
            }
            .liquidGlass(
                shape = CircleShape,
                tier = LiquidGlassTier.CHIP,
                tint = baseTrackTint,
                borderColor = Color.Transparent,
                borderWidth = 0.dp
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
                        val desired = dragIndexFloat.roundToInt().coerceIn(0, count - 1)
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
                        val rounded = next.roundToInt().coerceIn(0, count - 1)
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
            val rawIdx = animatedIndexState.value
            val frac = (rawIdx % 1f).let { if (it < 0f) it + 1f else it }
            val fractionalMotion = sin(frac * PI).toFloat().coerceIn(0f, 1f)
            drawSegmentedGlassTrackAndThumb(
                thumbClipPath = thumbClipPath,
                cache = drawCache,
                count = count,
                rawIndex = rawIdx,
                isRtl = isRtl,
                isDark = isDark,
                primary = primary,
                surfaceTintBase = surfaceVariant,
                press = pressState.value.coerceIn(0f, 1f),
                fractionalMotion = fractionalMotion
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
                    targetValue = when {
                        isSelected && isDark -> Color.White
                        isSelected -> colorScheme.primary
                        isDark && !isFemale -> Color.White.copy(alpha = 0.62f)
                        isDark -> colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
                        else -> colorScheme.onSurfaceVariant.copy(alpha = 0.78f)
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
                                if (!isDragging && currentEnabled && idx != currentSelected) {
                                    view.performTickHaptic()
                                    currentOnSelect(idx)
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
