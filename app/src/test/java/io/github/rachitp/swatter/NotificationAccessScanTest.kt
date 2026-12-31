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
class NotificationAccessScanTest {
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

    private fun flaggedWhenAllowed(setting: String?): Set<String> {
        Settings.Secure.putString(context.contentResolver, "enabled_notification_listeners", setting)
        return AppScanner(context).scan().apps.filter { it.hasNotificationAccess }.map { it.packageName }.toSet()
    }

    @Test
    fun findsOnlyAppsWithNotificationAccess() {
        install("com.example.scam")
        install("com.example.watch")
        install("com.example.calm")
        assertEquals("never set", emptySet<String>(), flaggedWhenAllowed(null))
        assertEquals("all taken away again", emptySet<String>(), flaggedWhenAllowed(""))
        assertEquals(setOf("com.example.scam"), flaggedWhenAllowed("com.example.scam/.Helper"))
        assertEquals(
            setOf("com.example.scam", "com.example.watch"),
            flaggedWhenAllowed("com.example.scam/com.example.scam.Helper:com.example.watch/.Sync:com.gone/.Old"),
        )
    }
}
