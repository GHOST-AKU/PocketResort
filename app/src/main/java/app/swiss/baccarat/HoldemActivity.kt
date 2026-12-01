package app.swiss.baccarat

import android.os.Handler
import android.os.Looper
import android.view.View
import app.swiss.baccarat.table.Palette

internal class HoldemActivity : PocketTableActivity<HoldemState>() {
    override val titleText = "单挑德州扑克"
    override val englishTitle = "HEADS-UP HOLD’EM"
    override val rulesText = "与电脑进行固定限注单挑。按钮位下小盲 1，另一方下大盲 2。按钮位在翻牌前先行动，之后后行动。" +
        "翻牌前与翻牌步长 2 筹码，转牌与河牌步长 4 筹码，每轮至多一注三加。双方起手有效筹码上限相同，最多 40 筹码。" +
        "摊牌取底牌与公共牌中最强的五张，同点数平分底池。未匹配的筹码退回。"
    override fun initial(balance: Long) = HoldemState(balance)
    override fun available(state: HoldemState) = state.available

    private val handler = Handler(Looper.getMainLooper())
    private var foreground = false
    private val opponent = Runnable {
        val hand = game.hand
        if (foreground && game.inPlay && hand?.turn == HoldemSeat.BOT) {
            advance(game.act(HoldemSeat.BOT, HoldemOpponent.choose(hand.opponentView())))
        }
    }

    override fun onResume() {
        super.onResume()
        foreground = !isFinishing
        scheduleOpponent()
    }

    override fun onPause() {
        foreground = false
        handler.removeCallbacks(opponent)
        super.onPause()
    }

    private fun scheduleOpponent() {
        handler.removeCallbacks(opponent)
        if (foreground && game.inPlay && game.hand?.turn == HoldemSeat.BOT) handler.postDelayed(opponent, 480)
    }

    private fun advance(next: HoldemState?) {
        if (apply(next, showTop = true)) scheduleOpponent()
    }

    override fun UiKit.playArea() = column().apply {
        setBackgroundColor(Palette.panel)
        val hand = game.hand
        val result = hand?.result
        val board = hand?.board.orEmpty()
        val height = if (metrics.short) 61 else 80
        val botCards = if (result?.botBest != null) hand.bot else List(2) { null }
        val playerCards = hand?.player ?: List(2) { null }

        put(pokerSection("电脑", seatDetail(hand, HoldemSeat.BOT),
            pokerCards(botCards, height, marked = used(botCards, result?.botBest))))
        put(pokerSection("公共牌", if (result?.playerBest != null) "摊牌" else hand?.street?.title ?: "等待发牌",
            pokerCards(List(5) { board.getOrNull(it) }, height + 3, marked = used(board, result?.playerBest))))
        put(pokerSection("你的底牌", seatDetail(hand, HoldemSeat.PLAYER),
            pokerCards(playerCards, height, marked = used(playerCards, result?.playerBest))))
        if (result != null) put(resultRow(result.title, result.net))
        else put(tableNote(hand?.let { "${it.turn.title}行动" } ?: "盲注 1 / 2。两席轮流担任按钮位。"))
    }

    private fun seatDetail(hand: HoldemHand?, seat: HoldemSeat) = when {
        hand == null -> ""
        hand.result?.playerBest != null -> {
            val best = if (seat == HoldemSeat.PLAYER) hand.result.playerBest else hand.result.botBest
            best?.score?.title.orEmpty()
        }
        hand.button == seat -> "按钮 · 小盲"
        else -> "大盲"
    }

    private fun used(cards: List<Card?>, best: BestFive?): Set<Int> =
        cards.indices.filter { cards[it] in best?.cards.orEmpty() }.toSet()

    override fun UiKit.sideArea() = column().apply {
        val hand = game.hand
        put(tableTitle("底池与行动", "固定限注"))
        if (hand == null) {
            put(infoRow("小盲 / 大盲", "1 / 2"))
            put(infoRow("每席上限", "40 筹码"))
            put(tableNote("按钮位在翻牌前先行动，其后轮到大盲先行动。"))
        } else {
            put(infoRow("本手底池", amount(hand.invested.sum)))
            put(infoRow("玩家投入", amount(hand.invested.player)))
            put(infoRow("电脑投入", amount(hand.invested.bot)))
            put(infoRow("每席有效筹码", amount(hand.stack)))
            if (hand.lastAction.isNotEmpty()) put(tableNote(hand.lastAction))
            val result = hand.result
            if (result != null) {
                rule(Palette.line)
                put(resultRow(result.title, result.net))
                result.playerBest?.let { best ->
                    put(infoRow("你的五张牌", best.cards.joinToString(" ") { it.symbol + it.label }))
                }
                result.botBest?.let { best ->
                    put(infoRow("电脑的五张牌", best.cards.joinToString(" ") { it.symbol + it.label }))
                }
            }
        }
    }

    override fun UiKit.actions(): View {
        val hand = game.hand
        if (!game.inPlay || hand == null) {
            return gameFooter(null, GameAction("发牌", if (game.canDeal) ({ advance(game.deal()) }) else null, main = true))
        }
        if (hand.turn == HoldemSeat.BOT) return gameFooter(null, GameAction("电脑行动中", null, main = true))

        val moves = listOf(HoldemMove.FOLD, HoldemMove.CHECK, HoldemMove.CALL, HoldemMove.BET, HoldemMove.RAISE, HoldemMove.ALL_IN)
        val actions = moves.filter { it in hand.legal }.map { move ->
            val stake = hand.amount(move)
            GameAction(move.title + if (stake > 0) " ${amount(stake)}" else "",
                { advance(game.act(HoldemSeat.PLAYER, move)) }, main = move == HoldemMove.CALL ||
                    move == HoldemMove.CHECK || (move == HoldemMove.ALL_IN && stake <= hand.due))
        }
        return gameFooter(null, *actions.toTypedArray())
    }
}
