package com.example.domain

import androidx.compose.runtime.Immutable
import com.example.model.FlightEntry
import com.example.model.MoodTag
import com.example.model.TrendPeriodMode
import com.example.util.AppDispatchers

@Immutable
data class DashboardSummary(
    val todayCount: Int = 0,
    val weekCount: Int = 0,
    val monthCount: Int = 0,
    val totalCount: Int = 0,
    val lastOccurredAtMillis: Long? = null,
    val lastEndedAtMillis: Long? = lastOccurredAtMillis,
    val currentCalmDays: Int = 0,
    val longestCalmDays: Int = 0,
    val avgIntervalMillis: Long? = null
)

@Immutable
data class ChartBucket(
    val dayKey: String,
    val dayStartMillis: Long,
    val shortLabel: String,
    val fullDateLabel: String,
    val count: Int,
    val isToday: Boolean,
    val isFuture: Boolean
)

@Immutable
data class HeatmapCell(
    val dayKey: String,
    val dayStartMillis: Long,
    val dayOfMonth: Int,
    val count: Int,
    val intensityLevel: Int, // 0..4
    val isToday: Boolean,
    val isFuture: Boolean
)

@Immutable
data class DistributionSlot(
    val key: String,
    val label: String,
    val count: Int,
    val fraction: Float,
    val moodTag: MoodTag? = null
)

@Immutable
data class TrendReport(
    val mode: TrendPeriodMode,
    val periodOffset: Int,
    val periodTitle: String,
    val dateRangeLabel: String,
    val canGoNext: Boolean,
    val totalCount: Int,
    val previousTotalCount: Int,
    val deltaCount: Int,
    val dailyAverage: Float,
    val avgIntervalMillis: Long?,
    val shortestIntervalMillis: Long?,
    val longestIntervalMillis: Long?,
    val buckets: List<ChartBucket>,
    val rollingAverage: List<Float>,
    val heatmapCells: List<HeatmapCell?>, // leading nulls align to Monday
    val timeOfDaySlots: List<DistributionSlot>,
    val weekdaySlots: List<DistributionSlot>,
    val moodSlots: List<DistributionSlot>,
    val busiestWeekdayLabel: String?,
    val quietestWeekdayLabel: String?,
    val busiestTimeOfDayLabel: String? = null,
    val quietestTimeOfDayLabel: String? = null
)

@Immutable
data class DayGroup(
    val dayKey: String,
    val dayStartMillis: Long,
    val entries: List<FlightEntry>
)

private class DashboardSlicePartial(
    val todayCount: Int,
    val weekCount: Int,
    val monthCount: Int,
    val maxEndedAtMillis: Long,
    val intervalSum: Long,
    val maxGapDays: Int
)

private class TrendSlicePartial(
    val countsByDay: HashMap<String, Int>,
    val inPeriod: ArrayList<FlightEntry>,
    val todCounts: IntArray,
    val wdCounts: IntArray,
    val moodCounts: HashMap<MoodTag, Int>,
    val moodTotal: Int,
    val previousCount: Int
)

object FlightStatsCalculator {

    private const val PARALLEL_DASHBOARD_THRESHOLD = 96
    private const val PARALLEL_TREND_THRESHOLD = 96

    internal fun ensureSortedDesc(entries: List<FlightEntry>): List<FlightEntry> {
        for (i in 0 until entries.lastIndex) {
            if (entries[i].occurredAtMillis < entries[i + 1].occurredAtMillis) {
                return entries.sortedByDescending { it.occurredAtMillis }
            }
        }
        return entries
    }

    fun groupEntriesByDay(entriesDesc: List<FlightEntry>): List<DayGroup> {
        if (entriesDesc.isEmpty()) return emptyList()
        val buckets = LinkedHashMap<String, ArrayList<FlightEntry>>()
        val dayStarts = HashMap<String, Long>()
        for (i in entriesDesc.indices) {
            val entry = entriesDesc[i]
            val t = entry.occurredAtMillis
            DateTimeUtils.withDayKeyAndStart(t) { key, dayStart ->
                val list = buckets[key]
                if (list == null) {
                    buckets[key] = ArrayList<FlightEntry>(4).apply { add(entry) }
                    dayStarts[key] = dayStart
                } else {
                    list.add(entry)
                }
            }
        }
        val groups = ArrayList<DayGroup>(buckets.size)
        var alreadyDesc = true
        var prevDayStart = Long.MAX_VALUE
        for ((key, list) in buckets) {
            val dayStart = dayStarts[key] ?: DateTimeUtils.startOfDay(list[0].occurredAtMillis)
            if (dayStart > prevDayStart) alreadyDesc = false
            prevDayStart = dayStart
            groups.add(DayGroup(dayKey = key, dayStartMillis = dayStart, entries = list))
        }
        if (!alreadyDesc) {
            groups.sortByDescending { it.dayStartMillis }
        }
        return groups
    }

    const val RECENT_WINDOW_MILLIS: Long = 24L * 60L * 60L * 1000L

    fun recentEntries(
        entriesDesc: List<FlightEntry>,
        limit: Int,
        nowMillis: Long = System.currentTimeMillis(),
        excludeIds: Set<String> = emptySet()
    ): List<FlightEntry> {
        if (entriesDesc.isEmpty() || limit <= 0) return emptyList()
        val sortedDesc = ensureSortedDesc(entriesDesc)
        val cutoffMillis = nowMillis - RECENT_WINDOW_MILLIS
        val out = ArrayList<FlightEntry>(minOf(limit, sortedDesc.size))
        for (i in sortedDesc.indices) {
            val entry = sortedDesc[i]
            if (entry.occurredAtMillis < cutoffMillis) break
            if (!entry.hiddenFromRecent && entry.id !in excludeIds) {
                out.add(entry)
                if (out.size >= limit) break
            }
        }
        return out
    }

    fun hiddenRecentEntries(
        entriesDesc: List<FlightEntry>,
        nowMillis: Long = System.currentTimeMillis(),
        excludeIds: Set<String> = emptySet()
    ): List<FlightEntry> {
        if (entriesDesc.isEmpty()) return emptyList()
        val sortedDesc = ensureSortedDesc(entriesDesc)
        val cutoffMillis = nowMillis - RECENT_WINDOW_MILLIS
        val out = ArrayList<FlightEntry>()
        for (i in sortedDesc.indices) {
            val entry = sortedDesc[i]
            if (entry.occurredAtMillis < cutoffMillis) break
            if (entry.hiddenFromRecent && entry.id !in excludeIds) {
                out.add(entry)
            }
        }
        return out
    }

    fun hiddenRecentCount(
        entries: List<FlightEntry>,
        nowMillis: Long = System.currentTimeMillis(),
        extraHiddenIds: Set<String> = emptySet()
    ): Int {
        if (entries.isEmpty()) return 0
        val cutoffMillis = nowMillis - RECENT_WINDOW_MILLIS
        var count = 0
        for (i in entries.indices) {
            val entry = entries[i]
            if (entry.occurredAtMillis >= cutoffMillis && (entry.hiddenFromRecent || entry.id in extraHiddenIds)) {
                count++
            }
        }
        return count
    }

    fun computeDashboard(entriesDesc: List<FlightEntry>, nowMillis: Long): DashboardSummary {
        if (entriesDesc.isEmpty()) return DashboardSummary()

        val sortedDesc = ensureSortedDesc(entriesDesc)
        val todayStart = DateTimeUtils.startOfDay(nowMillis)
        val weekStart = DateTimeUtils.startOfWeekMonday(nowMillis, 0)
        val monthStart = DateTimeUtils.startOfMonth(nowMillis, 0)

        var todayCount = 0
        var weekCount = 0
        var monthCount = 0
        var lastEndMillis = Long.MIN_VALUE
        for (i in sortedDesc.indices) {
            val entry = sortedDesc[i]
            val t = entry.occurredAtMillis
            if (t >= todayStart) todayCount++
            if (t >= weekStart) weekCount++
            if (t >= monthStart) monthCount++
            val end = entry.endedAtMillis
            if (end > lastEndMillis) lastEndMillis = end
        }

        val lastMillis = sortedDesc[0].occurredAtMillis
        val currentCalmDays = daysBetweenDayStarts(DateTimeUtils.startOfDay(lastEndMillis), todayStart).coerceAtLeast(0)

        var longestCalm = currentCalmDays
        var intervalSum = 0L
        val intervalCount = (sortedDesc.size - 1).coerceAtLeast(0)
        if (intervalCount > 0) {
            var newerDayStart = DateTimeUtils.startOfDay(sortedDesc[0].occurredAtMillis)
            for (i in 0 until sortedDesc.lastIndex) {
                val newerStart = sortedDesc[i].occurredAtMillis
                val older = sortedDesc[i + 1]
                val olderEnd = older.endedAtMillis
                intervalSum += (newerStart - olderEnd).coerceAtLeast(0L)
                val olderEndDayStart = DateTimeUtils.startOfDay(olderEnd)
                val gapDays = daysBetweenDayStarts(olderEndDayStart, newerDayStart).coerceAtLeast(0)
                if (gapDays > longestCalm) longestCalm = gapDays
                newerDayStart = if (olderEnd == older.occurredAtMillis) {
                    olderEndDayStart
                } else {
                    DateTimeUtils.startOfDay(older.occurredAtMillis)
                }
            }
        }

        val avgInterval = if (intervalCount > 0) intervalSum / intervalCount else null

        return DashboardSummary(
            todayCount = todayCount,
            weekCount = weekCount,
            monthCount = monthCount,
            totalCount = sortedDesc.size,
            lastOccurredAtMillis = lastMillis,
            lastEndedAtMillis = lastEndMillis,
            currentCalmDays = currentCalmDays,
            longestCalmDays = longestCalm,
            avgIntervalMillis = avgInterval
        )
    }

    suspend fun computeDashboardParallel(entriesDesc: List<FlightEntry>, nowMillis: Long): DashboardSummary {
        if (entriesDesc.isEmpty()) return DashboardSummary()
        val sortedDesc = ensureSortedDesc(entriesDesc)
        if (sortedDesc.size < PARALLEL_DASHBOARD_THRESHOLD) {
            return computeDashboard(sortedDesc, nowMillis)
        }
        val todayStart = DateTimeUtils.startOfDay(nowMillis)
        val weekStart = DateTimeUtils.startOfWeekMonday(nowMillis, 0)
        val monthStart = DateTimeUtils.startOfMonth(nowMillis, 0)
        val lastIndex = sortedDesc.lastIndex

        return AppDispatchers.parallelAggregateChunked(
            items = sortedDesc,
            parallelThreshold = PARALLEL_DASHBOARD_THRESHOLD,
            mapSlice = { list, start, end ->
                var todayCount = 0
                var weekCount = 0
                var monthCount = 0
                var maxEnd = Long.MIN_VALUE
                var intervalSum = 0L
                var maxGap = 0
                var newerDayStart = DateTimeUtils.startOfDay(list[start].occurredAtMillis)
                for (i in start until end) {
                    val current = list[i]
                    val t = current.occurredAtMillis
                    if (t >= todayStart) todayCount++
                    if (t >= weekStart) weekCount++
                    if (t >= monthStart) monthCount++
                    val ended = current.endedAtMillis
                    if (ended > maxEnd) maxEnd = ended
                    if (i < lastIndex) {
                        val older = list[i + 1]
                        val olderEnd = older.endedAtMillis
                        intervalSum += (t - olderEnd).coerceAtLeast(0L)
                        val olderEndDayStart = DateTimeUtils.startOfDay(olderEnd)
                        val gap = daysBetweenDayStarts(olderEndDayStart, newerDayStart).coerceAtLeast(0)
                        if (gap > maxGap) maxGap = gap
                        newerDayStart = if (olderEnd == older.occurredAtMillis) {
                            olderEndDayStart
                        } else {
                            DateTimeUtils.startOfDay(older.occurredAtMillis)
                        }
                    }
                }
                DashboardSlicePartial(
                    todayCount = todayCount,
                    weekCount = weekCount,
                    monthCount = monthCount,
                    maxEndedAtMillis = maxEnd,
                    intervalSum = intervalSum,
                    maxGapDays = maxGap
                )
            },
            combine = { partials ->
                var todayCount = 0
                var weekCount = 0
                var monthCount = 0
                var lastEndMillis = Long.MIN_VALUE
                var intervalSum = 0L
                var longestGap = 0
                for (i in partials.indices) {
                    val p = partials[i]
                    todayCount += p.todayCount
                    weekCount += p.weekCount
                    monthCount += p.monthCount
                    if (p.maxEndedAtMillis > lastEndMillis) lastEndMillis = p.maxEndedAtMillis
                    intervalSum += p.intervalSum
                    if (p.maxGapDays > longestGap) longestGap = p.maxGapDays
                }
                val lastMillis = sortedDesc[0].occurredAtMillis
                val currentCalmDays = daysBetweenDayStarts(
                    DateTimeUtils.startOfDay(lastEndMillis),
                    todayStart
                ).coerceAtLeast(0)
                val intervalCount = (sortedDesc.size - 1).coerceAtLeast(0)
                DashboardSummary(
                    todayCount = todayCount,
                    weekCount = weekCount,
                    monthCount = monthCount,
                    totalCount = sortedDesc.size,
                    lastOccurredAtMillis = lastMillis,
                    lastEndedAtMillis = lastEndMillis,
                    currentCalmDays = currentCalmDays,
                    longestCalmDays = maxOf(currentCalmDays, longestGap),
                    avgIntervalMillis = if (intervalCount > 0) intervalSum / intervalCount else null
                )
            }
        )
    }

    private fun daysBetweenDayStarts(startDayMillis: Long, endDayMillis: Long): Int {
        val diff = endDayMillis - startDayMillis
        val sign = if (diff >= 0L) 1 else -1
        val absDiff = if (diff >= 0L) diff else -diff
        return sign * ((absDiff + 12 * 3_600_000L) / 86_400_000L).toInt()
    }

    fun buildIntervalMap(entriesDesc: List<FlightEntry>): Map<String, Long?> {
        if (entriesDesc.isEmpty()) return emptyMap()
        val sorted = ensureSortedDesc(entriesDesc)
        val map = HashMap<String, Long?>(sorted.size * 2)
        for (i in 0 until sorted.lastIndex) {
            val current = sorted[i]
            val previous = sorted[i + 1]
            map[current.id] = (current.occurredAtMillis - previous.endedAtMillis).coerceAtLeast(0L)
        }
        map[sorted[sorted.lastIndex].id] = null
        return map
    }

    fun computeTrendReport(
        entriesDesc: List<FlightEntry>,
        mode: TrendPeriodMode,
        periodOffset: Int,
        nowMillis: Long,
        todLabels: List<String>,
        moodLabelProvider: (MoodTag) -> String
    ): TrendReport {
        val safeOffset = periodOffset.coerceAtMost(0)
        val todayStart = DateTimeUtils.startOfDay(nowMillis)
        val todayKey = DateTimeUtils.dayKey(nowMillis)

        val bounds = resolveTrendPeriodBounds(mode, safeOffset, nowMillis, todayStart)
        val countsByDay = HashMap<String, Int>()
        val inPeriod = ArrayList<FlightEntry>()
        val todCounts = IntArray(5)
        val wdCounts = IntArray(7)
        val moodCounts = HashMap<MoodTag, Int>()
        var moodTotal = 0
        var previousCount = 0

        for (i in entriesDesc.indices) {
            val entry = entriesDesc[i]
            val t = entry.occurredAtMillis
            if (t >= bounds.periodStart && t < bounds.periodEndExclusive) {
                inPeriod.add(entry)
                DateTimeUtils.withCalendarFields(t) { key, hour, mon1Sun7 ->
                    countsByDay[key] = (countsByDay[key] ?: 0) + 1
                    val todIdx = when {
                        hour >= 23 || hour < 4 -> 0 // 午夜 23–4
                        hour < 6 -> 1               // 凌晨 4–6
                        hour < 12 -> 2              // 上午 6–12
                        hour < 18 -> 3              // 下午 12–18
                        else -> 4                   // 夜晚 18–23
                    }
                    todCounts[todIdx]++
                    wdCounts[(mon1Sun7 - 1).coerceIn(0, 6)]++
                }
                val tag = entry.moodTag
                if (tag != null) {
                    moodCounts[tag] = (moodCounts[tag] ?: 0) + 1
                    moodTotal++
                }
            } else if (t >= bounds.prevStart && t < bounds.prevEndExclusive) {
                previousCount++
            }
        }

        return assembleTrendReport(
            mode = mode,
            safeOffset = safeOffset,
            todayStart = todayStart,
            todayKey = todayKey,
            bounds = bounds,
            countsByDay = countsByDay,
            inPeriod = inPeriod,
            todCounts = todCounts,
            wdCounts = wdCounts,
            moodCounts = moodCounts,
            moodTotal = moodTotal,
            previousCount = previousCount,
            todLabels = todLabels,
            moodLabelProvider = moodLabelProvider
        )
    }

    suspend fun computeTrendReportParallel(
        entriesDesc: List<FlightEntry>,
        mode: TrendPeriodMode,
        periodOffset: Int,
        nowMillis: Long,
        todLabels: List<String>,
        moodLabelProvider: (MoodTag) -> String
    ): TrendReport {
        if (entriesDesc.size < PARALLEL_TREND_THRESHOLD) {
            return computeTrendReport(entriesDesc, mode, periodOffset, nowMillis, todLabels, moodLabelProvider)
        }
        val safeOffset = periodOffset.coerceAtMost(0)
        val todayStart = DateTimeUtils.startOfDay(nowMillis)
        val todayKey = DateTimeUtils.dayKey(nowMillis)
        val bounds = resolveTrendPeriodBounds(mode, safeOffset, nowMillis, todayStart)

        return AppDispatchers.parallelAggregateChunked(
            items = entriesDesc,
            parallelThreshold = PARALLEL_TREND_THRESHOLD,
            mapSlice = { list, start, end ->
                val countsByDay = HashMap<String, Int>()
                val inPeriod = ArrayList<FlightEntry>()
                val todCounts = IntArray(5)
                val wdCounts = IntArray(7)
                val moodCounts = HashMap<MoodTag, Int>()
                var moodTotal = 0
                var previousCount = 0
                for (i in start until end) {
                    val entry = list[i]
                    val t = entry.occurredAtMillis
                    if (t >= bounds.periodStart && t < bounds.periodEndExclusive) {
                        inPeriod.add(entry)
                        DateTimeUtils.withCalendarFields(t) { key, hour, mon1Sun7 ->
                            countsByDay[key] = (countsByDay[key] ?: 0) + 1
                            val todIdx = when {
                                hour >= 23 || hour < 4 -> 0
                                hour < 6 -> 1
                                hour < 12 -> 2
                                hour < 18 -> 3
                                else -> 4
                            }
                            todCounts[todIdx]++
                            wdCounts[(mon1Sun7 - 1).coerceIn(0, 6)]++
                        }
                        val tag = entry.moodTag
                        if (tag != null) {
                            moodCounts[tag] = (moodCounts[tag] ?: 0) + 1
                            moodTotal++
                        }
                    } else if (t >= bounds.prevStart && t < bounds.prevEndExclusive) {
                        previousCount++
                    }
                }
                TrendSlicePartial(
                    countsByDay = countsByDay,
                    inPeriod = inPeriod,
                    todCounts = todCounts,
                    wdCounts = wdCounts,
                    moodCounts = moodCounts,
                    moodTotal = moodTotal,
                    previousCount = previousCount
                )
            },
            combine = { partials ->
                val countsByDay = HashMap<String, Int>()
                val totalInPeriodSize = partials.sumOf { it.inPeriod.size }
                val inPeriod = ArrayList<FlightEntry>(totalInPeriodSize)
                val todCounts = IntArray(5)
                val wdCounts = IntArray(7)
                val moodCounts = HashMap<MoodTag, Int>()
                var moodTotal = 0
                var previousCount = 0

                for (pIdx in partials.indices) {
                    val p = partials[pIdx]
                    inPeriod.addAll(p.inPeriod)
                    for ((k, v) in p.countsByDay) {
                        countsByDay[k] = (countsByDay[k] ?: 0) + v
                    }
                    for (i in 0 until 5) todCounts[i] += p.todCounts[i]
                    for (i in 0 until 7) wdCounts[i] += p.wdCounts[i]
                    for ((tag, count) in p.moodCounts) {
                        moodCounts[tag] = (moodCounts[tag] ?: 0) + count
                    }
                    moodTotal += p.moodTotal
                    previousCount += p.previousCount
                }

                assembleTrendReport(
                    mode = mode,
                    safeOffset = safeOffset,
                    todayStart = todayStart,
                    todayKey = todayKey,
                    bounds = bounds,
                    countsByDay = countsByDay,
                    inPeriod = inPeriod,
                    todCounts = todCounts,
                    wdCounts = wdCounts,
                    moodCounts = moodCounts,
                    moodTotal = moodTotal,
                    previousCount = previousCount,
                    todLabels = todLabels,
                    moodLabelProvider = moodLabelProvider
                )
            }
        )
    }

    private class TrendPeriodBounds(
        val periodStart: Long,
        val periodEndExclusive: Long,
        val prevStart: Long,
        val prevEndExclusive: Long,
        val totalDaysInPeriod: Int,
        val elapsedDaysInPeriod: Int,
        val periodTitle: String,
        val dateRangeLabel: String
    )

    private fun resolveTrendPeriodBounds(
        mode: TrendPeriodMode,
        safeOffset: Int,
        nowMillis: Long,
        todayStart: Long
    ): TrendPeriodBounds {
        if (mode == TrendPeriodMode.WEEK) {
            val periodStart = DateTimeUtils.startOfWeekMonday(nowMillis, safeOffset)
            val totalDaysInPeriod = 7
            val periodEndExclusive = DateTimeUtils.addDays(periodStart, 7)
            val prevStart = DateTimeUtils.startOfWeekMonday(nowMillis, safeOffset - 1)
            val periodEndInclusive = DateTimeUtils.addDays(periodStart, 6)
            val periodTitle = when (safeOffset) {
                0 -> if (DateTimeUtils.isEnglish) "This Week" else "本周"
                -1 -> if (DateTimeUtils.isEnglish) "Last Week" else "上周"
                else -> if (DateTimeUtils.isEnglish) "Week of ${DateTimeUtils.formatMonthDay(periodStart)}"
                else "${DateTimeUtils.formatMonthDay(periodStart)} 所在周"
            }
            val dateRangeLabel = "${DateTimeUtils.formatDateShort(periodStart)} – ${DateTimeUtils.formatDateShort(periodEndInclusive)}"
            val elapsedDaysInPeriod = if (safeOffset == 0) {
                (DateTimeUtils.daysBetween(periodStart, todayStart) + 1).coerceIn(1, 7)
            } else {
                7
            }
            return TrendPeriodBounds(
                periodStart = periodStart,
                periodEndExclusive = periodEndExclusive,
                prevStart = prevStart,
                prevEndExclusive = periodStart,
                totalDaysInPeriod = totalDaysInPeriod,
                elapsedDaysInPeriod = elapsedDaysInPeriod,
                periodTitle = periodTitle,
                dateRangeLabel = dateRangeLabel
            )
        } else {
            val periodStart = DateTimeUtils.startOfMonth(nowMillis, safeOffset)
            val totalDaysInPeriod = DateTimeUtils.daysInMonth(periodStart)
            val periodEndExclusive = DateTimeUtils.addDays(periodStart, totalDaysInPeriod)
            val prevStart = DateTimeUtils.startOfMonth(nowMillis, safeOffset - 1)
            val periodTitle = DateTimeUtils.formatYearMonth(periodStart)
            val dateRangeLabel = if (DateTimeUtils.isEnglish) "Day 1 – $totalDaysInPeriod"
            else "1日 – ${totalDaysInPeriod}日"
            val elapsedDaysInPeriod = if (safeOffset == 0) {
                DateTimeUtils.dayOfMonth(nowMillis).coerceIn(1, totalDaysInPeriod)
            } else {
                totalDaysInPeriod
            }
            return TrendPeriodBounds(
                periodStart = periodStart,
                periodEndExclusive = periodEndExclusive,
                prevStart = prevStart,
                prevEndExclusive = periodStart,
                totalDaysInPeriod = totalDaysInPeriod,
                elapsedDaysInPeriod = elapsedDaysInPeriod,
                periodTitle = periodTitle,
                dateRangeLabel = dateRangeLabel
            )
        }
    }

    private fun assembleTrendReport(
        mode: TrendPeriodMode,
        safeOffset: Int,
        todayStart: Long,
        todayKey: String,
        bounds: TrendPeriodBounds,
        countsByDay: HashMap<String, Int>,
        inPeriod: ArrayList<FlightEntry>,
        todCounts: IntArray,
        wdCounts: IntArray,
        moodCounts: HashMap<MoodTag, Int>,
        moodTotal: Int,
        previousCount: Int,
        todLabels: List<String>,
        moodLabelProvider: (MoodTag) -> String
    ): TrendReport {
        val buckets = (0 until bounds.totalDaysInPeriod).map { idx ->
            val dayStart = DateTimeUtils.addDays(bounds.periodStart, idx)
            val key = DateTimeUtils.dayKey(dayStart)
            val shortLabel = if (mode == TrendPeriodMode.WEEK) {
                DateTimeUtils.weekdayShortLabel(DateTimeUtils.dayOfWeekMon1Sun7(dayStart))
            } else {
                DateTimeUtils.dayOfMonth(dayStart).toString()
            }
            ChartBucket(
                dayKey = key,
                dayStartMillis = dayStart,
                shortLabel = shortLabel,
                fullDateLabel = DateTimeUtils.formatFullDateWithWeekday(dayStart),
                count = countsByDay[key] ?: 0,
                isToday = key == todayKey,
                isFuture = dayStart > todayStart
            )
        }

        val window = if (mode == TrendPeriodMode.WEEK) 3 else 5
        val rollingAverage = ArrayList<Float>(buckets.size)
        var runningSum = 0
        var runningDenom = 0
        for (i in buckets.indices) {
            val entering = buckets[i]
            if (!entering.isFuture) {
                runningSum += entering.count
                runningDenom++
            }
            if (i >= window) {
                val leaving = buckets[i - window]
                if (!leaving.isFuture) {
                    runningSum -= leaving.count
                    runningDenom--
                }
            }
            rollingAverage.add(if (runningDenom <= 0) 0f else runningSum.toFloat() / runningDenom.toFloat())
        }

        val maxDayCount = (countsByDay.values.maxOrNull() ?: 0).coerceAtLeast(1)
        val heatmapCells: List<HeatmapCell?> = if (mode == TrendPeriodMode.MONTH) {
            val leadingNulls = (DateTimeUtils.dayOfWeekMon1Sun7(bounds.periodStart) - 1).coerceIn(0, 6)
            val list = ArrayList<HeatmapCell?>(leadingNulls + buckets.size)
            repeat(leadingNulls) { list.add(null) }
            buckets.forEachIndexed { idx, bucket ->
                list.add(
                    HeatmapCell(
                        dayKey = bucket.dayKey,
                        dayStartMillis = bucket.dayStartMillis,
                        dayOfMonth = idx + 1,
                        count = bucket.count,
                        intensityLevel = intensityForCount(bucket.count, maxDayCount),
                        isToday = bucket.isToday,
                        isFuture = bucket.isFuture
                    )
                )
            }
            list
        } else {
            emptyList()
        }

        // Intervals inside the selected period
        val sortedInPeriod = ensureSortedDesc(inPeriod)
        var intervalSum = 0L
        val intervalCount = (sortedInPeriod.size - 1).coerceAtLeast(0)
        var shortestInterval: Long? = null
        var longestInterval: Long? = null
        for (i in 0 until sortedInPeriod.lastIndex) {
            val diff = (sortedInPeriod[i].occurredAtMillis - sortedInPeriod[i + 1].endedAtMillis).coerceAtLeast(0L)
            intervalSum += diff
            if (shortestInterval == null || diff < shortestInterval) shortestInterval = diff
            if (longestInterval == null || diff > longestInterval) longestInterval = diff
        }
        val avgInterval = if (intervalCount > 0) intervalSum / intervalCount else null

        val total = inPeriod.size
        val denomTotal = total.coerceAtLeast(1).toFloat()

        // Time of day (5 slots: 23–4, 4–6, 6–12, 12–18, 18–23)
        val todSlots = (0..4).map { i ->
            DistributionSlot(
                key = "tod_$i",
                label = todLabels.getOrElse(i) { "" },
                count = todCounts[i],
                fraction = if (total == 0) 0f else todCounts[i] / denomTotal
            )
        }
        val busiestTod = if (total > 0) todSlots.maxByOrNull { it.count }?.label else null
        val quietestTod = if (total > 0) todSlots.minByOrNull { it.count }?.label else null

        // Weekday
        val maxWd = (wdCounts.maxOrNull() ?: 0).coerceAtLeast(1).toFloat()
        val wdSlots = (0..6).map { i ->
            DistributionSlot(
                key = "wd_$i",
                label = DateTimeUtils.weekdayShortLabel(i + 1),
                count = wdCounts[i],
                fraction = if (total == 0) 0f else wdCounts[i] / maxWd
            )
        }
        val busiestWd = if (total > 0) wdSlots.maxByOrNull { it.count }?.label else null
        val quietestWd = if (total > 0) wdSlots.minByOrNull { it.count }?.label else null

        // Mood
        val moodDenom = moodTotal.coerceAtLeast(1).toFloat()
        val moodSlots = moodCounts.entries
            .sortedByDescending { it.value }
            .map { (tag, count) ->
                DistributionSlot(
                    key = tag.name,
                    label = moodLabelProvider(tag),
                    count = count,
                    fraction = count / moodDenom,
                    moodTag = tag
                )
            }

        return TrendReport(
            mode = mode,
            periodOffset = safeOffset,
            periodTitle = bounds.periodTitle,
            dateRangeLabel = bounds.dateRangeLabel,
            canGoNext = safeOffset < 0,
            totalCount = total,
            previousTotalCount = previousCount,
            deltaCount = total - previousCount,
            dailyAverage = total.toFloat() / bounds.elapsedDaysInPeriod.coerceAtLeast(1).toFloat(),
            avgIntervalMillis = avgInterval,
            shortestIntervalMillis = shortestInterval,
            longestIntervalMillis = longestInterval,
            buckets = buckets,
            rollingAverage = rollingAverage,
            heatmapCells = heatmapCells,
            timeOfDaySlots = todSlots,
            weekdaySlots = wdSlots,
            moodSlots = moodSlots,
            busiestWeekdayLabel = busiestWd,
            quietestWeekdayLabel = quietestWd,
            busiestTimeOfDayLabel = busiestTod,
            quietestTimeOfDayLabel = quietestTod
        )
    }

    fun intensityForCount(count: Int, maxCount: Int): Int {
        if (count <= 0) return 0
        if (maxCount <= 1) return 3
        val ratio = count.toFloat() / maxCount.toFloat()
        return when {
            ratio <= 0.25f -> 1
            ratio <= 0.55f -> 2
            ratio <= 0.80f -> 3
            else -> 4
        }
    }

    fun buildMonthCalendarCounts(entriesDesc: List<FlightEntry>, monthStartMillis: Long, nowMillis: Long): List<HeatmapCell?> {
        val totalDays = DateTimeUtils.daysInMonth(monthStartMillis)
        val monthEndExclusive = DateTimeUtils.addDays(monthStartMillis, totalDays)
        val todayStart = DateTimeUtils.startOfDay(nowMillis)
        val todayKey = DateTimeUtils.dayKey(nowMillis)

        val counts = HashMap<String, Int>()
        for (entry in entriesDesc) {
            val t = entry.occurredAtMillis
            if (t in monthStartMillis until monthEndExclusive) {
                val key = DateTimeUtils.dayKey(t)
                counts[key] = (counts[key] ?: 0) + 1
            }
        }
        val maxCount = (counts.values.maxOrNull() ?: 0).coerceAtLeast(1)
        val leadingNulls = (DateTimeUtils.dayOfWeekMon1Sun7(monthStartMillis) - 1).coerceIn(0, 6)
        val cells = ArrayList<HeatmapCell?>(leadingNulls + totalDays)
        repeat(leadingNulls) { cells.add(null) }
        for (i in 0 until totalDays) {
            val dayStart = DateTimeUtils.addDays(monthStartMillis, i)
            val key = DateTimeUtils.dayKey(dayStart)
            val c = counts[key] ?: 0
            cells.add(
                HeatmapCell(
                    dayKey = key,
                    dayStartMillis = dayStart,
                    dayOfMonth = i + 1,
                    count = c,
                    intensityLevel = intensityForCount(c, maxCount),
                    isToday = key == todayKey,
                    isFuture = dayStart > todayStart
                )
            )
        }
        return cells
    }
}
