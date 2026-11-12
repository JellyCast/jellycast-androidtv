package nl.jellycast.tv

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StandbyWatchTest {
    private var nowMs = 1_000_000L
    private val watch = StandbyWatch { nowMs }

    private fun pass(minutes: Int) {
        nowMs += minutes * 60_000L
    }

    @Test
    fun `a screen that stayed on is no standby however long the app was away`() {
        pass(minutes = 600)

        assertFalse(watch.takeLongStandby())
    }

    @Test
    fun `a short standby goes on where the app stood`() {
        watch.onScreenOff()
        pass(minutes = 29)

        assertFalse(watch.takeLongStandby())
    }

    @Test
    fun `a standby of half an hour starts afresh, once`() {
        watch.onScreenOff()
        pass(minutes = 30)

        assertTrue(watch.takeLongStandby())
        assertFalse(watch.takeLongStandby())
    }

    @Test
    fun `a long standby still counts when the screen came on before the app`() {
        watch.onScreenOff()
        pass(minutes = 480)
        watch.onScreenOn()
        pass(minutes = 1)

        assertTrue(watch.takeLongStandby())
    }

    @Test
    fun `a short standby is forgotten once the screen is on again`() {
        watch.onScreenOff()
        pass(minutes = 5)
        watch.onScreenOn()
        pass(minutes = 120)

        assertFalse(watch.takeLongStandby())
    }

    @Test
    fun `a saved moment from before a reboot counts as long ago`() {
        assertTrue(watch.isLong(since = nowMs + 5_000))
        assertFalse(watch.isLong(since = nowMs - 5_000))
    }
}
