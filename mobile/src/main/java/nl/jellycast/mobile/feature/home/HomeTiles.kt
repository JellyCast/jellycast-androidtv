package nl.jellycast.mobile.feature.home

import nl.jellycast.core.model.AdPlacements
import nl.jellycast.core.model.Episode
import nl.jellycast.core.model.PlayableItem
import nl.jellycast.core.model.Series
import nl.jellycast.mobile.core.library.LibraryIndex
import nl.jellycast.mobile.core.library.NewItem

private const val FEATURED_COUNT = 5

/**
 * Continue watching, New, then series and movies not started yet; each movie or series once, in
 * the first row it is in. The top shows what is new or not started and isn't being watched yet.
 */
fun homeFeed(index: LibraryIndex): HomeFeed {
    val continuing = index.continueWatching.map { HomeTile.Continue(it) }
    val new = index.newEntries.map { HomeTile.New(it.item) }
    val series = index.notStarted.map { HomeTile.NotStartedSeries(it) }
    val movies = index.notStartedMovies.map { HomeTile.NotStartedMovie(it) }

    val seen = HashSet<String>()
    val rows =
        listOf(
            HomeRow(HomeRowKind.ContinueWatching, continuing),
            HomeRow(HomeRowKind.New, new),
            HomeRow(HomeRowKind.NotStartedSeries, series),
            HomeRow(HomeRowKind.NotStartedMovies, movies),
        ).map { row -> row.copy(tiles = row.tiles.filter { seen.add(it.contentId) }) }
            .filter { it.tiles.isNotEmpty() }

    val continuingIds = continuing.mapTo(HashSet()) { it.contentId }
    val featured =
        (new + series + movies)
            .filterNot { it.contentId in continuingIds }
            .distinctBy { it.contentId }
            .take(FEATURED_COUNT)
            .ifEmpty { continuing.take(1) }
            .map { HomeFeatured(it, it.playable(index)) }
    return HomeFeed(featured, rows)
}

/** The ad goes between the first two rows; without rows there is no place for it. */
fun HomeFeed.withAd(placements: AdPlacements?): HomeFeed {
    val campaign = placements?.home ?: return this
    if (rows.isEmpty()) return this
    return copy(ad = HomeAd(campaign, placements.country))
}

/** What Play starts: the movie, or the series' next episode, else its first new or first one. */
internal fun HomeTile.playable(index: LibraryIndex): PlayableItem? = when (this) {
    is HomeTile.Continue -> index.playable(item.id) ?: item

    is HomeTile.New -> when (item) {
        is NewItem.NewMovie -> PlayableItem.MovieItem(item.movie)

        is NewItem.NewSeries ->
            (index.progress(item.series.id)?.next ?: item.firstAdded)
                .let { PlayableItem.EpisodeItem(it) }
    }

    is HomeTile.NotStartedSeries -> nextOrFirst(series, index)?.let { PlayableItem.EpisodeItem(it) }

    is HomeTile.NotStartedMovie -> PlayableItem.MovieItem(movie)
}

private fun nextOrFirst(series: Series, index: LibraryIndex): Episode? {
    val progress = index.progress(series.id) ?: return null
    return progress.next ?: progress.episodes.firstOrNull { (it.seasonNumber ?: 0) > 0 }
}

internal val PlayableItem.isInProgress: Boolean
    get() = when (this) {
        is PlayableItem.MovieItem -> !movie.isPlayed && movie.resumePositionMs > 0
        is PlayableItem.EpisodeItem -> !episode.isPlayed && episode.resumePositionMs > 0
    }
