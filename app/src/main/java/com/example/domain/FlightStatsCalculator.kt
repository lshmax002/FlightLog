package com.example.domain

import androidx.compose.runtime.Immutable
import com.example.model.FlightEntry
import com.example.model.MoodTag
import com.example.model.TrendPeriodMode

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

object FlightStatsCalculator {

    private fun List<FlightEntry>.ensureSortedDesc(): List<FlightEntry> {
        for (i in 0 until lastIndex) {
            if (this[i].occurredAtMillis < this[i + 1].occurredAtMillis) {
                return sortedByDescending { it.occurredAtMillis }
            }
        }
        return this
    }

    fun groupEntriesByDay(entriesDesc: List<FlightEntry>): List<DayGroup> {
        if (entriesDesc.isEmpty()) return emptyList()
        val buckets = LinkedHashMap<String, MutableList<FlightEntry>>()
        val dayStarts = HashMap<String, Long>()
        for (entry in entriesDesc) {
            val t = entry.occurredAtMillis
            val key = DateTimeUtils.dayKey(t)
            val list = buckets[key]
            if (list == null) {
                buckets[key] = ArrayList<FlightEntry>(4).apply { add(entry) }
                dayStarts[key] = DateTimeUtils.startOfDay(t)
            } else {
                list.add(entry)
            }
        }
        return buckets.entries
            .map { (key, list) ->
                DayGroup(
                    dayKey = key,
                    dayStartMillis = dayStarts[key] ?: DateTimeUtils.startOfDay(list.first().occurredAtMillis),
                    entries = list
                )
            }
            .sortedByDescending { it.dayStartMillis }
    }

    const val RECENT_WINDOW_MILLIS: Long = 24L * 60L * 60L * 1000L

    fun recentEntries(
        entriesDesc: List<FlightEntry>,
        limit: Int,
        nowMillis: Long = System.currentTimeMillis(),
        excludeIds: Set<String> = emptySet()
    ): List<FlightEntry> {
        val cutoffMillis = nowMillis - RECENT_WINDOW_MILLIS
        return entriesDesc.ensureSortedDesc()
            .asSequence()
            .filter { it.occurredAtMillis >= cutoffMillis }
            .filterNot { it.hiddenFromRecent || it.id in excludeIds }
            .take(limit)
            .toList()
    }

    fun hiddenRecentCount(
        entries: List<FlightEntry>,
        nowMillis: Long = System.currentTimeMillis(),
        extraHiddenIds: Set<String> = emptySet()
    ): Int {
        val cutoffMillis = nowMillis - RECENT_WINDOW_MILLIS
        return entries.count { entry ->
            entry.occurredAtMillis >= cutoffMillis && (entry.hiddenFromRecent || entry.id in extraHiddenIds)
        }
    }

    fun computeDashboard(entriesDesc: List<FlightEntry>, nowMillis: Long): DashboardSummary {
        if (entriesDesc.isEmpty()) return DashboardSummary()

        val todayStart = DateTimeUtils.startOfDay(nowMillis)
        val weekStart = DateTimeUtils.startOfWeekMonday(nowMillis, 0)
        val monthStart = DateTimeUtils.startOfMonth(nowMillis, 0)

        var todayCount = 0
        var weekCount = 0
        var monthCount = 0
        for (entry in entriesDesc) {
            val t = entry.occurredAtMillis
            if (t >= todayStart) todayCount++
            if (t >= weekStart) weekCount++
            if (t >= monthStart) monthCount++
        }

        val sortedDesc = entriesDesc.ensureSortedDesc()
        val lastMillis = sortedDesc.first().occurredAtMillis
        val lastEndMillis = sortedDesc.maxOf { it.endedAtMillis }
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

    private fun daysBetweenDayStarts(startDayMillis: Long, endDayMillis: Long): Int {
        val diff = endDayMillis - startDayMillis
        val sign = if (diff >= 0L) 1 else -1
        val absDiff = if (diff >= 0L) diff else -diff
        return sign * ((absDiff + 12 * 3_600_000L) / 86_400_000L).toInt()
    }

    fun buildIntervalMap(entriesDesc: List<FlightEntry>): Map<String, Long?> {
        if (entriesDesc.isEmpty()) return emptyMap()
        val sorted = entriesDesc.ensureSortedDesc()
        val map = HashMap<String, Long?>(sorted.size)
        for (i in sorted.indices) {
            val current = sorted[i]
            val previous = sorted.getOrNull(i + 1)
            map[current.id] = previous?.let { (current.occurredAtMillis - it.endedAtMillis).coerceAtLeast(0L) }
        }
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

        val periodStart: Long
        val periodEndExclusive: Long
        val prevStart: Long
        val prevEndExclusive: Long
        val totalDaysInPeriod: Int
        val elapsedDaysInPeriod: Int
        val periodTitle: String
        val dateRangeLabel: String

        if (mode == TrendPeriodMode.WEEK) {
            periodStart = DateTimeUtils.startOfWeekMonday(nowMillis, safeOffset)
            totalDaysInPeriod = 7
            periodEndExclusive = DateTimeUtils.addDays(periodStart, 7)
            prevStart = DateTimeUtils.startOfWeekMonday(nowMillis, safeOffset - 1)
            prevEndExclusive = periodStart
            val periodEndInclusive = DateTimeUtils.addDays(periodStart, 6)
            periodTitle = when (safeOffset) {
                0 -> "本周"
                -1 -> "上周"
                else -> "${DateTimeUtils.formatMonthDay(periodStart)} 所在周"
            }
            dateRangeLabel = "${DateTimeUtils.formatDateShort(periodStart)} – ${DateTimeUtils.formatDateShort(periodEndInclusive)}"
            elapsedDaysInPeriod = if (safeOffset == 0) {
                (DateTimeUtils.daysBetween(periodStart, todayStart) + 1).coerceIn(1, 7)
            } else {
                7
            }
        } else {
            periodStart = DateTimeUtils.startOfMonth(nowMillis, safeOffset)
            totalDaysInPeriod = DateTimeUtils.daysInMonth(periodStart)
            periodEndExclusive = DateTimeUtils.addDays(periodStart, totalDaysInPeriod)
            prevStart = DateTimeUtils.startOfMonth(nowMillis, safeOffset - 1)
            prevEndExclusive = periodStart
            periodTitle = DateTimeUtils.formatYearMonth(periodStart)
            dateRangeLabel = "1日 – ${totalDaysInPeriod}日"
            elapsedDaysInPeriod = if (safeOffset == 0) {
                DateTimeUtils.dayOfMonth(nowMillis).coerceIn(1, totalDaysInPeriod)
            } else {
                totalDaysInPeriod
            }
        }

        val countsByDay = HashMap<String, Int>()
        val inPeriod = ArrayList<FlightEntry>()
        val todCounts = IntArray(5)
        val wdCounts = IntArray(7)
        val moodCounts = HashMap<MoodTag, Int>()
        var moodTotal = 0
        var previousCount = 0

        for (entry in entriesDesc) {
            val t = entry.occurredAtMillis
            if (t in periodStart until periodEndExclusive) {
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
            } else if (t in prevStart until prevEndExclusive) {
                previousCount++
            }
        }

        val buckets = (0 until totalDaysInPeriod).map { idx ->
            val dayStart = DateTimeUtils.addDays(periodStart, idx)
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
        val rollingAverage = buckets.indices.map { i ->
            val from = (i - window + 1).coerceAtLeast(0)
            var sum = 0
            var denom = 0
            for (j in from..i) {
                if (!buckets[j].isFuture) {
                    sum += buckets[j].count
                    denom++
                }
            }
            if (denom == 0) 0f else sum.toFloat() / denom.toFloat()
        }

        val maxDayCount = (countsByDay.values.maxOrNull() ?: 0).coerceAtLeast(1)
        val heatmapCells: List<HeatmapCell?> = if (mode == TrendPeriodMode.MONTH) {
            val leadingNulls = (DateTimeUtils.dayOfWeekMon1Sun7(periodStart) - 1).coerceIn(0, 6)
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
        val sortedInPeriod = inPeriod.ensureSortedDesc()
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
            periodTitle = periodTitle,
            dateRangeLabel = dateRangeLabel,
            canGoNext = safeOffset < 0,
            totalCount = total,
            previousTotalCount = previousCount,
            deltaCount = total - previousCount,
            dailyAverage = total.toFloat() / elapsedDaysInPeriod.coerceAtLeast(1).toFloat(),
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
