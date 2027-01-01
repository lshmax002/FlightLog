package com.example

import android.content.pm.PackageManager
import com.example.data.ApkShareHelper
import com.example.domain.DateTimeUtils
import com.example.domain.FemaleFlightDebriefCatalog
import com.example.domain.FemaleFlightDebriefCatalogEn
import com.example.domain.FlightDebriefCatalogEn
import com.example.domain.FlightDebriefEngine
import com.example.model.AppLanguage
import com.example.model.DurationReferenceGroup
import com.example.model.FlightEntry
import com.example.model.MoodTag
import com.example.model.UserGender
import com.example.ui.components.FLIGHT_BADGE_TIERS
import com.example.ui.components.WeeklyGoalZone
import com.example.ui.components.computeFlightBadgeSummary
import com.example.ui.components.computeInitialEditorWindow
import com.example.ui.components.hasEntryEditorUnsavedContent
import com.example.ui.components.resolveWeeklyGoalZone
import com.example.util.AppIconSwitcher
import com.example.util.OemCompat
import com.example.util.OemFamily
import com.example.widget.FlightWidgetUpdater
import com.example.widget.WidgetSize
import org.junit.Assert.*
import org.junit.Test

/**
 * Example local unit test, which will execute on the development machine (host).
 *
 * See [testing documentation](http://d.android.com/tools/testing).
 */
class ExampleUnitTest {
  @Test
  fun addition_isCorrect() {
    assertEquals(4, 2 + 2)
  }

  @Test
  fun widgetSilentTime_formatsSecondsMinutesHoursWithHourMax() {
    assertEquals("0秒", FlightWidgetUpdater.formatSilentTime(-5_000L))
    assertEquals("0秒", FlightWidgetUpdater.formatSilentTime(0L))
    assertEquals("1秒", FlightWidgetUpdater.formatSilentTime(1_000L))
    assertEquals("59秒", FlightWidgetUpdater.formatSilentTime(59_999L))
    assertEquals("1分钟", FlightWidgetUpdater.formatSilentTime(60_000L))
    assertEquals("1分钟", FlightWidgetUpdater.formatSilentTime(119_999L))
    assertEquals("59分钟", FlightWidgetUpdater.formatSilentTime(3_599_999L))
    assertEquals("1小时", FlightWidgetUpdater.formatSilentTime(3_600_000L))
    assertEquals("2小时", FlightWidgetUpdater.formatSilentTime(7_200_000L))
    assertEquals("24小时", FlightWidgetUpdater.formatSilentTime(86_400_000L))
    assertEquals("75小时", FlightWidgetUpdater.formatSilentTime(75L * 3_600_000L))
  }

  @Test
  fun allWidgets_useCircularTakeoffButton() {
    assertTrue(WidgetSize.entries.all { it.isCircularButton })
  }

  @Test
  fun entryEditorUnsavedContent_detectsNewAndModifiedFieldsAccurately() {
    val start = 1_700_000_000_000L
    // Untouched blank new entry -> false (shows 2 options: continue / discard)
    assertFalse(
      hasEntryEditorUnsavedContent(
        fromStopwatch = false,
        initialStartMillis = start,
        currentStartMillis = start,
        initialEndMillis = start,
        currentEndMillis = start,
        initialDurationText = "",
        currentDurationText = "   ",
        initialMoods = emptySet(),
        currentMoods = emptySet(),
        initialIntensity = null,
        currentIntensity = null,
        initialNote = "",
        currentNote = "  \n ",
        initialFavorite = false,
        currentFavorite = false
      )
    )
    // Stopwatch entry is always unsaved new content -> true (shows 3 options)
    assertTrue(
      hasEntryEditorUnsavedContent(
        fromStopwatch = true,
        initialStartMillis = start,
        currentStartMillis = start,
        initialEndMillis = start,
        currentEndMillis = start,
        initialDurationText = "5",
        currentDurationText = "5",
        initialMoods = emptySet(),
        currentMoods = emptySet(),
        initialIntensity = null,
        currentIntensity = null,
        initialNote = "",
        currentNote = "",
        initialFavorite = false,
        currentFavorite = false
      )
    )
    // Any single changed field triggers true
    val firstMood = MoodTag.entries.first()
    assertTrue(
      hasEntryEditorUnsavedContent(
        fromStopwatch = false,
        initialStartMillis = start,
        currentStartMillis = start + 60_000L,
        initialEndMillis = start,
        currentEndMillis = start,
        initialDurationText = "",
        currentDurationText = "",
        initialMoods = emptySet(),
        currentMoods = emptySet(),
        initialIntensity = null,
        currentIntensity = null,
        initialNote = "",
        currentNote = "",
        initialFavorite = false,
        currentFavorite = false
      )
    )
    assertTrue(
      hasEntryEditorUnsavedContent(
        fromStopwatch = false,
        initialStartMillis = start,
        currentStartMillis = start,
        initialEndMillis = start,
        currentEndMillis = start,
        initialDurationText = "",
        currentDurationText = "15",
        initialMoods = emptySet(),
        currentMoods = emptySet(),
        initialIntensity = null,
        currentIntensity = null,
        initialNote = "",
        currentNote = "",
        initialFavorite = false,
        currentFavorite = false
      )
    )
    assertTrue(
      hasEntryEditorUnsavedContent(
        fromStopwatch = false,
        initialStartMillis = start,
        currentStartMillis = start,
        initialEndMillis = start,
        currentEndMillis = start,
        initialDurationText = "",
        currentDurationText = "",
        initialMoods = emptySet(),
        currentMoods = setOf(firstMood),
        initialIntensity = null,
        currentIntensity = null,
        initialNote = "",
        currentNote = "",
        initialFavorite = false,
        currentFavorite = false
      )
    )
    assertTrue(
      hasEntryEditorUnsavedContent(
        fromStopwatch = false,
        initialStartMillis = start,
        currentStartMillis = start,
        initialEndMillis = start,
        currentEndMillis = start,
        initialDurationText = "",
        currentDurationText = "",
        initialMoods = emptySet(),
        currentMoods = emptySet(),
        initialIntensity = null,
        currentIntensity = 4,
        initialNote = "",
        currentNote = "",
        initialFavorite = false,
        currentFavorite = false
      )
    )
    assertTrue(
      hasEntryEditorUnsavedContent(
        fromStopwatch = false,
        initialStartMillis = start,
        currentStartMillis = start,
        initialEndMillis = start,
        currentEndMillis = start,
        initialDurationText = "",
        currentDurationText = "",
        initialMoods = emptySet(),
        currentMoods = emptySet(),
        initialIntensity = null,
        currentIntensity = null,
        initialNote = "old",
        currentNote = "new",
        initialFavorite = false,
        currentFavorite = false
      )
    )
    assertTrue(
      hasEntryEditorUnsavedContent(
        fromStopwatch = false,
        initialStartMillis = start,
        currentStartMillis = start,
        initialEndMillis = start,
        currentEndMillis = start,
        initialDurationText = "",
        currentDurationText = "",
        initialMoods = emptySet(),
        currentMoods = emptySet(),
        initialIntensity = null,
        currentIntensity = null,
        initialNote = "",
        currentNote = "",
        initialFavorite = false,
        currentFavorite = true
      )
    )
  }

  @Test
  fun oemCompat_classifiesMajorOemsAndHarmonyOs() {
    assertEquals(OemFamily.VIVO, OemCompat.classifyOem("vivo", "vivo", false))
    assertEquals(OemFamily.VIVO, OemCompat.classifyOem("vivo", "iQOO", false))
    assertEquals(OemFamily.XIAOMI, OemCompat.classifyOem("Xiaomi", "Redmi", false))
    assertEquals(OemFamily.XIAOMI, OemCompat.classifyOem("Xiaomi", "POCO", false))
    assertEquals(OemFamily.HUAWEI_HARMONY, OemCompat.classifyOem("HUAWEI", "HUAWEI", true))
    assertEquals(OemFamily.HUAWEI_HARMONY, OemCompat.classifyOem("HUAWEI", "HUAWEI", false))
    assertEquals(OemFamily.HUAWEI_HARMONY, OemCompat.classifyOem("TDTech", "TDTech", true))
    assertEquals(OemFamily.HONOR, OemCompat.classifyOem("HONOR", "HONOR", false))
    assertEquals(OemFamily.OTHER, OemCompat.classifyOem("Google", "google", false))
    assertTrue(OemFamily.VIVO.mayBlockPinWidget)
    assertTrue(OemFamily.XIAOMI.mayBlockPinWidget)
    assertTrue(OemFamily.HUAWEI_HARMONY.mayBlockPinWidget)
    assertTrue(OemFamily.HONOR.mayBlockPinWidget)
    assertFalse(OemFamily.OTHER.mayBlockPinWidget)
  }

  @Test
  fun apkShareHelper_buildsAsciiSafeExportFileNames() {
    assertEquals("HangJi_v9.0.apk", ApkShareHelper.buildExportFileName("9.0", isSplit = false))
    assertEquals("HangJi_v9.0_bundle.zip", ApkShareHelper.buildExportFileName("9.0", isSplit = true))
    assertEquals("HangJi_v9.1_beta.apk", ApkShareHelper.buildExportFileName(" 9.1 beta ", isSplit = false))
    assertEquals("HangJi_v1.0.apk", ApkShareHelper.buildExportFileName("...", isSplit = false))
  }

  @Test
  fun computeInitialEditorWindow_placesStopwatchStartInPast() {
    val now = 1_700_000_600_000L
    val (swStart, swEnd, swDur) = computeInitialEditorWindow(
      editingOccurredAtMillis = null,
      editingDurationMinutes = null,
      prefilledDurationMinutes = 5,
      fromStopwatch = true,
      stopwatchElapsedSeconds = 300,
      nowMillis = now
    )
    assertEquals(now - 300_000L, swStart)
    assertEquals(now, swEnd)
    assertEquals(5, swDur)

    val (editStart, editEnd, editDur) = computeInitialEditorWindow(
      editingOccurredAtMillis = 1_000_000L,
      editingDurationMinutes = 10,
      prefilledDurationMinutes = null,
      fromStopwatch = false,
      stopwatchElapsedSeconds = null,
      nowMillis = now
    )
    assertEquals(1_000_000L, editStart)
    assertEquals(1_600_000L, editEnd)
    assertEquals(10, editDur)

    val (manualStart, manualEnd, manualDur) = computeInitialEditorWindow(
      editingOccurredAtMillis = null,
      editingDurationMinutes = null,
      prefilledDurationMinutes = null,
      fromStopwatch = false,
      stopwatchElapsedSeconds = null,
      nowMillis = now
    )
    assertEquals(now, manualStart)
    assertEquals(now, manualEnd)
    assertNull(manualDur)
  }

  @Test
  fun resolveWeeklyGoalZone_mapsUnderReachedAndOverAccurately() {
    assertEquals(WeeklyGoalZone.UNDER, resolveWeeklyGoalZone(weekCount = 0, weeklyGoal = 5))
    assertEquals(WeeklyGoalZone.UNDER, resolveWeeklyGoalZone(weekCount = 4, weeklyGoal = 5))
    assertEquals(WeeklyGoalZone.REACHED, resolveWeeklyGoalZone(weekCount = 5, weeklyGoal = 5))
    assertEquals(WeeklyGoalZone.OVER, resolveWeeklyGoalZone(weekCount = 6, weeklyGoal = 5))
    assertEquals(WeeklyGoalZone.UNDER, resolveWeeklyGoalZone(weekCount = 3, weeklyGoal = 0))
  }

  @Test
  fun computeFlightBadgeSummary_computesTiersAndRealMetricsAccurately() {
    val dayMs = 86_400_000L
    val now = 1_750_000_000_000L

    // Empty state -> Level 0, next tier 1
    val empty = computeFlightBadgeSummary(emptyList(), nowMillis = now)
    assertEquals(0, empty.tier.level)
    assertEquals(1, empty.nextTier?.level)
    assertEquals(0, empty.totalFlights)
    assertEquals(0, empty.longestCalmDays)
    assertEquals(0, empty.favoriteCount)
    assertNull(empty.firstFlightMillis)
    assertEquals(0f, empty.progressToNext, 0.001f)
    assertEquals(1, empty.flightsToNext)

    // 1 flight -> Level 1, next tier 2 (needs 10)
    val oneEntry = listOf(
      FlightEntry(id = "e1", occurredAtMillis = now - 2 * dayMs, isFavorite = true)
    )
    val one = computeFlightBadgeSummary(oneEntry, nowMillis = now)
    assertEquals(1, one.tier.level)
    assertEquals(2, one.nextTier?.level)
    assertEquals(1, one.totalFlights)
    assertEquals(1, one.favoriteCount)
    assertEquals(now - 2 * dayMs, one.firstFlightMillis)
    assertEquals(9, one.flightsToNext)
    assertEquals(0f, one.progressToNext, 0.001f)

    // 10 flights -> Level 2, earliest timestamp & favorite count accurate
    val tenEntries = (0 until 10).map { idx ->
      FlightEntry(
        id = "t$idx",
        occurredAtMillis = now - idx * dayMs,
        isFavorite = idx % 3 == 0
      )
    }
    val ten = computeFlightBadgeSummary(tenEntries, nowMillis = now)
    assertEquals(2, ten.tier.level)
    assertEquals(3, ten.nextTier?.level)
    assertEquals(10, ten.totalFlights)
    assertEquals(4, ten.favoriteCount)
    assertEquals(now - 9 * dayMs, ten.firstFlightMillis)
    assertEquals(20, ten.flightsToNext)

    // 155 flights -> Max level 5, nextTier null, progress clamped to 1f
    val maxEntries = (0 until 155).map { idx ->
      FlightEntry(id = "m$idx", occurredAtMillis = now - idx * dayMs)
    }
    val max = computeFlightBadgeSummary(maxEntries, nowMillis = now)
    assertEquals(5, max.tier.level)
    assertNull(max.nextTier)
    assertEquals(1f, max.progressToNext, 0.001f)
    assertEquals(0, max.flightsToNext)
  }

  @Test
  fun userGender_defaultsToMaleAndParsesFemale() {
    assertEquals(UserGender.MALE, UserGender.fromRaw(null))
    assertEquals(UserGender.MALE, UserGender.fromRaw(""))
    assertEquals(UserGender.MALE, UserGender.fromRaw("UNKNOWN"))
    assertEquals(UserGender.MALE, UserGender.fromRaw("MALE"))
    assertEquals(UserGender.FEMALE, UserGender.fromRaw("FEMALE"))
    assertEquals(UserGender.FEMALE, UserGender.fromRaw("female"))
  }

  @Test
  fun durationReferenceGroups_haveValidDistinctFemaleRanges() {
    for (group in DurationReferenceGroup.entries) {
      val male = group.rangeFor(UserGender.MALE)
      val female = group.rangeFor(UserGender.FEMALE)
      assertTrue("${group.name} female typicalMin <= medianMin", female.typicalMinMinutes <= female.medianMinMinutes)
      assertTrue("${group.name} female medianMin <= medianMax", female.medianMinMinutes <= female.medianMaxMinutes)
      assertTrue("${group.name} female medianMax <= typicalMax", female.medianMaxMinutes <= female.typicalMaxMinutes)
      assertNotEquals("${group.name} female range should differ from male", male, female)
      assertNotEquals("${group.name} female noteRes should differ from male", group.noteResFor(UserGender.MALE), group.noteResFor(UserGender.FEMALE))
    }
  }

  @Test
  fun flightDebriefEngine_generatesAll64FemaleMinerTemplatesCleanly() {
    val sampleSeconds = intArrayOf(30, 120, 300, 480, 720, 1_080, 1_500, 2_400)
    val allowedStyles = FemaleFlightDebriefCatalog.styleLabels.values.toSet()
    for (sec in sampleSeconds) {
      val seenHeadlines = mutableSetOf<String>()
      for (seed in 0 until 8) {
        val result = FlightDebriefEngine.evaluate(
          elapsedSeconds = sec,
          group = DurationReferenceGroup.GLOBAL,
          nickname = "星澜",
          seed = seed,
          gender = UserGender.FEMALE
        )
        assertTrue("Non-blank headline for $sec/$seed", result.headline.isNotBlank())
        assertTrue("Non-blank encouragement for $sec/$seed", result.encouragement.isNotBlank())
        assertTrue("Non-blank healthTip for $sec/$seed", result.healthTip.isNotBlank())
        assertTrue("Style label '${result.styleLabel}' must be female style", result.styleLabel in allowedStyles)
        assertFalse("Unresolved placeholder in headline: ${result.headline}", result.headline.contains("{"))
        assertFalse("Unresolved placeholder in encouragement: ${result.encouragement}", result.encouragement.contains("{"))
        seenHeadlines.add(result.headline)
      }
      assertTrue("Expected diverse headlines for $sec sec bucket, got ${seenHeadlines.size}", seenHeadlines.size >= 6)
    }
  }

  @Test
  fun flightDebriefEngine_generatesAllEnglishNativeTemplatesCleanlyAndDefaultsToZhCn() {
    assertEquals(AppLanguage.ZH_CN, AppLanguage.fromRaw(null))
    assertEquals(AppLanguage.ZH_CN, AppLanguage.fromRaw("fr"))
    assertEquals(AppLanguage.EN, AppLanguage.fromRaw("en"))

    val hanRegex = Regex("[\\p{IsHan}]")
    // Covers UNSET (null), SPRINT, SHORT, MEDIAN, RELAXED, LONG, MARATHON, ULTRA
    val durationsMinutes = listOf<Int?>(null, 0, 2, 6, 12, 22, 42, 75)
    try {
      DateTimeUtils.setLanguage(AppLanguage.EN)
      for (gender in listOf(UserGender.MALE, UserGender.FEMALE)) {
        val allowedStyles = if (gender == UserGender.FEMALE) {
          FemaleFlightDebriefCatalogEn.styleLabels.values.toSet()
        } else {
          FlightDebriefCatalogEn.styleLabels.values.toSet()
        }
        assertEquals(8, allowedStyles.size)
        for (mins in durationsMinutes) {
          val seenStyles = mutableSetOf<String>()
          val seenHeadlines = mutableSetOf<String>()
          for (seed in 0 until 8) {
            val result = if (mins == 0) {
              FlightDebriefEngine.evaluate(35, DurationReferenceGroup.GLOBAL, "Alex", seed, gender)
            } else {
              FlightDebriefEngine.evaluateEntry(mins, DurationReferenceGroup.GLOBAL, "Alex", seed, gender)
            }
            assertFalse("Placeholder in headline: ${result.headline}", result.headline.contains("{"))
            assertFalse("Placeholder in encouragement: ${result.encouragement}", result.encouragement.contains("{"))
            assertFalse("Placeholder in tip: ${result.healthTip}", result.healthTip.contains("{"))
            assertFalse("Placeholder in insight: ${result.groupInsight}", result.groupInsight.contains("{"))
            assertFalse("Chinese text leaked into English debrief: ${result.headline}", hanRegex.containsMatchIn(result.headline))
            assertFalse("Chinese text leaked into English encouragement: ${result.encouragement}", hanRegex.containsMatchIn(result.encouragement))
            assertFalse("Chinese text leaked into English tip: ${result.healthTip}", hanRegex.containsMatchIn(result.healthTip))
            assertFalse("Chinese text leaked into English insight: ${result.groupInsight}", hanRegex.containsMatchIn(result.groupInsight))
            assertTrue("Unexpected style label '${result.styleLabel}' for $gender", result.styleLabel in allowedStyles)
            seenStyles.add(result.styleLabel)
            seenHeadlines.add(result.headline)
          }
          assertEquals("All 8 styles should appear for $gender mins=$mins", 8, seenStyles.size)
          assertEquals("All 8 headlines should be unique for $gender mins=$mins", 8, seenHeadlines.size)
        }
      }
    } finally {
      DateTimeUtils.setLanguage(AppLanguage.ZH_CN)
    }
  }

  @Test
  fun appIconSwitcher_resolvesAllFourThemeGenderAliases() {
    val maleDark = AppIconSwitcher.resolveAliasName(isDark = true, gender = UserGender.MALE)
    val maleLight = AppIconSwitcher.resolveAliasName(isDark = false, gender = UserGender.MALE)
    val femaleDark = AppIconSwitcher.resolveAliasName(isDark = true, gender = UserGender.FEMALE)
    val femaleLight = AppIconSwitcher.resolveAliasName(isDark = false, gender = UserGender.FEMALE)
    assertEquals(
      setOf(maleDark, maleLight, femaleDark, femaleLight).size,
      4
    )
    assertTrue(maleDark.endsWith("LauncherDark"))
    assertTrue(maleLight.endsWith("LauncherLight"))
    assertTrue(femaleDark.endsWith("LauncherFemaleDark"))
    assertTrue(femaleLight.endsWith("LauncherFemaleLight"))
  }

  @Test
  fun appIconSwitcher_buildComponentUpdates_ordersAtomicallyAndSkipsNoOps() {
    val alreadySynced = mapOf(
      AppIconSwitcher.ALIAS_DARK to true,
      AppIconSwitcher.ALIAS_LIGHT to false,
      AppIconSwitcher.ALIAS_FEMALE_DARK to false,
      AppIconSwitcher.ALIAS_FEMALE_LIGHT to false
    )
    assertTrue(
      AppIconSwitcher.buildComponentUpdates(AppIconSwitcher.ALIAS_DARK, alreadySynced).isEmpty()
    )

    val switchToLight = AppIconSwitcher.buildComponentUpdates(
      AppIconSwitcher.ALIAS_LIGHT,
      alreadySynced
    )
    assertEquals(
      listOf(
        AppIconSwitcher.ComponentStateChange(
          AppIconSwitcher.ALIAS_LIGHT,
          PackageManager.COMPONENT_ENABLED_STATE_ENABLED
        ),
        AppIconSwitcher.ComponentStateChange(
          AppIconSwitcher.ALIAS_DARK,
          PackageManager.COMPONENT_ENABLED_STATE_DISABLED
        )
      ),
      switchToLight
    )

    val duplicateEnabled = mapOf(
      AppIconSwitcher.ALIAS_DARK to true,
      AppIconSwitcher.ALIAS_LIGHT to true,
      AppIconSwitcher.ALIAS_FEMALE_DARK to false,
      AppIconSwitcher.ALIAS_FEMALE_LIGHT to false
    )
    assertEquals(
      listOf(
        AppIconSwitcher.ComponentStateChange(
          AppIconSwitcher.ALIAS_DARK,
          PackageManager.COMPONENT_ENABLED_STATE_DISABLED
        )
      ),
      AppIconSwitcher.buildComponentUpdates(AppIconSwitcher.ALIAS_LIGHT, duplicateEnabled)
    )
  }

  @Test
  fun flightBadgeTiers_haveDistinctFemaleTitlesAndSubtitles() {
    assertEquals(6, FLIGHT_BADGE_TIERS.size)
    for (tier in FLIGHT_BADGE_TIERS) {
      assertNotEquals("Tier ${tier.level} title should differ by gender", tier.titleResFor(UserGender.MALE), tier.titleResFor(UserGender.FEMALE))
      assertNotEquals("Tier ${tier.level} subtitle should differ by gender", tier.subtitleResFor(UserGender.MALE), tier.subtitleResFor(UserGender.FEMALE))
    }
  }

  @Test
  fun appDispatchers_parallelMapChunked_preservesExactOrderAcrossSizes() {
    val small = listOf(1, 2, 3)
    val smallOut = kotlinx.coroutines.runBlocking {
      com.example.util.AppDispatchers.parallelMapChunked(small, parallelThreshold = 8) { it * 10 }
    }
    assertEquals(listOf(10, 20, 30), smallOut)

    val large = (0 until 250).toList()
    val largeOut = kotlinx.coroutines.runBlocking {
      com.example.util.AppDispatchers.parallelMapChunked(large, parallelThreshold = 8) { idx ->
        idx to (idx * idx)
      }
    }
    assertEquals(250, largeOut.size)
    for (i in large.indices) {
      assertEquals(i to (i * i), largeOut[i])
    }
  }

  @Test
  fun statsCalculator_groupEntriesByDayAndDashboardStreaks_matchExpected() {
    val dayMs = 86_400_000L
    val baseNoon = 1_750_000_000_000L
    val entries = listOf(
      FlightEntry(id = "a", occurredAtMillis = baseNoon, durationMinutes = 10),
      FlightEntry(id = "b", occurredAtMillis = baseNoon - 3_600_000L),
      FlightEntry(id = "c", occurredAtMillis = baseNoon - 4 * dayMs)
    )
    val groups = com.example.domain.FlightStatsCalculator.groupEntriesByDay(entries)
    assertEquals(2, groups.size)
    assertEquals(2, groups[0].entries.size)
    assertEquals(1, groups[1].entries.size)
    assertTrue(groups[0].dayStartMillis > groups[1].dayStartMillis)

    val summary = com.example.domain.FlightStatsCalculator.computeDashboard(
      entriesDesc = entries,
      nowMillis = baseNoon + 2 * dayMs
    )
    assertEquals(3, summary.totalCount)
    assertEquals(2, summary.currentCalmDays)
    assertTrue(summary.longestCalmDays >= 4)
    assertNotNull(summary.avgIntervalMillis)
  }

  @Test
  fun widgetThemeHelper_maleAlwaysRestoresOriginalNonPinkResources() {
    val pinkBgIds = setOf(
      R.drawable.widget_bg_card_pink_dark,
      R.drawable.widget_bg_card_pink_light,
      R.drawable.widget_bg_4x1_card_pink_dark,
      R.drawable.widget_bg_4x1_card_pink_light,
      R.drawable.widget_pill_4x1_pink_dark,
      R.drawable.widget_pill_4x1_pink_light,
      R.drawable.widget_pill_muted_pink_dark,
      R.drawable.widget_pill_muted_pink_light,
      R.drawable.widget_btn_circle_pink_dark,
      R.drawable.widget_btn_circle_pink_light
    )
    val darkOptions = listOf(null, false, true)
    for (size in WidgetSize.entries) {
      for (dark in darkOptions) {
        val cardBg = com.example.widget.WidgetThemeHelper.cardBgRes(size, dark, isFemale = false)
        assertFalse("Male cardBg must not be pink for $size/$dark", cardBg in pinkBgIds)
        val pill4x1 = com.example.widget.WidgetThemeHelper.pill4x1BgRes(dark, isFemale = false)
        assertFalse("Male pill4x1 must not be pink for $dark", pill4x1 in pinkBgIds)
        val pillMuted = com.example.widget.WidgetThemeHelper.pillMutedBgRes(dark, isFemale = false)
        assertFalse("Male pillMuted must not be pink for $dark", pillMuted in pinkBgIds)
        val launchBtn = com.example.widget.WidgetThemeHelper.launchButtonBgRes(dark, isFemale = false)
        assertFalse("Male launchButton must not be pink for $dark", launchBtn in pinkBgIds)
      }
    }
    assertEquals(
      R.drawable.widget_bg_4x1_card,
      com.example.widget.WidgetThemeHelper.cardBgRes(WidgetSize.W4X1, null, isFemale = false)
    )
    assertEquals(
      R.drawable.widget_bg_card,
      com.example.widget.WidgetThemeHelper.cardBgRes(WidgetSize.W2X1, null, isFemale = false)
    )
    assertEquals(
      R.drawable.widget_bg_card_pink_dark,
      com.example.widget.WidgetThemeHelper.cardBgRes(WidgetSize.W2X1, true, isFemale = true)
    )
    assertEquals(
      R.drawable.widget_bg_4x1_card_pink_light,
      com.example.widget.WidgetThemeHelper.cardBgRes(WidgetSize.W4X1, false, isFemale = true)
    )
  }

  @Test
  fun statsCalculator_recentEntries_excludesHiddenWhilePreservingHistoryAndStats() {
    val now = 1_750_000_000_000L
    val e1 = FlightEntry(id = "e1", occurredAtMillis = now - 10_000L, hiddenFromRecent = true)
    val e2 = FlightEntry(id = "e2", occurredAtMillis = now - 60_000L, hiddenFromRecent = false)
    val e3 = FlightEntry(id = "e3", occurredAtMillis = now - 120_000L, hiddenFromRecent = true)
    val e4 = FlightEntry(id = "e4", occurredAtMillis = now - 180_000L, hiddenFromRecent = false)
    val e5 = FlightEntry(id = "e5", occurredAtMillis = now - 240_000L, hiddenFromRecent = false)
    val all = listOf(e1, e2, e3, e4, e5)

    val recent = com.example.domain.FlightStatsCalculator.recentEntries(all, 3, nowMillis = now)
    assertEquals(listOf("e2", "e4", "e5"), recent.map { it.id })

    val dashboard = com.example.domain.FlightStatsCalculator.computeDashboard(all, now)
    assertEquals(5, dashboard.totalCount)
    assertEquals(e1.occurredAtMillis, dashboard.lastOccurredAtMillis)

    val intervals = com.example.domain.FlightStatsCalculator.buildIntervalMap(all)
    assertEquals(5, intervals.size)
    assertEquals(50_000L, intervals["e1"])
    assertEquals(60_000L, intervals["e2"])

    val groups = com.example.domain.FlightStatsCalculator.groupEntriesByDay(all)
    assertEquals(5, groups.sumOf { it.entries.size })
  }
}
