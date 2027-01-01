package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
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
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.LocalFlightLogColors
import com.kyant.backdrop.Backdrop
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.launch

@Immutable
data class NavDockItem(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private fun capsuleSpring() = spring<Float>(
    dampingRatio = 0.78f,
    stiffness = 460f
)

private fun computeTransitFactor(fraction: Float): Float =
    abs(sin(fraction.toDouble() * PI)).toFloat().coerceIn(0f, 1f)

private fun rubberBandFraction(raw: Float, maxIdx: Float): Float = when {
    raw < 0f -> (raw * 0.22f).coerceAtLeast(-0.10f)
    raw > maxIdx -> maxIdx + ((raw - maxIdx) * 0.22f).coerceAtMost(0.10f)
    else -> raw
}

/**
 * Clean, understated frosted capsule bottom navigation bar featuring:
 * - Slimmer translucent outer capsule with a whisper-thin hairline border (no glowing bottom bars)
 * - Soft flat-tinted active pill (soft primary tint in dark mode, clean crisp white pill in light mode)
 * - Direct horizontal finger sliding with soft rubber-band overscroll & haptic ticks
 * - Zero-recomposition GPU-layer tracking & bespoke animated icons on selection/re-tap
 */
@Composable
fun FloatingLiquidBottomBar(
    items: List<NavDockItem>,
    currentRoute: String?,
    backdrop: Backdrop?,
    isPagerScrolling: Boolean,
    pagerFractionProvider: () -> Float,
    onSelectTab: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    if (items.isEmpty()) return
    val extended = LocalFlightLogColors.current
    val isDark = extended.isDark
    val isFemale = extended.isFemale
    val primary = MaterialTheme.colorScheme.primary
    val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant
    val view = LocalView.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    val selectedIndex = items.indexOfFirst { it.route == currentRoute }.coerceAtLeast(0)
    val maxIndexFloat = (items.size - 1).coerceAtLeast(0).toFloat()
    val latestSelectedIndex by rememberUpdatedState(selectedIndex)
    val latestOnSelectTab by rememberUpdatedState(onSelectTab)
    val latestPagerFractionProvider by rememberUpdatedState(pagerFractionProvider)

    val dockShape = CircleShape
    val pillShape = CircleShape

    val springFraction = remember { Animatable(selectedIndex.toFloat()) }
    val dragFraction = remember { mutableFloatStateOf(Float.NaN) }
    val pagerFraction = remember { mutableFloatStateOf(selectedIndex.toFloat()) }
    var isDragging by remember { mutableStateOf(false) }
    var suppressPagerSyncUntilSettled by remember { mutableStateOf(false) }
    var hoveredIndex by remember { mutableIntStateOf(selectedIndex) }
    var reselectPulse by remember { mutableIntStateOf(0) }

    val visualFractionProvider: () -> Float = remember(isPagerScrolling, suppressPagerSyncUntilSettled, maxIndexFloat) {
        {
            val dragged = dragFraction.floatValue
            when {
                !dragged.isNaN() -> rubberBandFraction(dragged, maxIndexFloat)
                isPagerScrolling && !suppressPagerSyncUntilSettled -> pagerFraction.floatValue.coerceIn(0f, maxIndexFloat)
                else -> springFraction.value.coerceIn(0f, maxIndexFloat)
            }
        }
    }
    val activeFractionProvider: () -> Float = remember(isPagerScrolling, suppressPagerSyncUntilSettled, maxIndexFloat) {
        {
            visualFractionProvider().coerceIn(0f, maxIndexFloat)
        }
    }

    LaunchedEffect(isPagerScrolling) {
        if (!isPagerScrolling) {
            suppressPagerSyncUntilSettled = false
        }
    }

    LaunchedEffect(isDragging, isPagerScrolling, suppressPagerSyncUntilSettled) {
        if (!isDragging && isPagerScrolling && !suppressPagerSyncUntilSettled) {
            snapshotFlow { latestPagerFractionProvider() }
                .collect { frac ->
                    val clamped = frac.coerceIn(0f, maxIndexFloat)
                    pagerFraction.floatValue = clamped
                    val nearest = clamped.roundToInt().coerceIn(0, items.lastIndex)
                    if (nearest != hoveredIndex) {
                        hoveredIndex = nearest
                    }
                }
        }
    }

    LaunchedEffect(selectedIndex, isDragging, isPagerScrolling, suppressPagerSyncUntilSettled) {
        if (!isDragging && (!isPagerScrolling || suppressPagerSyncUntilSettled)) {
            hoveredIndex = selectedIndex
            if (abs(springFraction.value - selectedIndex.toFloat()) > 0.001f) {
                springFraction.animateTo(
                    targetValue = selectedIndex.toFloat(),
                    animationSpec = capsuleSpring()
                )
            }
        }
    }

    val dragScale by animateFloatAsState(
        targetValue = if (isDragging) 1f else 0f,
        animationSpec = spring(
            dampingRatio = 0.72f,
            stiffness = Spring.StiffnessMedium
        ),
        label = "frosted_nav_drag_lift"
    )

    val capsuleTint = remember(isDark, isFemale) {
        when {
            isDark && isFemale -> Color(0xFF1A142D).copy(alpha = 0.62f)
            isDark -> Color(0xFF0E1525).copy(alpha = 0.64f)
            isFemale -> Color(0xFFFFF7FA).copy(alpha = 0.78f)
            else -> Color(0xFFF6F9FD).copy(alpha = 0.80f)
        }
    }
    val capsuleBorderColor = remember(isDark, isFemale) {
        when {
            isDark -> Color.White.copy(alpha = 0.14f)
            isFemale -> Color(0xFFE9C6D4).copy(alpha = 0.65f)
            else -> Color(0xFFD5E0EC).copy(alpha = 0.78f)
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 328.dp)
            .height(58.dp)
            .liquidGlass(
                shape = dockShape,
                tier = LiquidGlassTier.BAR,
                tint = capsuleTint,
                borderColor = capsuleBorderColor,
                borderWidth = 0.8.dp,
                backdropOverride = backdrop
            )
            .clip(dockShape)
            .padding(4.dp)
    ) {
        val tabWidth = maxWidth / items.size
        val tabWidthPx = with(density) { tabWidth.toPx() }.coerceAtLeast(1f)
        val activeHighlightIndex = if (isDragging || (isPagerScrolling && !suppressPagerSyncUntilSettled)) {
            hoveredIndex
        } else {
            selectedIndex
        }

        val activePillColor = remember(isDark, isFemale, primary) {
            when {
                isDark -> primary.copy(alpha = 0.22f)
                isFemale -> Color.White.copy(alpha = 0.94f)
                else -> Color.White.copy(alpha = 0.94f)
            }
        }
        val activePillBorder = remember(isDark, isFemale, primary) {
            when {
                isDark -> primary.copy(alpha = 0.28f)
                isFemale -> primary.copy(alpha = 0.14f)
                else -> primary.copy(alpha = 0.12f)
            }
        }
        val lightPillShadow = remember(isDark) {
            if (isDark) Color.Transparent else Color.Black.copy(alpha = 0.05f)
        }

        // Clean, soft tinted sliding active pill (zero bottom glow bar)
        Box(
            modifier = Modifier
                .width(tabWidth)
                .fillMaxHeight()
                .graphicsLayer {
                    val vFrac = visualFractionProvider()
                    val clamped = vFrac.coerceIn(0f, maxIndexFloat)
                    val over = abs(vFrac - clamped)
                    val transit = computeTransitFactor(clamped)
                    translationX = vFrac * tabWidthPx
                    scaleX = 1f + transit * 0.09f + dragScale * 0.035f - over * 0.14f
                    scaleY = 1f - transit * 0.03f + dragScale * 0.045f + over * 0.06f
                }
                .drawWithCache {
                    val r = size.height / 2f
                    val corner = CornerRadius(r, r)
                    val strokeW = 0.75.dp.toPx()
                    val half = strokeW * 0.5f
                    val stroke = Stroke(width = strokeW)
                    val shadowOffset = 1.5.dp.toPx()

                    onDrawBehind {
                        if (!isDark) {
                            drawRoundRect(
                                color = lightPillShadow,
                                topLeft = Offset(0f, shadowOffset),
                                size = size,
                                cornerRadius = corner
                            )
                        }
                        drawRoundRect(
                            color = activePillColor,
                            size = size,
                            cornerRadius = corner
                        )
                        drawRoundRect(
                            color = activePillBorder,
                            topLeft = Offset(half, half),
                            size = Size(size.width - strokeW, size.height - strokeW),
                            cornerRadius = corner,
                            style = stroke
                        )
                    }
                }
        )

        Row(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(items.size, tabWidthPx) {
                    val touchSlop = viewConfiguration.touchSlop
                    awaitEachGesture {
                        val down = awaitFirstDown(
                            requireUnconsumed = false,
                            pass = PointerEventPass.Initial
                        )
                        val pointerId = down.id
                        var startedDrag = false
                        var totalDx = 0f
                        var totalDy = 0f
                        var lastX = down.position.x
                        var lastY = down.position.y

                        while (true) {
                            val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                            val change = event.changes.firstOrNull { it.id == pointerId } ?: break

                            if (!change.pressed) {
                                if (startedDrag) {
                                    change.consume()
                                    val finalVisualFrac = rubberBandFraction(
                                        if (dragFraction.floatValue.isNaN()) latestSelectedIndex.toFloat() else dragFraction.floatValue,
                                        maxIndexFloat
                                    )
                                    val targetIdx = hoveredIndex.coerceIn(0, items.lastIndex)
                                    dragFraction.floatValue = Float.NaN
                                    isDragging = false
                                    scope.launch {
                                        springFraction.snapTo(finalVisualFrac)
                                        springFraction.animateTo(
                                            targetValue = targetIdx.toFloat(),
                                            animationSpec = capsuleSpring()
                                        )
                                    }
                                    if (targetIdx != latestSelectedIndex) {
                                        suppressPagerSyncUntilSettled = true
                                        latestOnSelectTab(items[targetIdx].route)
                                    }
                                }
                                break
                            }

                            val dx = change.position.x - lastX
                            val dy = change.position.y - lastY
                            lastX = change.position.x
                            lastY = change.position.y

                            if (!startedDrag) {
                                totalDx += dx
                                totalDy += dy
                                if (abs(totalDy) > touchSlop && abs(totalDy) > abs(totalDx)) {
                                    break
                                }
                                if (abs(totalDx) > touchSlop && abs(totalDx) >= abs(totalDy)) {
                                    startedDrag = true
                                    isDragging = true
                                    change.consume()
                                    val rawFrac = (change.position.x / tabWidthPx) - 0.5f
                                    val hovered = rawFrac.coerceIn(0f, maxIndexFloat).roundToInt().coerceIn(0, items.lastIndex)
                                    dragFraction.floatValue = rawFrac
                                    hoveredIndex = hovered
                                    if (hovered != latestSelectedIndex) {
                                        view.performTickHaptic()
                                    }
                                }
                            } else {
                                change.consume()
                                val rawFrac = (change.position.x / tabWidthPx) - 0.5f
                                val hovered = rawFrac.coerceIn(0f, maxIndexFloat).roundToInt().coerceIn(0, items.lastIndex)
                                dragFraction.floatValue = rawFrac
                                if (hovered != hoveredIndex) {
                                    hoveredIndex = hovered
                                    view.performTickHaptic()
                                }
                            }
                        }

                        if (startedDrag && isDragging) {
                            val cancelFrac = rubberBandFraction(
                                if (dragFraction.floatValue.isNaN()) latestSelectedIndex.toFloat() else dragFraction.floatValue,
                                maxIndexFloat
                            )
                            dragFraction.floatValue = Float.NaN
                            isDragging = false
                            hoveredIndex = latestSelectedIndex
                            scope.launch {
                                springFraction.snapTo(cancelFrac)
                                springFraction.animateTo(
                                    targetValue = latestSelectedIndex.toFloat(),
                                    animationSpec = capsuleSpring()
                                )
                            }
                        }
                    }
                },
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEachIndexed { index, item ->
                val isHighlighted = index == activeHighlightIndex
                val isSelected = index == selectedIndex
                val activeColor = if (isDark) lerp(primary, Color.White, 0.22f) else primary
                val inactiveColor = onSurfaceVariant.copy(alpha = if (isDark) 0.72f else 0.68f)
                val tint by animateColorAsState(
                    targetValue = if (isHighlighted) activeColor else inactiveColor,
                    animationSpec = tween(160),
                    label = "nav_tab_tint_${item.route}"
                )
                val interactionSource = remember { MutableInteractionSource() }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(pillShape)
                        .selectable(
                            selected = isSelected,
                            role = Role.Tab,
                            interactionSource = interactionSource,
                            indication = ripple(bounded = true, color = primary),
                            onClick = {
                                if (isSelected) {
                                    reselectPulse += 1
                                    view.performTickHaptic()
                                } else {
                                    suppressPagerSyncUntilSettled = false
                                    onSelectTab(item.route)
                                }
                            }
                        )
                        .testTag("nav_tab_${item.route}"),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    AnimatedTabNavIcon(
                        route = item.route,
                        selected = isHighlighted,
                        selectedIcon = item.selectedIcon,
                        unselectedIcon = item.unselectedIcon,
                        contentDescription = item.label,
                        tint = tint,
                        reselectTrigger = if (isSelected) reselectPulse else 0,
                        modifier = Modifier.graphicsLayer {
                            val proximity = (1f - abs(activeFractionProvider() - index)).coerceIn(0f, 1f)
                            val s = 0.94f + 0.12f * proximity
                            scaleX = s
                            scaleY = s
                            translationY = (-0.8f * proximity) * density.density
                        }
                    )
                    Spacer(modifier = Modifier.height(1.dp))
                    Text(
                        text = item.label,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.5.sp,
                            letterSpacing = 0.15.sp,
                            fontWeight = if (isHighlighted) FontWeight.SemiBold else FontWeight.Medium
                        ),
                        color = tint,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.graphicsLayer {
                            val proximity = (1f - abs(activeFractionProvider() - index)).coerceIn(0f, 1f)
                            alpha = 0.72f + 0.28f * proximity
                        }
                    )
                }
            }
        }
    }
}

/**
 * Wide-screen adaptive navigation rail matching the clean frosted capsule dock aesthetic,
 * with a soft tinted sliding pill and bespoke animated icons.
 */
@Composable
fun FloatingLiquidNavigationRail(
    items: List<NavDockItem>,
    currentRoute: String?,
    onSelectTab: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    if (items.isEmpty()) return
    val extended = LocalFlightLogColors.current
    val isDark = extended.isDark
    val isFemale = extended.isFemale
    val primary = MaterialTheme.colorScheme.primary
    val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant
    val density = LocalDensity.current
    val railShape = remember { RoundedCornerShape(30.dp) }
    val pillShape = remember { RoundedCornerShape(22.dp) }

    val selectedIndex = items.indexOfFirst { it.route == currentRoute }.coerceAtLeast(0)
    val slotHeight = 58.dp
    val slotSpacing = 8.dp
    val stepPx = with(density) { (slotHeight + slotSpacing).toPx() }
    val slideIndex = remember { Animatable(selectedIndex.toFloat()) }
    var reselectPulse by remember { mutableIntStateOf(0) }

    LaunchedEffect(selectedIndex) {
        slideIndex.animateTo(
            targetValue = selectedIndex.toFloat(),
            animationSpec = capsuleSpring()
        )
    }

    val capsuleTint = remember(isDark, isFemale) {
        when {
            isDark && isFemale -> Color(0xFF1A142D).copy(alpha = 0.62f)
            isDark -> Color(0xFF0E1525).copy(alpha = 0.64f)
            isFemale -> Color(0xFFFFF7FA).copy(alpha = 0.78f)
            else -> Color(0xFFF6F9FD).copy(alpha = 0.80f)
        }
    }
    val capsuleBorderColor = remember(isDark, isFemale) {
        when {
            isDark -> Color.White.copy(alpha = 0.14f)
            isFemale -> Color(0xFFE9C6D4).copy(alpha = 0.65f)
            else -> Color(0xFFD5E0EC).copy(alpha = 0.78f)
        }
    }
    val activePillColor = remember(isDark, primary) {
        if (isDark) primary.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.94f)
    }
    val activePillBorder = remember(isDark, primary) {
        if (isDark) primary.copy(alpha = 0.28f) else primary.copy(alpha = 0.12f)
    }

    Box(
        modifier = modifier.width(72.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .liquidGlass(
                    shape = railShape,
                    tier = LiquidGlassTier.BAR,
                    tint = capsuleTint,
                    borderColor = capsuleBorderColor,
                    borderWidth = 0.8.dp
                )
                .padding(horizontal = 5.dp, vertical = 10.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(slotHeight)
                    .graphicsLayer {
                        val frac = slideIndex.value
                        val transit = computeTransitFactor(frac)
                        translationY = frac * stepPx
                        scaleY = 1f + transit * 0.08f
                        scaleX = 1f - transit * 0.03f
                    }
                    .clip(pillShape)
                    .background(activePillColor)
                    .border(0.75.dp, activePillBorder, pillShape)
            )

            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(slotSpacing)
            ) {
                items.forEachIndexed { index, item ->
                    val selected = index == selectedIndex
                    val activeColor = if (isDark) lerp(primary, Color.White, 0.22f) else primary
                    val tint by animateColorAsState(
                        targetValue = if (selected) activeColor else onSurfaceVariant.copy(alpha = if (isDark) 0.72f else 0.68f),
                        animationSpec = tween(160),
                        label = "rail_tab_tint_${item.route}"
                    )
                    val interactionSource = remember { MutableInteractionSource() }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(slotHeight)
                            .clip(pillShape)
                            .selectable(
                                selected = selected,
                                role = Role.Tab,
                                interactionSource = interactionSource,
                                indication = ripple(bounded = true, color = primary),
                                onClick = {
                                    if (selected) {
                                        reselectPulse += 1
                                    } else {
                                        onSelectTab(item.route)
                                    }
                                }
                            )
                            .testTag("nav_tab_${item.route}"),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        AnimatedTabNavIcon(
                            route = item.route,
                            selected = selected,
                            selectedIcon = item.selectedIcon,
                            unselectedIcon = item.unselectedIcon,
                            contentDescription = item.label,
                            tint = tint,
                            reselectTrigger = if (selected) reselectPulse else 0
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = item.label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.5.sp,
                                letterSpacing = 0.15.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                            ),
                            color = tint,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }
    }
}
