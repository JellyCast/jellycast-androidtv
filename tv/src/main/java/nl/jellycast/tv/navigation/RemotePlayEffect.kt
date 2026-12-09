package nl.jellycast.tv.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import nl.jellycast.core.data.repository.RemoteControlRepository
import nl.jellycast.core.model.AuthState
import nl.jellycast.core.model.RemoteCommand
import org.koin.compose.koinInject

private val PresenceInterval = 60.seconds

/**
 * While the app is in front, the iOS app can start something from any screen. In the player the
 * player's own listener handles every command, including play. Messages show on any screen.
 */
@Composable
internal fun RemotePlayEffect(
    authState: AuthState?,
    backStack: NavBackStack<NavKey>,
    onMessage: (RemoteCommand.DisplayMessage) -> Unit,
    repository: RemoteControlRepository = koinInject(),
) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val currentOnMessage by rememberUpdatedState(onMessage)
    LaunchedEffect(authState is AuthState.LoggedIn) {
        if (authState !is AuthState.LoggedIn) return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            launch {
                while (isActive) {
                    delay(PresenceInterval)
                    repository.reportPresence()
                }
            }
            repository.getCommandStream().collect { command ->
                if (command is RemoteCommand.DisplayMessage) currentOnMessage(command)
                if (command is RemoteCommand.Play && backStack.lastOrNull() !is Player) {
                    backStack.add(
                        Player(
                            command.itemId,
                            command.startPositionMs,
                            command.streams.audioStreamIndex,
                            command.streams.subtitleStreamIndex,
                        ),
                    )
                }
            }
        }
    }
}
