package io.github.rachitp.swatter

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.provider.Settings

/**
 * Android has no public action for the list of device admin apps. This is the screen its own uninstaller opens from
 * "Manage device admin apps".
 */
fun deviceAdminListIntent(): Intent =
    Intent().setClassName("com.android.settings", "com.android.settings.Settings\$DeviceAdminSettingsActivity")

/** Opens the list where the owner switches a device admin app off, or Security settings if the phone hides the list. */
fun openDeviceAdminSettings(context: Context) {
    for (intent in listOf(deviceAdminListIntent(), Intent(Settings.ACTION_SECURITY_SETTINGS))) {
        try {
            context.startActivity(intent)
            return
        } catch (e: ActivityNotFoundException) {
            // This phone's maker moved the screen: try the next one.
        } catch (e: SecurityException) {
            // The same, but the screen exists and isn't open to other apps.
        }
    }
}
