package nl.jellycast.mobile.feature.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import nl.jellycast.core.model.PlayableItem
import nl.jellycast.mobile.core.designsystem.theme.LocalLayout
import nl.jellycast.mobile.navigation.Route
import nl.jellycast.mobile.ui.actions.ActionTarget

private const val HERO_KEY = "hero"

/** The hero, then the rows, with the ad (if any) under the first row. */
@Composable
internal fun HomeFeedList(
    feed: HomeFeed,
    unavailableIds: Set<String>,
    onOpen: (Route) -> Unit,
    onPlay: (PlayableItem) -> Unit,
    onShowActions: (ActionTarget) -> Unit,
    onShowAd: (HomeAd) -> Unit,
    modifier: Modifier = Modifier,
    settingsButton: @Composable () -> Unit = {},
) {
    val isRegular = LocalLayout.current.isRegular
    val statusBar = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    BoxWithConstraints(modifier.fillMaxSize()) {
        val metrics = homeMetrics(maxWidth, isRegular)
        val containerHeight = maxHeight
        val onTileClick: (HomeTile) -> Unit = { tile ->
            val playable = (tile as? HomeTile.Continue)?.item
            if (playable != null) onPlay(playable) else onOpen(tile.route)
        }
        val onLongPress: (HomeTile) -> Unit = { onShowActions(it.actionTarget) }
        LazyColumn(
            contentPadding = PaddingValues(
                top = statusBar + if (isRegular) 12.dp else 8.dp,
                bottom = 24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(metrics.rowGap),
            modifier = Modifier.fillMaxSize(),
        ) {
            item(key = HERO_KEY, contentType = HERO_KEY) {
                Box {
                    HomeHero(
                        featured = feed.featured,
                        metrics = metrics,
                        containerHeight = containerHeight,
                        onPlay = onPlay,
                        onOpen = { onOpen(it.route) },
                        onLongPress = onLongPress,
                    )
                    Box(Modifier.align(Alignment.TopEnd).padding(end = metrics.margin)) {
                        settingsButton()
                    }
                }
            }
            itemsIndexed(feed.rows, key = { _, row ->
                row.kind
            }, contentType = { _, _ -> "row" }) { position, row ->
                Column {
                    HomePosterRow(row, metrics, unavailableIds, onTileClick, onLongPress)
                    val ad = feed.ad
                    if (position == 0 && ad != null) {
                        HomeAdBanner(ad, metrics, onClick = {
                            onShowAd(ad)
                        }, Modifier.padding(top = metrics.rowGap))
                    }
                }
            }
        }
    }
}
