package nl.jellycast.core.data.repository

import java.net.URLEncoder
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import nl.jellycast.core.common.AppDispatchers
import nl.jellycast.core.data.mapper.parseRemoteCommand
import nl.jellycast.core.model.RemoteCommand
import nl.jellycast.core.playback.authorizationHeader
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.jellyfin.sdk.api.client.ApiClient
import org.jellyfin.sdk.api.client.exception.ApiClientException
import org.jellyfin.sdk.api.client.extensions.sessionApi
import org.jellyfin.sdk.model.api.ClientCapabilitiesDto
import org.jellyfin.sdk.model.api.GeneralCommandType
import org.jellyfin.sdk.model.api.MediaType
import timber.log.Timber

interface RemoteControlRepository {
    /**
     * Tells the server this device can be controlled and streams the commands for it. The
     * connection is open only while the flow is collected.
     */
    fun getCommandStream(): Flow<RemoteCommand>

    /**
     * Tells the server again that this app is open: the WebSocket keep-alive doesn't count as
     * activity, and the iOS app only lists devices active in the last minutes.
     */
    suspend fun reportPresence()
}

/**
 * One WebSocket for the whole app, shared by everything that listens and closed shortly after
 * the last listener stops. Not the SDK's socket: that one didn't reconnect after the app had been
 * in the background, which left the TV unreachable until a restart.
 */
class DefaultRemoteControlRepository(
    private val api: ApiClient,
    private val httpClient: OkHttpClient,
    private val dispatchers: AppDispatchers,
    appScope: CoroutineScope,
) : RemoteControlRepository {
    private val commands: Flow<RemoteCommand> =
        socketCommands()
            .retryWhen { cause, attempt ->
                if (cause is SocketRejected) {
                    // Retrying with the same token only fills the server log with "Token is
                    // required"; wait for a new token (sign-in) or try once more much later.
                    Timber.e(
                        "Remote control socket refused with HTTP %d; waiting for a new token",
                        cause.status,
                    )
                    awaitNewToken(cause.token)
                } else {
                    Timber.w(cause, "Remote control socket closed")
                    delay(ReconnectDelays.getOrElse(attempt.toInt()) { ReconnectDelays.last() })
                }
                true
            }.shareIn(appScope, SharingStarted.WhileSubscribed(StopAfter.inWholeMilliseconds))

    override fun getCommandStream(): Flow<RemoteCommand> = commands

    private fun socketCommands(): Flow<RemoteCommand> = callbackFlow {
        reportPresence()
        val token = api.accessToken ?: throw IllegalStateException("Not signed in")
        val request = socketRequest(token) ?: throw IllegalStateException("Not signed in")
        val socket =
            httpClient.newWebSocket(
                request,
                object : WebSocketListener() {
                    override fun onMessage(webSocket: WebSocket, text: String) {
                        parseRemoteCommand(text)?.let { trySend(it) }
                    }

                    override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                        close(SocketClosed("closed with $code"))
                    }

                    override fun onFailure(
                        webSocket: WebSocket,
                        t: Throwable,
                        response: Response?,
                    ) {
                        val status = response?.code
                        close(
                            when {
                                status != null && isAuthRejection(status) ->
                                    SocketRejected(status, token)

                                else -> t
                            },
                        )
                    }
                },
            )
        val keepAlive =
            launch {
                while (isActive) {
                    delay(KeepAliveInterval)
                    socket.send(KEEP_ALIVE)
                }
            }
        awaitClose {
            keepAlive.cancel()
            socket.close(NORMAL_CLOSURE, null)
        }
    }

    private fun socketRequest(token: String): Request? {
        val baseUrl = api.baseUrl ?: return null
        return remoteControlSocketRequest(
            baseUrl,
            token,
            api.deviceInfo.id,
            api.authorizationHeader(),
        )
    }

    /** Returns once [rejected] is no longer the token in use, or after [RejectedRetryAfter]. */
    private suspend fun awaitNewToken(rejected: String) {
        withTimeoutOrNull(RejectedRetryAfter) {
            while (api.accessToken == rejected) delay(TokenCheckInterval)
        }
    }

    override suspend fun reportPresence(): Unit = withContext(dispatchers.io) {
        try {
            api.sessionApi.postFullCapabilities(
                id = null,
                data =
                    ClientCapabilitiesDto(
                        playableMediaTypes = listOf(MediaType.VIDEO, MediaType.AUDIO),
                        supportedCommands = SupportedCommands,
                        supportsMediaControl = true,
                        supportsPersistentIdentifier = true,
                    ),
            )
        } catch (e: ApiClientException) {
            Timber.w(e, "Reporting remote control capabilities failed")
        }
    }

    private class SocketClosed(message: String) : Exception(message)

    /** The server refused the handshake: the token is missing, expired or revoked. */
    private class SocketRejected(val status: Int, val token: String) :
        Exception("WebSocket handshake refused with HTTP $status")
}

/**
 * The remote control socket: `ws(s)://server/socket?ApiKey=…&deviceId=…` plus the same
 * `Authorization: MediaBrowser …, Token="…"` header the REST calls send. Never logged, the token
 * is in it.
 *
 * Jellyfin 12 ignores `api_key`, which made the TV's socket fail with "Token is required". The
 * header is read by every Jellyfin version this app supports (10.x included), so the socket no
 * longer depends on which query parameter the server knows; `ApiKey` is there for a proxy that
 * drops the header on the upgrade request. OkHttp can set headers on a WebSocket, unlike a
 * browser, so no version check is needed.
 */
internal fun remoteControlSocketRequest(
    baseUrl: String,
    token: String,
    deviceId: String,
    authorizationHeader: String,
): Request {
    val socketUrl =
        baseUrl.trimEnd('/').replaceFirst("http", "ws") +
            "/socket?ApiKey=" + URLEncoder.encode(token, "UTF-8") +
            "&deviceId=" + URLEncoder.encode(deviceId, "UTF-8")
    return Request.Builder()
        .url(socketUrl)
        .header("Authorization", authorizationHeader)
        .build()
}

/** A refused handshake that the same token won't get past on a retry. */
internal fun isAuthRejection(status: Int): Boolean = status == 401 || status == 403

/** Every GeneralCommand the app acts on; others offer only these to control the TV. */
private val SupportedCommands =
    listOf(
        GeneralCommandType.SET_AUDIO_STREAM_INDEX,
        GeneralCommandType.SET_SUBTITLE_STREAM_INDEX,
        GeneralCommandType.SET_VOLUME,
        GeneralCommandType.VOLUME_UP,
        GeneralCommandType.VOLUME_DOWN,
        GeneralCommandType.MUTE,
        GeneralCommandType.UNMUTE,
        GeneralCommandType.TOGGLE_MUTE,
        GeneralCommandType.DISPLAY_MESSAGE,
    )

private const val KEEP_ALIVE = """{"MessageType":"KeepAlive"}"""
private const val NORMAL_CLOSURE = 1000

// Jellyfin closes a socket that stays quiet for 60 s.
private val KeepAliveInterval = 30.seconds
private val StopAfter = 5.seconds
private val ReconnectDelays = listOf(1.seconds, 2.seconds, 5.seconds, 10.seconds, 30.seconds)
private val RejectedRetryAfter = 30.minutes
private val TokenCheckInterval = 5.seconds
