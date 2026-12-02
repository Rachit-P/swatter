package io.github.rachitp.swatter

import android.os.Build
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The setup step must follow the real menu: added by the system or by hand shows as done, even after the
 * screen is recreated; removed later shows "Add" again.
 */
@RunWith(AndroidJUnit4::class)
@SdkSuppress(minSdkVersion = 30)
class SetupActivityTest {
    @get:Rule
    val compose = createAndroidComposeRule<SetupActivity>()

    private val context get() = compose.activity.applicationContext
    private val component get() = "${context.packageName}/${FixPhoneTileService::class.java.name}"

    @After
    fun tearDown() {
        shell("cmd statusbar remove-tile $component")
        shell("cmd statusbar collapse")
    }

    private fun waitForTileStatus(inMenu: Boolean) {
        val deadline = System.currentTimeMillis() + 15_000
        while (TileStatus.isInMenu(context) != inMenu && System.currentTimeMillis() < deadline) {
            // Opening the panel makes the system bind the tile, which reports it as added.
            if (inMenu) shell("cmd statusbar expand-settings")
            Thread.sleep(500)
        }
        assertTrue("tile in menu should be $inMenu", TileStatus.isInMenu(context) == inMenu)
        shell("cmd statusbar collapse")
    }

    // Step 3 is below the fold on small screens, so each check scrolls to it first.
    @Test
    fun followsTheRealMenuAcrossRecreation() {
        shell("cmd statusbar add-tile $component")
        waitForTileStatus(inMenu = true)
        compose.activityRule.scenario.recreate()
        compose.onNodeWithText(compose.activity.getString(R.string.setup_tile_added)).performScrollTo().assertIsDisplayed()

        shell("cmd statusbar remove-tile $component")
        waitForTileStatus(inMenu = false)
        compose.activityRule.scenario.recreate()
        if (Build.VERSION.SDK_INT >= 33) {
            compose.onNodeWithTag("add-tile").performScrollTo().assertIsDisplayed()
        } else {
            compose.onNodeWithText(compose.activity.getString(R.string.setup_step_tile_manual)).performScrollTo().assertIsDisplayed()
        }
    }
}
