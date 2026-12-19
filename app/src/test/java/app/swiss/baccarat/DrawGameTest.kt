package app.swiss.baccarat

import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.util.Random
import org.junit.Assert.*
import org.junit.Test

class DrawGameTest {
    @Test fun drawAndQuickPickRespectBothPools() {
        val rng = Random(325)
        for (game in DrawGame.entries) repeat(100) {
            val selection = game.random(false, rng::nextInt)
            val result = game.random(true, rng::nextInt)
            assertTrue(selection.valid(false))
            assertTrue(result.valid(true))
            if (game == DrawGame.SIX) {
                assertTrue(selection.extra.isEmpty())
                assertFalse(result.extra.single() in result.main)
            }
            val jackpot = if (game == DrawGame.SIX) result.copy(extra = emptyList()) else result
            assertEquals(game.prizes.values.max() * CENTS_PER_CHIP, jackpot.payout(result))
        }
        assertFalse(DrawPick(DrawGame.POWER, listOf(1,2,3,4,4), listOf(5)).valid(false))
        assertFalse(DrawPick(DrawGame.SIX, (1..6).toList(), listOf(6)).valid(true))
        assertFalse(DrawPick(DrawGame.LOTTO, (1..5).toList(), listOf(1,13)).valid(false))
        assertFalse(DrawPick(DrawGame.DOUBLE, (1..6).toList(), listOf(17)).valid(false))
    }

    @Test fun partialPrizeAndSpecialBall() {
        val six = DrawPick(DrawGame.SIX, (1..6).toList(), listOf(9))
        val second = DrawPick(DrawGame.SIX, listOf(1,2,3,4,5,9))
        assertEquals("5+1", second.hits(six))
        assertEquals(1_000_000 * CENTS_PER_CHIP, second.payout(six))
        val power = DrawPick(DrawGame.POWER, (1..5).toList(), listOf(1))
        assertEquals(120 * CENTS_PER_CHIP, power.copy(main = (6..10).toList()).payout(power))
        assertEquals(0L, power.copy(main = (6..10).toList(), extra = listOf(2)).payout(power))
        val lotto = DrawPick(DrawGame.LOTTO, (1..5).toList(), listOf(1,2))
        assertEquals("5+1", lotto.hits(lotto.copy(extra = listOf(2,3))))
    }

    @Test fun separateCutoffsAndNoReopeningAfterRollback() {
        val now = 1_800_000_000_000L
        for (game in DrawGame.entries) {
            val slot = LotteryRules.window(now, 0, game).period
            assertEquals("${game.hour}:00", LotteryRules.time(slot.drawAt))
            val sealed = LotteryRules.window(slot.cutoffAt, 0, game)
            assertEquals(LotteryPhase.CLOSED, sealed.phase)
            assertEquals(LotteryPhase.CLOCK_CHANGED, LotteryRules.window(slot.cutoffAt - 1, sealed.sealedThrough, game).phase)
            assertEquals(slot.drawAt + 86_400_000L, LotteryRules.window(slot.drawAt, sealed.sealedThrough, game).period.drawAt)
        }
    }

    @Test fun everyGamePaysOnceAndPersistsAlongsideScratchAndCat() {
        val now = 1_800_000_000_000L
        val tickets = DrawGame.entries.flatMap { game ->
            val period = LotteryRules.window(now, 0, game).period
            val pick = game.random(false) { 0 }
            List(2) { LotteryTicket("${game.name}-$it", pick, now, period.drawAt) }
        }
        val last = tickets.maxOf { it.drawAt }
        val awarded = LotteryLedger(tickets = tickets).advance(last) { 0 }
        assertEquals(5, awarded.ledger.results.size)
        assertEquals(DrawGame.entries.sumOf { it.prizes.values.max().toLong() } * 2 * CENTS_PER_CHIP, awarded.paid)
        val scratch = ScratchRules.newTicket("9", now, ScratchKind.STARS) { it - 1 }
            .withStroke(listOf(ScratchCoating.FULL) + List(8) { 0L })
        val buffer = ByteArrayOutputStream()
        DataOutputStream(buffer).use {
            it.writeLotteryLedger(awarded.ledger)
            it.writeScratchTickets(listOf(scratch))
            it.writeCatLedger(CatLedger(CatFind(1, now, 2, Corner.SOFA), 200))
        }
        DataInputStream(buffer.toByteArray().inputStream()).use {
            val saved = it.readLotteryLedger()
            assertEquals(awarded.ledger, saved)
            assertEquals(0L, saved.advance(last + 12345) { error("already drawn") }.paid)
            assertEquals(listOf(scratch), it.readScratchTickets())
            assertEquals(CatLedger(CatFind(1, now, 2, Corner.SOFA), 200), it.readCatLedger())
            assertEquals(0, it.available())
        }
    }

    @Test fun previousThreeDigitTicketsKeepLeadingZerosAndPaidState() {
        val buffer = ByteArrayOutputStream()
        DataOutputStream(buffer).use {
            it.writeInt(1)
            it.writeLong(0)
            it.writeInt(2)
            for (day in listOf(100L, 200L)) {
                it.writeUTF("old-$day")
                it.writeInt(7)
                it.writeLong(day - 1)
                it.writeLong(day)
            }
            it.writeInt(1)
            it.writeLong(100)
            it.writeInt(7)
        }
        val old = DataInputStream(buffer.toByteArray().inputStream()).readLotteryLedger()
        assertEquals("007", old.tickets.first().pick.display())
        assertEquals(200L, old.nextPendingDraw)
        assertEquals(9_000 * CENTS_PER_CHIP, old.advance(200) { 7 }.paid)
    }
}
