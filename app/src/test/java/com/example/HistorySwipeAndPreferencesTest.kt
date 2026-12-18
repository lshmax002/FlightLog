package com.example

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.model.FlightEntry
import com.example.model.ThemeMode
import com.example.ui.components.LiquidGlassSegmentedSlider
import com.example.ui.screens.EntrySwipeOutcome
import com.example.ui.screens.SwipeableEntryRow
import com.example.ui.screens.computeEntrySwipeMetrics
import com.example.ui.screens.mapRawDragToVisualOffset
import com.example.ui.screens.resolveSwipeOutcome
import com.example.ui.screens.updateFavoriteArmed
import com.example.ui.screens.visualOffsetToRawDrag
import com.example.ui.theme.FlightLogTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp-xxhdpi")
class HistorySwipeAndPreferencesTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun testEntry(favorite: Boolean = false) = FlightEntry(
        id = "swipe_1",
        occurredAtMillis = 1_700_000_000_000L,
        durationMinutes = 8,
        durationMillis = 480_000L,
        intensity = 4,
        note = "sample",
        isFavorite = favorite
    )

    private fun currentHintText(id: String = "swipe_1"): String? {
        val nodes = composeRule.onAllNodesWithTag("swipe_hint_$id", useUnmergedTree = true)
            .fetchSemanticsNodes()
        if (nodes.isEmpty()) return null
        return nodes.first().config
            .getOrElseNullable(SemanticsProperties.Text) { null }
            ?.joinToString("") { it.text }
    }

    @Test
    fun rocketLaunchNoteString_matchesExactCopy() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("超级！火箭！发射！", context.getString(R.string.rocket_launch_entry_note))
    }

    @Test
    fun swipeMetricsAndPhysics_handleExtremeOverDragAndHysteresis() {
        val metrics = computeEntrySwipeMetrics(rowWidthPx = 1100f, density = 3f)
        assertTrue(metrics.favoriteTriggerPx > 0f)
        assertTrue(metrics.favoriteDisarmPx < metrics.favoriteTriggerPx)
        assertTrue(metrics.favoriteMaxVisualPx > metrics.favoriteTriggerPx)
        assertTrue(metrics.favoriteMaxVisualPx <= 1100f * 0.62f + 0.01f)

        // 1:1 tracking up to trigger
        val mid = metrics.favoriteTriggerPx * 0.5f
        assertEquals(mid, mapRawDragToVisualOffset(mid, metrics), 0.01f)
        assertEquals(
            metrics.favoriteTriggerPx,
            mapRawDragToVisualOffset(metrics.favoriteTriggerPx, metrics),
            0.01f
        )

        // Extreme over-drag stays strictly bounded and monotonic
        val v1 = mapRawDragToVisualOffset(metrics.favoriteTriggerPx + 100f, metrics)
        val v2 = mapRawDragToVisualOffset(1500f, metrics)
        val v3 = mapRawDragToVisualOffset(1_000_000f, metrics)
        assertTrue(v1 > metrics.favoriteTriggerPx)
        assertTrue(v2 > v1)
        assertTrue(v3 >= v2)
        assertTrue(v3 <= metrics.favoriteMaxVisualPx)

        // Inverse mapping round-trips smoothly within the valid drag envelope
        assertEquals(
            metrics.favoriteTriggerPx + 80f,
            visualOffsetToRawDrag(mapRawDragToVisualOffset(metrics.favoriteTriggerPx + 80f, metrics), metrics),
            1.0f
        )

        // Hysteresis latch resists jitter between disarm and trigger thresholds
        assertFalse(updateFavoriteArmed(false, metrics.favoriteTriggerPx - 1f, metrics))
        assertTrue(updateFavoriteArmed(false, metrics.favoriteTriggerPx, metrics))
        assertTrue(updateFavoriteArmed(true, (metrics.favoriteTriggerPx + metrics.favoriteDisarmPx) * 0.5f, metrics))
        assertFalse(updateFavoriteArmed(true, metrics.favoriteDisarmPx - 1f, metrics))

        // Over-drag with negative thumb-roll velocity or 0-velocity bezel cancel still toggles favorite
        assertEquals(
            EntrySwipeOutcome.TOGGLE_FAVORITE,
            resolveSwipeOutcome(v2, velocityX = 0f, favoriteArmed = true, canFavorite = true, canDelete = true, metrics)
        )
        assertEquals(
            EntrySwipeOutcome.TOGGLE_FAVORITE,
            resolveSwipeOutcome(v2, velocityX = -1500f, favoriteArmed = true, canFavorite = true, canDelete = true, metrics)
        )

        // Short right drag without fling does nothing
        assertEquals(
            EntrySwipeOutcome.NONE,
            resolveSwipeOutcome(metrics.favoriteTriggerPx * 0.4f, velocityX = 100f, favoriteArmed = false, canFavorite = true, canDelete = true, metrics)
        )

        // Quick right fling past 50% of trigger toggles favorite
        assertEquals(
            EntrySwipeOutcome.TOGGLE_FAVORITE,
            resolveSwipeOutcome(metrics.favoriteTriggerPx * 0.6f, velocityX = metrics.flingVelocityPx + 50f, favoriteArmed = false, canFavorite = true, canDelete = true, metrics)
        )

        // Dragging right past trigger then pulling back below disarm cancels favorite
        assertEquals(
            EntrySwipeOutcome.NONE,
            resolveSwipeOutcome(metrics.favoriteDisarmPx * 0.5f, velocityX = -200f, favoriteArmed = false, canFavorite = true, canDelete = true, metrics)
        )

        // Left swipe past delete threshold schedules delete
        assertEquals(
            EntrySwipeOutcome.SCHEDULE_DELETE,
            resolveSwipeOutcome(-metrics.deleteTriggerPx - 5f, velocityX = 0f, favoriteArmed = false, canFavorite = true, canDelete = true, metrics)
        )
    }

    @Test
    fun swipeRow_extremeRightOverDrag_togglesExactlyOnceWithoutFlicker() {
        composeRule.mainClock.autoAdvance = false
        var entry by mutableStateOf(testEntry(favorite = false))
        var toggleCount = 0

        composeRule.setContent {
            FlightLogTheme(themeMode = ThemeMode.DARK) {
                Box(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                    SwipeableEntryRow(
                        entry = entry,
                        intervalMillis = 60_000L,
                        isMutating = false,
                        isPendingDelete = false,
                        onClick = {},
                        onLongClick = {},
                        onToggleFavorite = {
                            toggleCount += 1
                            entry = entry.copy(isFavorite = !entry.isFavorite)
                        },
                        onScheduleDelete = {},
                        onUndoDelete = {}
                    )
                }
            }
        }
        composeRule.mainClock.advanceTimeBy(200)
        composeRule.waitForIdle()

        val rowNode = composeRule.onNodeWithTag("swipe_row_swipe_1")
        val initialCardLeft = composeRule.onNodeWithTag("entry_card_swipe_1").getUnclippedBoundsInRoot().left

        // Repeat 5 full cycles including extreme over-drag + wiggling + backward thumb roll on lift
        for (cycle in 1..5) {
            val expectedBefore = (cycle % 2 == 0)
            val expectedHint = if (expectedBefore) "取消收藏" else "收藏"
            assertEquals("Cycle $cycle initial favorite mismatch", expectedBefore, entry.isFavorite)

            val observedHints = mutableSetOf<String>()
            rowNode.performTouchInput {
                down(Offset(20f, centerY))
                // Drag slowly past threshold and way past the right edge of the screen
                for (step in 1..40) {
                    moveTo(Offset(20f + step * 55f, centerY), delayMillis = 8L)
                }
                // Wiggle aggressively while over-dragged
                moveTo(Offset(2050f, centerY), delayMillis = 8L)
                moveTo(Offset(2400f, centerY), delayMillis = 8L)
                moveTo(Offset(1950f, centerY), delayMillis = 8L)
                moveTo(Offset(2300f, centerY), delayMillis = 8L)
                // Slight backward roll right as thumb lifts near the bezel
                moveTo(Offset(2260f, centerY), delayMillis = 8L)
            }
            composeRule.waitForIdle()

            // Must NOT toggle mid-drag, and must NEVER show the opposite hint
            assertEquals("Cycle $cycle must not toggle mid-drag", cycle - 1, toggleCount)
            currentHintText()?.let { observedHints.add(it) }
            assertEquals("Cycle $cycle mid-drag hint mismatch", setOf(expectedHint), observedHints)

            // Card must stay visibly rubber-banded on screen (never pushed a full 380dp off-screen)
            val draggedCardLeft = composeRule.onNodeWithTag("entry_card_swipe_1").getUnclippedBoundsInRoot().left
            val shiftDp = draggedCardLeft - initialCardLeft
            assertTrue("Cycle $cycle card should shift right, got $shiftDp", shiftDp > 60.dp)
            assertTrue("Cycle $cycle card should stay rubber-banded, got $shiftDp", shiftDp < 180.dp)

            // Release finger -> should commit exactly once and keep hint locked through spring-back
            rowNode.performTouchInput { up() }
            for (frame in 0 until 25) {
                composeRule.mainClock.advanceTimeBy(32)
                composeRule.waitForIdle()
                currentHintText()?.let { hint ->
                    assertEquals(
                        "Cycle $cycle frame $frame flickered to '$hint' instead of '$expectedHint'",
                        expectedHint,
                        hint
                    )
                }
            }

            assertEquals("Cycle $cycle toggle count must increment by 1", cycle, toggleCount)
            assertEquals("Cycle $cycle favorite state must flip", !expectedBefore, entry.isFavorite)
            assertEquals("Cycle $cycle hint should hide after settling", null, currentHintText())
        }
    }

    @Test
    fun swipeRow_pullBackBeforeRelease_doesNotToggleFavorite() {
        composeRule.mainClock.autoAdvance = false
        var entry by mutableStateOf(testEntry(favorite = false))
        var toggleCount = 0

        composeRule.setContent {
            FlightLogTheme(themeMode = ThemeMode.LIGHT) {
                Box(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                    SwipeableEntryRow(
                        entry = entry,
                        intervalMillis = null,
                        isMutating = false,
                        isPendingDelete = false,
                        onClick = {},
                        onLongClick = {},
                        onToggleFavorite = {
                            toggleCount += 1
                            entry = entry.copy(isFavorite = !entry.isFavorite)
                        },
                        onScheduleDelete = {},
                        onUndoDelete = {}
                    )
                }
            }
        }
        composeRule.mainClock.advanceTimeBy(200)
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("swipe_row_swipe_1").performTouchInput {
            down(Offset(20f, centerY))
            moveTo(Offset(380f, centerY), delayMillis = 16L)
            moveTo(Offset(30f, centerY), delayMillis = 16L)
            up()
        }
        composeRule.mainClock.advanceTimeBy(600)
        composeRule.waitForIdle()

        assertEquals(0, toggleCount)
        assertFalse(entry.isFavorite)
    }

    @Test
    fun swipeRow_rapidSecondSwipeDuringReturn_doesNotDoubleToggle() {
        composeRule.mainClock.autoAdvance = false
        var entry by mutableStateOf(testEntry(favorite = false))
        var toggleCount = 0

        composeRule.setContent {
            FlightLogTheme(themeMode = ThemeMode.DARK) {
                Box(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                    SwipeableEntryRow(
                        entry = entry,
                        intervalMillis = null,
                        isMutating = false,
                        isPendingDelete = false,
                        onClick = {},
                        onLongClick = {},
                        onToggleFavorite = {
                            toggleCount += 1
                            entry = entry.copy(isFavorite = !entry.isFavorite)
                        },
                        onScheduleDelete = {},
                        onUndoDelete = {}
                    )
                }
            }
        }
        composeRule.mainClock.advanceTimeBy(200)
        composeRule.waitForIdle()

        val row = composeRule.onNodeWithTag("swipe_row_swipe_1")
        row.performTouchInput {
            down(Offset(20f, centerY))
            moveTo(Offset(500f, centerY), delayMillis = 16L)
            up()
        }
        // Only 16ms later (mid spring-back), attempt a second right swipe
        composeRule.mainClock.advanceTimeBy(16)
        row.performTouchInput {
            down(Offset(20f, centerY))
            moveTo(Offset(500f, centerY), delayMillis = 16L)
            up()
        }
        composeRule.mainClock.advanceTimeBy(800)
        composeRule.waitForIdle()

        assertEquals(1, toggleCount)
        assertTrue(entry.isFavorite)
    }

    @Test
    fun swipeRow_leftSwipeDeleteAndUndo_worksCleanly() {
        composeRule.mainClock.autoAdvance = false
        val entry = testEntry(favorite = false)
        var pending by mutableStateOf(false)
        var scheduledCount = 0
        var undoCount = 0

        composeRule.setContent {
            FlightLogTheme(themeMode = ThemeMode.DARK) {
                Box(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                    SwipeableEntryRow(
                        entry = entry,
                        intervalMillis = null,
                        isMutating = false,
                        isPendingDelete = pending,
                        onClick = {},
                        onLongClick = {},
                        onToggleFavorite = {},
                        onScheduleDelete = {
                            scheduledCount += 1
                            pending = true
                        },
                        onUndoDelete = {
                            undoCount += 1
                            pending = false
                        }
                    )
                }
            }
        }
        composeRule.mainClock.advanceTimeBy(200)
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("swipe_row_swipe_1").performTouchInput {
            down(Offset(width - 20f, centerY))
            moveTo(Offset(80f, centerY), delayMillis = 16L)
            up()
        }
        composeRule.mainClock.advanceTimeBy(300)
        composeRule.waitForIdle()

        assertEquals(1, scheduledCount)
        assertTrue(pending)
        assertEquals(0, undoCount)
    }

    @Test
    fun liquidGlassSegmentedSlider_supportsTapAndDragSelection() {
        composeRule.mainClock.autoAdvance = false
        var keepStart by mutableStateOf(true)
        val changes = mutableListOf<Boolean>()

        composeRule.setContent {
            FlightLogTheme(themeMode = ThemeMode.DARK) {
                Box(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                    LiquidGlassSegmentedSlider(
                        leftLabel = "默认开始时间不变",
                        rightLabel = "默认结束时间不变",
                        isLeftSelected = keepStart,
                        onSelectionChange = { next ->
                            keepStart = next
                            changes.add(next)
                        },
                        leftTestTag = "option_keep_start_fixed",
                        rightTestTag = "option_keep_end_fixed"
                    )
                }
            }
        }
        composeRule.mainClock.advanceTimeBy(200)
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("option_keep_start_fixed").assertIsSelected()
        composeRule.onNodeWithTag("option_keep_end_fixed").assertIsNotSelected()

        // Tap right option
        composeRule.onNodeWithTag("option_keep_end_fixed").performClick()
        composeRule.mainClock.advanceTimeBy(400)
        composeRule.waitForIdle()
        assertFalse(keepStart)
        composeRule.onNodeWithTag("option_keep_end_fixed").assertIsSelected()

        // Drag from right side back to left side
        composeRule.onNodeWithTag("option_keep_end_fixed").performTouchInput {
            down(center)
            moveTo(Offset(-width.toFloat(), centerY), delayMillis = 16L)
            up()
        }
        composeRule.mainClock.advanceTimeBy(400)
        composeRule.waitForIdle()
        assertTrue(keepStart)
        assertEquals(listOf(false, true), changes)
    }
}
