package nl.jellycast.core.playback

import org.junit.Assert.assertEquals
import org.junit.Test

class SubtitleTimingTest {
    private val file =
        listOf(
            TimedCues(1_000, 3_000, listOf("one")),
            TimedCues(2_500, 4_000, listOf("two")),
            TimedCues(5_000, 6_000, listOf("three")),
        )

    @Test
    fun `a file shows every cue whose time encloses the position`() {
        assertEquals(emptyList<String>(), file.cuesAt(999))
        assertEquals(listOf("one"), file.cuesAt(1_000))
        assertEquals(listOf("one", "two"), file.cuesAt(2_900))
        assertEquals(listOf("two"), file.cuesAt(3_000))
        assertEquals(emptyList<String>(), file.cuesAt(6_000))
    }

    @Test
    fun `held back cues show once the position passed the delay`() {
        val delayed = DelayedCues<String>()
        delayed.add(positionMs = 1_000, cues = listOf("one"))
        delayed.add(positionMs = 2_000, cues = emptyList())

        assertEquals(emptyList<String>(), delayed.at(positionMs = 1_400, delayMs = 500))
        assertEquals(listOf("one"), delayed.at(positionMs = 1_500, delayMs = 500))
        assertEquals(listOf("one"), delayed.at(positionMs = 2_400, delayMs = 500))
        assertEquals(emptyList<String>(), delayed.at(positionMs = 2_500, delayMs = 500))
    }

    @Test
    fun `latest is what the player shows now, without the delay`() {
        val delayed = DelayedCues<String>()
        delayed.add(1_000, listOf("one"))
        delayed.add(2_000, listOf("two"))

        assertEquals(listOf("two"), delayed.latest())
        delayed.clear()
        assertEquals(emptyList<String>(), delayed.latest())
    }
}
