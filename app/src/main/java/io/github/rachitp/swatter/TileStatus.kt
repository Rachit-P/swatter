package io.github.rachitp.swatter

import android.content.Context

/**
 * Whether the "Fix phone" tile is in the swipe-down menu, as last reported by the system to the tile service
 * (onTileAdded / onTileRemoved / onStartListening). Survives restarts, unlike an in-memory flag.
 */
object TileStatus {
    private const val PREFS = "swatter"
    private const val KEY = "tile_in_menu"

    fun isInMenu(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY, false)

    fun set(context: Context, inMenu: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY, inMenu).apply()
    }
}
