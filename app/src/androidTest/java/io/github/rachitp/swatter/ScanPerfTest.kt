package io.github.rachitp.swatter

import android.app.usage.StorageStatsManager
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import android.os.SystemClock
import android.os.UserHandle
import android.util.Log
import androidx.core.graphics.drawable.toBitmap
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Times the clean-up scan on the emulator and prints the numbers under the `SwatterPerf` log tag, which CI
 * copies into the job summary. [legacyScan] repeats the per-app work the scanner did before it skipped system
 * apps up front, so each run gives a before/after pair measured on the same device.
 */
@RunWith(AndroidJUnit4::class)
class ScanPerfTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val app = instrumentation.targetContext
    private val pm = app.packageManager

    @Before
    fun setUp() {
        shell("appops set ${app.packageName} GET_USAGE_STATS allow")
    }

    @After
    fun tearDown() {
        shell("appops set ${app.packageName} GET_USAGE_STATS default")
    }

    @Test
    fun scanIsNotSlowerThanTheOldPerAppScan() {
        val self = setOf(app.packageName)
        val scanner = AppScanner(app)
        scanner.scan(excludedPackages = self) // warm up both paths
        legacyScan()

        val current = ArrayList<Long>()
        val legacy = ArrayList<Long>()
        repeat(RUNS) {
            current += timeMs { scanner.scan(excludedPackages = self) }
            legacy += timeMs { legacyScan() }
        }
        val listed = scanner.scan(excludedPackages = self).apps.size
        report("scan, current: median ${current.median()} ms (runs $current), $listed removable apps listed")
        report("scan, old per-app path: median ${legacy.median()} ms (runs $legacy), ${installedApps().size} packages")

        assertTrue(
            "current scan (${current.median()} ms) should not be clearly slower than the old one (${legacy.median()} ms)",
            current.median() <= legacy.median() * 3 / 2 + SLACK_MS,
        )
    }

    @Test
    fun reportIconDecodeCost() {
        // Any installed packages will do: the emulator has few removable apps, but the cost per icon is the point.
        val sample = installedApps().map { it.packageName }.take(ICON_SAMPLE)
        sample.forEach { decode(it) } // warm up
        val total = timeMs { sample.forEach { decode(it) } }
        val perIcon = total.toDouble() / sample.size
        report(
            "icon decode: %.1f ms per icon over %d icons; decoding 100 listed apps up front ≈ %.0f ms, 8 visible rows ≈ %.0f ms"
                .format(perIcon, sample.size, perIcon * 100, perIcon * 8),
        )
    }

    private fun decode(pkg: String) =
        runCatching { pm.getApplicationIcon(pkg).toBitmap(128, 128) }.getOrNull()

    /** The scan as it was before it skipped system apps: every per-app call, for every installed package. */
    @Suppress("DEPRECATION")
    private fun legacyScan(): Int {
        val storage = app.getSystemService(StorageStatsManager::class.java)!!
        val scanner = AppScanner(app)
        var count = 0
        for (info in installedApps()) {
            val pkg = info.packageName
            info.loadLabel(pm).toString()
            runCatching {
                if (Build.VERSION.SDK_INT >= 33) {
                    pm.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(0)).firstInstallTime
                } else {
                    pm.getPackageInfo(pkg, 0).firstInstallTime
                }
            }
            info.flags and (ApplicationInfo.FLAG_SYSTEM or ApplicationInfo.FLAG_UPDATED_SYSTEM_APP)
            scanner.canDrawOverlays(info)
            pm.getLaunchIntentForPackage(pkg)
            runCatching {
                storage.queryStatsForPackage(info.storageUuid, pkg, UserHandle.getUserHandleForUid(info.uid))
            }
            count++
        }
        return count
    }

    @Suppress("DEPRECATION")
    private fun installedApps(): List<ApplicationInfo> =
        if (Build.VERSION.SDK_INT >= 33) {
            pm.getInstalledApplications(PackageManager.ApplicationInfoFlags.of(0))
        } else {
            pm.getInstalledApplications(0)
        }

    private inline fun timeMs(block: () -> Unit): Long {
        val start = SystemClock.elapsedRealtime()
        block()
        return SystemClock.elapsedRealtime() - start
    }

    private fun List<Long>.median() = sorted()[size / 2]

    private fun report(line: String) {
        Log.i(TAG, "API ${Build.VERSION.SDK_INT}: $line")
    }

    private companion object {
        const val TAG = "SwatterPerf"
        const val RUNS = 5
        const val SLACK_MS = 50
        const val ICON_SAMPLE = 40
    }
}
