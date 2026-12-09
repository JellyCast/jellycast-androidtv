package nl.jellycast.core.model

/** What another device (the iOS app, home automation) asks the app to do, through the server. */
sealed interface RemoteCommand {
    data object Pause : RemoteCommand

    data object Unpause : RemoteCommand

    data object PlayPause : RemoteCommand

    data object Stop : RemoteCommand

    data object NextEpisode : RemoteCommand

    /** The previous episode, or the start of what plays. */
    data object PreviousEpisode : RemoteCommand

    /**
     * Replaces what plays; [startPositionMs] is where the phone wants it to start, [streams] the
     * tracks it played there.
     */
    data class Play(
        val itemId: String,
        val startPositionMs: Long,
        val streams: StreamChoice = StreamChoice(null, null),
    ) : RemoteCommand

    data class Seek(val positionMs: Long) : RemoteCommand

    /** Jellyfin stream index, counted over all streams of the media source. */
    data class SetAudioStream(val index: Int) : RemoteCommand

    /** Jellyfin stream index; [NO_STREAM] turns subtitles off. */
    data class SetSubtitleStream(val index: Int) : RemoteCommand

    /** The app's own volume, 0–100; the TV's volume stays the remote's. */
    data class SetVolume(val level: Int) : RemoteCommand

    data class StepVolume(val up: Boolean) : RemoteCommand

    /** `null` toggles. */
    data class Mute(val muted: Boolean?) : RemoteCommand

    /** Shown on any screen. */
    data class DisplayMessage(val header: String, val text: String, val timeoutMs: Long?) :
        RemoteCommand

    companion object {
        const val NO_STREAM = -1
    }
}
