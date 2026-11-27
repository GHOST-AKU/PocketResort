package app.swiss.baccarat

internal data class BlackjackHandRecord(val points: Int, val status: BlackjackStatus)

internal data class BlackjackRoundRecord(
    val number: Int,
    val balanceBefore: Long,
    val balanceAfter: Long,
    val hands: List<BlackjackHandRecord>,
)

internal data class BlackjackTrend(val firstRound: Int, val lastRound: Int, val balances: List<Long>)

internal data class BlackjackStatistics(
    val rounds: Int,
    val unrecordedRounds: Int,
    val trend: BlackjackTrend,
    val outcomes: List<Int>,
    val points: List<Int>,
) {
    val hands: Int get() = outcomes.sum()

    companion object {
        fun from(state: BlackjackState): BlackjackStatistics {
            val outcomes = IntArray(3)
            val points = IntArray(4)
            state.history.forEach { round ->
                round.hands.forEach { hand ->
                    val outcome = when (hand.status) {
                        BlackjackStatus.BLACKJACK, BlackjackStatus.WIN -> 0
                        BlackjackStatus.LOSE, BlackjackStatus.BUST, BlackjackStatus.SURRENDER -> 1
                        BlackjackStatus.PUSH -> 2
                        BlackjackStatus.ACTIVE, BlackjackStatus.STAND -> null
                    }
                    if (outcome != null) {
                        outcomes[outcome]++
                        val band = when {
                            hand.points < 17 -> 0
                            hand.points < 21 -> 1
                            hand.points == 21 -> 2
                            else -> 3
                        }
                        points[band]++
                    }
                }
            }
            val recent = state.history.takeLast(40)
            val inProgress = state.phase == BlackjackPhase.PLAY || state.phase == BlackjackPhase.INSURANCE
            val completed = state.roundNumber - if (inProgress) 1 else 0
            return BlackjackStatistics(
                rounds = state.history.size,
                unrecordedRounds = (completed - state.history.size).coerceAtLeast(0),
                trend = BlackjackTrend(
                    recent.firstOrNull()?.number ?: 0,
                    recent.lastOrNull()?.number ?: 0,
                    buildList {
                        recent.firstOrNull()?.let { add(it.balanceBefore) }
                        recent.forEach { add(it.balanceAfter) }
                    },
                ),
                outcomes = outcomes.toList(),
                points = points.toList(),
            )
        }
    }
}
