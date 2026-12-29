package io.github.rachitp.swatter

import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.ResolveInfo
import android.content.pm.ServiceInfo
import android.view.accessibility.AccessibilityManager
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.util.ReflectionHelpers

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class AccessibilityScanTest {
    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext

    private fun install(pkg: String) {
        val info = PackageInfo().apply {
            packageName = pkg
            applicationInfo = ApplicationInfo().apply {
                packageName = pkg
                name = pkg
            }
        }
        shadowOf(context.packageManager).installPackage(info)
    }

    /** A service as Android describes it. Only its package matters to the scan. */
    private fun service(pkg: String) = AccessibilityServiceInfo().also { info ->
        val resolved = ResolveInfo().apply { serviceInfo = ServiceInfo().apply { packageName = pkg } }
        ReflectionHelpers.setField(info, "mResolveInfo", resolved)
    }

    private fun flagged() = AppScanner(context).scan().apps.filter { it.hasAccessibilityAccess }.map { it.packageName }

    @Test
    fun findsOnlyAppsWhoseServiceIsSwitchedOn() {
        install("com.example.scam")
        install("com.example.calm")
        val manager = shadowOf(context.getSystemService(AccessibilityManager::class.java))
        // Installed with a service, but the owner hasn't switched it on.
        manager.setInstalledAccessibilityServiceList(listOf(service("com.example.scam")))
        assertEquals("nothing switched on", emptyList<String>(), flagged())

        manager.setEnabledAccessibilityServiceList(listOf(service("com.example.scam")))
        assertEquals(listOf("com.example.scam"), flagged())
    }
}
