package io.github.rachitp.swatter.core

enum class ScreenEventType { CAME_TO_FRONT, LEFT_FRONT }

data class ScreenEvent(val packageName: String, val type: ScreenEventType, val timeMillis: Long)

object ScreenTime {
    /**
     * When was each app last on screen?
     *
     * Usage history is a stream of "came to front" / "left front" transitions, so an app's on-screen time is the
     * time it *left* the front, or [nowMillis] if it never left. Looking only at "came to front" misses an app that
     * opened before the window started and stayed on screen into it (e.g. an ad that has been up for 20 minutes).
     */
    fun lastOnScreen(events: List<ScreenEvent>, nowMillis: Long): Map<String, Long> {
        val last = HashMap<String, Long>()
        val inFront = HashSet<String>()
        for (e in events.sortedBy { it.timeMillis }) {
            when (e.type) {
                ScreenEventType.CAME_TO_FRONT -> inFront += e.packageName
                ScreenEventType.LEFT_FRONT -> inFront -= e.packageName
            }
            last[e.packageName] = maxOf(last[e.packageName] ?: Long.MIN_VALUE, e.timeMillis)
        }
        for (pkg in inFront) last[pkg] = nowMillis
        return last
    }
}
