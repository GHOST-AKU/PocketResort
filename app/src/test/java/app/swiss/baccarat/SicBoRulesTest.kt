package app.swiss.baccarat

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SicBoRulesTest {
    @Test
    fun sizeAndParityExcludeAllTriples() {
        val outcomes = (1..6).flatMap { first ->
            (1..6).flatMap { second ->
                (1..6).map { third -> SicBoDice(first, second, third) }
            }
        }
        for (choice in listOf("small", "big", "odd", "even")) {
            assertEquals(choice, 105, outcomes.count { bet(choice).netOdds(it) == 1 })
            for (face in 1..6) {
                assertEquals(choice, 0, bet(choice).netOdds(SicBoDice(face, face, face)))
            }
        }
        assertEquals(1, bet("small").netOdds(SicBoDice(2, 3, 5)))
        assertEquals(0, bet("small").netOdds(SicBoDice(2, 3, 6)))
        assertEquals(1, bet("big").netOdds(SicBoDice(2, 3, 6)))
        assertEquals(1, bet("odd").netOdds(SicBoDice(2, 3, 6)))
        assertEquals(1, bet("even").netOdds(SicBoDice(2, 3, 5)))
    }

    @Test
    fun exactTotalsIncludeMatchingTriplesAndUseTablePayouts() {
        val payouts = listOf(50, 18, 14, 12, 8, 6, 6, 6, 6, 8, 12, 14, 18, 50)
        for ((offset, payout) in payouts.withIndex()) {
            val total = offset + 4
            val dice = (1..6).flatMap { a -> (1..6).map { b -> a to b } }
                .first { (a, b) -> total - a - b in 1..6 }
            assertEquals(payout, bet("total-$total").netOdds(SicBoDice(dice.first, dice.second, total - dice.first - dice.second)))
        }
        assertEquals(6, bet("total-9").netOdds(SicBoDice(3, 3, 3)))
        assertEquals(0, bet("total-9").netOdds(SicBoDice(2, 3, 3)))
    }

    @Test
    fun tripleBetsDistinguishAnyTripleFromASpecificFace() {
        assertEquals(30, bet("triple-any").netOdds(SicBoDice(4, 4, 4)))
        assertEquals(0, bet("triple-any").netOdds(SicBoDice(4, 4, 3)))
        assertEquals(150, bet("triple-4").netOdds(SicBoDice(4, 4, 4)))
        assertEquals(0, bet("triple-4").netOdds(SicBoDice(5, 5, 5)))
    }

    @Test
    fun singleFaceBetPaysPerMatchingDie() {
        val choice = bet("face-4")
        assertEquals(0, choice.netOdds(SicBoDice(1, 2, 3)))
        assertEquals(1, choice.netOdds(SicBoDice(1, 4, 3)))
        assertEquals(2, choice.netOdds(SicBoDice(1, 4, 4)))
        assertEquals(3, choice.netOdds(SicBoDice(4, 4, 4)))
    }

    @Test
    fun settlementReturnsWinningStakesAndChargesLosingStakesOnce() {
        val face = bet("face-4")
        val large = bet("big")
        val state = SicBoState(balance = 1_000L)
            .place(face, 50L)!!
            .place(face, 10L)!!
            .place(large, 100L)!!
        assertEquals(840L, state.available)
        val settled = state.settle(SicBoDice(1, 4, 4))
        assertEquals(1_020L, settled.balance)
        assertEquals(0L, settled.staked)
        assertEquals(20L, settled.rounds.single().net)
        assertEquals(mapOf(face to 60L, large to 100L), settled.repeat()!!.pending)
    }

    @Test
    fun clearReleasesReservedChipsAndRepeatCannotOverdrawOrOverwrite() {
        val small = bet("small")
        val odd = bet("odd")
        val state = SicBoState(balance = 100L).place(small, 90L)!!
        assertNull(state.place(odd, 11L))
        assertNull(state.place(odd, 0L))
        assertEquals(100L, state.clear().available)
        assertNull(state.settle(SicBoDice(6, 6, 5)).repeat())
        val win = state.settle(SicBoDice(1, 2, 3))
        assertNull(win.place(odd, 10L)!!.repeat())
    }

    @Test
    fun largestPossiblePayoutCannotOverflowChipBalance() {
        val state = SicBoState(balance = Long.MAX_VALUE - 150)
        val triple = bet("triple-6")
        assertNull(state.place(triple, 2L))
        assertEquals(Long.MAX_VALUE, state.place(triple, 1L)!!.settle(SicBoDice(6, 6, 6)).balance)
    }

    private fun bet(id: String) = requireNotNull(SicBoRules.find(id))
}
