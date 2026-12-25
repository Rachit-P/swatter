package io.github.rachitp.swatter.core

/**
 * Tells apps installed by opening a file (an APK from a browser, chat or file app) from apps installed by a store.
 *
 * Says "from a file" only when Android does. Apps whose origin is unknown, such as ones restored from an old phone or
 * installed by a computer, are not flagged, so the warning stays worth reading.
 */
object InstallSource {
    // PackageInstaller.PACKAGE_SOURCE_*, which Android 13+ records for each install.
    private const val UNSPECIFIED = 0
    private const val LOCAL_FILE = 3
    private const val DOWNLOADED_FILE = 4

    /**
     * @param packageSource what Android 13+ recorded, or null on older versions.
     * @param installer the package that installed the app, or null if unknown.
     */
    fun isFile(packageSource: Int?, installer: String?): Boolean = when (packageSource) {
        LOCAL_FILE, DOWNLOADED_FILE -> true
        // Opening a file starts the phone's own installer screen: com.android.packageinstaller,
        // com.google.android.packageinstaller, or a phone maker's own, such as com.miui.packageinstaller.
        null, UNSPECIFIED -> installer != null && installer.endsWith(".packageinstaller")
        else -> false
    }
}
