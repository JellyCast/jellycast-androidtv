package nl.jellycast.core.data

import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import nl.jellycast.core.data.repository.ServerStatusRepository

/**
 * Whether the server answers within [grace]. Right after standby the network is still coming
 * back and a check fails at once, so a failed check is repeated every [pause] until the grace
 * is over.
 */
suspend fun ServerStatusRepository.isReachableWithin(
    grace: Duration,
    pause: Duration = 1.seconds,
): Boolean = withTimeoutOrNull(grace) {
    while (!isReachable()) delay(pause)
    true
} ?: false
