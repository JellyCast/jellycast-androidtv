package nl.jellycast.core.model

import java.time.LocalDate
import nl.jellycast.core.testing.testEpisode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExpectedTest {
    private val today: LocalDate = LocalDate.of(2026, 11, 24)

    // Rings of Power: the library has season 3 up to episode 6, two more are announced.
    private val library =
        listOf(
            testEpisode("e1", "s1", season = 3, number = 5),
            testEpisode("e2", "s1", season = 3, number = 6),
            testEpisode("x1", "s1", season = 0, number = 1),
        )

    private fun schedule(
        seasons: List<ScheduledSeason> = listOf(ScheduledSeason(3, LocalDate.of(2026, 11, 11))),
        episodes: List<ScheduledEpisode> = emptyList(),
    ) = ShowSchedule(seasons, episodes)

    @Test
    fun `an announced episode the library misses is expected`() {
        val expected =
            expectedEpisodes(
                schedule(
                    episodes =
                        listOf(
                            ScheduledEpisode(3, 6, "From Valinor", LocalDate.of(2026, 11, 18)),
                            ScheduledEpisode(3, 7, null, LocalDate.of(2026, 11, 25)),
                            ScheduledEpisode(3, 8, null, LocalDate.of(2026, 12, 2)),
                        ),
                ),
                library,
                today,
            )

        assertEquals(listOf(7, 8), expected.map { it.episodeNumber })
        assertEquals(listOf(3, 3), expected.map { it.seasonNumber })
    }

    @Test
    fun `an episode that already aired is not expected, however the library got it`() {
        val expected =
            expectedEpisodes(
                schedule(
                    episodes =
                        listOf(ScheduledEpisode(3, 4, null, LocalDate.of(2026, 11, 4))),
                ),
                library,
                today,
            )

        assertTrue(expected.isEmpty())
    }

    @Test
    fun `an announced season without episodes becomes one card without a date`() {
        val expected =
            expectedEpisodes(
                schedule(
                    seasons =
                        listOf(
                            ScheduledSeason(3, LocalDate.of(2026, 11, 11)),
                            ScheduledSeason(4, null),
                        ),
                ),
                library,
                today,
            )

        assertEquals(1, expected.size)
        assertEquals(4, expected.first().seasonNumber)
        assertEquals(null, expected.first().episodeNumber)
        assertEquals(null, expected.first().airDate)
    }

    @Test
    fun `seasons before the library's last one never come back`() {
        val expected =
            expectedEpisodes(
                schedule(
                    seasons =
                        listOf(
                            ScheduledSeason(1, LocalDate.of(2022, 8, 21)),
                            ScheduledSeason(2, LocalDate.of(2024, 6, 16)),
                            ScheduledSeason(3, LocalDate.of(2026, 11, 11)),
                        ),
                ),
                library,
                today,
            )

        assertTrue(expected.isEmpty())
    }

    @Test
    fun `the series' own date counts, so an episode airing today is still expected`() {
        val expected =
            expectedEpisodes(
                schedule(episodes = listOf(ScheduledEpisode(3, 7, null, today))),
                library,
                today,
            )

        assertEquals(listOf(7), expected.map { it.episodeNumber })
    }

    @Test
    fun `an episode without a date is left out`() {
        val expected =
            expectedEpisodes(
                schedule(episodes = listOf(ScheduledEpisode(3, 7, null, null))),
                library,
                today,
            )

        assertTrue(expected.isEmpty())
    }

    @Test
    fun `at most ten cards per season and three announced seasons`() {
        val expected =
            expectedEpisodes(
                ShowSchedule(
                    seasons = (4..9).map { ScheduledSeason(it, null) },
                    episodes =
                        (1..15).map {
                            ScheduledEpisode(3, 10 + it, null, today.plusDays(it.toLong()))
                        },
                ),
                library,
                today,
            )

        assertEquals(10, expected.count { it.seasonNumber == 3 })
        assertEquals(
            listOf(4, 5, 6),
            expected.filter {
                it.episodeNumber == null
            }.map { it.seasonNumber },
        )
    }
}
