package app.swiss.baccarat

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SlotsRulesTest {
    @Test
    fun triplesTakePriorityOverPairs() {
        val expected = mapOf(
            SlotsSymbol.SEVEN to 40,
            SlotsSymbol.DIAMOND to 22,
            SlotsSymbol.BELL to 14,
            SlotsSymbol.SUN to 10,
            SlotsSymbol.LEMON to 8,
            SlotsSymbol.CHERRIES to 6,
        )
        expected.forEach { (symbol, multiplier) ->
            assertEquals(multiplier, SlotsRules.multiplier(List(3) { symbol }))
        }
    }

    @Test
    fun pairsPayInAnyPositionsAndDistinctSymbolsLose() {
        val cherry = SlotsSymbol.CHERRIES
        val bell = SlotsSymbol.BELL
        val sun = SlotsSymbol.SUN
        assertEquals(2, SlotsRules.multiplier(listOf(cherry, bell, cherry)))
        assertEquals(1, SlotsRules.multiplier(listOf(bell, bell, sun)))
        assertEquals(1, SlotsRules.multiplier(listOf(sun, bell, bell)))
        assertEquals(0, SlotsRules.multiplier(listOf(cherry, bell, sun)))
    }

    @Test
    fun allUniformThreeReelOutcomesMatchPublishedPayout() {
        val outcomes = SlotsSymbol.entries.flatMap { left ->
            SlotsSymbol.entries.flatMap { center ->
                SlotsSymbol.entries.map { right -> SlotsRules.multiplier(listOf(left, center, right)) }
            }
        }
        assertEquals(216, outcomes.size)
        assertEquals(205, outcomes.sum())
        assertEquals(120, outcomes.count { it == 0 })
        assertEquals(75, outcomes.count { it == 1 })
        assertEquals(21, outcomes.count { it > 1 })
        assertEquals(100.0 * 205 / 216, SlotsRules.returnPercent, 0.000001)
    }

    @Test
    fun spinDrawsEachReelOnceAndAppliesGrossPayoutAfterDeductingStake() {
        val draws = listOf(SlotsSymbol.CHERRIES, SlotsSymbol.LEMON, SlotsSymbol.CHERRIES).iterator()
        val start = requireNotNull(SlotsState().select(100))
        val after = requireNotNull(start.spin { size ->
            assertEquals(6, size)
            draws.next().ordinal
        })
        assertFalse(draws.hasNext())
        assertEquals(10_100L, after.balance)
        assertEquals(100, after.stake)
        assertEquals(1L, after.spins)
        assertEquals(1L, after.wins)
        val spin = after.recent.single()
        assertEquals(100L, spin.net)
        assertEquals(200L, spin.gross)
        assertEquals(listOf(SlotsSymbol.CHERRIES, SlotsSymbol.LEMON, SlotsSymbol.CHERRIES), spin.symbols)
    }

    @Test
    fun clearedAndUnaffordableStakesCannotDrawOrChangeTheWallet() {
        val game = SlotsState(balance = 10, stake = 5)
        assertNull(game.select(25))
        assertNull(game.select(-5))
        assertNull(game.clearStake().spin { error("Cleared bet drew a reel") })
        assertNull(game.copy(balance = 4).spin { error("Unaffordable bet drew a reel") })
        assertEquals(10L, game.clearStake().balance)
        assertNull(SlotsState(balance = Long.MAX_VALUE - 100, stake = 5).spin {
            error("Spin could overflow the wallet")
        })
    }

    @Test
    fun losingSpinsRetainBoundedHistoryFromNewestToOldest() {
        var game = SlotsState(stake = 5)
        repeat(14) {
            val distinct = listOf(SlotsSymbol.SEVEN, SlotsSymbol.DIAMOND, SlotsSymbol.BELL).iterator()
            game = requireNotNull(game.spin { distinct.next().ordinal })
        }
        assertEquals(9_930L, game.balance)
        assertEquals(14L, game.spins)
        assertEquals(0L, game.wins)
        assertEquals((14L downTo 3L).toList(), game.recent.map { it.number })
        assertTrue(game.recent.all { it.net == -5L })
    }

    @Test
    fun snapshotRoundTripsWalletStakeWinsAndHistory() {
        val settled = requireNotNull(SlotsState().spin { SlotsSymbol.BELL.ordinal })
            .clearStake()
        assertEquals(settled, SlotsSnapshot.decode(SlotsSnapshot.encode(settled)))
    }
}
