package app.swiss.baccarat

internal enum class SlotsSymbol(val label: String, val triplePayout: Int) {
    SEVEN("红七", 40),
    DIAMOND("钻石", 22),
    BELL("铃铛", 14),
    SUN("太阳", 10),
    LEMON("柠檬", 8),
    CHERRIES("樱桃", 6),
}

internal object SlotsRules {
    const val REEL_COUNT = 3
    const val CHERRY_PAIR_PAYOUT = 2
    const val OTHER_PAIR_PAYOUT = 1
    val stakes = listOf(5, 25, 100, 500)
    val maxMultiplier = SlotsSymbol.entries.maxOf { it.triplePayout }
    val returnPercent by lazy {
        val symbols = SlotsSymbol.entries
        var total = 0
        for (left in symbols) for (center in symbols) for (right in symbols) {
            total += multiplier(listOf(left, center, right))
        }
        100.0 * total / (symbols.size * symbols.size * symbols.size)
    }

    fun multiplier(symbols: List<SlotsSymbol>): Int {
        require(symbols.size == REEL_COUNT)
        val (left, center, right) = symbols
        val pair = when {
            left == center && center == right -> return left.triplePayout
            left == center || left == right -> left
            center == right -> center
            else -> return 0
        }
        return if (pair == SlotsSymbol.CHERRIES) CHERRY_PAIR_PAYOUT else OTHER_PAIR_PAYOUT
    }
}

internal data class SlotsSpin(
    val number: Long,
    val stake: Int,
    val symbols: List<SlotsSymbol>,
    val multiplier: Int,
) {
    val gross = stake.toLong() * multiplier
    val net = gross - stake
}

internal data class SlotsState(
    val balance: Long = INITIAL_BALANCE,
    val stake: Int = 25,
    val spins: Long = 0,
    val wins: Long = 0,
    val recent: List<SlotsSpin> = emptyList(),
) {
    val canSpin get() = acceptsStake(stake) && spins < Long.MAX_VALUE

    fun acceptsStake(value: Int) = value in SlotsRules.stakes &&
        value <= balance && balance <= Long.MAX_VALUE - value.toLong() * (SlotsRules.maxMultiplier - 1)

    fun select(value: Int): SlotsState? = if (acceptsStake(value)) copy(stake = value) else null

    fun clearStake() = copy(stake = 0)

    fun spin(draw: (Int) -> Int): SlotsState? {
        if (!canSpin) return null
        val pool = SlotsSymbol.entries
        val symbols = List(SlotsRules.REEL_COUNT) { pool[draw(pool.size)] }
        val result = SlotsSpin(spins + 1, stake, symbols, SlotsRules.multiplier(symbols))
        return copy(
            balance = balance - stake + result.gross,
            spins = result.number,
            wins = wins + if (result.net > 0) 1 else 0,
            recent = listOf(result) + recent.take(HISTORY_LIMIT - 1),
        )
    }

    companion object {
        const val INITIAL_BALANCE = 10_000L
        const val HISTORY_LIMIT = 12
    }
}
