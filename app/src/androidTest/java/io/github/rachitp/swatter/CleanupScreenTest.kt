package io.github.rachitp.swatter

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.rachitp.swatter.core.Analyzer
import io.github.rachitp.swatter.core.AppSnapshot
import io.github.rachitp.swatter.core.CleanupState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CleanupScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val res = InstrumentationRegistry.getInstrumentation().targetContext.resources
    private val now = System.currentTimeMillis()

    private val apps = Analyzer.rank(
        listOf(
            AppSnapshot("com.calm.notes", "Notes", now - 100_000_000, false, false, true, null, 1_000),
            AppSnapshot("com.junk.game", "Bubble Game", now - 1_000, false, true, false, now - 60_000, null),
        ),
        now,
    )

    @Test
    fun showsAppsWithBadgesAndRemoveCallsBack() {
        var removed: String? = null
        compose.setContent {
            CleanupScreen(CleanupState.Ready(apps, usageAccessGranted = true), iconFor = { null }, onRemove = { removed = it }, onClose = {})
        }
        compose.onNodeWithText("Bubble Game").assertIsDisplayed()
        compose.onNodeWithText("Notes").assertIsDisplayed()
        compose.onNodeWithText("⚠ " + res.getString(R.string.badge_overlay)).assertIsDisplayed()
        compose.onNodeWithText("⚠ " + res.getString(R.string.badge_hidden)).assertIsDisplayed()

        compose.onNodeWithTag("remove-com.junk.game").performClick()
        assertEquals("com.junk.game", removed)
    }

    @Test
    fun showsSetupWarningWithoutUsageAccess() {
        compose.setContent {
            CleanupScreen(CleanupState.Ready(apps, usageAccessGranted = false), iconFor = { null }, onRemove = {}, onClose = {})
        }
        compose.onNodeWithTag("usage-warning").assertIsDisplayed()
    }

    @Test
    fun emptyListShowsCleanMessage() {
        compose.setContent {
            CleanupScreen(CleanupState.Ready(emptyList(), usageAccessGranted = true), iconFor = { null }, onRemove = {}, onClose = {})
        }
        compose.onNodeWithText(res.getString(R.string.cleanup_empty)).assertIsDisplayed()
    }

    @Test
    fun scanningIsNotShownAsClean() {
        compose.setContent {
            CleanupScreen(CleanupState.Scanning, iconFor = { null }, onRemove = {}, onClose = {})
        }
        compose.onNodeWithTag("scanning").assertIsDisplayed()
        compose.onNodeWithText(res.getString(R.string.cleanup_empty)).assertDoesNotExist()
        compose.onNodeWithTag("usage-warning").assertDoesNotExist()
    }

    @Test
    fun pendingRemovalDisablesRemoveButtons() {
        compose.setContent {
            CleanupScreen(
                CleanupState.Ready(apps, usageAccessGranted = true, pendingRemoval = "com.junk.game"),
                iconFor = { null },
                onRemove = {},
                onClose = {},
            )
        }
        compose.onNodeWithTag("remove-com.junk.game").assertIsNotEnabled()
        compose.onNodeWithTag("remove-com.calm.notes").assertIsNotEnabled()
    }

    @Test
    fun removeButtonsEnabledWhenNothingPending() {
        compose.setContent {
            CleanupScreen(CleanupState.Ready(apps, usageAccessGranted = true), iconFor = { null }, onRemove = {}, onClose = {})
        }
        compose.onNodeWithTag("remove-com.junk.game").assertIsEnabled()
    }

    @Test
    fun failedScanOffersRetry() {
        var retried = false
        compose.setContent {
            CleanupScreen(CleanupState.Failed, iconFor = { null }, onRemove = {}, onClose = {}, onRetry = { retried = true })
        }
        compose.onNodeWithText(res.getString(R.string.cleanup_empty)).assertDoesNotExist()
        compose.onNodeWithTag("retry").performClick()
        assertEquals(true, retried)
    }

    @Test
    fun asksForIconsOfShownRowsOnlyOnce() {
        val asked = mutableListOf<String>()
        compose.setContent {
            CleanupScreen(
                CleanupState.Ready(apps, usageAccessGranted = true),
                iconFor = { null },
                onIconNeeded = { asked += it },
                onRemove = {},
                onClose = {},
            )
        }
        compose.waitForIdle()
        assertEquals(apps.map { it.app.packageName }.toSet(), asked.toSet())
        assertEquals("each row asks once", asked.size, asked.toSet().size)
    }

    /**
     * Compose 1.13 prefetches a window of rows ahead instead of one item, and prefetched rows run their effects.
     * Icons may load a little ahead of the screen, but a long list must not decode every app's icon up front.
     */
    @Test
    fun doesNotAskForIconsOfRowsFarOffScreen() {
        val many = Analyzer.rank(
            (1..300).map { AppSnapshot("com.example.app$it", "App $it", now - 100_000_000, false, false, true, null, 1_000) },
            now,
        )
        val asked = mutableListOf<String>()
        compose.setContent {
            CleanupScreen(
                CleanupState.Ready(many, usageAccessGranted = true),
                iconFor = { null },
                onIconNeeded = { asked += it },
                onRemove = {},
                onClose = {},
            )
        }
        compose.waitForIdle()
        assertTrue("the first row asks for its icon", many.first().app.packageName in asked)
        assertTrue("asked for ${asked.size} of ${many.size} icons with only the top rows on screen", asked.size < 100)
    }
}
