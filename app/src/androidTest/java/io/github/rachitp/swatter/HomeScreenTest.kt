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

    @Suppress("DEPRECATION")
    private val originalHome: ComponentName = app.packageManager.resolveActivity(
        Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME),
        PackageManager.MATCH_DEFAULT_ONLY,
    )!!.activityInfo.let { ComponentName(it.packageName, it.name) }

    private fun setHome(home: ComponentName) = shell("cmd package set-home-activity ${home.flattenToString()}")

    private fun flagged() = AppScanner(app).scan().apps.single { it.packageName == testPkg }.isHomeScreen

    /** Android makes the switch a moment after the command returns. */
    private fun waitUntilFlaggedIs(expected: Boolean) {
        val deadline = SystemClock.uptimeMillis() + 10_000
        while (flagged() != expected && SystemClock.uptimeMillis() < deadline) SystemClock.sleep(100)
        assertEquals(expected, flagged())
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
