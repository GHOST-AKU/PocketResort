package app.swiss.baccarat

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BlackjackTest {
    @Test fun acesSwitchBetweenElevenAndOne() {
        assertEquals(BlackjackScore(17, true), Blackjack.score(cards(1, 1, 5)))
        assertEquals(BlackjackScore(17, false), Blackjack.score(cards(1, 1, 5, 10)))
        assertEquals(BlackjackScore(22, false), Blackjack.score(cards(1, 5, 6, 10)))
    }

    @Test fun dealerStandsOnSoftSeventeen() {
        val dealt = deal(10, 6, 8, 1, 3)
        val result = dealt.play(BlackjackAction.STAND)!!

        assertEquals(listOf(6, 1), result.dealer.map { it.rank })
        assertEquals(BlackjackStatus.WIN, result.hands.single().status)
        assertEquals(1_000L, result.net)
    }

    @Test fun naturalPaysThreeToTwoAndBeatsDealerTwentyOneInThreeCards() {
        val result = deal(1, 6, 13, 5, 10, chips = 5)

        assertEquals(BlackjackStatus.BLACKJACK, result.hands.single().status)
        assertEquals(750L, result.net)
        assertEquals(1_000_750L, result.balance)
        assertEquals(listOf(6, 5), result.dealer.map { it.rank })
    }

    @Test fun dealerTenPeeksBeforePlayerCanSurrender() {
        val result = deal(10, 12, 6, 1)

        assertEquals(BlackjackPhase.RESULT, result.phase)
        assertEquals(BlackjackStatus.LOSE, result.hands.single().status)
        assertNull(result.play(BlackjackAction.SURRENDER))
        assertEquals(-1_000L, result.net)
    }

    @Test fun matchingNaturalsReturnTheOriginalStake() {
        val result = deal(1, 12, 10, 1)

        assertEquals(BlackjackStatus.PUSH, result.hands.single().status)
        assertEquals(1_000_000L, result.balance)
    }

    @Test fun insuranceCostsHalfAndPaysTwoToOneWhenDealerHasBlackjack() {
        val offered = deal(10, 1, 6, 13, chips = 5)
        assertEquals(BlackjackPhase.INSURANCE, offered.phase)
        assertNull(offered.play(BlackjackAction.HIT))

        val result = offered.play(BlackjackAction.INSURE)!!
        assertEquals(BlackjackStatus.LOSE, result.hands.single().status)
        assertEquals(250L, result.insuranceBet)
        assertEquals(750L, result.insuranceReturn)
        assertEquals(0L, result.net)
        assertEquals(1_000_000L, result.balance)
    }

    @Test fun failedInsuranceStillAllowsLateSurrender() {
        val offered = deal(10, 1, 6, 7, chips = 5)
        val turn = offered.play(BlackjackAction.INSURE)!!
        assertEquals(BlackjackPhase.PLAY, turn.phase)

        val result = turn.play(BlackjackAction.SURRENDER)!!
        assertEquals(BlackjackStatus.SURRENDER, result.hands.single().status)
        assertEquals(0L, result.insuranceReturn)
        assertEquals(-500L, result.net)
    }

    @Test fun surrenderIsUnavailableAfterHittingOrSplitting() {
        val turn = deal(8, 10, 8, 7, 2)
        assertTrue(turn.can(BlackjackAction.SURRENDER))
        assertFalse(turn.play(BlackjackAction.HIT)!!.can(BlackjackAction.SURRENDER))
        assertFalse(turn.play(BlackjackAction.SPLIT)!!.can(BlackjackAction.SURRENDER))
    }

    @Test fun splitAcesGetOneCardAndPayEvenMoneyForTwentyOne() {
        val turn = deal(1, 10, 1, 8, 10, 1)
        val result = turn.play(BlackjackAction.SPLIT)!!

        assertEquals(BlackjackPhase.RESULT, result.phase)
        assertEquals(listOf(listOf(1, 10), listOf(1, 1)), result.hands.map { hand -> hand.cards.map { it.rank } })
        assertEquals(listOf(BlackjackStatus.WIN, BlackjackStatus.LOSE), result.hands.map { it.status })
        assertEquals(0L, result.net)
    }

    @Test fun resplitStopsAtFourHandsAndCanDoubleAfterSplit() {
        val turn = deal(8, 10, 8, 7, 8, 8, 8, 3, 2, 3, 4)
        val four = turn.play(BlackjackAction.SPLIT)!!.play(BlackjackAction.SPLIT)!!.play(BlackjackAction.SPLIT)!!
        assertEquals(4, four.hands.size)
        assertNull(four.play(BlackjackAction.SPLIT))
        val second = four.play(BlackjackAction.STAND)!!
        assertEquals(listOf(8, 3), second.hands[1].cards.map { it.rank })
        val doubled = second.play(BlackjackAction.DOUBLE)!!
        assertEquals(2_000L, doubled.hands[1].wager)

        val result = doubled.play(BlackjackAction.STAND)!!.play(BlackjackAction.STAND)!!
        assertEquals(List(4) { BlackjackStatus.LOSE }, result.hands.map { it.status })
        assertEquals(-5_000L, result.net)
        assertEquals(995_000L, result.balance)
    }

    @Test fun bettingAndOptionalWagersRequireAvailableBalance() {
        val betting = BlackjackState(shoe = shoe(8, 1, 8, 6), balance = 1_000L)
        assertNull(betting.place(11))
        assertNull(betting.deal())
        val offered = betting.place(10)!!.deal()!!
        assertNull(offered.play(BlackjackAction.INSURE))
        val turn = offered.play(BlackjackAction.DECLINE_INSURANCE)!!
        assertNull(turn.play(BlackjackAction.DOUBLE))
        assertNull(turn.play(BlackjackAction.SPLIT))
        assertTrue(turn.can(BlackjackAction.STAND))
    }

    @Test fun ordinaryPushReturnsStakeAndNextRoundRetainsTheShoe() {
        val result = deal(10, 10, 8, 8, 9).play(BlackjackAction.STAND)!!
        assertEquals(BlackjackStatus.PUSH, result.hands.single().status)
        assertEquals(1_000_000L, result.balance)

        val next = result.nextRound()!!
        assertEquals(BlackjackPhase.BET, next.phase)
        assertEquals(9, next.shoe.first().rank)
        assertEquals(1_000L, next.lastBet)
        assertEquals(1_000L, next.repeatBet()!!.pending)
        assertTrue(next.hands.isEmpty())
    }

    @Test fun sixDeckShoeContainsSixCopiesOfEveryCard() {
        val shoe = Blackjack.newShoe()

        assertEquals(312, shoe.size)
        assertEquals(52, shoe.toSet().size)
        assertTrue(shoe.groupingBy { it }.eachCount().values.all { it == 6 })
    }

    private fun cards(vararg ranks: Int) = ranks.mapIndexed { index, rank -> Card(rank, index % 4) }

    private fun shoe(vararg ranks: Int) = cards(*ranks) + List(100) { Card(10, 0) }

    private fun deal(vararg ranks: Int, chips: Int = 10) = BlackjackState(shoe = shoe(*ranks)).place(chips)!!.deal()!!
}
