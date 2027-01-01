package com.example.domain

import androidx.compose.runtime.Immutable
import com.example.model.DurationReferenceGroup
import com.example.model.UserGender
import kotlin.math.abs

enum class DebriefTone {
    QUICK,
    BALANCED,
    EXTENDED,
    NEUTRAL
}

enum class DebriefStyle(val label: String) {
    TOWER("硬核塔台"),
    POETIC("诗意星空"),
    WARM("温暖治愈"),
    WITTY("幽默段子"),
    ZEN("哲学松弛"),
    CYBER("赛博电台"),
    WUXIA("古风侠客"),
    SPORTS("赛事解说")
}

@Immutable
data class FlightDebrief(
    val badge: String,
    val headline: String,
    val encouragement: String,
    val healthTip: String,
    val tone: DebriefTone,
    val formattedElapsed: String,
    val styleLabel: String = "",
    val groupInsight: String = "",
    val isDurationUnset: Boolean = false
)

/**
 * Generates diverse, lighthearted, encouraging, health-conscious debrief messages tailored to
 * the chosen [DurationReferenceGroup] and actual flight duration across 8 distinct persona styles.
 *
 * Shuffling via [seed] deterministically rotates through distinct styles and combines them with
 * varied, duration-appropriate health tips and live group comparison insights.
 */
object FlightDebriefEngine {

    fun evaluate(
        elapsedSeconds: Int,
        group: DurationReferenceGroup,
        nickname: String,
        seed: Int = 0,
        gender: UserGender = UserGender.MALE
    ): FlightDebrief = evaluateInternal(
        elapsedSeconds = elapsedSeconds.coerceAtLeast(0),
        isUnset = false,
        group = group,
        nickname = nickname,
        seed = seed,
        gender = gender
    )

    fun evaluateEntry(
        durationMinutes: Int?,
        group: DurationReferenceGroup,
        nickname: String,
        seed: Int = 0,
        gender: UserGender = UserGender.MALE
    ): FlightDebrief = if (durationMinutes == null) {
        evaluateInternal(
            elapsedSeconds = 0,
            isUnset = true,
            group = group,
            nickname = nickname,
            seed = seed,
            gender = gender
        )
    } else {
        evaluateInternal(
            elapsedSeconds = (durationMinutes.coerceAtLeast(0)) * 60,
            isUnset = false,
            group = group,
            nickname = nickname,
            seed = seed,
            gender = gender
        )
    }

    private fun evaluateInternal(
        elapsedSeconds: Int,
        isUnset: Boolean,
        group: DurationReferenceGroup,
        nickname: String,
        seed: Int,
        gender: UserGender
    ): FlightDebrief {
        val safeSeconds = elapsedSeconds.coerceAtLeast(0)
        val range = group.rangeFor(gender)
        val isFemale = gender == UserGender.FEMALE
        val isEnglish = DateTimeUtils.isEnglish
        val flavor = if (isEnglish) {
            if (isFemale) {
                FemaleFlightDebriefCatalogEn.groupFlavors[group]
                    ?: FemaleFlightDebriefCatalogEn.groupFlavors.getValue(DurationReferenceGroup.GLOBAL)
            } else {
                FlightDebriefCatalogEn.groupFlavors[group]
                    ?: FlightDebriefCatalogEn.groupFlavors.getValue(DurationReferenceGroup.GLOBAL)
            }
        } else if (isFemale) {
            FemaleFlightDebriefCatalog.groupFlavors[group]
                ?: FemaleFlightDebriefCatalog.groupFlavors.getValue(DurationReferenceGroup.GLOBAL)
        } else {
            FlightDebriefCatalog.groupFlavors[group]
                ?: FlightDebriefCatalog.groupFlavors.getValue(DurationReferenceGroup.GLOBAL)
        }
        val medianLowSec = range.medianMinMinutes * 60
        val medianHighExclusiveSec = (range.medianMaxMinutes + 1) * 60
        val typicalHighExclusiveSec = (range.typicalMaxMinutes + 1) * 60

        val (bucket, tone) = when {
            isUnset -> DebriefBucket.UNSET to DebriefTone.NEUTRAL
            safeSeconds < 60 -> DebriefBucket.SPRINT to DebriefTone.QUICK
            safeSeconds < medianLowSec -> DebriefBucket.SHORT to DebriefTone.QUICK
            safeSeconds < medianHighExclusiveSec -> DebriefBucket.MEDIAN to DebriefTone.BALANCED
            safeSeconds < typicalHighExclusiveSec -> DebriefBucket.RELAXED to DebriefTone.BALANCED
            safeSeconds < 30 * 60 -> DebriefBucket.LONG to DebriefTone.EXTENDED
            safeSeconds < 60 * 60 -> DebriefBucket.MARATHON to DebriefTone.EXTENDED
            else -> DebriefBucket.ULTRA to DebriefTone.EXTENDED
        }

        val pool = if (isEnglish) {
            if (isFemale) {
                FemaleFlightDebriefCatalogEn.templatesByBucket[bucket].orEmpty()
            } else {
                FlightDebriefCatalogEn.templatesByBucket[bucket].orEmpty()
            }
        } else if (isFemale) {
            FemaleFlightDebriefCatalog.templatesByBucket[bucket].orEmpty()
        } else {
            FlightDebriefCatalog.templatesByBucket[bucket].orEmpty()
        }
        val tipPool = if (isEnglish) {
            when (bucket) {
                DebriefBucket.UNSET -> if (isFemale) FemaleFlightDebriefCatalogEn.unsetTips else FlightDebriefCatalogEn.unsetTips
                DebriefBucket.SPRINT, DebriefBucket.SHORT -> if (isFemale) FemaleFlightDebriefCatalogEn.quickTips else FlightDebriefCatalogEn.quickTips
                DebriefBucket.MEDIAN, DebriefBucket.RELAXED -> if (isFemale) FemaleFlightDebriefCatalogEn.balancedTips else FlightDebriefCatalogEn.balancedTips
                DebriefBucket.LONG, DebriefBucket.MARATHON -> if (isFemale) FemaleFlightDebriefCatalogEn.extendedTips else FlightDebriefCatalogEn.extendedTips
                DebriefBucket.ULTRA -> if (isFemale) FemaleFlightDebriefCatalogEn.ultraTips else FlightDebriefCatalogEn.ultraTips
            }
        } else {
            when (bucket) {
                DebriefBucket.UNSET -> if (isFemale) FemaleFlightDebriefCatalog.unsetHealthTips else FlightDebriefCatalog.unsetHealthTips
                DebriefBucket.SPRINT, DebriefBucket.SHORT -> if (isFemale) FemaleFlightDebriefCatalog.quickHealthTips else FlightDebriefCatalog.quickHealthTips
                DebriefBucket.MEDIAN, DebriefBucket.RELAXED -> if (isFemale) FemaleFlightDebriefCatalog.balancedHealthTips else FlightDebriefCatalog.balancedHealthTips
                DebriefBucket.LONG, DebriefBucket.MARATHON, DebriefBucket.ULTRA -> if (isFemale) FemaleFlightDebriefCatalog.extendedHealthTips else FlightDebriefCatalog.extendedHealthTips
            }
        }

        val normalizedSeed = abs(seed.toLong())
        val baseOffset = abs(
            safeSeconds.toLong() * 31L +
                group.ordinal.toLong() * 17L +
                bucket.ordinal.toLong() * 13L
        )
        val templateIdx = if (pool.isEmpty()) 0 else ((baseOffset + normalizedSeed) % pool.size).toInt()
        val tipIdx = if (tipPool.isEmpty()) 0 else ((baseOffset * 3L + normalizedSeed * 5L) % tipPool.size).toInt()

        val chosen = pool[templateIdx]
        val formatted = if (isUnset) {
            if (isEnglish) "Not recorded" else "未记录"
        } else {
            formatElapsedReadable(safeSeconds)
        }
        val prefix = nickname.trim().takeIf { it.isNotEmpty() }?.let {
            if (isEnglish) "$it — " else "${it}，"
        } ?: ""
        val medianText = if (isEnglish) "${range.medianMinMinutes}–${range.medianMaxMinutes} min"
        else "${range.medianMinMinutes}–${range.medianMaxMinutes} 分钟"
        val typicalText = if (isEnglish) "${range.typicalMinMinutes}–${range.typicalMaxMinutes} min"
        else "${range.typicalMinMinutes}–${range.typicalMaxMinutes} 分钟"

        fun render(raw: String): String = raw
            .replace("{nick}", prefix)
            .replace("{elapsed}", formatted)
            .replace("{group}", flavor.shortName)
            .replace("{corridor}", flavor.corridor)
            .replace("{greeting}", flavor.greeting)
            .replace("{median}", medianText)
            .replace("{typical}", typicalText)

        val insight = buildGroupInsight(
            isEnglish = isEnglish,
            bucket = bucket,
            safeSeconds = safeSeconds,
            range = range,
            flavor = flavor,
            medianText = medianText,
            typicalText = typicalText,
            render = ::render
        )

        val resolvedStyleLabel = if (isEnglish) {
            if (isFemale) FemaleFlightDebriefCatalogEn.styleLabels[chosen.style] ?: chosen.style.name
            else FlightDebriefCatalogEn.styleLabels[chosen.style] ?: chosen.style.name
        } else if (isFemale) {
            FemaleFlightDebriefCatalog.styleLabels[chosen.style] ?: chosen.style.label
        } else {
            chosen.style.label
        }

        return FlightDebrief(
            badge = chosen.badge,
            headline = render(chosen.headline),
            encouragement = render(chosen.encouragement),
            healthTip = render(tipPool[tipIdx]),
            tone = tone,
            formattedElapsed = formatted,
            styleLabel = resolvedStyleLabel,
            groupInsight = insight,
            isDurationUnset = isUnset
        )
    }

    private fun buildGroupInsight(
        isEnglish: Boolean,
        bucket: DebriefBucket,
        safeSeconds: Int,
        range: com.example.model.ReferenceRange,
        flavor: GroupFlavor,
        medianText: String,
        typicalText: String,
        render: (String) -> String
    ): String {
        val approxMins = (safeSeconds + 30) / 60
        return if (isEnglish) {
            when (bucket) {
                DebriefBucket.UNSET ->
                    "${flavor.shortName} · ${flavor.corridor} (median $medianText)"
                DebriefBucket.SPRINT ->
                    "${flavor.shortName} median is $medianText — quick sub-minute reset"
                DebriefBucket.SHORT -> {
                    val diff = (range.medianMinMinutes - approxMins).coerceAtLeast(1)
                    "${flavor.shortName} median starts at ${range.medianMinMinutes} min — ~${diff} min quicker"
                }
                DebriefBucket.MEDIAN ->
                    "${flavor.shortName} · ${render(flavor.medianPraise)}"
                DebriefBucket.RELAXED -> {
                    val diff = (approxMins - range.medianMaxMinutes).coerceAtLeast(1)
                    "${flavor.shortName} · ~${diff} min past median, inside typical $typicalText"
                }
                DebriefBucket.LONG ->
                    "${flavor.shortName} · ${render(flavor.extendedNote)}"
                DebriefBucket.MARATHON ->
                    "${flavor.shortName} · Deep-range run past the $typicalText window — hydrate & pace well"
                DebriefBucket.ULTRA ->
                    "${flavor.shortName} · Ultra-extended session far beyond $typicalText — recovery comes first"
            }
        } else {
            when (bucket) {
                DebriefBucket.UNSET ->
                    "${flavor.shortName} · ${flavor.corridor}（中位 $medianText）"
                DebriefBucket.SPRINT ->
                    "${flavor.shortName}中位参考为 $medianText，本次属于 1 分钟内超短距解压"
                DebriefBucket.SHORT -> {
                    val diff = (range.medianMinMinutes - approxMins).coerceAtLeast(1)
                    "${flavor.shortName}中位下限为 ${range.medianMinMinutes} 分钟，本次略快约 $diff 分钟"
                }
                DebriefBucket.MEDIAN ->
                    "${flavor.shortName} · ${render(flavor.medianPraise)}"
                DebriefBucket.RELAXED -> {
                    val diff = (approxMins - range.medianMaxMinutes).coerceAtLeast(1)
                    "${flavor.shortName} · 超出中位上限约 $diff 分钟，仍在常见 $typicalText 内"
                }
                DebriefBucket.LONG, DebriefBucket.MARATHON, DebriefBucket.ULTRA ->
                    "${flavor.shortName} · ${render(flavor.extendedNote)}"
            }
        }
    }

    fun formatElapsedReadable(elapsedSeconds: Int): String {
        val safe = elapsedSeconds.coerceAtLeast(0)
        val hours = safe / 3600
        val mins = (safe % 3600) / 60
        val secs = safe % 60
        return if (DateTimeUtils.isEnglish) {
            when {
                hours > 0 && secs > 0 -> "${hours}h ${mins}m ${secs}s"
                hours > 0 && mins > 0 -> "${hours}h ${mins}m"
                hours > 0 -> "${hours}h"
                mins > 0 && secs > 0 -> "${mins} min ${secs} sec"
                mins > 0 -> "${mins} min"
                else -> "$secs sec"
            }
        } else {
            when {
                hours > 0 -> "${hours}小时${mins}分${secs}秒"
                mins > 0 && secs > 0 -> "${mins}分${secs}秒"
                mins > 0 -> "${mins}分钟"
                else -> "${secs}秒"
            }
        }
    }
}
