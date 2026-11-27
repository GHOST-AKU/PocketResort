package app.swiss.baccarat

import java.security.SecureRandom

internal const val SIC_BO_STARTING_CHIPS = 10_000L
internal const val SIC_BO_ROUND_LIMIT = 24
private const val MAX_NET_ODDS = 150

internal data class SicBoDice(val first: Int, val second: Int, val third: Int) {
    init {
        require(first in 1..6 && second in 1..6 && third in 1..6)
    }

    val faces = listOf(first, second, third)
    val sum = first + second + third
    val triple = first == second && second == third
}

internal enum class SicBoGroup(val title: String, val tip: String) {
    SIZE_PARITY("大小单双", "小 4–10 点，大 11–17 点，围骰时四项均输。"),
    TOTAL("总点数", "猜三颗骰子的总点数，围骰也计入。"),
    FACE("单骰", "选一个点数，出现 1／2／3 颗分别净赔 1／2／3 倍。"),
    TRIPLE("围骰", "三颗骰子点数相同，选任意围骰或指定点数。"),
}

internal class SicBoBet(
    val id: String,
    val title: String,
    val odds: String,
    private val payout: (SicBoDice) -> Int,
) {
    fun netOdds(dice: SicBoDice): Int = payout(dice)

    fun grossReturn(dice: SicBoDice, stake: Long): Long {
        val net = netOdds(dice)
        return if (net == 0) 0L else stake * (net + 1)
    }
}

internal object SicBoRules {
    private val random by lazy { SecureRandom() }
    private val totalOdds = listOf(50, 18, 14, 12, 8, 6, 6, 6, 6, 8, 12, 14, 18, 50)
    private val catalog = mapOf(
        SicBoGroup.SIZE_PARITY to listOf(
            fixed("small", "小", 1) { !it.triple && it.sum in 4..10 },
            fixed("big", "大", 1) { !it.triple && it.sum in 11..17 },
            fixed("odd", "单", 1) { !it.triple && it.sum % 2 == 1 },
            fixed("even", "双", 1) { !it.triple && it.sum % 2 == 0 },
        ),
        SicBoGroup.TOTAL to (4..17).map { total ->
            fixed("total-$total", "$total 点", totalOdds[total - 4]) { it.sum == total }
        },
        SicBoGroup.FACE to (1..6).map { face ->
            SicBoBet("face-$face", "$face 点", "1／2／3 倍") { dice -> dice.faces.count { it == face } }
        },
        SicBoGroup.TRIPLE to listOf(fixed("triple-any", "任意围骰", 30) { it.triple }) +
            (1..6).map { face ->
                fixed("triple-$face", "$face · $face · $face", MAX_NET_ODDS) { it.triple && it.first == face }
            },
    )
    private val betsById = catalog.values.flatten().associateBy { it.id }

    fun roll() = SicBoDice(random.nextInt(6) + 1, random.nextInt(6) + 1, random.nextInt(6) + 1)

    fun options(group: SicBoGroup): List<SicBoBet> = catalog.getValue(group)

    fun find(id: String): SicBoBet? = betsById[id]

    private fun fixed(id: String, title: String, odds: Int, matches: (SicBoDice) -> Boolean) =
        SicBoBet(id, title, "$odds:1") { dice -> if (matches(dice)) odds else 0 }
}

internal data class SicBoRound(
    val number: Long,
    val dice: SicBoDice,
    val bets: Map<SicBoBet, Long>,
) {
    val staked = bets.values.sum()
    val returned = bets.entries.sumOf { (bet, stake) -> bet.grossReturn(dice, stake) }
    val net = returned - staked
}

internal data class SicBoState(
    val balance: Long = SIC_BO_STARTING_CHIPS,
    val pending: Map<SicBoBet, Long> = emptyMap(),
    val rounds: List<SicBoRound> = emptyList(),
) {
    val staked = pending.values.sum()
    val available = balance - staked

    fun place(bet: SicBoBet, stake: Long): SicBoState? {
        if (SicBoRules.find(bet.id) != bet || stake !in 1..(sicBoStakeLimit(balance) - staked)) return null
        return copy(pending = pending + (bet to ((pending[bet] ?: 0L) + stake)))
    }

    fun clear() = copy(pending = emptyMap())

    fun repeat(): SicBoState? {
        val last = rounds.firstOrNull() ?: return null
        if (pending.isNotEmpty() || last.staked > sicBoStakeLimit(balance)) return null
        return copy(pending = last.bets)
    }

    fun settle(dice: SicBoDice): SicBoState {
        require(pending.isNotEmpty())
        val round = SicBoRound((rounds.firstOrNull()?.number ?: 0L) + 1L, dice, pending)
        return SicBoState(available + round.returned, rounds = (listOf(round) + rounds).take(SIC_BO_ROUND_LIMIT))
    }
}

// Reserve enough headroom even if every staked chip wins at the largest multiplier.
internal fun sicBoStakeLimit(balance: Long) = minOf(balance, (Long.MAX_VALUE - balance) / MAX_NET_ODDS)

// Each historical bet may return its stake plus at most 150 times its stake.
internal const val SIC_BO_HISTORY_STAKE_LIMIT = Long.MAX_VALUE / (MAX_NET_ODDS + 1)
