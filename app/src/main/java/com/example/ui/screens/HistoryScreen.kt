package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.DateTimeUtils
import com.example.domain.FlightStatsCalculator
import com.example.domain.HeatmapCell
import com.example.model.BatchEntryUpdate
import com.example.model.FlightEntry
import com.example.model.HistoryRangeFilter
import com.example.model.MoodTag
import com.example.model.UiState
import com.example.ui.components.AppIcons
import com.example.ui.components.AvionicsCard
import com.example.ui.components.BatchEditSheet
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.EntryListItemCard
import com.example.ui.components.ErrorStateCard
import com.example.ui.components.FlightMotion
import com.example.ui.components.LoadingStateBox
import com.example.ui.components.TactileIconButton
import com.example.ui.components.performConfirmHaptic
import com.example.ui.components.performTapHaptic
import com.example.ui.components.performTickHaptic
import com.example.ui.components.pressScale
import com.example.ui.theme.LocalFlightLogColors
import kotlinx.coroutines.delay

private data class DayGroup(
    val dayKey: String,
    val dayStartMillis: Long,
    val entries: List<FlightEntry>
)

private data class SwipeVisual(
    val bg: Color,
    val fg: Color,
    val alignment: Alignment,
    val icon: ImageVector?,
    val label: String
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(
    entriesState: UiState<List<FlightEntry>>,
    intervalMap: Map<String, Long?>,
    rangeFilter: HistoryRangeFilter,
    moodFilter: MoodTag?,
    favoritesOnly: Boolean,
    selectedDayKey: String?,
    selectedDayMillis: Long?,
    calendarExpanded: Boolean,
    calendarMonthOffset: Int,
    isMutating: Boolean,
    onRangeChange: (HistoryRangeFilter) -> Unit,
    onMoodToggle: (MoodTag) -> Unit,
    onToggleFavoritesOnly: () -> Unit,
    onSelectDay: (String?, Long?) -> Unit,
    onToggleCalendar: () -> Unit,
    onStepCalendarMonth: (Int) -> Unit,
    onClearFilters: () -> Unit,
    onEntryClick: (String) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onSwipeDelete: (FlightEntry) -> Unit,
    onBatchUpdate: (Set<String>, BatchEntryUpdate, () -> Unit) -> Unit,
    onBatchDelete: (Set<String>, () -> Unit) -> Unit,
    onAddEntryClick: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    when (entriesState) {
        is UiState.Loading -> LoadingStateBox(modifier)
        is UiState.Error -> ErrorStateCard(message = entriesState.message, onRetry = onRetry, modifier = modifier)
        is UiState.Success -> {
            val allEntries = entriesState.data
            val haptic = LocalHapticFeedback.current
            val view = LocalView.current
            val nowMillis = remember(allEntries, rangeFilter, calendarMonthOffset) {
                System.currentTimeMillis()
            }
            val favoriteCount = remember(allEntries) { allEntries.count { it.isFavorite } }
            val filteredEntries = remember(allEntries, rangeFilter, moodFilter, favoritesOnly, selectedDayKey, nowMillis) {
                val weekStart = DateTimeUtils.startOfWeekMonday(nowMillis, 0)
                val monthStart = DateTimeUtils.startOfMonth(nowMillis, 0)
                allEntries.filter { entry ->
                    val t = entry.occurredAtMillis
                    val matchDay = selectedDayKey == null || DateTimeUtils.dayKey(t) == selectedDayKey
                    val matchRange = when (rangeFilter) {
                        HistoryRangeFilter.ALL -> true
                        HistoryRangeFilter.WEEK -> t >= weekStart
                        HistoryRangeFilter.MONTH -> t >= monthStart
                    }
                    val matchMood = moodFilter == null || moodFilter in entry.moodTags
                    val matchFav = !favoritesOnly || entry.isFavorite
                    matchDay && matchRange && matchMood && matchFav
                }
            }
            val groups = remember(filteredEntries) {
                filteredEntries
                    .groupBy { DateTimeUtils.dayKey(it.occurredAtMillis) }
                    .map { (key, list) ->
                        DayGroup(
                            dayKey = key,
                            dayStartMillis = DateTimeUtils.startOfDay(list.first().occurredAtMillis),
                            entries = list
                        )
                    }
                    .sortedByDescending { it.dayStartMillis }
            }

            var selectionMode by remember { mutableStateOf(false) }
            var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
            var showBatchEditSheet by remember { mutableStateOf(false) }
            var showBatchDeleteDialog by remember { mutableStateOf(false) }

            BackHandler(enabled = selectionMode) {
                selectionMode = false
                selectedIds = emptySet()
            }

            LaunchedEffect(allEntries) {
                if (allEntries.isEmpty()) {
                    if (selectionMode || selectedIds.isNotEmpty()) {
                        selectionMode = false
                        selectedIds = emptySet()
                    }
                    return@LaunchedEffect
                }
                if (selectedIds.isNotEmpty()) {
                    val validIds = allEntries.mapTo(HashSet(allEntries.size)) { it.id }
                    val pruned = selectedIds.filterTo(LinkedHashSet()) { it in validIds }
                    if (pruned.size != selectedIds.size) {
                        selectedIds = pruned
                        if (pruned.isEmpty()) {
                            selectionMode = false
                        }
                    }
                }
            }

            val visibleIds = remember(filteredEntries) {
                filteredEntries.mapTo(LinkedHashSet(filteredEntries.size)) { it.id }
            }
            val allVisibleSelected = visibleIds.isNotEmpty() && visibleIds.all { it in selectedIds }
            val hasActiveFilters = rangeFilter != HistoryRangeFilter.ALL ||
                moodFilter != null ||
                favoritesOnly ||
                selectedDayKey != null
            val todayLabel = stringResource(R.string.history_today)
            val yesterdayLabel = stringResource(R.string.history_yesterday)

            Box(
                modifier = modifier.fillMaxSize(),
                contentAlignment = Alignment.TopCenter
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 680.dp)
                ) {
                    AnimatedVisibility(
                        visible = selectionMode,
                        enter = expandVertically(tween(260, easing = FlightMotion.EmphasizedDecelerate)) + fadeIn(tween(220)),
                        exit = shrinkVertically(tween(200)) + fadeOut(tween(160))
                    ) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 4.dp)
                                .testTag("history_selection_bar")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 4.dp, end = 8.dp, top = 2.dp, bottom = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TactileIconButton(
                                    onClick = {
                                        selectionMode = false
                                        selectedIds = emptySet()
                                    },
                                    modifier = Modifier.testTag("history_batch_close")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = stringResource(R.string.cd_exit_batch),
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                                Text(
                                    text = stringResource(R.string.history_batch_selected_fmt, selectedIds.size),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(
                                    onClick = {
                                        view.performTickHaptic()
                                        selectedIds = if (allVisibleSelected) {
                                            selectedIds - visibleIds
                                        } else {
                                            selectedIds + visibleIds
                                        }
                                    },
                                    enabled = visibleIds.isNotEmpty(),
                                    modifier = Modifier.testTag("history_batch_select_all")
                                ) {
                                    Text(
                                        text = stringResource(
                                            if (allVisibleSelected) R.string.history_batch_deselect_all
                                            else R.string.history_batch_select_all
                                        ),
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentPadding = PaddingValues(
                            start = 20.dp,
                            end = 20.dp,
                            top = if (selectionMode) 8.dp else 12.dp,
                            bottom = if (selectionMode) 100.dp else 88.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Top range + favorites + calendar + batch toggle
                        if (!selectionMode) {
                            item(key = "range_row") {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    LazyRow(
                                        modifier = Modifier.weight(1f),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        items(HistoryRangeFilter.entries, key = { it.name }) { filter ->
                                            val selected = rangeFilter == filter && selectedDayKey == null
                                            FilterChip(
                                                selected = selected,
                                                onClick = {
                                                    view.performTickHaptic()
                                                    onRangeChange(filter)
                                                },
                                                label = { Text(stringResource(filter.labelRes)) },
                                                colors = FilterChipDefaults.filterChipColors(
                                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                                ),
                                                modifier = Modifier.testTag("history_range_${filter.name.lowercase()}")
                                            )
                                        }
                                        item(key = "filter_favorites") {
                                            val favLabel = if (favoriteCount > 0) {
                                                stringResource(R.string.history_filter_favorites_count, favoriteCount)
                                            } else {
                                                stringResource(R.string.history_filter_favorites)
                                            }
                                            FilterChip(
                                                selected = favoritesOnly,
                                                onClick = {
                                                    view.performTickHaptic()
                                                    onToggleFavoritesOnly()
                                                },
                                                leadingIcon = {
                                                    Icon(
                                                        imageVector = if (favoritesOnly) AppIcons.Star else AppIcons.StarOutline,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                },
                                                label = { Text(favLabel) },
                                                colors = FilterChipDefaults.filterChipColors(
                                                    selectedContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                                    selectedLabelColor = MaterialTheme.colorScheme.onTertiaryContainer,
                                                    selectedLeadingIconColor = MaterialTheme.colorScheme.tertiary
                                                ),
                                                modifier = Modifier.testTag("history_filter_favorites")
                                            )
                                        }
                                        item(key = "filter_calendar") {
                                            FilterChip(
                                                selected = calendarExpanded,
                                                onClick = {
                                                    view.performTickHaptic()
                                                    onToggleCalendar()
                                                },
                                                leadingIcon = {
                                                    Icon(
                                                        imageVector = AppIcons.CalendarMonth,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                },
                                                label = { Text(stringResource(R.string.history_calendar_toggle)) },
                                                colors = FilterChipDefaults.filterChipColors(
                                                    selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                                    selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                                    selectedLeadingIconColor = MaterialTheme.colorScheme.secondary
                                                ),
                                                modifier = Modifier.testTag("history_calendar_toggle")
                                            )
                                        }
                                    }
                                    TactileIconButton(
                                        onClick = { selectionMode = true },
                                        enabled = allEntries.isNotEmpty(),
                                        modifier = Modifier.testTag("history_batch_toggle")
                                    ) {
                                        Icon(
                                            imageVector = AppIcons.Checklist,
                                            contentDescription = stringResource(R.string.history_batch_manage),
                                            tint = if (allEntries.isNotEmpty()) MaterialTheme.colorScheme.onSurfaceVariant
                                            else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
                                        )
                                    }
                                }
                            }
                        }

                        // Expandable month calendar selector
                        item(key = "calendar_card") {
                            AnimatedVisibility(
                                visible = calendarExpanded && !selectionMode,
                                enter = expandVertically(tween(300, easing = FlightMotion.EmphasizedDecelerate)) + fadeIn(tween(220)),
                                exit = shrinkVertically(tween(220)) + fadeOut(tween(160))
                            ) {
                                val monthStart = remember(calendarMonthOffset, nowMillis) {
                                    DateTimeUtils.startOfMonth(nowMillis, calendarMonthOffset)
                                }
                                val cells = remember(allEntries, monthStart, nowMillis) {
                                    FlightStatsCalculator.buildMonthCalendarCounts(allEntries, monthStart, nowMillis)
                                }
                                CompactMonthCalendarCard(
                                    monthStartMillis = monthStart,
                                    cells = cells,
                                    selectedDayKey = selectedDayKey,
                                    canGoNext = calendarMonthOffset < 0,
                                    onPrevMonth = { onStepCalendarMonth(-1) },
                                    onNextMonth = { onStepCalendarMonth(1) },
                                    onDayClick = { cell -> onSelectDay(cell.dayKey, cell.dayStartMillis) }
                                )
                            }
                        }

                        // Mood filter row
                        if (!selectionMode) {
                            item(key = "mood_row") {
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    items(MoodTag.entries, key = { it.name }) { mood ->
                                        val selected = moodFilter == mood
                                        FilterChip(
                                            selected = selected,
                                            onClick = {
                                                view.performTickHaptic()
                                                onMoodToggle(mood)
                                            },
                                            leadingIcon = {
                                                Icon(
                                                    imageVector = mood.icon,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(15.dp)
                                                )
                                            },
                                            label = { Text(stringResource(mood.labelRes)) },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                                selectedLeadingIconColor = MaterialTheme.colorScheme.primary
                                            )
                                        )
                                    }
                                }
                            }
                        }

                        // Selected day / active filter banner
                        if (selectedDayKey != null && selectedDayMillis != null && !selectionMode) {
                            item(key = "selected_day_banner") {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .animateItem()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 14.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = stringResource(
                                                R.string.history_selected_day_banner,
                                                DateTimeUtils.formatFullDateWithWeekday(selectedDayMillis)
                                            ),
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                        TactileIconButton(
                                            onClick = { onSelectDay(null, null) },
                                            modifier = Modifier.testTag("clear_selected_day_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Close,
                                                contentDescription = stringResource(R.string.history_clear_filters),
                                                modifier = Modifier.size(18.dp),
                                                tint = MaterialTheme.colorScheme.onPrimaryContainer
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Content groups or empty state
                        if (allEntries.isEmpty()) {
                            item(key = "history_empty_all") {
                                Spacer(modifier = Modifier.height(16.dp))
                                EmptyStateCard(
                                    title = stringResource(R.string.history_empty_title),
                                    subtitle = stringResource(R.string.history_empty_subtitle),
                                    actionLabel = stringResource(R.string.counter_detailed_add),
                                    onActionClick = onAddEntryClick
                                )
                            }
                        } else if (groups.isEmpty()) {
                            item(key = "history_empty_filtered") {
                                Spacer(modifier = Modifier.height(16.dp))
                                EmptyStateCard(
                                    title = stringResource(R.string.history_filter_empty_title),
                                    subtitle = stringResource(R.string.history_filter_empty_subtitle),
                                    actionLabel = if (hasActiveFilters) stringResource(R.string.history_clear_filters) else null,
                                    onActionClick = onClearFilters
                                )
                            }
                        } else {
                            if (!selectionMode) {
                                item(key = "history_gesture_hint") {
                                    Text(
                                        text = stringResource(R.string.history_batch_hint),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = LocalFlightLogColors.current.mutedText,
                                        modifier = Modifier.animateItem()
                                    )
                                }
                            }

                            groups.forEach { group ->
                                item(key = "hdr_${group.dayKey}") {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .animateItem()
                                            .padding(top = 6.dp, bottom = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = DateTimeUtils.formatDayHeader(
                                                group.dayStartMillis,
                                                nowMillis,
                                                todayLabel,
                                                yesterdayLabel
                                            ),
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Surface(
                                            shape = RoundedCornerShape(999.dp),
                                            color = MaterialTheme.colorScheme.surfaceVariant
                                        ) {
                                            Text(
                                                text = stringResource(R.string.history_day_count, group.entries.size),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                                            )
                                        }
                                    }
                                }
                                items(group.entries, key = { it.id }) { entry ->
                                    if (selectionMode) {
                                        val isSelected = entry.id in selectedIds
                                        EntryListItemCard(
                                            entry = entry,
                                            intervalMillis = intervalMap[entry.id],
                                            selectionMode = true,
                                            selected = isSelected,
                                            onClick = {
                                                selectedIds = if (isSelected) {
                                                    selectedIds - entry.id
                                                } else {
                                                    selectedIds + entry.id
                                                }
                                            },
                                            modifier = Modifier.animateItem()
                                        )
                                    } else {
                                        SwipeableEntryRow(
                                            entry = entry,
                                            intervalMillis = intervalMap[entry.id],
                                            isMutating = isMutating,
                                            onClick = { onEntryClick(entry.id) },
                                            onLongClick = {
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                selectionMode = true
                                                selectedIds = setOf(entry.id)
                                            },
                                            onToggleFavorite = onToggleFavorite,
                                            onSwipeDelete = onSwipeDelete,
                                            modifier = Modifier.animateItem()
                                        )
                                    }
                                }
                            }

                            if (hasActiveFilters && !selectionMode) {
                                item(key = "footer_clear") {
                                    Box(
                                        modifier = Modifier.fillMaxWidth(),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        TextButton(
                                            onClick = {
                                                view.performTapHaptic()
                                                onClearFilters()
                                            }
                                        ) {
                                            Text(stringResource(R.string.history_clear_filters))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Floating batch action dock
                AnimatedVisibility(
                    visible = selectionMode,
                    enter = fadeIn(tween(200)) +
                        slideInVertically(FlightMotion.snappySpring()) { it / 2 } +
                        scaleIn(FlightMotion.snappySpring(), initialScale = 0.94f),
                    exit = fadeOut(tween(150)) +
                        slideOutVertically(tween(160)) { it / 2 } +
                        scaleOut(tween(150), targetScale = 0.94f),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 20.dp, vertical = 16.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(1.dp, LocalFlightLogColors.current.hairlineBorder),
                        shadowElevation = 8.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 520.dp)
                            .testTag("history_batch_dock")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val hasSelection = selectedIds.isNotEmpty()
                            val batchEditInteraction = remember { MutableInteractionSource() }
                            FilledTonalButton(
                                onClick = {
                                    view.performTapHaptic()
                                    showBatchEditSheet = true
                                },
                                enabled = hasSelection && !isMutating,
                                interactionSource = batchEditInteraction,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .pressScale(batchEditInteraction, pressedScale = 0.96f)
                                    .testTag("history_batch_edit_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Edit,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(text = stringResource(R.string.history_batch_edit))
                            }
                            val batchDeleteInteraction = remember { MutableInteractionSource() }
                            Button(
                                onClick = {
                                    view.performTapHaptic()
                                    showBatchDeleteDialog = true
                                },
                                enabled = hasSelection && !isMutating,
                                interactionSource = batchDeleteInteraction,
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.error,
                                    contentColor = MaterialTheme.colorScheme.onError
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .pressScale(batchDeleteInteraction, pressedScale = 0.96f)
                                    .testTag("history_batch_delete_button")
                            ) {
                                Icon(
                                    imageVector = AppIcons.DeleteOutline,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (hasSelection) {
                                        stringResource(R.string.history_batch_delete_count, selectedIds.size)
                                    } else {
                                        stringResource(R.string.history_batch_delete)
                                    }
                                )
                            }
                        }
                    }
                }

                // Quick add FAB (hidden while batch selection dock is active)
                AnimatedVisibility(
                    visible = !selectionMode,
                    enter = scaleIn(FlightMotion.bouncySpring(), initialScale = 0.72f) + fadeIn(tween(200)),
                    exit = scaleOut(tween(150), targetScale = 0.72f) + fadeOut(tween(140)),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(20.dp)
                ) {
                    val fabInteraction = remember { MutableInteractionSource() }
                    FloatingActionButton(
                        onClick = {
                            view.performTapHaptic()
                            onAddEntryClick()
                        },
                        interactionSource = fabInteraction,
                        modifier = Modifier
                            .pressScale(fabInteraction, pressedScale = 0.92f)
                            .testTag("history_add_fab"),
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        shape = RoundedCornerShape(18.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = stringResource(R.string.cd_add_entry)
                        )
                    }
                }
            }

            if (showBatchEditSheet && selectedIds.isNotEmpty()) {
                BatchEditSheet(
                    selectedCount = selectedIds.size,
                    isSaving = isMutating,
                    onDismiss = { if (!isMutating) showBatchEditSheet = false },
                    onApply = { update ->
                        onBatchUpdate(selectedIds, update) {
                            showBatchEditSheet = false
                            selectionMode = false
                            selectedIds = emptySet()
                        }
                    }
                )
            }

            if (showBatchDeleteDialog && selectedIds.isNotEmpty()) {
                AlertDialog(
                    onDismissRequest = { if (!isMutating) showBatchDeleteDialog = false },
                    title = {
                        Text(text = stringResource(R.string.history_batch_delete_title, selectedIds.size))
                    },
                    text = {
                        Text(text = stringResource(R.string.history_batch_delete_message))
                    },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                view.performConfirmHaptic()
                                onBatchDelete(selectedIds) {
                                    showBatchDeleteDialog = false
                                    selectionMode = false
                                    selectedIds = emptySet()
                                }
                            },
                            enabled = !isMutating,
                            modifier = Modifier.testTag("history_batch_delete_confirm")
                        ) {
                            Text(
                                text = stringResource(R.string.history_batch_delete),
                                color = MaterialTheme.colorScheme.error,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    },
                    dismissButton = {
                        TextButton(
                            onClick = {
                                view.performTapHaptic()
                                showBatchDeleteDialog = false
                            },
                            enabled = !isMutating,
                            modifier = Modifier.testTag("history_batch_delete_cancel")
                        ) {
                            Text(text = stringResource(R.string.detail_cancel))
                        }
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwipeableEntryRow(
    entry: FlightEntry,
    intervalMillis: Long?,
    isMutating: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onToggleFavorite: (String) -> Unit,
    onSwipeDelete: (FlightEntry) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val currentEntry by rememberUpdatedState(entry)
    val currentIsMutating by rememberUpdatedState(isMutating)
    val currentOnToggleFavorite by rememberUpdatedState(onToggleFavorite)
    val currentOnSwipeDelete by rememberUpdatedState(onSwipeDelete)

    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { target ->
            if (currentIsMutating) return@rememberSwipeToDismissBoxState false
            when (target) {
                SwipeToDismissBoxValue.StartToEnd -> {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    currentOnToggleFavorite(currentEntry.id)
                    false
                }
                SwipeToDismissBoxValue.EndToStart -> {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    currentOnSwipeDelete(currentEntry)
                    true
                }
                SwipeToDismissBoxValue.Settled -> true
            }
        },
        positionalThreshold = { it * 0.40f }
    )

    // Safety reset if a delete fails and the card remains in the list
    LaunchedEffect(dismissState.currentValue) {
        if (dismissState.currentValue == SwipeToDismissBoxValue.EndToStart) {
            delay(350L)
            dismissState.reset()
        }
    }

    val crossedThreshold by remember(dismissState) {
        derivedStateOf {
            dismissState.dismissDirection != SwipeToDismissBoxValue.Settled &&
                dismissState.targetValue != SwipeToDismissBoxValue.Settled
        }
    }
    LaunchedEffect(crossedThreshold) {
        if (crossedThreshold) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    SwipeToDismissBox(
        state = dismissState,
        modifier = modifier.fillMaxWidth(),
        enableDismissFromStartToEnd = !isMutating,
        enableDismissFromEndToStart = !isMutating,
        backgroundContent = {
            val direction = dismissState.dismissDirection
            val isDragging = direction != SwipeToDismissBoxValue.Settled
            val rawProgress = if (!isDragging) 0f else dismissState.progress
            val progress = if (
                rawProgress >= 0.999f &&
                dismissState.currentValue == SwipeToDismissBoxValue.Settled &&
                dismissState.targetValue == SwipeToDismissBoxValue.Settled
            ) 0f else rawProgress.coerceIn(0f, 1f)
            val iconScaleState = animateFloatAsState(
                targetValue = when {
                    crossedThreshold -> 1.24f
                    isDragging -> 1.0f
                    else -> 0.84f
                },
                animationSpec = FlightMotion.bouncySpring(),
                label = "swipe_icon_scale"
            )
            val visual = when (direction) {
                SwipeToDismissBoxValue.StartToEnd -> SwipeVisual(
                    bg = MaterialTheme.colorScheme.tertiaryContainer,
                    fg = MaterialTheme.colorScheme.onTertiaryContainer,
                    alignment = Alignment.CenterStart,
                    icon = if (entry.isFavorite) AppIcons.StarOutline else AppIcons.Star,
                    label = stringResource(
                        if (entry.isFavorite) R.string.history_swipe_unfavorite
                        else R.string.history_swipe_favorite
                    )
                )
                SwipeToDismissBoxValue.EndToStart -> SwipeVisual(
                    bg = MaterialTheme.colorScheme.errorContainer,
                    fg = MaterialTheme.colorScheme.onErrorContainer,
                    alignment = Alignment.CenterEnd,
                    icon = AppIcons.DeleteOutline,
                    label = stringResource(R.string.history_swipe_delete)
                )
                SwipeToDismissBoxValue.Settled -> SwipeVisual(
                    bg = Color.Transparent,
                    fg = Color.Transparent,
                    alignment = Alignment.Center,
                    icon = null,
                    label = ""
                )
            }
            val bgAlpha = if (isDragging) (0.38f + progress * 0.62f).coerceIn(0f, 1f) else 0f
            val bgBrush = when (direction) {
                SwipeToDismissBoxValue.StartToEnd -> Brush.horizontalGradient(
                    listOf(visual.bg.copy(alpha = bgAlpha), visual.bg.copy(alpha = bgAlpha * 0.35f))
                )
                SwipeToDismissBoxValue.EndToStart -> Brush.horizontalGradient(
                    listOf(visual.bg.copy(alpha = bgAlpha * 0.35f), visual.bg.copy(alpha = bgAlpha))
                )
                SwipeToDismissBoxValue.Settled -> null
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(18.dp))
                    .then(if (bgBrush != null) Modifier.background(bgBrush) else Modifier)
                    .padding(horizontal = 20.dp),
                contentAlignment = visual.alignment
            ) {
                if (visual.icon != null) {
                    val contentAlpha = (0.45f + progress * 0.55f).coerceIn(0f, 1f)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.graphicsLayer { alpha = contentAlpha }
                    ) {
                        if (direction == SwipeToDismissBoxValue.EndToStart) {
                            Text(
                                text = visual.label,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = visual.fg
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
                        if (direction == SwipeToDismissBoxValue.StartToEnd) {
                            Text(
                                text = visual.label,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = visual.fg
                            )
                        }
                    }
                }
            }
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
}

@Composable
private fun CompactMonthCalendarCard(
    monthStartMillis: Long,
    cells: List<HeatmapCell?>,
    selectedDayKey: String?,
    canGoNext: Boolean,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onDayClick: (HeatmapCell) -> Unit
) {
    val extended = LocalFlightLogColors.current
    AvionicsCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                TactileIconButton(onClick = onPrevMonth, hapticTick = true) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                        contentDescription = stringResource(R.string.trends_prev_period)
                    )
                }
                AnimatedContent(
                    targetState = monthStartMillis,
                    transitionSpec = {
                        val dir = if (targetState >= initialState) 1 else -1
                        (slideInHorizontally(tween(240, easing = FlightMotion.EmphasizedDecelerate)) { dir * it / 3 } +
                            fadeIn(tween(200))) togetherWith
                            (slideOutHorizontally(tween(180)) { -dir * it / 3 } + fadeOut(tween(140))) using
                            SizeTransform(clip = false)
                    },
                    label = "calendar_month_title"
                ) { targetMonth ->
                    Text(
                        text = DateTimeUtils.formatYearMonth(targetMonth),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                TactileIconButton(onClick = onNextMonth, enabled = canGoNext, hapticTick = true) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = stringResource(R.string.trends_next_period)
                    )
                }
            }

            Row(modifier = Modifier.fillMaxWidth()) {
                for (d in 1..7) {
                    Text(
                        text = DateTimeUtils.weekdayShortLabel(d).removePrefix("周"),
                        style = MaterialTheme.typography.labelSmall,
                        color = extended.mutedText,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))

            val monthPayload = remember(monthStartMillis, cells) { monthStartMillis to cells }
            AnimatedContent(
                targetState = monthPayload,
                transitionSpec = {
                    val dir = if (targetState.first >= initialState.first) 1 else -1
                    (slideInHorizontally(tween(280, easing = FlightMotion.EmphasizedDecelerate)) { dir * it / 4 } +
                        fadeIn(tween(220))) togetherWith
                        (slideOutHorizontally(tween(200)) { -dir * it / 4 } + fadeOut(tween(150))) using
                        SizeTransform(clip = false)
                },
                contentKey = { it.first },
                label = "calendar_month_grid"
            ) { (_, targetCells) ->
                val rows = remember(targetCells) { targetCells.chunked(7) }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    rows.forEach { weekRow ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            for (i in 0 until 7) {
                                val cell = weekRow.getOrNull(i)
                                if (cell == null) {
                                    Spacer(modifier = Modifier.weight(1f).aspectRatio(1f))
                                } else {
                                    val isSelected = cell.dayKey == selectedDayKey
                                    val levelColor = extended.heatmapLevels[cell.intensityLevel.coerceIn(0, 4)]
                                    val targetBg = when {
                                        isSelected -> MaterialTheme.colorScheme.primary
                                        cell.count > 0 -> levelColor.copy(alpha = 0.55f)
                                        else -> Color.Transparent
                                    }
                                    val cellBg by animateColorAsState(
                                        targetValue = targetBg,
                                        animationSpec = tween(220, easing = FlightMotion.StandardEasing),
                                        label = "cal_day_bg_${cell.dayOfMonth}"
                                    )
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .minimumInteractiveComponentSize()
                                            .aspectRatio(1f)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(cellBg)
                                            .clickable(enabled = !cell.isFuture) { onDayClick(cell) },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (cell.isToday && !isSelected) {
                                            Surface(
                                                modifier = Modifier.fillMaxSize(),
                                                shape = RoundedCornerShape(10.dp),
                                                color = Color.Transparent,
                                                border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary)
                                            ) {}
                                        }
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text(
                                                text = cell.dayOfMonth.toString(),
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = if (cell.count > 0 || cell.isToday) FontWeight.Bold else FontWeight.Normal,
                                                color = when {
                                                    isSelected -> MaterialTheme.colorScheme.onPrimary
                                                    cell.isFuture -> extended.mutedText.copy(alpha = 0.35f)
                                                    else -> MaterialTheme.colorScheme.onSurface
                                                }
                                            )
                                            if (cell.count > 0 && !isSelected) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(4.dp)
                                                        .clip(CircleShape)
                                                        .background(MaterialTheme.colorScheme.primary)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
