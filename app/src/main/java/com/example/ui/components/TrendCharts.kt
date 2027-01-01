package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.domain.ChartBucket
import com.example.domain.DateTimeUtils
import com.example.domain.DistributionSlot
import com.example.domain.HeatmapCell
import com.example.model.TrendPeriodMode
import com.example.ui.theme.LocalFlightLogColors
import com.example.ui.theme.MonoReadoutStyle
import com.example.util.AppLocaleHelper
import kotlin.math.ceil
import kotlin.math.roundToInt

private val GRID_FRACTIONS = floatArrayOf(0f, 0.5f, 1f)

@Composable
fun FrequencyTrendChartCard(
    title: String,
    mode: TrendPeriodMode,
    buckets: List<ChartBucket>,
    rollingAverage: List<Float>,
    selectedIndex: Int?,
    onSelectIndex: (Int?) -> Unit,
    onViewDayClick: (ChartBucket) -> Unit,
    modifier: Modifier = Modifier
) {
    val extended = LocalFlightLogColors.current
    val activeLanguage by AppLocaleHelper.languageFlow.collectAsStateWithLifecycle()
    val primary = MaterialTheme.colorScheme.primary
    val primaryBright = MaterialTheme.colorScheme.onPrimaryContainer
    val tertiary = MaterialTheme.colorScheme.tertiary
    val secondary = MaterialTheme.colorScheme.secondary
    val gridColor = extended.hairlineBorder.copy(alpha = 0.65f)
    val mutedBar = MaterialTheme.colorScheme.surfaceVariant

    val rawMax = remember(buckets) { buckets.maxOfOrNull { it.count } ?: 0 }
    val yMax = when {
        rawMax <= 2 -> 2
        rawMax <= 4 -> 4
        else -> (ceil(rawMax / 2.0) * 2.0).toInt()
    }
    val yMid = yMax / 2

    val dashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f) }
    val selectedBarBrush = remember(primaryBright, primary) {
        Brush.verticalGradient(listOf(primaryBright, primary))
    }
    val normalBarBrush = remember(primary) {
        Brush.verticalGradient(listOf(primary, primary.copy(alpha = 0.42f)))
    }
    val areaFillBrush = remember(tertiary) {
        Brush.verticalGradient(listOf(tertiary.copy(alpha = 0.16f), Color.Transparent))
    }
    val density = androidx.compose.ui.platform.LocalDensity.current
    val trendGlowStroke = remember(density) { Stroke(width = with(density) { 6.dp.toPx() }, cap = StrokeCap.Round) }
    val trendLineStroke = remember(density) { Stroke(width = with(density) { 2.dp.toPx() }, cap = StrokeCap.Round) }
    val haptic = LocalHapticFeedback.current
    val linePath = remember { Path() }
    val fillPath = remember { Path() }
    val points = remember { ArrayList<Offset>(32) }
    val currentSelectedIndex by rememberUpdatedState(selectedIndex)
    val currentOnSelectIndex by rememberUpdatedState(onSelectIndex)

    var lastSelectedIndex by remember(mode, buckets.firstOrNull()?.dayKey) { mutableIntStateOf(0) }
    LaunchedEffect(selectedIndex, buckets.size) {
        if (selectedIndex != null && selectedIndex in buckets.indices) {
            lastSelectedIndex = selectedIndex
        }
    }
    val cursorIndexState = animateFloatAsState(
        targetValue = (selectedIndex ?: lastSelectedIndex).coerceIn(0, (buckets.size - 1).coerceAtLeast(0)).toFloat(),
        animationSpec = FlightMotion.snappySpring(),
        label = "chart_cursor_index"
    )
    val cursorAlphaState = animateFloatAsState(
        targetValue = if (selectedIndex != null && selectedIndex in buckets.indices) 1f else 0f,
        animationSpec = tween(180, easing = FlightMotion.StandardEasing),
        label = "chart_cursor_alpha"
    )

    val reveal = remember(mode, buckets.firstOrNull()?.dayKey) { Animatable(0f) }
    LaunchedEffect(mode, buckets.firstOrNull()?.dayKey) {
        reveal.snapTo(0f)
        reveal.animateTo(1f, animationSpec = tween(560, easing = LinearEasing))
    }

    val selectedBucket = selectedIndex?.let { buckets.getOrNull(it) }

    AvionicsCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("trend_chart_card"),
        cornerRadius = 22.dp
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    LegendDot(color = primary, label = stringResource(R.string.trends_legend_count))
                    LegendDot(color = tertiary, label = stringResource(R.string.trends_legend_trend))
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Interactive selection inspection banner
            AnimatedContent(
                targetState = selectedBucket,
                transitionSpec = {
                    (fadeIn(tween(200, easing = FlightMotion.EmphasizedDecelerate)) +
                        slideInVertically(tween(220, easing = FlightMotion.EmphasizedDecelerate)) { it / 4 }) togetherWith
                        (fadeOut(tween(140)) + slideOutVertically(tween(140)) { -it / 4 }) using
                        SizeTransform(clip = false)
                },
                label = "chart_selection_banner"
            ) { inspected ->
                if (inspected != null) {
                    Surface(
                        onClick = { onViewDayClick(inspected) },
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                        border = BorderStroke(1.dp, primary.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("chart_selected_banner")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(
                                    text = inspected.fullDateLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(
                                    text = stringResource(R.string.history_day_count, inspected.count),
                                    style = MonoReadoutStyle.copy(fontWeight = FontWeight.Bold),
                                    color = primary
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = stringResource(R.string.trends_chart_view_day),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }
                } else {
                    Text(
                        text = stringResource(R.string.trends_chart_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = extended.mutedText,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Chart body with Y-axis labels
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(188.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxHeight()
                        .width(24.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                    horizontalAlignment = Alignment.End
                ) {
                    Text(
                        text = yMax.toString(),
                        style = MaterialTheme.typography.labelSmall,
                        color = extended.mutedText
                    )
                    Text(
                        text = yMid.toString(),
                        style = MaterialTheme.typography.labelSmall,
                        color = extended.mutedText
                    )
                    Text(
                        text = "0",
                        style = MaterialTheme.typography.labelSmall,
                        color = extended.mutedText
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                Canvas(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .pointerInput(buckets) {
                            detectTapGestures { offset ->
                                if (buckets.isEmpty() || size.width <= 0) return@detectTapGestures
                                val idx = ((offset.x / size.width.toFloat()) * buckets.size)
                                    .toInt()
                                    .coerceIn(0, buckets.lastIndex)
                                val nextIdx = if (currentSelectedIndex == idx) null else idx
                                if (nextIdx != null) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                currentOnSelectIndex(nextIdx)
                            }
                        }
                        .pointerInput(buckets) {
                            detectHorizontalDragGestures { change, _ ->
                                if (buckets.isEmpty() || size.width <= 0) return@detectHorizontalDragGestures
                                val idx = ((change.position.x / size.width.toFloat()) * buckets.size)
                                    .toInt()
                                    .coerceIn(0, buckets.lastIndex)
                                if (currentSelectedIndex != idx) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    currentOnSelectIndex(idx)
                                }
                            }
                        }
                ) {
                    if (buckets.isEmpty()) return@Canvas
                    val topPad = 8.dp.toPx()
                    val bottomPad = 4.dp.toPx()
                    val plotHeight = (size.height - topPad - bottomPad).coerceAtLeast(1f)
                    val plotBottom = topPad + plotHeight
                    val slotWidth = size.width / buckets.size.toFloat()

                    GRID_FRACTIONS.forEach { frac ->
                        val y = plotBottom - plotHeight * frac
                        drawLine(
                            color = gridColor,
                            start = Offset(0f, y),
                            end = Offset(size.width, y),
                            strokeWidth = 1.dp.toPx(),
                            pathEffect = if (frac == 0f) null else dashEffect
                        )
                    }

                    // Gliding spring-animated vertical selection cursor
                    val cursorAlpha = cursorAlphaState.value
                    if (cursorAlpha > 0.01f) {
                        val cx = slotWidth * (cursorIndexState.value + 0.5f)
                        drawLine(
                            color = primary.copy(alpha = 0.52f * cursorAlpha),
                            start = Offset(cx, topPad),
                            end = Offset(cx, plotBottom),
                            strokeWidth = 1.4.dp.toPx(),
                            pathEffect = dashEffect
                        )
                    }

                    // Staggered wave bars
                    val barWidthFraction = if (mode == TrendPeriodMode.WEEK) 0.44f else 0.62f
                    val barWidth = (slotWidth * barWidthFraction).coerceAtLeast(3.dp.toPx())
                    val corner = CornerRadius(barWidth / 2f, barWidth / 2f)
                    val revealValue = reveal.value
                    val maxDelay = 0.34f
                    val lastIdx = (buckets.size - 1).coerceAtLeast(1).toFloat()
                    val stubTodayH = 3.dp.toPx()
                    val stubNormalH = 2.dp.toPx()
                    val minBarH = 4.dp.toPx()
                    val selPad = 3.dp.toPx()
                    val selCorner = CornerRadius((barWidth + selPad * 2f) / 2f, (barWidth + selPad * 2f) / 2f)

                    buckets.forEachIndexed { idx, bucket ->
                        val cx = slotWidth * (idx + 0.5f)
                        val left = cx - barWidth / 2f
                        val isSelected = idx == selectedIndex
                        val delayFrac = if (buckets.size <= 1) 0f else (idx.toFloat() / lastIdx) * maxDelay
                        val localT = ((revealValue - delayFrac) / (1f - delayFrac).coerceAtLeast(0.01f)).coerceIn(0f, 1f)
                        val barProgress = FlightMotion.EmphasizedDecelerate.transform(localT)
                        if (bucket.count == 0) {
                            val stubH = if (bucket.isToday) stubTodayH else stubNormalH
                            drawRoundRect(
                                color = (if (bucket.isToday) secondary.copy(alpha = 0.5f)
                                else mutedBar.copy(alpha = if (bucket.isFuture) 0.25f else 0.7f)),
                                topLeft = Offset(left, plotBottom - stubH),
                                size = Size(barWidth, stubH),
                                cornerRadius = corner,
                                alpha = barProgress
                            )
                        } else {
                            val ratio = (bucket.count.toFloat() / yMax.toFloat()).coerceIn(0f, 1f) * barProgress
                            val barH = (plotHeight * ratio).coerceAtLeast(minBarH * barProgress)
                            if (barH > 0.5f) {
                                val top = plotBottom - barH
                                if (isSelected) {
                                    drawRoundRect(
                                        color = primary.copy(alpha = 0.22f * cursorAlpha),
                                        topLeft = Offset(left - selPad, top - selPad),
                                        size = Size(barWidth + selPad * 2f, barH + selPad),
                                        cornerRadius = selCorner
                                    )
                                }
                                drawRoundRect(
                                    brush = if (isSelected) selectedBarBrush else normalBarBrush,
                                    topLeft = Offset(left, top),
                                    size = Size(barWidth, barH),
                                    cornerRadius = corner
                                )
                            }
                        }
                    }

                    // Smooth trend curve drawn left-to-right with soft glowing halo
                    val curveProgress = FlightMotion.EmphasizedDecelerate.transform(
                        ((revealValue - 0.12f) / 0.88f).coerceIn(0f, 1f)
                    )
                    points.clear()
                    val isWeek = mode == TrendPeriodMode.WEEK
                    buckets.forEachIndexed { idx, bucket ->
                        if (!bucket.isFuture) {
                            val v = if (isWeek) bucket.count.toFloat() else rollingAverage.getOrElse(idx) { 0f }
                            val ratio = (v / yMax.toFloat()).coerceIn(0f, 1f)
                            points.add(Offset(slotWidth * (idx + 0.5f), plotBottom - plotHeight * ratio))
                        }
                    }

                    if (points.size >= 2 && rawMax > 0 && curveProgress > 0.01f) {
                        linePath.reset()
                        linePath.moveTo(points.first().x, points.first().y)
                        for (i in 0 until points.lastIndex) {
                            val p0 = points[i]
                            val p1 = points[i + 1]
                            val midX = (p0.x + p1.x) / 2f
                            linePath.cubicTo(midX, p0.y, midX, p1.y, p1.x, p1.y)
                        }
                        val clipRight = size.width * curveProgress
                        clipRect(right = clipRight) {
                            if (mode == TrendPeriodMode.MONTH) {
                                fillPath.reset()
                                fillPath.addPath(linePath)
                                fillPath.lineTo(points.last().x, plotBottom)
                                fillPath.lineTo(points.first().x, plotBottom)
                                fillPath.close()
                                drawPath(
                                    path = fillPath,
                                    brush = areaFillBrush,
                                    alpha = curveProgress
                                )
                            }
                            drawPath(
                                path = linePath,
                                color = tertiary.copy(alpha = 0.22f),
                                style = trendGlowStroke
                            )
                            drawPath(
                                path = linePath,
                                color = tertiary,
                                style = trendLineStroke
                            )
                            if (mode == TrendPeriodMode.WEEK) {
                                points.forEachIndexed { idx, pt ->
                                    val isSelected = idx == selectedIndex
                                    if (isSelected) {
                                        drawCircle(
                                            color = primary.copy(alpha = 0.28f),
                                            radius = 7.5.dp.toPx(),
                                            center = pt
                                        )
                                    }
                                    drawCircle(
                                        color = if (isSelected) primaryBright else tertiary,
                                        radius = if (isSelected) 4.5.dp.toPx() else 3.dp.toPx(),
                                        center = pt
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // X-axis labels
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 32.dp)
            ) {
                if (mode == TrendPeriodMode.WEEK) {
                    buckets.forEachIndexed { idx, bucket ->
                        val isHighlighted = idx == selectedIndex || bucket.isToday
                        val dayLabel = remember(bucket.dayStartMillis, activeLanguage) {
                            DateTimeUtils.weekdayTinyLabel(DateTimeUtils.dayOfWeekMon1Sun7(bucket.dayStartMillis))
                        }
                        Text(
                            text = dayLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (isHighlighted) FontWeight.Bold else FontWeight.Normal,
                            color = if (isHighlighted) primary else extended.mutedText,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f)
                        )
                    }
                } else {
                    val lastDay = buckets.size
                    val ticks = remember(lastDay) { listOf(1, 5, 10, 15, 20, 25, lastDay).distinct() }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        ticks.forEach { day ->
                            Text(
                                text = stringResource(R.string.trends_day_label_fmt, day),
                                style = MaterialTheme.typography.labelSmall,
                                color = extended.mutedText
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun MonthHeatmapCard(
    cells: List<HeatmapCell?>,
    selectedDayKey: String?,
    onCellClick: (HeatmapCell) -> Unit,
    modifier: Modifier = Modifier
) {
    val extended = LocalFlightLogColors.current
    val activeLanguage by AppLocaleHelper.languageFlow.collectAsStateWithLifecycle()
    val primary = MaterialTheme.colorScheme.primary
    val tertiary = MaterialTheme.colorScheme.tertiary

    AvionicsCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("month_heatmap_card"),
        cornerRadius = 22.dp
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.trends_heatmap_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = stringResource(R.string.trends_heatmap_less),
                        style = MaterialTheme.typography.labelSmall,
                        color = extended.mutedText
                    )
                    extended.heatmapLevels.forEach { color ->
                        Box(
                            modifier = Modifier
                                .size(11.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(color)
                        )
                    }
                    Text(
                        text = stringResource(R.string.trends_heatmap_more),
                        style = MaterialTheme.typography.labelSmall,
                        color = extended.mutedText
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(modifier = Modifier.fillMaxWidth()) {
                for (d in 1..7) {
                    val dayLabel = remember(d, activeLanguage) { DateTimeUtils.weekdayTinyLabel(d) }
                    Text(
                        text = dayLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = extended.mutedText,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))

            val rows = remember(cells) { cells.chunked(7) }
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                rows.forEach { week ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        for (i in 0 until 7) {
                            val cell = week.getOrNull(i)
                            if (cell == null) {
                                Spacer(modifier = Modifier.weight(1f).aspectRatio(1f))
                            } else {
                                val targetBg = if (cell.isFuture) {
                                    extended.heatmapLevels[0].copy(alpha = 0.35f)
                                } else {
                                    extended.heatmapLevels[cell.intensityLevel.coerceIn(0, 4)]
                                }
                                val bg by animateColorAsState(
                                    targetValue = targetBg,
                                    animationSpec = tween(240, easing = FlightMotion.StandardEasing),
                                    label = "hm_bg_${cell.dayOfMonth}"
                                )
                                val isSelected = cell.dayKey == selectedDayKey
                                val cellScaleState = animateFloatAsState(
                                    targetValue = if (isSelected) 1.08f else 1f,
                                    animationSpec = FlightMotion.bouncySpring(),
                                    label = "hm_scale_${cell.dayOfMonth}"
                                )
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .zIndex(if (isSelected) 1f else 0f)
                                        .minimumInteractiveComponentSize()
                                        .aspectRatio(1f)
                                        .graphicsLayer {
                                            val s = cellScaleState.value
                                            scaleX = s
                                            scaleY = s
                                        }
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(bg)
                                        .clickable(enabled = !cell.isFuture) { onCellClick(cell) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (isSelected || cell.isToday) {
                                        Surface(
                                            modifier = Modifier.fillMaxSize(),
                                            shape = RoundedCornerShape(8.dp),
                                            color = Color.Transparent,
                                            border = BorderStroke(
                                                if (isSelected) 2.dp else 1.2.dp,
                                                if (isSelected) tertiary else primary
                                            )
                                        ) {}
                                    }
                                    Text(
                                        text = cell.dayOfMonth.toString(),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (cell.count > 0) FontWeight.Bold else FontWeight.Normal,
                                        color = when {
                                            cell.isFuture -> extended.mutedText.copy(alpha = 0.35f)
                                            cell.intensityLevel >= 3 && extended.isDark -> {
                                                if (extended.isFemale) Color(0xFF1E1042) else Color(0xFF031926)
                                            }
                                            cell.intensityLevel >= 4 && !extended.isDark -> Color.White
                                            else -> MaterialTheme.colorScheme.onSurface
                                        }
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DistributionBreakdownCard(
    title: String,
    slots: List<DistributionSlot>,
    accentColor: Color,
    showPercentage: Boolean,
    modifier: Modifier = Modifier,
    highlightChips: List<Pair<String, Color>> = emptyList()
) {
    val extended = LocalFlightLogColors.current
    AvionicsCard(modifier = modifier.fillMaxWidth(), cornerRadius = 22.dp) {
        Column(modifier = Modifier.padding(18.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )

            if (highlightChips.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    highlightChips.forEach { (text, tint) ->
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = tint.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, tint.copy(alpha = 0.35f))
                        ) {
                            Text(
                                text = text,
                                style = MaterialTheme.typography.labelSmall,
                                color = tint,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                slots.forEachIndexed { index, slot ->
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f).padding(end = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                slot.moodTag?.let { mood ->
                                    Icon(
                                        imageVector = mood.icon,
                                        contentDescription = null,
                                        modifier = Modifier.size(15.dp),
                                        tint = accentColor
                                    )
                                }
                                Text(
                                    text = slot.label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            val valueLabel = if (showPercentage) {
                                val pct = (slot.fraction * 100f).roundToInt()
                                stringResource(R.string.trends_tod_count_pct_fmt, slot.count, pct)
                            } else {
                                stringResource(R.string.trends_tod_count_fmt, slot.count)
                            }
                            Text(
                                text = valueLabel,
                                style = MonoReadoutStyle.copy(fontSize = MaterialTheme.typography.labelSmall.fontSize),
                                color = if (slot.count > 0) MaterialTheme.colorScheme.onSurfaceVariant
                                else extended.mutedText,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                        AvionicsProgressBar(
                            progress = slot.fraction,
                            accentColor = accentColor,
                            height = 8.dp,
                            animateFromZero = true,
                            delayMs = index * 55
                        )
                    }
                }
            }
        }
    }
}
