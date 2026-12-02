package io.github.rachitp.swatter

import android.app.Application
import android.os.Build
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import io.github.rachitp.swatter.core.TileRequestResult
import io.github.rachitp.swatter.core.TileSetup
import io.github.rachitp.swatter.core.TileSetupState

/** Setup screen state. Lives in a ViewModel so the "Add tile?" answer isn't lost if the screen is recreated. */
class SetupViewModel(app: Application) : AndroidViewModel(app) {
    var usageAccess by mutableStateOf(false)
        private set

    var tileState by mutableStateOf(TileSetupState.NOT_ADDED)
        private set

    fun onResumed() {
        val context = getApplication<Application>()
        usageAccess = AppScanner(context).hasUsageAccess()
        tileState = TileSetup.onResume(tileState, TileStatus.isInMenu(context), canRequest = Build.VERSION.SDK_INT >= 33)
    }

    /** Returns true if the caller should show the system "Add tile?" dialog. */
    fun beginTileRequest(): Boolean {
        val next = TileSetup.onRequest(tileState) ?: return false
        tileState = next
        return true
    }

    fun onTileRequestResult(result: TileRequestResult) {
        if (result == TileRequestResult.ADDED || result == TileRequestResult.ALREADY_ADDED) {
            TileStatus.set(getApplication(), true)
        }
        tileState = TileSetup.onResult(tileState, result)
    }
}
