package io.github.rachitp.swatter.core

/** Setup step 3: is the "Fix phone" button in the swipe-down menu? */
enum class TileSetupState {
    /** Not in the menu; offer the one-tap "Add" button. */
    NOT_ADDED,

    /** The system "Add tile?" dialog is open. The Add button is disabled so it can't be opened twice. */
    REQUESTING,

    /** In the menu. */
    ADDED,

    /** The one-tap request isn't available or failed: show the manual "swipe down, Edit, drag" steps. */
    NEEDS_MANUAL,
}

enum class TileRequestResult { ADDED, ALREADY_ADDED, DISMISSED, ERROR }

/**
 * Transitions for [TileSetupState]. Whether the tile is in the menu comes from the tile service's own
 * added/removed callbacks (persisted), not from our request's answer, so removing the tile later or adding it
 * by hand is reflected too.
 */
object TileSetup {
    fun onResume(current: TileSetupState, tileInMenu: Boolean, canRequest: Boolean): TileSetupState = when {
        tileInMenu -> TileSetupState.ADDED
        current == TileSetupState.REQUESTING -> TileSetupState.REQUESTING // still waiting for the dialog's answer
        !canRequest || current == TileSetupState.NEEDS_MANUAL -> TileSetupState.NEEDS_MANUAL
        else -> TileSetupState.NOT_ADDED
    }

    /** Returns the new state, or null if a request must not be started now. */
    fun onRequest(current: TileSetupState): TileSetupState? =
        if (current == TileSetupState.NOT_ADDED) TileSetupState.REQUESTING else null

    fun onResult(current: TileSetupState, result: TileRequestResult): TileSetupState {
        if (current != TileSetupState.REQUESTING) return current // late or duplicate answer
        return when (result) {
            TileRequestResult.ADDED, TileRequestResult.ALREADY_ADDED -> TileSetupState.ADDED
            TileRequestResult.DISMISSED -> TileSetupState.NOT_ADDED
            TileRequestResult.ERROR -> TileSetupState.NEEDS_MANUAL
        }
    }
}
