package nl.jellycast.core.playback

import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.text.Cue
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSourceUtil
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.extractor.text.SubtitleParser
import androidx.media3.extractor.text.webvtt.WebvttParser
import java.io.IOException
import kotlinx.coroutines.withContext
import nl.jellycast.core.common.AppDispatchers
import org.jellyfin.sdk.api.client.ApiClient
import timber.log.Timber

fun interface SubtitleFileLoader {
    /** `null` when the file can't be loaded; the player then shows nothing for it. */
    suspend fun load(url: String): List<TimedCues<Cue>>?
}

/**
 * Loads a whole subtitle file as WebVTT, so the app can show it earlier than the file says: cues
 * from Media3 only arrive at their own time.
 */
@OptIn(UnstableApi::class)
class ExternalSubtitleLoader(private val api: ApiClient, private val dispatchers: AppDispatchers) :
    SubtitleFileLoader {
    override suspend fun load(url: String): List<TimedCues<Cue>>? = withContext(dispatchers.io) {
        val source =
            DefaultHttpDataSource
                .Factory()
                .setDefaultRequestProperties(mapOf("Authorization" to api.authorizationHeader()))
                .createDataSource()
        try {
            source.open(DataSpec(Uri.parse(url)))
            val bytes = DataSourceUtil.readToEnd(source)
            buildList {
                WebvttParser().parse(bytes, SubtitleParser.OutputOptions.allCues()) { cues ->
                    val endMs =
                        if (cues.durationUs == C.TIME_UNSET) {
                            Long.MAX_VALUE
                        } else {
                            cues.endTimeUs / US_PER_MS
                        }
                    add(TimedCues(cues.startTimeUs / US_PER_MS, endMs, cues.cues))
                }
            }
        } catch (e: IOException) {
            Timber.w(e, "Subtitle file failed to load")
            null
        } finally {
            DataSourceUtil.closeQuietly(source)
        }
    }

    private companion object {
        const val US_PER_MS = 1_000L
    }
}
