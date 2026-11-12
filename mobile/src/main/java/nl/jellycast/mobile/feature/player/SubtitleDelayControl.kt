package nl.jellycast.mobile.feature.player

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.Tracks
import nl.jellycast.core.model.PlaybackPlan
import nl.jellycast.core.playback.PlaybackSettingsStore
import nl.jellycast.core.playback.SubtitleDelayState
import nl.jellycast.core.playback.formatSubtitleDelay
import nl.jellycast.core.playback.subtitleDelayState
import nl.jellycast.core.playback.subtitleSelection
import nl.jellycast.mobile.R
import nl.jellycast.mobile.core.designsystem.component.ListSectionLabel
import nl.jellycast.mobile.core.designsystem.component.pressable
import nl.jellycast.mobile.core.designsystem.theme.JellyCastColors
import nl.jellycast.mobile.core.designsystem.theme.JellyCastText
import org.koin.compose.koinInject

/** The delay of the subtitle that shows now, as remembered on this device. */
@Composable
fun rememberSubtitleDelay(
    plan: PlaybackPlan?,
    tracks: Tracks,
    store: PlaybackSettingsStore = koinInject(),
): SubtitleDelayState? {
    val settings by store.settings.collectAsStateWithLifecycle()
    return remember(plan, tracks, settings.subtitleDelays) {
        plan?.let { subtitleDelayState(tracks.subtitleSelection(it), it, settings) }
    }
}

/** Under the subtitle list; only for a text subtitle that shows now. */
@Composable
fun SubtitleDelaySection(
    plan: PlaybackPlan,
    tracks: Tracks,
    modifier: Modifier = Modifier,
    store: PlaybackSettingsStore = koinInject(),
) {
    val delay = rememberSubtitleDelay(plan, tracks, store) ?: return
    Column(modifier) {
        ListSectionLabel(
            stringResource(R.string.player_subtitle_delay),
            Modifier.padding(start = 4.dp, top = 8.dp, bottom = 14.dp),
        )
        SubtitleDelayControl(
            delay = delay,
            onChange = { store.setSubtitleDelay(delay.itemId, delay.streamIndex, it) },
        )
    }
}

@Composable
private fun SubtitleDelayControl(
    delay: SubtitleDelayState,
    onChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val seconds = formatSubtitleDelay(delay.ms, LocalConfiguration.current.locales[0])
    Column(
        modifier
            .fillMaxWidth()
            .clip(ControlShape)
            .background(JellyCastColors.Text.copy(alpha = 0.05f))
            .border(BorderStroke(1.5.dp, JellyCastColors.Text.copy(alpha = 0.10f)), ControlShape)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            stringResource(R.string.player_subtitle_delay_hint),
            style = JellyCastText.Subheadline,
            color = JellyCastColors.TextMuted,
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            StepButton("−", stringResource(R.string.player_subtitle_delay_earlier)) {
                onChange(delay.stepped(-1))
            }
            Text(
                stringResource(R.string.player_subtitle_delay_value, seconds),
                style = JellyCastText.Body.copy(fontWeight = FontWeight.SemiBold),
                color = JellyCastColors.Text,
            )
            StepButton("+", stringResource(R.string.player_subtitle_delay_later)) {
                onChange(delay.stepped(1))
            }
            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                if (delay.ms != 0) {
                    Text(
                        stringResource(R.string.player_subtitle_delay_reset),
                        style = JellyCastText.Body,
                        color = JellyCastColors.Accent,
                        modifier = Modifier.pressable(onClick = { onChange(0) }).padding(8.dp),
                    )
                }
            }
        }
    }
}
