package io.github.rachitp.swatter

import android.content.Intent
import android.service.quicksettings.TileService
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FixPhoneTileTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val component = "${context.packageName}/${FixPhoneTileService::class.java.name}"

    @After
    fun tearDown() {
        shell("cmd statusbar remove-tile $component")
        shell("cmd statusbar collapse")
    }

    @Test
    fun tileIsRegisteredWithTheSystem() {
        val intent = Intent(TileService.ACTION_QS_TILE).setPackage(context.packageName)
        @Suppress("DEPRECATION")
        val services = context.packageManager.queryIntentServices(intent, 0)
        val tile = services.single { it.serviceInfo.name == FixPhoneTileService::class.java.name }
        assertTrue(tile.serviceInfo.permission == android.Manifest.permission.BIND_QUICK_SETTINGS_TILE)
        assertTrue(tile.serviceInfo.exported)
    }

    /** Adds the tile to the real Quick Settings panel, taps it, and checks the clean-up screen opens. */
    @Test
    @SdkSuppress(minSdkVersion = 30)
    fun tappingTheTileOpensTheCleanupScreen() {
        shell("cmd statusbar add-tile $component")
        // Like a person would: open the panel so the tile is bound and listening, then tap it.
        shell("cmd statusbar expand-settings")
        Thread.sleep(3_000)
        shell("cmd statusbar click-tile $component")

        // dumpsys prints the short form, e.g. "io.github.rachitp.swatter/.CleanupActivity".
        val cleanup = android.content.ComponentName(context, CleanupActivity::class.java).flattenToShortString()
        val deadline = System.currentTimeMillis() + 15_000
        var top = ""
        while (System.currentTimeMillis() < deadline) {
            top = shell("dumpsys activity activities")
                .lineSequence()
                .firstOrNull { it.contains("mResumedActivity") || it.contains("topResumedActivity") }
                .orEmpty()
            if (top.contains(cleanup)) break
            Thread.sleep(500)
        }
        assertTrue("$cleanup should be on top, got: $top", top.contains(cleanup))
    }
}
