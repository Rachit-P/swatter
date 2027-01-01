package io.github.rachitp.swatter

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [29, 35]) // the lookup differs before Android 13
class HomeScreenScanTest {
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

    private fun homeScreens() = AppScanner(context).scan().apps.filter { it.isHomeScreen }.map { it.packageName }

    @Test
    fun findsOnlyTheAppThatIsTheHomeScreen() {
        install("com.example.launcher")
        install("com.example.calm")
        assertEquals("no home screen app at all", emptyList<String>(), homeScreens())

        val home = ComponentName("com.example.launcher", "com.example.launcher.Home")
        shadowOf(context.packageManager).apply {
            addActivityIfNotPresent(home)
            addIntentFilterForActivity(
                home,
                IntentFilter(Intent.ACTION_MAIN).apply {
                    addCategory(Intent.CATEGORY_HOME)
                    addCategory(Intent.CATEGORY_DEFAULT)
                },
            )
        }
        assertEquals(listOf("com.example.launcher"), homeScreens())
    }
}
