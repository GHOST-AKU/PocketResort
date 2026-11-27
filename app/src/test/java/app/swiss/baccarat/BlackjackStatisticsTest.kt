package app.swiss.baccarat

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BlackjackStatisticsTest {
    @Test fun settlementRecordsOnlyCompletedHandsAndIncludesInsuranceInBalance() {
        val starting = BlackjackState(shoe = shoe(10, 1, 6, 13))
        val offered = starting.place(5)!!.deal()!!
        assertTrue(offered.history.isEmpty())

        val settled = offered.play(BlackjackAction.INSURE)!!
        val stats = BlackjackStatistics.from(settled)
        assertEquals(listOf(1_000_000L, 1_000_000L), stats.trend.balances)
        assertEquals(listOf(0, 1, 0), stats.outcomes)
        assertEquals(listOf(1, 0, 0, 0), stats.points)
        assertEquals(settled.history, settled.nextRound()!!.history)
    }

    @Test fun splitHandsCountSeparatelyAndSurrenderAndBustCountAsLosses() {
        val settled = BlackjackState(history = listOf(
            round(1, 10_000L, 11_000L, 21 to BlackjackStatus.BLACKJACK),
            round(2, 11_000L, 10_000L, 20 to BlackjackStatus.WIN, 22 to BlackjackStatus.BUST, 18 to BlackjackStatus.PUSH),
            round(3, 10_000L, 9_500L, 16 to BlackjackStatus.SURRENDER),
        ), phase = BlackjackPhase.RESULT, roundNumber = 3)

        val stats = BlackjackStatistics.from(settled)
        assertEquals(listOf(2, 2, 1), stats.outcomes)
        assertEquals(listOf(1, 2, 1, 1), stats.points)
        assertEquals(0, stats.unrecordedRounds)
        assertEquals(listOf(10_000L, 11_000L, 10_000L, 9_500L), stats.trend.balances)
    }

    @Test fun legacyResultCanBeSavedOnceAndEarlierRoundsRemainUnrecorded() {
        val result = BlackjackState(shoe = shoe(10, 10, 8, 8), roundNumber = 4)
            .place(1)!!.deal()!!.play(BlackjackAction.STAND)!!.copy(history = emptyList())
        val migrated = result.recordSettlement().recordSettlement()

        assertEquals(listOf(5), migrated.history.map { it.number })
        assertEquals(4, BlackjackStatistics.from(migrated).unrecordedRounds)
        assertEquals(4, BlackjackStatistics.from(migrated.nextRound()!!).unrecordedRounds)
    }

    @Test fun legacyRoundInProgressWaitsUntilItActuallySettles() {
        val turn = BlackjackState(shoe = shoe(10, 10, 8, 8), roundNumber = 9).place(1)!!.deal()!!
        val migrated = turn.recordSettlement()
        assertTrue(migrated.history.isEmpty())
        assertEquals(9, BlackjackStatistics.from(migrated).unrecordedRounds)

        val result = migrated.play(BlackjackAction.STAND)!!
        assertEquals(10, result.history.single().number)
        assertEquals(9, BlackjackStatistics.from(result).unrecordedRounds)
    }

    @Test fun trendUsesOnlyRecentBalancesWhileOutcomeTotalsKeepAllRecordedRounds() {
        val history = (1..42).map { round(it, it * 100L, (it + 1) * 100L, 20 to BlackjackStatus.WIN) }
        val stats = BlackjackStatistics.from(BlackjackState(roundNumber = 42, history = history))

        assertEquals(listOf(42, 0, 0), stats.outcomes)
        assertEquals(3, stats.trend.firstRound)
        assertEquals(42, stats.trend.lastRound)
        assertEquals(41, stats.trend.balances.size)
        assertEquals(300L, stats.trend.balances.first())
        assertEquals(4_300L, stats.trend.balances.last())
    }

    private fun round(number: Int, before: Long, after: Long, vararg hands: Pair<Int, BlackjackStatus>) =
        BlackjackRoundRecord(number, before, after, hands.map { BlackjackHandRecord(it.first, it.second) })

    private fun shoe(vararg ranks: Int) = ranks.map { Card(it, 0) } + List(100) { Card(10, 0) }
}
