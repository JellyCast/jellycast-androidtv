package nl.jellycast.core.playback

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.common.text.Cue
import androidx.media3.common.text.CueGroup
import androidx.media3.common.util.UnstableApi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import nl.jellycast.core.model.PlaybackPlan

private const val TICK_MS = 50L

/**
 * Feeds the subtitle view with [delayMs] applied. Without a delay the player's cues pass straight
 * through; with one they are held back. A selected external file is shown from the whole file
 * instead, so it can also move earlier. Use on the main thread, with a main-thread [scope].
 */
@OptIn(UnstableApi::class)
class SubtitleOutput(
    private val player: Player,
    private val plan: PlaybackPlan,
    private val loader: SubtitleFileLoader,
    private val scope: CoroutineScope,
    private val show: (List<Cue>) -> Unit,
) : Player.Listener {
    var delayMs: Int = 0
        set(value) {
            if (field == value) return
            val wasDelayed = field != 0
            field = value
            if (wasDelayed && value == 0 && fileIndex == null) {
                output(delayed.latest())
                delayed.clear()
            }
            updateTicker()
        }

    private val delayed = DelayedCues<Cue>()
    private var fileIndex: Int? = null
    private var file: List<TimedCues<Cue>>? = null
    private var loadJob: Job? = null
    private var ticker: Job? = null
    private var shown: List<Cue> = emptyList()

    fun start() {
        player.addListener(this)
        onTracksChanged(player.currentTracks)
    }

    fun stop() {
        player.removeListener(this)
        loadJob?.cancel()
        ticker?.cancel()
        output(emptyList())
    }

    override fun onCues(cueGroup: CueGroup) {
        if (fileIndex != null) return
        if (delayMs == 0) {
            output(cueGroup.cues)
        } else {
            delayed.add(player.currentPosition, cueGroup.cues)
        }
    }

    override fun onPositionDiscontinuity(
        oldPosition: Player.PositionInfo,
        newPosition: Player.PositionInfo,
        reason: Int,
    ) {
        if (reason == Player.DISCONTINUITY_REASON_SEEK && fileIndex == null && delayMs != 0) {
            delayed.clear()
            output(emptyList())
        }
    }

    override fun onTracksChanged(tracks: Tracks) {
        val index =
            tracks.groups
                .firstOrNull { it.type == C.TRACK_TYPE_TEXT && it.isSelected }
                ?.externalSubtitleIndex()
        if (index == fileIndex) return
        fileIndex = index
        file = null
        loadJob?.cancel()
        delayed.clear()
        output(emptyList())
        val url = plan.subtitleTracks.firstOrNull { it.index == index }?.deliveryUrl
        if (url != null) {
            loadJob = scope.launch { file = loader.load(url) }
        }
        updateTicker()
    }

    private fun updateTicker() {
        val needed = fileIndex != null || delayMs != 0
        if (!needed) {
            ticker?.cancel()
            ticker = null
        } else if (ticker == null) {
            ticker = scope.launch {
                while (isActive) {
                    tick()
                    delay(TICK_MS)
                }
            }
        }
    }

    private fun tick() {
        val positionMs = player.currentPosition
        val cues =
            if (fileIndex != null) {
                file?.cuesAt(positionMs - delayMs).orEmpty()
            } else {
                delayed.at(positionMs, delayMs.toLong())
            }
        output(cues)
    }

    // By identity: Cue.equals compares PGS bitmaps pixel by pixel.
    private fun output(cues: List<Cue>) {
        if (cues.size == shown.size && cues.indices.all { cues[it] === shown[it] }) return
        shown = cues
        show(cues)
    }
}
