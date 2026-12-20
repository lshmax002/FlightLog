package com.example

import com.example.data.ApkShareHelper
import com.example.model.MoodTag
import com.example.ui.components.WeeklyGoalZone
import com.example.ui.components.computeInitialEditorWindow
import com.example.ui.components.hasEntryEditorUnsavedContent
import com.example.ui.components.resolveWeeklyGoalZone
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
}
