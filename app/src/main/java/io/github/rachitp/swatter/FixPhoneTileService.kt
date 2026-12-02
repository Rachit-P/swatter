package io.github.rachitp.swatter

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService

/**
 * "Fix phone" button in the swipe-down Quick Settings menu. A backup for the volume-button shortcut, which
 * needs Android 11+ and may be missing from some phone makers' Accessibility settings. Tiles work on every brand.
 */
class FixPhoneTileService : TileService() {
    override fun onTileAdded() = TileStatus.set(this, true)

    override fun onTileRemoved() = TileStatus.set(this, false)

    override fun onStartListening() {
        // Only tiles that are in the menu get bound, so this also repairs a lost or missed "added" record.
        TileStatus.set(this, true)
        val tile = qsTile ?: return
        tile.state = Tile.STATE_INACTIVE
        tile.label = getString(R.string.tile_label)
        tile.updateTile()
    }

    override fun onClick() {
        // On a locked phone, ask for the PIN first, then open the screen.
        if (isLocked) unlockAndRun { openCleanup() } else openCleanup()
    }

    @SuppressLint("StartActivityAndCollapseDeprecated")
    private fun openCleanup() {
        val intent = Intent(this, CleanupActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (Build.VERSION.SDK_INT >= 34) {
            // Android 14+ only accepts a PendingIntent here. Apps targeting Android 15+ must also say, as the
            // PendingIntent's creator, that it may start an activity while we're in the background.
            val options = android.app.ActivityOptions.makeBasic()
                .setPendingIntentCreatorBackgroundActivityStartMode(
                    android.app.ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED,
                )
                .toBundle()
            val pending = PendingIntent.getActivity(
                this,
                0,
                intent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                options,
            )
            startActivityAndCollapse(pending)
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }
}
