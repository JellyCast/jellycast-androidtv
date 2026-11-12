package nl.jellycast.core.playback

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.math.abs
import nl.jellycast.core.model.PlaybackPlan

const val SUBTITLE_DELAY_STEP_MS = 100
const val MAX_SUBTITLE_DELAY_MS = 30_000

private const val MAX_REMEMBERED = 200

/**
 * The subtitle delay per item and server stream index, in ms; positive shows subtitles later.
 * Only non-zero delays are kept, the most recent last, so the oldest drop off first.
 */
data class SubtitleDelays(val entries: Map<String, Int> = emptyMap()) {
    fun of(itemId: String, streamIndex: Int): Int = entries[key(itemId, streamIndex)] ?: 0

    fun with(itemId: String, streamIndex: Int, ms: Int): SubtitleDelays {
        val key = key(itemId, streamIndex)
        val rest = entries - key
        val updated = if (ms == 0) rest else rest + (key to ms)
        return SubtitleDelays(
            updated.entries.toList().takeLast(MAX_REMEMBERED).associate {
                it.key to it.value
            },
        )
    }

    fun encode(): String = entries.entries.joinToString(";") { "${it.key}=${it.value}" }

    companion object {
        fun decode(text: String?): SubtitleDelays = SubtitleDelays(
            text.orEmpty()
                .split(';')
                .mapNotNull { entry ->
                    val key = entry.substringBefore('=', "").takeIf { it.isNotEmpty() }
                    val ms = entry.substringAfter('=', "").toIntOrNull()
                    if (key != null && ms != null && ms != 0) key to ms else null
                }.toMap(),
        )

        private fun key(itemId: String, streamIndex: Int) = "$itemId/$streamIndex"
    }
}

/**
 * Earlier than the file only works for a subtitle file the app holds whole (an external file with
 * direct play); embedded and streamed cues arrive at their own time and can only be held back.
 */
fun subtitleDelayRange(canShowEarlier: Boolean): IntRange =
    (if (canShowEarlier) -MAX_SUBTITLE_DELAY_MS else 0)..MAX_SUBTITLE_DELAY_MS

/** "+0,3", "−1,5" or "0,0" with the decimal sign of [locale]. */
fun formatSubtitleDelay(ms: Int, locale: Locale): String {
    val number = DecimalFormat("0.0", DecimalFormatSymbols.getInstance(locale))
        .format(abs(ms) / 1000.0)
    return when {
        ms > 0 -> "+$number"
        ms < 0 -> "−$number"
        else -> number
    }
}

/** The delay of the subtitle that shows now; `null` when it has none (off, or an image). */
data class SubtitleDelayState(
    val itemId: String,
    val streamIndex: Int,
    val ms: Int,
    val range: IntRange,
) {
    fun stepped(steps: Int): Int = (ms + steps * SUBTITLE_DELAY_STEP_MS).coerceIn(range)
}

fun subtitleDelayState(
    selection: SubtitleSelection?,
    plan: PlaybackPlan,
    settings: PlaybackSettings,
): SubtitleDelayState? {
    if (selection == null || selection.isImage) return null
    val range = subtitleDelayRange(selection.canShowEarlier)
    val ms = settings.subtitleDelays.of(plan.itemId, selection.streamIndex).coerceIn(range)
    return SubtitleDelayState(plan.itemId, selection.streamIndex, ms, range)
}
