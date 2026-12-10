package nl.jellycast.core.testing

import nl.jellycast.core.data.repository.ExpectedEpisodesRepository
import nl.jellycast.core.model.Episode
import nl.jellycast.core.model.ExpectedEpisode
import nl.jellycast.core.model.Series

class FakeExpectedEpisodesRepository(var expected: List<ExpectedEpisode> = emptyList()) :
    ExpectedEpisodesRepository {
    var asked: Series? = null
        private set

    override suspend fun expected(
        series: Series,
        localEpisodes: List<Episode>,
    ): List<ExpectedEpisode> {
        asked = series
        return expected
    }
}
