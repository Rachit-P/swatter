package io.github.rachitp.swatter

import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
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
    /** Runs scans only, so a rescan (after a removal, a retry or an install) never waits behind icon decoding. */
    private val worker = Executors.newSingleThreadExecutor()
    private val iconWorker = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())
    private var cleared = false

    var state by mutableStateOf<CleanupState>(machine.state)
        private set

    /**
     * App icons, decoded on [iconWorker] and only for rows that have been on screen. Loading an icon means reading
     * another app's APK, so it must stay off the main thread; decoding every listed app up front cost time and
     * ~64 KB per app for rows the owner may never scroll to. A state map, so only the row whose icon arrived redraws.
     */
    val icons = mutableStateMapOf<String, ImageBitmap>()

    /** Main thread only. Packages whose icon is loaded or on its way, so each is decoded once. */
    private val iconRequested = HashSet<String>()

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
                if (cleared) return@post
                transition { machine.onScanFinished(id, outcome) }
                // Prune against what is actually shown: a stale scan's result is ignored by the machine.
                (machine.state as? CleanupState.Ready)?.let { ready ->
                    forgetIconsExcept(ready.apps.mapTo(HashSet()) { it.app.packageName })
                }
            }
        }
    }

    /** Main thread. Called by each row when it first appears; decodes its icon on [iconWorker]. */
    fun loadIcon(pkg: String) {
        if (cleared || !iconRequested.add(pkg)) return
        val pm = getApplication<Application>().packageManager
        iconWorker.execute {
            val bitmap = try {
                pm.getApplicationIcon(pkg).toBitmap(ICON_PX, ICON_PX).asImageBitmap()
            } catch (e: Exception) {
                null // removed meanwhile, or a broken icon: show the row without one
            } ?: return@execute
            // Skip if the app was removed (and forgotten) while its icon was decoding.
            main.post { if (!cleared && pkg in iconRequested) icons[pkg] = bitmap }
        }
    }

    /** Main thread. Drops icons of apps no longer listed, so a reinstalled app gets its new icon. */
    private fun forgetIconsExcept(listed: Set<String>) {
        iconRequested.retainAll(listed)
        icons.keys.retainAll(listed)
    }

    override fun onCleared() {
        cleared = true
        getApplication<Application>().unregisterReceiver(packageReceiver)
        worker.shutdownNow()
        iconWorker.shutdownNow()
    }
}
