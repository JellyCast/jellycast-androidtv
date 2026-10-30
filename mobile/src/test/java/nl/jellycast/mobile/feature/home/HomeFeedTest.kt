package nl.jellycast.mobile.feature.home

import nl.jellycast.core.model.Episode
import nl.jellycast.core.model.Movie
import nl.jellycast.core.model.PlayableItem
import nl.jellycast.core.model.Series
import nl.jellycast.core.testing.testEpisode
import nl.jellycast.core.testing.testMovie
import nl.jellycast.core.testing.testSeries
import nl.jellycast.mobile.core.library.LibraryIndex
import nl.jellycast.mobile.core.library.LibrarySnapshot
import nl.jellycast.mobile.core.library.NewItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private const val DAY_MS = 24L * 60 * 60 * 1000
private const val NOW_MS = 100 * DAY_MS

class HomeFeedTest {
    private fun feed(
        movies: List<Movie> = emptyList(),
        series: List<Series> = emptyList(),
        episodes: List<Episode> = emptyList(),
    ): HomeFeed = homeFeed(LibraryIndex(LibrarySnapshot(movies, series, episodes, 0), NOW_MS))

    private fun HomeFeed.ids(): Map<HomeRowKind, List<String>> =
        rows.associate { row -> row.kind to row.tiles.map { it.contentId } }

    @Test
    fun `rows are continue watching, new, series to start and movies to start`() {
        val feed = feed(
            movies = listOf(
                testMovie("old-watch", resumePositionMs = 60_000, lastPlayedAt = 1),
                testMovie("new-movie", addedAt = NOW_MS - DAY_MS),
                testMovie("recent-watch", resumePositionMs = 60_000, lastPlayedAt = 9),
                testMovie("old-movie", addedAt = 1),
            ),
            series = listOf(
                testSeries("following"),
                testSeries("untouched", lastEpisodeAddedAt = 1),
            ),
            episodes = listOf(
                testEpisode("f1", "following", number = 1, isPlayed = true, lastPlayedAt = 5),
                testEpisode("f2", "following", number = 2),
                testEpisode("u1", "untouched", number = 1),
            ),
        )

        assertEquals(
            mapOf(
                HomeRowKind.ContinueWatching to listOf("recent-watch", "following", "old-watch"),
                HomeRowKind.New to listOf("new-movie"),
                HomeRowKind.NotStartedSeries to listOf("untouched"),
                HomeRowKind.NotStartedMovies to listOf("old-movie"),
            ),
            feed.ids(),
        )
    }

    @Test
    fun `the top shows what is new or not started, never what is being watched`() {
        val feed = feed(
            movies = listOf(
                testMovie(
                    "watching",
                    resumePositionMs = 60_000,
                    lastPlayedAt = 9,
                    addedAt = NOW_MS,
                ),
                testMovie("new-movie", addedAt = NOW_MS - DAY_MS),
            ),
            series = listOf(testSeries("untouched", lastEpisodeAddedAt = 1)),
            episodes = listOf(testEpisode("u1", "untouched", number = 1)),
        )

        assertEquals(listOf("new-movie", "untouched"), feed.featured.map { it.tile.contentId })
    }

    @Test
    fun `play on a series nobody started starts its first regular episode`() {
        val feed = feed(
            series = listOf(testSeries("s1", lastEpisodeAddedAt = 1)),
            episodes = listOf(
                testEpisode("sp", "s1", season = 0, number = 1),
                testEpisode("e1", "s1", season = 1, number = 1),
            ),
        )

        val playable = feed.featured.single().playable as PlayableItem.EpisodeItem
        assertEquals("e1", playable.episode.id)
    }

    @Test
    fun `a series being watched with new episodes shows once, as continue watching`() {
        val feed = feed(
            series = listOf(testSeries("s1")),
            episodes = listOf(
                testEpisode("e1", "s1", number = 1, isPlayed = true, lastPlayedAt = 3),
                testEpisode("e2", "s1", number = 2, addedAt = NOW_MS - DAY_MS),
            ),
        )

        val row = feed.rows.single()
        assertEquals(HomeRowKind.ContinueWatching, row.kind)
        assertEquals("e2", (row.tiles.single() as HomeTile.Continue).item.id)
    }

    @Test
    fun `a new series nobody started shows once, as new`() {
        val feed = feed(
            series = listOf(testSeries("s1", lastEpisodeAddedAt = NOW_MS - DAY_MS)),
            episodes = listOf(
                testEpisode("e2", "s1", number = 2, addedAt = NOW_MS - DAY_MS),
                testEpisode("e1", "s1", number = 1, addedAt = NOW_MS - DAY_MS),
            ),
        )

        val item = (feed.rows.single().tiles.single() as HomeTile.New).item as NewItem.NewSeries
        assertEquals("e1", item.firstAdded.id)
        assertEquals(2, item.count)
    }

    @Test
    fun `watched movies are not on Home`() {
        val feed = feed(movies = listOf(testMovie("seen", isPlayed = true, addedAt = NOW_MS)))

        assertTrue(feed.rows.isEmpty())
        assertTrue(feed.featured.isEmpty())
    }
}
