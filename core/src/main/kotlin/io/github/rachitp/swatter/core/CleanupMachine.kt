package io.github.rachitp.swatter.core

/** What the clean-up screen is showing. Explicit, so "still scanning" can never look like "no apps found". */
sealed interface CleanupState {
    data object Scanning : CleanupState

    /** The first scan failed, so there is nothing to show. The owner can try again. */
    data object Failed : CleanupState

    data class Ready(
        val apps: List<RankedApp>,
        val usageAccessGranted: Boolean,
        /** Package whose uninstall dialog is open. Remove buttons stay disabled until a later scan settles it. */
        val pendingRemoval: String? = null,
    ) : CleanupState
}

data class ScanOutcome(val apps: List<RankedApp>, val usageAccessGranted: Boolean)

/**
 * The clean-up screen's state machine, kept free of Android so every transition is unit tested.
 * Call it from one thread only (the main thread). Methods that return an `Int` scan id ask the caller to run
 * that scan and report back with [onScanFinished]; `null` means nothing to start.
 *
 * Rules:
 * - At most one scan runs at a time. Requests while one runs are coalesced into a single follow-up scan.
 * - A pending removal is cleared only by a scan that *started after* the owner tapped Remove; an older scan
 *   can't know whether the app is gone. If a follow-up scan is already queued when that scan finishes (e.g. the
 *   "package removed" broadcast arrived while it ran), its list is already out of date, so the lock is kept until
 *   the follow-up settles it; otherwise Remove would re-enable on an app that is mid-uninstall.
 * - Whenever a scan starts from [CleanupState.Failed], the screen shows [CleanupState.Scanning], so "Try again"
 *   is never on screen while a scan is already running.
 * - A failed scan keeps the last good list; with no list yet, the screen shows [CleanupState.Failed].
 */
class CleanupMachine {
    var state: CleanupState = CleanupState.Scanning
        private set

    private var lastIssuedId = 0
    private var runningId: Int? = null
    private var followUpRequested = false

    /** Scans with an id at or below this started before the open uninstall dialog was requested. */
    private var removalRequestedAfterScan = 0

    val isScanning: Boolean get() = runningId != null

    /** Screen came to the front: first open, back from the uninstall dialog, or volume shortcut pressed again. */
    fun onResumed(): Int? = requestScan()

    /** An app was installed or removed while the screen exists. */
    fun onPackagesChanged(): Int? = requestScan()

    fun retry(): Int? = requestScan()

    fun onScanFinished(id: Int, outcome: ScanOutcome?): Int? {
        if (id != runningId) return null
        runningId = null
        val current = state
        val keptPending = (current as? CleanupState.Ready)?.pendingRemoval
            ?.takeIf { id <= removalRequestedAfterScan || followUpRequested }
        state = when {
            outcome != null -> CleanupState.Ready(outcome.apps, outcome.usageAccessGranted, keptPending)
            current is CleanupState.Ready -> current.copy(pendingRemoval = keptPending)
            else -> CleanupState.Failed
        }
        return if (followUpRequested) start() else null
    }

    /** Returns true if the caller should open the uninstall dialog for [pkg]. */
    fun beginRemoval(pkg: String): Boolean {
        val ready = state as? CleanupState.Ready ?: return false
        if (ready.pendingRemoval != null) return false
        if (ready.apps.none { it.app.packageName == pkg }) return false
        state = ready.copy(pendingRemoval = pkg)
        removalRequestedAfterScan = lastIssuedId
        return true
    }

    /** The uninstall dialog couldn't be opened. */
    fun removalNotStarted() {
        val ready = state as? CleanupState.Ready ?: return
        state = ready.copy(pendingRemoval = null)
    }

    private fun requestScan(): Int? {
        if (runningId != null) {
            followUpRequested = true
            return null
        }
        return start()
    }

    private fun start(): Int {
        if (state is CleanupState.Failed) state = CleanupState.Scanning
        followUpRequested = false
        val id = ++lastIssuedId
        runningId = id
        return id
    }
}
