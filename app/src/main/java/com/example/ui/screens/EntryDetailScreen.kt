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
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.domain.DateTimeUtils
import com.example.model.DurationReferenceGroup
import com.example.model.FlightEntry
import com.example.util.AppLocaleHelper
import com.example.ui.components.AnimatedFavoriteStarButton
import com.example.ui.components.AppIcons
import com.example.ui.components.AvionicsCard
import com.example.ui.components.DialogActionButton
import com.example.ui.components.DialogActionColumn
import com.example.ui.components.LiquidGlassConfirmDialog
import com.example.ui.components.DialogActionStyle
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FlightDebriefCard
import com.example.ui.components.IntensityDots
import com.example.ui.components.LiquidGlassButton
import com.example.ui.components.LiquidGlassTier
import com.example.ui.components.LocalLiquidBackdrop
import com.example.ui.components.MoodBadge
import com.example.ui.components.drawVectorExcavator
import com.example.ui.components.ProgressiveBlurTopBar
import com.example.ui.components.RhythmTimelineCard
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
    onDeleteConfirm: (String) -> Unit,
    onToggleHiddenFromRecent: ((String, Boolean) -> Unit)? = null,
    nickname: String = "",
    gender: com.example.model.UserGender = com.example.model.UserGender.MALE
) {
    BackHandler(onBack = onBack)
    val view = LocalView.current
    val activeLanguage by AppLocaleHelper.languageFlow.collectAsStateWithLifecycle()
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
            val effectiveDurMs = activeEntry.effectiveDurationMillis ?: 0L
            val durationMillisFormatted = remember(effectiveDurMs, activeLanguage) {
                DateTimeUtils.formatDurationMillisFull(effectiveDurMs)
            }
            
            val heroPrimary = MaterialTheme.colorScheme.primary
            val heroSecondary = LocalFlightLogColors.current.glowSecondary
            val isFemale = LocalFlightLogColors.current.isFemale
            val excavatorPath = remember { Path() }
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
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        softWrap = false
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
                            if (isFemale) {
                                Canvas(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .graphicsLayer {
                                            translationY = bobState.value * 2.dp.toPx()
                                        }
                                ) {
                                    drawVectorExcavator(
                                        center = Offset(size.width * 0.44f, size.height * 0.56f),
                                        scalePx = 28.dp.toPx(),
                                        boomAngleDeg = -36f + bobState.value * 6f,
                                        stickAngleDeg = 64f - bobState.value * 6f,
                                        bucketAngleDeg = 52f + bobState.value * 8f,
                                        beaconGlow = 0.6f + bobState.value * 0.4f,
                                        path = excavatorPath
                                    )
                                }
                            } else {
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
                            val endMillis = startMillis + effectiveDurMs
                            val timeRangeText = remember(startMillis, endMillis, activeLanguage) {
                                "${DateTimeUtils.formatTimeWithMillis(startMillis)} ~ ${DateTimeUtils.formatTimeWithMillis(endMillis)}"
                            }
                            Text(
                                text = timeRangeText,
                                style = MonoReadoutStyle.copy(fontSize = 11.5.sp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // Compared to last time ("和上次相比") & Duration / Interval tiles
            val previousEntry = remember(allEntries, activeEntry.id) {
                var alreadyDesc = true
                var activeIndex = -1
                for (i in allEntries.indices) {
                    val cur = allEntries[i]
                    if (cur.id == activeEntry.id) activeIndex = i
                    if (i > 0 && allEntries[i - 1].occurredAtMillis < cur.occurredAtMillis) {
                        alreadyDesc = false
                    }
                }
                if (activeIndex == -1) {
                    null
                } else if (alreadyDesc) {
                    allEntries.getOrNull(activeIndex + 1)
                } else {
                    val targetTs = activeEntry.occurredAtMillis
                    var best: FlightEntry? = null
                    for (i in allEntries.indices) {
                        if (i == activeIndex) continue
                        val candidate = allEntries[i]
                        val cts = candidate.occurredAtMillis
                        if (cts < targetTs || (cts == targetTs && i > activeIndex)) {
                            val currentBest = best
                            if (currentBest == null || cts > currentBest.occurredAtMillis) {
                                best = candidate
                            }
                        }
                    }
                    best
                }
            }
            val firstRecordLabel = stringResource(R.string.counter_first_record)
            val compareText = remember(previousEntry, activeEntry.effectiveDurationMillis, firstRecordLabel, activeLanguage) {
                val prevMs = previousEntry?.effectiveDurationMillis
                val curMs = activeEntry.effectiveDurationMillis
                if (prevMs != null && curMs != null) {
                    DateTimeUtils.formatDurationDeltaMillis(curMs - prevMs)
                } else if (previousEntry == null) {
                    firstRecordLabel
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
                val sinceLastValue = if (intervalMillis != null) {
                    remember(intervalMillis, activeLanguage) { DateTimeUtils.formatIntervalCompact(intervalMillis) }
                } else {
                    stringResource(R.string.counter_first_record)
                }
                DetailMetricTile(
                    icon = AppIcons.Schedule,
                    label = stringResource(R.string.detail_interval_label),
                    value = sinceLastValue,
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
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = AppIcons.Mood,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp),
                                tint = MaterialTheme.colorScheme.secondary
                            )
                            Text(
                                text = stringResource(R.string.detail_mood_label),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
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

            // Reference population rhythm curve & precision runway
            RhythmTimelineCard(
                durationMinutes = activeEntry.durationMinutes,
                referenceGroup = referenceGroup,
                gender = gender,
                modifier = Modifier.staggeredEntrance(4)
            )

            // Diverse tower / mine-dispatch debrief tailored to group and duration (hidden for 0-second records)
            val debriefElapsedSeconds = activeEntry.effectiveDurationMillis?.let { (it / 1_000L).toInt() }
            if (debriefElapsedSeconds != null && debriefElapsedSeconds > 0) {
                var debriefSeed by remember(activeEntry.id) {
                    mutableIntStateOf(activeEntry.id.hashCode() and 0x3fffffff)
                }
                FlightDebriefCard(
                    elapsedSeconds = debriefElapsedSeconds,
                    referenceGroup = referenceGroup,
                    nickname = nickname,
                    seed = debriefSeed,
                    onShuffle = { debriefSeed += 1 },
                    modifier = Modifier.staggeredEntrance(5),
                    isFromStopwatch = false,
                    gender = gender
                )
            }

            if (onToggleHiddenFromRecent != null) {
                AvionicsCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .staggeredEntrance(6)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = if (activeEntry.hiddenFromRecent) AppIcons.VisibilityOff else AppIcons.Visibility,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                            tint = if (activeEntry.hiddenFromRecent) MaterialTheme.colorScheme.secondary
                            else MaterialTheme.colorScheme.primary
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.detail_recent_visibility_title),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = stringResource(
                                    if (activeEntry.hiddenFromRecent) R.string.detail_recent_hidden_desc
                                    else R.string.detail_recent_visible_desc
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        TextButton(
                            onClick = {
                                view.performTapHaptic()
                                onToggleHiddenFromRecent(activeEntry.id, !activeEntry.hiddenFromRecent)
                            },
                            enabled = !isMutating && !isDeleting,
                            modifier = Modifier.testTag("detail_toggle_recent_visibility_button")
                        ) {
                            Text(
                                text = stringResource(
                                    if (activeEntry.hiddenFromRecent) R.string.detail_recent_show_action
                                    else R.string.detail_recent_hide_action
                                ),
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }

            // Audit timestamps
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .staggeredEntrance(if (onToggleHiddenFromRecent != null) 7 else 6)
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
                    .heightIn(min = 50.dp)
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
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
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
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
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
                    .heightIn(min = 50.dp)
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
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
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
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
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
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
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
        LiquidGlassConfirmDialog(
            title = stringResource(R.string.detail_delete_title),
            message = stringResource(R.string.detail_delete_message),
            confirmText = stringResource(R.string.detail_delete_confirm),
            cancelText = stringResource(R.string.detail_cancel),
            onConfirm = {
                view.performConfirmHaptic()
                showDeleteDialog = false
                isDeleting = true
                onDeleteConfirm(targetForDelete.id)
            },
            onDismiss = {
                view.performTapHaptic()
                showDeleteDialog = false
            },
            icon = AppIcons.DeleteOutline,
            isDestructive = true,
            dialogTestTag = "delete_entry_dialog",
            confirmButtonTestTag = "confirm_delete_button",
            cancelButtonTestTag = "cancel_delete_button"
        )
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
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
