package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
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
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.DateTimeUtils
import com.example.model.FlightEntry
import com.example.model.MoodTag
import com.example.ui.theme.LocalFlightLogColors
import com.example.ui.theme.MonoMetricStyle
import com.example.ui.theme.MonoReadoutStyle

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

@Composable
fun EntryListItemCard(
    entry: FlightEntry,
    intervalMillis: Long?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    showDatePrefix: Boolean = false,
    onLongClick: (() -> Unit)? = null,
    selectionMode: Boolean = false,
    selected: Boolean = false,
    onToggleFavorite: (() -> Unit)? = null
) {
    val timeText = DateTimeUtils.formatTime(entry.occurredAtMillis)
    val intervalText = if (intervalMillis != null) {
        stringResource(R.string.counter_interval_prefix, DateTimeUtils.formatIntervalCompact(intervalMillis))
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
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(badgeBg),
                        contentAlignment = Alignment.Center
                    ) {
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

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val fullDateText = remember(entry.occurredAtMillis) {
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
                            style = MonoMetricStyle.copy(fontSize = 13.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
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
                    if (showDatePrefix) {
                        val monthDayText = remember(entry.occurredAtMillis) {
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

                val hasMeta = entry.moodTags.isNotEmpty() || entry.durationMinutes != null || entry.intensity != null
                if (hasMeta) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        entry.moodTags.forEach { mood ->
                            MoodBadge(mood = mood)
                        }
                        entry.durationMinutes?.let { mins ->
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
                                    text = stringResource(R.string.history_duration_value, mins),
                                    style = MonoReadoutStyle.copy(fontSize = MaterialTheme.typography.labelSmall.fontSize),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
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
                    modifier = Modifier.testTag("entry_fav_${entry.id}")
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
    AvionicsCard(
        modifier = modifier.fillMaxWidth(),
        cornerRadius = 24.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            val primary = MaterialTheme.colorScheme.primary
            val floatTransition = rememberInfiniteTransition(label = "empty_float")
            val floatOffsetState = floatTransition.animateFloat(
                initialValue = -4f,
                targetValue = 4f,
                animationSpec = infiniteRepeatable(tween(2_800, easing = FastOutSlowInEasing), RepeatMode.Reverse),
                label = "empty_bob"
            )
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(136.dp)
                    .drawWithCache {
                        val auraR = (size.minDimension * 0.56f).coerceAtLeast(1f)
                        val auraBrush = Brush.radialGradient(
                            colors = listOf(primary.copy(alpha = 0.22f), Color.Transparent),
                            center = Offset(size.width / 2f, size.height / 2f),
                            radius = auraR
                        )
                        onDrawBehind {
                            drawCircle(brush = auraBrush, radius = auraR)
                        }
                    }
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_empty_sky_1797411348385),
                    contentDescription = null,
                    modifier = Modifier
                        .size(116.dp)
                        .graphicsLayer {
                            translationY = floatOffsetState.value.dp.toPx()
                        }
                        .clip(RoundedCornerShape(24.dp))
                        .border(1.dp, LocalFlightLogColors.current.hairlineBorder, RoundedCornerShape(24.dp)),
                    contentScale = ContentScale.Crop
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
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

@Composable
fun PrivacyShieldOverlay(
    visible: Boolean,
    onDismiss: () -> Unit
) {
    BackHandler(enabled = visible, onBack = onDismiss)
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val bgTop = MaterialTheme.colorScheme.background
    val bgBottom = MaterialTheme.colorScheme.surface
    val bgBrush = remember(bgTop, bgBottom) { Brush.verticalGradient(listOf(bgTop, bgBottom)) }
    val scrimBrush = remember(bgTop, bgBottom) {
        Brush.verticalGradient(listOf(bgTop.copy(alpha = 0.72f), bgBottom.copy(alpha = 0.88f)))
    }
    val sweepBrush = remember(primary, secondary) {
        Brush.sweepGradient(
            0.0f to Color.Transparent,
            0.74f to Color.Transparent,
            0.94f to primary.copy(alpha = 0.36f),
            1.0f to secondary.copy(alpha = 0.58f)
        )
    }
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(280, easing = FlightMotion.EmphasizedDecelerate)) +
            scaleIn(tween(300, easing = FlightMotion.EmphasizedDecelerate), initialScale = 0.96f),
        exit = fadeOut(tween(220, easing = FlightMotion.EmphasizedAccelerate)) +
            scaleOut(tween(220, easing = FlightMotion.EmphasizedAccelerate), targetScale = 1.03f)
    ) {
        val infinite = rememberInfiniteTransition(label = "shield_ambient")
        val sweepAngleState = infinite.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(tween(18_000, easing = LinearEasing), RepeatMode.Restart),
            label = "shield_sweep"
        )
        val breatheState = infinite.animateFloat(
            initialValue = 0.94f,
            targetValue = 1.06f,
            animationSpec = infiniteRepeatable(tween(3_000, easing = FastOutSlowInEasing), RepeatMode.Reverse),
            label = "shield_breathe"
        )
        val view = LocalView.current
        val holdProgress = remember { Animatable(0f) }
        val isHolding = remember { mutableStateOf(false) }
        val scope = rememberCoroutineScope()

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(bgBrush)
                .pointerInput(Unit) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        isHolding.value = true
                        view.performTickHaptic()
                        val animJob = scope.launch {
                            holdProgress.animateTo(
                                targetValue = 1f,
                                animationSpec = tween(durationMillis = 1100, easing = LinearEasing)
                            )
                        }
                        val upOrCancel = waitForUpOrCancellation()
                        val reached = holdProgress.value >= 0.95f
                        animJob.cancel()
                        if (upOrCancel != null && reached) {
                            view.performConfirmHaptic()
                            onDismiss()
                        } else {
                            scope.launch {
                                holdProgress.animateTo(
                                    targetValue = 0f,
                                    animationSpec = tween(220, easing = FastOutSlowInEasing)
                                )
                            }
                        }
                        isHolding.value = false
                    }
                }
                .statusBarsPadding()
                .navigationBarsPadding()
                .testTag("privacy_shield_overlay"),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_auth_horizon_1797411347955),
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
                alpha = 0.22f
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(scrimBrush)
            )
            Canvas(modifier = Modifier.fillMaxSize()) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val base = size.minDimension * 0.22f
                val pulse = breatheState.value
                for (i in 1..4) {
                    drawCircle(
                        color = primary.copy(alpha = 0.16f / i),
                        radius = base * i * (if (i % 2 == 1) pulse else (2f - pulse)),
                        center = center,
                        style = Stroke(width = 1.4.dp.toPx())
                    )
                }
                rotate(sweepAngleState.value, pivot = center) {
                    drawArc(
                        brush = sweepBrush,
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = Offset(center.x - base * 2f, center.y - base * 2f),
                        size = androidx.compose.ui.geometry.Size(base * 4f, base * 4f),
                        style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(32.dp)
            ) {
                val progress = holdProgress.value
                val ringBrush = remember(primary, secondary) {
                    Brush.sweepGradient(
                        listOf(
                            primary,
                            secondary,
                            primary
                        )
                    )
                }
                Box(
                    modifier = Modifier
                        .size(88.dp)
                        .drawWithCache {
                            onDrawBehind {
                                if (progress > 0.01f) {
                                    drawCircle(
                                        color = primary.copy(alpha = 0.25f * progress),
                                        radius = size.maxDimension * (0.6f + 0.2f * progress)
                                    )
                                    drawArc(
                                        brush = ringBrush,
                                        startAngle = -90f,
                                        sweepAngle = progress * 360f,
                                        useCenter = false,
                                        style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
                                    )
                                }
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .graphicsLayer {
                                val scale = 1f + 0.12f * progress
                                scaleX = scale
                                scaleY = scale
                            }
                            .liquidGlass(
                                shape = CircleShape,
                                tier = LiquidGlassTier.KEY,
                                tint = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f + 0.36f * progress),
                                borderColor = primary.copy(alpha = 0.45f + 0.35f * progress)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = AppIcons.VisibilityOff,
                            contentDescription = null,
                            modifier = Modifier.size(32.dp),
                            tint = if (progress > 0.8f) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary
                        )
                    }
                }
                Spacer(modifier = Modifier.height(20.dp))
                Text(
                    text = stringResource(R.string.shield_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.shield_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(28.dp))
                Box(
                    modifier = Modifier.liquidGlass(
                        shape = RoundedCornerShape(999.dp),
                        tier = LiquidGlassTier.BUTTON,
                        tint = if (progress > 0.05f) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.56f) else Color.Unspecified,
                        borderColor = if (progress > 0.05f) primary.copy(alpha = 0.72f) else Color.Unspecified
                    )
                ) {
                    val label = if (progress > 0.05f) {
                        "正在解除 ${(progress * 100).toInt()}%"
                    } else {
                        stringResource(R.string.shield_tap_unlock)
                    }
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (progress > 0.05f) FontWeight.Bold else FontWeight.Medium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp)
                    )
                }
            }
        }
    }
}
