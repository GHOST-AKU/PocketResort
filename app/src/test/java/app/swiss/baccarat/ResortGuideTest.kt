package app.swiss.baccarat

import org.junit.Assert.assertEquals
import org.junit.Test

class ResortGuideTest {
    @Test fun constructionSitesHaveNoActivity() {
        assertEquals(setOf("购物中心", "综艺馆", "赛马会", "美食中心"),
            Venue.entries.filter { it.target == null }.map { it.title }.toSet())
    }

    @Test fun mapRowsMatchIslandArtwork() {
        assertEquals(listOf(
            listOf(Venue.CASINO, Venue.BAR),
            listOf(Venue.TICKET, Venue.CLUB),
            listOf(Venue.MALL, Venue.SHOW),
            listOf(Venue.RACE, Venue.FOOD)
        ), Venue.entries.chunked(2))
    }
}
