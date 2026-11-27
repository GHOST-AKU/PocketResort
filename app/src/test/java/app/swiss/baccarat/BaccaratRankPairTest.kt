package app.swiss.baccarat

import org.junit.Assert.*
import org.junit.Test

class BaccaratRankPairTest {
    private val playerEight = RankPair(PairSide.PLAYER, 8)
    private val bankerQueen = RankPair(PairSide.BANKER, 12)
    private val hand = Hand(
        listOf(Card(8, 0), Card(8, 1)),
        listOf(Card(12, 2), Card(12, 3), Card(8, 0)),
    )

    @Test fun chosenRankMatchesBothOpeningCardsOnTheChosenSide() {
        assertEquals(165_000L, Baccarat.payout(hand, playerEight, 10))
        assertEquals(165_000L, Baccarat.payout(hand, bankerQueen, 10))
        assertEquals(-1_000L, Baccarat.payout(hand, RankPair(PairSide.BANKER, 8), 10))
        assertEquals(-1_000L, Baccarat.payout(hand, RankPair(PairSide.BANKER, 10), 10))
    }

    @Test fun thirdCardDoesNotCompleteAnExactPair() {
        val matchWithThird = Hand(listOf(Card(8, 0), Card(11, 0), Card(8, 1)), hand.banker)
        assertEquals(-1_000L, Baccarat.payout(matchWithThird, playerEight, 10))
    }

    @Test fun regularAndExactPairsCanBothWinOnOneRound() {
        assertEquals(176_000L, Baccarat.settle(hand, mapOf(Bet.PLAYER_PAIR to 10), mapOf(playerEight to 10)))
    }

    @Test fun rankPairStakesReserveBalanceAndSurviveRepeat() {
        val old = Round(1, 1, hand, mapOf(Bet.PLAYER to 10), 0L, mapOf(playerEight to 50))
        val game = GameState(availableBank = 6_500, history = listOf(old)).repeat()!!
        assertEquals(500L, game.available)
        assertEquals(mapOf(playerEight to 50), game.pendingRankPairs)
        assertNull(game.place(bankerQueen, 10))
        assertEquals(6_500L, game.clearWagers().available)
        assertFalse(game.newShoe().pendingRankPairs.isNotEmpty())
    }

    @Test fun legacySnapshotKeepsShoeHistoryAndPendingChipsWhenUpgraded() {
        val legacy = """{"balance":999035,"deck":[0,1,2,3,4,5,6,7,8,9,10,11,12,13,14],
            "pending":[0,10,0,0,0],"shoe":2,"showing":false,"history":[
            {"shoe":1,"number":1,"player":[0,8],"banker":[2,6],"bets":[0,0,10,0,0],"net":-1000}]}"""
        val loaded = BaccaratSnapshot.decode(legacy)
        assertEquals(999_035L, loaded.availableBank)
        assertEquals(15, loaded.shoe.size)
        assertEquals(mapOf(Bet.PLAYER to 10), loaded.pending)
        assertEquals(mapOf(Bet.TIE to 10), loaded.last!!.bets)
        assertTrue(loaded.pendingRankPairs.isEmpty())
        val updated = loaded.place(bankerQueen, 10)!!
        assertEquals(updated, BaccaratSnapshot.decode(BaccaratSnapshot.encode(updated)))
    }
}
