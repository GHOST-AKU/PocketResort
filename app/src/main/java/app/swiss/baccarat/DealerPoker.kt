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

internal enum class ThreePokerComparison(val title: String, val anteMultiplier: Int, val playMultiplier: Int) {
    NOT_QUALIFIED("庄家未达 Q 高", 1, 0),
    PLAYER_WINS("玩家胜", 1, 1),
    TIE("平手 · 返本", 0, 0),
    DEALER_WINS("庄家胜", -1, -1);

    fun settlement(ante: Long, pairPlus: Long, kind: ThreeCardKind) = ThreePokerResult(
        title, false, ante * anteMultiplier, ante * playMultiplier,
        kind.pairPlusNet(pairPlus), ante * kind.anteBonus,
    )
}

private fun ThreeCardKind.pairPlusNet(wager: Long) =
    wager * if (pairPlusProfit == 0) -1 else pairPlusProfit

internal object ThreePokerRules {
    private val deck = (0..3).flatMap { suit -> (1..13).map { rank -> Card(rank, suit) } }

    fun compare(player: ThreeCardScore, dealer: ThreeCardScore): ThreePokerComparison = when {
        !dealer.qualifies -> ThreePokerComparison.NOT_QUALIFIED
        player > dealer -> ThreePokerComparison.PLAYER_WINS
        player < dealer -> ThreePokerComparison.DEALER_WINS
        else -> ThreePokerComparison.TIE
    }

    fun dealerCounts(playerCards: List<Card>): Map<ThreePokerComparison, Int> {
        val player = PokerHands.three(playerCards)
        val remaining = deck.filterNot { it in playerCards }
        val counts = IntArray(ThreePokerComparison.entries.size)
        for (first in 0 until remaining.size - 2) {
            if (Thread.currentThread().isInterrupted) throw InterruptedException()
            for (second in first + 1 until remaining.lastIndex) {
                for (third in second + 1 until remaining.size) {
                    val dealer = PokerHands.three(listOf(remaining[first], remaining[second], remaining[third]))
                    counts[compare(player, dealer).ordinal]++
                }
            }
        }
        return ThreePokerComparison.entries.associateWith { counts[it.ordinal] }
    }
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
        if (ante == 0L) return complete(ThreePokerResult("对子副注结算", false, 0, 0, player.kind.pairPlusNet(pairPlus), 0))
        return complete(ThreePokerRules.compare(player, active.dealerScore).settlement(ante, pairPlus, player.kind))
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

    fun legalSplits(cards: List<Card>): List<PaiSplit> = buildList {
        require(cards.size == 7 && cards.toSet().size == 7)
        for (first in cards.indices) for (second in first + 1 until cards.size) {
            val choice = checkNotNull(split(cards, setOf(first, second)))
            if (choice.legal) add(choice)
        }
    }

    fun bestSplit(splits: List<PaiSplit>, favorHigh: Boolean = false): PaiSplit =
        splits.maxWith { first, second ->
            val low = first.lowScore.compareTo(second.lowScore)
            val high = first.highScore.compareTo(second.highScore)
            if (favorHigh) high.takeIf { it != 0 } ?: low else low.takeIf { it != 0 } ?: high
        }

    fun recommend(cards: List<Card>, favorHigh: Boolean = false): PaiSplit = bestSplit(legalSplits(cards), favorHigh)
}

internal data class PaiGowHand(val player: List<Card>, val dealer: List<Card>, val wager: Long) {
    val legalChoices by lazy { PaiGow.legalSplits(player) }
}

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
        if (inPlay) copy(selected = PaiGow.bestSplit(checkNotNull(hand).legalChoices, favorHigh).lowIndices) else null

    fun useSplit(selection: Set<Int>): PaiGowState? {
        val active = hand?.takeIf { inPlay } ?: return null
        return active.legalChoices.firstOrNull { it.lowIndices == selection }?.let { copy(selected = it.lowIndices) }
    }

    fun clearSplit(): PaiGowState? = if (inPlay && selected.isNotEmpty()) copy(selected = emptySet()) else null

    fun settle(): PaiGowState? {
        if (!inPlay) return null
        val active = checkNotNull(hand)
        val player = split?.takeIf { it.legal } ?: return null
        val next = PaiGowResult(player, PaiGow.recommend(active.dealer), active.wager)
        return copy(balance = balance + next.net, rounds = rounds + 1, result = next)
    }
}
