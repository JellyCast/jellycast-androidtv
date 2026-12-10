package nl.jellycast.core.model

import java.time.LocalDate

/**
 * An announced episode the library does not have, or a whole announced season when
 * [episodeNumber] is null. Rules and source: `../jellycast-ios/docs/upcoming.md`.
 */
data class ExpectedEpisode(
    val seasonNumber: Int,
    val episodeNumber: Int?,
    val title: String?,
    val airDate: LocalDate?,
) {
    val key: String get() = "expected-$seasonNumber-${episodeNumber ?: 0}"
}

/** What the schedule source knows about a series. */
data class ShowSchedule(val seasons: List<ScheduledSeason>, val episodes: List<ScheduledEpisode>)

data class ScheduledSeason(val number: Int, val premiere: LocalDate?)

data class ScheduledEpisode(
    val seasonNumber: Int,
    val episodeNumber: Int,
    val title: String?,
    val airDate: LocalDate?,
)

private const val MAX_EXPECTED_PER_SEASON = 10
private const val MAX_EXPECTED_SEASONS = 3

/**
 * Episodes with a date from [today] on that the library does not have, plus a season of its own for
 * every announced season past the library's last one that has no episodes yet.
 */
fun expectedEpisodes(
    schedule: ShowSchedule,
    localEpisodes: List<Episode>,
    today: LocalDate,
): List<ExpectedEpisode> {
    val local = localEpisodes.localSeasons()
    val highestLocalSeason = local.keys.maxOrNull() ?: 0

    val episodes =
        schedule.episodes
            .filter { it.seasonNumber > 0 && it.airDate != null && !it.airDate.isBefore(today) }
            .filter { it.episodeNumber !in local[it.seasonNumber].orEmpty() }
            .groupBy { it.seasonNumber }
            .toSortedMap()
            .flatMap { (_, list) ->
                list.sortedBy { it.episodeNumber }
                    .take(MAX_EXPECTED_PER_SEASON)
                    .map {
                        ExpectedEpisode(
                            it.seasonNumber,
                            it.episodeNumber,
                            it.title,
                            it.airDate,
                        )
                    }
            }

    val seasonsWithEpisodes = schedule.episodes.map { it.seasonNumber }.toSet()
    val seasons =
        schedule.seasons
            .filter { it.number > highestLocalSeason && it.number !in seasonsWithEpisodes }
            .sortedBy { it.number }
            .take(MAX_EXPECTED_SEASONS)
            .map { ExpectedEpisode(it.number, episodeNumber = null, title = null, it.premiere) }

    return episodes + seasons
}

/** Episode numbers per season, specials left out. */
private fun List<Episode>.localSeasons(): Map<Int, Set<Int>> = this
    .filter { (it.seasonNumber ?: 0) > 0 }
    .groupBy { requireNotNull(it.seasonNumber) }
    .mapValues { (_, list) -> list.mapNotNull { it.episodeNumber }.toSet() }
