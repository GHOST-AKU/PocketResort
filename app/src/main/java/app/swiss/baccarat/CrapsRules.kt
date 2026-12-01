package app.swiss.baccarat

internal enum class CrapsLine(val title: String, val english: String) {
    PASS("正线", "PASS LINE"),
    DONT_PASS("反线", "DON’T PASS"),
}

internal data class CrapsDice(val first: Int, val second: Int) {
    init {
        require(first in 1..6 && second in 1..6)
    }

    val total get() = first + second
}

internal enum class CrapsOutcome(val title: String, val multiplier: Int) {
    WIN("赢", 1), LOSS("输", -1), PUSH("和 · 返本", 0),
}

internal data class CrapsResult(val line: CrapsLine, val outcome: CrapsOutcome, val net: Long)

internal data class CrapsState(
    override val balance: Long,
    override val rounds: Long = 0,
    val wager: Long = DEFAULT_TABLE_WAGER,
    val line: CrapsLine = CrapsLine.PASS,
    val point: Int? = null,
    val rolls: List<CrapsDice> = emptyList(),
    val result: CrapsResult? = null,
) : RoundTableState {
    override val inPlay get() = point != null
    val canRoll get() = inPlay || wager <= balance

    fun setWager(value: Long): CrapsState? =
        if (!inPlay && value in TABLE_WAGERS && value <= balance) copy(wager = value) else null

    fun choose(value: CrapsLine): CrapsState? = if (inPlay) null else copy(line = value)

    fun roll(dice: CrapsDice = CrapsDice(NumberDraw.nextInt(6) + 1, NumberDraw.nextInt(6) + 1)): CrapsState? {
        if (!canRoll) return null
        val history = if (inPlay) (rolls + dice).takeLast(24) else listOf(dice)
        val total = dice.total
        val passWins = when {
            point != null && total == point -> true
            point != null && total == 7 -> false
            point != null -> return copy(rolls = history)
            total == 12 && line == CrapsLine.DONT_PASS -> {
                return settle(CrapsOutcome.PUSH, history)
            }
            total == 7 || total == 11 -> true
            total == 2 || total == 3 || total == 12 -> false
            else -> return copy(point = total, rolls = history, result = null)
        }
        val outcome = if (passWins == (line == CrapsLine.PASS)) CrapsOutcome.WIN else CrapsOutcome.LOSS
        return settle(outcome, history)
    }

    private fun settle(outcome: CrapsOutcome, history: List<CrapsDice>): CrapsState {
        val net = wager * outcome.multiplier
        return copy(balance = balance + net, rounds = rounds + 1, point = null, rolls = history,
            result = CrapsResult(line, outcome, net))
    }
}
