package nl.jellycast.mobile.feature.home

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import nl.jellycast.core.model.Artwork
import nl.jellycast.core.model.Episode
import nl.jellycast.core.model.Movie
import nl.jellycast.core.model.PlayableItem
import nl.jellycast.core.model.progress
import nl.jellycast.core.model.remainingMs
import nl.jellycast.mobile.R
import nl.jellycast.mobile.core.library.NewItem
import nl.jellycast.mobile.core.ui.durationText
import nl.jellycast.mobile.core.ui.episodeCode
import nl.jellycast.mobile.core.ui.remainingText
import nl.jellycast.mobile.navigation.MovieRoute
import nl.jellycast.mobile.navigation.Route
import nl.jellycast.mobile.navigation.SeriesRoute
import nl.jellycast.mobile.ui.actions.ActionTarget

private const val UNAVAILABLE_ALPHA = 0.35f

internal fun joined(vararg parts: String?): String =
    parts.filterNot { it.isNullOrBlank() }.joinToString(" · ")

/** "S3 · E4", "S3" without an episode number, "Special" outside the regular seasons. */
@Composable
internal fun seasonEpisodeText(episode: Episode): String {
    val season = episode.seasonNumber ?: 0
    return when {
        season == 0 -> stringResource(R.string.home_special)
        episode.episodeNumber == null -> stringResource(R.string.home_season_code, season)
        else -> episodeCode(episode)
    }
}

internal val HomeTile.title: String
    get() = when (this) {
        is HomeTile.Continue -> when (item) {
            is PlayableItem.MovieItem -> item.movie.title
            is PlayableItem.EpisodeItem -> item.episode.seriesTitle
        }

        is HomeTile.New -> when (item) {
            is NewItem.NewMovie -> item.movie.title
            is NewItem.NewSeries -> item.series.title
        }

        is HomeTile.NotStartedSeries -> series.title

        is HomeTile.NotStartedMovie -> movie.title
    }

/** One short line under the poster: the row's heading already says why it is there. */
@Composable
internal fun HomeTile.meta(): String? = when (this) {
    is HomeTile.Continue -> when (item) {
        is PlayableItem.MovieItem -> timeLeft(item.movie)
        is PlayableItem.EpisodeItem -> seasonEpisodeText(item.episode)
    }

    is HomeTile.New -> when (item) {
        is NewItem.NewMovie -> item.movie.year?.toString()
        is NewItem.NewSeries -> newEpisodesText(item)
    }

    is HomeTile.NotStartedSeries -> series.year?.toString()

    is HomeTile.NotStartedMovie -> movie.year?.toString()
}

/** "Movie · 2026 · 1 h 52 min" or "Series · new season" over the top image. */
@Composable
internal fun HomeTile.heroMeta(): String {
    val movie =
        when (this) {
            is HomeTile.Continue -> (item as? PlayableItem.MovieItem)?.movie
            is HomeTile.New -> (item as? NewItem.NewMovie)?.movie
            is HomeTile.NotStartedMovie -> movie
            is HomeTile.NotStartedSeries -> null
        }
    if (movie != null) {
        return joined(
            stringResource(R.string.home_movie),
            movie.year?.toString(),
            movie.runtimeMs?.let { durationText(it) },
        )
    }
    val detail =
        when (this) {
            is HomeTile.Continue -> (item as? PlayableItem.EpisodeItem)?.let {
                seasonEpisodeText(it.episode)
            }

            else -> meta()
        }
    return joined(stringResource(R.string.home_series), detail)
}

@Composable
private fun newEpisodesText(item: NewItem.NewSeries): String = when {
    item.isNewSeason -> stringResource(R.string.home_new_season)
    item.count == 1 -> stringResource(R.string.home_new_episode)
    else -> pluralStringResource(R.plurals.home_new_episodes, item.count, item.count)
}

@Composable
private fun timeLeft(movie: Movie): String? {
    val runtime = movie.runtimeMs ?: return null
    return remainingMs(movie.resumePositionMs, runtime)?.let { remainingText(it) }
        ?: durationText(runtime)
}

/** How far a poster in progress is; `null` draws no line. */
internal val HomeTile.progress: Float?
    get() {
        val item = (this as? HomeTile.Continue)?.item ?: return null
        if (!item.isInProgress) return null
        return when (item) {
            is PlayableItem.MovieItem -> item.movie.progress
            is PlayableItem.EpisodeItem -> item.episode.progress
        }
    }

private val HomeTile.artwork: Artwork
    get() = when (this) {
        is HomeTile.Continue -> when (item) {
            is PlayableItem.MovieItem -> item.movie.artwork
            is PlayableItem.EpisodeItem -> item.episode.artwork
        }

        is HomeTile.New -> when (item) {
            is NewItem.NewMovie -> item.movie.artwork
            is NewItem.NewSeries -> item.series.artwork
        }

        is HomeTile.NotStartedSeries -> series.artwork

        is HomeTile.NotStartedMovie -> movie.artwork
    }

internal val HomeTile.posterUrl: String? get() = artwork.run { poster ?: landscape }

internal val HomeTile.backdropUrl: String? get() = artwork.run { backdrop ?: landscape ?: poster }

internal val HomeTile.logoUrl: String? get() = artwork.logo

/** Where a tap goes: the movie, or the series page at its next episode. */
internal val HomeTile.route: Route
    get() = when (this) {
        is HomeTile.Continue -> when (item) {
            is PlayableItem.MovieItem -> MovieRoute(item.movie.id)
            is PlayableItem.EpisodeItem -> SeriesRoute(item.episode.seriesId)
        }

        is HomeTile.New -> when (item) {
            is NewItem.NewMovie -> MovieRoute(item.movie.id)
            is NewItem.NewSeries -> SeriesRoute(item.series.id)
        }

        is HomeTile.NotStartedSeries -> SeriesRoute(series.id)

        is HomeTile.NotStartedMovie -> MovieRoute(movie.id)
    }

internal val HomeTile.actionTarget: ActionTarget
    get() = when (this) {
        is HomeTile.Continue -> when (item) {
            is PlayableItem.MovieItem -> ActionTarget.MovieTarget(item.movie)
            is PlayableItem.EpisodeItem -> ActionTarget.EpisodeTarget(item.episode)
        }

        is HomeTile.New -> when (item) {
            is NewItem.NewMovie -> ActionTarget.MovieTarget(item.movie)
            is NewItem.NewSeries -> ActionTarget.SeriesTarget(item.series)
        }

        is HomeTile.NotStartedSeries -> ActionTarget.SeriesTarget(series)

        is HomeTile.NotStartedMovie -> ActionTarget.MovieTarget(movie)
    }

internal val HomeRowKind.title: Int
    get() = when (this) {
        HomeRowKind.ContinueWatching -> R.string.home_row_continue
        HomeRowKind.New -> R.string.home_row_new
        HomeRowKind.NotStartedSeries -> R.string.home_row_series
        HomeRowKind.NotStartedMovies -> R.string.home_row_movies
    }

/** Offline and not downloaded: dimmed, and the caller disables its taps. */
@Composable
internal fun Modifier.unavailableWhen(unavailable: Boolean): Modifier {
    if (!unavailable) return this
    val hint = stringResource(R.string.home_not_downloaded)
    return alpha(UNAVAILABLE_ALPHA).semantics { stateDescription = hint }
}
