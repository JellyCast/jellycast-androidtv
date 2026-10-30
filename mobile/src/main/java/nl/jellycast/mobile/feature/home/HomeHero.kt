package nl.jellycast.mobile.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import kotlin.math.roundToInt
import nl.jellycast.core.model.PlayableItem
import nl.jellycast.core.network.withFillWidth
import nl.jellycast.mobile.R
import nl.jellycast.mobile.core.designsystem.component.AccentButton
import nl.jellycast.mobile.core.designsystem.component.ArtworkImage
import nl.jellycast.mobile.core.designsystem.component.pressable
import nl.jellycast.mobile.core.designsystem.theme.JellyCastColors
import nl.jellycast.mobile.core.designsystem.theme.JellyCastText

private const val CARD_HEIGHT_PER_WIDTH = 1.25f
private const val BANNER_HEIGHT_PER_WIDTH = 9f / 16f
private const val BANNER_MAX_HEIGHT_FRACTION = 0.5f
private const val BANNER_TEXT_FRACTION = 0.45f
private val CardShape = RoundedCornerShape(12.dp)
private val BannerShape = RoundedCornerShape(16.dp)
private val LogoMaxWidth = 360.dp
private val LogoMaxHeight = 110.dp

/**
 * The top of Home: on a phone one large poster, on a tablet a wide backdrop to swipe through a
 * few titles. Both with Play and Info.
 */
@Composable
internal fun HomeHero(
    featured: List<HomeFeatured>,
    metrics: HomeMetrics,
    containerHeight: Dp,
    onPlay: (PlayableItem) -> Unit,
    onOpen: (HomeTile) -> Unit,
    onLongPress: (HomeTile) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (metrics.isRegular) {
        val height =
            minOf(
                metrics.contentWidth * BANNER_HEIGHT_PER_WIDTH,
                containerHeight * BANNER_MAX_HEIGHT_FRACTION,
            )
        HeroBanner(featured, metrics, height, onPlay, onOpen, onLongPress, modifier)
    } else {
        featured.firstOrNull()?.let {
            HeroCard(it, metrics, onPlay, onOpen, onLongPress, modifier)
        }
    }
}

@Composable
private fun HeroCard(
    featured: HomeFeatured,
    metrics: HomeMetrics,
    onPlay: (PlayableItem) -> Unit,
    onOpen: (HomeTile) -> Unit,
    onLongPress: (HomeTile) -> Unit,
    modifier: Modifier = Modifier,
) {
    val tile = featured.tile
    val widthPx = with(LocalDensity.current) { metrics.contentWidth.toPx().roundToInt() }
    Box(
        modifier
            .padding(horizontal = metrics.margin)
            .fillMaxWidth()
            .aspectRatio(1f / CARD_HEIGHT_PER_WIDTH)
            .clip(CardShape)
            .pressable(onClick = { onOpen(tile) }, onLongClick = { onLongPress(tile) }),
    ) {
        ArtworkImage(
            url = tile.posterUrl?.let { withFillWidth(it, widthPx) },
            title = tile.title,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.55f to JellyCastColors.Background.copy(alpha = 0f),
                        1f to JellyCastColors.Background.copy(alpha = 0.85f),
                    ),
                ),
        )
        Column(
            Modifier.align(Alignment.BottomCenter).padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            HeroMeta(tile)
            HeroButtons(featured, onPlay, onOpen)
        }
    }
}

@Composable
private fun HeroBanner(
    featured: List<HomeFeatured>,
    metrics: HomeMetrics,
    height: Dp,
    onPlay: (PlayableItem) -> Unit,
    onOpen: (HomeTile) -> Unit,
    onLongPress: (HomeTile) -> Unit,
    modifier: Modifier = Modifier,
) {
    val pager = rememberPagerState { featured.size }
    Box(
        modifier
            .padding(horizontal = metrics.margin)
            .fillMaxWidth()
            .height(height)
            .clip(BannerShape),
    ) {
        HorizontalPager(pager, Modifier.fillMaxSize(), key = {
            featured[it].tile.contentId
        }) { page ->
            HeroSlide(featured[page], metrics.contentWidth, onPlay, onOpen, onLongPress)
        }
        if (featured.size > 1) {
            PageDots(
                featured.size,
                pager.currentPage,
                Modifier.align(Alignment.BottomCenter).padding(12.dp),
            )
        }
    }
}

@Composable
private fun HeroSlide(
    featured: HomeFeatured,
    width: Dp,
    onPlay: (PlayableItem) -> Unit,
    onOpen: (HomeTile) -> Unit,
    onLongPress: (HomeTile) -> Unit,
) {
    val tile = featured.tile
    val density = LocalDensity.current
    val widthPx = with(density) { width.toPx().roundToInt() }
    val logoPx = with(density) { LogoMaxWidth.toPx().roundToInt() }
    Box(
        Modifier
            .fillMaxSize()
            .pressable(onClick = { onOpen(tile) }, onLongClick = { onLongPress(tile) }),
    ) {
        ArtworkImage(
            url = tile.backdropUrl?.let { withFillWidth(it, widthPx) },
            title = tile.title,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.linearGradient(
                        0f to JellyCastColors.Background.copy(alpha = 0.9f),
                        0.6f to JellyCastColors.Background.copy(alpha = 0f),
                        start = Offset(0f, Float.POSITIVE_INFINITY),
                        end = Offset(Float.POSITIVE_INFINITY, 0f),
                    ),
                ),
        )
        Column(
            Modifier
                .align(Alignment.BottomStart)
                .width(width * BANNER_TEXT_FRACTION)
                .padding(28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            HeroLogo(tile, logoPx)
            HeroMeta(tile)
            HeroButtons(featured, onPlay, onOpen)
        }
    }
}

/** The logo, fitted in its frame; the title when there is none. */
@Composable
private fun HeroLogo(tile: HomeTile, logoPx: Int) {
    val logo = tile.logoUrl
    if (logo == null) {
        Text(
            tile.title,
            style = JellyCastText.LargeTitle,
            color = JellyCastColors.Text,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    } else {
        AsyncImage(
            model = withFillWidth(logo, logoPx),
            contentDescription = tile.title,
            contentScale = ContentScale.Fit,
            alignment = Alignment.CenterStart,
            modifier = Modifier.widthIn(max = LogoMaxWidth).heightIn(max = LogoMaxHeight),
        )
    }
}

@Composable
private fun HeroMeta(tile: HomeTile) {
    Text(
        tile.heroMeta(),
        style = JellyCastText.Subheadline.copy(fontWeight = FontWeight.Medium),
        color = JellyCastColors.Text,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

/** Play (or Continue) in the accent, Info beside it. */
@Composable
private fun HeroButtons(
    featured: HomeFeatured,
    onPlay: (PlayableItem) -> Unit,
    onOpen: (HomeTile) -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        featured.playable?.let { playable ->
            AccentButton(
                title =
                    stringResource(
                        if (playable.isInProgress) R.string.home_continue else R.string.home_play,
                    ),
                onClick = { onPlay(playable) },
                modifier = Modifier.weight(1f),
                icon = R.drawable.ic_play,
            )
        }
        Row(
            Modifier
                .weight(1f)
                .defaultMinSize(minHeight = 52.dp)
                .clip(CircleShape)
                .background(JellyCastColors.Rail.copy(alpha = 0.85f))
                .pressable({ onOpen(featured.tile) })
                .padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                painterResource(R.drawable.ic_downloads_info),
                null,
                Modifier.size(18.dp),
                tint = JellyCastColors.Text,
            )
            Spacer(Modifier.width(8.dp))
            Text(
                stringResource(R.string.home_info),
                style = JellyCastText.Headline,
                color = JellyCastColors.Text,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun PageDots(count: Int, current: Int, modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        repeat(count) { page ->
            Box(
                Modifier
                    .size(if (page == current) 8.dp else 6.dp)
                    .clip(CircleShape)
                    .background(
                        if (page ==
                            current
                        ) {
                            JellyCastColors.Text
                        } else {
                            JellyCastColors.Text.copy(alpha = 0.4f)
                        },
                    ),
            )
        }
    }
}
