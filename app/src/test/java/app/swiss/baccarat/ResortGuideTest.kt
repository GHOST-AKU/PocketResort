package app.swiss.baccarat

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ResortGuideTest {
    @Test fun constructionSitesHaveNoActivity() {
        assertEquals(setOf("购物中心", "综艺馆", "赛马会", "美食中心"),
            Venue.entries.filter { it.target == null }.map { it.title }.toSet())
    }

    @Test fun distinctAnchorsAndLabelsInsideAtlas() {
        val anchors = Venue.entries.map { it.berth }
        assertEquals(anchors.size, anchors.map { it.x to it.y }.distinct().size)
        for (b in anchors) {
            assertTrue(b.x in 0f..1f && b.y in 0f..1f)
            assertTrue(b.x + b.dx in 0f..1f && b.y + b.dy in 0f..1f)
        }
    }
}
