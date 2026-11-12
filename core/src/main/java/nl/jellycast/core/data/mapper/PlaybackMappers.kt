package nl.jellycast.core.data.mapper

import nl.jellycast.core.model.AudioTrack
import nl.jellycast.core.model.MediaItemSummary
import nl.jellycast.core.model.MediaSegment
import nl.jellycast.core.model.PlayMethod
import nl.jellycast.core.model.SegmentType
import nl.jellycast.core.model.SubtitleTrack
import nl.jellycast.core.model.VideoInfo
import nl.jellycast.core.model.ticksToMs
import org.jellyfin.sdk.model.api.AudioSpatialFormat
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.MediaSegmentDto
import org.jellyfin.sdk.model.api.MediaSegmentType
import org.jellyfin.sdk.model.api.MediaSourceInfo
import org.jellyfin.sdk.model.api.MediaStream
import org.jellyfin.sdk.model.api.MediaStreamType

fun BaseItemDto.toMediaItemSummary(): MediaItemSummary {
    val title =
        if (type == BaseItemKind.EPISODE) {
            "${seriesName.orEmpty()} ${parentIndexNumber ?: 0}x${indexNumber ?: 0}"
        } else {
            name.orEmpty()
        }
    return MediaItemSummary(
        id = id.toString(),
        title = title,
        subtitle = productionYear?.toString().orEmpty(),
        resumePositionMs = userData?.playbackPositionTicks?.ticksToMs() ?: 0L,
    )
}

fun MediaSourceInfo.playMethod(): PlayMethod = when {
    supportsDirectPlay -> PlayMethod.DirectPlay
    supportsDirectStream && transcodingUrl != null -> PlayMethod.DirectStream
    else -> PlayMethod.Transcode
}

/** Parses `TranscodeReasons=A,B` from the transcoding URL. */
fun transcodeReasons(transcodingUrl: String?): List<String> {
    val query = transcodingUrl?.substringAfter('?', "") ?: return emptyList()
    return query
        .split('&')
        .firstOrNull { it.startsWith("TranscodeReasons=", ignoreCase = true) }
        ?.substringAfter('=')
        ?.replace("%2C", ",", ignoreCase = true)
        ?.split(',')
        ?.filter { it.isNotBlank() }
        .orEmpty()
}

fun MediaSourceInfo.videoInfo(): VideoInfo? {
    val video = mediaStreams?.firstOrNull { it.type == MediaStreamType.VIDEO } ?: return null
    return VideoInfo(
        codec = video.codec.orEmpty(),
        width = video.width ?: 0,
        height = video.height ?: 0,
        frameRate = video.realFrameRate ?: video.averageFrameRate,
        rangeType = video.videoRangeType.serialName,
        dolbyVisionProfile = video.dvProfile,
        interlaced = video.isInterlaced,
    )
}

fun MediaSourceInfo.audioTracks(): List<AudioTrack> =
    mediaStreams.orEmpty().filter { it.type == MediaStreamType.AUDIO }.map { it.toAudioTrack() }

/**
 * The file's tracks, then the text files next to it (downloaded subtitles). The server converts
 * those to WebVTT at [baseUrl]; reading such a file is cheap, unlike extracting one from the movie.
 */
fun MediaSourceInfo.subtitleTracks(baseUrl: String, itemId: String): List<SubtitleTrack> =
    mediaStreams.orEmpty().mapNotNull { stream ->
        when {
            stream.type != MediaStreamType.SUBTITLE -> null

            !stream.isExternal -> stream.toSubtitleTrack()

            stream.codec?.lowercase() in ExternalTextCodecs ->
                stream.toSubtitleTrack().copy(
                    isExternal = true,
                    deliveryUrl = externalSubtitleUrl(baseUrl, itemId, id ?: itemId, stream.index),
                )

            else -> null
        }
    }

internal fun externalSubtitleUrl(
    baseUrl: String,
    itemId: String,
    mediaSourceId: String,
    index: Int,
): String = "${baseUrl.trimEnd('/')}/Videos/$itemId/$mediaSourceId/Subtitles/$index/0/Stream.vtt"

private val ExternalTextCodecs = setOf("srt", "subrip", "vtt", "webvtt", "ass", "ssa")

private fun MediaStream.toAudioTrack() = AudioTrack(
    index = index,
    language = language,
    codec = codec.orEmpty(),
    channels = channels,
    title = displayTitle ?: title,
    isDefault = isDefault,
    isAtmos = audioSpatialFormat == AudioSpatialFormat.DOLBY_ATMOS,
)

fun MediaStream.toSubtitleTrack() = SubtitleTrack(
    index = index,
    language = language,
    codec = codec.orEmpty(),
    title = title,
    isDefault = isDefault,
    isForced = isForced,
    isHearingImpaired = isHearingImpaired,
)

fun MediaSegmentDto.toMediaSegment(): MediaSegment? {
    val type =
        when (type) {
            MediaSegmentType.INTRO -> SegmentType.Intro
            MediaSegmentType.RECAP -> SegmentType.Recap
            MediaSegmentType.COMMERCIAL -> SegmentType.Commercial
            MediaSegmentType.PREVIEW -> SegmentType.Preview
            MediaSegmentType.OUTRO -> SegmentType.Outro
            MediaSegmentType.UNKNOWN -> return null
        }
    if (endTicks <= startTicks) return null
    return MediaSegment(type, startTicks.ticksToMs(), endTicks.ticksToMs())
}
