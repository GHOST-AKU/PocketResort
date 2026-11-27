package app.swiss.baccarat

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RouletteRulesTest {
    @Test
    fun wheelHasAllPocketsInEuropeanClockwiseOrder() {
        assertEquals(
            listOf(0, 32, 15, 19, 4, 21, 2, 25, 17, 34, 6, 27, 13, 36, 11, 30, 8, 23,
                10, 5, 24, 16, 33, 1, 20, 14, 31, 9, 22, 18, 29, 7, 28, 12, 35, 3, 26),
            RouletteRules.wheel,
        )
        assertEquals(RouletteColor.GREEN, RouletteRules.color(0))
        assertEquals(RouletteColor.RED, RouletteRules.color(32))
        assertEquals(RouletteColor.BLACK, RouletteRules.color(15))
    }

    @Test
    fun everyWinningPocketStopsAtTheCenterOfTheSegment() {
        for ((position, pocket) in RouletteRules.wheel.withIndex()) {
            assertEquals(-90f, RouletteRim.center(position, RouletteRim.landingOffset(pocket)), 0.001f)
        }
        val offset = RouletteRim.landingOffset(0)
        assertEquals(-99.73f, RouletteRim.center(36, offset), 0.01f)
        assertEquals(-80.27f, RouletteRim.center(1, offset), 0.01f)
    }

    @Test
    fun splitCatalogIncludesZeroAndAdjacentPocketsWithoutWrappingRows() {
        val splits = RouletteRules.options(RouletteKind.SPLIT).map { it.pockets }
        assertEquals(60, splits.toSet().size)
        assertTrue(listOf(0, 3) in splits)
        assertTrue(listOf(1, 4) in splits)
        assertTrue(listOf(35, 36) in splits)
        assertFalse(listOf(3, 4) in splits)
        assertFalse(listOf(1, 5) in splits)
    }

    @Test
    fun insideWagersReturnStakePlusStandardNetOdds() {
        val examples = listOf(
            Triple(RouletteKind.STRAIGHT, listOf(0), 360L),
            Triple(RouletteKind.SPLIT, listOf(0, 2), 180L),
            Triple(RouletteKind.STREET, listOf(34, 35, 36), 120L),
            Triple(RouletteKind.CORNER, listOf(31, 32, 34, 35), 90L),
            Triple(RouletteKind.SIX_LINE, listOf(31, 32, 33, 34, 35, 36), 60L),
            Triple(RouletteKind.TRIO, listOf(0, 2, 3), 120L),
            Triple(RouletteKind.FIRST_FOUR, listOf(0, 1, 2, 3), 90L),
        )
        for ((kind, pockets, gross) in examples) {
            val wager = RouletteRules.options(kind).single { it.pockets == pockets }
            assertEquals(kind.name, gross, wager.grossReturn(pockets.first(), 10))
            assertEquals(kind.name, 0L, wager.grossReturn(10, 10))
        }
        assertEquals(12, RouletteRules.options(RouletteKind.STREET).size)
        assertEquals(22, RouletteRules.options(RouletteKind.CORNER).size)
        assertEquals(11, RouletteRules.options(RouletteKind.SIX_LINE).size)
        assertEquals(listOf(listOf(0, 1, 2), listOf(0, 2, 3)), RouletteRules.options(RouletteKind.TRIO).map { it.pockets })
    }

    @Test
    fun zeroLosesAllOutsideWagers() {
        val kinds = listOf(RouletteKind.DOZEN, RouletteKind.COLUMN, RouletteKind.COLOR,
            RouletteKind.PARITY, RouletteKind.HIGH_LOW)
        for (kind in kinds) {
            for (wager in RouletteRules.options(kind)) {
                assertEquals(kind.name, 0L, wager.grossReturn(0, 10))
                assertEquals(kind.name, if (kind == RouletteKind.DOZEN || kind == RouletteKind.COLUMN) 30L else 20L,
                    wager.grossReturn(wager.pockets.first(), 10))
            }
        }
        assertEquals(listOf(1, 4, 7, 10, 13, 16, 19, 22, 25, 28, 31, 34),
            RouletteRules.options(RouletteKind.COLUMN).first().pockets)
        assertEquals((25..36).toList(), RouletteRules.options(RouletteKind.DOZEN).last().pockets)
    }

    @Test
    fun spinSettlesStackedAndLosingWagersTogetherThenCanRepeat() {
        val zero = RouletteRules.options(RouletteKind.STRAIGHT).first()
        val red = RouletteRules.options(RouletteKind.COLOR).first()
        var game = RouletteState()
        game = requireNotNull(game.place(zero, 20))
        game = requireNotNull(game.place(zero, 30))
        game = requireNotNull(game.place(red, 200))
        assertEquals(9_750L, game.available)

        val settled = game.settle(0)
        assertEquals(1_550L, settled.history.single().net)
        assertEquals(11_550L, settled.balance)
        assertTrue(settled.pending.isEmpty())
        assertEquals(game.pending, settled.repeat()?.pending)
    }

    @Test
    fun clearReleasesPendingChipsAndRepeatRequiresTheFullStake() {
        val red = RouletteRules.options(RouletteKind.COLOR).first()
        val game = requireNotNull(RouletteState().place(red, 8_000))
        assertNull(game.place(red, 2_001))
        assertEquals(10_000L, game.clear().available)
        assertEquals(2_000L, game.settle(0).balance)
        assertNull(game.settle(0).repeat())
    }

    @Test
    fun balanceCannotOverflowOnAWinningStraightBet() {
        val zero = RouletteRules.options(RouletteKind.STRAIGHT).first()
        val game = RouletteState(balance = Long.MAX_VALUE - 35)
        assertNull(game.place(zero, 2))
        assertEquals(Long.MAX_VALUE, requireNotNull(game.place(zero, 1)).settle(0).balance)
    }
}
