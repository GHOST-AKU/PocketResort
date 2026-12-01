package app.swiss.baccarat

import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.Gravity
import java.util.Locale
import kotlin.math.abs
import app.swiss.baccarat.table.Palette

internal class HoldemActivity : PocketTableActivity<HoldemState>() {
    override val titleText = "单挑德州扑克"
    override val englishTitle = "HEADS-UP HOLD’EM"
    override val detailTitle = "底池与行动"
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
            advance(game.act(HoldemSeat.BOT, HoldemOpponent.choose(hand.opponentView(), game.style)))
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
        val height = when {
            metrics.roomyTable -> ((metrics.height - 285) / 3).coerceIn(82, 155)
            metrics.short -> 61
            else -> 80
        }
        val botCards = if (result?.botBest != null) hand.bot else List(2) { null }
        val playerCards = hand?.player ?: List(2) { null }

        put(tableMetrics("底池" to amount(hand?.invested?.sum ?: 0),
            "待跟注" to (hand?.takeIf { game.inPlay && it.turn == HoldemSeat.PLAYER }?.let { amount(minOf(it.due, it.remaining)) } ?: "—"),
            "对手风格" to game.style.title))
        put(row().apply {
            HoldemStreet.entries.forEach { street ->
                val reached = hand != null && (hand.street >= street || result?.playerBest != null)
                val current = hand?.street == street && game.inPlay
                flex(text(street.title, 11f, if (current) Palette.card else if (reached) Palette.ink else Palette.muted,
                    bold = current, gravity = Gravity.CENTER).apply {
                    setBackgroundColor(if (current) Palette.red else Palette.paper)
                })
            }
        }, MATCH, 29)
        put(pokerSection("电脑", seatDetail(hand, HoldemSeat.BOT),
            pokerCards(botCards, height, marked = used(botCards, result?.botBest))))
        put(pokerSection("公共牌", if (result?.playerBest != null) "摊牌" else hand?.street?.title ?: "等待发牌",
            pokerCards(List(5) { board.getOrNull(it) }, height + 3, marked = used(board, result?.playerBest))))
        val playerDetail = if (game.inPlay && board.size >= 3) PokerHands.best(playerCards.filterNotNull() + board).score.title
            else seatDetail(hand, HoldemSeat.PLAYER)
        put(pokerSection("你的底牌", playerDetail,
            pokerCards(playerCards, height, marked = used(playerCards, result?.playerBest))))
        if (result != null) put(resultRow(result.title, result.net))
        else put(tableNote(hand?.let { "${it.turn.title}行动" } ?: "盲注 1 / 2。两席轮流担任按钮位。"))
        if (!game.inPlay) put(row().apply {
            pad(8, 4)
            HoldemStyle.entries.forEachIndexed { i, style ->
                if (i > 0) gap(5)
                flex(choice(style.title, "电脑风格 ${style.title}", style == game.style) { apply(game.chooseStyle(style)) })
            }
        }, MATCH, 45)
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
            if (game.inPlay && hand.turn == HoldemSeat.PLAYER && hand.due > 0) {
                val paying = minOf(hand.due, hand.remaining)
                val potOdds = String.format(Locale.US, "%.1f%%", 100.0 * paying / (hand.invested.sum + paying))
                put(infoRow("跟注额占跟后底池", potOdds))
            }
            val result = hand.result
            if (result != null) {
                rule(Palette.line)
                put(resultRow(result.title, result.net))
                if (result.folded != null && hand.invested.player != hand.invested.bot) {
                    put(infoRow("未跟注退回", amount(abs(hand.invested.player - hand.invested.bot))))
                }
                result.playerBest?.let { best ->
                    put(infoRow("你的五张牌", best.cards.joinToString(" ") { it.symbol + it.label }))
                }
                result.botBest?.let { best ->
                    put(infoRow("电脑的五张牌", best.cards.joinToString(" ") { it.symbol + it.label }))
                }
            }
            put(tableTitle("逐街行动", "${hand.log.size} 次"))
            put(infoRow("小盲 · 大盲", "${hand.button.title} 1 · ${hand.button.other.title} 2"))
            for ((street, moves) in hand.log.groupBy(HoldemAction::street)) {
                put(sidebarHeading(street.title))
                for (action in moves) put(infoRow("${action.seat.title} · ${action.move.title}",
                    if (action.amount == 0L) "—" else amount(action.amount)))
            }
        }
    }

    override fun UiKit.actions(): View {
        val hand = game.hand
        if (!game.inPlay || hand == null) {
            return tableFooter(null, GameAction("发牌", if (game.canDeal) ({ advance(game.deal()) }) else null, main = true))
        }
        if (hand.turn == HoldemSeat.BOT) return tableFooter(null, GameAction("电脑行动中", null, main = true))

        val moves = listOf(HoldemMove.FOLD, HoldemMove.CHECK, HoldemMove.CALL, HoldemMove.BET, HoldemMove.RAISE, HoldemMove.ALL_IN)
        val actions = moves.filter { it in hand.legal }.map { move ->
            val stake = hand.amount(move)
            GameAction(move.title + if (stake > 0) " ${amount(stake)}" else "",
                { advance(game.act(HoldemSeat.PLAYER, move)) }, main = move == HoldemMove.CALL ||
                    move == HoldemMove.CHECK || (move == HoldemMove.ALL_IN && stake <= hand.due))
        }
        return tableFooter(null, *actions.toTypedArray())
    }
}
