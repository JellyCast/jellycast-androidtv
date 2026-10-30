package nl.jellycast.mobile.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import kotlin.math.floor
import kotlin.math.roundToInt
import nl.jellycast.core.network.withFillWidth
import nl.jellycast.mobile.R
import nl.jellycast.mobile.core.designsystem.component.ArtworkImage
import nl.jellycast.mobile.core.designsystem.component.ProgressLine
import nl.jellycast.mobile.core.designsystem.component.pressable
import nl.jellycast.mobile.core.designsystem.theme.JellyCastColors
import nl.jellycast.mobile.core.designsystem.theme.JellyCastText

private const val PEEK_FRACTION = 0.3f
private const val MINIMUM_POSTERS = 3f
private const val POSTER_HEIGHT_PER_WIDTH = 1.5f
private const val AD_IMAGE_HEIGHT_PER_WIDTH = 9f / 16f
private val PosterShape = RoundedCornerShape(8.dp)

/**
 * Margins and poster sizes of Home for one width: as many posters as fit at about the target
 * width, plus a part of the next one so the row shows it scrolls.
 */
internal data class HomeMetrics(
    val margin: Dp,
    val posterGap: Dp,
    val posterWidth: Dp,
    val contentWidth: Dp,
    val isRegular: Boolean,
) {
    val posterHeight: Dp get() = posterWidth * POSTER_HEIGHT_PER_WIDTH
    val rowGap: Dp get() = if (isRegular) 28.dp else 22.dp
    val fullWidth: Dp get() = contentWidth + margin * 2
}

internal fun homeMetrics(width: Dp, isRegular: Boolean): HomeMetrics {
    val margin = if (isRegular) 32.dp else 16.dp
    val gap = if (isRegular) 12.dp else 8.dp
    val target = if (isRegular) 128.dp else 108.dp
    val room = (width - margin).coerceAtLeast(0.dp)
    val whole = maxOf(MINIMUM_POSTERS, floor((room + gap) / (target + gap)))
    val poster = ((room - gap * whole) / (whole + PEEK_FRACTION)).coerceAtLeast(0.dp)
    return HomeMetrics(
        margin = margin,
        posterGap = gap,
        posterWidth = poster,
        contentWidth = (width - margin * 2).coerceAtLeast(0.dp),
        isRegular = isRegular,
    )
}

/** A heading with a row of posters that scrolls sideways. */
@Composable
internal fun HomePosterRow(
    row: HomeRow,
    metrics: HomeMetrics,
    unavailableIds: Set<String>,
    onTileClick: (HomeTile) -> Unit,
    onTileLongPress: (HomeTile) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            stringResource(row.kind.title),
            style = JellyCastText.Title3.copy(fontWeight = FontWeight.Bold),
            color = JellyCastColors.Text,
            modifier = Modifier.padding(horizontal = metrics.margin).semantics { heading() },
        )
        val state = rememberLazyListState()
        LazyRow(
            state = state,
            contentPadding = PaddingValues(horizontal = metrics.margin),
            horizontalArrangement = Arrangement.spacedBy(metrics.posterGap),
            flingBehavior = rememberSnapFlingBehavior(state),
        ) {
            items(row.tiles, key = { it.contentId }) { tile ->
                val unavailable = tile.itemId in unavailableIds
                HomePoster(
                    tile = tile,
                    metrics = metrics,
                    unavailable = unavailable,
                    onClick = { onTileClick(tile) },
                    onLongClick = { onTileLongPress(tile) },
                )
            }
        }
    }
}

/** A 2:3 poster with the title and one short line under it; progress on the poster. */
@Composable
private fun HomePoster(
    tile: HomeTile,
    metrics: HomeMetrics,
    unavailable: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val widthPx = with(LocalDensity.current) { metrics.posterWidth.toPx().roundToInt() }
    Column(
        Modifier
            .width(metrics.posterWidth)
            .unavailableWhen(unavailable)
            .pressable(onClick, onLongClick, enabled = !unavailable),
    ) {
        Box(Modifier.size(metrics.posterWidth, metrics.posterHeight).clip(PosterShape)) {
            ArtworkImage(
                url = tile.posterUrl?.let { withFillWidth(it, widthPx) },
                title = tile.title,
                modifier = Modifier.fillMaxSize(),
            )
            tile.progress?.let { ProgressLine(it, Modifier.align(Alignment.BottomCenter)) }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            tile.title,
            style = JellyCastText.Footnote.copy(fontWeight = FontWeight.SemiBold),
            color = JellyCastColors.Text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            tile.meta() ?: " ",
            style = JellyCastText.Caption,
            color = JellyCastColors.TextMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Now and then an ad between the rows, marked "Ad"; a tap opens what it is and why. */
@Composable
internal fun HomeAdBanner(
    ad: HomeAd,
    metrics: HomeMetrics,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val imageWidth = metrics.posterWidth * if (metrics.isRegular) 2f else 1.4f
    Row(
        modifier
            .fillMaxWidth()
            .pressable(onClick)
            .padding(horizontal = metrics.margin),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AsyncImage(
            model = ad.campaign.imageUrl,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier =
                Modifier
                    .size(imageWidth, imageWidth * AD_IMAGE_HEIGHT_PER_WIDTH)
                    .clip(PosterShape)
                    .background(JellyCastColors.Surface),
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                stringResource(R.string.ad_label).uppercase(),
                style = JellyCastText.Caption2.copy(fontWeight = FontWeight.Bold),
                color = JellyCastColors.Text,
                modifier =
                    Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(JellyCastColors.Rail)
                        .padding(horizontal = 5.dp, vertical = 2.dp),
            )
            Text(
                ad.campaign.title ?: ad.campaign.advertiser,
                style = JellyCastText.Subheadline.copy(fontWeight = FontWeight.SemiBold),
                color = JellyCastColors.Text,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                ad.campaign.advertiser,
                style = JellyCastText.Caption,
                color = JellyCastColors.TextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
