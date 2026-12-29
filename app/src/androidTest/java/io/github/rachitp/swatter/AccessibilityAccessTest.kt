package io.github.rachitp.swatter

import android.accessibilityservice.AccessibilityService
import android.content.ComponentName
import android.view.accessibility.AccessibilityEvent
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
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

    private fun flagged() = AppScanner(app).scan().apps.single { it.packageName == testPkg }.hasAccessibilityAccess

    @After
    fun switchOff() {
        shell("settings delete secure enabled_accessibility_services")
    }

    @Test
    fun flagsAnAppOnlyWhileItsServiceIsSwitchedOn() {
        switchOff()
        assertFalse(flagged())

        shell("settings put secure enabled_accessibility_services $service")
        assertTrue(flagged())

        switchOff()
        assertFalse(flagged())
    }
}
