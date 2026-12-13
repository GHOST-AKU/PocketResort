package app.swiss.baccarat

internal enum class HoldemSeat(val title: String) {
    PLAYER("玩家"), BOT("电脑");
    val other get() = if (this == PLAYER) BOT else PLAYER
}

internal enum class HoldemStreet(val title: String, val cards: Int, val step: Long) {
    PREFLOP("翻牌前", 0, 200L), FLOP("翻牌", 3, 200L), TURN("转牌", 4, 400L), RIVER("河牌", 5, 400L),
}

internal enum class HoldemMove(val title: String) {
    CHECK("过牌"), CALL("跟注"), BET("下注"), RAISE("加注"), ALL_IN("全下"), FOLD("弃牌"),
}

internal enum class HoldemStyle(val title: String) {
    TIGHT("谨慎"), BALANCED("均衡"), AGGRESSIVE("主动"),
}

internal data class HoldemAction(val street: HoldemStreet, val seat: HoldemSeat, val move: HoldemMove, val amount: Long)

internal data class HoldemStakes(val player: Long = 0, val bot: Long = 0) {
    val sum get() = player + bot
    val maximum get() = maxOf(player, bot)
    operator fun get(seat: HoldemSeat) = if (seat == HoldemSeat.PLAYER) player else bot
    fun add(seat: HoldemSeat, amount: Long) =
        if (seat == HoldemSeat.PLAYER) copy(player = player + amount) else copy(bot = bot + amount)
}

internal data class HoldemResult(
    val winner: HoldemSeat?,
    val net: Long,
    val playerBest: BestFive? = null,
    val botBest: BestFive? = null,
    val folded: HoldemSeat? = null,
) {
    val title get() = when (winner) {
        HoldemSeat.PLAYER -> "玩家赢"
        HoldemSeat.BOT -> "电脑赢"
        null -> "平分底池"
    }
}

internal data class HoldemDecision(
    val hole: List<Card>,
    val board: List<Card>,
    val due: Long,
    val remaining: Long,
    val pot: Long,
    val legal: Set<HoldemMove>,
)

internal data class HoldemHand(
    val button: HoldemSeat,
    val stack: Long,
    val player: List<Card>,
    val bot: List<Card>,
    private val fullBoard: List<Card>,
    val turn: HoldemSeat,
    val street: HoldemStreet = HoldemStreet.PREFLOP,
    val invested: HoldemStakes = HoldemStakes().add(button, 100L).add(button.other, 200L),
    val streetInvested: HoldemStakes = invested,
    val actions: Set<HoldemSeat> = emptySet(),
    val bets: Int = 1,
    val log: List<HoldemAction> = emptyList(),
    val result: HoldemResult? = null,
) {
    val board get() = fullBoard.take(if (result?.playerBest != null) 5 else street.cards)
    val due get() = streetInvested.maximum - streetInvested[turn]
    val remaining get() = stack - invested[turn]
    val legal: Set<HoldemMove>
        get() {
            if (result != null) return emptySet()
            return buildSet {
                if (due == 0L) {
                    add(HoldemMove.CHECK)
                } else {
                    add(HoldemMove.FOLD)
                    add(if (remaining <= due) HoldemMove.ALL_IN else HoldemMove.CALL)
                }
                if (bets < MAX_BETS && remaining > due && invested[turn.other] < stack) {
                    if (remaining <= due + street.step) add(HoldemMove.ALL_IN)
                    else add(if (streetInvested.maximum == 0L) HoldemMove.BET else HoldemMove.RAISE)
                }
            }
        }

    fun amount(move: HoldemMove): Long = when (move) {
        HoldemMove.BET, HoldemMove.RAISE -> due + street.step
        HoldemMove.CALL -> due
        HoldemMove.ALL_IN -> remaining
        else -> 0L
    }

    fun opponentView(): HoldemDecision = HoldemDecision(bot, board, due, remaining, invested.sum, legal)

    fun act(move: HoldemMove): HoldemHand? {
        if (move !in legal) return null
        val amount = amount(move)
        val history = log + HoldemAction(street, turn, move, amount)
        if (move == HoldemMove.FOLD) {
            val matched = minOf(invested.player, invested.bot)
            val won = turn.other
            return copy(log = history, result = HoldemResult(
                won, if (won == HoldemSeat.PLAYER) matched else -matched, folded = turn,
            ))
        }

        val nextStakes = streetInvested.add(turn, amount)
        val nextTotal = invested.add(turn, amount)
        val raised = nextStakes.maximum > streetInvested.maximum
        val acted = if (raised) setOf(turn) else actions + turn
        val next = copy(
            turn = turn.other,
            invested = nextTotal,
            streetInvested = nextStakes,
            actions = acted,
            bets = bets + if (raised) 1 else 0,
            log = history,
        )

        if (nextStakes.player != nextStakes.bot) return next
        if (nextTotal.player == stack || nextTotal.bot == stack) return next.showdown()
        if (acted.size < 2) return next
        if (street == HoldemStreet.RIVER) return next.showdown()
        return next.copy(
            street = HoldemStreet.entries[street.ordinal + 1],
            turn = button.other, streetInvested = HoldemStakes(), actions = emptySet(), bets = 0,
        )
    }

    private fun showdown(): HoldemHand {
        val playerHand = PokerHands.best(player + fullBoard)
        val botHand = PokerHands.best(bot + fullBoard)
        val order = playerHand.score.compareTo(botHand.score)
        val winner = when {
            order > 0 -> HoldemSeat.PLAYER
            order < 0 -> HoldemSeat.BOT
            else -> null
        }
        val delta = order.coerceIn(-1, 1) * minOf(invested.player, invested.bot)
        return copy(result = HoldemResult(winner, delta, playerHand, botHand))
    }

    companion object {
        private const val MAX_BETS = 4
    }
}

internal object HoldemOpponent {
    fun choose(view: HoldemDecision, next: (Int) -> Int = NumberDraw::nextInt) = choose(view, HoldemStyle.BALANCED, next)

    fun choose(view: HoldemDecision, style: HoldemStyle, next: (Int) -> Int = NumberDraw::nextInt): HoldemMove {
        val aggression = if (view.board.isEmpty()) {
            val ranks = view.hole.map(PokerHands::rank)
            when {
                ranks[0] == ranks[1] -> 80
                ranks.min() >= 10 -> 63
                ranks.max() >= 13 -> 45
                else -> 17
            }
        } else {
            when (PokerHands.best(view.hole + view.board).score.kind) {
                FiveCardKind.HIGH_CARD -> 18
                FiveCardKind.PAIR -> 48
                FiveCardKind.TWO_PAIR -> 70
                else -> 92
            }
        }
        val roll = next(100)
        val betting = when {
            HoldemMove.RAISE in view.legal -> HoldemMove.RAISE
            HoldemMove.BET in view.legal -> HoldemMove.BET
            HoldemMove.ALL_IN in view.legal && view.remaining > view.due -> HoldemMove.ALL_IN
            else -> null
        }
        val bettingChance = when (style) {
            HoldemStyle.TIGHT -> aggression / 3
            HoldemStyle.BALANCED -> aggression / 2
            HoldemStyle.AGGRESSIVE -> (aggression / 2 + 17).coerceAtMost(95)
        }
        if (betting != null && roll < bettingChance) return betting
        if (HoldemMove.CHECK in view.legal) return HoldemMove.CHECK
        val price = (100 * view.due / (view.pot + view.due)).toInt()
        val callBias = when (style) {
            HoldemStyle.TIGHT -> 34
            HoldemStyle.BALANCED -> 48
            HoldemStyle.AGGRESSIVE -> 61
        }
        if (roll > (aggression + callBias - price).coerceIn(15, 98)) return HoldemMove.FOLD
        return if (HoldemMove.CALL in view.legal) HoldemMove.CALL else HoldemMove.ALL_IN
    }
}

internal data class HoldemState(
    override val balance: Long,
    override val rounds: Long = 0,
    val nextButton: HoldemSeat = HoldemSeat.PLAYER,
    val hand: HoldemHand? = null,
    val style: HoldemStyle = HoldemStyle.BALANCED,
) : RoundTableState {
    override val inPlay get() = hand != null && hand.result == null
    val canDeal get() = !inPlay && balance >= 200L
    val available get() = if (inPlay) balance - checkNotNull(hand).invested.player else balance

    fun chooseStyle(value: HoldemStyle): HoldemState? = if (!inPlay) copy(style = value) else null

    fun deal(cards: List<Card> = VideoPoker.newDeck()): HoldemState? {
        if (!canDeal || cards.size < 12 || cards.take(12).toSet().size != 12) return null
        val button = listOf(cards[1], cards[3])
        val other = listOf(cards[0], cards[2])
        val stack = minOf(balance / CENTS_PER_CHIP, 40L) * CENTS_PER_CHIP
        return copy(
            nextButton = nextButton.other,
            hand = HoldemHand(nextButton, stack,
                if (nextButton == HoldemSeat.PLAYER) button else other,
                if (nextButton == HoldemSeat.BOT) button else other,
                listOf(cards[5], cards[6], cards[7], cards[9], cards[11]), nextButton),
        )
    }

    fun act(seat: HoldemSeat, move: HoldemMove): HoldemState? {
        val active = hand?.takeIf { it.turn == seat } ?: return null
        val after = active.act(move) ?: return null
        val net = after.result?.net ?: return copy(hand = after)
        return copy(balance = balance + net, rounds = rounds + 1, hand = after)
    }
}
