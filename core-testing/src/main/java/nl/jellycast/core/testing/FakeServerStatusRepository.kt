package nl.jellycast.core.testing

import nl.jellycast.core.data.repository.ServerStatusRepository

class FakeServerStatusRepository(var reachable: Boolean = true) : ServerStatusRepository {
    var checks = 0

    /** The check from which on the server answers, counted from 1; `null` leaves [reachable]. */
    var reachableFromCheck: Int? = null

    override suspend fun isReachable(): Boolean {
        checks++
        reachableFromCheck?.let { if (checks >= it) reachable = true }
        return reachable
    }
}
