package io.github.rachitp.swatter

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.or
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Opens the real clean-up screen, as the volume shortcut would. */
@RunWith(AndroidJUnit4::class)
class CleanupActivityTest {
    @get:Rule
    val compose = createAndroidComposeRule<CleanupActivity>()

    private fun waitForScan() {
        val empty = compose.activity.getString(R.string.cleanup_empty)
        compose.waitUntil(timeoutMillis = 20_000) {
            compose.onAllNodes(hasTestTag("app-list") or hasText(empty)).fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun opensAndShowsTitle() {
        val title = compose.activity.getString(R.string.cleanup_title)
        compose.onNodeWithText(title).assertIsDisplayed()
    }

    @Test
    fun finishesScanning() {
        waitForScan()
        compose.onNodeWithTag("scanning").assertDoesNotExist()
    }

    @Test
    fun rotationOrRecreateKeepsTheList() {
        waitForScan()
        // Rotation, language or font change recreates the activity; the scanned list must survive it
        // instead of dropping back to "Checking your phone…".
        compose.activityRule.scenario.recreate()
        compose.onNodeWithTag("scanning").assertDoesNotExist()
    }
}
