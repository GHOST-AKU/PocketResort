package app.swiss.baccarat

import org.junit.Assert.*
import org.junit.Test

class HotelFloorTest {
    @Test fun eachGameHasOneTableSection() {
        val games = tableSections.values.flatten()
        assertEquals(games.toSet().size, games.size)
        assertEquals(ResortRoom.entries.filter { it.table }.toSet(), games.toSet())
        assertEquals(tableSections.keys, HotelFloor.CASINO.zones.map { it.action }.toSet())
    }

    @Test fun constructionIsNotAStopAndRoomFollowsOwnership() {
        assertEquals(listOf("B1", "1F", "2F", "7F", "8F"), HotelFloor.available(false).map { it.code })
        assertEquals(HotelFloor.SUITE, HotelFloor.available(true).last())
        assertFalse(HotelFloor.ROOM in HotelFloor.available(true))
        for (venue in Venue.entries) {
            assertEquals(venue.target != null, HotelFloor.forVenue(venue) != null)
        }
    }

    @Test fun zonesFitTheFloorAndNeverOverlap() {
        for (level in HotelFloor.entries) {
            val zones = level.stops
            assertEquals(1, zones.count { it.action == HotelAction.LIFT })
            for ((i, a) in zones.withIndex()) {
                assertTrue(a.x - a.width / 2 >= 0 && a.x + a.width / 2 <= 384)
                assertTrue(a.y - a.above >= 0 && a.y + a.below <= 352)
                for (b in zones.drop(i + 1)) {
                    assertTrue("${a.title} and ${b.title}",
                        kotlin.math.abs(a.x - b.x) >= (a.width + b.width) / 2 ||
                            a.y - a.above >= b.y + b.below || b.y - b.above >= a.y + a.below)
                }
            }
        }
    }
}
