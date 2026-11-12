package nl.jellycast.tv

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation3.runtime.NavKey
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import nl.jellycast.core.data.isReachableWithin
import nl.jellycast.core.data.repository.AdRepository
import nl.jellycast.core.data.repository.ServerStatusRepository
import nl.jellycast.core.data.repository.SessionRepository
import nl.jellycast.core.data.repository.UsageRepository
import nl.jellycast.core.model.AuthState
import nl.jellycast.core.model.UsageChoice
import nl.jellycast.tv.navigation.Home
import nl.jellycast.tv.navigation.Login
import nl.jellycast.tv.navigation.ServerSetup

sealed interface MainUiState {
    data object Loading : MainUiState

    data class Ready(val startDestination: NavKey) : MainUiState

    /** The signed-in server doesn't answer; asked again by itself, or at once on "Try again". */
    data class ServerUnreachable(val serverName: String, val isChecking: Boolean = false) :
        MainUiState
}

class MainViewModel(
    private val sessionRepository: SessionRepository,
    private val serverStatus: ServerStatusRepository,
    private val usage: UsageRepository,
    private val ads: AdRepository,
) : ViewModel() {
    private val _uiState = MutableStateFlow<MainUiState>(MainUiState.Loading)
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    val authState: StateFlow<AuthState?> =
        sessionRepository.authState.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            null,
        )

    /** `null` until known; `true` while the usage question is unanswered. */
    val needsUsageChoice: StateFlow<Boolean?> =
        usage.choice
            .map { it == null }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun onUsageChoice(choice: UsageChoice) {
        viewModelScope.launch { usage.choose(choice) }
    }

    /** At launch and every time the app comes back to the foreground. */
    fun onAppVisible() {
        viewModelScope.launch { usage.appOpened() }
        viewModelScope.launch { ads.refresh() }
    }

    private var connecting: Job? = null

    init {
        connect(waitsForNetwork = true)
    }

    fun onRetryServer() {
        val state = _uiState.value as? MainUiState.ServerUnreachable ?: return
        _uiState.value = state.copy(isChecking = true)
        connect(waitsForNetwork = false)
    }

    /** The server screen keeps the sign-in until another server is saved. */
    fun onChangeServer() {
        connecting?.cancel()
        _uiState.value = MainUiState.Ready(ServerSetup)
    }

    // Without its server the app has nothing to show: every section would load for a long time
    // and then fail on its own.
    private fun connect(waitsForNetwork: Boolean) {
        connecting?.cancel()
        connecting = viewModelScope.launch {
            val restored = sessionRepository.restore()
            if (restored is AuthState.LoggedIn) {
                var reachable =
                    if (waitsForNetwork) {
                        serverStatus.isReachableWithin(NETWORK_GRACE)
                    } else {
                        serverStatus.isReachable()
                    }
                while (!reachable) {
                    _uiState.value = MainUiState.ServerUnreachable(restored.server.name)
                    delay(SERVER_RETRY_INTERVAL)
                    reachable = serverStatus.isReachable()
                }
            }
            _uiState.value = MainUiState.Ready(restored.startDestination())
            // After the start screen shows; a revoked token then redirects to Login via authState.
            sessionRepository.validateSession()
        }
    }
}

// The Chromecast's Wi-Fi is back within a few seconds after standby.
private val NETWORK_GRACE = 8.seconds
private val SERVER_RETRY_INTERVAL = 5.seconds

fun AuthState.startDestination(): NavKey = when (this) {
    AuthState.NoServer -> ServerSetup
    is AuthState.LoggedOut -> Login
    is AuthState.LoggedIn -> Home
}
