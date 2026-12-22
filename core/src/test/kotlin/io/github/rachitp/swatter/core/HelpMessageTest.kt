package io.github.rachitp.swatter.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HelpMessageTest {
    private fun app(name: String, vararg badges: Badge) =
        RankedApp(AppSnapshot("com.$name", name, 0, false, false, true), badges.toSet())

    private fun build(vararg apps: RankedApp) =
        HelpMessage.build(apps.toList(), "Please help", { it.name }, { "+$it more" })

    @Test
    fun namesFlaggedAppsWithTheirWarningsWorstFirst() {
        val text = build(
            app("calm"),
            app("one", Badge.USES_LOTS_OF_SPACE),
            app("bad", Badge.SHOWS_OVER_OTHER_APPS, Badge.HIDDEN_FROM_HOME_SCREEN),
        )
        assertEquals(
            """
            Please help

            • bad (com.bad)
               ⚠ SHOWS_OVER_OTHER_APPS
               ⚠ HIDDEN_FROM_HOME_SCREEN

            • one (com.one)
               ⚠ USES_LOTS_OF_SPACE
            """.trimIndent(),
            text,
        )
    }

    @Test
    fun keepsNewestFirstAmongEquallySuspiciousApps() {
        val mentioned = HelpMessage.worthMentioning(
            listOf(app("newest", Badge.OPEN_RECENTLY), app("older", Badge.USES_LOTS_OF_SPACE)),
        )
        assertEquals(listOf("newest", "older"), mentioned.map { it.app.label })
    }

    @Test
    fun withoutWarningsNamesOnlyTheNewestFew() {
        val apps = (1..20).map { app("a$it") }
        assertEquals(apps.take(HelpMessage.MAX_APPS_WITHOUT_WARNINGS), HelpMessage.worthMentioning(apps))
    }

    @Test
    fun longListsAreCutAndSayHowManyAreLeft() {
        val text = build(*(1..13).map { app("a$it", Badge.OPEN_RECENTLY) }.toTypedArray())
        assertTrue(text.contains("com.a10)"))
        assertFalse(text.contains("com.a11)"))
        assertTrue(text.endsWith("+3 more"))
    }
}
