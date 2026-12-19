package app.swiss.baccarat

import org.junit.Assert.*
import org.junit.Test

class LobbyServicesTest {
    @Test fun deskPointsToTheNextUnsettledGameAcrossTheNewDrawTypes() {
        val power = DrawGame.POWER.random(false) { 0 }
        val double = DrawGame.DOUBLE.random(false) { 0 }
        val closed = LotteryTicket("old", DrawPick.digits(7), 0, 1)
        val ledger = LotteryLedger(tickets = listOf(
            LotteryTicket("late", power, 0, 14 * 3600000L),
            closed,
            LotteryTicket("next", double, 0, 13 * 3600000L)
        ), results = mapOf(closed.slot to closed.pick))
        val row = deskNotice(ChipSnapshot(0, lottery = ledger), ResortRoom.BACCARAT)
        assertEquals(DeskLink.TICKETS, row.destination)
        assertTrue(row.text.contains("双色球"))
        assertTrue(row.text.contains("21:00"))
    }

    @Test fun deskOnlyReturnsToAnActualTable() {
        assertEquals(DeskLink.ROOM, deskNotice(ChipSnapshot(0), null).destination)
        assertEquals(DeskLink.ROOM, deskNotice(ChipSnapshot(0), ResortRoom.LOTTERY).destination)
        assertEquals(DeskLink.CASINO, deskNotice(ChipSnapshot(0), ResortRoom.BLACKJACK).destination)
    }

    @Test fun roomKeyChangesWhenSuiteIsRedeemed() {
        assertEquals("0808", GuestRoom(ChipSnapshot(0)).number)
        assertEquals("2801", GuestRoom(ChipSnapshot(0, mapOf(Reward.SUITE.id to 1L))).number)
    }
}
