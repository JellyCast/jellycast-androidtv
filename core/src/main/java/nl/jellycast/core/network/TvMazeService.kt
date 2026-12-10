package nl.jellycast.core.network

import java.io.IOException
import java.time.LocalDate
import java.time.format.DateTimeParseException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import nl.jellycast.core.model.ScheduledEpisode
import nl.jellycast.core.model.ScheduledSeason
import nl.jellycast.core.model.ShowSchedule
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import timber.log.Timber

/**
 * TVmaze knows the announced seasons and episodes of a series by its IMDb id, without an API key.
 * See `../jellycast-ios/docs/upcoming.md`.
 */
interface TvMazeService {
    /** `null` when TVmaze does not know the id or cannot be reached. */
    suspend fun schedule(imdbId: String): ShowSchedule?
}

class HttpTvMazeService(
    private val io: CoroutineDispatcher,
    private val http: OkHttpClient =
        OkHttpClient.Builder().callTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS).build(),
) : TvMazeService {
    override suspend fun schedule(imdbId: String): ShowSchedule? = withContext(io) {
        try {
            // The lookup answers 301 to the show itself; OkHttp follows that.
            val lookup = BASE.newBuilder().addPathSegments("lookup/shows")
                .addQueryParameter("imdb", imdbId)
                .build()
            val showId = get(lookup)?.let { tvMazeJson.decodeFromString<ShowDto>(it).id }
                ?: return@withContext null
            val full = BASE.newBuilder().addPathSegments("shows/$showId")
                .addQueryParameter("embed[]", "episodes")
                .addQueryParameter("embed[]", "seasons")
                .build()
            val body = get(full) ?: return@withContext null
            tvMazeJson.decodeFromString<FullShowDto>(body).toSchedule()
        } catch (e: IOException) {
            Timber.d(e, "TVmaze unreachable for %s", imdbId)
            null
        } catch (e: SerializationException) {
            Timber.d(e, "Unexpected TVmaze answer for %s", imdbId)
            null
        }
    }

    private fun get(url: HttpUrl): String? {
        val request = Request.Builder().url(url).header("Accept", "application/json").build()
        http.newCall(request).execute().use { response ->
            return if (response.isSuccessful) response.body?.string() else null
        }
    }

    private companion object {
        const val TIMEOUT_SECONDS = 6L
        val BASE = "https://api.tvmaze.com/".toHttpUrl()
    }
}

private val tvMazeJson = Json { ignoreUnknownKeys = true }

@Serializable
private data class ShowDto(val id: Int)

@Serializable
private data class FullShowDto(@SerialName("_embedded") val embedded: EmbeddedDto? = null)

@Serializable
private data class EmbeddedDto(
    val episodes: List<EpisodeDto> = emptyList(),
    val seasons: List<SeasonDto> = emptyList(),
)

@Serializable
private data class EpisodeDto(
    val season: Int? = null,
    val number: Int? = null,
    val name: String? = null,
    val airdate: String? = null,
    val type: String? = null,
)

@Serializable
private data class SeasonDto(val number: Int? = null, val premiereDate: String? = null)

private fun FullShowDto.toSchedule(): ShowSchedule = ShowSchedule(
    seasons = embedded?.seasons.orEmpty().mapNotNull { season ->
        season.number?.let { ScheduledSeason(it, date(season.premiereDate)) }
    },
    episodes = embedded?.episodes.orEmpty()
        .filter { it.type == REGULAR }
        .mapNotNull { episode ->
            val season = episode.season ?: return@mapNotNull null
            val number = episode.number ?: return@mapNotNull null
            ScheduledEpisode(season, number, title(episode.name), date(episode.airdate))
        },
)

/** An episode that has no title yet is listed as "TBA". */
private fun title(name: String?): String? =
    name?.trim()?.takeIf { it.isNotEmpty() && !it.equals("TBA", ignoreCase = true) }

private fun date(text: String?): LocalDate? = try {
    text?.takeIf { it.isNotBlank() }?.let { LocalDate.parse(it) }
} catch (_: DateTimeParseException) {
    null
}

private const val REGULAR = "regular"
