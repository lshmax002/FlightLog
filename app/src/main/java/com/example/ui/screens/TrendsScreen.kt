package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.domain.DateTimeUtils
import com.example.domain.FlightStatsCalculator
import com.example.model.FlightEntry
import com.example.model.TrendPeriodMode
import com.example.model.UiState
import com.example.ui.components.AvionicsCard
import com.example.ui.components.DistributionBreakdownCard
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorStateCard
import com.example.ui.components.FlightMotion
import com.example.ui.components.FrequencyTrendChartCard
import com.example.ui.components.LoadingStateBox
import com.example.ui.components.LocalBottomGlassBarInset
import com.example.ui.components.LocalTopGlassBarInset
import com.example.ui.components.MonthHeatmapCard
import com.example.ui.components.TactileIconButton
import com.example.ui.components.performTickHaptic
import com.example.ui.theme.LocalFlightLogColors
import com.example.ui.theme.MonoMetricStyle
import com.example.ui.theme.MonoReadoutStyle
import com.example.util.AppLocaleHelper
import com.example.viewmodel.TrendComputedData
import java.util.Locale

private data class PeriodHeaderState(
    val mode: TrendPeriodMode,
    val offset: Int,
    val title: String,
    val dateRange: String
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrendsScreen(
    entriesState: UiState<List<FlightEntry>>,
    mode: TrendPeriodMode,
    periodOffset: Int,
    onModeChange: (TrendPeriodMode) -> Unit,
    onStepPeriod: (Int) -> Unit,
    onResetPeriod: () -> Unit,
    onJumpToDayHistory: (dayKey: String, dayStartMillis: Long) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    precomputed: TrendComputedData? = null
) {
    when (entriesState) {
        is UiState.Loading -> LoadingStateBox(modifier)
        is UiState.Error -> ErrorStateCard(message = entriesState.message, onRetry = onRetry, modifier = modifier)
        is UiState.Success -> {
            val context = LocalContext.current
            val view = LocalView.current
            val activeLanguage by AppLocaleHelper.languageFlow.collectAsStateWithLifecycle()
            val entries = entriesState.data
            val precomputedReport = precomputed?.takeIf { it.entriesState is UiState.Success }?.report
            val report = precomputedReport ?: run {
                val nowMillis = remember(entries, mode, periodOffset) { System.currentTimeMillis() }
                val todLabels = remember(context, activeLanguage) {
                    listOf(
                        context.getString(R.string.trends_tod_midnight),
                        context.getString(R.string.trends_tod_late_night),
                        context.getString(R.string.trends_tod_morning),
                        context.getString(R.string.trends_tod_afternoon),
                        context.getString(R.string.trends_tod_evening)
                    )
                }
                remember(entries, mode, periodOffset, nowMillis, activeLanguage) {
                    FlightStatsCalculator.computeTrendReport(
                        entriesDesc = entries,
                        mode = mode,
                        periodOffset = periodOffset,
                        nowMillis = nowMillis,
                        todLabels = todLabels,
                        moodLabelProvider = { mood -> context.getString(mood.labelRes) }
                    )
                }
            }

            var selectedBucketIndex by remember(mode, periodOffset) { mutableStateOf<Int?>(null) }
            val selectedDayKey = selectedBucketIndex?.let { report.buckets.getOrNull(it)?.dayKey }

            val deltaText = when {
                report.deltaCount == 0 -> stringResource(
                    if (mode == TrendPeriodMode.WEEK) R.string.trends_delta_same_week
                    else R.string.trends_delta_same_month
                )
                report.deltaCount > 0 -> stringResource(
                    if (mode == TrendPeriodMode.WEEK) R.string.trends_delta_up_week
                    else R.string.trends_delta_up_month,
                    report.deltaCount
                )
                else -> stringResource(
                    if (mode == TrendPeriodMode.WEEK) R.string.trends_delta_down_week
                    else R.string.trends_delta_down_month,
                    report.deltaCount
                )
            }
            val deltaColor = when {
                report.deltaCount < 0 -> MaterialTheme.colorScheme.secondary
                report.deltaCount > 0 -> MaterialTheme.colorScheme.tertiary
                else -> LocalFlightLogColors.current.mutedText
            }
            val dash = stringResource(R.string.trends_insufficient_interval)

            val topBarInset = LocalTopGlassBarInset.current
            val bottomBarInset = LocalBottomGlassBarInset.current
            val isDark = LocalFlightLogColors.current.isDark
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
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Week / Month Segmented Switch
                    item(key = "mode_switch", contentType = "mode_switch") {
                        SingleChoiceSegmentedButtonRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("trends_mode_switch")
                        ) {
                            TrendPeriodMode.entries.forEachIndexed { index, itemMode ->
                                SegmentedButton(
                                    selected = mode == itemMode,
                                    onClick = {
                                        view.performTickHaptic()
                                        onModeChange(itemMode)
                                    },
                                    shape = SegmentedButtonDefaults.itemShape(
                                        index = index,
                                        count = TrendPeriodMode.entries.size
                                    ),
                                    colors = SegmentedButtonDefaults.colors(
                                        activeContainerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (isDark) 0.68f else 0.78f),
                                        activeContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                        inactiveContainerColor = if (isDark) {
                                            MaterialTheme.colorScheme.surface.copy(alpha = 0.48f)
                                        } else {
                                            Color.White.copy(alpha = 0.60f)
                                        }
                                    ),
                                    modifier = Modifier.testTag("trends_mode_${itemMode.name.lowercase()}")
                                ) {
                                    Text(
                                        text = stringResource(itemMode.labelRes),
                                        fontWeight = if (mode == itemMode) FontWeight.SemiBold else FontWeight.Normal
                                    )
                                }
                            }
                        }
                    }

                    // Period stepper bar
                    item(key = "period_stepper", contentType = "period_stepper") {
                        AvionicsCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 18.dp) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 6.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                TactileIconButton(
                                    onClick = { onStepPeriod(-1) },
                                    hapticTick = true,
                                    modifier = Modifier.testTag("trends_prev_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                                        contentDescription = stringResource(R.string.trends_prev_period)
                                    )
                                }
                                val headerState = remember(mode, periodOffset, report.periodTitle, report.dateRangeLabel, activeLanguage) {
                                    PeriodHeaderState(mode, periodOffset, report.periodTitle, report.dateRangeLabel)
                                }
                                AnimatedContent(
                                    targetState = headerState,
                                    transitionSpec = {
                                        val sameMode = initialState.mode == targetState.mode
                                        if (sameMode && targetState.offset != initialState.offset) {
                                            val dir = if (targetState.offset > initialState.offset) 1 else -1
                                            (slideInHorizontally(tween(260, easing = FlightMotion.EmphasizedDecelerate)) { dir * it / 3 } +
                                                fadeIn(tween(220))) togetherWith
                                                (slideOutHorizontally(tween(180)) { -dir * it / 3 } + fadeOut(tween(140)))
                                        } else {
                                            fadeIn(tween(220)) togetherWith fadeOut(tween(150))
                                        } using SizeTransform(clip = false)
                                    },
                                    contentKey = { "${it.mode}_${it.offset}_${it.title}" },
                                    label = "trends_period_header",
                                    modifier = Modifier.weight(1f)
                                ) { current ->
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = current.title,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = current.dateRange,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    AnimatedVisibility(
                                        visible = report.canGoNext,
                                        enter = fadeIn(tween(180)) + expandHorizontally(tween(220, easing = FlightMotion.EmphasizedDecelerate)),
                                        exit = fadeOut(tween(140)) + shrinkHorizontally(tween(180))
                                    ) {
                                        TextButton(
                                            onClick = {
                                                view.performTickHaptic()
                                                onResetPeriod()
                                            },
                                            modifier = Modifier.testTag("trends_back_current")
                                        ) {
                                            Text(
                                                text = stringResource(R.string.trends_back_current),
                                                style = MaterialTheme.typography.labelMedium,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }
                                    }
                                    TactileIconButton(
                                        onClick = { onStepPeriod(1) },
                                        enabled = report.canGoNext,
                                        hapticTick = true,
                                        modifier = Modifier.testTag("trends_next_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                            contentDescription = stringResource(R.string.trends_next_period)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 2x2 KPI Grid
                    item(key = "kpi_grid", contentType = "kpi_grid") {
                        Column(
                            modifier = Modifier.animateItem(),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                TrendKpiCard(
                                    label = stringResource(R.string.trends_kpi_total),
                                    value = "${report.totalCount} ${stringResource(R.string.counter_unit_times)}",
                                    badgeText = deltaText,
                                    badgeColor = deltaColor,
                                    modifier = Modifier.weight(1f)
                                )
                                TrendKpiCard(
                                    label = stringResource(R.string.trends_kpi_daily_avg),
                                    value = String.format(Locale.US, "%.2f", report.dailyAverage),
                                    badgeText = "${stringResource(R.string.counter_unit_times)}/${stringResource(R.string.counter_unit_days)}",
                                    badgeColor = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                TrendKpiCard(
                                    label = stringResource(R.string.trends_kpi_avg_interval),
                                    value = report.avgIntervalMillis?.let { DateTimeUtils.formatIntervalCompact(it) } ?: dash,
                                    badgeText = null,
                                    badgeColor = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.weight(1f)
                                )
                                TrendKpiCard(
                                    label = stringResource(R.string.trends_kpi_max_interval),
                                    value = report.longestIntervalMillis?.let { DateTimeUtils.formatIntervalCompact(it) } ?: dash,
                                    badgeText = report.shortestIntervalMillis?.let {
                                        stringResource(R.string.trends_shortest_interval, DateTimeUtils.formatIntervalCompact(it))
                                    },
                                    badgeColor = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    // Interactive Main Trend Chart
                    item(key = "main_chart", contentType = "main_chart") {
                        FrequencyTrendChartCard(
                            title = stringResource(
                                if (mode == TrendPeriodMode.WEEK) R.string.trends_chart_weekly_title
                                else R.string.trends_chart_monthly_title
                            ),
                            mode = mode,
                            buckets = report.buckets,
                            rollingAverage = report.rollingAverage,
                            selectedIndex = selectedBucketIndex,
                            onSelectIndex = { selectedBucketIndex = it },
                            onViewDayClick = { bucket ->
                                onJumpToDayHistory(bucket.dayKey, bucket.dayStartMillis)
                            },
                            modifier = Modifier.animateItem()
                        )
                    }

                    // Month Heatmap
                    if (mode == TrendPeriodMode.MONTH) {
                        item(key = "month_heatmap", contentType = "heatmap") {
                            MonthHeatmapCard(
                                cells = report.heatmapCells,
                                selectedDayKey = selectedDayKey,
                                onCellClick = { cell ->
                                    val idx = report.buckets.indexOfFirst { it.dayKey == cell.dayKey }
                                    if (idx >= 0) {
                                        selectedBucketIndex = if (selectedBucketIndex == idx) null else idx
                                    }
                                },
                                modifier = Modifier.animateItem()
                            )
                        }
                    }

                    if (report.totalCount == 0) {
                        item(key = "period_empty", contentType = "empty_card") {
                            val isFemaleTrends = LocalFlightLogColors.current.isFemale
                            EmptyStateCard(
                                title = stringResource(R.string.trends_empty_title),
                                subtitle = stringResource(
                                    if (isFemaleTrends) R.string.trends_empty_subtitle_female
                                    else R.string.trends_empty_subtitle
                                ),
                                modifier = Modifier.animateItem()
                            )
                        }
                    } else {
                        // Time-of-day distribution
                        item(key = "tod_dist", contentType = "distribution") {
                            val todChips = buildList {
                                report.busiestTimeOfDayLabel?.takeIf { it.isNotEmpty() }?.let {
                                    add(stringResource(R.string.trends_busiest_tod, it) to MaterialTheme.colorScheme.tertiary)
                                }
                                report.quietestTimeOfDayLabel?.takeIf { it.isNotEmpty() }?.let {
                                    add(stringResource(R.string.trends_quietest_tod, it) to MaterialTheme.colorScheme.secondary)
                                }
                            }
                            DistributionBreakdownCard(
                                title = stringResource(R.string.trends_tod_title),
                                slots = report.timeOfDaySlots,
                                accentColor = MaterialTheme.colorScheme.primary,
                                showPercentage = true,
                                highlightChips = todChips,
                                modifier = Modifier.animateItem()
                            )
                        }

                        // Weekday distribution
                        item(key = "weekday_dist", contentType = "distribution") {
                            val chips = buildList {
                                report.busiestWeekdayLabel?.let {
                                    add(stringResource(R.string.trends_busiest_day, it) to MaterialTheme.colorScheme.tertiary)
                                }
                                report.quietestWeekdayLabel?.let {
                                    add(stringResource(R.string.trends_quietest_day, it) to MaterialTheme.colorScheme.secondary)
                                }
                            }
                            DistributionBreakdownCard(
                                title = stringResource(R.string.trends_weekday_title),
                                slots = report.weekdaySlots,
                                accentColor = MaterialTheme.colorScheme.secondary,
                                showPercentage = false,
                                highlightChips = chips,
                                modifier = Modifier.animateItem()
                            )
                        }

                        // Mood distribution
                        if (report.moodSlots.isNotEmpty()) {
                            item(key = "mood_dist", contentType = "distribution") {
                                DistributionBreakdownCard(
                                    title = stringResource(R.string.trends_mood_title),
                                    slots = report.moodSlots,
                                    accentColor = MaterialTheme.colorScheme.tertiary,
                                    showPercentage = true,
                                    modifier = Modifier.animateItem()
                                )
                            }
                        }
                    }

                    item { Spacer(modifier = Modifier.height(12.dp)) }
                }
            }
        }
    }
}

@Composable
private fun TrendKpiCard(
    label: String,
    value: String,
    badgeText: String?,
    badgeColor: Color,
    modifier: Modifier = Modifier
) {
    AvionicsCard(modifier = modifier, cornerRadius = 18.dp) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(6.dp))
            AnimatedContent(
                targetState = value,
                transitionSpec = {
                    (fadeIn(tween(200, easing = FlightMotion.EmphasizedDecelerate)) +
                        slideInVertically(tween(220, easing = FlightMotion.EmphasizedDecelerate)) { it / 3 }) togetherWith
                        (fadeOut(tween(140)) + slideOutVertically(tween(140)) { -it / 3 }) using
                        SizeTransform(clip = false)
                },
                label = "kpi_value_$label"
            ) { currentValue ->
                Text(
                    text = currentValue,
                    style = MonoMetricStyle.copy(fontSize = MaterialTheme.typography.titleLarge.fontSize),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            if (badgeText != null) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = badgeColor.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.3f))
                ) {
                    Text(
                        text = badgeText,
                        style = MonoReadoutStyle.copy(fontSize = MaterialTheme.typography.labelSmall.fontSize),
                        color = badgeColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            } else {
                Spacer(modifier = Modifier.height(20.dp))
            }
        }
    }
}
