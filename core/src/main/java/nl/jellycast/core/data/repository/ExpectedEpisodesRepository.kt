package nl.jellycast.core.data.repository

import java.time.Instant
import java.time.ZoneId
import java.util.concurrent.ConcurrentHashMap
import nl.jellycast.core.common.Clock
import nl.jellycast.core.model.Episode
import nl.jellycast.core.model.ExpectedEpisode
import nl.jellycast.core.model.Series
import nl.jellycast.core.model.ShowSchedule
import nl.jellycast.core.model.expectedEpisodes
import nl.jellycast.core.network.TvMazeService

fun interface ExpectedEpisodesRepository {
    /** Empty when the series has no IMDb id, is unknown there, or the source is unreachable. */
    suspend fun expected(series: Series, localEpisodes: List<Episode>): List<ExpectedEpisode>
}

class DefaultExpectedEpisodesRepository(
    private val service: TvMazeService,
    private val clock: Clock,
) : ExpectedEpisodesRepository {
    private val cache = ConcurrentHashMap<String, CachedSchedule>()

    override suspend fun expected(
        series: Series,
        localEpisodes: List<Episode>,
    ): List<ExpectedEpisode> {
        val imdbId = series.externalIds.imdb?.takeIf { it.startsWith("tt") } ?: return emptyList()
        val schedule = schedule(imdbId) ?: return emptyList()
        val today = Instant.ofEpochMilli(clock.nowMs()).atZone(ZoneId.systemDefault()).toLocalDate()
        return expectedEpisodes(schedule, localEpisodes, today)
    }

    private suspend fun schedule(imdbId: String): ShowSchedule? {
        val now = clock.nowMs()
        cache[imdbId]?.takeIf { now < it.validUntilMs }?.let { return it.schedule }
        val fresh = service.schedule(imdbId)
        val keepMs = if (fresh == null) FAILURE_MS else VALID_MS
        cache[imdbId] = CachedSchedule(fresh, now + keepMs)
        return fresh
    }

    private class CachedSchedule(val schedule: ShowSchedule?, val validUntilMs: Long)

    private companion object {
        const val VALID_MS = 6 * 60 * 60 * 1000L

        // A hiccup must not hide the expected episodes for the rest of the evening.
        const val FAILURE_MS = 5 * 60 * 1000L
    }
}
