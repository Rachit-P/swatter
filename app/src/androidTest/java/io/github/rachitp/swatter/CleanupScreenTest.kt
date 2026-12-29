package io.github.rachitp.swatter

import android.content.Intent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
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
import io.github.rachitp.swatter.core.RankedApp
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
    fun saysHowLongAgoTheAppWasOnScreen() {
        val agos = listOf(3_000L, 29_000L, 60_000L, 200_000L)
        val seen = Analyzer.rank(
            agos.mapIndexed { i, ago -> AppSnapshot("com.example.app$i", "App $i", 0, false, false, true, now - ago, null) },
            now,
        )
        var shown by mutableStateOf(seen.take(1))
        compose.setContent {
            CleanupScreen(CleanupState.Ready(shown, usageAccessGranted = true), iconFor = { null }, onRemove = {}, onClose = {})
        }
        val expected = listOf(
            res.getString(R.string.on_screen_just_now),
            res.getQuantityString(R.plurals.on_screen_seconds_ago, 20, 20),
            res.getQuantityString(R.plurals.on_screen_minutes_ago, 1, 1),
            res.getQuantityString(R.plurals.on_screen_minutes_ago, 3, 3),
        )
        for ((app, text) in seen.zip(expected)) {
            shown = listOf(app)
            compose.onNodeWithText("⚠ $text").assertIsDisplayed()
        }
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
    fun anAppThatBlocksItsRemovalIsSwitchedOffBeforeItCanBeRemoved() {
        val calls = mutableListOf<String>()
        val admin = apps.map { if (it.app.packageName == "com.junk.game") it.copy(app = it.app.copy(isDeviceAdmin = true)) else it }
        var shown by mutableStateOf(admin)
        compose.setContent {
            CleanupScreen(
                CleanupState.Ready(shown, usageAccessGranted = true),
                iconFor = { null },
                onRemove = { calls += "remove" },
                onUnblockRemoval = { calls += "unblock" },
                onClose = {},
            )
        }
        compose.onNodeWithTag("remove-com.junk.game").assertDoesNotExist()
        compose.onNodeWithTag("unblock-com.junk.game").performClick()
        assertEquals(listOf("unblock"), calls)

        shown = apps // switched off in Settings, and scanned again on the way back
        compose.onNodeWithTag("remove-com.junk.game").performClick()
        assertEquals(listOf("unblock", "remove"), calls)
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
    fun askForHelpPassesTheListAndIsHiddenWhenThereIsNothingToSend() {
        var sent: List<RankedApp>? = null
        var state by mutableStateOf<CleanupState>(CleanupState.Scanning)
        compose.setContent {
            CleanupScreen(state, iconFor = { null }, onRemove = {}, onClose = {}, onAskForHelp = { sent = it })
        }
        compose.onNodeWithTag("ask-for-help").assertDoesNotExist()

        state = CleanupState.Ready(apps, usageAccessGranted = true)
        compose.onNodeWithTag("ask-for-help").performClick()
        assertEquals(apps, sent)
    }

    @Test
    fun helpMessageNamesTheSuspiciousAppInTheOwnersWords() {
        val chooser = askForHelpIntent(res, apps)
        assertEquals(Intent.ACTION_CHOOSER, chooser.action)
        @Suppress("DEPRECATION")
        val send = chooser.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)!!
        assertEquals("text/plain", send.type)
        val text = send.getStringExtra(Intent.EXTRA_TEXT)!!
        assertTrue(text, text.startsWith(res.getString(R.string.help_message_intro)))
        assertTrue(text, "Bubble Game (com.junk.game)" in text)
        assertTrue(text, res.getString(R.string.badge_overlay) in text)
        assertTrue("apps without warnings are left out: $text", "com.calm.notes" !in text)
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
