package app.swiss.baccarat

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ResortGuideTest {
    @Test fun constructionSitesHaveNoActivity() {
        assertEquals(setOf("购物中心", "综艺馆", "赛马会", "美食中心"),
            Venue.entries.filter { it.target == null }.map { it.title }.toSet())
    }

    @Test fun everyBuildingHasADistinctHitAreaAndSign() {
        assertEquals(Venue.entries.toSet(), sites.keys)
        for (site in sites.values) {
            val center = site.center
            assertEquals(site, sites.values.single { it.distance(center.x.toFloat(), center.y.toFloat()) <= 1 })
            assertTrue(site.sign.x.toFloat() in 0f..TOWN_WIDTH)
            assertTrue(site.sign.y.toFloat() in 0f..TOWN_HEIGHT)
        }
    }

    @Test fun onlyOpenVenuesHaveAWalkFromTheHotel() {
        for ((venue, site) in sites) {
            assertEquals(venue.target != null, site.walk.isNotEmpty())
            if (venue.target != null) {
                assertEquals(TownPoint(561, 614), site.walk.first())
                assertTrue(site.walk.last().y > site.center.y)
            }
        }
    }
}
