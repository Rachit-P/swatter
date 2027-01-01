package io.github.rachitp.swatter

import android.app.AppOpsManager
import android.app.admin.DevicePolicyManager
import android.app.usage.StorageStatsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import android.os.Process
import android.os.UserHandle
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import io.github.rachitp.swatter.core.AppSnapshot
import io.github.rachitp.swatter.core.InstallSource
import io.github.rachitp.swatter.core.ScreenEvent
import io.github.rachitp.swatter.core.ScreenEventType
import io.github.rachitp.swatter.core.ScreenTime

/** One scan. [usageAccess] is read once, together with the data it governs, so the two can't disagree. */
data class ScanResult(val apps: List<AppSnapshot>, val usageAccess: Boolean)

/** Reads what Android lets a normal app see about other installed apps. */
class AppScanner(private val context: Context) {
    private val pm: PackageManager = context.packageManager
    private val appOps = context.getSystemService(AppOpsManager::class.java)!!
    private val storageStats by lazy { context.getSystemService(StorageStatsManager::class.java)!! }

    /**
     * The usage op has three states, not two: MODE_DEFAULT means "decided by the PACKAGE_USAGE_STATS permission"
     * (e.g. after `pm grant`), so it must fall back to the permission check rather than count as "no".
     */
    fun hasUsageAccess(): Boolean =
        when (opMode(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)) {
            AppOpsManager.MODE_ALLOWED -> true
            AppOpsManager.MODE_DEFAULT ->
                context.checkSelfPermission(android.Manifest.permission.PACKAGE_USAGE_STATS) ==
                    PackageManager.PERMISSION_GRANTED
            else -> false
        }

    /**
     * Lists the apps the owner can remove: system apps and [excludedPackages] are skipped *before* any per-app work.
     * A phone typically has a few hundred system packages and far fewer downloaded ones, and every per-app field
     * below costs at least one call into the system (storage stats also hit the disk), so this is most of the
     * scan's cost. Install times and launcher icons come from one bulk query each instead of one call per app.
     */
    fun scan(
        nowMillis: Long = System.currentTimeMillis(),
        recentWindowMillis: Long = 15 * 60 * 1000L,
        excludedPackages: Set<String> = emptySet(),
    ): ScanResult {
        val usage = hasUsageAccess()
        val lastForeground = if (usage) lastOnScreenTimes(nowMillis - recentWindowMillis, nowMillis) else emptyMap()
        val withIcon = packagesWithLauncherIcon()
        val deviceAdmins = deviceAdminPackages()
        val withAccessibility = accessibilityPackages()
        // One read of a setting for all apps, which any app may do.
        val withNotifications = NotificationManagerCompat.getEnabledListenerPackages(context)
        val homeScreen = homeScreenPackage()
        val apps = installedPackages().mapNotNull { pkgInfo ->
            val info = pkgInfo.applicationInfo ?: return@mapNotNull null
            val pkg = info.packageName
            if (isSystem(info) || pkg in excludedPackages) return@mapNotNull null
            AppSnapshot(
                packageName = pkg,
                label = info.loadLabel(pm).toString(),
                installedAtMillis = pkgInfo.firstInstallTime,
                isSystemApp = false,
                canDrawOverlays = canDrawOverlays(info),
                hasLauncherIcon = pkg in withIcon,
                lastForegroundMillis = lastForeground[pkg],
                storageBytes = if (usage) storageBytes(info) else null,
                installedFromFile = installedFromFile(pkg),
                isDeviceAdmin = pkg in deviceAdmins,
                hasAccessibilityAccess = pkg in withAccessibility,
                hasNotificationAccess = pkg in withNotifications,
                isHomeScreen = pkg == homeScreen,
            )
        }
        return ScanResult(apps, usage)
    }

    private fun isSystem(info: ApplicationInfo) =
        info.flags and (ApplicationInfo.FLAG_SYSTEM or ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0

    @Suppress("DEPRECATION")
    private fun installedPackages(): List<PackageInfo> =
        if (Build.VERSION.SDK_INT >= 33) {
            pm.getInstalledPackages(PackageManager.PackageInfoFlags.of(0))
        } else {
            pm.getInstalledPackages(0)
        }

    /** Packages with an icon in the app drawer: one query for all apps, instead of a lookup per app. */
    @Suppress("DEPRECATION")
    private fun packagesWithLauncherIcon(): Set<String> {
        val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val found = if (Build.VERSION.SDK_INT >= 33) {
            pm.queryIntentActivities(launcher, PackageManager.ResolveInfoFlags.of(0))
        } else {
            pm.queryIntentActivities(launcher, 0)
        }
        return found.mapTo(HashSet()) { it.activityInfo.packageName }
    }

    /** Apps switched on as device admins. Android lets any app read this list, and it is one call for all apps. */
    private fun deviceAdminPackages(): Set<String> =
        context.getSystemService(DevicePolicyManager::class.java)?.activeAdmins
            ?.mapTo(HashSet()) { it.packageName }
            .orEmpty()

    /**
     * Apps with an accessibility service switched on, read from the setting itself, which any app may read. Asking
     * AccessibilityManager instead misses services that aren't running at that moment and, on Android 11, ones that
     * declare no feedback type, so a scam app could stay off the list.
     */
    private fun accessibilityPackages(): Set<String> =
        Settings.Secure.getString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
            ?.split(':')
            ?.mapNotNullTo(HashSet()) { ComponentName.unflattenFromString(it)?.packageName }
            .orEmpty()

    /**
     * The app that opens when the owner goes to the home screen. While no choice has been made between several,
     * this is Android's own "choose an app" screen, which is a system app and so never on the list.
     */
    @Suppress("DEPRECATION")
    private fun homeScreenPackage(): String? {
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val found = if (Build.VERSION.SDK_INT >= 33) {
            pm.resolveActivity(home, PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong()))
        } else {
            pm.resolveActivity(home, PackageManager.MATCH_DEFAULT_ONLY)
        }
        return found?.activityInfo?.packageName
    }

    private fun installedFromFile(pkg: String): Boolean = try {
        if (Build.VERSION.SDK_INT >= 30) {
            val source = pm.getInstallSourceInfo(pkg)
            InstallSource.isFile(
                packageSource = if (Build.VERSION.SDK_INT >= 33) source.packageSource else null,
                installer = source.installingPackageName,
            )
        } else {
            @Suppress("DEPRECATION")
            InstallSource.isFile(packageSource = null, installer = pm.getInstallerPackageName(pkg))
        }
    } catch (e: PackageManager.NameNotFoundException) {
        false // uninstalled while the scan was running
    } catch (e: IllegalArgumentException) {
        false // the same, before Android 11
    }

    /** "Display over other apps" is an app-op, so we read the op mode rather than the permission. */
    fun canDrawOverlays(info: ApplicationInfo): Boolean =
        when (opMode(AppOpsManager.OPSTR_SYSTEM_ALERT_WINDOW, info.uid, info.packageName)) {
            AppOpsManager.MODE_ALLOWED -> true
            AppOpsManager.MODE_DEFAULT ->
                pm.checkPermission(android.Manifest.permission.SYSTEM_ALERT_WINDOW, info.packageName) ==
                    PackageManager.PERMISSION_GRANTED
            else -> false
        }

    /** Raw overlay op mode for another package, for test diagnostics. */
    fun overlayModeForDebug(pkg: String): Int {
        val uid = pm.getApplicationInfo(pkg, 0).uid
        return opMode(AppOpsManager.OPSTR_SYSTEM_ALERT_WINDOW, uid, pkg)
    }

    @Suppress("DEPRECATION")
    private fun opMode(op: String, uid: Int, pkg: String): Int = try {
        if (Build.VERSION.SDK_INT >= 29) {
            appOps.unsafeCheckOpNoThrow(op, uid, pkg)
        } else {
            appOps.checkOpNoThrow(op, uid, pkg)
        }
    } catch (e: SecurityException) {
        AppOpsManager.MODE_ERRORED
    }

    private fun lastOnScreenTimes(from: Long, to: Long): Map<String, Long> {
        val usm = context.getSystemService(UsageStatsManager::class.java) ?: return emptyMap()
        val collected = ArrayList<ScreenEvent>()
        val events = usm.queryEvents(from, to)
        val event = UsageEvents.Event()
        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            val type = when (event.eventType) {
                EVENT_MOVE_TO_FOREGROUND -> ScreenEventType.CAME_TO_FRONT
                EVENT_MOVE_TO_BACKGROUND -> ScreenEventType.LEFT_FRONT
                EVENT_ACTIVITY_STOPPED -> ScreenEventType.STOPPED
                else -> null
            } ?: continue
            collected += ScreenEvent(event.packageName, type, event.timeStamp, event.className)
        }
        return ScreenTime.lastOnScreen(collected, to)
    }

    private fun storageBytes(info: ApplicationInfo): Long? = try {
        val stats = storageStats.queryStatsForPackage(info.storageUuid, info.packageName, UserHandle.getUserHandleForUid(info.uid))
        stats.appBytes + stats.dataBytes + stats.cacheBytes
    } catch (e: Exception) {
        null
    }

    private companion object {
        // Raw values so they work on every API level: 1/2 are MOVE_TO_FOREGROUND/BACKGROUND (renamed
        // ACTIVITY_RESUMED/PAUSED in API 29), 23 is ACTIVITY_STOPPED (API 29+).
        const val EVENT_MOVE_TO_FOREGROUND = 1
        const val EVENT_MOVE_TO_BACKGROUND = 2
        const val EVENT_ACTIVITY_STOPPED = 23
    }
}
