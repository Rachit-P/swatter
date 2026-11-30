package io.github.rachitp.swatter

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.rachitp.swatter.core.Analyzer
import io.github.rachitp.swatter.core.AnalyzerConfig
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/** The screen the owner reaches by holding both volume buttons. */
class CleanupActivity : ComponentActivity() {
    private var state by mutableStateOf<CleanupState>(CleanupState.Scanning)
    private lateinit var worker: ExecutorService

    /** Number of scans started; only touched on the main thread. */
    private var scansStarted = 0

    /** Value of [scansStarted] when the open uninstall dialog was requested. */
    private var removalRequestedAfterScan = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        worker = Executors.newSingleThreadExecutor()
        setContent {
            SwatterTheme {
                CleanupScreen(
                    state = state,
                    iconFor = { pkg -> runCatching { packageManager.getApplicationIcon(pkg) }.getOrNull() },
                    onRemove = ::requestUninstall,
                    onClose = ::finish,
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Re-scan every time we come back, e.g. after the uninstall dialog closes (removed or cancelled).
        // The previous list stays on screen meanwhile, with Remove disabled if a removal is pending.
        val appContext = applicationContext
        val self = packageName
        val scanId = ++scansStarted
        worker.execute {
            val now = System.currentTimeMillis()
            val result = AppScanner(appContext).scan(now)
            val ranked = Analyzer.rank(result.apps, now, AnalyzerConfig(excludedPackages = setOf(self)))
            runOnUiThread {
                if (!isDestroyed) state = CleanupState.Ready(ranked, result.usageAccess, pendingAfter(scanId))
            }
        }
    }

    /**
     * A scan that started before the owner tapped Remove can't know whether the app is gone yet, so it keeps the
     * pending removal (and the disabled buttons). Only a scan started afterwards, i.e. after the dialog closed, clears it.
     */
    private fun pendingAfter(scanId: Int): String? {
        val pending = (state as? CleanupState.Ready)?.pendingRemoval ?: return null
        return if (scanId <= removalRequestedAfterScan) pending else null
    }

    override fun onDestroy() {
        worker.shutdownNow()
        super.onDestroy()
    }

    private fun requestUninstall(pkg: String) {
        val ready = state as? CleanupState.Ready ?: return
        if (ready.pendingRemoval != null) return // a dialog is already open; ignore double taps
        state = ready.copy(pendingRemoval = pkg)
        removalRequestedAfterScan = scansStarted
        // Android always asks the owner to confirm; a normal app can't uninstall silently.
        @Suppress("DEPRECATION")
        val intent = Intent(Intent.ACTION_DELETE, Uri.parse("package:$pkg"))
        try {
            startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            state = ready
        }
    }
}
