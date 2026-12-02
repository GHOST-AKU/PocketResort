package app.swiss.baccarat

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import org.junit.Assert.*
import org.junit.Test

class TimedServicesTest {
    @Test fun lotteryUsesShanghaiCutoffAndDoesNotReopenASealedDay() {
        val at = shanghai(1, 20, 0)
        val cutoff = at - 60_000L
        assertEquals(LotteryPhase.SELLING, LotteryRules.window(cutoff - 1, 0).phase)
        val closed = LotteryRules.window(cutoff, 0)
        assertEquals(LotteryPhase.CLOSED, closed.phase)
        assertEquals(at, closed.sealedThrough)
        assertEquals(LotteryPhase.CLOCK_CHANGED, LotteryRules.window(cutoff - 1, closed.sealedThrough).phase)
        val next = LotteryRules.window(at, closed.sealedThrough)
        assertEquals(LotteryPhase.SELLING, next.phase)
        assertEquals("2026-12-02", LotteryRules.date(next.period.drawAt))
        assertEquals("000", LotteryRules.format(0))
    }

    @Test fun lotteryDrawsOncePerBoughtDayAndKeepsTheResultsAcrossSave() {
        val first = shanghai(1, 20, 0)
        val last = shanghai(4, 20, 0)
        val future = shanghai(5, 20, 0)
        val ledger = LotteryLedger(tickets = listOf(
            LotteryTicket("first-a", 0, first - 64_000, first),
            LotteryTicket("first-b", 0, first - 64_000, first),
            LotteryTicket("first-c", 10, first - 64_000, first),
            LotteryTicket("last", 107, last - 64_000, last),
            LotteryTicket("future", 1, future - 64_000, future),
        ))
        var calls = 0
        val at = ledger.advance(last) {
            ++calls
            if (calls == 1) 0 else 701
        }
        assertEquals(2, calls)
        assertEquals(2 * LotteryRules.PAYOUT, at.paid)
        assertEquals(mapOf(first to 0, last to 701), at.ledger.results)
        assertEquals(future, at.ledger.nextPendingDraw)
        val buffer = ByteArrayOutputStream()
        DataOutputStream(buffer).use { it.writeLotteryLedger(at.ledger) }
        val saved = DataInputStream(ByteArrayInputStream(buffer.toByteArray())).use { it.readLotteryLedger() }
        assertEquals(at.ledger, saved)
        assertEquals(0L, saved.advance(last) { error("Each drawn day is already persisted") }.paid)
        assertEquals(LotteryLedger(), DataInputStream(ByteArrayInputStream(byteArrayOf())).readLotteryLedger())
    }

    @Test fun aLiveWatchedDrawCanShowResultsWithNoTickets() {
        val day = shanghai(1, 20, 0)
        val noTickets = LotteryLedger()
        assertTrue(noTickets.advance(day) { error("Missed draws without tickets are skipped") }.ledger.results.isEmpty())
        assertTrue(noTickets.advance(day - 1, watchedDraw = day) { error("Not due") }.ledger.results.isEmpty())
        val drawn = noTickets.advance(day, watchedDraw = day) { 123 }
        assertEquals(0L, drawn.paid)
        assertEquals(mapOf(day to 123), drawn.ledger.results)
        assertEquals(drawn.ledger, drawn.ledger.advance(day, watchedDraw = day) { error("Already drawn") }.ledger)
    }

    @Test fun scratchTicketsKeepTheirFacesAndPartialProgressInTheWalletTail() {
        val ticket = ScratchRules.newTicket("ticket", 123) { 1 }
        val partial = ticket.copy(revealed = 0b101)
        assertEquals(ScratchSymbol.CROWN, partial.target)
        assertEquals(2, partial.matches)
        assertEquals(0L, partial.payout)
        val settled = ticket.copy(id = "settled", revealed = ScratchRules.ALL)
        assertEquals(9, settled.matches)
        assertEquals(200_000L, settled.payout)
        val ledger = LotteryLedger(sealedThrough = 456)
        val bytes = ByteArrayOutputStream()
        DataOutputStream(bytes).use {
            it.writeLotteryLedger(ledger)
            it.writeScratchTickets(listOf(partial, settled))
        }
        DataInputStream(bytes.toByteArray().inputStream()).use {
            assertEquals(ledger, it.readLotteryLedger())
            assertEquals(listOf(partial, settled), it.readScratchTickets())
        }
        assertTrue(DataInputStream(byteArrayOf().inputStream()).readScratchTickets().isEmpty())
    }

    @Test fun loungeRestUsesMonotonicTimeOnTheSameBootAndExpiresAfterEightHours() {
        val start = RestClock(10_000_000L, 88_000L, 3)
        val period = DrinkRest.from(start)
        assertEquals(DrinkRest.DURATION, period.remaining(start))
        val nearEnd = start.copy(wall = start.wall - 60_000L, elapsed = start.elapsed + DrinkRest.DURATION - 1_000)
        assertEquals(1_000L, period.remaining(nearEnd))
        assertEquals(0L, period.remaining(nearEnd.copy(elapsed = nearEnd.elapsed + 1_000)))
        val reboot = RestClock(start.wall + 3_600_000L, 1_000L, 4)
        assertEquals(DrinkRest.DURATION - 3_600_000L, period.remaining(reboot))
        assertEquals("07:59:59", countdown(DrinkRest.DURATION - 1_000L))
    }

    private fun shanghai(day: Int, hours: Int, minutes: Int) =
        Calendar.getInstance(TimeZone.getTimeZone("Asia/Shanghai"), Locale.ROOT).apply {
            clear()
            set(2026, Calendar.DECEMBER, day, hours, minutes, 0)
        }.timeInMillis
}
