package nl.jellycast.mobile.feature.home

import nl.jellycast.core.model.AdPlacements
import nl.jellycast.core.testing.testCampaign
import nl.jellycast.core.testing.testSeries
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HomeAdTest {
    private val feed =
        HomeFeed(
            featured = emptyList(),
            rows = listOf(
                HomeRow(
                    HomeRowKind.NotStartedSeries,
                    (1..5).map {
                        HomeTile.NotStartedSeries(testSeries("s$it"))
                    },
                ),
            ),
        )

    @Test
    fun `a campaign becomes the feed's ad with its country`() {
        val withAd = feed.withAd(AdPlacements("NL", testCampaign(position = 3), null))

        assertEquals(HomeAd(testCampaign(position = 3), "NL"), withAd.ad)
        assertEquals(feed.rows, withAd.rows)
    }

    @Test
    fun `without a campaign or without rows there is no ad`() {
        assertNull(feed.withAd(AdPlacements("NL", null, null)).ad)
        assertNull(feed.withAd(null).ad)
        assertNull(
            HomeFeed(emptyList(), emptyList()).withAd(AdPlacements("NL", testCampaign(), null)).ad,
        )
    }
}
