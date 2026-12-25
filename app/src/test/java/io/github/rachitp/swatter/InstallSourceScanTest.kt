package io.github.rachitp.swatter

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.os.Build
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** The scanner asks Android who installed each app, through a different call before and after Android 11. */
@RunWith(AndroidJUnit4::class)
class InstallSourceScanTest {
    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext

    private fun install(pkg: String, installer: String?) {
        val info = PackageInfo().apply {
            packageName = pkg
            applicationInfo = ApplicationInfo().apply {
                packageName = pkg
                name = pkg
            }
        }
        shadowOf(context.packageManager).installPackage(info)
        if (Build.VERSION.SDK_INT >= 30) {
            shadowOf(context.packageManager).setInstallSourceInfo(pkg, installer, installer)
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.setInstallerPackageName(pkg, installer)
        }
    }

    private fun check() {
        install("com.example.chatapk", "com.google.android.packageinstaller")
        install("com.example.fromplay", "com.android.vending")
        install("com.example.unknown", null)
        val fromFile = AppScanner(context).scan().apps.filter { it.installedFromFile }.map { it.packageName }
        assertEquals(listOf("com.example.chatapk"), fromFile)
    }

    @Test
    @Config(sdk = [29])
    fun beforeAndroid11() = check()

    @Test
    @Config(sdk = [35])
    fun sinceAndroid11() = check()
}
