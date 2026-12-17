package com.example

import com.example.model.MoodTag
import com.example.ui.components.hasEntryEditorUnsavedContent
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
}
