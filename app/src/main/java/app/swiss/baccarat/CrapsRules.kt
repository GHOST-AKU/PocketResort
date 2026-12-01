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

internal data class CrapsOdds(val win: Int, val risk: Int) {
    val unit get() = risk * CENTS_PER_CHIP
    val label get() = "$win:$risk"
}

internal data class CrapsResult(
    val line: CrapsLine,
    val outcome: CrapsOutcome,
    val net: Long,
    val odds: Long = 0,
    val oddsNet: Long = 0,
)

internal data class CrapsState(
    override val balance: Long,
    override val rounds: Long = 0,
    val wager: Long = DEFAULT_TABLE_WAGER,
    val line: CrapsLine = CrapsLine.PASS,
    val point: Int? = null,
    val rolls: List<CrapsDice> = emptyList(),
    val result: CrapsResult? = null,
    val odds: Long = 0,
) : RoundTableState {
    override val inPlay get() = point != null
    val canRoll get() = inPlay || wager <= balance
    val available get() = balance - if (inPlay) wager + odds else 0L
    val oddsRate: CrapsOdds?
        get() {
            val rate = when (point) {
                4, 10 -> CrapsOdds(2, 1)
                5, 9 -> CrapsOdds(3, 2)
                6, 8 -> CrapsOdds(6, 5)
                else -> return null
            }
            return if (line == CrapsLine.PASS) rate else CrapsOdds(rate.risk, rate.win)
        }
    val oddsLimit get() = when (line) {
        CrapsLine.DONT_PASS -> 6 * wager * (oddsRate?.risk ?: 0) / (oddsRate?.win ?: 1)
        CrapsLine.PASS -> wager * when (point) {
            4, 10 -> 3
            5, 9 -> 4
            6, 8 -> 5
            else -> 0
        }
    }
    val maxOdds get() = oddsRate?.unit?.let { unit -> minOf(oddsLimit, balance - wager) / unit * unit } ?: 0L

    fun setOdds(value: Long): CrapsState? {
        val rate = oddsRate ?: return null
        return if (value in 0..maxOdds && value % rate.unit == 0L) copy(odds = value) else null
    }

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
        val oddsNet = when (outcome) {
            CrapsOutcome.WIN -> oddsRate?.let { odds / it.risk * it.win } ?: 0L
            CrapsOutcome.LOSS -> -odds
            CrapsOutcome.PUSH -> 0L
        }
        val net = wager * outcome.multiplier + oddsNet
        return copy(balance = balance + net, rounds = rounds + 1, point = null, rolls = history, odds = 0,
            result = CrapsResult(line, outcome, net, odds, oddsNet))
    }
}
