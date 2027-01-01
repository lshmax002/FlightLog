package com.example.domain

import com.example.model.AppLanguage
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs

object DateTimeUtils {
    private val chinaLocale = Locale.SIMPLIFIED_CHINESE
    private val englishLocale = Locale.ENGLISH

    @Volatile
    private var activeLanguage: AppLanguage = AppLanguage.ZH_CN

    fun setLanguage(language: AppLanguage) {
        activeLanguage = language
    }

    val isEnglish: Boolean
        get() = activeLanguage == AppLanguage.EN

    private fun activeLocale(): Locale = if (isEnglish) englishLocale else chinaLocale

    private class CachedCalendar {
        var tzId: String = TimeZone.getDefault().id
        val cal: Calendar = Calendar.getInstance().apply {
            firstDayOfWeek = Calendar.MONDAY
        }
        var lastDayStart: Long = Long.MIN_VALUE
        var lastNextDayStart: Long = Long.MIN_VALUE
        var lastDayKey: String = ""
        var lastMon1Sun7: Int = 1

        fun resetDayCache() {
            lastDayStart = Long.MIN_VALUE
            lastNextDayStart = Long.MIN_VALUE
            lastDayKey = ""
        }
    }

    private class CachedFormat(val pattern: String, val locale: Locale) {
        private var tzId: String = TimeZone.getDefault().id
        private val sdf: SimpleDateFormat = SimpleDateFormat(pattern, locale)
        private val date = Date()

        fun format(millis: Long): String {
            val currentTz = TimeZone.getDefault()
            if (tzId != currentTz.id) {
                tzId = currentTz.id
                sdf.timeZone = currentTz
            }
            date.time = millis
            return sdf.format(date)
        }
    }

    private val localCalendar = ThreadLocal<CachedCalendar>()
    private val fmtTime = ThreadLocal<CachedFormat>()
    private val fmtDateShort = ThreadLocal<CachedFormat>()
    private val fmtMonthDay = ThreadLocal<CachedFormat>()
    private val fmtYearMonth = ThreadLocal<CachedFormat>()
    private val fmtFullDate = ThreadLocal<CachedFormat>()
    private val fmtDateTimeCompact = ThreadLocal<CachedFormat>()

    private fun formatWith(
        holder: ThreadLocal<CachedFormat>,
        pattern: String,
        locale: Locale,
        millis: Long
    ): String {
        val existing = holder.get()
        val cached = if (existing != null && existing.pattern == pattern && existing.locale == locale) {
            existing
        } else {
            CachedFormat(pattern, locale).also { holder.set(it) }
        }
        return cached.format(millis)
    }

    private fun getCachedCalendar(): CachedCalendar {
        val cached = localCalendar.get() ?: CachedCalendar().also { localCalendar.set(it) }
        val currentTz = TimeZone.getDefault()
        if (cached.tzId != currentTz.id) {
            cached.tzId = currentTz.id
            cached.cal.timeZone = currentTz
            cached.resetDayCache()
        }
        return cached
    }

    /** Returns a thread-local Calendar positioned at [millis]. Callers must consume immediately. */
    private fun calendar(millis: Long): Calendar {
        val cached = getCachedCalendar()
        return cached.cal.apply {
            firstDayOfWeek = Calendar.MONDAY
            timeInMillis = millis
        }
    }

    private fun ensureDayWindow(cached: CachedCalendar, millis: Long): CachedCalendar {
        if (millis >= cached.lastDayStart && millis < cached.lastNextDayStart) {
            return cached
        }
        val cal = cached.cal
        cal.firstDayOfWeek = Calendar.MONDAY
        cal.timeInMillis = millis
        val y = cal.get(Calendar.YEAR)
        val m = cal.get(Calendar.MONTH) + 1
        val d = cal.get(Calendar.DAY_OF_MONTH)
        val dow = cal.get(Calendar.DAY_OF_WEEK)
        val mon1Sun7 = if (dow == Calendar.SUNDAY) 7 else dow - Calendar.MONDAY + 1
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        val dayStart = cal.timeInMillis
        cal.add(Calendar.DAY_OF_YEAR, 1)
        val nextDayStart = cal.timeInMillis
        cached.lastDayStart = dayStart
        cached.lastNextDayStart = nextDayStart
        cached.lastDayKey = StringBuilder(10)
            .append(y).append('-')
            .apply { if (m < 10) append('0') }.append(m).append('-')
            .apply { if (d < 10) append('0') }.append(d)
            .toString()
        cached.lastMon1Sun7 = mon1Sun7
        return cached
    }

    fun startOfDay(millis: Long): Long = ensureDayWindow(getCachedCalendar(), millis).lastDayStart

    fun addDays(dayStartMillis: Long, days: Int): Long = calendar(dayStartMillis).apply {
        add(Calendar.DAY_OF_YEAR, days)
    }.timeInMillis

    fun daysBetween(startMillis: Long, endMillis: Long): Int {
        val s = startOfDay(startMillis)
        val e = startOfDay(endMillis)
        // Add 12h buffer before dividing to survive DST transitions safely
        val diff = e - s
        val sign = if (diff >= 0) 1 else -1
        return sign * ((abs(diff) + 12 * 3_600_000L) / 86_400_000L).toInt()
    }

    fun startOfWeekMonday(millis: Long, weekOffset: Int = 0): Long {
        val dayStart = startOfDay(millis)
        return calendar(dayStart).apply {
            firstDayOfWeek = Calendar.MONDAY
            val dow = get(Calendar.DAY_OF_WEEK)
            val shift = if (dow == Calendar.SUNDAY) -6 else Calendar.MONDAY - dow
            add(Calendar.DAY_OF_YEAR, shift + weekOffset * 7)
        }.timeInMillis
    }

    fun startOfMonth(millis: Long, monthOffset: Int = 0): Long {
        val dayStart = startOfDay(millis)
        return calendar(dayStart).apply {
            set(Calendar.DAY_OF_MONTH, 1)
            add(Calendar.MONTH, monthOffset)
        }.timeInMillis
    }

    fun daysInMonth(monthStartMillis: Long): Int =
        calendar(monthStartMillis).getActualMaximum(Calendar.DAY_OF_MONTH)

    fun dayOfMonth(millis: Long): Int = calendar(millis).get(Calendar.DAY_OF_MONTH)

    /** Returns 1 for Monday .. 7 for Sunday */
    fun dayOfWeekMon1Sun7(millis: Long): Int =
        ensureDayWindow(getCachedCalendar(), millis).lastMon1Sun7

    fun hourOfDay(millis: Long): Int = calendar(millis).get(Calendar.HOUR_OF_DAY)

    fun yearOf(millis: Long): Int = calendar(millis).get(Calendar.YEAR)

    fun monthZeroBased(millis: Long): Int = calendar(millis).get(Calendar.MONTH)

    fun dayKey(millis: Long): String = ensureDayWindow(getCachedCalendar(), millis).lastDayKey

    /** Extracts dayKey and startOfDay using a single day-window lookup. */
    inline fun withDayKeyAndStart(
        millis: Long,
        block: (dayKey: String, dayStartMillis: Long) -> Unit
    ) {
        val key = dayKey(millis)
        val dayStart = startOfDay(millis)
        block(key, dayStart)
    }

    /** Extracts dayKey, 24h hour, and Monday=1..Sunday=7 reusing the cached day window. */
    inline fun withCalendarFields(
        millis: Long,
        block: (dayKey: String, hourOfDay: Int, dayOfWeekMon1Sun7: Int) -> Unit
    ) {
        val hour = hourForCalendarFields(millis)
        block(dayKey(millis), hour, dayOfWeekMon1Sun7(millis))
    }

    @PublishedApi
    internal fun hourForCalendarFields(millis: Long): Int {
        val cached = ensureDayWindow(getCachedCalendar(), millis)
        val cal = cached.cal
        cal.firstDayOfWeek = Calendar.MONDAY
        cal.timeInMillis = millis
        return cal.get(Calendar.HOUR_OF_DAY)
    }

    fun weekdayShortLabel(mon1Sun7: Int): String = if (isEnglish) {
        when (mon1Sun7) {
            1 -> "Mon"
            2 -> "Tue"
            3 -> "Wed"
            4 -> "Thu"
            5 -> "Fri"
            6 -> "Sat"
            else -> "Sun"
        }
    } else {
        when (mon1Sun7) {
            1 -> "周一"
            2 -> "周二"
            3 -> "周三"
            4 -> "周四"
            5 -> "周五"
            6 -> "周六"
            else -> "周日"
        }
    }

    fun weekdayTinyLabel(mon1Sun7: Int): String = if (isEnglish) {
        when (mon1Sun7) {
            1 -> "M"
            2 -> "T"
            3 -> "W"
            4 -> "T"
            5 -> "F"
            6 -> "S"
            else -> "S"
        }
    } else {
        weekdayShortLabel(mon1Sun7).removePrefix("周")
    }

    fun formatTime(millis: Long): String =
        formatWith(fmtTime, "HH:mm", Locale.US, millis)

    private val fmtTimeSeconds = ThreadLocal<CachedFormat>()
    fun formatTimeWithSeconds(millis: Long): String =
        formatWith(fmtTimeSeconds, "HH:mm:ss", Locale.US, millis)

    private val fmtTimeMillis = ThreadLocal<CachedFormat>()
    fun formatTimeWithMillis(millis: Long): String =
        formatWith(fmtTimeMillis, "HH:mm:ss.SSS", Locale.US, millis)

    fun formatDateShort(millis: Long): String =
        formatWith(fmtDateShort, "M/d", Locale.US, millis)

    fun formatMonthDay(millis: Long): String =
        if (isEnglish) formatWith(fmtMonthDay, "MMM d", englishLocale, millis)
        else formatWith(fmtMonthDay, "M月d日", chinaLocale, millis)

    fun formatYearMonth(millis: Long): String =
        if (isEnglish) formatWith(fmtYearMonth, "MMM yyyy", englishLocale, millis)
        else formatWith(fmtYearMonth, "yyyy年M月", chinaLocale, millis)

    fun formatFullDate(millis: Long): String =
        if (isEnglish) formatWith(fmtFullDate, "MMM d, yyyy", englishLocale, millis)
        else formatWith(fmtFullDate, "yyyy年M月d日", chinaLocale, millis)

    fun formatFullDateWithWeekday(millis: Long): String {
        val wd = weekdayShortLabel(dayOfWeekMon1Sun7(millis))
        return "${formatFullDate(millis)} $wd"
    }

    fun formatDateTimeCompact(millis: Long): String =
        formatWith(fmtDateTimeCompact, "yyyy/MM/dd HH:mm", Locale.US, millis)

    fun formatDayHeader(dayStartMillis: Long, nowMillis: Long, todayLabel: String, yesterdayLabel: String): String {
        val diff = daysBetween(dayStartMillis, nowMillis)
        val wd = weekdayShortLabel(dayOfWeekMon1Sun7(dayStartMillis))
        return when (diff) {
            0 -> "$todayLabel · ${formatMonthDay(dayStartMillis)}"
            1 -> "$yesterdayLabel · ${formatMonthDay(dayStartMillis)}"
            else -> {
                if (yearOf(dayStartMillis) == yearOf(nowMillis)) {
                    "${formatMonthDay(dayStartMillis)} $wd"
                } else {
                    "${formatFullDate(dayStartMillis)} $wd"
                }
            }
        }
    }

    fun formatElapsedTimer(elapsedMillis: Long): String {
        val safe = elapsedMillis.coerceAtLeast(0L)
        val totalSeconds = safe / 1000L
        val days = totalSeconds / 86_400L
        val hours = (totalSeconds % 86_400L) / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return StringBuilder(14).apply {
            if (days > 0L) append(days).append(if (isEnglish) "d " else "天 ")
            if (hours < 10L) append('0')
            append(hours).append(':')
            if (minutes < 10L) append('0')
            append(minutes).append(':')
            if (seconds < 10L) append('0')
            append(seconds)
        }.toString()
    }

    fun formatIntervalCompact(intervalMillis: Long): String {
        val safe = intervalMillis.coerceAtLeast(0L)
        val totalMinutes = safe / 60_000L
        val days = totalMinutes / (60 * 24)
        val hours = (totalMinutes % (60 * 24)) / 60
        val minutes = totalMinutes % 60
        return if (isEnglish) {
            when {
                days > 0L -> if (hours > 0L) "${days}d ${hours}h" else "${days}d"
                hours > 0L -> if (minutes > 0L) "${hours}h ${minutes}m" else "${hours}h"
                totalMinutes > 0L -> "${totalMinutes}m"
                else -> "<1m"
            }
        } else {
            when {
                days > 0L -> if (hours > 0L) "${days}天${hours}小时" else "${days}天"
                hours > 0L -> if (minutes > 0L) "${hours}小时${minutes}分" else "${hours}小时"
                totalMinutes > 0L -> "${totalMinutes}分钟"
                else -> "不到1分钟"
            }
        }
    }

    fun formatStopwatch(elapsedMillis: Long): String {
        val totalSeconds = (elapsedMillis.coerceAtLeast(0L)) / 1000L
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return StringBuilder(8).apply {
            if (hours > 0L) append(hours).append(':')
            if (minutes < 10L) append('0')
            append(minutes).append(':')
            if (seconds < 10L) append('0')
            append(seconds)
        }.toString()
    }

    private fun StringBuilder.appendTwoDigits(value: Long): StringBuilder {
        if (value < 10L) append('0')
        return append(value)
    }

    private fun StringBuilder.appendThreeDigits(value: Long): StringBuilder {
        if (value < 100L) append('0')
        if (value < 10L) append('0')
        return append(value)
    }

    fun formatStopwatchMillis(elapsedMillis: Long): String {
        val safe = elapsedMillis.coerceAtLeast(0L)
        val totalSeconds = safe / 1_000L
        val ms = safe % 1_000L
        val hours = totalSeconds / 3_600L
        val minutes = (totalSeconds % 3_600L) / 60L
        val seconds = totalSeconds % 60L
        return StringBuilder(12).apply {
            if (hours > 0L) append(hours).append(':')
            appendTwoDigits(minutes).append(':')
            appendTwoDigits(seconds).append('.')
            appendThreeDigits(ms)
        }.toString()
    }

    fun formatDurationMillisFull(durationMillis: Long): String {
        val safe = durationMillis.coerceAtLeast(0L)
        val totalSeconds = safe / 1_000L
        val ms = safe % 1_000L
        val hours = totalSeconds / 3_600L
        val minutes = (totalSeconds % 3_600L) / 60L
        val seconds = totalSeconds % 60L
        return StringBuilder(12).apply {
            appendTwoDigits(hours).append(':')
            appendTwoDigits(minutes).append(':')
            appendTwoDigits(seconds).append('.')
            appendThreeDigits(ms)
        }.toString()
    }

    fun formatDurationDeltaMillis(diffMillis: Long): String {
        if (diffMillis == 0L) return if (isEnglish) "Same as last" else "与上次持平"
        val sign = if (diffMillis > 0L) "+" else "-"
        val absMs = abs(diffMillis)
        val totalSeconds = absMs / 1_000L
        val ms = absMs % 1_000L
        val hours = totalSeconds / 3_600L
        val minutes = (totalSeconds % 3_600L) / 60L
        val seconds = totalSeconds % 60L
        return if (ms == 0L && seconds == 0L && hours == 0L && minutes > 0L) {
            if (isEnglish) "$sign${minutes}m" else "$sign$minutes 分钟"
        } else {
            StringBuilder(16).apply {
                append(sign)
                if (hours > 0L) append(hours).append(':')
                if (hours > 0L || minutes > 0L) {
                    appendTwoDigits(minutes).append(':')
                }
                appendTwoDigits(seconds).append('.')
                appendThreeDigits(ms)
                if (hours == 0L && minutes == 0L) append(if (isEnglish) 's' else '秒')
            }.toString()
        }
    }
}
