package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.FlightEntry
import com.example.ui.components.AppIcons
import com.example.ui.components.EntryListItemCard
import com.example.ui.components.FlightMotion
import com.example.ui.components.performConfirmHaptic
import com.example.ui.theme.LocalFlightLogColors
import kotlin.math.abs
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

internal data class EntrySwipeMetrics(
    val rowWidthPx: Float,
    val favoriteTriggerPx: Float,
    val favoriteDisarmPx: Float,
    val favoriteMaxVisualPx: Float,
    val deleteTriggerPx: Float,
    val flingVelocityPx: Float
)

internal enum class EntrySwipeOutcome {
    NONE,
    TOGGLE_FAVORITE,
    SCHEDULE_DELETE
}

internal fun computeEntrySwipeMetrics(
    rowWidthPx: Float,
    density: Float
): EntrySwipeMetrics {
    val safeWidth = rowWidthPx.coerceAtLeast(1f)
    val safeDensity = density.coerceAtLeast(0.5f)
    val minFav = (64f * safeDensity).coerceAtMost(safeWidth * 0.45f)
    val maxFav = (96f * safeDensity).coerceAtMost(safeWidth * 0.55f).coerceAtLeast(minFav)
    val favTrigger = (safeWidth * 0.24f).coerceIn(minFav, maxFav)
    val favMaxVisual = (favTrigger * 1.48f).coerceAtMost(safeWidth * 0.62f).coerceAtLeast(favTrigger + 1f)
    val deleteTrigger = (safeWidth * 0.30f)
        .coerceAtLeast((84f * safeDensity).coerceAtMost(safeWidth * 0.55f))
    return EntrySwipeMetrics(
        rowWidthPx = safeWidth,
        favoriteTriggerPx = favTrigger,
        favoriteDisarmPx = favTrigger * 0.72f,
        favoriteMaxVisualPx = favMaxVisual,
        deleteTriggerPx = deleteTrigger,
        flingVelocityPx = 680f * safeDensity
    )
}

/**
 * Maps raw horizontal drag displacement into a bounded visual card offset:
 * - Left drag (`<= 0`): 1:1 up to `-rowWidthPx` for smooth swipe-to-delete dismissal.
 * - Right drag (`0..favoriteTriggerPx`): 1:1 crisp pull up to the favorite arm threshold.
 * - Excessive right drag (`> favoriteTriggerPx`): smooth hyperbolic rubber-band capped strictly
 *   below [EntrySwipeMetrics.favoriteMaxVisualPx], so over-dragging can never push the card off
 *   screen or destabilize state.
 */
internal fun mapRawDragToVisualOffset(
    rawDragX: Float,
    metrics: EntrySwipeMetrics
): Float {
    if (rawDragX <= 0f) {
        return rawDragX.coerceIn(-metrics.rowWidthPx, 0f)
    }
    val trigger = metrics.favoriteTriggerPx
    if (rawDragX <= trigger) {
        return rawDragX
    }
    val excess = rawDragX - trigger
    val extraCap = (metrics.favoriteMaxVisualPx - trigger).coerceAtLeast(1f)
    val damped = (excess * extraCap) / (excess + extraCap * 1.45f)
    return trigger + damped
}

internal fun visualOffsetToRawDrag(
    visualOffsetX: Float,
    metrics: EntrySwipeMetrics
): Float {
    val trigger = metrics.favoriteTriggerPx
    if (visualOffsetX <= trigger) {
        return visualOffsetX.coerceIn(-metrics.rowWidthPx, trigger)
    }
    val extraCap = (metrics.favoriteMaxVisualPx - trigger).coerceAtLeast(1f)
    val damped = (visualOffsetX - trigger).coerceIn(0f, extraCap * 0.96f)
    return (trigger + (damped * extraCap * 1.45f) / (extraCap - damped))
        .coerceAtMost(metrics.rowWidthPx)
}

/** Hysteresis latch preventing threshold jitter while hovering around the favorite trigger. */
internal fun updateFavoriteArmed(
    previouslyArmed: Boolean,
    visualOffsetX: Float,
    metrics: EntrySwipeMetrics
): Boolean = if (!previouslyArmed) {
    visualOffsetX >= metrics.favoriteTriggerPx
} else {
    visualOffsetX >= metrics.favoriteDisarmPx
}

/**
 * Resolves the single gesture outcome on finger release/cancellation.
 * Once [favoriteArmed] is latched, even an excessive right drag or slight backward thumb roll
 * on lift reliably commits [EntrySwipeOutcome.TOGGLE_FAVORITE] exactly once.
 */
internal fun resolveSwipeOutcome(
    visualOffsetX: Float,
    velocityX: Float,
    favoriteArmed: Boolean,
    canFavorite: Boolean,
    canDelete: Boolean,
    metrics: EntrySwipeMetrics
): EntrySwipeOutcome {
    if (visualOffsetX > 0f && canFavorite) {
        val quickRightFling = visualOffsetX >= metrics.favoriteTriggerPx * 0.50f &&
            velocityX >= metrics.flingVelocityPx
        return if (favoriteArmed || quickRightFling) {
            EntrySwipeOutcome.TOGGLE_FAVORITE
        } else {
            EntrySwipeOutcome.NONE
        }
    }
    if (visualOffsetX < 0f && canDelete) {
        val pulledFarEnough = -visualOffsetX >= metrics.deleteTriggerPx
        val quickLeftFling = -visualOffsetX >= metrics.deleteTriggerPx * 0.45f &&
            velocityX <= -metrics.flingVelocityPx
        return if (pulledFarEnough || quickLeftFling) {
            EntrySwipeOutcome.SCHEDULE_DELETE
        } else {
            EntrySwipeOutcome.NONE
        }
    }
    return EntrySwipeOutcome.NONE
}

private data class EntrySwipeVisual(
    val bg: Color,
    val fg: Color,
    val alignment: Alignment,
    val icon: ImageVector,
    val label: String
)

/**
 * Deterministic horizontal swipe container for history entries:
 * - Right-swipe uses a bounded rubber-band pull with hysteresis and a single token-guarded
 *   favorite toggle on release (never invoked mid-drag, immune to over-drag and repeated calls).
 * - The favorite/unfavorite hint snapshots `entry.isFavorite` when a drag begins and stays locked
 *   until the non-overshooting spring-back finishes at `0f`, eliminating label/icon flickering.
 * - Left-swipe slides the card out and reveals [PendingDeleteUndoSlot] with smooth Undo return.
 */
@Composable
internal fun SwipeableEntryRow(
    entry: FlightEntry,
    intervalMillis: Long?,
    isMutating: Boolean,
    isPendingDelete: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onToggleFavorite: (String) -> Unit,
    onScheduleDelete: (FlightEntry) -> Unit,
    onUndoDelete: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val view = LocalView.current
    val density = LocalDensity.current
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val isDark = LocalFlightLogColors.current.isDark
    val scope = rememberCoroutineScope()

    val currentEntry by rememberUpdatedState(entry)
    val currentIsMutating by rememberUpdatedState(isMutating)
    val currentIsPendingDelete by rememberUpdatedState(isPendingDelete)
    val currentOnToggleFavorite by rememberUpdatedState(onToggleFavorite)
    val currentOnScheduleDelete by rememberUpdatedState(onScheduleDelete)
    val currentOnUndoDelete by rememberUpdatedState(onUndoDelete)

    val settleAnim = remember(entry.id) { Animatable(0f) }
    val dragOffsetState = remember(entry.id) { mutableFloatStateOf(0f) }
    var rowWidthPx by remember(entry.id) { mutableFloatStateOf(0f) }
    var rawDragX by remember(entry.id) { mutableFloatStateOf(0f) }

    var isDragging by remember(entry.id) { mutableStateOf(false) }
    var isCommittingFavorite by remember(entry.id) { mutableStateOf(false) }
    var isFavoriteArmed by remember(entry.id) { mutableStateOf(false) }
    var isDeleteArmed by remember(entry.id) { mutableStateOf(false) }
    var lockedFavoriteState by remember(entry.id) { mutableStateOf<Boolean?>(null) }
    var activeGestureToken by remember(entry.id) { mutableIntStateOf(0) }
    var committedGestureToken by remember(entry.id) { mutableIntStateOf(-1) }
    var settleJob by remember(entry.id) { mutableStateOf<Job?>(null) }

    // Smoothly slide the card back in when the user taps Undo, or keep it parked when pending delete.
    LaunchedEffect(isPendingDelete) {
        if (!isPendingDelete) {
            if (!isDragging && !isCommittingFavorite && settleAnim.value < -0.5f) {
                settleJob?.cancel()
                val token = activeGestureToken
                settleJob = scope.launch {
                    try {
                        settleAnim.animateTo(
                            targetValue = 0f,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioNoBouncy,
                                stiffness = Spring.StiffnessMediumLow
                            )
                        )
                    } finally {
                        if (token == activeGestureToken && !isDragging) {
                            lockedFavoriteState = null
                        }
                    }
                }
            }
        } else if (!isDragging && rowWidthPx > 0f && settleJob?.isActive != true) {
            settleAnim.snapTo(-rowWidthPx)
        }
    }

    val currentMetrics = remember(rowWidthPx, density.density) {
        computeEntrySwipeMetrics(rowWidthPx, density.density)
    }
    val latestMetrics by rememberUpdatedState(currentMetrics)

    val draggableState = rememberDraggableState { delta ->
        if (!isDragging) return@rememberDraggableState
        if (currentIsPendingDelete || currentIsMutating || isCommittingFavorite) {
            val token = activeGestureToken
            val frozen = dragOffsetState.floatValue
            isFavoriteArmed = false
            isDeleteArmed = false
            settleJob?.cancel()
            settleJob = scope.launch(start = CoroutineStart.UNDISPATCHED) {
                settleAnim.snapTo(frozen)
                isDragging = false
                if (!currentIsPendingDelete) {
                    settleAnim.animateTo(
                        targetValue = 0f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        )
                    )
                }
                if (token == activeGestureToken) {
                    lockedFavoriteState = null
                }
            }
            return@rememberDraggableState
        }

        val metrics = latestMetrics
        val signedDelta = if (isRtl) -delta else delta
        rawDragX = (rawDragX + signedDelta).coerceIn(-metrics.rowWidthPx, metrics.rowWidthPx)
        val visual = mapRawDragToVisualOffset(rawDragX, metrics)
        dragOffsetState.floatValue = visual

        if (visual > 0f && lockedFavoriteState == null) {
            lockedFavoriteState = currentEntry.isFavorite
        }

        val nextFavArmed = updateFavoriteArmed(isFavoriteArmed, visual, metrics)
        if (nextFavArmed && !isFavoriteArmed) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
        isFavoriteArmed = nextFavArmed

        val nextDelArmed = -visual >= metrics.deleteTriggerPx
        if (nextDelArmed && !isDeleteArmed) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
        isDeleteArmed = nextDelArmed
    }

    val cardAlpha by animateFloatAsState(
        targetValue = if (isPendingDelete) 0f else 1f,
        animationSpec = tween(durationMillis = if (isPendingDelete) 170 else 200),
        label = "swipe_card_alpha"
    )
    val rowShape = remember { RoundedCornerShape(18.dp) }

    val favSwipeBaseBg = MaterialTheme.colorScheme.tertiaryContainer
    val delSwipeBaseBg = MaterialTheme.colorScheme.errorContainer
    val favSwipeBrush = remember(favSwipeBaseBg) {
        Brush.horizontalGradient(listOf(favSwipeBaseBg, favSwipeBaseBg.copy(alpha = 0.35f)))
    }
    val delSwipeBrush = remember(delSwipeBaseBg) {
        Brush.horizontalGradient(listOf(delSwipeBaseBg.copy(alpha = 0.35f), delSwipeBaseBg))
    }

    val showBackground by remember(entry.id) {
        derivedStateOf {
            !isPendingDelete && (
                isCommittingFavorite ||
                    abs(if (isDragging) dragOffsetState.floatValue else settleAnim.value) > 0.5f
                )
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(rowShape)
            .onSizeChanged { size ->
                val w = size.width.toFloat()
                if (w > 0f) {
                    rowWidthPx = w
                    if (currentIsPendingDelete && !isDragging && settleJob?.isActive != true) {
                        scope.launch { settleAnim.snapTo(-w) }
                    }
                }
            }
            .draggable(
                state = draggableState,
                orientation = Orientation.Horizontal,
                enabled = !isPendingDelete,
                onDragStarted = {
                    if (currentIsPendingDelete || currentIsMutating || isCommittingFavorite || rowWidthPx <= 1f) {
                        return@draggable
                    }
                    val startVisual = settleAnim.value
                    settleJob?.cancel()
                    settleJob = null
                    val metrics = computeEntrySwipeMetrics(rowWidthPx, density.density)
                    rawDragX = visualOffsetToRawDrag(startVisual, metrics)
                    dragOffsetState.floatValue = startVisual
                    if (lockedFavoriteState == null) {
                        lockedFavoriteState = currentEntry.isFavorite
                    }
                    isFavoriteArmed = startVisual >= metrics.favoriteTriggerPx
                    isDeleteArmed = -startVisual >= metrics.deleteTriggerPx
                    activeGestureToken += 1
                    isDragging = true
                },
                onDragStopped = { velocity ->
                    if (!isDragging) return@draggable
                    val token = activeGestureToken
                    val finalVisual = dragOffsetState.floatValue
                    val wasFavArmed = isFavoriteArmed
                    val metrics = computeEntrySwipeMetrics(rowWidthPx, density.density)
                    val signedVelocity = if (isRtl) -velocity else velocity
                    val canAct = !currentIsMutating && !currentIsPendingDelete
                    val outcome = resolveSwipeOutcome(
                        visualOffsetX = finalVisual,
                        velocityX = signedVelocity,
                        favoriteArmed = wasFavArmed,
                        canFavorite = canAct,
                        canDelete = canAct,
                        metrics = metrics
                    )
                    isFavoriteArmed = false
                    isDeleteArmed = false
                    settleJob?.cancel()
                    // Launch on the composable scope so toggling draggable never aborts settlement.
                    settleJob = scope.launch(start = CoroutineStart.UNDISPATCHED) {
                        settleAnim.snapTo(finalVisual)
                        if (token != activeGestureToken) return@launch
                        isDragging = false
                        when (outcome) {
                            EntrySwipeOutcome.TOGGLE_FAVORITE -> {
                                if (committedGestureToken != token && !currentIsMutating && !currentIsPendingDelete) {
                                    committedGestureToken = token
                                    isCommittingFavorite = true
                                    if (lockedFavoriteState == null) {
                                        lockedFavoriteState = currentEntry.isFavorite
                                    }
                                    view.performConfirmHaptic()
                                    currentOnToggleFavorite(currentEntry.id)
                                }
                                try {
                                    settleAnim.animateTo(
                                        targetValue = 0f,
                                        animationSpec = spring(
                                            dampingRatio = Spring.DampingRatioNoBouncy,
                                            stiffness = Spring.StiffnessMediumLow
                                        )
                                    )
                                } finally {
                                    if (token == activeGestureToken) {
                                        isCommittingFavorite = false
                                        lockedFavoriteState = null
                                    }
                                }
                            }
                            EntrySwipeOutcome.SCHEDULE_DELETE -> {
                                if (committedGestureToken != token && !currentIsMutating && !currentIsPendingDelete) {
                                    committedGestureToken = token
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    currentOnScheduleDelete(currentEntry)
                                }
                                try {
                                    settleAnim.animateTo(
                                        targetValue = -metrics.rowWidthPx,
                                        animationSpec = tween(
                                            durationMillis = 190,
                                            easing = FastOutSlowInEasing
                                        )
                                    )
                                } finally {
                                    if (token == activeGestureToken) {
                                        lockedFavoriteState = null
                                    }
                                }
                            }
                            EntrySwipeOutcome.NONE -> {
                                try {
                                    settleAnim.animateTo(
                                        targetValue = 0f,
                                        animationSpec = spring(
                                            dampingRatio = Spring.DampingRatioNoBouncy,
                                            stiffness = Spring.StiffnessMediumLow
                                        )
                                    )
                                } finally {
                                    if (token == activeGestureToken && !isDragging) {
                                        lockedFavoriteState = null
                                    }
                                }
                            }
                        }
                    }
                }
            )
            .testTag("swipe_row_${entry.id}")
    ) {
        if (showBackground && !isPendingDelete) {
            val visualOffset = if (isDragging) dragOffsetState.floatValue else settleAnim.value
            val direction = when {
                isCommittingFavorite -> 1
                visualOffset > 0.5f -> 1
                visualOffset < -0.5f -> -1
                else -> 0
            }
            if (direction != 0) {
                val metrics = currentMetrics
                val progress = if (direction > 0) {
                    (visualOffset / metrics.favoriteTriggerPx).coerceIn(0f, 1f)
                } else {
                    (-visualOffset / metrics.deleteTriggerPx).coerceIn(0f, 1f)
                }
                val isArmed = (direction > 0 && isFavoriteArmed) || (direction < 0 && isDeleteArmed)
                val iconScaleState = animateFloatAsState(
                    targetValue = when {
                        isArmed -> 1.24f
                        progress > 0.1f -> 1.0f
                        else -> 0.84f
                    },
                    animationSpec = FlightMotion.bouncySpring(),
                    label = "swipe_icon_scale"
                )
                val showAsUnfavorite = lockedFavoriteState ?: entry.isFavorite
                val visual = if (direction > 0) {
                    EntrySwipeVisual(
                        bg = favSwipeBaseBg,
                        fg = MaterialTheme.colorScheme.onTertiaryContainer,
                        alignment = Alignment.CenterStart,
                        icon = if (showAsUnfavorite) AppIcons.StarOutline else AppIcons.Star,
                        label = stringResource(
                            if (showAsUnfavorite) R.string.history_swipe_unfavorite
                            else R.string.history_swipe_favorite
                        )
                    )
                } else {
                    EntrySwipeVisual(
                        bg = delSwipeBaseBg,
                        fg = MaterialTheme.colorScheme.onErrorContainer,
                        alignment = Alignment.CenterEnd,
                        icon = AppIcons.DeleteOutline,
                        label = stringResource(R.string.history_swipe_delete)
                    )
                }
                val bgAlpha = (0.38f + progress * 0.62f).coerceIn(0f, 1f)
                val bgBrush = if (direction > 0) favSwipeBrush else delSwipeBrush
                Box(
                    modifier = Modifier.matchParentSize(),
                    contentAlignment = visual.alignment
                ) {
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .graphicsLayer { alpha = bgAlpha }
                            .background(bgBrush)
                    )
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .padding(horizontal = 20.dp),
                        contentAlignment = visual.alignment
                    ) {
                    val contentAlpha = (0.45f + progress * 0.55f).coerceIn(0f, 1f)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.graphicsLayer { alpha = contentAlpha }
                    ) {
                        if (direction < 0) {
                            Text(
                                text = visual.label,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = visual.fg,
                                modifier = Modifier.testTag("swipe_hint_${entry.id}")
                            )
                        }
                        Icon(
                            imageVector = visual.icon,
                            contentDescription = visual.label,
                            tint = visual.fg,
                            modifier = Modifier
                                .size(22.dp)
                                .graphicsLayer {
                                    val s = iconScaleState.value
                                    scaleX = s
                                    scaleY = s
                                }
                        )
                        if (direction > 0) {
                            Text(
                                text = visual.label,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = visual.fg,
                                modifier = Modifier.testTag("swipe_hint_${entry.id}")
                            )
                        }
                    }
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    val logicalOffset = if (isDragging) dragOffsetState.floatValue else settleAnim.value
                    translationX = if (isRtl) -logicalOffset else logicalOffset
                    alpha = cardAlpha
                }
        ) {
            EntryListItemCard(
                entry = entry,
                intervalMillis = intervalMillis,
                onClick = onClick,
                onLongClick = onLongClick,
                onToggleFavorite = { currentOnToggleFavorite(entry.id) }
            )
        }

        // Inline held-open undo slot preserving exact row height until countdown commits deletion
        AnimatedVisibility(
            visible = isPendingDelete,
            enter = fadeIn(tween(150)),
            exit = fadeOut(tween(130)),
            modifier = Modifier.matchParentSize()
        ) {
            PendingDeleteUndoSlot(
                entryId = entry.id,
                shape = rowShape,
                isDark = isDark,
                onUndo = {
                    view.performConfirmHaptic()
                    currentOnUndoDelete(entry.id)
                }
            )
        }
    }
}
