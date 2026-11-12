package nl.jellycast.core.playback

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.MimeTypes
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import nl.jellycast.core.model.PlayMethod
import nl.jellycast.core.model.PlaybackPlan
import nl.jellycast.core.model.StreamChoice
import nl.jellycast.core.model.SubtitleTrack

/**
 * With direct play every track is in the file and ExoPlayer would pick its own. Jellyfin indexes
 * count over all streams; ExoPlayer counts per type in file order, so tracks are matched by name.
 */
@OptIn(UnstableApi::class)
fun Player.applyTrackChoice(plan: PlaybackPlan, tracks: Tracks) {
    if (plan.playMethod != PlayMethod.DirectPlay) return
    val builder = trackSelectionParameters.buildUpon().setTrackTypeDisabled(
        C.TRACK_TYPE_AUDIO,
        false,
    )

    val audioGroups = tracks.groups.filter { it.type == C.TRACK_TYPE_AUDIO }
    val audioTarget = plan.audioTracks.indexOfFirst { it.index == plan.audioStreamIndex }
    plan.audioTracks.getOrNull(audioTarget)?.let { track ->
        val target = ServerTrack(track.title, track.codec, track.channels, track.language)
        matchTrack(target, audioTarget, audioGroups.map { it.toPlayerTrack() })?.let {
            builder.setOverrideForType(TrackSelectionOverride(audioGroups[it].mediaTrackGroup, 0))
        }
    }

    val textGroups = tracks.groups.filter { it.type == C.TRACK_TYPE_TEXT }
    val textGroup =
        plan.subtitleTracks.firstOrNull { it.index == plan.subtitleStreamIndex }?.let { track ->
            if (track.isExternal) {
                textGroups.firstOrNull { it.externalSubtitleIndex() == track.index }
            } else {
                val fileGroups = textGroups.filter { it.externalSubtitleIndex() == null }
                val position = plan.fileSubtitleTracks().indexOf(track)
                val target = ServerTrack(track.title, track.codec, null, track.language)
                matchSubtitle(target, position, fileGroups.map { it.toPlayerTrack() })
                    ?.let(fileGroups::get)
            }
        }
    if (textGroup != null) {
        builder
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
            .setOverrideForType(TrackSelectionOverride(textGroup.mediaTrackGroup, 0))
    } else {
        builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
    }
    trackSelectionParameters = builder.build()
}

/**
 * The server's stream indexes of the tracks that play now, so the server (and an iPhone that takes
 * over) sees a choice made in the menu. Only direct play has every track; otherwise `null`.
 */
@OptIn(UnstableApi::class)
fun Tracks.chosenStreams(plan: PlaybackPlan): StreamChoice? {
    if (plan.playMethod != PlayMethod.DirectPlay) return null
    val audioGroups = groups.filter { it.type == C.TRACK_TYPE_AUDIO }
    val audioPlayers = audioGroups.map { it.toPlayerTrack() }
    val audioPosition = audioGroups.indexOfFirst { it.isSelected }
    val audio =
        plan.audioTracks.withIndex().firstOrNull { (position, track) ->
            val target = ServerTrack(track.title, track.codec, track.channels, track.language)
            matchTrack(target, position, audioPlayers) == audioPosition
        }?.value?.index
    val selectedText = groups.firstOrNull { it.type == C.TRACK_TYPE_TEXT && it.isSelected }
    val subtitle =
        selectedText?.let { group ->
            group.externalSubtitleIndex() ?: run {
                val fileGroups =
                    groups.filter {
                        it.type == C.TRACK_TYPE_TEXT && it.externalSubtitleIndex() == null
                    }
                val textPlayers = fileGroups.map { it.toPlayerTrack() }
                val textPosition = fileGroups.indexOf(group)
                plan.fileSubtitleTracks().withIndex()
                    .firstOrNull { (position, track) ->
                        val target = ServerTrack(track.title, track.codec, null, track.language)
                        matchSubtitle(target, position, textPlayers) == textPosition
                    }?.value?.index
            }
        }
    return StreamChoice(audio ?: plan.audioStreamIndex, subtitle)
}

/** Media3 selects no video track without reporting an error when no decoder can handle it. */
fun Tracks.videoWithoutDecoder(player: Player): Boolean = containsType(C.TRACK_TYPE_VIDEO) &&
    !isTypeSelected(C.TRACK_TYPE_VIDEO) &&
    C.TRACK_TYPE_VIDEO !in player.trackSelectionParameters.disabledTrackTypes

/**
 * Held until the new display mode is active: the file already opens and buffers, but the video
 * decoder only starts after the mode switch.
 */
fun Player.setVideoHeld(held: Boolean) {
    trackSelectionParameters =
        trackSelectionParameters
            .buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, held)
            .build()
}

/**
 * With direct play ExoPlayer would start decoding the default track (e.g. TrueHD) right away, so
 * audio and subtitles stay off until [applyTrackChoice]. Returns `true` when the start is deferred.
 */
fun Player.holdTracksUntilChosen(plan: PlaybackPlan): Boolean {
    if (plan.playMethod != PlayMethod.DirectPlay) return false
    trackSelectionParameters =
        trackSelectionParameters
            .buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, true)
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
            .build()
    return true
}

/** ExoPlayer numbers the file's own tracks in the same order as the server does. */
private fun PlaybackPlan.fileSubtitleTracks() = subtitleTracks.filterNot { it.isExternal }

private const val EXTERNAL_SUBTITLE_ID = "jellycast-external-"

/** The sidecar id of the server's external subtitle stream [index]. */
fun externalSubtitleId(index: Int): String = "$EXTERNAL_SUBTITLE_ID$index"

/** Media3 prefixes merged track ids with the source number, e.g. `1:jellycast-external-4`. */
internal fun externalSubtitleIndex(formatId: String?): Int? =
    formatId?.substringAfter(EXTERNAL_SUBTITLE_ID, "")?.toIntOrNull()

/** The server's stream index when this text track is a sidecar file, else `null`. */
fun Tracks.Group.externalSubtitleIndex(): Int? = externalSubtitleIndex(getTrackFormat(0).id)

@OptIn(UnstableApi::class)
private fun Tracks.Group.toPlayerTrack(): PlayerTrack {
    val format = getTrackFormat(0)
    return PlayerTrack(
        label = format.label,
        mimeType =
            if (format.sampleMimeType == MimeTypes.APPLICATION_MEDIA3_CUES) {
                format.codecs
            } else {
                format.sampleMimeType
            },
        channels = format.channelCount.takeIf { it > 0 },
        language = format.language,
    )
}

/** The subtitle that shows now, as far as its delay goes. */
data class SubtitleSelection(
    val streamIndex: Int,
    /** Only a whole file the app holds can move earlier than its own timing. */
    val canShowEarlier: Boolean,
    /** Image subtitles (and anything the server burns in) get no delay. */
    val isImage: Boolean,
)

@OptIn(UnstableApi::class)
fun Tracks.subtitleSelection(plan: PlaybackPlan): SubtitleSelection? {
    if (plan.playMethod != PlayMethod.DirectPlay) {
        val track = plan.subtitleTracks.firstOrNull { it.index == plan.subtitleStreamIndex }
        return track?.let {
            SubtitleSelection(it.index, canShowEarlier = false, isImage = it.isImageSubtitle())
        }
    }
    val group = groups.firstOrNull { it.type == C.TRACK_TYPE_TEXT && it.isSelected } ?: return null
    val external = group.externalSubtitleIndex()
    val index = external ?: chosenStreams(plan)?.subtitleStreamIndex ?: return null
    val format = group.getTrackFormat(0)
    val codec = codecName(format.sampleMimeType, format.codecs)
    return SubtitleSelection(
        streamIndex = index,
        canShowEarlier = external != null,
        isImage = codec == "PGS" || codec == "VobSub",
    )
}

private fun SubtitleTrack.isImageSubtitle(): Boolean =
    codec.contains("pgs", ignoreCase = true) || codec.contains("dvd", ignoreCase = true)
