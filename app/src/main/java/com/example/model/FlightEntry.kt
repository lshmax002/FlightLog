package com.example.model

import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.R
import com.example.ui.components.AppIcons

@Immutable
data class FlightEntry(
    val id: String = "",
    val occurredAtMillis: Long = System.currentTimeMillis(),
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis(),
    val durationMinutes: Int? = null,
    val mood: String? = null,
    val intensity: Int? = null,
    val note: String? = null,
    val isFavorite: Boolean = false
) {
    val moodTag: MoodTag?
        get() = moodTags.firstOrNull()

    val moodTags: Set<MoodTag>
        get() = MoodTag.parseMultiple(mood)
}

enum class MoodTag(
    @StringRes val labelRes: Int
) {
    RELAXED(R.string.mood_relaxed),
    CALM(R.string.mood_calm),
    RELIEF(R.string.mood_relief),
    TIRED(R.string.mood_tired),
    IMPULSIVE(R.string.mood_impulsive),
    FOCUSED(R.string.mood_focused);

    val icon: ImageVector
        get() = when (this) {
            RELAXED -> AppIcons.Spa
            CALM -> AppIcons.SelfImprovement
            RELIEF -> AppIcons.Waves
            TIRED -> AppIcons.NightsStay
            IMPULSIVE -> AppIcons.Bolt
            FOCUSED -> AppIcons.CenterFocusStrong
        }

    companion object {
        fun fromRaw(raw: String?): MoodTag? {
            if (raw.isNullOrBlank()) return null
            return entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) }
        }

        fun parseMultiple(raw: String?): Set<MoodTag> {
            if (raw.isNullOrBlank()) return emptySet()
            return raw.split(",")
                .mapNotNull { name -> entries.firstOrNull { it.name.equals(name.trim(), ignoreCase = true) } }
                .toSet()
        }

        fun toRaw(tags: Set<MoodTag>): String? {
            if (tags.isEmpty()) return null
            return tags.joinToString(",") { it.name }
        }
    }
}

enum class ThemeMode {
    DARK,
    LIGHT,
    SYSTEM;

    companion object {
        fun fromRaw(raw: String?): ThemeMode =
            entries.firstOrNull { it.name == raw } ?: DARK
    }
}

enum class DurationReferenceGroup(
    @StringRes val labelRes: Int,
    @StringRes val noteRes: Int,
    val typicalMinMinutes: Int,
    val typicalMaxMinutes: Int,
    val medianMinMinutes: Int,
    val medianMaxMinutes: Int
) {
    GLOBAL(
        labelRes = R.string.ref_group_global,
        noteRes = R.string.ref_group_global_note,
        typicalMinMinutes = 4,
        typicalMaxMinutes = 15,
        medianMinMinutes = 4,
        medianMaxMinutes = 7
    ),
    ASIAN(
        labelRes = R.string.ref_group_asian,
        noteRes = R.string.ref_group_asian_note,
        typicalMinMinutes = 3,
        typicalMaxMinutes = 12,
        medianMinMinutes = 3,
        medianMaxMinutes = 11
    ),
    EUROPEAN_AMERICAN(
        labelRes = R.string.ref_group_euro_american,
        noteRes = R.string.ref_group_euro_american_note,
        typicalMinMinutes = 4,
        typicalMaxMinutes = 15,
        medianMinMinutes = 5,
        medianMaxMinutes = 13
    ),
    AFRICAN(
        labelRes = R.string.ref_group_african,
        noteRes = R.string.ref_group_african_note,
        typicalMinMinutes = 5,
        typicalMaxMinutes = 15,
        medianMinMinutes = 6,
        medianMaxMinutes = 13
    ),
    LATIN_AMERICAN(
        labelRes = R.string.ref_group_latin_american,
        noteRes = R.string.ref_group_latin_american_note,
        typicalMinMinutes = 5,
        typicalMaxMinutes = 18,
        medianMinMinutes = 6,
        medianMaxMinutes = 15
    ),
    MIDDLE_EAST_SOUTH_ASIA(
        labelRes = R.string.ref_group_me_sa,
        noteRes = R.string.ref_group_me_sa_note,
        typicalMinMinutes = 3,
        typicalMaxMinutes = 12,
        medianMinMinutes = 3,
        medianMaxMinutes = 10
    );

    companion object {
        fun fromRaw(raw: String?): DurationReferenceGroup =
            entries.firstOrNull { it.name == raw } ?: GLOBAL
    }
}

@Immutable
data class UserPreferences(
    val loaded: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.DARK,
    val weeklyGoal: Int = 0, // 0 = unset
    val quietGoalDays: Int = 0, // 0 = unset
    val screenSecure: Boolean = true, // Default ON to block screenshots & recents preview
    val widgetHideNumbers: Boolean = false,
    val pinEnabled: Boolean = false,
    val pinHash: String = "",
    val pinSalt: String = "",
    val nickname: String = "",
    val hasCompletedOnboarding: Boolean = false,
    val referenceGroup: DurationReferenceGroup = DurationReferenceGroup.GLOBAL,
    val keepStartFixed: Boolean = true
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class HistoryRangeFilter(@StringRes val labelRes: Int) {
    ALL(R.string.history_filter_all),
    WEEK(R.string.history_filter_week),
    MONTH(R.string.history_filter_month)
}

enum class TrendPeriodMode(@StringRes val labelRes: Int) {
    WEEK(R.string.trends_mode_week),
    MONTH(R.string.trends_mode_month)
}

@Immutable
data class EntryDraft(
    val occurredAtMillis: Long,
    val useServerTimestamp: Boolean = false,
    val durationMinutes: Int? = null,
    val moods: Set<MoodTag> = emptySet(),
    val intensity: Int? = null,
    val note: String? = null,
    val isFavorite: Boolean = false
) {
    val mood: MoodTag? get() = moods.firstOrNull()

    constructor(
        occurredAtMillis: Long,
        useServerTimestamp: Boolean = false,
        durationMinutes: Int? = null,
        mood: MoodTag?,
        intensity: Int? = null,
        note: String? = null,
        isFavorite: Boolean = false
    ) : this(
        occurredAtMillis = occurredAtMillis,
        useServerTimestamp = useServerTimestamp,
        durationMinutes = durationMinutes,
        moods = if (mood != null) setOf(mood) else emptySet(),
        intensity = intensity,
        note = note,
        isFavorite = isFavorite
    )
}

sealed interface BatchFieldUpdate<out T> {
    data object Unchanged : BatchFieldUpdate<Nothing>
    data class Set<T>(val value: T) : BatchFieldUpdate<T>
}

@Immutable
data class BatchEntryUpdate(
    val mood: BatchFieldUpdate<Set<MoodTag>> = BatchFieldUpdate.Unchanged,
    val intensity: BatchFieldUpdate<Int?> = BatchFieldUpdate.Unchanged,
    val isFavorite: BatchFieldUpdate<Boolean> = BatchFieldUpdate.Unchanged,
    val note: BatchFieldUpdate<String?> = BatchFieldUpdate.Unchanged
) {
    val hasAnyChange: Boolean
        get() = mood !is BatchFieldUpdate.Unchanged ||
            intensity !is BatchFieldUpdate.Unchanged ||
            isFavorite !is BatchFieldUpdate.Unchanged ||
            note !is BatchFieldUpdate.Unchanged
}

@Immutable
data class StopwatchResult(
    val elapsedSeconds: Int,
    val durationMinutes: Int
)

object EntryConstraints {
    const val MIN_DURATION_MINUTES = 0
    const val MAX_DURATION_MINUTES = 1440
    const val MIN_INTENSITY = 1
    const val MAX_INTENSITY = 5
    const val MAX_NOTE_LENGTH = 300
    const val MAX_NICKNAME_LENGTH = 16
    const val MAX_WEEKLY_GOAL = 35
    const val MAX_QUIET_GOAL_DAYS = 365
    const val PIN_LENGTH = 6
}
