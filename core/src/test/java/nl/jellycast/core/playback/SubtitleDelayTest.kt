package nl.jellycast.core.playback

import java.util.Locale
import nl.jellycast.core.testing.testPlan
import org.junit.Assert.assertEquals
import org.junit.Test

class SubtitleDelayTest {
    @Test
    fun `a delay is remembered per item and stream`() {
        val delays = SubtitleDelays().with("a", 3, 300).with("a", 4, -500).with("b", 3, 100)

        assertEquals(300, delays.of("a", 3))
        assertEquals(-500, delays.of("a", 4))
        assertEquals(100, delays.of("b", 3))
        assertEquals(0, delays.of("b", 4))
    }

    @Test
    fun `back to zero forgets the entry`() {
        val delays = SubtitleDelays().with("a", 3, 300).with("a", 3, 0)

        assertEquals(emptyMap<String, Int>(), delays.entries)
    }

    @Test
    fun `the encoded form reads back the same`() {
        val delays = SubtitleDelays().with("abc", 2, 1_200).with("def", 5, -300)

        assertEquals(delays, SubtitleDelays.decode(delays.encode()))
    }

    @Test
    fun `broken or empty stored text gives no delays`() {
        assertEquals(SubtitleDelays(), SubtitleDelays.decode(null))
        assertEquals(SubtitleDelays(), SubtitleDelays.decode(""))
        assertEquals(mapOf("a/1" to 200), SubtitleDelays.decode("x;a/1=200;b/2=;=5").entries)
    }

    @Test
    fun `only the most recent delays are kept, a changed one counts as recent`() {
        var delays = SubtitleDelays()
        repeat(201) { delays = delays.with("item$it", 0, 100) }
        delays = delays.with("item1", 0, 200)

        assertEquals(200, delays.entries.size)
        assertEquals(0, delays.of("item0", 0))
        assertEquals(200, delays.of("item1", 0))
        assertEquals("item1/0", delays.entries.keys.last())
    }

    @Test
    fun `only a whole file can move earlier`() {
        assertEquals(-30_000..30_000, subtitleDelayRange(canShowEarlier = true))
        assertEquals(0..30_000, subtitleDelayRange(canShowEarlier = false))
    }

    @Test
    fun `a step stays within the range`() {
        val delay = SubtitleDelayState("a", 3, ms = 0, range = subtitleDelayRange(false))

        assertEquals(100, delay.stepped(1))
        assertEquals(0, delay.stepped(-1))
        assertEquals(30_000, delay.copy(ms = 30_000).stepped(1))
    }

    @Test
    fun `a stored earlier delay does not apply where only later works`() {
        val plan = testPlan(itemId = "a")
        val settings = PlaybackSettings(subtitleDelays = SubtitleDelays().with("a", 3, -400))
        val embedded = SubtitleSelection(3, canShowEarlier = false, isImage = false)
        val external = embedded.copy(canShowEarlier = true)

        assertEquals(0, subtitleDelayState(embedded, plan, settings)?.ms)
        assertEquals(-400, subtitleDelayState(external, plan, settings)?.ms)
        assertEquals(null, subtitleDelayState(embedded.copy(isImage = true), plan, settings))
        assertEquals(null, subtitleDelayState(null, plan, settings))
    }

    @Test
    fun `the delay is written with a sign and the language's decimal sign`() {
        val dutch = Locale.forLanguageTag("nl")

        assertEquals("+0,3", formatSubtitleDelay(300, dutch))
        assertEquals("−1,5", formatSubtitleDelay(-1_500, dutch))
        assertEquals("0,0", formatSubtitleDelay(0, dutch))
        assertEquals("+0.3", formatSubtitleDelay(300, Locale.ENGLISH))
    }
}
