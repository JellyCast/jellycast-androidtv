package nl.jellycast.tv

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import nl.jellycast.core.model.AuthState
import nl.jellycast.core.testing.FakeAdRepository
import nl.jellycast.core.testing.FakeServerStatusRepository
import nl.jellycast.core.testing.FakeSessionRepository
import nl.jellycast.core.testing.FakeUsageRepository
import nl.jellycast.core.testing.MainDispatcherRule
import nl.jellycast.core.testing.TestServer
import nl.jellycast.tv.navigation.Home
import nl.jellycast.tv.navigation.Login
import nl.jellycast.tv.navigation.ServerSetup
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun `without a server the app starts on the server screen`() {
        val viewModel =
            MainViewModel(
                FakeSessionRepository(AuthState.NoServer),
                FakeServerStatusRepository(),
                FakeUsageRepository(),
                FakeAdRepository(),
            )
        assertEquals(MainUiState.Ready(ServerSetup), viewModel.uiState.value)
    }

    @Test
    fun `logged out the app starts on login`() {
        val viewModel =
            MainViewModel(
                FakeSessionRepository(AuthState.LoggedOut(TestServer)),
                FakeServerStatusRepository(reachable = false),
                FakeUsageRepository(),
                FakeAdRepository(),
            )
        assertEquals(MainUiState.Ready(Login), viewModel.uiState.value)
    }

    @Test
    fun `logged in the app starts on Home and then validates the token`() {
        val repository = FakeSessionRepository(AuthState.LoggedIn(TestServer, "claude"))
        val viewModel =
            MainViewModel(
                repository,
                FakeServerStatusRepository(),
                FakeUsageRepository(),
                FakeAdRepository(),
            )

        assertEquals(MainUiState.Ready(Home), viewModel.uiState.value)
        assertEquals(1, repository.validateCalls)
    }

    @Test
    fun `a server that answers once the network is back still starts on Home`() = runTest {
        val status = FakeServerStatusRepository(reachable = false).apply { reachableFromCheck = 3 }
        val viewModel = loggedInViewModel(status)

        assertEquals(MainUiState.Loading, viewModel.uiState.value)
        advanceUntilIdle()

        assertEquals(MainUiState.Ready(Home), viewModel.uiState.value)
    }

    @Test
    fun `a silent server shows in place of the app and is asked again by itself`() = runTest {
        val status = FakeServerStatusRepository(reachable = false)
        val repository = FakeSessionRepository(AuthState.LoggedIn(TestServer, "claude"))
        val viewModel = loggedInViewModel(status, repository)

        advanceTimeBy(9_000)
        assertEquals(MainUiState.ServerUnreachable(TestServer.name), viewModel.uiState.value)
        assertEquals(0, repository.validateCalls)

        status.reachable = true
        advanceUntilIdle()

        assertEquals(MainUiState.Ready(Home), viewModel.uiState.value)
        assertEquals(1, repository.validateCalls)
    }

    @Test
    fun `try again asks the server at once`() = runTest {
        val status = FakeServerStatusRepository(reachable = false)
        val viewModel = loggedInViewModel(status)
        advanceTimeBy(9_000)

        status.reachable = true
        viewModel.onRetryServer()
        runCurrent()

        assertEquals(MainUiState.Ready(Home), viewModel.uiState.value)
    }

    @Test
    fun `try again on a server that stays silent shows it again`() = runTest {
        val status = FakeServerStatusRepository(reachable = false)
        val viewModel = loggedInViewModel(status)
        advanceTimeBy(9_000)

        viewModel.onRetryServer()
        runCurrent()

        assertEquals(MainUiState.ServerUnreachable(TestServer.name), viewModel.uiState.value)
        // runTest runs what is still scheduled at the end, and the asking only ends with an answer.
        status.reachable = true
    }

    @Test
    fun `another server opens the server screen and stops asking`() = runTest {
        val status = FakeServerStatusRepository(reachable = false)
        val viewModel = loggedInViewModel(status)
        advanceTimeBy(9_000)

        viewModel.onChangeServer()
        status.reachable = true
        advanceUntilIdle()

        assertEquals(MainUiState.Ready(ServerSetup), viewModel.uiState.value)
    }

    private fun loggedInViewModel(
        status: FakeServerStatusRepository,
        repository: FakeSessionRepository =
            FakeSessionRepository(AuthState.LoggedIn(TestServer, "claude")),
    ) = MainViewModel(repository, status, FakeUsageRepository(), FakeAdRepository())
}
