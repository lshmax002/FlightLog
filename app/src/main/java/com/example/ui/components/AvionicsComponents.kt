package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.domain.DateTimeUtils
import com.example.model.FlightEntry
import com.example.model.MoodTag
import com.example.ui.theme.LocalFlightLogColors
import com.example.ui.theme.MonoMetricStyle
import com.example.ui.theme.MonoReadoutStyle
import com.example.util.AppLocaleHelper

/**
 * Per-digit rolling odometer animated counter so only changed digits scroll with crisp spring physics.
 */
@Composable
fun AnimatedCounterDigit(
    count: Int,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier
) {
    var prevCount by remember { mutableIntStateOf(count) }
    val rising = count >= prevCount
    SideEffect { prevCount = count }
    val digits = count.toString()

    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        for (i in digits.indices) {
            val ch = digits[i]
            val slotKey = digits.length - i
            AnimatedContent(
                targetState = ch,
                transitionSpec = {
                    val enter = if (rising) {
                        slideInVertically(
                            animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium)
                        ) { (it * 0.72f).toInt() } + fadeIn(tween(180))
                    } else {
                        slideInVertically(
                            animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium)
                        ) { -(it * 0.72f).toInt() } + fadeIn(tween(180))
                    }
                    val exit = if (rising) {
                        slideOutVertically(tween(180, easing = FlightMotion.EmphasizedAccelerate)) { -(it * 0.65f).toInt() } +
                            fadeOut(tween(140))
                    } else {
                        slideOutVertically(tween(180, easing = FlightMotion.EmphasizedAccelerate)) { (it * 0.65f).toInt() } +
                            fadeOut(tween(140))
                    }
                    (enter togetherWith exit).using(SizeTransform(clip = false))
                },
                label = "odometer_slot_$slotKey"
            ) { char ->
                Text(
                    text = char.toString(),
                    style = style,
                    color = color,
                    softWrap = false
                )
            }
        }
    }
}

private const val HOLD_TO_DISSOLVE_DELAY_MS = 220L

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AvionicsCard(
    modifier: Modifier = Modifier,
    containerColor: Color = Color.Unspecified,
    borderColor: Color = Color.Unspecified,
    cornerRadius: Dp = 20.dp,
    glassTier: LiquidGlassTier = LiquidGlassTier.CARD,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    holdToDissolve: Boolean = false,
    onHoldStart: (() -> Unit)? = null,
    onHoldCancel: (() -> Unit)? = null,
    shouldIgnoreHoldTouch: () -> Boolean = { false },
    content: @Composable ColumnScope.() -> Unit
) {
    val primary = MaterialTheme.colorScheme.primary
    val shape = remember(cornerRadius) { RoundedCornerShape(cornerRadius) }
    val glassModifier = Modifier.liquidGlass(
        shape = shape,
        tier = glassTier,
        tint = containerColor,
        borderColor = borderColor
    )

    when {
        holdToDissolve && onHoldStart != null && onHoldCancel != null -> {
            val scope = rememberCoroutineScope()
            val latestOnClick by rememberUpdatedState(onClick)
            val latestOnHoldStart by rememberUpdatedState(onHoldStart)
            val latestOnHoldCancel by rememberUpdatedState(onHoldCancel)
            val latestShouldIgnore by rememberUpdatedState(shouldIgnoreHoldTouch)
            var fingerResting by remember { mutableStateOf(false) }
            val cushionBias by animateFloatAsState(
                targetValue = if (fingerResting) 1f else 0f,
                animationSpec = tween(durationMillis = if (fingerResting) 140 else 160),
                label = "hold_dissolve_cushion"
            )

            Surface(
                modifier = modifier
                    .graphicsLayer {
                        val s = 1f - 0.005f * cushionBias
                        scaleX = s
                        scaleY = s
                    }
                    .then(glassModifier)
                    .clip(shape)
                    .semantics(mergeDescendants = true) {
                        role = Role.Button
                        if (latestOnClick != null) {
                            onClick {
                                latestOnClick?.invoke()
                                true
                            }
                        }
                    }
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            if (latestShouldIgnore()) {
                                waitForUpOrCancellation()
                                return@awaitEachGesture
                            }
                            fingerResting = true
                            val slop = viewConfiguration.touchSlop
                            val boundsPadPx = 28.dp.toPx()
                            var holdEngaged = false
                            var aborted = false
                            val holdTimerJob = scope.launch {
                                delay(HOLD_TO_DISSOLVE_DELAY_MS)
                                holdEngaged = true
                                fingerResting = false
                                latestOnHoldStart()
                            }
                            try {
                                while (true) {
                                    val event = awaitPointerEvent(PointerEventPass.Main)
                                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                    if (!change.pressed || change.changedToUpIgnoreConsumed()) {
                                        if (!holdEngaged &&
                                            !aborted &&
                                            !change.isConsumed &&
                                            (change.position - down.position).getDistance() <= slop
                                        ) {
                                            change.consume()
                                            latestOnClick?.invoke()
                                        }
                                        break
                                    }
                                    if (!holdEngaged) {
                                        if (change.isConsumed || (change.position - down.position).getDistance() > slop) {
                                            aborted = true
                                            break
                                        }
                                    } else {
                                        val outOfCard = change.position.x < -boundsPadPx ||
                                            change.position.x > size.width + boundsPadPx ||
                                            change.position.y < -boundsPadPx ||
                                            change.position.y > size.height + boundsPadPx
                                        if (outOfCard) {
                                            aborted = true
                                            break
                                        }
                                        change.consume()
                                    }
                                }
                            } finally {
                                holdTimerJob.cancel()
                                fingerResting = false
                                if (holdEngaged) {
                                    latestOnHoldCancel()
                                }
                            }
                        }
                    },
                shape = shape,
                color = Color.Transparent,
                contentColor = MaterialTheme.colorScheme.onSurface,
                tonalElevation = 0.dp
            ) {
                Column(content = content)
            }
        }
        onLongClick != null -> {
            val interactionSource = remember { MutableInteractionSource() }
            Surface(
                modifier = modifier
                    .pressScale(interactionSource, pressedScale = 0.98f)
                    .then(glassModifier)
                    .clip(shape)
                    .combinedClickable(
                        interactionSource = interactionSource,
                        indication = ripple(bounded = true, color = primary),
                        onClick = { onClick?.invoke() },
                        onLongClick = onLongClick
                    ),
                shape = shape,
                color = Color.Transparent,
                contentColor = MaterialTheme.colorScheme.onSurface,
                tonalElevation = 0.dp
            ) {
                Column(content = content)
            }
        }
        onClick != null -> {
            val interactionSource = remember { MutableInteractionSource() }
            Surface(
                onClick = onClick,
                interactionSource = interactionSource,
                modifier = modifier
                    .pressScale(interactionSource, pressedScale = 0.98f)
                    .then(glassModifier),
                shape = shape,
                color = Color.Transparent,
                contentColor = MaterialTheme.colorScheme.onSurface,
                tonalElevation = 0.dp
            ) {
                Column(content = content)
            }
        }
        else -> {
            Surface(
                modifier = modifier.then(glassModifier),
                shape = shape,
                color = Color.Transparent,
                contentColor = MaterialTheme.colorScheme.onSurface,
                tonalElevation = 0.dp
            ) {
                Column(content = content)
            }
        }
    }
}

@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onBackground
        )
        if (actionLabel != null && onActionClick != null) {
            val view = LocalView.current
            TextButton(
                onClick = {
                    view.performTapHaptic()
                    onActionClick()
                }
            ) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
fun MoodBadge(
    mood: MoodTag,
    modifier: Modifier = Modifier
) {
    val isDark = LocalFlightLogColors.current.isDark
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (isDark) 0.48f else 0.56f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = if (isDark) 0.34f else 0.28f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = mood.icon,
                contentDescription = null,
                modifier = Modifier.size(13.dp),
                tint = MaterialTheme.colorScheme.primary
            )
            Text(
                text = stringResource(mood.labelRes),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }
    }
}

@Composable
fun IntensityDots(
    intensity: Int,
    modifier: Modifier = Modifier
) {
    val active = MaterialTheme.colorScheme.tertiary
    val inactive = LocalFlightLogColors.current.hairlineBorder
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        for (i in 1..5) {
            val lit = i <= intensity
            val dotColor by animateColorAsState(
                targetValue = if (lit) active else inactive,
                animationSpec = tween(180 + i * 24),
                label = "intensity_dot_color_$i"
            )
            val dotScaleState = animateFloatAsState(
                targetValue = if (lit) 1.06f else 0.86f,
                animationSpec = FlightMotion.bouncySpring(),
                label = "intensity_dot_scale_$i"
            )
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .graphicsLayer {
                        val s = dotScaleState.value
                        scaleX = s
                        scaleY = s
                    }
                    .clip(CircleShape)
                    .background(dotColor)
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EntryListItemCard(
    entry: FlightEntry,
    intervalMillis: Long?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    showDatePrefix: Boolean = false,
    onLongClick: (() -> Unit)? = null,
    onHoldDissolveStart: (() -> Unit)? = null,
    onHoldDissolveCancel: (() -> Unit)? = null,
    selectionMode: Boolean = false,
    selected: Boolean = false,
    onToggleFavorite: (() -> Unit)? = null
) {
    val activeLanguage by AppLocaleHelper.languageFlow.collectAsStateWithLifecycle()
    val timeText = remember(entry.occurredAtMillis, activeLanguage) {
        DateTimeUtils.formatTimeWithMillis(entry.occurredAtMillis)
    }
    val intervalText = if (intervalMillis != null) {
        val compact = remember(intervalMillis, activeLanguage) { DateTimeUtils.formatIntervalCompact(intervalMillis) }
        stringResource(R.string.counter_interval_prefix, compact)
    } else {
        stringResource(R.string.counter_first_record)
    }
    val defaultCardTint = liquidGlassDefaultTint(LiquidGlassTier.CARD)
    val containerColor by animateColorAsState(
        targetValue = if (selectionMode && selected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.44f)
        } else {
            defaultCardTint
        },
        animationSpec = tween(200, easing = FlightMotion.StandardEasing),
        label = "entry_card_bg"
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            selectionMode && selected -> MaterialTheme.colorScheme.primary
            entry.isFavorite -> MaterialTheme.colorScheme.tertiary.copy(alpha = 0.46f)
            else -> Color.Transparent
        },
        animationSpec = tween(220, easing = FlightMotion.StandardEasing),
        label = "entry_card_border"
    )
    val selectedScaleState = animateFloatAsState(
        targetValue = if (selectionMode && selected) 0.985f else 1f,
        animationSpec = FlightMotion.snappySpring(),
        label = "entry_card_sel_scale"
    )
    val showTrailingFavButton = !selectionMode && onToggleFavorite != null
    var touchOnFavStar by remember { mutableStateOf(false) }

    AvionicsCard(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                val s = selectedScaleState.value
                scaleX = s
                scaleY = s
            }
            .testTag("entry_card_${entry.id}"),
        containerColor = if (selectionMode && selected) containerColor else Color.Unspecified,
        borderColor = if ((selectionMode && selected) || entry.isFavorite) borderColor else Color.Unspecified,
        onClick = onClick,
        onLongClick = onLongClick,
        holdToDissolve = onHoldDissolveStart != null && onHoldDissolveCancel != null,
        onHoldStart = onHoldDissolveStart,
        onHoldCancel = onHoldDissolveCancel,
        shouldIgnoreHoldTouch = { touchOnFavStar },
        cornerRadius = 18.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = 16.dp,
                    end = if (showTrailingFavButton) 4.dp else 16.dp,
                    top = 12.dp,
                    bottom = 12.dp
                ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left avionics marker / selection checkbox with crisp morph
            AnimatedContent(
                targetState = selectionMode,
                transitionSpec = {
                    (scaleIn(FlightMotion.bouncySpring(), initialScale = 0.72f) + fadeIn(tween(160))) togetherWith
                        (scaleOut(tween(130), targetScale = 0.72f) + fadeOut(tween(120)))
                },
                label = "entry_leading_morph"
            ) { inSelection ->
                if (inSelection) {
                    val checkBg by animateColorAsState(
                        targetValue = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                        animationSpec = tween(160),
                        label = "sel_check_bg"
                    )
                    val checkBorder by animateColorAsState(
                        targetValue = if (selected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                        animationSpec = tween(160),
                        label = "sel_check_border"
                    )
                    Box(
                        modifier = Modifier.size(42.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(checkBg)
                                .border(width = 2.dp, color = checkBorder, shape = CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            androidx.compose.animation.AnimatedVisibility(
                                visible = selected,
                                enter = scaleIn(FlightMotion.bouncySpring(), initialScale = 0.4f) + fadeIn(tween(120)),
                                exit = scaleOut(tween(100), targetScale = 0.4f) + fadeOut(tween(100))
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                    tint = MaterialTheme.colorScheme.onPrimary
                                )
                            }
                        }
                    }
                } else {
                    val badgeBg by animateColorAsState(
                        targetValue = if (entry.isFavorite) {
                            MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.58f)
                        } else {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                        },
                        animationSpec = tween(240),
                        label = "entry_badge_bg"
                    )
                    val badgeTint by animateColorAsState(
                        targetValue = if (entry.isFavorite) MaterialTheme.colorScheme.tertiary
                        else MaterialTheme.colorScheme.primary,
                        animationSpec = tween(240),
                        label = "entry_badge_tint"
                    )
                    val isFemale = LocalFlightLogColors.current.isFemale
                    val excavatorPath = remember { Path() }
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(badgeBg),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isFemale) {
                            Canvas(modifier = Modifier.size(32.dp)) {
                                drawVectorExcavator(
                                    center = Offset(size.width * 0.44f, size.height * 0.56f),
                                    scalePx = 22.dp.toPx(),
                                    boomAngleDeg = if (entry.isFavorite) -44f else -38f,
                                    stickAngleDeg = if (entry.isFavorite) 68f else 66f,
                                    bucketAngleDeg = if (entry.isFavorite) 92f else 54f,
                                    beaconGlow = if (entry.isFavorite) 1f else 0.15f,
                                    scoopFill = if (entry.isFavorite) 1f else 0f,
                                    path = excavatorPath
                                )
                            }
                        } else {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Send,
                                contentDescription = null,
                                modifier = Modifier
                                    .size(18.dp)
                                    .rotate(-35f),
                                tint = badgeTint
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val fullDateText = remember(entry.occurredAtMillis, activeLanguage) {
                        DateTimeUtils.formatFullDate(entry.occurredAtMillis)
                    }
                    Column {
                        Text(
                            text = fullDateText,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(1.dp))
                        Text(
                            text = timeText,
                            style = MonoMetricStyle.copy(fontSize = 12.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    if (entry.isFavorite && !showTrailingFavButton) {
                        Icon(
                            imageVector = AppIcons.Star,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp),
                            tint = MaterialTheme.colorScheme.tertiary
                        )
                    }
                    if (entry.hiddenFromRecent) {
                        Icon(
                            imageVector = AppIcons.VisibilityOff,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                            tint = LocalFlightLogColors.current.mutedText
                        )
                    }
                    if (showDatePrefix) {
                        val monthDayText = remember(entry.occurredAtMillis, activeLanguage) {
                            DateTimeUtils.formatMonthDay(entry.occurredAtMillis)
                        }
                        Text(
                            text = monthDayText,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = "·",
                        style = MaterialTheme.typography.bodySmall,
                        color = LocalFlightLogColors.current.mutedText
                    )
                    Text(
                        text = intervalText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                val effectiveDurMs = entry.effectiveDurationMillis
                val hasMeta = entry.moodTags.isNotEmpty() || effectiveDurMs != null || entry.intensity != null
                if (hasMeta) {
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        itemVerticalAlignment = Alignment.CenterVertically
                    ) {
                        entry.moodTags.forEach { mood ->
                            MoodBadge(mood = mood)
                        }
                        effectiveDurMs?.let { durMs ->
                            val durLabel = remember(durMs) { DateTimeUtils.formatStopwatchMillis(durMs) }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(
                                    imageVector = AppIcons.Schedule,
                                    contentDescription = null,
                                    modifier = Modifier.size(13.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = durLabel,
                                    style = MonoReadoutStyle.copy(fontSize = MaterialTheme.typography.labelSmall.fontSize),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                        entry.intensity?.let { IntensityDots(intensity = it) }
                    }
                }

                val note = entry.note?.trim().orEmpty()
                if (note.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = note,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (showTrailingFavButton) {
                AnimatedFavoriteStarButton(
                    isFavorite = entry.isFavorite,
                    contentDescription = stringResource(
                        if (entry.isFavorite) R.string.cd_favorite_remove else R.string.cd_favorite_add
                    ),
                    onClick = onToggleFavorite,
                    iconSize = 20.dp,
                    modifier = Modifier
                        .testTag("entry_fav_${entry.id}")
                        .pointerInput(Unit) {
                            awaitEachGesture {
                                awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                                touchOnFavStar = true
                                try {
                                    while (true) {
                                        val ev = awaitPointerEvent(PointerEventPass.Initial)
                                        if (ev.changes.none { it.pressed }) break
                                    }
                                } finally {
                                    touchOnFavStar = false
                                }
                            }
                        }
                )
            } else if (!selectionMode) {
                Spacer(modifier = Modifier.width(6.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                    tint = LocalFlightLogColors.current.mutedText
                )
            }
        }
    }
}

@Composable
fun EmptyStateCard(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null
) {
    val isFemale = LocalFlightLogColors.current.isFemale
    AvionicsCard(
        modifier = modifier.fillMaxWidth(),
        cornerRadius = 24.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = if (isFemale) 14.dp else 24.dp,
                    vertical = if (isFemale) 16.dp else 28.dp
                ),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (isFemale) {
                OreTruckJourneyIllustration(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(144.dp)
                )
            } else {
                FlyingPaperPlaneIllustration()
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            if (actionLabel != null && onActionClick != null) {
                val view = LocalView.current
                Spacer(modifier = Modifier.height(16.dp))
                LiquidGlassButton(
                    onClick = {
                        view.performTapHaptic()
                        onActionClick()
                    },
                    shape = RoundedCornerShape(999.dp),
                    tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.80f),
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.72f)
                ) {
                    Text(
                        text = actionLabel,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun ErrorStateCard(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        AvionicsCard(modifier = Modifier.widthIn(max = 400.dp)) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.errorContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = AppIcons.ErrorOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(28.dp)
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = stringResource(R.string.error_load_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                val view = LocalView.current
                Spacer(modifier = Modifier.height(20.dp))
                LiquidGlassButton(
                    onClick = {
                        view.performTapHaptic()
                        onRetry()
                    },
                    shape = RoundedCornerShape(999.dp),
                    tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.80f),
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.72f),
                    modifier = Modifier.testTag("retry_load_button")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 22.dp, vertical = 12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.error_retry),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun LoadingStateBox(modifier: Modifier = Modifier) {
    val labelTransition = rememberInfiniteTransition(label = "loading_text")
    val alphaState = labelTransition.animateFloat(
        initialValue = 0.55f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(1_100, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "loading_alpha"
    )
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            RadarLoadingIndicator(size = 62.dp)
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = stringResource(R.string.loading_label),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.graphicsLayer { alpha = alphaState.value }
            )
        }
    }
}
