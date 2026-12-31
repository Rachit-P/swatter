package io.github.rachitp.swatter

import android.content.ComponentName
import android.os.SystemClock
import android.service.notification.NotificationListenerService
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** Declared in the test APK's manifest, so it can be given Notification access. It does nothing. */
class TestNotificationListener : NotificationListenerService()

/** The test APK plays an app that got the owner to give it Notification access. */
@RunWith(AndroidJUnit4::class)
class NotificationAccessTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val app = instrumentation.targetContext
    private val testPkg = instrumentation.context.packageName
    private val listener = ComponentName(testPkg, TestNotificationListener::class.java.name).flattenToString()

    private fun flagged() = AppScanner(app).scan().apps.single { it.packageName == testPkg }.hasNotificationAccess

    /** Android saves the change a moment after the command returns. */
    private fun waitUntilFlaggedIs(expected: Boolean) {
        val deadline = SystemClock.uptimeMillis() + 10_000
        while (flagged() != expected && SystemClock.uptimeMillis() < deadline) SystemClock.sleep(100)
        assertEquals(expected, flagged())
    }

    @After
    fun takeAway() {
        shell("cmd notification disallow_listener $listener")
    }

    @Test
    fun flagsAnAppOnlyWhileItHasNotificationAccess() {
        waitUntilFlaggedIs(false)

        shell("cmd notification allow_listener $listener")
        waitUntilFlaggedIs(true)

        takeAway()
        waitUntilFlaggedIs(false)
    }
}
