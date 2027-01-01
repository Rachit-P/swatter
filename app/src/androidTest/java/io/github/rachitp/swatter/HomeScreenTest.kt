package io.github.rachitp.swatter

import android.app.Activity
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.os.SystemClock
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** Declared in the test APK's manifest, so it can be made the home screen. It shows nothing. */
class TestHomeActivity : Activity()

/** The test APK plays a junk launcher that took over the home screen. */
@RunWith(AndroidJUnit4::class)
class HomeScreenTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val app = instrumentation.targetContext
    private val testPkg = instrumentation.context.packageName
    private val junkHome = ComponentName(testPkg, TestHomeActivity::class.java.name)

    private val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)

    /**
     * The home screen the phone came with. Asked for by listing them all, not by what opens now: with two to choose
     * from, Android may open its "choose an app" screen, and that can't be set as the home screen afterwards.
     * The priority leaves out the blank stand-in that Settings shows while the phone starts.
     */
    @Suppress("DEPRECATION")
    private val originalHome: ComponentName =
        app.packageManager.queryIntentActivities(homeIntent, PackageManager.MATCH_DEFAULT_ONLY)
            .filter { it.activityInfo.packageName != testPkg }
            .maxBy { it.priority }
            .activityInfo.let { ComponentName(it.packageName, it.name) }

    /** What the last [setHome] printed, to explain a failure. */
    private var lastAnswer = ""

    private fun setHome(home: ComponentName) {
        lastAnswer = "$home: " + shell("cmd package set-home-activity ${home.flattenToString()}").trim()
    }

    @Suppress("DEPRECATION")
    private fun opensNow() =
        app.packageManager.resolveActivity(homeIntent, PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.name

    private fun flagged() = AppScanner(app).scan().apps.single { it.packageName == testPkg }.isHomeScreen

    /** Android makes the switch a moment after the command returns. */
    private fun waitUntilFlaggedIs(expected: Boolean) {
        val deadline = SystemClock.uptimeMillis() + 10_000
        while (flagged() != expected && SystemClock.uptimeMillis() < deadline) SystemClock.sleep(100)
        assertEquals("last change was $lastAnswer, home is now ${opensNow()}", expected, flagged())
    }

    @After
    fun putTheHomeScreenBack() {
        setHome(originalHome)
    }

    @Test
    fun flagsAnAppOnlyWhileItIsTheHomeScreen() {
        waitUntilFlaggedIs(false)

        setHome(junkHome)
        waitUntilFlaggedIs(true)

        putTheHomeScreenBack()
        waitUntilFlaggedIs(false)
    }
}
