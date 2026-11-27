package app.swiss.baccarat

import org.junit.Assert.*
import org.junit.Test

class BaccaratTest {
    private fun cards(vararg ranks: Int) = ranks.mapIndexed { index, rank -> Card(rank, index % 4) }

    @Test fun naturalStopsBothHands() {
        val hand = Baccarat.draw(cards(4, 2, 5, 3, 8, 9))
        assertEquals(Outcome.PLAYER, hand.winner)
        assertEquals(2, hand.player.size)
        assertEquals(2, hand.banker.size)
    }

    @Test fun bankerThreeStandsAgainstPlayerEight() {
        val hand = Baccarat.draw(cards(2, 1, 2, 2, 8, 9))
        assertEquals(3, hand.player.size)
        assertEquals(2, hand.banker.size)
        assertEquals(Outcome.BANKER, hand.winner)
    }

    @Test fun bankerSixDrawsOnlyAgainstPlayerSixOrSeven() {
        for (value in 0..9) {
            val hand = Baccarat.draw(cards(2, 3, 2, 3, if (value == 0) 10 else value, 9))
            assertEquals("player third card value $value", if (value in 6..7) 3 else 2, hand.banker.size)
        }
    }

    @Test fun bankerDrawsOnFiveWhenPlayerStands() {
        val hand = Baccarat.draw(cards(3, 2, 4, 3, 4, 8))
        assertEquals(2, hand.player.size)
        assertEquals(3, hand.banker.size)
        assertEquals(Outcome.BANKER, hand.winner)
    }

    @Test fun bankerCommissionAndBothPairsSettleInHundredths() {
        val hand = Baccarat.draw(cards(3, 4, 3, 4))
        val wagers = mapOf(Bet.PLAYER to 50, Bet.BANKER to 10, Bet.PLAYER_PAIR to 10, Bet.BANKER_PAIR to 10)
        assertEquals(17_950L, Baccarat.settle(hand, wagers))
    }

    @Test fun tiePushesMainBetsAndPaysTie() {
        val hand = Baccarat.draw(cards(3, 3, 4, 4))
        val wagers = mapOf(Bet.PLAYER to 50, Bet.BANKER to 10, Bet.TIE to 10, Bet.PLAYER_PAIR to 10)
        assertEquals(7_000L, Baccarat.settle(hand, wagers))
    }

    @Test fun repeatChecksAvailableBalanceAndDoesNotDuplicateStakes() {
        val hand = Baccarat.draw(cards(3, 4, 3, 4))
        val round = Round(1, 1, hand, mapOf(Bet.BANKER to 50), 4750)
        val small = GameState(availableBank = 1000, history = listOf(round), pending = mapOf(Bet.PLAYER to 10))
        assertNull(small.repeat())
        val rich = GameState(availableBank = 6000, history = listOf(round), pending = mapOf(Bet.PLAYER to 10))
        assertEquals(mapOf(Bet.BANKER to 50), rich.repeat()?.pending)
        assertEquals(1000L, rich.repeat()?.available)
    }

    @Test fun settlingLastHandKeepsResultAndStartsNewShoeOnlyWhenRequested() {
        val shoe = cards(3, 4, 3, 4) + List(14) { Card(4, it % 4) }
        val initial = GameState(shoe = shoe, pending = mapOf(Bet.BANKER to 10))
        val settled = initial.deal()!!
        assertEquals(14, settled.shoe.size)
        assertNull(settled.deal())
        assertEquals(1_000_950L, settled.available)
        val next = settled.newShoe()
        assertEquals(2, next.shoeNumber)
        assertEquals(1, next.history.size)
        assertTrue(next.shoeHistory.isEmpty())
        assertFalse(next.showingResult)
    }

    @Test fun bigRoadAttachesTiesAndTurnsWhenRowsFill() {
        val outcomes = listOf(Outcome.TIE) + List(7) { Outcome.BANKER } + listOf(Outcome.TIE, Outcome.PLAYER)
        val marks = Roads.big(outcomes.mapIndexed { index, outcome -> round(index, outcome) })
        assertEquals(8, marks.size)
        assertEquals(1, marks.first().ties)
        assertEquals(5, marks[6].row)
        assertEquals(1, marks[6].column)
        assertEquals(1, marks[6].ties)
        assertEquals(0, marks.last().row)
        assertEquals(1, marks.last().column)
    }

    @Test fun bigEyeReadsPreviousStreaksAtTheCorrectOffset() {
        val outcomes = listOf(Outcome.BANKER, Outcome.BANKER, Outcome.PLAYER, Outcome.PLAYER,
            Outcome.BANKER, Outcome.BANKER, Outcome.BANKER, Outcome.BANKER)
        val marks = Roads.derived(outcomes.mapIndexed { index, outcome -> round(index, outcome) }, 1)
        assertEquals(listOf(Outcome.BANKER, Outcome.BANKER, Outcome.BANKER, Outcome.PLAYER, Outcome.BANKER),
            marks.map { it.color })
    }

    private fun round(index: Int, winner: Outcome): Round {
        val hand = when (winner) {
            Outcome.PLAYER -> Baccarat.draw(cards(3, 2, 6, 4))
            Outcome.BANKER -> Baccarat.draw(cards(3, 4, 3, 4))
            Outcome.TIE -> Baccarat.draw(cards(3, 3, 4, 4))
        }
        return Round(1, index + 1, hand, emptyMap(), 0)
    }
}
