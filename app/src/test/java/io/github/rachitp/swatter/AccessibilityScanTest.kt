package io.github.rachitp.swatter

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.provider.Settings
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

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

    private fun flaggedWhenSwitchedOn(setting: String?): Set<String> {
        Settings.Secure.putString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES, setting)
        return AppScanner(context).scan().apps.filter { it.hasAccessibilityAccess }.map { it.packageName }.toSet()
    }

    @Test
    fun findsOnlyAppsWhoseServiceIsSwitchedOn() {
        install("com.example.scam")
        install("com.example.keys")
        install("com.example.calm")
        assertEquals("never set", emptySet<String>(), flaggedWhenSwitchedOn(null))
        assertEquals("all switched off again", emptySet<String>(), flaggedWhenSwitchedOn(""))
        assertEquals(setOf("com.example.scam"), flaggedWhenSwitchedOn("com.example.scam/.Helper"))
        assertEquals(
            setOf("com.example.scam", "com.example.keys"),
            flaggedWhenSwitchedOn("com.example.scam/com.example.scam.Helper:com.example.keys/.Fill:com.gone/.Old"),
        )
    }
}
