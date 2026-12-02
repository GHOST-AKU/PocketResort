package app.swiss.baccarat

internal data class ThreePokerHand(
    val player: List<Card>,
    val dealer: List<Card>,
    val ante: Long,
    val pairPlus: Long,
) {
    val playerScore get() = PokerHands.three(player)
    val dealerScore get() = PokerHands.three(dealer)
}

internal data class ThreePokerResult(
    val title: String,
    val folded: Boolean,
    val anteNet: Long,
    val playNet: Long,
    val pairNet: Long,
    val bonus: Long,
) {
    val net get() = anteNet + playNet + pairNet + bonus
}

internal data class ThreePokerBet(val chip: Long, val side: Boolean)

internal data class ThreePokerState(
    override val balance: Long,
    override val rounds: Long = 0,
    val ante: Long = 0,
    val pairPlus: Long = 0,
    val hand: ThreePokerHand? = null,
    val result: ThreePokerResult? = null,
    val placed: List<ThreePokerBet> = emptyList(),
) : RoundTableState {
    override val inPlay get() = hand != null && result == null
    val available get() = if (result != null) balance else balance - ante - pairPlus
    val canDeal get() = hand == null && ante + pairPlus > 0
    val canPlay get() = inPlay && ante <= available

    fun place(chip: Long, side: Boolean): ThreePokerState? {
        if (hand != null || chip !in TABLE_WAGERS) return null
        val newAnte = if (side) ante else ante + chip
        val newPair = if (side) pairPlus + chip else pairPlus
        if (newAnte * 2 + newPair > balance) return null
        return copy(ante = newAnte, pairPlus = newPair, placed = placed + ThreePokerBet(chip, side))
    }

    fun undoBet(): ThreePokerState? {
        if (hand != null) return null
        val last = placed.lastOrNull() ?: return null
        return copy(ante = ante - if (last.side) 0 else last.chip,
            pairPlus = pairPlus - if (last.side) last.chip else 0, placed = placed.dropLast(1))
    }

    fun clearBets(): ThreePokerState? = if (hand == null) copy(ante = 0, pairPlus = 0, placed = emptyList()) else null

    fun deal(cards: List<Card> = VideoPoker.newDeck()): ThreePokerState? {
        if (!canDeal || cards.size < 6 || cards.take(6).toSet().size != 6) return null
        val dealt = copy(hand = ThreePokerHand(cards.take(3), cards.drop(3).take(3), ante, pairPlus))
        return if (ante > 0) dealt else dealt.settle()
    }

    fun play(): ThreePokerState? = if (canPlay) settle() else null

    fun fold(): ThreePokerState? =
        if (inPlay) complete(ThreePokerResult("弃牌", true, -ante, 0, -pairPlus, 0)) else null

    fun next(): ThreePokerState? =
        if (result != null) copy(ante = 0, pairPlus = 0, hand = null, result = null, placed = emptyList()) else null

    fun reuseBets(): ThreePokerState? =
        if (result != null && ante * 2 + pairPlus <= balance) copy(hand = null, result = null, placed = emptyList()) else null

    private fun settle(): ThreePokerState {
        val active = checkNotNull(hand)
        val player = active.playerScore
        val dealer = active.dealerScore
        val qualification = dealer.qualifies
        val order = player.compareTo(dealer).coerceIn(-1, 1)
        val title = when {
            ante == 0L -> "对子副注结算"
            !qualification -> "庄家未达 Q 高"
            order > 0 -> "玩家胜"
            order < 0 -> "庄家胜"
            else -> "平手 · 返本"
        }
        return complete(ThreePokerResult(
            title = title,
            folded = false,
            anteNet = ante * if (qualification) order else 1,
            playNet = if (qualification) ante * order else 0,
            pairNet = pairPlus * if (player.kind.pairPlusProfit > 0) player.kind.pairPlusProfit else -1,
            bonus = ante * player.kind.anteBonus,
        ))
    }

    private fun complete(next: ThreePokerResult) = copy(balance = balance + next.net, rounds = rounds + 1, result = next)
}

internal data class LowPokerScore(val pair: Boolean, val ranks: List<Int>) : Comparable<LowPokerScore> {
    val title get() = if (pair) "对子" else "高牌"
    override fun compareTo(other: LowPokerScore): Int =
        pair.compareTo(other.pair).takeIf { it != 0 } ?: compareRanks(ranks, other.ranks)
}

internal data class PaiSplit(val lowIndices: Set<Int>, val high: List<Card>, val low: List<Card>) {
    val highScore = PokerHands.five(high)
    val lowScore = low.map(PokerHands::rank).sortedDescending().let { ranks ->
        LowPokerScore(ranks[0] == ranks[1], if (ranks[0] == ranks[1]) ranks.take(1) else ranks)
    }
    val legal = when (highScore.kind) {
        FiveCardKind.HIGH_CARD -> !lowScore.pair && compareRanks(highScore.ranks.take(2), lowScore.ranks) >= 0
        FiveCardKind.PAIR -> !lowScore.pair || highScore.ranks.first() >= lowScore.ranks.first()
        else -> true
    }
}

internal object PaiGow {
    fun split(cards: List<Card>, selected: Set<Int>): PaiSplit? {
        if (cards.size != 7 || cards.toSet().size != 7 || selected.size != 2 || selected.any { it !in cards.indices }) return null
        return PaiSplit(selected, cards.filterIndexed { index, _ -> index !in selected }, selected.sorted().map(cards::get))
    }

    fun recommend(cards: List<Card>, favorHigh: Boolean = false): PaiSplit {
        require(cards.size == 7 && cards.toSet().size == 7)
        var best: PaiSplit? = null
        for (first in cards.indices) for (second in first + 1 until cards.size) {
            val choice = checkNotNull(split(cards, setOf(first, second)))
            if (!choice.legal) continue
            val current = best
            if (current == null) {
                best = choice
            } else {
                val low = choice.lowScore.compareTo(current.lowScore)
                val high = choice.highScore.compareTo(current.highScore)
                val order = if (favorHigh) high.takeIf { it != 0 } ?: low else low.takeIf { it != 0 } ?: high
                if (order > 0) best = choice
            }
        }
        return checkNotNull(best)
    }
}

internal data class PaiGowHand(val player: List<Card>, val dealer: List<Card>, val wager: Long)

internal data class PaiGowResult(val player: PaiSplit, val dealer: PaiSplit, val wager: Long) {
    val highOrder = player.highScore.compareTo(dealer.highScore)
    val lowOrder = player.lowScore.compareTo(dealer.lowScore)
    val wins = (if (highOrder > 0) 1 else 0) + (if (lowOrder > 0) 1 else 0)
    val net = when (wins) {
        2 -> wager * 95 / 100
        1 -> 0L
        else -> -wager
    }
    val title get() = when (wins) {
        2 -> "两手均赢"
        1 -> "一胜一负 · 返本"
        else -> "庄家赢"
    }
}

internal data class PaiGowState(
    override val balance: Long,
    override val rounds: Long = 0,
    val wager: Long = DEFAULT_TABLE_WAGER,
    val hand: PaiGowHand? = null,
    val selected: Set<Int> = emptySet(),
    val result: PaiGowResult? = null,
) : RoundTableState {
    override val inPlay get() = hand != null && result == null
    val canDeal get() = !inPlay && wager <= balance
    val split get() = hand?.let { PaiGow.split(it.player, selected) }
    val available get() = if (inPlay) balance - wager else balance

    fun setWager(chip: Long): PaiGowState? =
        if (!inPlay && chip in TABLE_WAGERS && chip <= balance) copy(wager = chip) else null

    fun deal(cards: List<Card> = VideoPoker.newDeck()): PaiGowState? {
        if (!canDeal || cards.size < 14 || cards.take(14).toSet().size != 14) return null
        return copy(hand = PaiGowHand(cards.take(7), cards.drop(7).take(7), wager), selected = emptySet(), result = null)
    }

    fun toggle(index: Int): PaiGowState? = when {
        !inPlay || index !in 0..6 -> null
        index in selected -> copy(selected = selected - index)
        selected.size < 2 -> copy(selected = selected + index)
        else -> null
    }

    fun suggest(favorHigh: Boolean = false): PaiGowState? =
        if (inPlay) copy(selected = PaiGow.recommend(checkNotNull(hand).player, favorHigh).lowIndices) else null

    fun clearSplit(): PaiGowState? = if (inPlay && selected.isNotEmpty()) copy(selected = emptySet()) else null

    fun settle(): PaiGowState? {
        if (!inPlay) return null
        val active = checkNotNull(hand)
        val player = split?.takeIf { it.legal } ?: return null
        val next = PaiGowResult(player, PaiGow.recommend(active.dealer), active.wager)
        return copy(balance = balance + next.net, rounds = rounds + 1, result = next)
    }
}
