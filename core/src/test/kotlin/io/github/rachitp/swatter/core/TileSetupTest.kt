package io.github.rachitp.swatter.core

import io.github.rachitp.swatter.core.TileSetupState.ADDED
import io.github.rachitp.swatter.core.TileSetupState.NEEDS_MANUAL
import io.github.rachitp.swatter.core.TileSetupState.NOT_ADDED
import io.github.rachitp.swatter.core.TileSetupState.REQUESTING
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TileSetupTest {
    @Test
    fun freshSetupOffersAdd() = assertEquals(NOT_ADDED, TileSetup.onResume(NOT_ADDED, tileInMenu = false, canRequest = true))

    @Test
    fun olderAndroidShowsManualSteps() =
        assertEquals(NEEDS_MANUAL, TileSetup.onResume(NOT_ADDED, tileInMenu = false, canRequest = false))

    @Test
    fun tileAlreadyInMenuIsDoneEvenAfterRestart() =
        assertEquals(ADDED, TileSetup.onResume(NOT_ADDED, tileInMenu = true, canRequest = true))

    @Test
    fun tileRemovedFromMenuLaterGoesBackToAdd() =
        assertEquals(NOT_ADDED, TileSetup.onResume(ADDED, tileInMenu = false, canRequest = true))

    @Test
    fun secondTapWhileDialogOpenIsIgnored() {
        val requesting = TileSetup.onRequest(NOT_ADDED)
        assertEquals(REQUESTING, requesting)
        assertNull(TileSetup.onRequest(REQUESTING!!))
    }

    @Test
    fun resumeWhileDialogOpenKeepsWaiting() =
        assertEquals(REQUESTING, TileSetup.onResume(REQUESTING, tileInMenu = false, canRequest = true))

    @Test
    fun answers() {
        assertEquals(ADDED, TileSetup.onResult(REQUESTING, TileRequestResult.ADDED))
        assertEquals(ADDED, TileSetup.onResult(REQUESTING, TileRequestResult.ALREADY_ADDED))
        assertEquals(NOT_ADDED, TileSetup.onResult(REQUESTING, TileRequestResult.DISMISSED))
        assertEquals(NEEDS_MANUAL, TileSetup.onResult(REQUESTING, TileRequestResult.ERROR))
    }

    @Test
    fun errorFallsBackToManualAndStaysThere() {
        val after = TileSetup.onResult(REQUESTING, TileRequestResult.ERROR)
        assertEquals(NEEDS_MANUAL, TileSetup.onResume(after, tileInMenu = false, canRequest = true))
        assertEquals(ADDED, TileSetup.onResume(after, tileInMenu = true, canRequest = true))
    }

    @Test
    fun lateAnswerIsIgnored() {
        assertEquals(ADDED, TileSetup.onResult(ADDED, TileRequestResult.DISMISSED))
        assertEquals(NOT_ADDED, TileSetup.onResult(NOT_ADDED, TileRequestResult.ADDED))
    }
}
