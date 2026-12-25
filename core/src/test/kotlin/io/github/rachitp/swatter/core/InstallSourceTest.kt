package io.github.rachitp.swatter.core

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class InstallSourceTest {
    private val play = "com.android.vending"

    @Test
    fun android13SaysWhereTheAppCameFrom() {
        assertTrue("local file", InstallSource.isFile(3, "com.google.android.packageinstaller"))
        assertTrue("downloaded file", InstallSource.isFile(4, "com.google.android.packageinstaller"))
        assertFalse("store", InstallSource.isFile(2, play))
        assertFalse("other, e.g. a computer", InstallSource.isFile(1, null))
    }

    @Test
    fun olderVersionsGoByTheInstaller() {
        assertTrue(InstallSource.isFile(null, "com.android.packageinstaller"))
        assertTrue(InstallSource.isFile(null, "com.miui.packageinstaller"))
        assertFalse(InstallSource.isFile(null, play))
        assertFalse(InstallSource.isFile(null, "com.sec.android.app.samsungapps"))
    }

    @Test
    fun anUnspecifiedSourceFallsBackToTheInstaller() {
        assertTrue(InstallSource.isFile(0, "com.google.android.packageinstaller"))
        assertFalse(InstallSource.isFile(0, play))
    }

    @Test
    fun anUnknownOriginIsNotFlagged() {
        assertFalse(InstallSource.isFile(null, null))
        assertFalse(InstallSource.isFile(0, null))
    }
}
