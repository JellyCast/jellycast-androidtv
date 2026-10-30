package nl.jellycast.mobile.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
import nl.jellycast.mobile.core.designsystem.component.ArtworkImage
import nl.jellycast.mobile.core.designsystem.component.pressable
import nl.jellycast.mobile.core.designsystem.theme.JellyCastColors
import nl.jellycast.mobile.core.designsystem.theme.JellyCastText

private const val CARD_HEIGHT_PER_WIDTH = 1.25f
private const val BANNER_HEIGHT_PER_WIDTH = 9f / 16f
private const val BANNER_MAX_HEIGHT_FRACTION = 0.5f
private const val BANNER_TEXT_FRACTION = 0.45f
private val LogoMaxWidth = 360.dp
private val LogoMaxHeight = 110.dp
private val BannerTextBottom = 36.dp

/**
 * The top of Home, from the top edge of the screen like a detail: on a phone one large poster, on
 * a tablet a wide backdrop to swipe through a few titles. Tapping it opens the title; Play starts
 * it.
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
    val height = homeHeroHeight(metrics, containerHeight)
    if (metrics.isRegular) {
        HeroBanner(featured, metrics, height, onPlay, onOpen, onLongPress, modifier)
    } else {
        featured.firstOrNull()?.let {
            HeroCard(it, metrics, height, onPlay, onOpen, onLongPress, modifier)
        }
    }
}

/** The full width plus the status bar it runs under. */
@Composable
internal fun homeHeroHeight(metrics: HomeMetrics, containerHeight: Dp): Dp {
    val statusBar = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val width = metrics.fullWidth
    val image =
        if (metrics.isRegular) {
            minOf(width * BANNER_HEIGHT_PER_WIDTH, containerHeight * BANNER_MAX_HEIGHT_FRACTION)
        } else {
            width * CARD_HEIGHT_PER_WIDTH
        }
    return image + statusBar
}

@Composable
private fun HeroCard(
    featured: HomeFeatured,
    metrics: HomeMetrics,
    height: Dp,
    onPlay: (PlayableItem) -> Unit,
    onOpen: (HomeTile) -> Unit,
    onLongPress: (HomeTile) -> Unit,
    modifier: Modifier = Modifier,
) {
    val tile = featured.tile
    val widthPx = with(LocalDensity.current) { metrics.fullWidth.toPx().roundToInt() }
    Box(
        modifier
            .fillMaxWidth()
            .height(height)
            .clipToBounds()
            .pressable(onClick = { onOpen(tile) }, onLongClick = { onLongPress(tile) }),
    ) {
        ArtworkImage(
            url = tile.posterUrl?.let { withFillWidth(it, widthPx) },
            title = tile.title,
            modifier = Modifier.fillMaxSize(),
        )
        HeroFade()
        Column(
            Modifier.align(Alignment.BottomCenter).padding(horizontal = metrics.margin),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            HeroMeta(tile)
            HeroPlayButton(featured, onPlay)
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
            .fillMaxWidth()
            .height(height)
            .clipToBounds(),
    ) {
        HorizontalPager(pager, Modifier.fillMaxSize(), key = {
            featured[it].tile.contentId
        }) { page ->
            HeroSlide(featured[page], metrics, onPlay, onOpen, onLongPress)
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
    metrics: HomeMetrics,
    onPlay: (PlayableItem) -> Unit,
    onOpen: (HomeTile) -> Unit,
    onLongPress: (HomeTile) -> Unit,
) {
    val tile = featured.tile
    val width = metrics.fullWidth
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
        HeroFade()
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.linearGradient(
                        0f to JellyCastColors.Background.copy(alpha = 0.8f),
                        0.6f to JellyCastColors.Background.copy(alpha = 0f),
                        start = Offset(0f, Float.POSITIVE_INFINITY),
                        end = Offset(Float.POSITIVE_INFINITY, 0f),
                    ),
                ),
        )
        Column(
            Modifier
                .align(Alignment.BottomStart)
                .padding(start = metrics.margin, bottom = BannerTextBottom)
                .width(width * BANNER_TEXT_FRACTION),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            HeroLogo(tile, logoPx)
            HeroMeta(tile)
            HeroPlayButton(featured, onPlay)
        }
    }
}

/**
 * Darker under the status bar so it stays readable, and into the background at the bottom so the
 * rows follow on, as on a detail.
 */
@Composable
private fun HeroFade() {
    Box(
        Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    0f to JellyCastColors.Background.copy(alpha = 0.45f),
                    0.2f to JellyCastColors.Background.copy(alpha = 0f),
                    0.5f to JellyCastColors.Background.copy(alpha = 0f),
                    0.8f to JellyCastColors.Background.copy(alpha = 0.75f),
                    1f to JellyCastColors.Background,
                ),
            ),
    )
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

/**
 * Play (or Continue) as an outline, like the play button on a detail, so it doesn't pull the eye
 * away from browsing.
 */
@Composable
private fun HeroPlayButton(featured: HomeFeatured, onPlay: (PlayableItem) -> Unit) {
    val playable = featured.playable ?: return
    Row(
        Modifier
            .defaultMinSize(minHeight = 44.dp)
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.25f))
            .border(1.5.dp, JellyCastColors.Text.copy(alpha = 0.85f), CircleShape)
            .pressable({ onPlay(playable) })
            .padding(horizontal = 22.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painterResource(R.drawable.ic_play),
            null,
            Modifier.size(16.dp),
            tint = JellyCastColors.Text,
        )
        Spacer(Modifier.width(8.dp))
        Text(
            stringResource(
                if (playable.isInProgress) R.string.home_continue else R.string.home_play,
            ),
            style = JellyCastText.Headline,
            color = JellyCastColors.Text,
            maxLines = 1,
        )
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
