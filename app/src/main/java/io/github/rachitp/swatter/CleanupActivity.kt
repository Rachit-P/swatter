package io.github.rachitp.swatter

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels

/** The screen the owner reaches by holding both volume buttons. State lives in [CleanupViewModel]. */
class CleanupActivity : ComponentActivity() {
    private val vm: CleanupViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            SwatterTheme {
                CleanupScreen(
                    state = vm.state,
                    iconFor = { pkg -> vm.icons[pkg] },
                    onIconNeeded = vm::loadIcon,
                    onRemove = ::requestUninstall,
                    onUnblockRemoval = { openDeviceAdminSettings(this) },
                    onClose = ::finish,
                    onRetry = vm::retry,
                    onAskForHelp = { apps -> startActivity(askForHelpIntent(resources, apps)) },
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Back from the uninstall dialog (removed or cancelled) or from the device admin list, or the shortcut was pressed again.
        vm.onResumed()
    }

    private fun requestUninstall(pkg: String) {
        if (!vm.beginRemoval(pkg)) return
        // Android always asks the owner to confirm; a normal app can't uninstall silently.
        @Suppress("DEPRECATION")
        val intent = Intent(Intent.ACTION_DELETE, Uri.parse("package:$pkg"))
        try {
            startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            vm.removalNotStarted()
        }
    }
}
