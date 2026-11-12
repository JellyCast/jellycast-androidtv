package nl.jellycast.core.playback

/** Cues that show from [startMs] until [endMs], in media time. */
data class TimedCues<T>(val startMs: Long, val endMs: Long, val cues: List<T>)

fun <T> List<TimedCues<T>>.cuesAt(timeMs: Long): List<T> =
    filter { timeMs >= it.startMs && timeMs < it.endMs }.flatMap { it.cues }

/**
 * The player's cue changes, replayed a fixed delay later: each change is stamped with the
 * position it arrived at and shows once the position has moved the delay past it.
 */
class DelayedCues<T> {
    private val pending = ArrayDeque<Pair<Long, List<T>>>()
    private var current: List<T> = emptyList()

    fun add(positionMs: Long, cues: List<T>) {
        pending.addLast(positionMs to cues)
    }

    fun at(positionMs: Long, delayMs: Long): List<T> {
        while (pending.isNotEmpty() && pending.first().first + delayMs <= positionMs) {
            current = pending.removeFirst().second
        }
        return current
    }

    /** What the player shows now, without delay. */
    fun latest(): List<T> = pending.lastOrNull()?.second ?: current

    fun clear() {
        pending.clear()
        current = emptyList()
    }
}
