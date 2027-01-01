package io.github.rachitp.swatter.core

/** A warning shown next to an app. Each one is something an owner can understand from a picture or one sentence. */
enum class Badge {
    /** Allowed to draw over other apps: the main way pop-up ads appear. */
    SHOWS_OVER_OTHER_APPS,

    /** Was on screen in the last few minutes, e.g. when the owner saw the ads. */
    OPEN_RECENTLY,

    /** Takes a lot of storage. */
    USES_LOTS_OF_SPACE,

    /** Installed, but has no icon on the home screen. Common adware trick. */
    HIDDEN_FROM_HOME_SCREEN,

    /** Installed by opening a file, so no app store checked it. */
    NOT_FROM_APP_STORE,

    /** A device admin app: Android won't uninstall it until the owner switches that off in Settings. */
    BLOCKS_REMOVAL,

    /** Switched on in Accessibility settings, so it can read the screen and tap on it. Scam apps ask for this. */
    CAN_CONTROL_PHONE,

    /** Has "Notification access", so it sees every notification. Scam apps ask for this to read messages and codes. */
    CAN_READ_NOTIFICATIONS,

    /** Is the phone's home screen now, in place of the one it came with. Junk launchers do this to show ads. */
    REPLACED_HOME_SCREEN,
}

enum class Risk { LOW, MEDIUM, HIGH }

data class RankedApp(
    val app: AppSnapshot,
    val badges: Set<Badge>,
    /** How long before the scan the app was last on screen. Set only with [Badge.OPEN_RECENTLY]. */
    val onScreenAgoMillis: Long? = null,
) {
    val risk: Risk
        get() {
            // The home screen is on screen all the time, so for that app "open recently" says nothing new.
            val counted = if (Badge.REPLACED_HOME_SCREEN in badges) badges - Badge.OPEN_RECENTLY else badges
            return when {
                counted.size >= 2 -> Risk.HIGH
                counted.size == 1 -> Risk.MEDIUM
                else -> Risk.LOW
            }
        }
}

data class AnalyzerConfig(
    /** How far back counts as "open recently". */
    val recentWindowMillis: Long = 15 * 60 * 1000L,
    /** Storage above this counts as "a lot of space". */
    val largeStorageBytes: Long = 500L * 1024 * 1024,
    /** Packages never shown, e.g. Swatter itself. */
    val excludedPackages: Set<String> = emptySet(),
)

object Analyzer {
    /**
     * Returns the apps the owner can remove, each with its warning badges. Apps that were on screen recently come
     * first, the latest at the top, because the owner opens Swatter right after a pop-up. The rest follow, newest
     * install first.
     * System apps and excluded packages are left out because the owner can't (or shouldn't) remove them.
     */
    fun rank(
        apps: List<AppSnapshot>,
        nowMillis: Long,
        config: AnalyzerConfig = AnalyzerConfig(),
    ): List<RankedApp> =
        apps.asSequence()
            .filter { !it.isSystemApp && it.packageName !in config.excludedPackages }
            .map { RankedApp(it, badgesFor(it, nowMillis, config), onScreenAgo(it, nowMillis, config)) }
            .sortedWith(
                compareBy<RankedApp> { it.onScreenAgoMillis ?: Long.MAX_VALUE }
                    .thenByDescending { it.app.installedAtMillis }
                    .thenBy { it.app.label.lowercase() },
            )
            .toList()

    fun badgesFor(app: AppSnapshot, nowMillis: Long, config: AnalyzerConfig = AnalyzerConfig()): Set<Badge> {
        val badges = linkedSetOf<Badge>()
        if (app.canDrawOverlays) badges += Badge.SHOWS_OVER_OTHER_APPS
        if (onScreenAgo(app, nowMillis, config) != null) badges += Badge.OPEN_RECENTLY
        val size = app.storageBytes
        if (size != null && size >= config.largeStorageBytes) badges += Badge.USES_LOTS_OF_SPACE
        if (!app.hasLauncherIcon) badges += Badge.HIDDEN_FROM_HOME_SCREEN
        if (app.installedFromFile) badges += Badge.NOT_FROM_APP_STORE
        if (app.isDeviceAdmin) badges += Badge.BLOCKS_REMOVAL
        if (app.hasAccessibilityAccess) badges += Badge.CAN_CONTROL_PHONE
        if (app.hasNotificationAccess) badges += Badge.CAN_READ_NOTIFICATIONS
        if (app.isHomeScreen) badges += Badge.REPLACED_HOME_SCREEN
        return badges
    }

    /** Null when the app wasn't on screen within the recent window, or when that isn't known. */
    private fun onScreenAgo(app: AppSnapshot, nowMillis: Long, config: AnalyzerConfig): Long? =
        app.lastForegroundMillis?.let { nowMillis - it }?.takeIf { it in 0..config.recentWindowMillis }
}
