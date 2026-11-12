package nl.jellycast.core.data

import nl.jellycast.core.data.mapper.subtitleTracks
import org.jellyfin.sdk.model.api.MediaProtocol
import org.jellyfin.sdk.model.api.MediaSourceInfo
import org.jellyfin.sdk.model.api.MediaSourceType
import org.jellyfin.sdk.model.api.MediaStream
import org.jellyfin.sdk.model.api.MediaStreamProtocol
import org.jellyfin.sdk.model.api.MediaStreamType
import org.junit.Assert.assertEquals
import org.junit.Test

class PlaybackMappersTest {
    private fun subtitle(index: Int, codec: String, external: Boolean, language: String = "eng") =
        MediaStream(
            type = MediaStreamType.SUBTITLE,
            codec = codec,
            language = language,
            index = index,
            isInterlaced = false,
            isDefault = false,
            isForced = false,
            isHearingImpaired = false,
            isExternal = external,
            isTextSubtitleStream = codec != "PGSSUB",
            supportsExternalStream = true,
        )

    private fun source(vararg streams: MediaStream) = MediaSourceInfo(
        id = "src",
        protocol = MediaProtocol.FILE,
        type = MediaSourceType.DEFAULT,
        isRemote = false,
        readAtNativeFramerate = false,
        ignoreDts = false,
        ignoreIndex = false,
        genPtsInput = false,
        supportsTranscoding = true,
        supportsDirectStream = true,
        supportsDirectPlay = true,
        isInfiniteStream = false,
        requiresOpening = false,
        requiresClosing = false,
        requiresLooping = false,
        supportsProbing = true,
        transcodingSubProtocol = MediaStreamProtocol.HTTP,
        hasSegments = false,
        useMostCompatibleTranscodingProfile = false,
        mediaStreams = streams.toList(),
    )

    @Test
    fun `external text files come along with a WebVTT url, embedded tracks without`() {
        val tracks =
            source(
                subtitle(2, "subrip", external = false),
                subtitle(3, "srt", external = true, language = "dut"),
            ).subtitleTracks("http://server:8096/", "item")

        assertEquals(listOf(2, 3), tracks.map { it.index })
        assertEquals(listOf(false, true), tracks.map { it.isExternal })
        assertEquals(null, tracks[0].deliveryUrl)
        assertEquals(
            "http://server:8096/Videos/item/src/Subtitles/3/0/Stream.vtt",
            tracks[1].deliveryUrl,
        )
    }

    @Test
    fun `an external image subtitle is left out`() {
        val tracks =
            source(subtitle(4, "PGSSUB", external = true)).subtitleTracks("http://s", "item")

        assertEquals(emptyList<Int>(), tracks.map { it.index })
    }
}
