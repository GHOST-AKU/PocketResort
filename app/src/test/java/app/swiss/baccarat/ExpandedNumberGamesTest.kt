package app.swiss.baccarat

import org.junit.Assert.*
import org.junit.Test

class ExpandedNumberGamesTest {
    @Test fun kenoUsesDistinctNumbersAndTheDeclaredReturnTable() {
        val state = KenoState(10_000).quickPick(5) { 0 }!!
        assertEquals(setOf(1, 2, 3, 4, 5), state.picks)
        assertNull(state.toggle(6))
        assertNull(state.draw(List(20) { 1 }))
        assertNull(state.copy(balance = 0).draw((1..20).toList()))
        val all = state.draw((1..20).toList())!!
        val refund = state.draw((4..23).toList())!!
        val lose = state.draw((6..25).toList())!!
        assertEquals(200, all.result!!.multiplier)
        assertEquals(209_000L, all.balance)
        assertEquals(state.balance, refund.balance)
        assertEquals(9_000L, lose.balance)
        assertEquals(1L, all.rounds)
        assertNull(all.draw((1..20).toList()))
        assertEquals(2L, all.nextTicket()!!.draw((1..20).toList())!!.rounds)
        assertEquals(80, NumberDraw.sample(1..80, 80) { it - 1 }.toSet().size)
    }

    @Test fun crapsLocksTheLineThroughThePointAndSettlesEveryOpeningBranch() {
        val pass = CrapsState(10_000)
        val dont = pass.choose(CrapsLine.DONT_PASS)!!
        for ((dice, passOutcome, dontOutcome) in listOf(
            Triple(CrapsDice(3, 4), CrapsOutcome.WIN, CrapsOutcome.LOSS),
            Triple(CrapsDice(5, 6), CrapsOutcome.WIN, CrapsOutcome.LOSS),
            Triple(CrapsDice(1, 1), CrapsOutcome.LOSS, CrapsOutcome.WIN),
            Triple(CrapsDice(1, 2), CrapsOutcome.LOSS, CrapsOutcome.WIN),
            Triple(CrapsDice(6, 6), CrapsOutcome.LOSS, CrapsOutcome.PUSH),
        )) {
            assertEquals(passOutcome, pass.roll(dice)!!.result!!.outcome)
            assertEquals(dontOutcome, dont.roll(dice)!!.result!!.outcome)
        }
        val chase = pass.roll(CrapsDice(3, 3))!!
        assertEquals(6, chase.point)
        assertEquals(10_000L, chase.balance)
        assertNull(chase.choose(CrapsLine.DONT_PASS))
        assertNull(chase.setWager(100))
        val continuing = chase.roll(CrapsDice(1, 1))!!
        assertEquals(0L, continuing.rounds)
        assertEquals(6, continuing.point)
        assertEquals(11_000L, continuing.roll(CrapsDice(2, 4))!!.balance)
        assertEquals(9_000L, continuing.roll(CrapsDice(3, 4))!!.balance)
    }

    @Test fun crapsOddsPayTrueRatiosAndRespectTheReservedLineStake() {
        val opening = CrapsState(10_000)
        assertNull(opening.setOdds(1_000))
        val pass = opening.roll(CrapsDice(3, 3))!!
        assertEquals(5_000L, pass.maxOdds)
        assertNull(pass.setOdds(1_200))
        val staked = pass.setOdds(5_000)!!
        assertEquals(4_000L, staked.available)
        assertEquals(6_000L, staked.roll(CrapsDice(3, 3))!!.result!!.oddsNet)
        assertEquals(4_000L, staked.roll(CrapsDice(3, 4))!!.balance)
        val dont = opening.choose(CrapsLine.DONT_PASS)!!.roll(CrapsDice(3, 3))!!.setOdds(1_200)!!
        assertEquals(1_000L, dont.roll(CrapsDice(3, 4))!!.result!!.oddsNet)
    }

    @Test fun kenoOddsCoverEveryHitCountAndReceiptsKeepTheirOwnWager() {
        for (picks in KenoRules.selections) {
            assertEquals(1.0, (0..picks).sumOf { KenoRules.chance(picks, it) }, 1e-12)
        }
        val current = KenoState(10_000).quickPick(2) { 0 }!!.draw((1..20).toList())!!
        val later = current.nextTicket()!!.setWager(100)!!.draw((1..20).toList())!!
        assertEquals(listOf(100L, 1_000L), later.history.map { it.wager })
    }

    @Test fun bingoUsesTheSharedBallAndSplitsAWinningPoolOncePerSeat() {
        val first = BingoRules.card { 0 }
        val other = BingoRules.card { it - 1 }
        val diagonal = (0..4).map { first.numbers[it * 6] }.filter { it != 0 }
        val bag = diagonal + (1..75).filterNot { it in diagonal }
        val start = BingoState(10_000, wager = 100)
            .start(listOf(first, first, other), bag)!!
        assertEquals(1 shl BingoRules.FREE, start.round!!.marks.first())
        val beforeWin = (1..3).fold(start) { game, _ -> game.call()!! }
        assertEquals(10_000L, beforeWin.balance)
        val won = beforeWin.call()!!
        assertEquals(listOf(0, 1), won.round!!.winners)
        assertEquals(150L, won.round.returned)
        assertEquals(10_050L, won.balance)
        assertEquals(1L, won.rounds)
        assertNull(won.call())
        assertEquals(diagonal, won.round.balls)
        assertEquals(12, BingoRules.lines.size)
    }

    @Test fun bingoUsesTheChosenPatternAndIdentifiesTheLastMissingNumber() {
        val card = BingoRules.card { 0 }
        val corners = listOf(0, 4, 20, 24).map(card.numbers::get)
        val bag = corners + (1..75).filterNot { it in corners }
        val state = BingoState(10_000).choosePattern(BingoPattern.CORNERS)!!.start(List(3) { card }, bag)!!
        val near = (1..3).fold(state) { current, _ -> current.call()!! }
        assertEquals(setOf(corners.last()), near.round!!.missingForBingo(0))
        assertEquals(1, near.round.closest(0))
        assertNull(near.choosePattern(BingoPattern.FULL))
        val won = near.call()!!
        assertFalse(won.inPlay)
        assertEquals(4, Integer.bitCount(won.round!!.completedCells(0)))
    }

    @Test fun rouletteStartsFastThenSlowsAndLandsInEveryPocket() {
        for (previous in RouletteRules.wheel) for (pocket in RouletteRules.wheel) {
            val motion = RouletteSpinMotion(previous, pocket)
            val start = motion.frame(0f)
            val early = motion.frame(.25f).offset - start.offset
            val late = motion.frame(.96f).offset - motion.frame(.71f).offset
            assertTrue("Same-length early interval must turn faster", early > late * 2f)
            val stop = motion.frame(1f)
            assertEquals(-90f, RouletteRim.center(RouletteRules.wheel.indexOf(pocket), stop.offset), .001f)
            assertEquals(-90f, stop.ballAngle, .001f)
            assertEquals(RouletteSpinMotion.POCKET_RADIUS, stop.ballRadius, .001f)
        }
    }
}
