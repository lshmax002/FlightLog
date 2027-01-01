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
    val durationMillis: Long? = null,
    val mood: String? = null,
    val intensity: Int? = null,
    val note: String? = null,
    val isFavorite: Boolean = false,
    val hiddenFromRecent: Boolean = false
) {
    val moodTags: Set<MoodTag> = MoodTag.parseMultiple(mood)

    val moodTag: MoodTag?
        get() = moodTags.firstOrNull()

    val effectiveDurationMillis: Long?
        get() = durationMillis ?: durationMinutes?.let { it.toLong() * 60_000L }

    val endedAtMillis: Long
        get() = occurredAtMillis + (effectiveDurationMillis ?: 0L).coerceAtLeast(0L)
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
        private val BY_NAME: Map<String, MoodTag> = entries.associateBy { it.name }

        fun fromRaw(raw: String?): MoodTag? {
            if (raw.isNullOrBlank()) return null
            val trimmed = raw.trim()
            return BY_NAME[trimmed] ?: BY_NAME[trimmed.uppercase()]
        }

        fun parseMultiple(raw: String?): Set<MoodTag> {
            if (raw.isNullOrBlank()) return emptySet()
            if (',' !in raw) {
                return fromRaw(raw)?.let(::setOf) ?: emptySet()
            }
            val result = LinkedHashSet<MoodTag>(4)
            var start = 0
            while (start <= raw.length) {
                val comma = raw.indexOf(',', start)
                val end = if (comma == -1) raw.length else comma
                if (end > start) {
                    val token = raw.substring(start, end).trim()
                    if (token.isNotEmpty()) {
                        (BY_NAME[token] ?: BY_NAME[token.uppercase()])?.let(result::add)
                    }
                }
                if (comma == -1) break
                start = comma + 1
            }
            return if (result.isEmpty()) emptySet() else result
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
            entries.firstOrNull { it.name == raw } ?: SYSTEM
    }
}

enum class WidgetThemeMode {
    FOLLOW_SYSTEM,
    FOLLOW_APP,
    LIGHT,
    DARK;

    companion object {
        fun fromRaw(raw: String?): WidgetThemeMode =
            entries.firstOrNull { it.name == raw } ?: FOLLOW_APP
    }
}

enum class UserGender(
    @StringRes val labelRes: Int,
    @StringRes val roleLabelRes: Int
) {
    MALE(
        labelRes = R.string.gender_male,
        roleLabelRes = R.string.gender_male_role
    ),
    FEMALE(
        labelRes = R.string.gender_female,
        roleLabelRes = R.string.gender_female_role
    );

    companion object {
        fun fromRaw(raw: String?): UserGender {
            val normalized = raw?.trim()?.uppercase() ?: return MALE
            return entries.firstOrNull { it.name == normalized } ?: MALE
        }
    }
}

enum class AppLanguage(
    val code: String,
    val nativeLabel: String,
    val shortBadge: String,
    val locale: java.util.Locale
) {
    ZH_CN(
        code = "zh-CN",
        nativeLabel = "简体中文",
        shortBadge = "中",
        locale = java.util.Locale.SIMPLIFIED_CHINESE
    ),
    EN(
        code = "en",
        nativeLabel = "English",
        shortBadge = "EN",
        locale = java.util.Locale.ENGLISH
    );

    companion object {
        fun fromRaw(raw: String?): AppLanguage {
            if (raw.isNullOrBlank()) return ZH_CN
            val normalized = raw.trim().lowercase(java.util.Locale.ROOT)
            return when (normalized) {
                "en", "en-us", "en_us", "english" -> EN
                else -> ZH_CN
            }
        }
    }
}

@Immutable
data class ReferenceRange(
    val typicalMinMinutes: Int,
    val typicalMaxMinutes: Int,
    val medianMinMinutes: Int,
    val medianMaxMinutes: Int
)

enum class DurationReferenceGroup(
    @StringRes val labelRes: Int,
    @StringRes val noteRes: Int,
    val typicalMinMinutes: Int,
    val typicalMaxMinutes: Int,
    val medianMinMinutes: Int,
    val medianMaxMinutes: Int,
    @StringRes val femaleNoteRes: Int,
    val femaleTypicalMinMinutes: Int,
    val femaleTypicalMaxMinutes: Int,
    val femaleMedianMinMinutes: Int,
    val femaleMedianMaxMinutes: Int
) {
    GLOBAL(
        labelRes = R.string.ref_group_global,
        noteRes = R.string.ref_group_global_note,
        typicalMinMinutes = 4,
        typicalMaxMinutes = 15,
        medianMinMinutes = 4,
        medianMaxMinutes = 7,
        femaleNoteRes = R.string.ref_group_global_note_female,
        femaleTypicalMinMinutes = 4,
        femaleTypicalMaxMinutes = 20,
        femaleMedianMinMinutes = 7,
        femaleMedianMaxMinutes = 11
    ),
    ASIAN(
        labelRes = R.string.ref_group_asian,
        noteRes = R.string.ref_group_asian_note,
        typicalMinMinutes = 3,
        typicalMaxMinutes = 12,
        medianMinMinutes = 3,
        medianMaxMinutes = 11,
        femaleNoteRes = R.string.ref_group_asian_note_female,
        femaleTypicalMinMinutes = 3,
        femaleTypicalMaxMinutes = 18,
        femaleMedianMinMinutes = 6,
        femaleMedianMaxMinutes = 12
    ),
    EUROPEAN_AMERICAN(
        labelRes = R.string.ref_group_euro_american,
        noteRes = R.string.ref_group_euro_american_note,
        typicalMinMinutes = 4,
        typicalMaxMinutes = 15,
        medianMinMinutes = 5,
        medianMaxMinutes = 13,
        femaleNoteRes = R.string.ref_group_euro_american_note_female,
        femaleTypicalMinMinutes = 5,
        femaleTypicalMaxMinutes = 22,
        femaleMedianMinMinutes = 8,
        femaleMedianMaxMinutes = 14
    ),
    AFRICAN(
        labelRes = R.string.ref_group_african,
        noteRes = R.string.ref_group_african_note,
        typicalMinMinutes = 5,
        typicalMaxMinutes = 15,
        medianMinMinutes = 6,
        medianMaxMinutes = 13,
        femaleNoteRes = R.string.ref_group_african_note_female,
        femaleTypicalMinMinutes = 5,
        femaleTypicalMaxMinutes = 24,
        femaleMedianMinMinutes = 8,
        femaleMedianMaxMinutes = 15
    ),
    LATIN_AMERICAN(
        labelRes = R.string.ref_group_latin_american,
        noteRes = R.string.ref_group_latin_american_note,
        typicalMinMinutes = 5,
        typicalMaxMinutes = 18,
        medianMinMinutes = 6,
        medianMaxMinutes = 15,
        femaleNoteRes = R.string.ref_group_latin_american_note_female,
        femaleTypicalMinMinutes = 6,
        femaleTypicalMaxMinutes = 25,
        femaleMedianMinMinutes = 9,
        femaleMedianMaxMinutes = 16
    ),
    MIDDLE_EAST_SOUTH_ASIA(
        labelRes = R.string.ref_group_me_sa,
        noteRes = R.string.ref_group_me_sa_note,
        typicalMinMinutes = 3,
        typicalMaxMinutes = 12,
        medianMinMinutes = 3,
        medianMaxMinutes = 10,
        femaleNoteRes = R.string.ref_group_me_sa_note_female,
        femaleTypicalMinMinutes = 3,
        femaleTypicalMaxMinutes = 17,
        femaleMedianMinMinutes = 6,
        femaleMedianMaxMinutes = 11
    );

    fun rangeFor(gender: UserGender): ReferenceRange = when (gender) {
        UserGender.MALE -> ReferenceRange(
            typicalMinMinutes = typicalMinMinutes,
            typicalMaxMinutes = typicalMaxMinutes,
            medianMinMinutes = medianMinMinutes,
            medianMaxMinutes = medianMaxMinutes
        )
        UserGender.FEMALE -> ReferenceRange(
            typicalMinMinutes = femaleTypicalMinMinutes,
            typicalMaxMinutes = femaleTypicalMaxMinutes,
            medianMinMinutes = femaleMedianMinMinutes,
            medianMaxMinutes = femaleMedianMaxMinutes
        )
    }

    @StringRes
    fun noteResFor(gender: UserGender): Int = when (gender) {
        UserGender.MALE -> noteRes
        UserGender.FEMALE -> femaleNoteRes
    }

    companion object {
        fun fromRaw(raw: String?): DurationReferenceGroup =
            entries.firstOrNull { it.name == raw } ?: GLOBAL
    }
}

@Immutable
data class UserPreferences(
    val loaded: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val weeklyGoal: Int = 0, // 0 = unset
    val quietGoalDays: Int = 0, // 0 = unset
    val screenSecure: Boolean = false, // Default OFF; users can enable in Settings
    val widgetHideNumbers: Boolean = false,
    val widgetThemeMode: WidgetThemeMode = WidgetThemeMode.FOLLOW_APP,
    val pinEnabled: Boolean = false,
    val pinHash: String = "",
    val pinSalt: String = "",
    val nickname: String = "",
    val hasCompletedOnboarding: Boolean = false,
    val referenceGroup: DurationReferenceGroup = DurationReferenceGroup.GLOBAL,
    val keepStartFixed: Boolean = true,
    val soundEffectsEnabled: Boolean = true,
    val gender: UserGender = UserGender.MALE,
    val language: AppLanguage = AppLanguage.ZH_CN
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
    val isFavorite: Boolean = false,
    val durationMillis: Long? = null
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
    val durationMinutes: Int,
    val elapsedMillis: Long = elapsedSeconds.toLong() * 1_000L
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
