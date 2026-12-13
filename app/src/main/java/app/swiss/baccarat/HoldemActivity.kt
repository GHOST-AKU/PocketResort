package app.swiss.baccarat

import android.os.Handler
import android.os.Looper
import android.graphics.drawable.GradientDrawable
import android.view.View
import android.view.Gravity
import java.util.Locale
import kotlin.math.abs
import app.swiss.baccarat.table.CardView
import app.swiss.baccarat.table.Palette

internal class HoldemActivity : PocketTableActivity<HoldemState>() {
    override val catBusy get() = game.hand?.turn == HoldemSeat.BOT && game.inPlay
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
        pad(if (metrics.compact) 6 else 13, if (metrics.compact) 4 else 9)
        val hand = game.hand
        val result = hand?.result
        val board = hand?.board.orEmpty()
        val fieldWidth = if (metrics.wide) metrics.width * 0.64f else metrics.width.toFloat()
        val widthLimit = ((fieldWidth - 55) * 7 / 25).toInt().coerceAtLeast(32)
        val tableFrame = if (metrics.compact) 61 else 76
        val resultSpace = if (result != null) 35 else if (!metrics.wide) 28 else 0
        val styleSpace = if (!metrics.wide && !game.inPlay) 43 else 0
        val height = ((tableBodyHeight() - tableFrame - resultSpace - styleSpace) / 3).coerceIn(32, widthLimit)
        val playerBest = if (game.inPlay && board.size >= 3 && hand != null) PokerHands.best(hand.player + board) else null
        put(row().apply {
            put(text("底池", 11f, Palette.muted, bold = true), WRAP, MATCH)
            gap(6)
            put(text(amount(hand?.invested?.sum ?: 0), 19f, Palette.red, bold = true, mono = true), WRAP, MATCH)
            flex(View(context))
            put(text(hand?.street?.title ?: "盲注 1 / 2", 11f, bold = true), WRAP, MATCH)
        }, MATCH, 25)
        gap(4)
        expandTableArea(this, column().apply {
            pad(9, if (metrics.compact) 4 else 8)
            background = GradientDrawable().apply {
                setColor(FELT)
                setStroke(dp(2), RAIL)
                cornerRadius = dp(if (metrics.compact) 16 else 30).toFloat()
            }
            val botCards = if (hand != null && result?.botBest != null) hand.bot else List(2) { null }
            expandTableArea(this, seat("电脑", seatDetail(hand, HoldemSeat.BOT).ifEmpty { game.style.title }, botCards,
                height, hidden = hand != null, marked = used(botCards, result?.botBest),
                active = game.inPlay && hand?.turn == HoldemSeat.BOT))
            gap(4)
            expandTableArea(this, row().apply {
                gravity = Gravity.CENTER
                for (i in 0..4) {
                    if (i > 0) gap(if (i == 3 || i == 4) 7 else 3)
                    val label = when (i) { 3 -> "转"; 4 -> "河"; else -> "翻" }
                    put(feltCard(board.getOrNull(i), label, false,
                        board.getOrNull(i)?.let { it in result?.playerBest?.cards.orEmpty() } == true),
                        height * 5 / 7, height)
                }
            })
            gap(4)
            val playerCards = hand?.player ?: List(2) { null }
            expandTableArea(this, seat("你的底牌", playerBest?.score?.title ?: seatDetail(hand, HoldemSeat.PLAYER), playerCards,
                height, hidden = false, marked = used(playerCards, result?.playerBest),
                active = game.inPlay && hand?.turn == HoldemSeat.PLAYER))
        })
        if (result != null) put(resultRow(result.title, result.net))
        else if (!metrics.wide) put(text(
            if (game.inPlay) "${hand?.turn?.title}行动" else "发牌后开始单挑",
            12f, Palette.muted, bold = true).apply { pad(1, 5) })
        if (!game.inPlay && !metrics.wide) put(opponentChoices(), MATCH, 48)
    }

    private fun UiKit.seat(
        name: String, detail: String, cards: List<Card?>, height: Int, hidden: Boolean, marked: Set<Int>, active: Boolean,
    ) = row().apply {
        flex(text(name, 12f, if (active) RAIL else Palette.card, bold = true, lines = 2), WRAP)
        gap(3)
        cards.forEachIndexed { index, card ->
            if (index > 0) gap(4)
            put(feltCard(card, "—", hidden, index in marked), height * 5 / 7, height)
        }
        gap(3)
        flex(text(detail, 10f, Palette.card, gravity = Gravity.END, lines = 2), WRAP)
    }

    private fun UiKit.feltCard(card: Card?, empty: String, hidden: Boolean, marked: Boolean): View =
        CardView(context, card, marked, emptyLabel = empty.takeUnless { hidden })

    private fun UiKit.opponentChoices() = row().apply {
        pad(4, 3)
        HoldemStyle.entries.forEachIndexed { index, style ->
            if (index > 0) gap(4)
            flex(choice(style.title, "电脑风格 ${style.title}", style == game.style) { apply(game.chooseStyle(style)) })
        }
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
        if (!game.inPlay && metrics.wide) {
            put(sidebarHeading("电脑风格"))
            put(opponentChoices(), MATCH, 43)
        }
        put(tableTitle("底池与行动", "固定限注"))
        if (hand == null) {
            expandTableArea(this, infoRow("小盲 / 大盲", "1 / 2"))
            expandTableArea(this, infoRow("每席上限", "40 筹码"))
            put(tableNote("按钮位在翻牌前先行动，其后轮到大盲先行动。"))
            put(sidebarHeading("五张牌型", "从强到弱"))
            val examples = listOf("9♠ 8♠ 7♠ 6♠ 5♠", "K K K K 3", "Q Q Q 8 8", "A♥ J♥ 8♥ 5♥ 2♥",
                "9 8 7 6 5", "7 7 7 5 2", "K K 8 8 3", "A A 9 5 2", "A Q 8 5 3")
            FiveCardKind.entries.reversed().forEachIndexed { index, kind ->
                rule(Palette.grid)
                expandTableArea(this, infoRow(kind.title, examples[index]))
            }
        } else {
            expandTableArea(this, infoRow("本手底池", amount(hand.invested.sum)))
            expandTableArea(this, infoRow("玩家投入", amount(hand.invested.player)))
            expandTableArea(this, infoRow("电脑投入", amount(hand.invested.bot)))
            expandTableArea(this, infoRow("每席有效筹码", amount(hand.stack)))
            if (game.inPlay && hand.turn == HoldemSeat.PLAYER && hand.due > 0) {
                val paying = minOf(hand.due, hand.remaining)
                val potOdds = String.format(Locale.US, "%.1f%%", 100.0 * paying / (hand.invested.sum + paying))
                expandTableArea(this, infoRow("跟注额占跟后底池", potOdds))
            }
            val result = hand.result
            if (result != null) {
                rule(Palette.line)
                put(resultRow(result.title, result.net))
                if (result.folded != null && hand.invested.player != hand.invested.bot) {
                    expandTableArea(this, infoRow("未跟注退回", amount(abs(hand.invested.player - hand.invested.bot))))
                }
                result.playerBest?.let { best ->
                    expandTableArea(this, infoRow("你的五张牌", best.cards.joinToString(" ") { it.symbol + it.label }))
                }
                result.botBest?.let { best ->
                    expandTableArea(this, infoRow("电脑的五张牌", best.cards.joinToString(" ") { it.symbol + it.label }))
                }
            }
            put(tableTitle("逐街行动", "${hand.log.size} 次"))
            expandTableArea(this, infoRow("小盲 · 大盲", "${hand.button.title} 1 · ${hand.button.other.title} 2"))
            for ((street, moves) in hand.log.groupBy(HoldemAction::street)) {
                put(sidebarHeading(street.title))
                for (action in moves) expandTableArea(this, infoRow("${action.seat.title} · ${action.move.title}",
                    if (action.amount == 0L) "—" else amount(action.amount)))
            }
        }
    }

    override fun UiKit.actions(): View {
        val hand = game.hand
        if (!game.inPlay || hand == null) {
            return actionBar("盲注 1 / 2 · 每席最多 40 筹码",
                GameAction(if (hand == null) "发牌" else "下一手", if (game.canDeal) ({ advance(game.deal()) }) else null, main = true))
        }
        if (hand.turn == HoldemSeat.BOT) return actionBar("${hand.street.title} · 底池 ${amount(hand.invested.sum)}",
            GameAction("电脑行动中", null, main = true))

        val moves = listOf(HoldemMove.FOLD, HoldemMove.CHECK, HoldemMove.CALL, HoldemMove.BET, HoldemMove.RAISE, HoldemMove.ALL_IN)
        val actions = moves.filter { it in hand.legal }.map { move ->
            val stake = hand.amount(move)
            GameAction(move.title + if (stake > 0) " ${amount(stake)}" else "",
                { advance(game.act(HoldemSeat.PLAYER, move)) }, main = move == HoldemMove.CALL ||
                    move == HoldemMove.CHECK || (move == HoldemMove.ALL_IN && stake <= hand.due))
        }
        val prompt = if (hand.due > 0) "轮到你 · 跟注 ${amount(minOf(hand.due, hand.remaining))}" else "轮到你 · 可过牌"
        return actionBar(prompt, *actions.toTypedArray())
    }

    private fun UiKit.actionBar(status: String, vararg actions: GameAction): View {
        val controls = tableFooter(null, *actions)
        if (!metrics.wide) return controls
        return row().apply {
            setBackgroundColor(Palette.card)
            flex(text(status, 12f, Palette.ink, bold = true, lines = 2).apply { pad(10) }, MATCH)
            flex(controls, MATCH, 2f)
        }
    }

    private companion object {
        val FELT = 0xff16483c.toInt()
        val RAIL = 0xffcfaf75.toInt()
    }
}
