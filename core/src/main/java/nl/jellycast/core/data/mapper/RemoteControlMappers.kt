package nl.jellycast.core.data.mapper

import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import nl.jellycast.core.model.RemoteCommand
import nl.jellycast.core.model.StreamChoice
import nl.jellycast.core.model.ticksToMs

/** `null` for messages the player doesn't act on and for anything unreadable. */
fun parseRemoteCommand(text: String): RemoteCommand? {
    val message =
        try {
            Json.parseToJsonElement(text) as? JsonObject
        } catch (_: SerializationException) {
            null
        } ?: return null
    val data = message["Data"]
    return when (message.string("MessageType")) {
        "Playstate" -> (data as? JsonObject)?.playstateCommand()
        "GeneralCommand" -> (data as? JsonObject)?.generalCommand()
        "Play" -> (data as? JsonObject)?.playCommand()
        else -> null
    }
}

private fun JsonObject.playstateCommand(): RemoteCommand? = when (string("Command")) {
    "Pause" -> RemoteCommand.Pause
    "Unpause" -> RemoteCommand.Unpause
    "PlayPause" -> RemoteCommand.PlayPause
    "Stop" -> RemoteCommand.Stop
    "NextTrack" -> RemoteCommand.NextEpisode
    "PreviousTrack" -> RemoteCommand.PreviousEpisode
    "Seek" -> long("SeekPositionTicks")?.let { RemoteCommand.Seek(it.ticksToMs()) }
    else -> null
}

private fun JsonObject.generalCommand(): RemoteCommand? {
    val arguments = this["Arguments"] as? JsonObject
    fun argument(key: String) = arguments?.string(key)
    return when (string("Name")) {
        "SetAudioStreamIndex" ->
            argument("Index")?.toIntOrNull()?.let { RemoteCommand.SetAudioStream(it) }

        "SetSubtitleStreamIndex" ->
            argument("Index")?.toIntOrNull()?.let { RemoteCommand.SetSubtitleStream(it) }

        "SetVolume" ->
            argument("Volume")?.toIntOrNull()?.let { RemoteCommand.SetVolume(it.coerceIn(0, 100)) }

        "VolumeUp" -> RemoteCommand.StepVolume(up = true)

        "VolumeDown" -> RemoteCommand.StepVolume(up = false)

        "Mute" -> RemoteCommand.Mute(true)

        "Unmute" -> RemoteCommand.Mute(false)

        "ToggleMute" -> RemoteCommand.Mute(null)

        "DisplayMessage" -> {
            val header = argument("Header").orEmpty()
            val text = argument("Text").orEmpty()
            if (header.isBlank() && text.isBlank()) {
                null
            } else {
                RemoteCommand.DisplayMessage(header, text, argument("TimeoutMs")?.toLongOrNull())
            }
        }

        else -> null
    }
}

/** Only "play now" of one item: the player has no queue. */
private fun JsonObject.playCommand(): RemoteCommand? {
    if (string("PlayCommand") != "PlayNow") return null
    val itemId =
        (this["ItemIds"] as? JsonArray)?.firstOrNull()?.jsonPrimitive?.contentOrNull
            ?: return null
    return RemoteCommand.Play(
        itemId.replace("-", ""),
        long("StartPositionTicks")?.ticksToMs() ?: 0,
        StreamChoice(long("AudioStreamIndex")?.toInt(), long("SubtitleStreamIndex")?.toInt()),
    )
}

private fun JsonObject.string(key: String): String? = (this[key] as? JsonPrimitive)?.contentOrNull

private fun JsonObject.long(key: String): Long? = (this[key] as? JsonPrimitive)?.longOrNull
