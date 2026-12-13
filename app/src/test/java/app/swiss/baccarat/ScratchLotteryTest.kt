package app.swiss.baccarat

import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import kotlin.random.Random
import org.junit.Assert.*
import org.junit.Test

class ScratchLotteryTest {
    @Test fun allThreeTicketTypesHavePublishedOddsAndPrintOnlyTheirDrawnTier() {
        for (kind in ScratchKind.entries.filter { it != ScratchKind.LEGACY }) {
            val expected = ScratchRules.tiers(kind).associate { it.chips to it.weight }
            assertEquals(100, expected.values.sum())
            assertEquals(900, expected.entries.sumOf { (prize, weight) -> prize * weight })
            val route = ScratchRoute.LIGHTHOUSE.takeIf { kind == ScratchKind.TREASURE }
            for (seed in 0..24) {
                val random = Random(seed)
                val prizes = (0..99).map { roll ->
                    var first = true
                    val ticket = ScratchRules.newTicket("ticket", 123, kind, route) { bound ->
                        if (first) {
                            first = false
                            assertEquals(100, bound)
                            roll
                        } else random.nextInt(bound)
                    }
                    assertEquals(0L, ticket.payout)
                    assertEquals(0, ticket.revealedCount)
                    assertEquals(route, ticket.route)
                    val printed = ScratchRules.payoutFor(kind, ticket.faces) ?: error("Invalid ticket")
                    assertEquals(printed * CENTS_PER_CHIP, ticket.award)
                    printed
                }.groupingBy { it }.eachCount()
                assertEquals(expected, prizes)
            }
        }
    }

    @Test fun ticketValidationRejectsDoubleTriplesDuplicateDoorsAndInvalidTreasureTotals() {
        val sun = ScratchSymbol.SUN.ordinal
        val diamond = ScratchSymbol.DIAMOND.ordinal
        assertNull(ScratchRules.payoutFor(ScratchKind.TRIPLE, listOf(sun, sun, sun, diamond, diamond, diamond)))
        assertNull(ScratchRules.payoutFor(ScratchKind.ROOM, listOf(601, 601, 601, 201, 202, 203)))
        assertNull(ScratchRules.payoutFor(ScratchKind.TREASURE, listOf(1, 1, 1, 0)))
    }

    @Test fun scratchCoverageAccumulatesAndFinishingNeverChangesThePrintedResult() {
        val ticket = ScratchRules.newTicket("treasure", 123, ScratchKind.TREASURE, ScratchRoute.PALMS) { it - 1 }
        val first = listOf((1L shl 38) - 1, 0L, 0L, 0L)
        val part = ticket.withStroke(first)
        assertTrue(part.started)
        assertEquals(0, part.revealedCount)
        assertEquals(part, part.withStroke(first))
        val oneOpen = part.withStroke(listOf(1L shl 38, 1L, 0L, 0L))
        assertEquals(1, oneOpen.revealedCount)
        assertEquals(0L, oneOpen.payout)
        val finished = oneOpen.withStroke(List(4) { ScratchCoating.FULL })
        assertTrue(finished.complete)
        assertFalse(finished.settled)
        assertEquals(0L, finished.payout)
        assertEquals(ticket.faces, finished.faces)
        assertEquals(ticket.award, finished.award)
        assertEquals(ticket.award, finished.copy(settled = true).payout)
    }

    @Test fun storedWalletKeepsPartialCoatingChosenRouteAndUncreditedResult() {
        val ticket = ScratchRules.newTicket("new", 123, ScratchKind.TREASURE, ScratchRoute.PALMS) { it - 1 }
        val partial = ticket.withStroke(listOf(0b101L, 0b100L, ScratchCoating.FULL, 0L))
        val uncredited = partial.copy(id = "waiting").withStroke(List(4) { ScratchCoating.FULL })
        val settled = uncredited.copy(id = "settled", settled = true)
        val expected = listOf(partial, uncredited, settled)
        val ledger = LotteryLedger(sealedThrough = 456)
        val bytes = ByteArrayOutputStream()
        DataOutputStream(bytes).use {
            it.writeLotteryLedger(ledger)
            it.writeScratchTickets(expected)
        }
        DataInputStream(bytes.toByteArray().inputStream()).use {
            assertEquals(ledger, it.readLotteryLedger())
            assertEquals(expected, it.readScratchTickets())
        }
        assertTrue(DataInputStream(byteArrayOf().inputStream()).readScratchTickets().isEmpty())
    }

    @Test fun upgradeRestoresLegacyCoatingAndRemembersThatRevealedPrizesWereAlreadyPaid() {
        val bytes = ByteArrayOutputStream()
        DataOutputStream(bytes).use { output ->
            output.writeInt(1) // Version shipped with the nine-grid.
            output.writeInt(2)
            for ((id, mask) in listOf("partial" to 0b101, "settled" to 0b111111111)) {
                output.writeUTF(id)
                output.writeLong(123)
                output.writeByte(1)
                repeat(9) { output.writeByte(1) }
                output.writeShort(mask)
            }
        }
        val (partial, settled) = DataInputStream(bytes.toByteArray().inputStream()).use { it.readScratchTickets() }
        assertEquals(ScratchKind.LEGACY, partial.kind)
        assertEquals(ScratchSymbol.CROWN.ordinal, partial.target)
        assertEquals(2, partial.revealedCount)
        assertEquals(0L, partial.payout)
        assertTrue(settled.settled)
        assertEquals(200_000L, settled.payout)
        assertEquals(List(9) { ScratchCoating.FULL }, settled.coating)
    }
}
