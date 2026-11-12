package nl.jellycast.core.playback

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ExternalSubtitleIdTest {
    @Test
    fun `a sidecar id reads back as the server's stream index, also with Media3's prefix`() {
        assertEquals(4, externalSubtitleIndex(externalSubtitleId(4)))
        assertEquals(12, externalSubtitleIndex("1:${externalSubtitleId(12)}"))
    }

    @Test
    fun `a track from the file is not a sidecar`() {
        assertNull(externalSubtitleIndex("0:3"))
        assertNull(externalSubtitleIndex(null))
    }
}
