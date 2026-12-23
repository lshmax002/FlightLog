package com.example.widget

import android.content.Context
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.os.Build
import android.widget.RemoteViews
import androidx.core.content.ContextCompat
import com.example.R
import com.example.model.ThemeMode
import com.example.model.WidgetThemeMode

/**
 * Resolves and applies explicit theme-locked literal drawables and ARGB colors to RemoteViews.
 *
 * In Female mode, ALL UI ambient chrome, card borders, buttons, HUD glows, and 7-day bar fills
 * switch to Sakura Pink (both Dark and Light), while semantic status colors stay strictly
 * untouched: Emerald Green (quiet streak / resume), Amber (pause / blocked / stopwatch tag),
 * and Red (stop).
 */
object WidgetThemeHelper {

    fun isSystemNight(context: Context): Boolean {
        val nightMask = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        return nightMask == Configuration.UI_MODE_NIGHT_YES
    }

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

    /**
     * Resolves an explicit boolean dark flag whenever [isFemale] is true so Female pink theme
     * applies even when the widget follows system light/dark mode.
     */
    fun effectiveDark(
        context: Context,
        isDarkOverride: Boolean?,
        isFemale: Boolean
    ): Boolean? = isDarkOverride ?: if (isFemale) isSystemNight(context) else null

    fun cardBgRes(size: WidgetSize, isDarkOverride: Boolean?, isFemale: Boolean = false): Int = when (size) {
        WidgetSize.W4X1 -> when {
            isFemale && isDarkOverride == true -> R.drawable.widget_bg_4x1_card_pink_dark
            isFemale && isDarkOverride == false -> R.drawable.widget_bg_4x1_card_pink_light
            isDarkOverride == true -> R.drawable.widget_bg_4x1_card_dark
            isDarkOverride == false -> R.drawable.widget_bg_4x1_card_light
            else -> R.drawable.widget_bg_4x1_card
        }
        else -> when {
            isFemale && isDarkOverride == true -> R.drawable.widget_bg_card_pink_dark
            isFemale && isDarkOverride == false -> R.drawable.widget_bg_card_pink_light
            isDarkOverride == true -> R.drawable.widget_bg_card_dark
            isDarkOverride == false -> R.drawable.widget_bg_card_light
            else -> R.drawable.widget_bg_card
        }
    }

    fun pill4x1BgRes(isDarkOverride: Boolean?, isFemale: Boolean = false): Int = when {
        isFemale && isDarkOverride == true -> R.drawable.widget_pill_4x1_pink_dark
        isFemale && isDarkOverride == false -> R.drawable.widget_pill_4x1_pink_light
        isDarkOverride == true -> R.drawable.widget_pill_4x1_dark
        isDarkOverride == false -> R.drawable.widget_pill_4x1_light
        else -> R.drawable.widget_pill_4x1
    }

    fun pillMutedBgRes(isDarkOverride: Boolean?, isFemale: Boolean = false): Int = when {
        isFemale && isDarkOverride == true -> R.drawable.widget_pill_muted_pink_dark
        isFemale && isDarkOverride == false -> R.drawable.widget_pill_muted_pink_light
        isDarkOverride == true -> R.drawable.widget_pill_muted_dark
        isDarkOverride == false -> R.drawable.widget_pill_muted_light
        else -> R.drawable.widget_pill_muted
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

    fun launchButtonBgRes(isDarkOverride: Boolean?, isFemale: Boolean = false): Int = when {
        isFemale && isDarkOverride == true -> R.drawable.widget_btn_circle_pink_dark
        isFemale && isDarkOverride == false -> R.drawable.widget_btn_circle_pink_light
        isDarkOverride == true -> R.drawable.widget_btn_circle_dark
        isDarkOverride == false -> R.drawable.widget_btn_circle_light
        else -> R.drawable.widget_btn_circle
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

    fun launchTextColor(
        context: Context,
        is2x2: Boolean,
        isDarkOverride: Boolean?,
        isFemale: Boolean = false
    ): Int = when {
        isFemale && isDarkOverride == true -> if (is2x2) 0xFFEDE9FE.toInt() else 0xFFFFFFFF.toInt()
        isFemale && isDarkOverride == false -> if (is2x2) 0xFF5B38B8.toInt() else 0xFF6D28D9.toInt()
        isDarkOverride == true -> if (is2x2) 0xFFDBEAFE.toInt() else 0xFFFFFFFF.toInt()
        isDarkOverride == false -> if (is2x2) 0xFF1E40AF.toInt() else 0xFF1D4ED8.toInt()
        else -> ContextCompat.getColor(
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

    fun craftIconTint(isDark: Boolean, isFemale: Boolean): Int = when {
        // Excavator stays vivid bright yellow/amber engineering color
        isFemale && isDark -> 0xFFFACC15.toInt()
        isFemale -> 0xFFB45309.toInt()
        isDark -> 0xFF93C5FD.toInt()
        else -> 0xFF1D4ED8.toInt()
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

    private fun applyTextColorRes(
        context: Context,
        views: RemoteViews,
        viewId: Int,
        colorRes: Int
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            views.setColor(viewId, "setTextColor", colorRes)
        } else {
            views.setTextColor(viewId, ContextCompat.getColor(context, colorRes))
        }
    }

    private fun applyIconTintRes(
        context: Context,
        views: RemoteViews,
        viewId: Int,
        colorRes: Int
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            views.setColor(viewId, "setColorFilter", colorRes)
        } else {
            views.setInt(viewId, "setColorFilter", ContextCompat.getColor(context, colorRes))
        }
    }

    fun applyButtonIconTint(
        context: Context,
        views: RemoteViews,
        timerRunning: Boolean,
        isPaused: Boolean,
        isDarkOverride: Boolean?,
        isFemale: Boolean = false
    ) {
        val resolvedDark = isDarkOverride ?: if (isFemale) isSystemNight(context) else null
        if (resolvedDark == null) {
            if (timerRunning) {
                applyIconTintRes(
                    context,
                    views,
                    R.id.widget_btn_pause_icon,
                    if (isPaused) R.color.widget_icon_play else R.color.widget_icon_pause
                )
                applyIconTintRes(context, views, R.id.widget_btn_icon, R.color.widget_icon_stop)
            } else {
                applyIconTintRes(context, views, R.id.widget_btn_icon, R.color.widget_icon_plane)
            }
            return
        }
        if (timerRunning) {
            views.setInt(R.id.widget_btn_pause_icon, "setColorFilter", pauseIconTint(isPaused, resolvedDark))
            views.setInt(R.id.widget_btn_icon, "setColorFilter", stopIconTint(resolvedDark))
        } else {
            views.setInt(R.id.widget_btn_icon, "setColorFilter", craftIconTint(resolvedDark, isFemale))
        }
    }

    /**
     * Applies theme styling across the entire widget RemoteViews.
     * Explicitly restores default Male XML drawables/colors when [isDarkOverride] is `null`
     * so recycled AppWidgetHostView layouts never retain stale Female Sakura Pink backgrounds or tints.
     * Semantic status colors (emerald calm streak, amber pause/blocked/tag, red stop) are strictly preserved.
     */
    fun applyWidgetTheme(
        context: Context,
        views: RemoteViews,
        size: WidgetSize,
        isDarkOverride: Boolean?,
        timerRunning: Boolean,
        isPaused: Boolean,
        barViewIds: IntArray,
        barValIds: IntArray,
        barDayIds: IntArray,
        isFemale: Boolean = false
    ) {
        val resolvedDark = isDarkOverride ?: if (isFemale) isSystemNight(context) else null
        if (resolvedDark == null) {
            val gaugeTicksRes = if (size == WidgetSize.W2X2) {
                R.drawable.ic_widget_gauge_dial_ticks
            } else {
                R.drawable.ic_widget_gauge_ticks
            }

            // Explicitly restore dynamic Male XML card/overlay backgrounds & icons
            views.setInt(R.id.widget_root, "setBackgroundResource", cardBgRes(size, null, isFemale = false))
            views.setInt(R.id.widget_blocked_overlay, "setBackgroundResource", R.drawable.widget_bg_blocked)
            applyIconTintRes(context, views, R.id.widget_blocked_icon, R.color.widget_icon_blocked)
            applyTextColorRes(context, views, R.id.widget_blocked_title, R.color.widget_blocked_title)
            applyTextColorRes(context, views, R.id.widget_blocked_reason, R.color.widget_blocked_reason)

            // Common timer gauge accents
            views.setImageViewResource(R.id.widget_gauge_ticks, gaugeTicksRes)
            views.setImageViewResource(R.id.widget_beacon_dot, R.drawable.ic_widget_beacon_dot)
            applyTextColorRes(context, views, R.id.widget_gauge_tag, R.color.widget_gauge_tag)
            applyTextColorRes(context, views, R.id.widget_timer_chronometer, R.color.widget_gauge_time)
            applyTextColorRes(context, views, R.id.widget_timer_paused_text, R.color.widget_gauge_time)

            when (size) {
                WidgetSize.W2X1 -> {
                    applyTextColorRes(context, views, R.id.widget_label_today, R.color.widget_text_secondary)
                    applyTextColorRes(context, views, R.id.widget_today_count, R.color.widget_text_primary)
                    applyTextColorRes(context, views, R.id.widget_today_unit, R.color.widget_text_muted)
                    applyTextColorRes(context, views, R.id.widget_streak_text, R.color.widget_text_streak)
                    views.setInt(R.id.widget_timer_panel, "setBackgroundResource", R.drawable.widget_bg_gauge)
                }
                WidgetSize.W4X1 -> {
                    views.setImageViewResource(R.id.widget_hud_bg, R.drawable.ic_widget_4x1_hud_bg)
                    views.setInt(R.id.widget_pill_today, "setBackgroundResource", R.drawable.widget_pill_4x1)
                    views.setInt(R.id.widget_pill_week, "setBackgroundResource", R.drawable.widget_pill_4x1)
                    views.setInt(R.id.widget_pill_streak, "setBackgroundResource", R.drawable.widget_pill_4x1)
                    applyTextColorRes(context, views, R.id.widget_label_today, R.color.widget_text_muted)
                    applyTextColorRes(context, views, R.id.widget_label_week, R.color.widget_text_muted)
                    applyTextColorRes(context, views, R.id.widget_label_streak, R.color.widget_text_muted)
                    applyTextColorRes(context, views, R.id.widget_today_count, R.color.widget_text_today)
                    applyTextColorRes(context, views, R.id.widget_week_count, R.color.widget_text_primary)
                    applyTextColorRes(context, views, R.id.widget_streak_text, R.color.widget_text_streak)
                    views.setInt(R.id.widget_timer_panel, "setBackgroundResource", R.drawable.widget_bg_gauge)
                    applyTextColorRes(context, views, R.id.widget_gauge_sub, R.color.widget_text_secondary)
                    applyTextColorRes(context, views, R.id.widget_timer_ms_text, R.color.widget_gauge_tag)
                }
                WidgetSize.W2X2 -> {
                    applyTextColorRes(context, views, R.id.widget_app_title, R.color.widget_text_secondary)
                    views.setInt(R.id.widget_week_badge, "setBackgroundResource", R.drawable.widget_pill_muted)
                    applyTextColorRes(context, views, R.id.widget_week_badge, R.color.widget_text_primary)
                    applyTextColorRes(context, views, R.id.widget_today_count, R.color.widget_text_primary)
                    applyTextColorRes(context, views, R.id.widget_footer_text, R.color.widget_text_streak)
                }
                WidgetSize.W4X2 -> {
                    views.setImageViewResource(R.id.widget_top_plane_icon, R.drawable.ic_widget_plane)
                    applyIconTintRes(context, views, R.id.widget_top_plane_icon, R.color.widget_icon_plane)
                    applyTextColorRes(context, views, R.id.widget_app_title, R.color.widget_text_primary)
                    applyTextColorRes(context, views, R.id.widget_last_elapsed, R.color.widget_text_muted)
                    views.setInt(R.id.widget_pill_today, "setBackgroundResource", R.drawable.widget_pill_muted)
                    views.setInt(R.id.widget_pill_week, "setBackgroundResource", R.drawable.widget_pill_muted)
                    views.setInt(R.id.widget_pill_streak, "setBackgroundResource", R.drawable.widget_pill_muted)
                    applyTextColorRes(context, views, R.id.widget_label_today, R.color.widget_text_secondary)
                    applyTextColorRes(context, views, R.id.widget_label_week, R.color.widget_text_secondary)
                    applyTextColorRes(context, views, R.id.widget_label_streak, R.color.widget_text_secondary)
                    applyTextColorRes(context, views, R.id.widget_today_count, R.color.widget_text_today)
                    applyTextColorRes(context, views, R.id.widget_week_count, R.color.widget_text_primary)
                    applyTextColorRes(context, views, R.id.widget_streak_text, R.color.widget_text_streak)
                    views.setInt(R.id.widget_normal_content, "setBackgroundResource", R.drawable.widget_pill_muted)
                    applyTextColorRes(context, views, R.id.widget_label_last_7_days, R.color.widget_text_muted)
                    views.setInt(R.id.widget_timer_panel, "setBackgroundResource", R.drawable.widget_bg_gauge)
                    applyTextColorRes(context, views, R.id.widget_gauge_sub, R.color.widget_text_muted)

                    for (i in 0 until 7) {
                        val isToday = i == 6
                        applyTextColorRes(
                            context,
                            views,
                            barValIds[i],
                            if (isToday) R.color.widget_text_today_val else R.color.widget_text_secondary
                        )
                        applyTextColorRes(
                            context,
                            views,
                            barDayIds[i],
                            if (isToday) R.color.widget_text_today_soft else R.color.widget_text_muted
                        )
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            views.setColorStateList(barViewIds[i], "setProgressBackgroundTintList", null)
                            views.setColorStateList(barViewIds[i], "setProgressTintList", null)
                        }
                    }
                }
            }

            applyButtonIconTint(context, views, timerRunning, isPaused, null, isFemale = false)
            return
        }

        val textPrimary = when {
            isFemale && resolvedDark -> 0xFFFFFFFF.toInt()
            isFemale -> 0xFF1E1633.toInt()
            resolvedDark -> 0xFFFFFFFF.toInt()
            else -> 0xFF0B0D12.toInt()
        }
        val textSecondary = when {
            isFemale && resolvedDark -> 0xFFD5CCE6.toInt()
            isFemale -> 0xFF4F4369.toInt()
            resolvedDark -> 0xFFD8DEE9.toInt()
            else -> 0xFF3B4252.toInt()
        }
        val textMuted = when {
            isFemale && resolvedDark -> 0xFF968AB0.toInt()
            isFemale -> 0xFF776A91.toInt()
            resolvedDark -> 0xFF9AA3B5.toInt()
            else -> 0xFF5F687A.toInt()
        }
        val textToday = when {
            isFemale && resolvedDark -> 0xFFC4B5FD.toInt()
            isFemale -> 0xFF7C3AED.toInt()
            resolvedDark -> 0xFF60A5FA.toInt()
            else -> 0xFF1D4ED8.toInt()
        }
        val textTodaySoft = when {
            isFemale && resolvedDark -> 0xFFDDD6FE.toInt()
            isFemale -> 0xFF5B38B8.toInt()
            resolvedDark -> 0xFF93C5FD.toInt()
            else -> 0xFF1E40AF.toInt()
        }
        val textTodayVal = when {
            isFemale && resolvedDark -> 0xFFF3E8FF.toInt()
            isFemale -> 0xFF3B1B75.toInt()
            resolvedDark -> 0xFFDBEAFE.toInt()
            else -> 0xFF1E3A8A.toInt()
        }
        // STRICTLY preserved semantic status colors (Green / Amber / Red)
        val textStreak = if (resolvedDark) 0xFF34D399.toInt() else 0xFF047857.toInt()
        val gaugeTag = if (resolvedDark) 0xFFFBBF24.toInt() else 0xFFB45309.toInt()
        val gaugeTime = if (resolvedDark) 0xFFFFFFFF.toInt() else 0xFF0B0D12.toInt()
        val blockedTitle = if (resolvedDark) 0xFFFEF3C7.toInt() else 0xFF78350F.toInt()
        val blockedReason = if (resolvedDark) 0xFFFCD34D.toInt() else 0xFF92400E.toInt()
        val blockedIconTint = if (resolvedDark) 0xFFFBBF24.toInt() else 0xFFD97706.toInt()
        val barTrack = when {
            isFemale && resolvedDark -> 0xFF211A36.toInt()
            isFemale -> 0xFFECE6F5.toInt()
            resolvedDark -> 0xFF1E222D.toInt()
            else -> 0xFFE3E8F0.toInt()
        }

        val gaugeTicksRes = if (size == WidgetSize.W2X2) {
            if (resolvedDark) R.drawable.ic_widget_gauge_dial_ticks_dark else R.drawable.ic_widget_gauge_dial_ticks_light
        } else {
            if (resolvedDark) R.drawable.ic_widget_gauge_ticks_dark else R.drawable.ic_widget_gauge_ticks_light
        }
        val beaconRes = if (resolvedDark) R.drawable.ic_widget_beacon_dot_dark else R.drawable.ic_widget_beacon_dot_light

        // Root card & blocked overlay
        views.setInt(R.id.widget_root, "setBackgroundResource", cardBgRes(size, resolvedDark, isFemale))
        views.setInt(R.id.widget_blocked_overlay, "setBackgroundResource", blockedOverlayBgRes(resolvedDark))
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
                views.setInt(R.id.widget_timer_panel, "setBackgroundResource", gaugeBgRes(resolvedDark))
            }
            WidgetSize.W4X1 -> {
                val hudRes = when {
                    isFemale && resolvedDark -> R.drawable.ic_widget_4x1_hud_bg_pink_dark
                    isFemale -> R.drawable.ic_widget_4x1_hud_bg_pink_light
                    resolvedDark -> R.drawable.ic_widget_4x1_hud_bg_dark
                    else -> R.drawable.ic_widget_4x1_hud_bg_light
                }
                val pillBg = pill4x1BgRes(resolvedDark, isFemale)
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
                views.setInt(R.id.widget_timer_panel, "setBackgroundResource", gaugeBgRes(resolvedDark))
                views.setTextColor(R.id.widget_gauge_sub, textSecondary)
                views.setTextColor(R.id.widget_timer_ms_text, gaugeTag)
            }
            WidgetSize.W2X2 -> {
                views.setTextColor(R.id.widget_app_title, textSecondary)
                views.setInt(R.id.widget_week_badge, "setBackgroundResource", pillMutedBgRes(resolvedDark, isFemale))
                views.setTextColor(R.id.widget_week_badge, textPrimary)
                views.setTextColor(R.id.widget_today_count, textPrimary)
                views.setTextColor(R.id.widget_footer_text, textStreak)
            }
            WidgetSize.W4X2 -> {
                val pillBg = pillMutedBgRes(resolvedDark, isFemale)
                views.setImageViewResource(
                    R.id.widget_top_plane_icon,
                    if (isFemale) R.drawable.ic_widget_excavator else R.drawable.ic_widget_plane
                )
                views.setInt(R.id.widget_top_plane_icon, "setColorFilter", craftIconTint(resolvedDark, isFemale))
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
                views.setInt(R.id.widget_timer_panel, "setBackgroundResource", gaugeBgRes(resolvedDark))
                views.setTextColor(R.id.widget_gauge_sub, textMuted)

                val trackTint = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    ColorStateList.valueOf(barTrack)
                } else {
                    null
                }
                val pinkTodayBarTint = if (isFemale && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    ColorStateList.valueOf(if (resolvedDark) 0xFFF4A8C7.toInt() else 0xFF7C3AED.toInt())
                } else {
                    null
                }
                val pinkPastBarTint = if (isFemale && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    ColorStateList.valueOf(if (resolvedDark) 0xFF6D48B8.toInt() else 0xFFA78BFA.toInt())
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
                    if (pinkTodayBarTint != null && pinkPastBarTint != null) {
                        views.setColorStateList(
                            barViewIds[i],
                            "setProgressTintList",
                            if (isToday) pinkTodayBarTint else pinkPastBarTint
                        )
                    } else if (!isFemale && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        views.setColorStateList(barViewIds[i], "setProgressTintList", null)
                    }
                }
            }
        }

        applyButtonIconTint(context, views, timerRunning, isPaused, resolvedDark, isFemale)
    }
}
