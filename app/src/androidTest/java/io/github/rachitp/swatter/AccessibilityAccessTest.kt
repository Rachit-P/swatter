package io.github.rachitp.swatter

import android.accessibilityservice.AccessibilityService
import android.app.UiAutomation
import android.content.ComponentName
import android.os.ParcelFileDescriptor
import android.view.accessibility.AccessibilityEvent
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** Declared in the test APK's manifest, so it can be switched on in Accessibility settings. It does nothing. */
class TestAccessibilityService : AccessibilityService() {
    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit
    override fun onInterrupt() = Unit
}

/** The test APK plays an app that got the owner to switch on its accessibility service. */
@RunWith(AndroidJUnit4::class)
class AccessibilityAccessTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val app = instrumentation.targetContext
    private val testPkg = instrumentation.context.packageName
    private val service = ComponentName(testPkg, TestAccessibilityService::class.java.name).flattenToString()

    /** A test's own UiAutomation normally switches every accessibility service off, so ask it not to. */
    private fun run(command: String) {
        val automation = instrumentation.getUiAutomation(UiAutomation.FLAG_DONT_SUPPRESS_ACCESSIBILITY_SERVICES)
        ParcelFileDescriptor.AutoCloseInputStream(automation.executeShellCommand(command)).use { it.readBytes() }
    }

    private fun flagged() = AppScanner(app).scan().apps.single { it.packageName == testPkg }.hasAccessibilityAccess

    /** Android picks up the changed setting a moment later. */
    private fun waitUntilFlaggedIs(expected: Boolean) {
        val deadline = System.currentTimeMillis() + 10_000
        while (flagged() != expected && System.currentTimeMillis() < deadline) Thread.sleep(200)
        assertEquals(expected, flagged())
    }

    @After
    fun switchOff() {
        run("settings delete secure enabled_accessibility_services")
        run("settings put secure accessibility_enabled 0")
    }

    @Test
    fun flagsAnAppOnlyWhileItsServiceIsSwitchedOn() {
        switchOff()
        waitUntilFlaggedIs(false)

        run("settings put secure enabled_accessibility_services $service")
        run("settings put secure accessibility_enabled 1")
        waitUntilFlaggedIs(true)

        switchOff()
        waitUntilFlaggedIs(false)
    }
}
