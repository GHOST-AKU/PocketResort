package app.swiss.baccarat

import java.security.SecureRandom
import java.util.Collections

private val random = SecureRandom()
const val INITIAL_BALANCE = 1_000_000L
const val CUT_CARDS = 14
const val RANK_PAIR_ODDS = 165
val CHIP_VALUES = listOf(10, 50, 100, 500)

data class Card(val rank: Int, val suit: Int) {
    val points: Int get() = if (rank < 10) rank else 0
    val label: String get() = rankLabel(rank)
    val symbol: String get() = "♠♥♣♦"[suit].toString()
    val isRed: Boolean get() = suit == 1 || suit == 3

    init {
        require(rank in 1..13 && suit in 0..3)
    }
}

internal fun rankLabel(rank: Int): String = when (rank) {
    1 -> "A"
    11 -> "J"
    12 -> "Q"
    13 -> "K"
    else -> rank.toString()
}

enum class Outcome(val title: String, val english: String) {
    PLAYER("闲", "PLAYER"),
    BANKER("庄", "BANKER"),
    TIE("和", "TIE"),
}

enum class Bet(val title: String, val english: String, val odds: String, val profitPerChip: Int) {
    PLAYER_PAIR("闲对子", "P PAIR", "11:1", 1100),
    PLAYER("闲", "PLAYER", "1:1", 100),
    TIE("和", "TIE", "8:1", 800),
    BANKER("庄", "BANKER", "0.95:1", 95),
    BANKER_PAIR("庄对子", "B PAIR", "11:1", 1100),
}

enum class PairSide(val title: String) { PLAYER("闲"), BANKER("庄") }

data class RankPair(val side: PairSide, val rank: Int) {
    val title: String get() = "${side.title}指定 ${rankLabel(rank)} 对子"

    init {
        require(rank in 1..13)
    }
}

data class Hand(val player: List<Card>, val banker: List<Card>) {
    val playerScore = score(player)
    val bankerScore = score(banker)
    val playerPair = player[0].rank == player[1].rank
    val bankerPair = banker[0].rank == banker[1].rank
    val cardsUsed = player.size + banker.size
    val winner = when {
        playerScore > bankerScore -> Outcome.PLAYER
        bankerScore > playerScore -> Outcome.BANKER
        else -> Outcome.TIE
    }

    fun sequence() = buildList {
        add(player[0])
        add(banker[0])
        add(player[1])
        add(banker[1])
        player.getOrNull(2)?.let(::add)
        banker.getOrNull(2)?.let(::add)
    }
}

private fun score(cards: List<Card>) = cards.sumOf { it.points } % 10

object Baccarat {
    fun newDeck(): List<Card> {
        val cards = buildList {
            repeat(8) {
                for (suit in 0..3) for (rank in 1..13) add(Card(rank, suit))
            }
        }.toMutableList()
        Collections.shuffle(cards, random)
        val burn = 1 + cards.first().rank.coerceAtMost(10)
        return cards.drop(burn)
    }

    fun draw(cards: List<Card>): Hand {
        val player = mutableListOf(cards[0], cards[2])
        val banker = mutableListOf(cards[1], cards[3])
        val playerScore = score(player)
        val bankerScore = score(banker)
        if (playerScore >= 8 || bankerScore >= 8) return Hand(player, banker)

        var next = 4
        val playerThird = if (playerScore <= 5) cards[next++].also(player::add) else null
        val bankerDraws = if (playerThird == null) {
            bankerScore <= 5
        } else {
            val value = playerThird.points
            when (bankerScore) {
                in 0..2 -> true
                3 -> value != 8
                4 -> value in 2..7
                5 -> value in 4..7
                6 -> value in 6..7
                else -> false
            }
        }
        if (bankerDraws) banker.add(cards[next])
        return Hand(player, banker)
    }

    fun payout(hand: Hand, bet: Bet, stake: Int): Long {
        val won = when (bet) {
            Bet.PLAYER_PAIR -> hand.playerPair
            Bet.PLAYER -> hand.winner == Outcome.PLAYER
            Bet.TIE -> hand.winner == Outcome.TIE
            Bet.BANKER -> hand.winner == Outcome.BANKER
            Bet.BANKER_PAIR -> hand.bankerPair
        }
        return when {
            won -> stake.toLong() * bet.profitPerChip
            hand.winner == Outcome.TIE && (bet == Bet.PLAYER || bet == Bet.BANKER) -> 0
            else -> -stake.toLong() * 100L
        }
    }

    fun payout(hand: Hand, bet: RankPair, stake: Int): Long {
        val cards = if (bet.side == PairSide.PLAYER) hand.player else hand.banker
        val matched = cards[0].rank == bet.rank && cards[1].rank == bet.rank
        return stake * 100L * if (matched) RANK_PAIR_ODDS else -1
    }

    fun settle(hand: Hand, bets: Map<Bet, Int>, rankPairs: Map<RankPair, Int> = emptyMap()): Long =
        bets.entries.sumOf { payout(hand, it.key, it.value) } +
            rankPairs.entries.sumOf { payout(hand, it.key, it.value) }
}

data class Round(
    val shoe: Int,
    val number: Int,
    val hand: Hand,
    val bets: Map<Bet, Int>,
    val net: Long,
    val rankPairs: Map<RankPair, Int> = emptyMap(),
) {
    val staked: Int get() = bets.values.sum() + rankPairs.values.sum()
}

data class GameState(
    val availableBank: Long = INITIAL_BALANCE,
    val shoe: List<Card> = Baccarat.newDeck(),
    val history: List<Round> = emptyList(),
    val pending: Map<Bet, Int> = emptyMap(),
    val shoeNumber: Int = 1,
    val showingResult: Boolean = false,
    val pendingRankPairs: Map<RankPair, Int> = emptyMap(),
) {
    val staked: Int get() = pending.values.sum() + pendingRankPairs.values.sum()
    val available: Long get() = availableBank - staked * 100L
    val last: Round? get() = history.lastOrNull()
    val shoeHistory: List<Round> get() = history.takeLastWhile { it.shoe == shoeNumber }
    val needsShoe: Boolean get() = shoe.size <= CUT_CARDS

    fun place(bet: Bet, stake: Int): GameState? {
        if (!canStake(stake)) return null
        return copy(pending = pending + (bet to ((pending[bet] ?: 0) + stake)), showingResult = false)
    }

    fun place(bet: RankPair, stake: Int): GameState? {
        if (!canStake(stake)) return null
        val updated = pendingRankPairs + (bet to ((pendingRankPairs[bet] ?: 0) + stake))
        return copy(pendingRankPairs = updated, showingResult = false)
    }

    private fun canStake(stake: Int) = !needsShoe && stake in 1..(Int.MAX_VALUE - staked) && stake * 100L <= available

    fun clearWagers() = copy(pending = emptyMap(), pendingRankPairs = emptyMap())

    fun repeat(): GameState? {
        val previous = last ?: return null
        if (needsShoe || previous.staked == 0 || previous.staked * 100L > availableBank) return null
        return copy(pending = previous.bets, pendingRankPairs = previous.rankPairs, showingResult = false)
    }

    fun deal(): GameState? {
        if (needsShoe || showingResult) return null
        val hand = Baccarat.draw(shoe)
        val net = Baccarat.settle(hand, pending, pendingRankPairs)
        val number = if (last?.shoe == shoeNumber) last!!.number + 1 else 1
        return copy(
            availableBank = availableBank + net,
            shoe = shoe.drop(hand.cardsUsed),
            history = history + Round(shoeNumber, number, hand, pending, net, pendingRankPairs),
            pending = emptyMap(),
            pendingRankPairs = emptyMap(),
            showingResult = true,
        )
    }

    fun newShoe() = copy(
        shoe = Baccarat.newDeck(),
        pending = emptyMap(),
        pendingRankPairs = emptyMap(),
        shoeNumber = shoeNumber + 1,
        showingResult = false,
    )
}

data class RoadMark(
    val column: Int,
    val row: Int,
    val color: Outcome,
    val ties: Int = 0,
    val playerPair: Boolean = false,
    val bankerPair: Boolean = false,
)

object Roads {
    const val ROWS = 6

    fun big(rounds: List<Round>): List<RoadMark> {
        val marks = mutableListOf<RoadMark>()
        val positions = Positions()
        var leadingTies = 0
        for (round in rounds) {
            val hand = round.hand
            if (hand.winner == Outcome.TIE) {
                if (marks.isEmpty()) {
                    leadingTies++
                } else {
                    val last = marks.last()
                    marks[marks.lastIndex] = last.copy(ties = last.ties + 1)
                }
                continue
            }
            val mark = positions.place(hand.winner)
            marks.add(mark.copy(ties = leadingTies, playerPair = hand.playerPair, bankerPair = hand.bankerPair))
            leadingTies = 0
        }
        if (leadingTies > 0) return listOf(RoadMark(0, 0, Outcome.TIE, leadingTies))
        return marks
    }

    fun derived(rounds: List<Round>, offset: Int): List<RoadMark> {
        val positions = Positions()
        val marks = mutableListOf<RoadMark>()
        val lengths = mutableListOf<Int>()
        var previous: Outcome? = null
        for (round in rounds) {
            val outcome = round.hand.winner
            if (outcome == Outcome.TIE) continue
            if (outcome != previous) {
                lengths.add(0)
                previous = outcome
            }
            val column = lengths.lastIndex
            val row = lengths[column]
            val red = when {
                row == 0 && column > offset ->
                    lengths[column - 1] == lengths[column - 1 - offset]
                row > 0 && column >= offset ->
                    lengths[column - offset] != row
                else -> null
            }
            if (red != null) marks.add(positions.place(if (red) Outcome.BANKER else Outcome.PLAYER))
            lengths[column]++
        }
        return marks
    }

    private class Positions {
        private val occupied = mutableSetOf<Pair<Int, Int>>()
        private var runStart = -1
        private var column = 0
        private var row = 0
        private var last: Outcome? = null
        private var turnsRight = false

        fun place(color: Outcome): RoadMark {
            if (last != color) {
                do {
                    runStart++
                } while (runStart to 0 in occupied)
                column = runStart
                row = 0
                turnsRight = false
                last = color
            } else if (!turnsRight && row + 1 < ROWS && column to (row + 1) !in occupied) {
                row++
            } else {
                turnsRight = true
                do {
                    column++
                } while (column to row in occupied)
            }
            occupied.add(column to row)
            return RoadMark(column, row, color)
        }
    }
}
