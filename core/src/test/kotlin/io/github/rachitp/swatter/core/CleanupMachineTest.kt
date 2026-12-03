package io.github.rachitp.swatter.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CleanupMachineTest {
    private fun ranked(vararg pkgs: String) =
        pkgs.map { RankedApp(AppSnapshot(it, it, 0, false, false, true), emptySet()) }

    private fun outcome(vararg pkgs: String) = ScanOutcome(ranked(*pkgs), usageAccessGranted = true)

    private fun ready(m: CleanupMachine) = m.state as CleanupState.Ready

    @Test
    fun startsScanningAndShowsResult() {
        val m = CleanupMachine()
        assertEquals(CleanupState.Scanning, m.state)
        val id = m.onResumed()!!
        assertNull(m.onScanFinished(id, outcome("a")))
        assertEquals(listOf("a"), ready(m).apps.map { it.app.packageName })
    }

    @Test
    fun requestsWhileScanningAreCoalescedIntoOneFollowUp() {
        val m = CleanupMachine()
        val first = m.onResumed()!!
        assertNull(m.onResumed())
        assertNull(m.onPackagesChanged())
        assertNull(m.onResumed())
        val followUp = m.onScanFinished(first, outcome("a"))
        assertNotNull(followUp)
        assertNull("only one follow-up", m.onScanFinished(followUp!!, outcome("a")))
        assertFalse(m.isScanning)
    }

    @Test
    fun firstScanFailingShowsFailedAndRetryRecovers() {
        val m = CleanupMachine()
        m.onScanFinished(m.onResumed()!!, null)
        assertEquals(CleanupState.Failed, m.state)
        val id = m.retry()!!
        assertEquals(CleanupState.Scanning, m.state)
        m.onScanFinished(id, outcome("a"))
        assertTrue(m.state is CleanupState.Ready)
    }

    @Test
    fun laterScanFailingKeepsLastList() {
        val m = CleanupMachine()
        m.onScanFinished(m.onResumed()!!, outcome("a"))
        m.onScanFinished(m.onResumed()!!, null)
        assertEquals(listOf("a"), ready(m).apps.map { it.app.packageName })
    }

    @Test
    fun removalBlocksDoubleTapUntilNewScan() {
        val m = CleanupMachine()
        m.onScanFinished(m.onResumed()!!, outcome("a", "b"))
        assertTrue(m.beginRemoval("a"))
        assertFalse("second tap ignored", m.beginRemoval("a"))
        assertFalse("other rows locked too", m.beginRemoval("b"))
        assertEquals("a", ready(m).pendingRemoval)

        // Dialog closes: screen resumes and rescans.
        m.onScanFinished(m.onResumed()!!, outcome("b"))
        assertNull(ready(m).pendingRemoval)
        assertTrue(m.beginRemoval("b"))
    }

    @Test
    fun scanStartedBeforeTapDoesNotClearPendingRemoval() {
        val m = CleanupMachine()
        m.onScanFinished(m.onResumed()!!, outcome("a"))
        val inFlight = m.onResumed()!! // e.g. shortcut pressed again
        assertTrue(m.beginRemoval("a")) // tapped while that scan runs
        m.onScanFinished(inFlight, outcome("a"))
        assertEquals("stale scan must keep the lock", "a", ready(m).pendingRemoval)
    }

    @Test
    fun packageRemovedBroadcastDuringScanTriggersFollowUpThatClearsPending() {
        val m = CleanupMachine()
        m.onScanFinished(m.onResumed()!!, outcome("a"))
        m.beginRemoval("a")
        val afterDialog = m.onResumed()!!
        assertNull(m.onPackagesChanged()) // uninstall finished while the scan ran
        val followUp = m.onScanFinished(afterDialog, outcome("a"))!! // scan raced the uninstall
        assertEquals("app is mid-uninstall: keep Remove locked until the follow-up", "a", ready(m).pendingRemoval)
        m.onScanFinished(followUp, outcome())
        assertTrue(ready(m).apps.isEmpty())
        assertNull(ready(m).pendingRemoval)
    }

    @Test
    fun removalNotStartedUnlocks() {
        val m = CleanupMachine()
        m.onScanFinished(m.onResumed()!!, outcome("a"))
        m.beginRemoval("a")
        m.removalNotStarted()
        assertNull(ready(m).pendingRemoval)
    }

    @Test
    fun cannotRemoveWhileScanningOrUnknownApp() {
        val m = CleanupMachine()
        assertFalse(m.beginRemoval("a"))
        m.onScanFinished(m.onResumed()!!, outcome("a"))
        assertFalse(m.beginRemoval("zzz"))
    }

    @Test
    fun staleScanIdIsIgnored() {
        val m = CleanupMachine()
        val id = m.onResumed()!!
        assertNull(m.onScanFinished(id + 5, outcome("x")))
        assertEquals(CleanupState.Scanning, m.state)
        assertTrue(m.isScanning)
    }

    @Test
    fun resumingAfterFailureShowsScanningNotTryAgain() {
        val m = CleanupMachine()
        m.onScanFinished(m.onResumed()!!, null)
        assertEquals(CleanupState.Failed, m.state)
        val id = m.onResumed()!! // e.g. shortcut pressed again
        assertEquals(CleanupState.Scanning, m.state)
        assertNull(m.onScanFinished(id, outcome("a")))
        assertFalse(m.isScanning)
    }

    @Test
    fun packageChangeAfterFailureAlsoShowsScanning() {
        val m = CleanupMachine()
        m.onScanFinished(m.onResumed()!!, null)
        assertNotNull(m.onPackagesChanged())
        assertEquals(CleanupState.Scanning, m.state)
    }

    @Test
    fun cancelledUninstallUnlocksAfterOneScan() {
        val m = CleanupMachine()
        m.onScanFinished(m.onResumed()!!, outcome("a"))
        m.beginRemoval("a")
        assertNull(m.onScanFinished(m.onResumed()!!, outcome("a"))) // owner tapped Cancel
        assertNull(ready(m).pendingRemoval)
    }
}
