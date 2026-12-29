package io.github.rachitp.swatter

import android.app.Activity
import android.app.Application
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.provider.Settings
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class DeviceAdminScanTest {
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

    private fun admins() = AppScanner(context).scan().apps.filter { it.isDeviceAdmin }.map { it.packageName }

    @Test
    fun findsOnlyTheDeviceAdminApps() {
        install("com.example.stubborn")
        install("com.example.calm")
        assertEquals("no admin apps at all", emptyList<String>(), admins())

        val policy = context.getSystemService(DevicePolicyManager::class.java)
        shadowOf(policy).setActiveAdmin(ComponentName("com.example.stubborn", "com.example.stubborn.Admin"))
        assertEquals(listOf("com.example.stubborn"), admins())
    }

    @Test
    fun opensSecuritySettingsWhenThePhoneHasNoDeviceAdminList() {
        val application = shadowOf(context.applicationContext as Application)
        application.checkActivities(true) // unknown screens throw, as on a real phone
        val security = ComponentName("com.android.settings", "Security")
        shadowOf(context.packageManager).apply {
            addActivityIfNotPresent(security)
            addIntentFilterForActivity(
                security,
                IntentFilter(Settings.ACTION_SECURITY_SETTINGS).apply { addCategory(Intent.CATEGORY_DEFAULT) },
            )
        }
        openDeviceAdminSettings(Robolectric.buildActivity(Activity::class.java).get())
        assertEquals(Settings.ACTION_SECURITY_SETTINGS, application.nextStartedActivity.action)
    }
}
