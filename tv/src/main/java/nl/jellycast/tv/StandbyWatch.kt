package nl.jellycast.tv

import android.os.SystemClock

/**
 * Tells a long standby apart from everything else. Watching a movie or standing still in a menu
 * keeps the screen on, also under the screensaver; only the power button (or the Chromecast
 * going to sleep by itself) turns it off. Coming back after the screen was off for
 * [LONG_STANDBY_MS] or more, the app starts afresh instead of where it stood.
 */
class StandbyWatch(private val now: () -> Long = SystemClock::elapsedRealtime) {
    /** A device test shortens it, so it doesn't have to wait half an hour. */
    var longStandbyMs = LONG_STANDBY_MS

    private var screenOffAt: Long? = null
    private var hadLongStandby = false

    fun onScreenOff() {
        screenOffAt = now()
    }

    fun onScreenOn() {
        if (isLong(since = screenOffAt ?: return)) hadLongStandby = true
        screenOffAt = null
    }

    /** Asked when the app comes back into view; `true` once per long standby. */
    fun takeLongStandby(): Boolean {
        // The app can come into view before the screen-on broadcast arrives.
        onScreenOn()
        return hadLongStandby.also { hadLongStandby = false }
    }

    /** For a moment kept by Android itself, such as the saved state of a killed app. */
    fun isLong(since: Long): Boolean {
        val elapsed = now() - since
        // A negative time means a reboot in between.
        return elapsed < 0 || elapsed >= longStandbyMs
    }
}

private const val LONG_STANDBY_MS = 30 * 60 * 1_000L
