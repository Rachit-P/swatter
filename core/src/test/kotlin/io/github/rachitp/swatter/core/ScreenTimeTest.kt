package io.github.rachitp.swatter.core

import io.github.rachitp.swatter.core.ScreenEventType.CAME_TO_FRONT
import io.github.rachitp.swatter.core.ScreenEventType.LEFT_FRONT
import io.github.rachitp.swatter.core.ScreenEventType.STOPPED
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenTimeTest {
    private val now = 10_000L

    @Test
    fun appThatLeftUsesLeaveTime() {
        val result = ScreenTime.lastOnScreen(
            listOf(ScreenEvent("game", CAME_TO_FRONT, 100), ScreenEvent("game", LEFT_FRONT, 500)),
            now,
        )
        assertEquals(500L, result["game"])
    }

    @Test
    fun appStillInFrontCountsAsNow() {
        val result = ScreenTime.lastOnScreen(listOf(ScreenEvent("ads", CAME_TO_FRONT, 100)), now)
        assertEquals(now, result["ads"])
    }

    @Test
    fun appThatOpenedBeforeWindowAndLeftInsideItIsCounted() {
        // Only the "left" event falls inside the query window: the app was on screen during the window.
        val result = ScreenTime.lastOnScreen(listOf(ScreenEvent("ads", LEFT_FRONT, 9_000)), now)
        assertEquals(9_000L, result["ads"])
    }

    @Test
    fun outOfOrderEventsAreSorted() {
        val result = ScreenTime.lastOnScreen(
            listOf(ScreenEvent("a", LEFT_FRONT, 300), ScreenEvent("a", CAME_TO_FRONT, 200)),
            now,
        )
        assertEquals(300L, result["a"])
    }

    @Test
    fun reopenedAppIsStillInFront() {
        val result = ScreenTime.lastOnScreen(
            listOf(
                ScreenEvent("a", CAME_TO_FRONT, 1),
                ScreenEvent("a", LEFT_FRONT, 2),
                ScreenEvent("a", CAME_TO_FRONT, 3),
            ),
            now,
        )
        assertEquals(now, result["a"])
    }

    @Test
    fun appBehindASeeThroughAdIsNotMoreRecentThanTheAd() {
        val result = ScreenTime.lastOnScreen(
            listOf(
                ScreenEvent("chat", CAME_TO_FRONT, 100, "Main"),
                ScreenEvent("chat", LEFT_FRONT, 200, "Main"),
                ScreenEvent("ads", CAME_TO_FRONT, 201, "Ad"),
                ScreenEvent("ads", LEFT_FRONT, 900, "Ad"),
                ScreenEvent("ads", STOPPED, 950, "Ad"),
                ScreenEvent("chat", STOPPED, 960, "Main"),
            ),
            now,
        )
        assertEquals(mapOf("chat" to 200L, "ads" to 900L), result)
    }

    @Test
    fun movingBetweenAnAppsOwnScreensKeepsItInFront() {
        val moved = listOf(
            ScreenEvent("game", CAME_TO_FRONT, 100, "Menu"),
            ScreenEvent("game", LEFT_FRONT, 200, "Menu"),
            ScreenEvent("game", CAME_TO_FRONT, 201, "Level"),
            ScreenEvent("game", STOPPED, 300, "Menu"),
        )
        assertEquals(now, ScreenTime.lastOnScreen(moved, now)["game"])
        val left = moved + ScreenEvent("game", LEFT_FRONT, 800, "Level")
        assertEquals(800L, ScreenTime.lastOnScreen(left, now)["game"])
    }

    @Test
    fun stoppedCountsWhenNothingElseIsKnownOrTheAppNeverPaused() {
        assertEquals(400L, ScreenTime.lastOnScreen(listOf(ScreenEvent("a", STOPPED, 400, "Main")), now)["a"])
        val killed = listOf(ScreenEvent("a", CAME_TO_FRONT, 100, "Main"), ScreenEvent("a", STOPPED, 400, "Main"))
        assertEquals(400L, ScreenTime.lastOnScreen(killed, now)["a"])
    }

    @Test
    fun noEventsNoEntries() {
        assertTrue(ScreenTime.lastOnScreen(emptyList(), now).isEmpty())
    }
}
