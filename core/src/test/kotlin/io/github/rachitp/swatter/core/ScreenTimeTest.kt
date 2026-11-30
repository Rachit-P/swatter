package io.github.rachitp.swatter.core

import io.github.rachitp.swatter.core.ScreenEventType.CAME_TO_FRONT
import io.github.rachitp.swatter.core.ScreenEventType.LEFT_FRONT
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
    fun noEventsNoEntries() {
        assertTrue(ScreenTime.lastOnScreen(emptyList(), now).isEmpty())
    }
}
