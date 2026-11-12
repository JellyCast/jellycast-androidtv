package nl.jellycast.mobile.feature.player

import android.graphics.Color
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.CaptionStyleCompat
import androidx.media3.ui.SubtitleView
import androidx.media3.ui.compose.ContentFrame
import nl.jellycast.core.model.PlaybackPlan
import nl.jellycast.core.playback.SubtitleFileLoader
import nl.jellycast.core.playback.SubtitleOutput
import org.koin.compose.koinInject

private const val SUBTITLE_TEXT_FRACTION = 0.05f
private const val SUBTITLE_BOTTOM_FRACTION = 0.07f

/**
 * The picture (on a SurfaceView, which ignores alpha and scale: it is moved and sized by layout
 * only) and the subtitles. Composed at one place for the whole play, so the surface never
 * changes between the full and the mini player.
 */
@OptIn(UnstableApi::class)
@Composable
fun VideoSurface(
    player: Player?,
    plan: PlaybackPlan?,
    subtitleDelayMs: Int,
    showsSubtitles: Boolean,
    modifier: Modifier = Modifier,
) {
    Box(modifier.background(ComposeColor.Black), contentAlignment = Alignment.Center) {
        ContentFrame(player = player)
        if (showsSubtitles && player != null && plan != null) {
            SubtitleLayer(player, plan, subtitleDelayMs, Modifier.fillMaxSize())
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun SubtitleLayer(
    player: Player,
    plan: PlaybackPlan,
    delayMs: Int,
    modifier: Modifier = Modifier,
    loader: SubtitleFileLoader = koinInject(),
) {
    val context = LocalContext.current
    val view =
        remember {
            SubtitleView(context).apply {
                setApplyEmbeddedStyles(true)
                setFractionalTextSize(SUBTITLE_TEXT_FRACTION)
                setBottomPaddingFraction(SUBTITLE_BOTTOM_FRACTION)
                setStyle(
                    CaptionStyleCompat(
                        Color.WHITE,
                        Color.TRANSPARENT,
                        Color.TRANSPARENT,
                        CaptionStyleCompat.EDGE_TYPE_DROP_SHADOW,
                        Color.BLACK,
                        null,
                    ),
                )
            }
        }
    val scope = rememberCoroutineScope()
    val output =
        remember(player, plan) { SubtitleOutput(player, plan, loader, scope, view::setCues) }
    DisposableEffect(output) {
        output.start()
        onDispose { output.stop() }
    }
    SideEffect { output.delayMs = delayMs }
    AndroidView(factory = { view }, modifier = modifier)
}
