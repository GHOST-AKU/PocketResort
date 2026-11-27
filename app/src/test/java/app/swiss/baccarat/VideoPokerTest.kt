package app.swiss.baccarat

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VideoPokerTest {
    @Test
    fun ranksAllPayingHandsAndReportsTheirTotalReturn() {
        val examples = listOf(
            Triple("TS JS QS KS AS", VideoPokerRank.ROYAL_FLUSH, 250),
            Triple("5D 6D 7D 8D 9D", VideoPokerRank.STRAIGHT_FLUSH, 50),
            Triple("KD KH KC KS 7D", VideoPokerRank.FOUR_OF_A_KIND, 25),
            Triple("7S 7C 7H KD KH", VideoPokerRank.FULL_HOUSE, 9),
            Triple("AH 4H 7H TH KH", VideoPokerRank.FLUSH, 6),
            Triple("AS 2C 3D 4D 5H", VideoPokerRank.STRAIGHT, 4),
            Triple("8S 8C 8H KD 2H", VideoPokerRank.THREE_OF_A_KIND, 3),
            Triple("4D 4H 8C 8S AD", VideoPokerRank.TWO_PAIR, 2),
            Triple("JD JH 3C 8S AD", VideoPokerRank.JACKS_OR_BETTER, 1),
            Triple("TD TH 3C 8S AD", VideoPokerRank.NO_WIN, 0),
        )
        for ((faces, expectedRank, multiplier) in examples) {
            val rank = VideoPoker.evaluate(cards(faces))
            assertEquals(faces, expectedRank, rank)
            assertEquals(faces, multiplier, rank.multiplier)
        }
    }

    @Test
    fun aceCanBeHighOrLowInAStraightButItCannotWrap() {
        assertEquals(VideoPokerRank.STRAIGHT, VideoPoker.evaluate(cards("TS JH QS KC AS")))
        assertEquals(VideoPokerRank.STRAIGHT_FLUSH, VideoPoker.evaluate(cards("AH 2H 3H 4H 5H")))
        assertEquals(VideoPokerRank.NO_WIN, VideoPoker.evaluate(cards("QS KC AS 2H 3S")))
    }

    @Test
    fun selectingAndHoldingAllFivePreservesCardsAndSettlesExactlyOnce() {
        val originals = cards("TS JS QS KS AS")
        val dealt = checkNotNull(VideoPokerState().selectWager(5)?.deal(deckStartingWith(originals)))
        assertEquals(9_995L, dealt.balance)
        val held = originals.indices.fold(dealt) { state, position -> checkNotNull(state.toggleHold(position)) }
        val result = checkNotNull(held.draw())
        assertEquals(originals, result.round?.cards)
        assertEquals(VideoPokerRank.ROYAL_FLUSH, result.round?.rank)
        assertEquals(1_250L, result.round?.returned)
        assertEquals(11_245L, result.balance)
        assertNull(result.draw())
        assertNull(result.toggleHold(0))
    }

    @Test
    fun drawingKeepsOnlyHeldPositionsAndDoesNotReuseDiscardedCards() {
        val originals = cards("AS KD 5C 3H 9C")
        val replacements = cards("2S 4S 6S 8S TH")
        val dealt = checkNotNull(VideoPokerState().deal(deckStartingWith(originals + replacements)))
        val held = checkNotNull(dealt.toggleHold(1)?.toggleHold(3))
        val result = checkNotNull(held.draw())
        assertEquals(cards("2S KD 4S 3H 6S"), result.round?.cards)
        assertEquals(9_990L, result.balance)
        val replacedAll = checkNotNull(dealt.draw())
        assertEquals(replacements, replacedAll.round?.cards)
        assertTrue(replacedAll.round!!.cards.intersect(originals.toSet()).isEmpty())
    }

    @Test
    fun wagerRejectsInvalidAndUnaffordableChoicesAndIsLockedDuringTheDraw() {
        val state = VideoPokerState(balance = 5L)
        assertNull(state.selectWager(3))
        assertNull(state.selectWager(10))
        assertNull(state.deal())
        val active = checkNotNull(state.selectWager(5)?.deal())
        assertEquals(0L, active.balance)
        assertNull(active.selectWager(1))
        assertNull(active.deal())
        assertNotNull(active.draw())
    }

    @Test
    fun savedHandRetainsTheDeckHoldsAndBalanceAndReloadsSettledResult() {
        val active = checkNotNull(VideoPokerState().selectWager(25)?.deal()?.toggleHold(2))
        val reloaded = VideoPokerSnapshot.decode(VideoPokerSnapshot.encode(active))
        assertEquals(active, reloaded)
        assertTrue(reloaded.inPlay)
        val result = checkNotNull(reloaded.draw())
        assertEquals(active.draw(), result)
        val reloadedResult = VideoPokerSnapshot.decode(VideoPokerSnapshot.encode(result))
        assertEquals(result, reloadedResult)
        assertFalse(reloadedResult.inPlay)
        assertNull(reloadedResult.draw())
    }

    @Test(expected = IllegalArgumentException::class)
    fun corruptedActiveDeckCannotReintroduceACardFromTheHand() {
        val active = checkNotNull(VideoPokerState().deal())
        val snapshot = JSONObject(VideoPokerSnapshot.encode(active))
        val round = snapshot.getJSONObject("round")
        round.getJSONArray("draw").put(0, round.getJSONArray("cards").getInt(0))
        VideoPokerSnapshot.decode(snapshot.toString())
    }

    private fun deckStartingWith(prefix: List<Card>) = prefix + VideoPoker.newDeck().filterNot(prefix::contains)

    private fun cards(faces: String) = faces.split(" ").map { face ->
        Card("A23456789TJQK".indexOf(face[0]) + 1, "SHCD".indexOf(face[1]))
    }
}
