package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.DateTimeUtils
import com.example.model.DurationReferenceGroup
import com.example.model.FlightEntry
import com.example.ui.components.AnimatedFavoriteStarButton
import com.example.ui.components.AppIcons
import com.example.ui.components.AvionicsCard
import com.example.ui.components.DialogActionButton
import com.example.ui.components.DialogActionColumn
import com.example.ui.components.DialogActionStyle
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.IntensityDots
import com.example.ui.components.LiquidGlassButton
import com.example.ui.components.LiquidGlassTier
import com.example.ui.components.LocalLiquidBackdrop
import com.example.ui.components.MoodBadge
import com.example.ui.components.ProgressiveBlurTopBar
import com.example.ui.components.TactileIconButton
import com.example.ui.components.topBarForegroundColor
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberCombinedBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.example.ui.components.performConfirmHaptic
import com.example.ui.components.performTapHaptic
import com.example.ui.components.pressScale
import com.example.ui.components.staggeredEntrance
import com.example.ui.theme.LocalFlightLogColors
import com.example.ui.theme.MonoHeroTimerStyle
import com.example.ui.theme.MonoReadoutStyle
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EntryDetailScreen(
    entry: FlightEntry?,
    allEntries: List<FlightEntry>,
    referenceGroup: DurationReferenceGroup,
    intervalMillis: Long?,
    isMutating: Boolean,
    onBack: () -> Unit,
    onToggleFavorite: (String) -> Unit,
    onEditClick: (FlightEntry) -> Unit,
    onDeleteConfirm: (String) -> Unit
) {
    BackHandler(onBack = onBack)
    val view = LocalView.current
    var showDeleteDialog by remember { mutableStateOf(false) }
    var isDeleting by remember { mutableStateOf(false) }
    var lastEntry by remember { mutableStateOf(entry) }
    if (entry != null) {
        lastEntry = entry
    }
    LaunchedEffect(isMutating, entry) {
        if (!isMutating && entry != null && isDeleting) {
            isDeleting = false
        }
    }
    val displayEntry = entry ?: if (isDeleting) lastEntry else null

    val isDarkTopBar = LocalFlightLogColors.current.isDark
    val topBarFg = topBarForegroundColor(isDarkTopBar)
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val detailTopBarInset = statusBarTop + 64.dp
    val outerBackdrop = LocalLiquidBackdrop.current
    val detailContentBackdrop = if (outerBackdrop != null) rememberLayerBackdrop() else null
    val detailBarBackdrop = if (outerBackdrop != null && detailContentBackdrop != null) {
        rememberCombinedBackdrop(outerBackdrop, detailContentBackdrop)
    } else {
        outerBackdrop
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Transparent)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .then(
                    if (detailContentBackdrop != null) Modifier.layerBackdrop(detailContentBackdrop)
                    else Modifier
                ),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (displayEntry == null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(start = 24.dp, end = 24.dp, top = detailTopBarInset + 24.dp, bottom = 24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    EmptyStateCard(
                        title = stringResource(R.string.detail_not_found),
                        subtitle = "",
                        actionLabel = stringResource(R.string.cd_back),
                        onActionClick = onBack,
                        modifier = Modifier.widthIn(max = 400.dp)
                    )
                }
            } else {
            val activeEntry = displayEntry

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 680.dp)
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(start = 20.dp, end = 20.dp, top = detailTopBarInset + 8.dp, bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
            // Hero timestamp card & duration accurate to milliseconds at top
            val durMins = activeEntry.durationMinutes ?: 0
            val durationMillisFormatted = String.format(Locale.US, "%02d:%02d:00.000", durMins / 60, durMins % 60)
            
            val heroPrimary = MaterialTheme.colorScheme.primary
            val heroSecondary = MaterialTheme.colorScheme.secondary
            val infinite = rememberInfiniteTransition(label = "detail_hero_bob")
            val bobState = infinite.animateFloat(
                initialValue = -1f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(tween(2_200, easing = FastOutSlowInEasing), RepeatMode.Reverse),
                label = "detail_plane_bob"
            )
            AvionicsCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .staggeredEntrance(0),
                cornerRadius = 24.dp,
                glassTier = LiquidGlassTier.BAR
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = durationMillisFormatted,
                        style = MonoHeroTimerStyle.copy(fontSize = 32.sp, fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(50.dp)
                                .drawWithCache {
                                    val auraR = (size.maxDimension * 0.78f).coerceAtLeast(1f)
                                    val auraBrush = Brush.radialGradient(
                                        colors = listOf(heroPrimary.copy(alpha = 0.28f), heroSecondary.copy(alpha = 0.08f), Color.Transparent),
                                        center = Offset(size.width / 2f, size.height / 2f),
                                        radius = auraR
                                    )
                                    onDrawBehind {
                                        val pulse = 0.88f + 0.12f * ((bobState.value + 1f) * 0.5f)
                                        drawCircle(brush = auraBrush, radius = auraR * pulse, alpha = pulse)
                                    }
                                }
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Send,
                                contentDescription = null,
                                modifier = Modifier
                                    .size(24.dp)
                                    .graphicsLayer {
                                        translationY = bobState.value * 3.dp.toPx()
                                        rotationZ = -35f
                                    },
                                tint = heroPrimary
                            )
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = DateTimeUtils.formatFullDate(activeEntry.occurredAtMillis),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            val startMillis = activeEntry.occurredAtMillis
                            val endMillis = startMillis + durMins * 60_000L
                            Text(
                                text = "${DateTimeUtils.formatTimeWithSeconds(startMillis)} ~ ${DateTimeUtils.formatTimeWithSeconds(endMillis)}",
                                style = MonoReadoutStyle.copy(fontSize = 13.sp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Compared to last time ("和上次相比") & Duration / Interval tiles
            val previousEntry = remember(allEntries, activeEntry.id) {
                var alreadyDesc = true
                for (i in 1 until allEntries.size) {
                    if (allEntries[i - 1].occurredAtMillis < allEntries[i].occurredAtMillis) {
                        alreadyDesc = false
                        break
                    }
                }
                val ordered = if (alreadyDesc) allEntries else allEntries.sortedByDescending { it.occurredAtMillis }
                val idx = ordered.indexOfFirst { it.id == activeEntry.id }
                if (idx != -1 && idx + 1 < ordered.size) ordered[idx + 1] else null
            }
            val compareText = remember(previousEntry, activeEntry.durationMinutes) {
                if (previousEntry != null && previousEntry.durationMinutes != null && activeEntry.durationMinutes != null) {
                    val diff = activeEntry.durationMinutes - previousEntry.durationMinutes
                    when {
                        diff > 0 -> "+$diff 分钟"
                        diff < 0 -> "$diff 分钟"
                        else -> "与上次持平"
                    }
                } else if (previousEntry == null) {
                    "首次记录"
                } else {
                    "—"
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .staggeredEntrance(1),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                DetailMetricTile(
                    icon = AppIcons.Timeline,
                    label = stringResource(R.string.detail_compared_to_last),
                    value = compareText,
                    modifier = Modifier.weight(1f)
                )
                DetailMetricTile(
                    icon = AppIcons.Schedule,
                    label = stringResource(R.string.detail_duration_label),
                    value = activeEntry.durationMinutes?.let { stringResource(R.string.history_duration_value, it) }
                        ?: stringResource(R.string.detail_unset),
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .staggeredEntrance(2),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                AvionicsCard(modifier = Modifier.weight(1f)) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = stringResource(R.string.detail_mood_label),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        val moods = activeEntry.moodTags
                        if (moods.isNotEmpty()) {
                            androidx.compose.foundation.layout.FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                moods.forEach { mood ->
                                    MoodBadge(mood = mood)
                                }
                            }
                        } else {
                            Text(
                                text = stringResource(R.string.detail_unset),
                                style = MaterialTheme.typography.bodyMedium,
                                color = LocalFlightLogColors.current.mutedText
                            )
                        }
                    }
                }

                AvionicsCard(modifier = Modifier.weight(1f)) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = AppIcons.Speed,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp),
                                tint = MaterialTheme.colorScheme.tertiary
                            )
                            Text(
                                text = stringResource(R.string.detail_intensity_label),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        val intensity = activeEntry.intensity
                        if (intensity != null) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "$intensity / 5",
                                    style = MonoReadoutStyle,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                IntensityDots(intensity = intensity)
                            }
                        } else {
                            Text(
                                text = stringResource(R.string.detail_unset),
                                style = MaterialTheme.typography.bodyMedium,
                                color = LocalFlightLogColors.current.mutedText
                            )
                        }
                    }
                }
            }

            // Note card
            AvionicsCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .staggeredEntrance(3)
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Text(
                        text = stringResource(R.string.detail_note_title),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    val note = activeEntry.note?.trim().orEmpty()
                    Text(
                        text = note.ifEmpty { stringResource(R.string.detail_note_empty) },
                        style = MaterialTheme.typography.bodyLarge,
                        color = if (note.isNotEmpty()) MaterialTheme.colorScheme.onSurface
                        else LocalFlightLogColors.current.mutedText
                    )
                }
            }

            // Bottom Timeline Box with Red-to-Green Axis, Reference Group Segment, and Laser Pulse Effect
            DetailTimelineBox(
                durationMinutes = activeEntry.durationMinutes,
                referenceGroup = referenceGroup,
                modifier = Modifier.staggeredEntrance(4)
            )

            // Audit timestamps
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .staggeredEntrance(5)
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = stringResource(R.string.detail_created_at, DateTimeUtils.formatDateTimeCompact(activeEntry.createdAtMillis)),
                    style = MaterialTheme.typography.labelSmall,
                    color = LocalFlightLogColors.current.mutedText
                )
                Text(
                    text = stringResource(R.string.detail_updated_at, DateTimeUtils.formatDateTimeCompact(activeEntry.updatedAtMillis)),
                    style = MaterialTheme.typography.labelSmall,
                    color = LocalFlightLogColors.current.mutedText
                )
            }
        }

        // Bottom action buttons
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 680.dp)
                .padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            val isDark = LocalFlightLogColors.current.isDark
            val deleteInteraction = remember { MutableInteractionSource() }
            LiquidGlassButton(
                onClick = {
                    view.performTapHaptic()
                    showDeleteDialog = true
                },
                enabled = !isMutating && !isDeleting,
                interactionSource = deleteInteraction,
                modifier = Modifier
                    .weight(0.9f)
                    .height(50.dp)
                    .testTag("detail_delete_button"),
                shape = RoundedCornerShape(16.dp),
                tier = LiquidGlassTier.BUTTON,
                tint = MaterialTheme.colorScheme.errorContainer.copy(alpha = if (isDark) 0.40f else 0.56f),
                contentColor = MaterialTheme.colorScheme.error,
                borderColor = MaterialTheme.colorScheme.error.copy(alpha = 0.62f),
                rippleColor = MaterialTheme.colorScheme.error,
                pressedScale = 0.96f
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = AppIcons.DeleteOutline,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.detail_delete),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
            val editInteraction = remember { MutableInteractionSource() }
            LiquidGlassButton(
                onClick = {
                    view.performTapHaptic()
                    onEditClick(activeEntry)
                },
                enabled = !isMutating && !isDeleting,
                interactionSource = editInteraction,
                modifier = Modifier
                    .weight(1.4f)
                    .height(50.dp)
                    .testTag("detail_edit_button"),
                shape = RoundedCornerShape(16.dp),
                tier = LiquidGlassTier.BUTTON,
                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.82f),
                contentColor = MaterialTheme.colorScheme.onPrimary,
                borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.72f),
                pressedScale = 0.96f
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.detail_edit),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
            }
        }

        ProgressiveBlurTopBar(
            isDark = isDarkTopBar,
            backdrop = detailBarBackdrop,
            modifier = Modifier.align(Alignment.TopCenter)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 680.dp)
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TactileIconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("detail_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.cd_back),
                        tint = topBarFg
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = stringResource(R.string.detail_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = topBarFg,
                    modifier = Modifier.weight(1f)
                )
                if (displayEntry != null) {
                    AnimatedFavoriteStarButton(
                        isFavorite = displayEntry.isFavorite,
                        contentDescription = stringResource(
                            if (displayEntry.isFavorite) R.string.cd_favorite_remove else R.string.cd_favorite_add
                        ),
                        onClick = { onToggleFavorite(displayEntry.id) },
                        enabled = !isMutating && !isDeleting,
                        iconSize = 23.dp,
                        inactiveTint = topBarFg,
                        modifier = Modifier.testTag("detail_favorite_button")
                    )
                    TactileIconButton(
                        onClick = { showDeleteDialog = true },
                        enabled = !isMutating && !isDeleting,
                        modifier = Modifier.testTag("detail_delete_icon")
                    ) {
                        Icon(
                            imageVector = AppIcons.DeleteOutline,
                            contentDescription = stringResource(R.string.detail_delete),
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }

    val targetForDelete = displayEntry
    if (showDeleteDialog && !isDeleting && targetForDelete != null) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            shape = RoundedCornerShape(26.dp),
            title = {
                Text(
                    text = stringResource(R.string.detail_delete_title),
                    fontWeight = FontWeight.Bold
                )
            },
            text = { Text(stringResource(R.string.detail_delete_message)) },
            confirmButton = {
                DialogActionColumn {
                    DialogActionButton(
                        text = stringResource(R.string.detail_delete_confirm),
                        onClick = {
                            view.performConfirmHaptic()
                            showDeleteDialog = false
                            isDeleting = true
                            onDeleteConfirm(targetForDelete.id)
                        },
                        style = DialogActionStyle.DESTRUCTIVE,
                        testTag = "confirm_delete_button"
                    )
                    DialogActionButton(
                        text = stringResource(R.string.detail_cancel),
                        onClick = {
                            view.performTapHaptic()
                            showDeleteDialog = false
                        },
                        style = DialogActionStyle.OUTLINED,
                        testTag = "cancel_delete_button"
                    )
                }
            }
        )
    }
}

@Composable
private fun DetailTimelineBox(
    durationMinutes: Int?,
    referenceGroup: DurationReferenceGroup,
    modifier: Modifier = Modifier
) {
    val infinite = rememberInfiniteTransition(label = "detail_laser_pulse")
    val laserProgress = infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2_000, easing = FastOutSlowInEasing), RepeatMode.Restart),
        label = "detail_laser_sweep"
    )

    AvionicsCard(
        modifier = modifier.fillMaxWidth(),
        cornerRadius = 20.dp
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.detail_timeline_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                val statusText = when {
                    durationMinutes == null -> "未填时长"
                    durationMinutes < referenceGroup.medianMinMinutes -> "过短 ⚠️"
                    durationMinutes <= referenceGroup.medianMaxMinutes -> "正常 ✅"
                    else -> "很持久 🔥"
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = when {
                        durationMinutes == null -> MaterialTheme.colorScheme.surfaceVariant
                        durationMinutes < referenceGroup.medianMinMinutes -> MaterialTheme.colorScheme.errorContainer
                        durationMinutes <= referenceGroup.medianMaxMinutes -> MaterialTheme.colorScheme.primaryContainer
                        else -> MaterialTheme.colorScheme.tertiaryContainer
                    }
                ) {
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = when {
                            durationMinutes == null -> MaterialTheme.colorScheme.onSurfaceVariant
                            durationMinutes < referenceGroup.medianMinMinutes -> MaterialTheme.colorScheme.onErrorContainer
                            durationMinutes <= referenceGroup.medianMaxMinutes -> MaterialTheme.colorScheme.onPrimaryContainer
                            else -> MaterialTheme.colorScheme.onTertiaryContainer
                        },
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                    )
                }
            }

            val maxScale = 25f
            val currentMins = (durationMinutes ?: 0).toFloat().coerceIn(0f, maxScale)
            val ratio = (currentMins / maxScale).coerceIn(0f, 1f)

            val refMinRatio = (referenceGroup.medianMinMinutes.toFloat() / maxScale).coerceIn(0f, 1f)
            val refMaxRatio = (referenceGroup.medianMaxMinutes.toFloat() / maxScale).coerceIn(0f, 1f)

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(38.dp)
                    .drawWithCache {
                        val w = size.width
                        val h = size.height
                        if (w <= 0.5f || h <= 0.5f) return@drawWithCache onDrawBehind {}
                        val barHeight = 12.dp.toPx()
                        val barTop = (h - barHeight) / 2f
                        val laserHalfW = 24.dp.toPx()
                        val dotOuterR = 7.dp.toPx()
                        val dotInnerR = 4.dp.toPx()

                        val axisBrush = Brush.horizontalGradient(
                            colors = listOf(
                                Color(0xFFEF5350), // Red [0 min]
                                Color(0xFFFFCA28), // Yellow normal
                                Color(0xFF66BB6A), // Green optimal
                                Color(0xFF42A5F5)  // Blue enduring
                            )
                        )
                        val laserBrush = Brush.horizontalGradient(
                            colors = listOf(Color.Transparent, Color.Cyan.copy(alpha = 0.7f), Color.Transparent),
                            startX = -laserHalfW,
                            endX = laserHalfW
                        )
                        onDrawBehind {
                            drawRoundRect(
                                brush = axisBrush,
                                topLeft = Offset(0f, barTop),
                                size = androidx.compose.ui.geometry.Size(w, barHeight),
                                cornerRadius = androidx.compose.ui.geometry.CornerRadius(barHeight / 2f, barHeight / 2f)
                            )

                            // Reference group range line segment
                            val segLeft = w * refMinRatio
                            val segRight = w * refMaxRatio
                            drawRect(
                                color = Color.White.copy(alpha = 0.85f),
                                topLeft = Offset(segLeft, barTop - 4.dp.toPx()),
                                size = androidx.compose.ui.geometry.Size((segRight - segLeft).coerceAtLeast(4f), barHeight + 8.dp.toPx())
                            )

                            // Laser pulse beam sweeping across (reuses cached shader)
                            val laserX = w * laserProgress.value
                            drawContext.transform.translate(left = laserX, top = 0f)
                            try {
                                drawRect(
                                    brush = laserBrush,
                                    topLeft = Offset(-laserHalfW, 0f),
                                    size = androidx.compose.ui.geometry.Size(laserHalfW * 2f, h)
                                )
                            } finally {
                                drawContext.transform.translate(left = -laserX, top = 0f)
                            }

                            // Recorded point indicator
                            if (durationMinutes != null) {
                                val ptX = (w * ratio).coerceIn(dotOuterR, (w - dotOuterR).coerceAtLeast(dotOuterR))
                                drawCircle(
                                    color = Color.White,
                                    radius = dotOuterR,
                                    center = Offset(ptX, h / 2f)
                                )
                                drawCircle(
                                    color = Color.Magenta,
                                    radius = dotInnerR,
                                    center = Offset(ptX, h / 2f)
                                )
                            }
                        }
                    }
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("0 分钟", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("人群参考: ${referenceGroup.medianMinMinutes}-${referenceGroup.medianMaxMinutes}分钟", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                Text("25+ 分钟", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun DetailMetricTile(
    icon: ImageVector,
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    AvionicsCard(modifier = modifier) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp),
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
