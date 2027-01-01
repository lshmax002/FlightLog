package com.example.ui.screens

import android.os.SystemClock
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import com.example.ui.components.LocalPageActive
import kotlin.math.PI
import kotlin.math.cos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.example.R
import com.example.domain.DashboardSummary
import com.example.domain.DateTimeUtils
import com.example.domain.FlightStatsCalculator
import com.example.model.FlightEntry
import com.example.model.UiState
import com.example.model.UserPreferences
import com.example.ui.components.AnimatedCounterDigit
import com.example.ui.components.AppIcons
import com.example.ui.components.AvionicsCard
import com.example.ui.components.AvionicsProgressBar
import com.example.ui.components.DissolvingRecordContainer
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.EntryListItemCard
import com.example.ui.components.ErrorStateCard
import com.example.ui.components.FlightMotion
import com.example.ui.components.LiquidGlassButton
import com.example.ui.components.LiquidGlassTier
import com.example.ui.components.LoadingStateBox
import com.example.ui.components.LocalBottomGlassBarInset
import com.example.ui.components.LocalTopGlassBarInset
import com.example.ui.components.OrbitalTakeoffDial
import com.example.ui.components.RestoreRecentSelectionDialog
import com.example.ui.components.RocketEasterEggState
import com.example.ui.components.SectionHeader
import com.example.ui.components.WeeklyGoalZone
import com.example.ui.components.performConfirmHaptic
import com.example.ui.components.performTapHaptic
import com.example.ui.components.resolveWeeklyGoalZone
import com.example.ui.components.weeklyGoalProgressColor
import com.example.ui.theme.LocalFlightLogColors
import com.example.ui.theme.MonoHeroTimerStyle
import com.example.ui.theme.MonoMetricStyle
import com.example.ui.theme.MonoReadoutStyle
import com.example.util.RocketHaptics
import com.example.widget.FlightWidgetUpdater
import kotlinx.coroutines.delay

@Composable
fun CounterScreen(
    entriesState: UiState<List<FlightEntry>>,
    intervalMap: Map<String, Long?>,
    preferences: UserPreferences,
    isMutating: Boolean,
    stopwatchStartMillis: Long?,
    pulseTrigger: Int,
    onQuickAdd: () -> Unit,
    onOpenDetailedAdd: () -> Unit,
    onStartStopwatch: () -> Unit,
    onStopStopwatch: () -> Unit,
    onEntryClick: (String) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onViewAllHistory: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    lastPlayedPulse: Int = 0,
    showPlusOneBadge: Boolean = true,
    isReturnPulse: Boolean = false,
    onPulseConsumed: (Int) -> Unit = {},
    onBlockedByTimer: () -> Unit = {},
    isStopwatchPaused: Boolean = false,
    onToggleStopwatchPause: () -> Unit = {},
    rocketState: RocketEasterEggState? = null,
    onRocketChargeStart: () -> Unit = {},
    onRocketChargeCancel: () -> Unit = {},
    onDialCenterChanged: (Offset) -> Unit = {},
    precomputedSummary: DashboardSummary? = null,
    precomputedRecent: List<FlightEntry>? = null,
    onHideFromRecent: (String) -> Unit = {},
    onUnhideAllRecent: () -> Unit = {},
    onUnhideSelectedRecent: (List<String>) -> Unit = { ids -> if (ids.isNotEmpty()) onUnhideAllRecent() },
    precomputedHiddenRecentCount: Int? = null
) {
    when (entriesState) {
        is UiState.Loading -> LoadingStateBox(modifier)
        is UiState.Error -> ErrorStateCard(message = entriesState.message, onRetry = onRetry, modifier = modifier)
        is UiState.Success -> {
            val entries = entriesState.data
            val view = LocalView.current
            val context = LocalContext.current
            var dissolvingIds by remember { mutableStateOf<Set<String>>(emptySet()) }
            var pendingCommitHiddenIds by remember { mutableStateOf<Set<String>>(emptySet()) }
            var showRestoreSelectionDialog by remember { mutableStateOf(false) }
            // Only wake fallback summary computation when precomputed CPU state is not supplied.
            var minuteBucket by remember { mutableLongStateOf(System.currentTimeMillis() / 60_000L) }
            LaunchedEffect(precomputedSummary == null || precomputedRecent == null) {
                if (precomputedSummary == null || precomputedRecent == null) {
                    while (true) {
                        val now = System.currentTimeMillis()
                        minuteBucket = now / 60_000L
                        val delayToNextMinute = (60_000L - (now % 60_000L)).coerceAtLeast(1_000L)
                        delay(delayToNextMinute)
                    }
                }
            }
            val summary = precomputedSummary ?: remember(entries, minuteBucket) {
                FlightStatsCalculator.computeDashboard(entries, System.currentTimeMillis())
            }
            val recentBase = precomputedRecent ?: remember(entries, minuteBucket) {
                FlightStatsCalculator.recentEntries(entries, 3, System.currentTimeMillis())
            }
            val hiddenRecentBase = precomputedHiddenRecentCount ?: remember(entries, minuteBucket) {
                FlightStatsCalculator.hiddenRecentCount(entries, System.currentTimeMillis())
            }
            val activeRecent = remember(entries, recentBase, pendingCommitHiddenIds, minuteBucket) {
                if (pendingCommitHiddenIds.isEmpty()) {
                    recentBase
                } else {
                    FlightStatsCalculator.recentEntries(
                        entriesDesc = entries,
                        limit = 3,
                        nowMillis = System.currentTimeMillis(),
                        excludeIds = pendingCommitHiddenIds
                    )
                }
            }
            val hiddenRecentCount = remember(entries, hiddenRecentBase, pendingCommitHiddenIds, minuteBucket) {
                if (pendingCommitHiddenIds.isEmpty()) {
                    hiddenRecentBase
                } else {
                    FlightStatsCalculator.hiddenRecentCount(
                        entries = entries,
                        nowMillis = System.currentTimeMillis(),
                        extraHiddenIds = pendingCommitHiddenIds
                    )
                }
            }
            val hiddenRecentEntries = remember(entries, minuteBucket, showRestoreSelectionDialog, hiddenRecentCount) {
                if (showRestoreSelectionDialog || hiddenRecentCount > 0) {
                    FlightStatsCalculator.hiddenRecentEntries(
                        entriesDesc = entries,
                        nowMillis = System.currentTimeMillis()
                    )
                } else {
                    emptyList()
                }
            }
            LaunchedEffect(entries, pendingCommitHiddenIds) {
                if (pendingCommitHiddenIds.isNotEmpty()) {
                    val cutoff = System.currentTimeMillis() - FlightStatsCalculator.RECENT_WINDOW_MILLIS
                    val stillPending = pendingCommitHiddenIds.filterTo(LinkedHashSet()) { id ->
                        val match = entries.firstOrNull { it.id == id }
                        match != null && !match.hiddenFromRecent && match.occurredAtMillis >= cutoff
                    }
                    if (stillPending.size != pendingCommitHiddenIds.size) {
                        pendingCommitHiddenIds = stillPending
                    }
                }
            }
            LaunchedEffect(activeRecent, dissolvingIds) {
                if (dissolvingIds.isNotEmpty()) {
                    val visibleIds = activeRecent.mapTo(HashSet()) { it.id }
                    val validDissolving = dissolvingIds.filterTo(LinkedHashSet()) { it in visibleIds }
                    if (validDissolving.size != dissolvingIds.size) {
                        dissolvingIds = validDissolving
                    }
                }
            }

            val topBarInset = LocalTopGlassBarInset.current
            val bottomBarInset = LocalBottomGlassBarInset.current
            Box(
                modifier = modifier.fillMaxSize(),
                contentAlignment = Alignment.TopCenter
            ) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 680.dp),
                    contentPadding = PaddingValues(
                        start = 20.dp,
                        end = 20.dp,
                        top = 12.dp + topBarInset,
                        bottom = 12.dp + bottomBarInset
                    ),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Live elapsed readout + zero-recomposition Orbital Takeoff Dial
                    item(key = "hero_dial", contentType = "hero_dial") {
                        CounterHeroSection(
                            summary = summary,
                            weeklyGoal = preferences.weeklyGoal,
                            isMutating = isMutating,
                            stopwatchStartMillis = stopwatchStartMillis,
                            isStopwatchPaused = isStopwatchPaused,
                            pulseTrigger = pulseTrigger,
                            lastPlayedPulse = lastPlayedPulse,
                            showPlusOneBadge = showPlusOneBadge,
                            isReturnPulse = isReturnPulse,
                            onPulseConsumed = onPulseConsumed,
                            onQuickAdd = onQuickAdd,
                            onBlockedByTimer = onBlockedByTimer,
                            rocketState = rocketState,
                            onRocketChargeStart = onRocketChargeStart,
                            onRocketChargeCancel = onRocketChargeCancel,
                            onDialCenterChanged = onDialCenterChanged,
                            gender = preferences.gender
                        )
                    }

                    // Quick secondary actions (Detailed / Note + Animated Stopwatch)
                    item(key = "quick_actions", contentType = "quick_actions") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            val view = LocalView.current
                            val extended = LocalFlightLogColors.current
                            val timerRunning = stopwatchStartMillis != null

                            // Left slot morphs smoothly between "Detailed Add" (idle) and "Pause / Resume" (timing)
                            AnimatedContent(
                                targetState = timerRunning,
                                transitionSpec = {
                                    (fadeIn(tween(220, easing = FlightMotion.EmphasizedDecelerate)) +
                                        scaleIn(tween(240, easing = FlightMotion.EmphasizedDecelerate), initialScale = 0.96f)) togetherWith
                                        (fadeOut(tween(150)) +
                                            scaleOut(tween(160), targetScale = 0.96f))
                                },
                                modifier = Modifier.weight(1f),
                                label = "left_action_morph"
                            ) { running ->
                                if (running) {
                                    StopwatchPauseButton(
                                        isPaused = isStopwatchPaused,
                                        gender = preferences.gender,
                                        onTogglePause = onToggleStopwatchPause,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                } else {
                                    val addInteraction = remember { MutableInteractionSource() }
                                    val addIdleTint = if (extended.isDark) {
                                        MaterialTheme.colorScheme.surface.copy(alpha = 0.46f)
                                    } else {
                                        Color.White.copy(alpha = 0.52f)
                                    }
                                    LiquidGlassButton(
                                        onClick = {
                                            view.performTapHaptic()
                                            onOpenDetailedAdd()
                                        },
                                        interactionSource = addInteraction,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 50.dp)
                                            .testTag("detailed_add_button"),
                                        shape = RoundedCornerShape(18.dp),
                                        tier = LiquidGlassTier.BUTTON,
                                        tint = addIdleTint,
                                        pressedScale = 0.96f
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.Center,
                                            modifier = Modifier.padding(horizontal = 8.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Add,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp),
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = stringResource(R.string.counter_detailed_add),
                                                style = MaterialTheme.typography.labelLarge,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                softWrap = false,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }

                            StopwatchActionButton(
                                stopwatchStartMillis = stopwatchStartMillis,
                                isStopwatchPaused = isStopwatchPaused,
                                gender = preferences.gender,
                                onStart = onStartStopwatch,
                                onStop = onStopStopwatch,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    // 3-column bento KPI strip with rolling odometer digits & increment pulse
                    item(key = "kpi_strip", contentType = "kpi_strip") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            TelemetryMiniCard(
                                label = stringResource(R.string.counter_stat_today),
                                count = summary.todayCount,
                                unit = stringResource(R.string.counter_unit_times),
                                accent = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.weight(1f)
                            )
                            TelemetryMiniCard(
                                label = stringResource(R.string.counter_stat_week),
                                count = summary.weekCount,
                                unit = stringResource(R.string.counter_unit_times),
                                accent = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.weight(1f)
                            )
                            TelemetryMiniCard(
                                label = stringResource(R.string.counter_stat_streak),
                                count = summary.currentCalmDays,
                                unit = stringResource(R.string.counter_unit_days),
                                accent = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    // Secondary compact summary bar (longest streak + total + optional weekly/quiet goals)
                    item(key = "secondary_summary", contentType = "secondary_summary") {
                        AvionicsCard(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        modifier = Modifier.weight(1f).padding(end = 8.dp),
                                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                                    ) {
                                        InlineMetric(
                                            label = stringResource(R.string.counter_stat_longest),
                                            value = "${summary.longestCalmDays}${stringResource(R.string.counter_unit_days)}"
                                        )
                                        InlineMetric(
                                            label = stringResource(R.string.counter_stat_total),
                                            value = "${summary.totalCount}${stringResource(R.string.counter_unit_times)}"
                                        )
                                    }
                                    summary.avgIntervalMillis?.let { avg ->
                                        InlineMetric(
                                            label = stringResource(R.string.trends_kpi_avg_interval),
                                            value = DateTimeUtils.formatIntervalCompact(avg),
                                            alignEnd = true
                                        )
                                    }
                                }

                                if (preferences.weeklyGoal > 0) {
                                    Spacer(modifier = Modifier.height(14.dp))
                                    val targetRatio = (summary.weekCount.toFloat() / preferences.weeklyGoal.toFloat()).coerceIn(0f, 1f)
                                    val goalZone = resolveWeeklyGoalZone(summary.weekCount, preferences.weeklyGoal)
                                    val isOver = goalZone == WeeklyGoalZone.OVER
                                    val goalAccent = weeklyGoalProgressColor(summary.weekCount, preferences.weeklyGoal)
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = if (isOver) stringResource(R.string.counter_weekly_goal_over)
                                            else stringResource(R.string.counter_weekly_goal_label),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (isOver) MaterialTheme.colorScheme.error
                                            else MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f).padding(end = 8.dp)
                                        )
                                        Text(
                                            text = "${summary.weekCount} / ${preferences.weeklyGoal}",
                                            style = MonoReadoutStyle,
                                            color = goalAccent,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(7.dp))
                                    AvionicsProgressBar(
                                        progress = targetRatio,
                                        accentColor = goalAccent,
                                        height = 7.dp,
                                        animateFromZero = true,
                                        showTipDot = goalZone == WeeklyGoalZone.UNDER
                                    )
                                }

                                if (preferences.quietGoalDays > 0) {
                                    Spacer(modifier = Modifier.height(12.dp))
                                    val targetRatio = (summary.currentCalmDays.toFloat() / preferences.quietGoalDays.toFloat()).coerceIn(0f, 1f)
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = stringResource(R.string.settings_quiet_goal_title),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f).padding(end = 8.dp)
                                        )
                                        Text(
                                            text = "${summary.currentCalmDays} / ${preferences.quietGoalDays}${stringResource(R.string.counter_unit_days)}",
                                            style = MonoReadoutStyle,
                                            color = MaterialTheme.colorScheme.secondary,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(7.dp))
                                    AvionicsProgressBar(
                                        progress = targetRatio,
                                        accentColor = MaterialTheme.colorScheme.secondary,
                                        height = 7.dp,
                                        animateFromZero = true,
                                        delayMs = 70
                                    )
                                }
                            }
                        }
                    }

                    // Recent entries
                    item(key = "recent_header", contentType = "section_header") {
                        SectionHeader(
                            title = stringResource(R.string.counter_recent_title),
                            actionLabel = if (entries.isNotEmpty()) stringResource(R.string.counter_view_all) else null,
                            onActionClick = onViewAllHistory
                        )
                    }

                    if (activeRecent.isEmpty()) {
                        item(key = "recent_empty", contentType = "empty_card") {
                            when {
                                hiddenRecentCount > 0 -> {
                                    RecentAllHiddenCard(
                                        hiddenCount = hiddenRecentCount,
                                        onRestoreAll = {
                                            if (hiddenRecentEntries.isNotEmpty()) {
                                                showRestoreSelectionDialog = true
                                            } else {
                                                onUnhideAllRecent()
                                            }
                                        },
                                        onViewHistory = onViewAllHistory,
                                        modifier = Modifier.animateItem()
                                    )
                                }
                                entries.isNotEmpty() && preferences.gender == com.example.model.UserGender.FEMALE -> {
                                    com.example.ui.components.OreTruckEmptyStateCard(
                                        title = stringResource(R.string.recent_empty_24h_title),
                                        subtitle = stringResource(R.string.recent_empty_24h_subtitle_female),
                                        modifier = Modifier.animateItem()
                                    )
                                }
                                entries.isNotEmpty() -> {
                                    EmptyStateCard(
                                        title = stringResource(R.string.recent_empty_24h_title),
                                        subtitle = stringResource(R.string.recent_empty_24h_subtitle),
                                        modifier = Modifier.animateItem()
                                    )
                                }
                                preferences.gender == com.example.model.UserGender.FEMALE -> {
                                    com.example.ui.components.OreTruckEmptyStateCard(
                                        title = stringResource(R.string.counter_no_record_yet_female),
                                        subtitle = stringResource(R.string.ore_truck_subtitle_female),
                                        modifier = Modifier.animateItem()
                                    )
                                }
                                else -> {
                                    EmptyStateCard(
                                        title = stringResource(R.string.counter_no_record_yet),
                                        subtitle = stringResource(R.string.counter_ready_hint),
                                        modifier = Modifier.animateItem()
                                    )
                                }
                            }
                        }
                    } else {
                        items(activeRecent, key = { it.id }, contentType = { "recent_entry" }) { entry ->
                            val isDissolving = entry.id in dissolvingIds
                            DissolvingRecordContainer(
                                seedKey = entry.id,
                                isDissolving = isDissolving,
                                cornerRadius = 18.dp,
                                isFavorite = entry.isFavorite,
                                durationMillis = 2000,
                                onDissolveFinished = {
                                    if (entry.id !in pendingCommitHiddenIds) {
                                        RocketHaptics.playDissolveComplete(context)
                                        pendingCommitHiddenIds = pendingCommitHiddenIds + entry.id
                                        dissolvingIds = dissolvingIds - entry.id
                                        onHideFromRecent(entry.id)
                                    }
                                },
                                modifier = Modifier.animateItem(
                                    fadeInSpec = tween(
                                        durationMillis = 420,
                                        easing = FlightMotion.EmphasizedDecelerate
                                    ),
                                    placementSpec = spring(
                                        dampingRatio = Spring.DampingRatioNoBouncy,
                                        stiffness = Spring.StiffnessMediumLow
                                    ),
                                    fadeOutSpec = tween(durationMillis = 80)
                                )
                            ) {
                                EntryListItemCard(
                                    entry = entry,
                                    intervalMillis = intervalMap[entry.id],
                                    onClick = {
                                        if (!isDissolving) onEntryClick(entry.id)
                                    },
                                    onHoldDissolveStart = {
                                        if (entry.id !in pendingCommitHiddenIds) {
                                            dissolvingIds = dissolvingIds + entry.id
                                        }
                                    },
                                    onHoldDissolveCancel = {
                                        dissolvingIds = dissolvingIds - entry.id
                                    },
                                    showDatePrefix = true,
                                    onToggleFavorite = {
                                        if (!isDissolving) onToggleFavorite(entry.id)
                                    }
                                )
                            }
                        }
                    }

                    item { Spacer(modifier = Modifier.height(12.dp)) }
                }
            }

            if (showRestoreSelectionDialog && hiddenRecentEntries.isNotEmpty()) {
                RestoreRecentSelectionDialog(
                    entries = hiddenRecentEntries,
                    intervalMap = intervalMap,
                    onConfirm = { chosenIds ->
                        showRestoreSelectionDialog = false
                        onUnhideSelectedRecent(chosenIds)
                    },
                    onDismiss = {
                        showRestoreSelectionDialog = false
                    }
                )
            }
        }
    }
}

@Composable
private fun RecentAllHiddenCard(
    hiddenCount: Int,
    onRestoreAll: () -> Unit,
    onViewHistory: () -> Unit,
    modifier: Modifier = Modifier
) {
    val view = LocalView.current
    AvionicsCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("recent_all_hidden_card"),
        cornerRadius = 22.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = AppIcons.VisibilityOff,
                contentDescription = null,
                modifier = Modifier.size(30.dp),
                tint = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = stringResource(R.string.recent_all_hidden_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.recent_all_hidden_subtitle, hiddenCount),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(16.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = {
                        view.performTapHaptic()
                        onViewHistory()
                    },
                    modifier = Modifier.testTag("view_history_from_hidden_button")
                ) {
                    Text(
                        text = stringResource(R.string.recent_view_history_button),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
                LiquidGlassButton(
                    onClick = {
                        view.performConfirmHaptic()
                        onRestoreAll()
                    },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("restore_all_recent_button"),
                    shape = RoundedCornerShape(999.dp),
                    tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.82f),
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.72f)
                ) {
                    Text(
                        text = stringResource(R.string.recent_restore_all_button),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun StopwatchPauseButton(
    isPaused: Boolean,
    onTogglePause: () -> Unit,
    modifier: Modifier = Modifier,
    gender: com.example.model.UserGender = com.example.model.UserGender.MALE
) {
    val isFemale = gender == com.example.model.UserGender.FEMALE
    val view = LocalView.current
    val extended = LocalFlightLogColors.current
    val interactionSource = remember { MutableInteractionSource() }
    val labelText = stringResource(
        when {
            isPaused && isFemale -> R.string.counter_timer_resume_female
            isPaused -> R.string.counter_timer_resume
            isFemale -> R.string.counter_timer_pause_female
            else -> R.string.counter_timer_pause
        }
    )
    val accentColor by animateColorAsState(
        targetValue = if (isPaused) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.tertiary,
        animationSpec = tween(220, easing = FlightMotion.StandardEasing),
        label = "pause_btn_accent"
    )
    val bgTint by animateColorAsState(
        targetValue = if (isPaused) {
            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = if (extended.isDark) 0.62f else 0.72f)
        } else {
            MaterialTheme.colorScheme.surface.copy(alpha = if (extended.isDark) 0.48f else 0.60f)
        },
        animationSpec = tween(220, easing = FlightMotion.StandardEasing),
        label = "pause_btn_bg"
    )
    val labelColor by animateColorAsState(
        targetValue = if (isPaused) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurface,
        animationSpec = tween(220),
        label = "pause_btn_text"
    )

    LiquidGlassButton(
        onClick = {
            view.performTapHaptic()
            onTogglePause()
        },
        interactionSource = interactionSource,
        modifier = modifier
            .height(50.dp)
            .testTag("stopwatch_pause_button")
            .semantics { contentDescription = labelText },
        shape = RoundedCornerShape(18.dp),
        tier = LiquidGlassTier.BUTTON,
        tint = bgTint,
        borderColor = accentColor.copy(alpha = if (isPaused) 0.72f else 0.48f),
        pressedScale = 0.96f
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 12.dp)
        ) {
            AnimatedContent(
                targetState = isPaused,
                transitionSpec = {
                    (fadeIn(tween(180)) + scaleIn(tween(200), initialScale = 0.72f)) togetherWith
                        (fadeOut(tween(120)) + scaleOut(tween(140), targetScale = 0.72f))
                },
                label = "pause_icon_morph"
            ) { paused ->
                Icon(
                    painter = painterResource(
                        if (paused) R.drawable.ic_widget_play else R.drawable.ic_widget_pause
                    ),
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = accentColor
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = labelText,
                style = MaterialTheme.typography.labelLarge,
                color = labelColor,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
private fun StopwatchActionButton(
    stopwatchStartMillis: Long?,
    onStart: () -> Unit,
    onStop: () -> Unit,
    modifier: Modifier = Modifier,
    isStopwatchPaused: Boolean = false,
    gender: com.example.model.UserGender = com.example.model.UserGender.MALE
) {
    val isFemale = gender == com.example.model.UserGender.FEMALE
    val view = LocalView.current
    val timerRunning = stopwatchStartMillis != null
    val interactionSource = remember { MutableInteractionSource() }
    val extended = LocalFlightLogColors.current
    val swIdleTint = if (extended.isDark) {
        MaterialTheme.colorScheme.surface.copy(alpha = 0.46f)
    } else {
        Color.White.copy(alpha = 0.52f)
    }
    val bgColor by animateColorAsState(
        targetValue = when {
            timerRunning && isStopwatchPaused -> MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = if (extended.isDark) 0.50f else 0.58f)
            timerRunning -> MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = if (extended.isDark) 0.72f else 0.78f)
            else -> swIdleTint
        },
        animationSpec = tween(240, easing = FlightMotion.StandardEasing),
        label = "stopwatch_bg"
    )
    val iconTint by animateColorAsState(
        targetValue = if (timerRunning) MaterialTheme.colorScheme.tertiary
        else MaterialTheme.colorScheme.secondary,
        animationSpec = tween(220),
        label = "stopwatch_tint"
    )
    val stopContentDesc = stringResource(
        when {
            timerRunning && isFemale -> R.string.counter_timer_stop_female
            timerRunning -> R.string.counter_timer_stop
            else -> R.string.counter_timer_start
        }
    )

    LiquidGlassButton(
        onClick = {
            view.performTapHaptic()
            if (timerRunning) onStop() else onStart()
        },
        interactionSource = interactionSource,
        modifier = modifier
            .height(50.dp)
            .testTag("stopwatch_button")
            .semantics { contentDescription = stopContentDesc },
        shape = RoundedCornerShape(18.dp),
        tier = LiquidGlassTier.BUTTON,
        tint = bgColor,
        borderColor = when {
            timerRunning && isStopwatchPaused -> MaterialTheme.colorScheme.tertiary.copy(alpha = 0.52f)
            timerRunning -> MaterialTheme.colorScheme.tertiary.copy(alpha = 0.80f)
            else -> Color.Unspecified
        },
        pressedScale = 0.96f
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = if (timerRunning) 10.dp else 12.dp)
        ) {
            AnimatedVisibility(
                visible = timerRunning && !isStopwatchPaused,
                enter = fadeIn(tween(180)) + expandHorizontally(tween(220)),
                exit = fadeOut(tween(140)) + shrinkHorizontally(tween(180))
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    PulsingRecordingDot(color = MaterialTheme.colorScheme.tertiary)
                    Spacer(modifier = Modifier.width(6.dp))
                }
            }
            AnimatedContent(
                targetState = timerRunning,
                transitionSpec = {
                    (fadeIn(tween(180)) + scaleIn(tween(200), initialScale = 0.7f)) togetherWith
                        (fadeOut(tween(120)) + scaleOut(tween(140), targetScale = 0.7f))
                },
                label = "stopwatch_icon_morph"
            ) { running ->
                Icon(
                    imageVector = if (running) AppIcons.Stop else AppIcons.Timer,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = iconTint
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            StopwatchButtonLabel(
                startMillis = stopwatchStartMillis,
                isPaused = isStopwatchPaused,
                runningColor = MaterialTheme.colorScheme.onTertiaryContainer,
                idleColor = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun PulsingRecordingDot(color: Color) {
    val isPageActive = LocalPageActive.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val pulsePhase = remember { mutableFloatStateOf(0.5f) }
    LaunchedEffect(isPageActive, lifecycleOwner) {
        if (!isPageActive) return@LaunchedEffect
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            var elapsed = 0f
            var lastNanos = 0L
            var lastEmitNanos = 0L
            while (true) {
                withFrameNanos { now ->
                    if (lastNanos == 0L) {
                        lastNanos = now
                        lastEmitNanos = now
                    } else if ((now - lastEmitNanos) >= 32_000_000L) {
                        elapsed += ((now - lastNanos) * 1e-9).toFloat().coerceIn(0f, 0.08f)
                        pulsePhase.floatValue = 0.675f - 0.325f * cos(elapsed * (PI.toFloat() / 0.72f))
                        lastNanos = now
                        lastEmitNanos = now
                    }
                }
            }
        }
    }
    Canvas(modifier = Modifier.size(10.dp)) {
        val p = pulsePhase.floatValue
        val c = center
        drawCircle(color = color.copy(alpha = 0.32f * p), radius = (3.2f + p * 1.8f).dp.toPx(), center = c)
        drawCircle(color = color, radius = 2.6.dp.toPx(), center = c)
    }
}

@Composable
private fun ElapsedSinceLastReadout(
    lastMillis: Long?,
    color: Color,
    gender: com.example.model.UserGender = com.example.model.UserGender.MALE
) {
    if (lastMillis == null) {
        Text(
            text = stringResource(
                if (gender == com.example.model.UserGender.FEMALE) R.string.counter_no_record_yet_female
                else R.string.counter_no_record_yet
            ),
            style = MonoHeroTimerStyle,
            color = color,
            textAlign = TextAlign.Center,
            modifier = Modifier.testTag("elapsed_since_last_text")
        )
        return
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    var nowMillis by remember(lastMillis) { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(lastMillis, lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                val now = System.currentTimeMillis()
                nowMillis = now
                val elapsed = (now - lastMillis).coerceAtLeast(0L)
                val delayMs = (1_000L - (elapsed % 1_000L)).coerceAtLeast(100L)
                delay(delayMs)
            }
        }
    }
    Text(
        text = DateTimeUtils.formatElapsedTimer((nowMillis - lastMillis).coerceAtLeast(0L)),
        style = MonoHeroTimerStyle,
        color = color,
        textAlign = TextAlign.Center,
        modifier = Modifier.testTag("elapsed_since_last_text")
    )
}

private fun anchorStopwatchState(context: android.content.Context, startMillis: Long): Pair<Long, Long> {
    val snapshot = FlightWidgetUpdater.readTimerState(context)
    val baseMs = if (snapshot.running) {
        snapshot.accumulatedMs
    } else {
        (SystemClock.elapsedRealtime() - startMillis).coerceAtLeast(0L)
    }
    return baseMs to SystemClock.elapsedRealtime()
}

@Composable
private fun StopwatchButtonLabel(
    startMillis: Long?,
    runningColor: Color,
    idleColor: Color,
    isPaused: Boolean = false
) {
    if (startMillis == null) {
        Text(
            text = stringResource(R.string.counter_timer_start),
            style = MaterialTheme.typography.labelLarge,
            color = idleColor,
            maxLines = 1,
            softWrap = false
        )
        return
    }
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var elapsedMs by remember(startMillis, isPaused) {
        mutableLongStateOf(anchorStopwatchState(context, startMillis).first)
    }
    LaunchedEffect(startMillis, isPaused, lifecycleOwner) {
        val (initialBase, _) = anchorStopwatchState(context, startMillis)
        elapsedMs = initialBase
        if (isPaused) return@LaunchedEffect
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            val (baseMs, anchorMs) = anchorStopwatchState(context, startMillis)
            while (true) {
                elapsedMs = baseMs + (SystemClock.elapsedRealtime() - anchorMs).coerceAtLeast(0L)
                delay(50L)
            }
        }
    }
    Text(
        text = DateTimeUtils.formatStopwatchMillis(elapsedMs),
        style = MonoReadoutStyle.copy(fontSize = 12.5.sp),
        color = runningColor,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Ellipsis
    )
}

@Composable
private fun ActiveStopwatchHeroReadout(
    startMillis: Long,
    color: Color,
    isPaused: Boolean = false
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var elapsedMs by remember(startMillis, isPaused) {
        mutableLongStateOf(anchorStopwatchState(context, startMillis).first)
    }
    LaunchedEffect(startMillis, isPaused, lifecycleOwner) {
        val (initialBase, _) = anchorStopwatchState(context, startMillis)
        elapsedMs = initialBase
        if (isPaused) return@LaunchedEffect
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            val (baseMs, anchorMs) = anchorStopwatchState(context, startMillis)
            while (true) {
                elapsedMs = baseMs + (SystemClock.elapsedRealtime() - anchorMs).coerceAtLeast(0L)
                delay(50L)
            }
        }
    }
    Text(
        text = DateTimeUtils.formatStopwatchMillis(elapsedMs),
        style = MonoHeroTimerStyle,
        color = color,
        textAlign = TextAlign.Center,
        maxLines = 1,
        softWrap = false,
        modifier = Modifier.testTag("active_stopwatch_hero_text")
    )
}

@Composable
private fun CounterHeroSection(
    summary: DashboardSummary,
    weeklyGoal: Int,
    isMutating: Boolean,
    stopwatchStartMillis: Long?,
    pulseTrigger: Int,
    lastPlayedPulse: Int,
    showPlusOneBadge: Boolean,
    isReturnPulse: Boolean,
    onPulseConsumed: (Int) -> Unit,
    onQuickAdd: () -> Unit,
    onBlockedByTimer: () -> Unit,
    isStopwatchPaused: Boolean = false,
    rocketState: RocketEasterEggState? = null,
    onRocketChargeStart: () -> Unit = {},
    onRocketChargeCancel: () -> Unit = {},
    onDialCenterChanged: (Offset) -> Unit = {},
    gender: com.example.model.UserGender = com.example.model.UserGender.MALE
) {
    val isFemale = gender == com.example.model.UserGender.FEMALE
    val isTimerRunning = stopwatchStartMillis != null
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = when {
                isTimerRunning && isStopwatchPaused && isFemale -> stringResource(R.string.counter_timer_paused_title_female)
                isTimerRunning && isStopwatchPaused -> stringResource(R.string.counter_timer_paused_title)
                isTimerRunning && isFemale -> stringResource(R.string.counter_timer_locked_title_female)
                isTimerRunning -> stringResource(R.string.counter_timer_locked_title)
                else -> stringResource(R.string.counter_since_last)
            },
            style = MaterialTheme.typography.labelMedium,
            color = if (isTimerRunning) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
            letterSpacing = 1.2.sp
        )
        Spacer(modifier = Modifier.height(6.dp))
        if (isTimerRunning && stopwatchStartMillis != null) {
            ActiveStopwatchHeroReadout(
                startMillis = stopwatchStartMillis,
                isPaused = isStopwatchPaused,
                color = MaterialTheme.colorScheme.tertiary
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = stringResource(
                    when {
                        isStopwatchPaused && isFemale -> R.string.widget_timer_paused_sub_female
                        isStopwatchPaused -> R.string.widget_timer_paused_sub
                        isFemale -> R.string.widget_timer_gauge_sub_female
                        else -> R.string.widget_timer_gauge_sub
                    }
                ),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            val lastMillis = summary.lastEndedAtMillis
            ElapsedSinceLastReadout(
                lastMillis = lastMillis,
                color = MaterialTheme.colorScheme.onBackground,
                gender = gender
            )
            if (lastMillis != null) {
                Spacer(modifier = Modifier.height(4.dp))
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = DateTimeUtils.formatFullDate(lastMillis),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = DateTimeUtils.formatTime(lastMillis),
                        style = MonoReadoutStyle.copy(fontSize = 11.sp),
                        color = LocalFlightLogColors.current.mutedText
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        OrbitalTakeoffDial(
            weekCount = summary.weekCount,
            weeklyGoal = weeklyGoal,
            isMutating = isMutating,
            pulseTrigger = pulseTrigger,
            onQuickAdd = onQuickAdd,
            showPlusOneBadge = showPlusOneBadge,
            isTimerRunning = isTimerRunning,
            lastPlayedPulse = lastPlayedPulse,
            returnPulse = isReturnPulse,
            onPulseConsumed = onPulseConsumed,
            onBlockedByTimer = onBlockedByTimer,
            rocketState = rocketState,
            onRocketChargeStart = onRocketChargeStart,
            onRocketChargeCancel = onRocketChargeCancel,
            onDialCenterChanged = onDialCenterChanged,
            gender = gender
        )
    }
}

@Composable
private fun TelemetryMiniCard(
    label: String,
    count: Int,
    unit: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    var prevCount by remember { mutableIntStateOf(count) }
    val pulseAnim = remember { Animatable(0f) }
    LaunchedEffect(count) {
        if (count > prevCount) {
            pulseAnim.snapTo(1f)
            pulseAnim.animateTo(0f, tween(540, easing = FastOutSlowInEasing))
        }
        prevCount = count
    }

    val baseBorder = LocalFlightLogColors.current.hairlineBorder
    val borderHighlighted by remember { derivedStateOf { pulseAnim.value > 0.15f } }
    val borderColor by animateColorAsState(
        targetValue = if (borderHighlighted) {
            lerp(baseBorder, accent, 0.72f)
        } else {
            baseBorder
        },
        animationSpec = tween(320),
        label = "kpi_border_$label"
    )

    AvionicsCard(
        modifier = modifier.graphicsLayer {
            val s = 1f + pulseAnim.value * 0.045f
            scaleX = s
            scaleY = s
        },
        cornerRadius = 18.dp,
        borderColor = if (borderHighlighted) borderColor else Color.Unspecified
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.Start
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                AnimatedCounterDigit(
                    count = count,
                    style = MonoMetricStyle,
                    color = accent
                )
                Text(
                    text = unit,
                    style = MaterialTheme.typography.bodySmall,
                    color = LocalFlightLogColors.current.mutedText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(bottom = 3.dp)
                )
            }
        }
    }
}

@Composable
private fun InlineMetric(
    label: String,
    value: String,
    alignEnd: Boolean = false
) {
    Column(horizontalAlignment = if (alignEnd) Alignment.End else Alignment.Start) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            style = MonoReadoutStyle.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
