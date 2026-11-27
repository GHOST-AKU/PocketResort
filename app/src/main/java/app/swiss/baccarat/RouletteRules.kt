package app.swiss.baccarat

import java.security.SecureRandom

internal enum class RouletteColor(val title: String) {
    RED("红色"), BLACK("黑色"), GREEN("绿色"),
}

internal enum class RouletteKind(val title: String, val odds: Int) {
    STRAIGHT("单号", 35),
    SPLIT("分注", 17),
    STREET("街注", 11),
    CORNER("角注", 8),
    SIX_LINE("六线注", 5),
    TRIO("零号三数", 11),
    FIRST_FOUR("首四数", 8),
    DOZEN("打注", 2),
    COLUMN("列注", 2),
    COLOR("红黑", 1),
    PARITY("单双", 1),
    HIGH_LOW("大小", 1),
}

internal data class RouletteBet(
    val kind: RouletteKind,
    val pockets: List<Int>,
    val label: String,
) {
    val id = "${kind.name}:${pockets.joinToString("-")}"
    val title = when (kind) {
        RouletteKind.COLOR, RouletteKind.PARITY, RouletteKind.HIGH_LOW, RouletteKind.COLUMN -> label
        else -> "${kind.title} $label"
    }

    fun grossReturn(pocket: Int, stake: Long) = if (pocket in pockets) stake * (kind.odds + 1) else 0L
}

internal object RouletteRules {
    val wheel = listOf(
        0, 32, 15, 19, 4, 21, 2, 25, 17, 34, 6, 27, 13, 36, 11, 30, 8, 23,
        10, 5, 24, 16, 33, 1, 20, 14, 31, 9, 22, 18, 29, 7, 28, 12, 35, 3, 26,
    )
    private val red = setOf(1, 3, 5, 7, 9, 12, 14, 16, 18, 19, 21, 23, 25, 27, 30, 32, 34, 36)
    private val random by lazy { SecureRandom() }
    private val catalog = RouletteKind.entries.associateWith(::generate)
    private val betsById = catalog.values.flatten().associateBy { it.id }

    fun color(pocket: Int): RouletteColor = when (pocket) {
        0 -> RouletteColor.GREEN
        in red -> RouletteColor.RED
        else -> RouletteColor.BLACK
    }

    fun spin(): Int = wheel[random.nextInt(wheel.size)]
    fun options(kind: RouletteKind): List<RouletteBet> = catalog.getValue(kind)
    fun find(id: String): RouletteBet? = betsById[id]

    private fun generate(kind: RouletteKind): List<RouletteBet> {
        val rows = 1..36 step 3
        val adjacentRows = 1..33 step 3
        fun bet(pockets: List<Int>, label: String = pockets.joinToString("·")) = RouletteBet(kind, pockets, label)
        fun range(first: Int, last: Int, label: String = "$first–$last") = bet((first..last).toList(), label)

        return when (kind) {
            RouletteKind.STRAIGHT -> (0..36).map { bet(listOf(it)) }
            RouletteKind.SPLIT -> buildList {
                for (number in 1..3) add(bet(listOf(0, number)))
                for (number in 1..36) {
                    if (number % 3 != 0) add(bet(listOf(number, number + 1)))
                    if (number + 3 <= 36) add(bet(listOf(number, number + 3)))
                }
            }
            RouletteKind.STREET -> rows.map { range(it, it + 2) }
            RouletteKind.CORNER -> adjacentRows.flatMap { first ->
                (first..first + 1).map { bet(listOf(it, it + 1, it + 3, it + 4)) }
            }
            RouletteKind.SIX_LINE -> adjacentRows.map { range(it, it + 5) }
            RouletteKind.TRIO -> listOf(bet(listOf(0, 1, 2)), bet(listOf(0, 2, 3)))
            RouletteKind.FIRST_FOUR -> listOf(bet(listOf(0, 1, 2, 3)))
            RouletteKind.DOZEN -> listOf(range(1, 12), range(13, 24), range(25, 36))
            RouletteKind.COLUMN -> (1..3).map { bet((it..36 step 3).toList(), "第 ${it} 列") }
            RouletteKind.COLOR -> listOf(
                bet(red.sorted(), "红色"),
                bet((1..36).filterNot { it in red }, "黑色"),
            )
            RouletteKind.PARITY -> listOf(bet((1..36 step 2).toList(), "单数"), bet((2..36 step 2).toList(), "双数"))
            RouletteKind.HIGH_LOW -> listOf(range(1, 18, "小 1–18"), range(19, 36, "大 19–36"))
        }
    }
}

internal object RouletteRim {
    const val START = -120f
    const val END = -60f
    const val POCKET_WIDTH = 360f / 37f

    fun landingOffset(pocket: Int) = -RouletteRules.wheel.indexOf(pocket) * POCKET_WIDTH

    fun center(index: Int, offset: Float): Float {
        val relative = (index * POCKET_WIDTH + offset) % 360f
        val normalized = when {
            relative > 180f -> relative - 360f
            relative < -180f -> relative + 360f
            else -> relative
        }
        return normalized - 90f
    }
}

internal data class RouletteRound(
    val id: Long,
    val pocket: Int,
    val bets: Map<RouletteBet, Long>,
    val net: Long,
    val balance: Long,
) {
    val staked: Long get() = bets.values.sum()
}

internal data class RouletteState(
    val balance: Long = ROULETTE_STARTING_CHIPS,
    val pending: Map<RouletteBet, Long> = emptyMap(),
    val history: List<RouletteRound> = emptyList(),
) {
    val staked: Long get() = pending.values.sum()
    val available: Long get() = balance - staked

    fun place(bet: RouletteBet, stake: Long): RouletteState? {
        if (stake <= 0 || stake > rouletteStakeLimit(balance) - staked || RouletteRules.find(bet.id) != bet) return null
        return copy(pending = pending + (bet to (pending.getOrElse(bet) { 0L } + stake)))
    }

    fun clear() = copy(pending = emptyMap())

    fun repeat(): RouletteState? {
        val round = history.firstOrNull() ?: return null
        if (pending.isNotEmpty() || round.staked > rouletteStakeLimit(balance)) return null
        return copy(pending = round.bets)
    }

    fun settle(pocket: Int): RouletteState {
        require(pending.isNotEmpty() && pocket in 0..36)
        val returned = pending.entries.sumOf { (bet, stake) -> bet.grossReturn(pocket, stake) }
        val afterBalance = available + returned
        val round = RouletteRound((history.firstOrNull()?.id ?: 0) + 1, pocket, pending, returned - staked, afterBalance)
        return copy(balance = afterBalance, pending = emptyMap(), history = (listOf(round) + history).take(ROULETTE_HISTORY_LIMIT))
    }
}

internal const val ROULETTE_STARTING_CHIPS = 10_000L
internal const val ROULETTE_HISTORY_LIMIT = 100

// A straight bet can add 35 times the stake to the balance.
internal fun rouletteStakeLimit(balance: Long) = minOf(balance, (Long.MAX_VALUE - balance) / 35)
