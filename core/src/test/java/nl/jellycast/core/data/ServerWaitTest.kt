package nl.jellycast.core.data

import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import nl.jellycast.core.testing.FakeServerStatusRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ServerWaitTest {
    @Test
    fun `a server that answers is reachable at once`() = runTest {
        val status = FakeServerStatusRepository()

        assertTrue(status.isReachableWithin(8.seconds))
        assertEquals(1, status.checks)
        assertEquals(0, currentTime)
    }

    @Test
    fun `a network that comes back within the grace still reaches the server`() = runTest {
        val status = FakeServerStatusRepository(reachable = false).apply { reachableFromCheck = 4 }

        assertTrue(status.isReachableWithin(8.seconds))
        assertEquals(3_000, currentTime)
    }

    @Test
    fun `a server that stays silent is unreachable once the grace is over`() = runTest {
        val status = FakeServerStatusRepository(reachable = false)

        assertFalse(status.isReachableWithin(8.seconds))
        assertEquals(8_000, currentTime)
    }
}
