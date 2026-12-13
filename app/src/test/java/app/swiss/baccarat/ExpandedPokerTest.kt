package app.swiss.baccarat

import kotlin.random.Random
import org.junit.Assert.*
import org.junit.Test

class ExpandedPokerTest {
    @Test fun threeCardRankAndExactMainAndSideSettlement() {
        val straight = listOf(Card(1, 0), Card(2, 1), Card(3, 2))
        val flush = listOf(Card(2, 3), Card(5, 3), Card(11, 3))
        assertTrue(PokerHands.three(straight) > PokerHands.three(flush))
        assertFalse(PokerHands.three(flush.reversed().zip(0..2) { card, suit -> card.copy(suit = suit) }).qualifies)
        assertTrue(PokerHands.three(listOf(Card(12, 0), Card(9, 1), Card(3, 3))).qualifies)
        val deck = straight + listOf(Card(11, 0), Card(5, 1), Card(9, 2))
        val staked = ThreePokerState(10_000).place(1000, false)!!.place(100, true)!!
        val playing = staked.deal(deck)!!
        assertEquals(10_000L, playing.balance)
        val settled = playing.play()!!
        assertEquals(1_000L, settled.result!!.anteNet)
        assertEquals(0L, settled.result.playNet)
        assertEquals(1_000L, settled.result.bonus)
        assertEquals(500L, settled.result.pairNet)
        assertEquals(12_500L, settled.balance)
        assertEquals(8_900L, playing.fold()!!.balance)
        val onlySide = ThreePokerState(10_000).place(100, true)!!.deal(deck)!!
        assertFalse(onlySide.inPlay)
        assertEquals(10_500L, onlySide.balance)
        assertNull(ThreePokerState(1_900).place(1_000, false))
    }

    @Test fun fiveCardKickersAndWheelStraightAreComparedCorrectly() {
        val wheel = listOf(Card(1, 0), Card(2, 1), Card(3, 2), Card(4, 3), Card(5, 0))
        val sixHigh = wheel.drop(1) + Card(6, 3)
        assertEquals(FiveCardKind.STRAIGHT, PokerHands.five(wheel).kind)
        assertTrue(PokerHands.five(sixHigh) > PokerHands.five(wheel))
        val pair = listOf(Card(13, 1), Card(13, 2), Card(10, 0), Card(8, 1))
        assertTrue(PokerHands.five(pair + Card(1, 3)) > PokerHands.five(pair + Card(12, 3)))
        assertEquals(PokerHands.five(wheel), PokerHands.best(wheel + Card(8, 1) + Card(9, 1)).score)
    }

    @Test fun threePokerUndoRemovesTheLastPlacementOnlyBeforeDealing() {
        val game = ThreePokerState(10_000).place(1_000, false)!!.place(100, true)!!.place(100, false)!!
        val two = game.undoBet()!!
        assertEquals(1_000L, two.ante)
        assertEquals(100L, two.pairPlus)
        assertEquals(game.balance, two.balance)
        val one = two.undoBet()!!
        assertEquals(0L, one.pairPlus)
        assertEquals(1_000L, one.ante)
        val dealt = one.deal()!!
        assertNull(dealt.undoBet())
        val reused = dealt.fold()!!.reuseBets()!!
        assertNull(reused.undoBet())
        assertEquals(1_000L, reused.ante)
    }

    @Test fun threePokerForecastEnumeratesOnlyUnknownCardsAndMatchesSettlement() {
        val strongest = listOf(Card(1, 0), Card(13, 0), Card(12, 0))
        val counts = ThreePokerRules.dealerCounts(strongest)
        assertEquals(18_424, counts.values.sum())
        assertEquals(0, counts.getValue(ThreePokerComparison.DEALER_WINS))
        assertEquals(3, counts.getValue(ThreePokerComparison.TIE))

        val player = listOf(Card(12, 0), Card(9, 3), Card(4, 2))
        val dealer = listOf(Card(11, 1), Card(8, 2), Card(3, 3))
        val ante = ThreePokerState(10_000).place(1_000, false)!!
        val staked = (1..5).fold(ante) { state, _ -> state.place(100, true)!! }
        val played = staked.deal(player + dealer)!!.play()!!
        val prediction = ThreePokerComparison.NOT_QUALIFIED.settlement(1_000, 500, ThreeCardKind.HIGH_CARD)
        assertEquals(prediction, played.result)
        assertEquals(500L, prediction.net)
        assertEquals(staked.balance + prediction.net, played.balance)
    }

    @Test fun paiGowCanPreviewEveryLegalSplitWithoutChangingTheDeal() {
        val cards = listOf(Card(1, 0), Card(1, 1), Card(13, 0), Card(13, 1), Card(4, 0), Card(7, 1), Card(9, 2))
        val deck = cards + cards.map { it.copy(suit = (it.suit + 2) % 4) }
        val opening = PaiGowState(10_000).deal(deck)!!
        val plans = opening.hand!!.legalChoices
        assertEquals(20, plans.size)
        assertTrue(plans.all { it.legal && (it.high + it.low).toSet() == cards.toSet() })
        assertNull(opening.useSplit(setOf(0, 1)))
        val strongestLow = PaiGow.bestSplit(plans)
        val strongestHigh = PaiGow.bestSplit(plans, favorHigh = true)
        assertEquals(setOf(2, 3), strongestLow.lowIndices)
        assertEquals(FiveCardKind.TWO_PAIR, strongestHigh.highScore.kind)
        val staged = opening.useSplit(strongestHigh.lowIndices)!!
        assertEquals(opening.hand, staged.hand)
        assertEquals(opening.balance, staged.balance)
        assertEquals(strongestHigh.lowIndices, staged.selected)
        assertNull(staged.result)
    }

    @Test fun paiGowRejectsAFoulAndPaysWithCentPrecision() {
        val player = listOf(Card(1, 0), Card(1, 1), Card(13, 0), Card(13, 1), Card(4, 0), Card(7, 1), Card(9, 2))
        val dealer = listOf(Card(11, 0), Card(11, 1), Card(10, 0), Card(10, 1), Card(3, 0), Card(6, 1), Card(8, 2))
        assertFalse(PaiGow.split(player, setOf(0, 1))!!.legal)
        val next = PaiGowState(10_000).deal(player + dealer)!!.suggest()!!.settle()!!
        assertEquals(2, next.result!!.wins)
        assertEquals(950L, next.result.net)
        assertEquals(10_950L, next.balance)
        assertEquals(7, (next.result.player.high + next.result.player.low).toSet().size)
        val sameRanks = player.map { it.copy(suit = (it.suit + 2) % 4) }
        val tie = PaiGowState(10_000).deal(player + sameRanks)!!.suggest()!!.settle()!!
        assertEquals(0, tie.result!!.highOrder)
        assertEquals(0, tie.result.lowOrder)
        assertEquals(9_000L, tie.balance)
    }

    @Test fun holdemGivesTheBigBlindAnOptionAndCapsRaisesPerStreet() {
        val deck = VideoPoker.newDeck()
        var active = HoldemState(10_000).deal(deck)!!
        assertEquals(HoldemSeat.PLAYER, active.hand!!.turn)
        assertEquals(100L, active.hand!!.due)
        active = active.act(HoldemSeat.PLAYER, HoldemMove.CALL)!!
        assertEquals(HoldemStreet.PREFLOP, active.hand!!.street)
        assertEquals(HoldemSeat.BOT, active.hand!!.turn)
        active = active.act(HoldemSeat.BOT, HoldemMove.CHECK)!!
        assertEquals(HoldemStreet.FLOP, active.hand!!.street)
        assertEquals(HoldemSeat.BOT, active.hand!!.turn)

        var raised = HoldemState(10_000).deal(deck)!!
        repeat(3) { raised = raised.act(raised.hand!!.turn, HoldemMove.RAISE)!! }
        assertFalse(HoldemMove.RAISE in raised.hand!!.legal)
        assertNull(raised.act(raised.hand!!.turn, HoldemMove.RAISE))
        val folded = raised.act(raised.hand!!.turn, HoldemMove.FOLD)!!
        assertEquals(1L, folded.rounds)
        assertEquals(600L, folded.hand!!.result!!.net)
    }

    @Test fun holdemShowsTheBoardAfterAShortAllInAndSplitsIdenticalPublicHands() {
        val board = (10..13).map { Card(it, 0) } + Card(1, 0)
        val other = VideoPoker.newDeck().sortedWith(compareBy(Card::suit, Card::rank))
            .filter { it !in board }.iterator()
        val order = List(12) { pos ->
            when (pos) {
                5, 6, 7 -> board[pos - 5]
                9 -> board[3]
                11 -> board[4]
                else -> other.next()
            }
        }
        val state = HoldemState(250).deal(order)!!
        assertEquals(200L, state.hand!!.stack)
        assertTrue(HoldemMove.ALL_IN in state.hand!!.legal)
        val done = state.act(HoldemSeat.PLAYER, HoldemMove.ALL_IN)!!
        assertEquals(board, done.hand!!.board)
        assertEquals(0L, done.hand!!.result!!.net)
        assertEquals(250L, done.balance)
        assertNull(done.act(HoldemSeat.BOT, HoldemMove.CHECK))
    }

    @Test fun opponentUsesOnlyItsDecisionAndEveryHandTerminates() {
        val deck = VideoPoker.newDeck().sortedWith(compareBy(Card::suit, Card::rank))
        for (seed in 1..60) {
            val rng = Random(seed)
            var state = HoldemState(seed * 100L + 200).deal(deck.shuffled(rng))!!
            var steps = 0
            while (state.inPlay && steps++ < 32) {
                val hand = checkNotNull(state.hand)
                val action = if (hand.turn == HoldemSeat.BOT) {
                    val decision = hand.opponentView()
                    assertEquals(HoldemOpponent.choose(decision) { 20 }, HoldemOpponent.choose(decision) { 20 })
                    HoldemOpponent.choose(decision, rng::nextInt)
                } else hand.legal.random(rng)
                state = checkNotNull(state.act(hand.turn, action))
            }
            assertFalse(state.inPlay)
            assertTrue(state.balance >= 0)
            assertEquals(1L, state.rounds)
        }
    }
}
