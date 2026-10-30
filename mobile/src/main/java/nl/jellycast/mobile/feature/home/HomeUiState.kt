package nl.jellycast.mobile.feature.home

import nl.jellycast.core.model.AdCampaign
import nl.jellycast.core.model.Movie
import nl.jellycast.core.model.PlayableItem
import nl.jellycast.core.model.Series
import nl.jellycast.mobile.core.library.NewItem

data class HomeUiState(
    val content: HomeContent = HomeContent.Loading,
    val syncProblem: SyncProblem? = null,
    val isRefreshing: Boolean = false,
    /** Items that can't play now: offline and not downloaded. */
    val unavailableIds: Set<String> = emptySet(),
)

sealed interface HomeContent {
    data object Loading : HomeContent

    /** No library yet and the first sync failed; [message] is `null` when the store gave none. */
    data class Failed(val message: String?, val isOffline: Boolean) : HomeContent

    data class Ready(val feed: HomeFeed) : HomeContent
}

/** A cached library is shown, but the last refresh failed. */
data class SyncProblem(
    val message: String?,
    val syncedAtMs: Long,
    val isRetrying: Boolean,
    val isOffline: Boolean,
)

/** What Home shows: a few titles to start at the top, the rows, now and then an ad. */
data class HomeFeed(
    val featured: List<HomeFeatured>,
    val rows: List<HomeRow>,
    val ad: HomeAd? = null,
) {
    val tiles: List<HomeTile> get() = rows.flatMap { it.tiles }
}

/** A title at the top with what its Play button starts; `null` hides the button. */
data class HomeFeatured(val tile: HomeTile, val playable: PlayableItem?)

data class HomeRow(val kind: HomeRowKind, val tiles: List<HomeTile>)

enum class HomeRowKind { ContinueWatching, New, NotStartedSeries, NotStartedMovies }

/** One poster on Home; [contentId] is the movie or series it stands for. */
sealed interface HomeTile {
    val contentId: String

    /** The id that has to be downloaded for the poster to work offline. */
    val itemId: String

    /** A movie in progress or a series' next episode. */
    data class Continue(val item: PlayableItem) : HomeTile {
        override val contentId: String
            get() = when (item) {
                is PlayableItem.MovieItem -> item.movie.id
                is PlayableItem.EpisodeItem -> item.episode.seriesId
            }
        override val itemId: String get() = item.id
    }

    data class New(val item: NewItem) : HomeTile {
        override val contentId: String
            get() = when (item) {
                is NewItem.NewMovie -> item.movie.id
                is NewItem.NewSeries -> item.series.id
            }
        override val itemId: String get() = contentId
    }

    data class NotStartedSeries(val series: Series) : HomeTile {
        override val contentId: String get() = series.id
        override val itemId: String get() = series.id
    }

    data class NotStartedMovie(val movie: Movie) : HomeTile {
        override val contentId: String get() = movie.id
        override val itemId: String get() = movie.id
    }
}

/** A campaign from the JellyCast service, chosen by [country] only. */
data class HomeAd(val campaign: AdCampaign, val country: String?)
