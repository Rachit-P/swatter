package io.github.rachitp.swatter

import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import io.github.rachitp.swatter.core.Analyzer
import io.github.rachitp.swatter.core.AnalyzerConfig
import io.github.rachitp.swatter.core.CleanupMachine
import io.github.rachitp.swatter.core.CleanupState
import io.github.rachitp.swatter.core.ScanOutcome
import java.util.concurrent.Executors

private const val ICON_PX = 128

/**
 * Owns the clean-up screen's state so it survives rotation, font/language changes and the activity being
 * recreated behind the uninstall dialog. All transitions go through [CleanupMachine] on the main thread.
 */
class CleanupViewModel(app: Application) : AndroidViewModel(app) {
    private val machine = CleanupMachine()
    private val worker = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())
    private var cleared = false

    var state by mutableStateOf<CleanupState>(machine.state)
        private set

    /**
     * App icons, decoded on the scan thread. Loading an icon means reading another app's APK, so doing it from
     * the screen (on the main thread, again on every redraw) made scrolling and every state change stutter.
     */
    var icons by mutableStateOf<Map<String, ImageBitmap>>(emptyMap())
        private set

    /** Only touched on [worker], so it needs no locking. Kept across scans so each icon is decoded once. */
    private val iconCache = HashMap<String, ImageBitmap>()

    /** Uninstalls can finish after the dialog closes, and apps can be installed while the screen is open. */
    private val packageReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.getBooleanExtra(Intent.EXTRA_REPLACING, false)) return
            transition { machine.onPackagesChanged() }
        }
    }

    init {
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addDataScheme("package")
        }
        ContextCompat.registerReceiver(app, packageReceiver, filter, ContextCompat.RECEIVER_EXPORTED)
    }

    fun onResumed() = transition { machine.onResumed() }

    fun retry() = transition { machine.retry() }

    /** Returns true if the caller should open the uninstall dialog. */
    fun beginRemoval(pkg: String): Boolean {
        val go = machine.beginRemoval(pkg)
        state = machine.state
        return go
    }

    fun removalNotStarted() {
        machine.removalNotStarted()
        state = machine.state
    }

    /** Applies a transition and runs the scan it asks for, if any. Main thread only. */
    private fun transition(step: () -> Int?) {
        val scanId = step()
        state = machine.state
        if (scanId != null) runScan(scanId)
    }

    private fun runScan(id: Int) {
        val context = getApplication<Application>()
        worker.execute {
            val outcome = try {
                val now = System.currentTimeMillis()
                val self = setOf(context.packageName)
                val result = AppScanner(context).scan(now, excludedPackages = self)
                val ranked = Analyzer.rank(result.apps, now, AnalyzerConfig(excludedPackages = self))
                ScanOutcome(ranked, result.usageAccess)
            } catch (e: Exception) {
                // e.g. a binder error on a busy phone, or an OEM throwing from usage history. Never leave
                // the screen stuck on "Checking…".
                null
            }
            main.post {
                if (!cleared) transition { machine.onScanFinished(id, outcome) }
            }
            // After the list is shown, so icons never delay it; rows fill in their icons a moment later.
            if (outcome != null) {
                val loaded = loadIcons(outcome)
                main.post { if (!cleared) icons = loaded }
            }
        }
    }

    /** Worker thread only. Decodes icons for newly listed apps and forgets removed ones. */
    private fun loadIcons(outcome: ScanOutcome): Map<String, ImageBitmap> {
        val pm = getApplication<Application>().packageManager
        val listed = outcome.apps.mapTo(HashSet()) { it.app.packageName }
        iconCache.keys.retainAll(listed)
        for (pkg in listed) {
            if (pkg in iconCache) continue
            val bitmap = try {
                pm.getApplicationIcon(pkg).toBitmap(ICON_PX, ICON_PX).asImageBitmap()
            } catch (e: Exception) {
                null // removed meanwhile, or a broken icon: show the row without one
            } ?: continue
            iconCache[pkg] = bitmap
        }
        return HashMap(iconCache)
    }

    override fun onCleared() {
        cleared = true
        getApplication<Application>().unregisterReceiver(packageReceiver)
        worker.shutdownNow()
    }
}
