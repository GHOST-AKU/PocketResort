package app.swiss.baccarat

internal enum class FiveCardKind(val title: String) {
    HIGH_CARD("高牌"), PAIR("一对"), TWO_PAIR("两对"), TRIPS("三条"), STRAIGHT("顺子"),
    FLUSH("同花"), FULL_HOUSE("葫芦"), QUADS("四条"), STRAIGHT_FLUSH("同花顺"),
}

internal data class FiveCardScore(val kind: FiveCardKind, val ranks: List<Int>) : Comparable<FiveCardScore> {
    val title get() = if (kind == FiveCardKind.STRAIGHT_FLUSH && ranks.first() == 14) "皇家同花顺" else kind.title

    override fun compareTo(other: FiveCardScore): Int =
        kind.compareTo(other.kind).takeIf { it != 0 } ?: compareRanks(ranks, other.ranks)
}

internal data class BestFive(val cards: List<Card>, val score: FiveCardScore)

internal enum class ThreeCardKind(val title: String, val pairPlusProfit: Int = 0, val anteBonus: Int = 0) {
    HIGH_CARD("高牌"), PAIR("对子", 1), FLUSH("同花", 3), STRAIGHT("顺子", 5, 1),
    TRIPS("三条", 25, 4), STRAIGHT_FLUSH("同花顺", 35, 5),
}

internal data class ThreeCardScore(val kind: ThreeCardKind, val ranks: List<Int>) : Comparable<ThreeCardScore> {
    val qualifies get() = kind != ThreeCardKind.HIGH_CARD || ranks.first() >= 12

    override fun compareTo(other: ThreeCardScore): Int =
        kind.compareTo(other.kind).takeIf { it != 0 } ?: compareRanks(ranks, other.ranks)
}

internal object PokerHands {
    fun five(cards: List<Card>): FiveCardScore {
        require(cards.size == 5 && cards.toSet().size == 5)
        val ranks = cards.map(::rank).sortedDescending()
        val groups = groups(ranks)
        val straight = straightHigh(ranks)
        val flush = cards.all { it.suit == cards.first().suit }
        val kind = when {
            straight != null && flush -> FiveCardKind.STRAIGHT_FLUSH
            groups[0].value == 4 -> FiveCardKind.QUADS
            groups[0].value == 3 && groups[1].value == 2 -> FiveCardKind.FULL_HOUSE
            flush -> FiveCardKind.FLUSH
            straight != null -> FiveCardKind.STRAIGHT
            groups[0].value == 3 -> FiveCardKind.TRIPS
            groups[0].value == 2 && groups[1].value == 2 -> FiveCardKind.TWO_PAIR
            groups[0].value == 2 -> FiveCardKind.PAIR
            else -> FiveCardKind.HIGH_CARD
        }
        val order = if (straight == null) groups.map { it.key } else listOf(straight)
        return FiveCardScore(kind, order)
    }

    fun best(cards: List<Card>): BestFive {
        val size = cards.size
        require(size in 5..7 && cards.toSet().size == size)
        if (size == 5) return BestFive(cards, five(cards))
        var strongest: BestFive? = null
        for (a in 0..size - 5) for (b in a + 1..size - 4) for (c in b + 1..size - 3) {
            for (d in c + 1..size - 2) for (e in d + 1 until size) {
                val choice = listOf(cards[a], cards[b], cards[c], cards[d], cards[e])
                val score = five(choice)
                if (strongest == null || score > strongest.score) strongest = BestFive(choice, score)
            }
        }
        return checkNotNull(strongest)
    }

    fun three(cards: List<Card>): ThreeCardScore {
        require(cards.size == 3 && cards.toSet().size == 3)
        val ranks = cards.map(::rank).sortedDescending()
        val groups = groups(ranks)
        val straight = straightHigh(ranks)
        val flush = cards.all { it.suit == cards.first().suit }
        val kind = when {
            straight != null && flush -> ThreeCardKind.STRAIGHT_FLUSH
            groups[0].value == 3 -> ThreeCardKind.TRIPS
            straight != null -> ThreeCardKind.STRAIGHT
            flush -> ThreeCardKind.FLUSH
            groups[0].value == 2 -> ThreeCardKind.PAIR
            else -> ThreeCardKind.HIGH_CARD
        }
        val order = if (straight == null) groups.map { it.key } else listOf(straight)
        return ThreeCardScore(kind, order)
    }

    fun rank(card: Card) = if (card.rank == 1) 14 else card.rank

    private fun groups(ranks: List<Int>) =
        ranks.groupingBy { it }.eachCount().entries.sortedWith(
            compareByDescending<Map.Entry<Int, Int>> { it.value }.thenByDescending { it.key },
        )

    private fun straightHigh(ranks: List<Int>): Int? {
        if (ranks.toSet().size != ranks.size) return null
        if (ranks.first() - ranks.last() == ranks.size - 1) return ranks.first()
        if (ranks.first() == 14 && ranks.drop(1) == (ranks.size downTo 2).toList()) return ranks.size
        return null
    }
}

internal fun compareRanks(first: List<Int>, second: List<Int>): Int {
    for (index in 0 until minOf(first.size, second.size)) {
        val order = first[index].compareTo(second[index])
        if (order != 0) return order
    }
    return first.size.compareTo(second.size)
}
