package io.github.rachitp.swatter.core

/** An activity normally goes CAME_TO_FRONT, LEFT_FRONT (paused), then STOPPED once it is no longer visible. */
enum class ScreenEventType { CAME_TO_FRONT, LEFT_FRONT, STOPPED }

data class ScreenEvent(
    val packageName: String,
    val type: ScreenEventType,
    val timeMillis: Long,
    /** The screen inside the app. An app moving between its own screens has events for both, interleaved. */
    val activity: String? = null,
)

object ScreenTime {
    /**
     * When was each app last on screen?
     *
     * Usage history is a stream of "came to front" / "left front" transitions, so an app's on-screen time is the
     * time it *left* the front, or [nowMillis] if it never left. Looking only at "came to front" misses an app that
     * opened before the window started and stayed on screen into it (e.g. an ad that has been up for 20 minutes).
     *
     * "Stopped" arrives late: an app covered by a see-through ad is stopped only when something hides both, which can
     * be after the ad itself left. It therefore counts only if nothing better is known, so the covered app doesn't
     * look more recent than the ad.
     */
    fun lastOnScreen(events: List<ScreenEvent>, nowMillis: Long): Map<String, Long> {
        val last = HashMap<String, Long>()
        val inFront = HashMap<String, MutableSet<String?>>()
        for (e in events.sortedBy { it.timeMillis }) {
            val front = inFront.getOrPut(e.packageName) { HashSet() }
            when (e.type) {
                ScreenEventType.CAME_TO_FRONT -> front += e.activity
                ScreenEventType.LEFT_FRONT -> front -= e.activity
                ScreenEventType.STOPPED -> {
                    val wasInFront = front.remove(e.activity)
                    if (!wasInFront && e.packageName in last) continue
                }
            }
            last[e.packageName] = e.timeMillis
        }
        for ((pkg, front) in inFront) if (front.isNotEmpty()) last[pkg] = nowMillis
        return last
    }
}
