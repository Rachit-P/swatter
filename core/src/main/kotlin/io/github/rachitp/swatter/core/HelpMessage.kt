package io.github.rachitp.swatter.core

/**
 * The message the owner can send to someone they trust when they aren't sure which app to remove.
 *
 * Plain text, so it works in any messaging app. It names only the apps worth looking at, not everything on the
 * phone, and includes package names so the helper can look an app up.
 */
object HelpMessage {
    const val MAX_APPS = 10

    /** With no warnings at all, the newest few installs are still the best place to start. */
    const val MAX_APPS_WITHOUT_WARNINGS = 5

    /**
     * Apps to mention, most warnings first. Within that, and when nothing has a warning, the order of
     * [Analyzer.rank] is kept.
     */
    fun worthMentioning(ranked: List<RankedApp>): List<RankedApp> {
        val flagged = ranked.filter { it.badges.isNotEmpty() }
        return if (flagged.isEmpty()) {
            ranked.take(MAX_APPS_WITHOUT_WARNINGS)
        } else {
            flagged.sortedByDescending { it.badges.size } // stable, so the ranking is kept
        }
    }

    /** The wording comes from the caller, so it is in the owner's language. */
    fun build(
        ranked: List<RankedApp>,
        intro: String,
        badgeText: (Badge) -> String,
        moreText: (Int) -> String,
    ): String {
        val mentioned = worthMentioning(ranked)
        val left = mentioned.size - MAX_APPS
        return buildString {
            append(intro)
            for (item in mentioned.take(MAX_APPS)) {
                append("\n\n• ${item.app.label} (${item.app.packageName})")
                for (badge in item.badges) append("\n   ⚠ ${badgeText(badge)}")
            }
            if (left > 0) append("\n\n${moreText(left)}")
        }
    }
}
