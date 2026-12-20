package com.example.widget

import android.content.Context
import android.content.res.ColorStateList
import android.os.Build
import android.widget.RemoteViews
import androidx.core.content.ContextCompat
import com.example.R
import com.example.model.ThemeMode
import com.example.model.WidgetThemeMode

/**
 * Resolves and applies explicit theme-locked literal drawables and ARGB colors to RemoteViews.
 *
 * Home-screen launchers re-resolve @color/@drawable references against the launcher's own uiMode,
 * so overriding configuration context alone cannot force Light/Dark widgets. Using literal-hex
 * drawables + explicit ARGB color calls guarantees consistent Light/Dark appearance on all launchers,
 * while returning null for FOLLOW_SYSTEM lets the launcher track OS theme flips natively.
 */
object WidgetThemeHelper {

    /**
     * Returns `true` to lock Dark, `false` to lock Light, or `null` to follow the system/launcher uiMode.
     */
    fun resolveDarkOverride(
        widgetThemeMode: WidgetThemeMode,
        appThemeMode: ThemeMode
    ): Boolean? = when (widgetThemeMode) {
        WidgetThemeMode.FOLLOW_SYSTEM -> null
        WidgetThemeMode.FOLLOW_APP -> when (appThemeMode) {
            ThemeMode.SYSTEM -> null
            ThemeMode.LIGHT -> false
            ThemeMode.DARK -> true
        }
        WidgetThemeMode.LIGHT -> false
        WidgetThemeMode.DARK -> true
    }

    fun cardBgRes(size: WidgetSize, isDarkOverride: Boolean?): Int = when (size) {
        WidgetSize.W4X1 -> when (isDarkOverride) {
            true -> R.drawable.widget_bg_4x1_card_dark
            false -> R.drawable.widget_bg_4x1_card_light
            null -> R.drawable.widget_bg_4x1_card
        }
        else -> when (isDarkOverride) {
            true -> R.drawable.widget_bg_card_dark
            false -> R.drawable.widget_bg_card_light
            null -> R.drawable.widget_bg_card
        }
    }

    fun pill4x1BgRes(isDarkOverride: Boolean?): Int = when (isDarkOverride) {
        true -> R.drawable.widget_pill_4x1_dark
        false -> R.drawable.widget_pill_4x1_light
        null -> R.drawable.widget_pill_4x1
    }

    fun pillMutedBgRes(isDarkOverride: Boolean?): Int = when (isDarkOverride) {
        true -> R.drawable.widget_pill_muted_dark
        false -> R.drawable.widget_pill_muted_light
        null -> R.drawable.widget_pill_muted
    }

    fun gaugeBgRes(isDarkOverride: Boolean?): Int = when (isDarkOverride) {
        true -> R.drawable.widget_bg_gauge_dark
        false -> R.drawable.widget_bg_gauge_light
        null -> R.drawable.widget_bg_gauge
    }

    fun gaugeCircleBgRes(isDarkOverride: Boolean?): Int = when (isDarkOverride) {
        true -> R.drawable.widget_bg_gauge_circle_dark
        false -> R.drawable.widget_bg_gauge_circle_light
        null -> R.drawable.widget_bg_gauge_circle
    }

    fun launchButtonBgRes(isDarkOverride: Boolean?): Int = when (isDarkOverride) {
        true -> R.drawable.widget_btn_circle_dark
        false -> R.drawable.widget_btn_circle_light
        null -> R.drawable.widget_btn_circle
    }

    fun activeButtonBgRes(isDarkOverride: Boolean?): Int = when (isDarkOverride) {
        true -> R.drawable.widget_btn_circle_active_dark
        false -> R.drawable.widget_btn_circle_active_light
        null -> R.drawable.widget_btn_circle_active
    }

    fun pauseButtonBgRes(isDarkOverride: Boolean?): Int = when (isDarkOverride) {
        true -> R.drawable.widget_btn_circle_pause_dark
        false -> R.drawable.widget_btn_circle_pause_light
        null -> R.drawable.widget_btn_circle_pause
    }

    fun resumeButtonBgRes(isDarkOverride: Boolean?): Int = when (isDarkOverride) {
        true -> R.drawable.widget_btn_circle_resume_dark
        false -> R.drawable.widget_btn_circle_resume_light
        null -> R.drawable.widget_btn_circle_resume
    }

    fun blockedButtonBgRes(isDarkOverride: Boolean?): Int = when (isDarkOverride) {
        true -> R.drawable.widget_btn_circle_blocked_dark
        false -> R.drawable.widget_btn_circle_blocked_light
        null -> R.drawable.widget_btn_circle_blocked
    }

    fun blockedOverlayBgRes(isDarkOverride: Boolean?): Int = when (isDarkOverride) {
        true -> R.drawable.widget_bg_blocked_dark
        false -> R.drawable.widget_bg_blocked_light
        null -> R.drawable.widget_bg_blocked
    }

    fun launchTextColor(context: Context, is2x2: Boolean, isDarkOverride: Boolean?): Int =
        when (isDarkOverride) {
            true -> if (is2x2) 0xFFDBEAFE.toInt() else 0xFFFFFFFF.toInt()
            false -> if (is2x2) 0xFF1E40AF.toInt() else 0xFF1D4ED8.toInt()
            null -> ContextCompat.getColor(
                context,
                if (is2x2) R.color.widget_btn_launch_subtext else R.color.widget_btn_launch_text
            )
        }

    fun pauseTextColor(context: Context, isPaused: Boolean, isDarkOverride: Boolean?): Int =
        when (isDarkOverride) {
            true -> if (isPaused) 0xFFD1FAE5.toInt() else 0xFFFEF3C7.toInt()
            false -> if (isPaused) 0xFF065F46.toInt() else 0xFF92400E.toInt()
            null -> ContextCompat.getColor(
                context,
                if (isPaused) R.color.widget_btn_resume_text else R.color.widget_btn_pause_text
            )
        }

    fun stopTextColor(context: Context, isDarkOverride: Boolean?): Int =
        when (isDarkOverride) {
            true -> 0xFFFEE2E2.toInt()
            false -> 0xFF991B1B.toInt()
            null -> ContextCompat.getColor(context, R.color.widget_btn_stop_text)
        }

    fun planeIconTint(isDark: Boolean): Int =
        if (isDark) 0xFF93C5FD.toInt() else 0xFF1D4ED8.toInt()

    fun pauseIconTint(isPaused: Boolean, isDark: Boolean): Int = when {
        isPaused && isDark -> 0xFF34D399.toInt()
        isPaused -> 0xFF047857.toInt()
        isDark -> 0xFFFBBF24.toInt()
        else -> 0xFFB45309.toInt()
    }

    fun stopIconTint(isDark: Boolean): Int =
        if (isDark) 0xFFF87171.toInt() else 0xFFDC2626.toInt()

    fun applyButtonIconTint(
        views: RemoteViews,
        timerRunning: Boolean,
        isPaused: Boolean,
        isDarkOverride: Boolean?
    ) {
        if (isDarkOverride == null) return
        if (timerRunning) {
            views.setInt(R.id.widget_btn_pause_icon, "setColorFilter", pauseIconTint(isPaused, isDarkOverride))
            views.setInt(R.id.widget_btn_icon, "setColorFilter", stopIconTint(isDarkOverride))
        } else {
            views.setInt(R.id.widget_btn_icon, "setColorFilter", planeIconTint(isDarkOverride))
        }
    }

    /**
     * Applies locked Light/Dark styling across the entire widget RemoteViews when [isDarkOverride] != null.
     * When [isDarkOverride] is null, leaves default XML resource-backed styling untouched so the launcher
     * dynamically follows system light/dark changes.
     */
    fun applyWidgetTheme(
        views: RemoteViews,
        size: WidgetSize,
        isDarkOverride: Boolean?,
        timerRunning: Boolean,
        isPaused: Boolean,
        barViewIds: IntArray,
        barValIds: IntArray,
        barDayIds: IntArray
    ) {
        if (isDarkOverride == null) return

        val textPrimary = if (isDarkOverride) 0xFFFFFFFF.toInt() else 0xFF0B0D12.toInt()
        val textSecondary = if (isDarkOverride) 0xFFD8DEE9.toInt() else 0xFF3B4252.toInt()
        val textMuted = if (isDarkOverride) 0xFF9AA3B5.toInt() else 0xFF5F687A.toInt()
        val textToday = if (isDarkOverride) 0xFF60A5FA.toInt() else 0xFF1D4ED8.toInt()
        val textTodaySoft = if (isDarkOverride) 0xFF93C5FD.toInt() else 0xFF1E40AF.toInt()
        val textTodayVal = if (isDarkOverride) 0xFFDBEAFE.toInt() else 0xFF1E3A8A.toInt()
        val textStreak = if (isDarkOverride) 0xFF34D399.toInt() else 0xFF047857.toInt()
        val gaugeTag = if (isDarkOverride) 0xFFFBBF24.toInt() else 0xFFB45309.toInt()
        val gaugeTime = if (isDarkOverride) 0xFFFFFFFF.toInt() else 0xFF0B0D12.toInt()
        val blockedTitle = if (isDarkOverride) 0xFFFEF3C7.toInt() else 0xFF78350F.toInt()
        val blockedReason = if (isDarkOverride) 0xFFFCD34D.toInt() else 0xFF92400E.toInt()
        val blockedIconTint = if (isDarkOverride) 0xFFFBBF24.toInt() else 0xFFD97706.toInt()
        val barTrack = if (isDarkOverride) 0xFF1E222D.toInt() else 0xFFE3E8F0.toInt()

        val gaugeTicksRes = if (size == WidgetSize.W2X2) {
            if (isDarkOverride) R.drawable.ic_widget_gauge_dial_ticks_dark else R.drawable.ic_widget_gauge_dial_ticks_light
        } else {
            if (isDarkOverride) R.drawable.ic_widget_gauge_ticks_dark else R.drawable.ic_widget_gauge_ticks_light
        }
        val beaconRes = if (isDarkOverride) R.drawable.ic_widget_beacon_dot_dark else R.drawable.ic_widget_beacon_dot_light

        // Root card & blocked overlay
        views.setInt(R.id.widget_root, "setBackgroundResource", cardBgRes(size, isDarkOverride))
        views.setInt(R.id.widget_blocked_overlay, "setBackgroundResource", blockedOverlayBgRes(isDarkOverride))
        views.setInt(R.id.widget_blocked_icon, "setColorFilter", blockedIconTint)
        views.setTextColor(R.id.widget_blocked_title, blockedTitle)
        views.setTextColor(R.id.widget_blocked_reason, blockedReason)

        // Common timer gauge accents
        views.setImageViewResource(R.id.widget_gauge_ticks, gaugeTicksRes)
        views.setImageViewResource(R.id.widget_beacon_dot, beaconRes)
        views.setTextColor(R.id.widget_gauge_tag, gaugeTag)
        views.setTextColor(R.id.widget_timer_chronometer, gaugeTime)
        views.setTextColor(R.id.widget_timer_paused_text, gaugeTime)

        when (size) {
            WidgetSize.W2X1 -> {
                views.setTextColor(R.id.widget_label_today, textSecondary)
                views.setTextColor(R.id.widget_today_count, textPrimary)
                views.setTextColor(R.id.widget_today_unit, textMuted)
                views.setTextColor(R.id.widget_streak_text, textStreak)
                views.setInt(R.id.widget_timer_panel, "setBackgroundResource", gaugeBgRes(isDarkOverride))
            }
            WidgetSize.W4X1 -> {
                val hudRes = if (isDarkOverride) R.drawable.ic_widget_4x1_hud_bg_dark else R.drawable.ic_widget_4x1_hud_bg_light
                val pillBg = pill4x1BgRes(isDarkOverride)
                views.setImageViewResource(R.id.widget_hud_bg, hudRes)
                views.setInt(R.id.widget_pill_today, "setBackgroundResource", pillBg)
                views.setInt(R.id.widget_pill_week, "setBackgroundResource", pillBg)
                views.setInt(R.id.widget_pill_streak, "setBackgroundResource", pillBg)
                views.setTextColor(R.id.widget_label_today, textMuted)
                views.setTextColor(R.id.widget_label_week, textMuted)
                views.setTextColor(R.id.widget_label_streak, textMuted)
                views.setTextColor(R.id.widget_today_count, textToday)
                views.setTextColor(R.id.widget_week_count, textPrimary)
                views.setTextColor(R.id.widget_streak_text, textStreak)
                views.setInt(R.id.widget_timer_panel, "setBackgroundResource", gaugeBgRes(isDarkOverride))
                views.setTextColor(R.id.widget_gauge_sub, textSecondary)
                views.setTextColor(R.id.widget_timer_ms_text, gaugeTag)
            }
            WidgetSize.W2X2 -> {
                views.setTextColor(R.id.widget_app_title, textSecondary)
                views.setInt(R.id.widget_week_badge, "setBackgroundResource", pillMutedBgRes(isDarkOverride))
                views.setTextColor(R.id.widget_week_badge, textPrimary)
                views.setTextColor(R.id.widget_today_count, textPrimary)
                views.setTextColor(R.id.widget_footer_text, textStreak)
            }
            WidgetSize.W4X2 -> {
                val pillBg = pillMutedBgRes(isDarkOverride)
                views.setInt(R.id.widget_top_plane_icon, "setColorFilter", planeIconTint(isDarkOverride))
                views.setTextColor(R.id.widget_app_title, textPrimary)
                views.setTextColor(R.id.widget_last_elapsed, textMuted)
                views.setInt(R.id.widget_pill_today, "setBackgroundResource", pillBg)
                views.setInt(R.id.widget_pill_week, "setBackgroundResource", pillBg)
                views.setInt(R.id.widget_pill_streak, "setBackgroundResource", pillBg)
                views.setTextColor(R.id.widget_label_today, textSecondary)
                views.setTextColor(R.id.widget_label_week, textSecondary)
                views.setTextColor(R.id.widget_label_streak, textSecondary)
                views.setTextColor(R.id.widget_today_count, textToday)
                views.setTextColor(R.id.widget_week_count, textPrimary)
                views.setTextColor(R.id.widget_streak_text, textStreak)
                views.setInt(R.id.widget_normal_content, "setBackgroundResource", pillBg)
                views.setTextColor(R.id.widget_label_last_7_days, textMuted)
                views.setInt(R.id.widget_timer_panel, "setBackgroundResource", gaugeBgRes(isDarkOverride))
                views.setTextColor(R.id.widget_gauge_sub, textMuted)

                val trackTint = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    ColorStateList.valueOf(barTrack)
                } else {
                    null
                }
                for (i in 0 until 7) {
                    val isToday = i == 6
                    views.setTextColor(barValIds[i], if (isToday) textTodayVal else textSecondary)
                    views.setTextColor(barDayIds[i], if (isToday) textTodaySoft else textMuted)
                    if (trackTint != null) {
                        views.setColorStateList(barViewIds[i], "setProgressBackgroundTintList", trackTint)
                    }
                }
            }
        }

        applyButtonIconTint(views, timerRunning, isPaused, isDarkOverride)
    }
}
