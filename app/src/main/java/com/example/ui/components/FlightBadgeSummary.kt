package com.example.ui.components

import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import com.example.R
import com.example.domain.FlightStatsCalculator
import com.example.model.FlightEntry

import com.example.model.UserGender

@Immutable
data class FlightBadgeTier(
    val level: Int,
    val minFlights: Int,
    @StringRes val titleRes: Int,
    @StringRes val subtitleRes: Int,
    @StringRes val femaleTitleRes: Int = titleRes,
    @StringRes val femaleSubtitleRes: Int = subtitleRes
) {
    @StringRes
    fun titleResFor(gender: UserGender): Int =
        if (gender == UserGender.FEMALE) femaleTitleRes else titleRes

    @StringRes
    fun subtitleResFor(gender: UserGender): Int =
        if (gender == UserGender.FEMALE) femaleSubtitleRes else subtitleRes
}

@Immutable
data class FlightBadgeSummary(
    val tier: FlightBadgeTier,
    val nextTier: FlightBadgeTier?,
    val totalFlights: Int,
    val longestCalmDays: Int,
    val favoriteCount: Int,
    val firstFlightMillis: Long?,
    val progressToNext: Float,
    val flightsToNext: Int
)

val FLIGHT_BADGE_TIERS: List<FlightBadgeTier> = listOf(
    FlightBadgeTier(
        level = 0,
        minFlights = 0,
        titleRes = R.string.star_badge_rank_0_title,
        subtitleRes = R.string.star_badge_rank_0_sub,
        femaleTitleRes = R.string.star_badge_rank_0_title_female,
        femaleSubtitleRes = R.string.star_badge_rank_0_sub_female
    ),
    FlightBadgeTier(
        level = 1,
        minFlights = 1,
        titleRes = R.string.star_badge_rank_1_title,
        subtitleRes = R.string.star_badge_rank_1_sub,
        femaleTitleRes = R.string.star_badge_rank_1_title_female,
        femaleSubtitleRes = R.string.star_badge_rank_1_sub_female
    ),
    FlightBadgeTier(
        level = 2,
        minFlights = 10,
        titleRes = R.string.star_badge_rank_2_title,
        subtitleRes = R.string.star_badge_rank_2_sub,
        femaleTitleRes = R.string.star_badge_rank_2_title_female,
        femaleSubtitleRes = R.string.star_badge_rank_2_sub_female
    ),
    FlightBadgeTier(
        level = 3,
        minFlights = 30,
        titleRes = R.string.star_badge_rank_3_title,
        subtitleRes = R.string.star_badge_rank_3_sub,
        femaleTitleRes = R.string.star_badge_rank_3_title_female,
        femaleSubtitleRes = R.string.star_badge_rank_3_sub_female
    ),
    FlightBadgeTier(
        level = 4,
        minFlights = 75,
        titleRes = R.string.star_badge_rank_4_title,
        subtitleRes = R.string.star_badge_rank_4_sub,
        femaleTitleRes = R.string.star_badge_rank_4_title_female,
        femaleSubtitleRes = R.string.star_badge_rank_4_sub_female
    ),
    FlightBadgeTier(
        level = 5,
        minFlights = 150,
        titleRes = R.string.star_badge_rank_5_title,
        subtitleRes = R.string.star_badge_rank_5_sub,
        femaleTitleRes = R.string.star_badge_rank_5_title_female,
        femaleSubtitleRes = R.string.star_badge_rank_5_sub_female
    )
)

/**
 * Pure summary computation for the long-press Night Star-Track flight badge dialog.
 * Strictly derives every metric from real on-device [entries].
 */
fun computeFlightBadgeSummary(
    entries: List<FlightEntry>,
    nowMillis: Long = System.currentTimeMillis()
): FlightBadgeSummary {
    val dashboard = FlightStatsCalculator.computeDashboard(entries, nowMillis)
    val totalFlights = dashboard.totalCount
    val longestCalmDays = dashboard.longestCalmDays
    val favoriteCount = entries.count { it.isFavorite }
    val firstFlightMillis = entries.minOfOrNull { it.occurredAtMillis }

    val tierIndex = FLIGHT_BADGE_TIERS.indexOfLast { totalFlights >= it.minFlights }.coerceAtLeast(0)
    val tier = FLIGHT_BADGE_TIERS[tierIndex]
    val nextTier = FLIGHT_BADGE_TIERS.getOrNull(tierIndex + 1)

    val progressToNext = if (nextTier == null) {
        1f
    } else {
        val span = (nextTier.minFlights - tier.minFlights).coerceAtLeast(1)
        ((totalFlights - tier.minFlights).toFloat() / span.toFloat()).coerceIn(0f, 1f)
    }
    val flightsToNext = if (nextTier == null) {
        0
    } else {
        (nextTier.minFlights - totalFlights).coerceAtLeast(0)
    }

    return FlightBadgeSummary(
        tier = tier,
        nextTier = nextTier,
        totalFlights = totalFlights,
        longestCalmDays = longestCalmDays,
        favoriteCount = favoriteCount,
        firstFlightMillis = firstFlightMillis,
        progressToNext = progressToNext,
        flightsToNext = flightsToNext
    )
}
