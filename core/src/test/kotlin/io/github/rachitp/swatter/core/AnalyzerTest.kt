package io.github.rachitp.swatter.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AnalyzerTest {
    private val now = 1_000_000_000L
    private val minute = 60_000L

    private fun app(
        pkg: String,
        installedAt: Long = 0,
        system: Boolean = false,
        overlay: Boolean = false,
        icon: Boolean = true,
        lastFg: Long? = null,
        size: Long? = null,
    ) = AppSnapshot(pkg, pkg, installedAt, system, overlay, icon, lastFg, size)

    @Test
    fun sortsNewestInstallFirst() {
        val ranked = Analyzer.rank(
            listOf(app("old", installedAt = 1), app("newest", installedAt = 3), app("mid", installedAt = 2)),
            now,
        )
        assertEquals(listOf("newest", "mid", "old"), ranked.map { it.app.packageName })
    }

    @Test
    fun appsJustOnScreenComeFirstLatestAtTheTop() {
        val ranked = Analyzer.rank(
            listOf(
                app("newest", installedAt = 4),
                app("chat", installedAt = 3, lastFg = now - 5 * minute),
                app("oldAdware", installedAt = 1, lastFg = now - 20_000),
                app("yesterday", installedAt = 2, lastFg = now - 24 * 60 * minute),
            ),
            now,
        )
        assertEquals(listOf("oldAdware", "chat", "newest", "yesterday"), ranked.map { it.app.packageName })
        assertEquals(listOf(20_000L, 5 * minute, null, null), ranked.map { it.onScreenAgoMillis })
    }

    @Test
    fun leavesOutSystemAndExcludedApps() {
        val ranked = Analyzer.rank(
            listOf(app("sys", system = true), app("self"), app("game")),
            now,
            AnalyzerConfig(excludedPackages = setOf("self")),
        )
        assertEquals(listOf("game"), ranked.map { it.app.packageName })
    }

    @Test
    fun cleanAppHasNoBadges() {
        val ranked = Analyzer.rank(listOf(app("calm", lastFg = now - 60 * minute, size = 10)), now).single()
        assertTrue(ranked.badges.isEmpty())
        assertEquals(Risk.LOW, ranked.risk)
    }

    @Test
    fun adwarePatternIsHighRisk() {
        val ranked = Analyzer.rank(
            listOf(app("adware", overlay = true, icon = false, lastFg = now - 2 * minute, size = 900L * 1024 * 1024)),
            now,
        ).single()
        assertEquals(
            setOf(Badge.SHOWS_OVER_OTHER_APPS, Badge.OPEN_RECENTLY, Badge.USES_LOTS_OF_SPACE, Badge.HIDDEN_FROM_HOME_SCREEN),
            ranked.badges,
        )
        assertEquals(Risk.HIGH, ranked.risk)
    }

    @Test
    fun oneBadgeIsMediumRisk() {
        assertEquals(Risk.MEDIUM, Analyzer.rank(listOf(app("x", overlay = true)), now).single().risk)
    }

    @Test
    fun recentWindowBoundary() {
        val window = AnalyzerConfig().recentWindowMillis
        assertTrue(Badge.OPEN_RECENTLY in Analyzer.badgesFor(app("a", lastFg = now - window), now))
        assertTrue(Badge.OPEN_RECENTLY !in Analyzer.badgesFor(app("a", lastFg = now - window - 1), now))
    }

    @Test
    fun unknownUsageDataAddsNoBadges() {
        assertTrue(Analyzer.badgesFor(app("a", lastFg = null, size = null), now).isEmpty())
    }

    @Test
    fun anAppInstalledFromAFileGetsAWarning() {
        val ranked = Analyzer.rank(listOf(app("apk").copy(installedFromFile = true)), now).single()
        assertEquals(setOf(Badge.NOT_FROM_APP_STORE), ranked.badges)
        assertEquals("one warning alone isn't red", Risk.MEDIUM, ranked.risk)
    }

    @Test
    fun anAppThatBlocksItsOwnRemovalGetsAWarning() {
        val ranked = Analyzer.rank(listOf(app("admin").copy(isDeviceAdmin = true)), now).single()
        assertEquals(setOf(Badge.BLOCKS_REMOVAL), ranked.badges)
        assertEquals("one warning alone isn't red", Risk.MEDIUM, ranked.risk)
    }

    @Test
    fun anAppWithAccessibilityAccessGetsAWarning() {
        val ranked = Analyzer.rank(listOf(app("reader").copy(hasAccessibilityAccess = true)), now).single()
        assertEquals(setOf(Badge.CAN_CONTROL_PHONE), ranked.badges)
        assertEquals("a password manager with no other warning isn't red", Risk.MEDIUM, ranked.risk)
    }

    @Test
    fun anAppWithNotificationAccessGetsAWarning() {
        val ranked = Analyzer.rank(listOf(app("watch").copy(hasNotificationAccess = true)), now).single()
        assertEquals(setOf(Badge.CAN_READ_NOTIFICATIONS), ranked.badges)
        assertEquals("a smartwatch app with no other warning isn't red", Risk.MEDIUM, ranked.risk)
    }

    @Test
    fun theHomeScreenAppGetsAWarning() {
        val launcher = app("launcher").copy(isHomeScreen = true)
        val ranked = Analyzer.rank(listOf(launcher), now).single()
        assertEquals(setOf(Badge.REPLACED_HOME_SCREEN), ranked.badges)
        assertEquals(Risk.MEDIUM, ranked.risk)

        val justSeen = Analyzer.rank(listOf(launcher.copy(lastForegroundMillis = now - 1_000)), now).single()
        assertEquals(setOf(Badge.OPEN_RECENTLY, Badge.REPLACED_HOME_SCREEN), justSeen.badges)
        assertEquals("a home screen is always on screen, so that alone isn't red", Risk.MEDIUM, justSeen.risk)

        val withPopUps = launcher.copy(lastForegroundMillis = now - 1_000, canDrawOverlays = true)
        assertEquals(Risk.HIGH, Analyzer.rank(listOf(withPopUps), now).single().risk)
    }
}
