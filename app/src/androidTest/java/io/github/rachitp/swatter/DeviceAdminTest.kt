package io.github.rachitp.swatter

import android.app.admin.DeviceAdminReceiver
import android.content.ComponentName
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.rachitp.swatter.core.AppSnapshot
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Declared in the test APK's manifest, so the test APK can become a device admin. */
class TestDeviceAdmin : DeviceAdminReceiver()

/** The test APK plays an app that blocks its own removal, as [AppScannerTest] does for pop-ups. */
@RunWith(AndroidJUnit4::class)
class DeviceAdminTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val app = instrumentation.targetContext
    private val testPkg = instrumentation.context.packageName
    private val admin = ComponentName(testPkg, TestDeviceAdmin::class.java.name).flattenToString()

    private fun scanned(): AppSnapshot = AppScanner(app).scan().apps.single { it.packageName == testPkg }

    /** Left on, it would stop the test APK from being uninstalled. */
    @After
    fun switchOff() {
        shell("dpm remove-active-admin $admin")
    }

    @Test
    fun flagsAnAppOnlyWhileItIsADeviceAdmin() {
        assertFalse(scanned().isDeviceAdmin)

        val on = shell("dpm set-active-admin $admin")
        assertTrue("shell says: $on", scanned().isDeviceAdmin)

        val off = shell("dpm remove-active-admin $admin")
        // Android tells the app first and drops it from the list a moment later.
        val deadline = System.currentTimeMillis() + 10_000
        while (scanned().isDeviceAdmin && System.currentTimeMillis() < deadline) Thread.sleep(200)
        assertFalse("shell says: $off", scanned().isDeviceAdmin)
    }

    @Test
    fun theDeviceAdminListCanBeOpened() {
        val screen = deviceAdminListIntent().resolveActivityInfo(app.packageManager, 0)
        assertNotNull("Settings has no device admin list under this name", screen)
        assertTrue("other apps may open it", screen!!.exported)
    }
}
