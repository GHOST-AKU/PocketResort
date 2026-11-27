package app.swiss.baccarat

import java.security.SecureRandom
import java.util.Collections

private const val HAND_SIZE = 5
private const val DECK_SIZE = 52

internal val VIDEO_POKER_WAGERS = listOf(1, 5, 10, 25, 100)

internal enum class VideoPokerRank(val title: String, val multiplier: Int) {
    ROYAL_FLUSH("皇家同花顺", 250),
    STRAIGHT_FLUSH("同花顺", 50),
    FOUR_OF_A_KIND("四条", 25),
    FULL_HOUSE("葫芦", 9),
    FLUSH("同花", 6),
    STRAIGHT("顺子", 4),
    THREE_OF_A_KIND("三条", 3),
    TWO_PAIR("两对", 2),
    JACKS_OR_BETTER("J 或以上对子", 1),
    NO_WIN("未中奖", 0),
}

internal object VideoPoker {
    private val random = SecureRandom()

    fun newDeck(): List<Card> = buildList {
        for (suit in 0..3) for (rank in 1..13) add(Card(rank, suit))
    }.toMutableList().also { Collections.shuffle(it, random) }

    fun evaluate(cards: List<Card>): VideoPokerRank {
        require(cards.size == HAND_SIZE && cards.toSet().size == HAND_SIZE)
        val rankCounts = cards.groupingBy(Card::rank).eachCount()
        val ranks = rankCounts.keys.sorted()
        val royalRanks = ranks == listOf(1, 10, 11, 12, 13)
        val straight = ranks.size == HAND_SIZE && (ranks.last() - ranks.first() == 4 || royalRanks)
        val flush = cards.all { it.suit == cards.first().suit }
        val groups = rankCounts.values.sortedDescending()
        val pairs = rankCounts.filterValues { it == 2 }.keys

        return when {
            royalRanks && flush -> VideoPokerRank.ROYAL_FLUSH
            straight && flush -> VideoPokerRank.STRAIGHT_FLUSH
            groups.first() == 4 -> VideoPokerRank.FOUR_OF_A_KIND
            groups == listOf(3, 2) -> VideoPokerRank.FULL_HOUSE
            flush -> VideoPokerRank.FLUSH
            straight -> VideoPokerRank.STRAIGHT
            groups.first() == 3 -> VideoPokerRank.THREE_OF_A_KIND
            pairs.size == 2 -> VideoPokerRank.TWO_PAIR
            pairs.any { it == 1 || it >= 11 } -> VideoPokerRank.JACKS_OR_BETTER
            else -> VideoPokerRank.NO_WIN
        }
    }
}

internal data class VideoPokerRound(
    val cards: List<Card>,
    val wager: Int,
    val holdMask: Int,
    val drawPile: List<Card>,
) {
    init {
        require(cards.size == HAND_SIZE)
        require(wager in VIDEO_POKER_WAGERS && holdMask in 0 until (1 shl HAND_SIZE))
        require(drawPile.isEmpty() || drawPile.size == DECK_SIZE - HAND_SIZE)
        require((cards + drawPile).toSet().size == cards.size + drawPile.size)
    }

    val inPlay get() = drawPile.isNotEmpty()
    val heldCount get() = Integer.bitCount(holdMask)
    val rank = if (inPlay) null else VideoPoker.evaluate(cards)
    val returned get() = rank?.let { wager.toLong() * it.multiplier }

    fun isHeld(position: Int) = holdMask and (1 shl position) != 0
}

internal data class VideoPokerState(
    val balance: Long = 10_000L,
    val wager: Int = 10,
    val round: VideoPokerRound? = null,
) {
    init {
        require(balance >= 0 && wager in VIDEO_POKER_WAGERS)
        require(round?.inPlay != true || wager == round.wager)
    }

    val inPlay get() = round?.inPlay == true
    val canDeal get() = !inPlay && wager <= balance

    fun selectWager(wager: Int): VideoPokerState? =
        if (!inPlay && wager in VIDEO_POKER_WAGERS && wager <= balance) copy(wager = wager) else null

    fun deal(): VideoPokerState? = if (canDeal) deal(VideoPoker.newDeck()) else null

    fun deal(deck: List<Card>): VideoPokerState? {
        if (!canDeal) return null
        require(deck.size == DECK_SIZE)
        return copy(
            balance = balance - wager,
            round = VideoPokerRound(deck.take(HAND_SIZE), wager, 0, deck.drop(HAND_SIZE)),
        )
    }

    fun toggleHold(position: Int): VideoPokerState? {
        val active = round ?: return null
        if (!active.inPlay || position !in active.cards.indices) return null
        return copy(round = active.copy(holdMask = active.holdMask xor (1 shl position)))
    }

    fun draw(): VideoPokerState? {
        val active = round ?: return null
        if (!active.inPlay) return null
        val draw = active.drawPile.iterator()
        val finalCards = active.cards.mapIndexed { position, card ->
            if (active.isHeld(position)) card else draw.next()
        }
        val result = active.copy(cards = finalCards, drawPile = emptyList())
        return copy(balance = balance + checkNotNull(result.returned), round = result)
    }
}
