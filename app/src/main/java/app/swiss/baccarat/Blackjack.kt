package app.swiss.baccarat

import java.security.SecureRandom
import java.util.Collections

internal enum class BlackjackPhase { BET, INSURANCE, PLAY, RESULT }

internal enum class BlackjackAction { INSURE, DECLINE_INSURANCE, HIT, STAND, DOUBLE, SPLIT, SURRENDER }

internal enum class BlackjackStatus { ACTIVE, STAND, BUST, SURRENDER, BLACKJACK, WIN, LOSE, PUSH }

internal data class BlackjackScore(val total: Int, val soft: Boolean)

internal object Blackjack {
    private val random = SecureRandom()
    const val CUT_CARDS = 78
    const val ONE_CHIP = 100L

    fun newShoe(): List<Card> = buildList {
        repeat(6) {
            for (suit in 0..3) for (rank in 1..13) add(Card(rank, suit))
        }
    }.toMutableList().apply { Collections.shuffle(this, random) }

    fun score(cards: List<Card>): BlackjackScore {
        val low = cards.sumOf { it.blackjackValue }
        val soft = low <= 11 && cards.any { it.rank == 1 }
        return BlackjackScore(if (soft) low + 10 else low, soft)
    }

    fun hasNatural(cards: List<Card>) = cards.size == 2 && score(cards).total == 21
}

private val Card.blackjackValue: Int get() = rank.coerceAtMost(10)

internal data class BlackjackHand(
    val cards: List<Card>,
    val wager: Long,
    val fromSplit: Boolean = false,
    val status: BlackjackStatus = BlackjackStatus.ACTIVE,
) {
    val score: BlackjackScore get() = Blackjack.score(cards)
    val natural: Boolean get() = !fromSplit && Blackjack.hasNatural(cards)
    val splitAce: Boolean get() = fromSplit && cards.first().rank == 1
    val pair: Boolean get() = cards.size == 2 && cards[0].blackjackValue == cards[1].blackjackValue

    val returned: Long
        get() = when (status) {
            BlackjackStatus.BLACKJACK -> wager * 5 / 2
            BlackjackStatus.WIN -> wager * 2
            BlackjackStatus.PUSH -> wager
            BlackjackStatus.SURRENDER -> wager / 2
            else -> 0L
        }
}

internal data class BlackjackState(
    val shoe: List<Card> = Blackjack.newShoe(),
    val balance: Long = INITIAL_BALANCE,
    val pending: Long = 0L,
    val lastBet: Long = 0L,
    val shoeNumber: Int = 1,
    val roundNumber: Int = 0,
    val phase: BlackjackPhase = BlackjackPhase.BET,
    val dealer: List<Card> = emptyList(),
    val hands: List<BlackjackHand> = emptyList(),
    val activeHand: Int = 0,
    val insuranceBet: Long = 0L,
    val insuranceReturn: Long = 0L,
    val roundStartBalance: Long = 0L,
    val history: List<BlackjackRoundRecord> = emptyList(),
) {
    val available: Long get() = balance - pending
    val insurancePrice: Long get() = lastBet / 2
    val net: Long get() = if (phase == BlackjackPhase.RESULT) balance - roundStartBalance else 0L

    fun recordSettlement(): BlackjackState {
        if (phase != BlackjackPhase.RESULT || hands.isEmpty() || (history.lastOrNull()?.number ?: 0) >= roundNumber) return this
        val record = BlackjackRoundRecord(roundNumber, roundStartBalance, balance, hands.map {
            BlackjackHandRecord(it.score.total, it.status)
        })
        return copy(history = history + record)
    }

    fun place(chips: Int): BlackjackState? {
        val stake = chips * Blackjack.ONE_CHIP
        return if (phase == BlackjackPhase.BET && stake in 1..available) copy(pending = pending + stake) else null
    }

    fun clearBet() = copy(pending = 0L).takeIf { phase == BlackjackPhase.BET && pending > 0L }

    fun repeatBet() = copy(pending = lastBet).takeIf { phase == BlackjackPhase.BET && lastBet in 1..balance }

    fun nextRound() = copy(
        phase = BlackjackPhase.BET,
        dealer = emptyList(),
        hands = emptyList(),
        activeHand = 0,
        insuranceBet = 0L,
        insuranceReturn = 0L,
        roundStartBalance = 0L,
    ).takeIf { phase == BlackjackPhase.RESULT }

    fun deal(): BlackjackState? {
        if (phase != BlackjackPhase.BET || pending <= 0L) return null
        val shuffle = shoe.size < Blackjack.CUT_CARDS
        val cards = if (shuffle) Blackjack.newShoe() else shoe
        val next = copy(
            shoe = cards.drop(4),
            balance = available,
            pending = 0L,
            lastBet = pending,
            shoeNumber = if (shuffle) shoeNumber + 1 else shoeNumber,
            roundNumber = roundNumber + 1,
            phase = BlackjackPhase.PLAY,
            dealer = listOf(cards[1], cards[3]),
            hands = listOf(BlackjackHand(listOf(cards[0], cards[2]), pending)),
            roundStartBalance = balance,
        )
        return if (next.dealer.first().rank == 1) next.copy(phase = BlackjackPhase.INSURANCE) else next.peek()
    }

    fun can(action: BlackjackAction): Boolean {
        if (phase == BlackjackPhase.INSURANCE) {
            return action == BlackjackAction.DECLINE_INSURANCE ||
                (action == BlackjackAction.INSURE && balance >= insurancePrice)
        }
        if (phase != BlackjackPhase.PLAY) return false
        val hand = hands[activeHand]
        return when (action) {
            BlackjackAction.HIT, BlackjackAction.STAND -> true
            BlackjackAction.DOUBLE -> hand.cards.size == 2 && balance >= hand.wager
            BlackjackAction.SPLIT -> hand.pair && hands.size < 4 && balance >= hand.wager
            BlackjackAction.SURRENDER -> !hand.fromSplit && hand.cards.size == 2
            BlackjackAction.INSURE, BlackjackAction.DECLINE_INSURANCE -> false
        }
    }

    fun play(action: BlackjackAction): BlackjackState? {
        if (!can(action)) return null
        return when (action) {
            BlackjackAction.INSURE -> copy(balance = balance - insurancePrice, insuranceBet = insurancePrice).peek()
            BlackjackAction.DECLINE_INSURANCE -> peek()
            BlackjackAction.HIT -> draw()
            BlackjackAction.STAND -> replace(hands[activeHand].copy(status = BlackjackStatus.STAND)).advance()
            BlackjackAction.DOUBLE -> {
                val hand = hands[activeHand]
                copy(balance = balance - hand.wager).draw(double = true)
            }
            BlackjackAction.SURRENDER -> replace(hands[activeHand].copy(status = BlackjackStatus.SURRENDER)).advance()
            BlackjackAction.SPLIT -> split()
        }
    }

    private fun peek(): BlackjackState = when {
        Blackjack.hasNatural(dealer) || hands.single().natural -> settle()
        else -> copy(phase = BlackjackPhase.PLAY)
    }

    private fun draw(double: Boolean = false): BlackjackState {
        val hand = hands[activeHand]
        val drawn = hand.copy(cards = hand.cards + shoe.first(), wager = if (double) hand.wager * 2 else hand.wager)
        val status = when {
            drawn.score.total > 21 -> BlackjackStatus.BUST
            drawn.score.total == 21 || double || hand.splitAce -> BlackjackStatus.STAND
            else -> BlackjackStatus.ACTIVE
        }
        val next = copy(shoe = shoe.drop(1)).replace(drawn.copy(status = status))
        return if (status == BlackjackStatus.ACTIVE) next else next.advance()
    }

    private fun split(): BlackjackState {
        val hand = hands[activeHand]
        val split = hands.toMutableList().apply {
            this[activeHand] = BlackjackHand(listOf(hand.cards[0]), hand.wager, fromSplit = true)
            add(activeHand + 1, BlackjackHand(listOf(hand.cards[1]), hand.wager, fromSplit = true))
        }
        return copy(balance = balance - hand.wager, hands = split).draw()
    }

    private fun replace(hand: BlackjackHand): BlackjackState = copy(hands = hands.toMutableList().apply {
        this[activeHand] = hand
    })

    private fun advance(): BlackjackState {
        val next = activeHand + 1
        // Each split hand receives its next card when it becomes the current hand.
        return if (next in hands.indices) copy(activeHand = next).draw() else settle()
    }

    private fun settle(): BlackjackState {
        val dealerNatural = Blackjack.hasNatural(dealer)
        val dealerCards = dealer.toMutableList()
        var drawn = 0
        if (!dealerNatural && hands.any { it.status == BlackjackStatus.STAND && !it.natural }) {
            while (Blackjack.score(dealerCards).total < 17) dealerCards.add(shoe[drawn++])
        }
        val dealerTotal = Blackjack.score(dealerCards).total
        val resolved = hands.map { hand ->
            val status = when {
                hand.status == BlackjackStatus.BUST || hand.status == BlackjackStatus.SURRENDER -> hand.status
                dealerNatural && hand.natural -> BlackjackStatus.PUSH
                dealerNatural -> BlackjackStatus.LOSE
                hand.natural -> BlackjackStatus.BLACKJACK
                dealerTotal > 21 || hand.score.total > dealerTotal -> BlackjackStatus.WIN
                hand.score.total == dealerTotal -> BlackjackStatus.PUSH
                else -> BlackjackStatus.LOSE
            }
            hand.copy(status = status)
        }
        val insurance = if (dealerNatural) insuranceBet * 3 else 0L
        return copy(
            shoe = shoe.drop(drawn),
            balance = balance + resolved.sumOf { it.returned } + insurance,
            phase = BlackjackPhase.RESULT,
            dealer = dealerCards,
            hands = resolved,
            insuranceReturn = insurance,
        ).recordSettlement()
    }
}
