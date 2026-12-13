package app.swiss.baccarat

import android.os.Bundle
import android.view.Gravity
import android.view.View
import androidx.appcompat.app.AlertDialog
import app.swiss.baccarat.table.CardView
import app.swiss.baccarat.table.Palette
import com.google.android.material.dialog.MaterialAlertDialogBuilder

internal class PaiGowActivity : PocketTableActivity<PaiGowState>() {
    override val titleText = "牌九扑克"
    override val englishTitle = "PAI GOW POKER"
    override val detailTitle = "分法与比牌"
    override val rulesText = "52 张牌，无鬼牌。点选两张作为小手，剩下五张为大手。大手至少与小手一样强。" +
        "两手各自比牌，同点数归庄。两手都赢净赔 0.95:1，只赢一手返本，两手均未赢扣底注。" +
        "A–2–3–4–5 为最小顺子。庄家在合规分法中先保小手，再比较大手。"
    override fun initial(balance: Long) = PaiGowState(balance)
    override fun available(state: PaiGowState) = state.available
    override val tableCaption get() = when {
        game.inPlay -> "第 ${game.rounds + 1} 手 · 分牌"
        game.result != null -> "第 ${game.rounds} 手 · 已结算"
        else -> "第 ${game.rounds + 1} 手 · 下注"
    }

    private var infoTab = 0
    private var planDialog: AlertDialog? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        infoTab = savedInstanceState?.getInt("pai_gow_tab", 0)?.coerceIn(TABS.indices) ?: 0
        super.onCreate(savedInstanceState)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putInt("pai_gow_tab", infoTab)
        super.onSaveInstanceState(outState)
    }

    override fun onDestroy() {
        planDialog?.dismiss()
        super.onDestroy()
    }

    override fun UiKit.playArea(): View {
        val result = game.result
        return if (result == null) layoutCards() else comparisonScreen(result)
    }

    private fun UiKit.layoutCards() = column().apply {
        val hand = game.hand
        val selected = game.selected
        val split = game.split
        val columns = if ((metrics.wide || metrics.width >= 560) && tableBodyHeight(hand == null) < 420) 7 else 4
        val rows = if (columns == 7) 1 else 2
        val compact = metrics.compact
        val body = tableBodyHeight(hand == null)
        val inlineSuggestions = !metrics.wide && hand != null && body >= 480
        val controlsHeight = (if (compact) 122 else 155) + if (inlineSuggestions) 145 else 0
        val height = ((body - controlsHeight - 24 * rows) / rows)
            .coerceIn(28, if (columns == 7) 174 else 107)

        setBackgroundColor(Palette.panel)
        put(sidebarHeading("你的七张牌", if (hand == null) "底注 ${amount(game.wager)}" else "小手已选 ${selected.size}/2"))
        rule(Palette.ink)
        val handGrid = column().apply {
            pad(8, 5)
            val indices = (0..6).toList().chunked(columns)
            indices.forEachIndexed { rowNumber, slots ->
                if (rowNumber > 0) gap(4)
                expandTableArea(this, row().apply {
                    slots.forEachIndexed { slot, index ->
                        if (slot > 0) gap(4)
                        flex(handSlot(index, hand?.player?.get(index), height))
                    }
                }, height + 22)
            }
        }
        expandTableArea(this, handGrid)
        rule(Palette.ink)
        put(row().apply {
            val complete = split != null
            val high = split?.highScore?.let(::highTitle) ?: if (hand == null) "留 5 张" else "待分"
            val low = split?.lowScore?.let(::lowTitle) ?: "${selected.size}/2"
            flex(handSummary("大手 · 5 张", high, emphasized = false))
            rule(Palette.line)
            flex(handSummary("小手 · 2 张", low, emphasized = complete))
        }, MATCH, if (compact) 45 else 62)
        rule(Palette.line)
        put(row().apply {
            setBackgroundColor(Palette.road)
            pad(8, 2)
            val prompt = when {
                hand == null -> "发牌后选两张作为小手"
                split?.legal == false -> "错手 · 小手比大手强"
                split != null -> "分牌合规 · 可确认比牌"
                else -> "再选 ${2 - selected.size} 张，其余留作大手"
            }
            flex(text(prompt, 12f, if (split?.legal == false) Palette.red else Palette.ink, bold = true, lines = 2), MATCH)
            if (selected.isNotEmpty() && game.inPlay) {
                gap(4)
                put(textButton("清除小手") { apply(game.clearSplit()) }, 83, MATCH)
            }
        }, MATCH, if (compact) 35 else 43)
        if (inlineSuggestions) {
            rule(Palette.ink)
            put(suggestions(hand))
        }
    }

    private fun UiKit.handSlot(index: Int, card: Card?, height: Int) = column().apply {
        val selected = index in game.selected
        val assigned = game.selected.size == 2
        val mark = when {
            card == null -> ""
            selected -> "小手"
            assigned -> "大手"
            else -> "待分"
        }
        val tone = if (selected) Palette.red else Palette.muted
        if (card == null) {
            expandTableArea(this, CardView(context, null, emptyLabel = "—"), height)
        } else {
            expandTableArea(this, CardView(context, card, selected).apply {
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            }, height)
            val description = "${card.label}${card.symbol}，$mark" + when {
                selected -> "，点按收回"
                !assigned -> "，点按放入小手"
                else -> ""
            }
            val action: (() -> Unit)? = if (selected || !assigned) ({ apply(game.toggle(index)) }) else null
            press(action, description, fill = if (selected) Palette.onRed else Palette.panel)
            if (action == null) isFocusable = true
            isSelected = selected
        }
        put(text(mark, 10f, tone, bold = selected, gravity = Gravity.CENTER), MATCH, 22)
    }

    private fun UiKit.handSummary(title: String, value: String, emphasized: Boolean) = column().apply {
        gravity = Gravity.CENTER_VERTICAL
        setBackgroundColor(if (emphasized) Palette.onRed else Palette.card)
        pad(9, 3)
        put(text(title, 10f, Palette.muted))
        put(text(value, if (metrics.compact) 13f else 17f, if (emphasized) Palette.red else Palette.ink,
            bold = true, lines = 2))
    }

    private fun UiKit.comparisonScreen(result: PaiGowResult) = column().apply {
        setBackgroundColor(Palette.panel)
        val parallel = metrics.wide || (metrics.compact && metrics.width >= 455)
        val rows = if (parallel) 2 else 4
        val compact = metrics.compact
        val tableHead = if (compact) 24 else 31
        val labelHeight = if (compact) 17 else 23
        val fixed = (if (parallel) 1 else 2) * (tableHead + 2 * labelHeight + 14) + if (compact) 51 else 68
        val height = ((tableBodyHeight(hasWagers = true) - fixed) / rows)
            .coerceIn(23, if (parallel) 99 else 81)
        val high = compareHands("大手", result.highOrder, highTitle(result.player.highScore),
            highTitle(result.dealer.highScore), result.player.high, result.dealer.high, height, tableHead, labelHeight)
        val low = compareHands("小手", result.lowOrder, lowTitle(result.player.lowScore),
            lowTitle(result.dealer.lowScore), result.player.low, result.dealer.low, height, tableHead, labelHeight)
        if (parallel) expandTableArea(this, row().apply {
            flex(high, MATCH, 2.05f)
            rule(Palette.ink)
            flex(low, MATCH)
        }) else {
            expandTableArea(this, high)
            rule(Palette.ink)
            expandTableArea(this, low)
        }
        rule(Palette.ink)
        put(tableMetrics("本手净额" to signedAmount(result.net), "返还筹码" to amount(result.wager + result.net)))
    }

    private fun UiKit.compareHands(
        title: String, order: Int, ours: String, theirs: String,
        playerCards: List<Card>, dealerCards: List<Card>, cardHeight: Int, headHeight: Int, labelHeight: Int,
    ) = column().apply {
        val won = order > 0
        put(row().apply {
            setBackgroundColor(if (won) Palette.red else Palette.ink)
            pad(8, 2)
            flex(text(title, 13f, Palette.card, bold = true), WRAP)
            put(text(comparison(order), 11f, Palette.card, gravity = Gravity.END, lines = 2), WRAP, WRAP)
        }, MATCH, headHeight)
        expandTableArea(this, compareSeat("你 · $ours", playerCards, won, cardHeight, labelHeight))
        rule(Palette.line)
        expandTableArea(this, compareSeat("庄家 · $theirs", dealerCards, !won, cardHeight, labelHeight))
    }

    private fun UiKit.compareSeat(title: String, cards: List<Card>, winner: Boolean, height: Int, labelHeight: Int) = column().apply {
        setBackgroundColor(if (winner) Palette.card else Palette.panel)
        put(text(title, 11f, if (winner) Palette.ink else Palette.muted, bold = winner, lines = 2).apply { pad(8, 1) },
            MATCH, labelHeight)
        expandTableArea(this, pokerCards(cards, height, marked = if (winner) cards.indices.toSet() else emptySet()))
    }

    override fun UiKit.sideArea(): View {
        val result = game.result
        val hand = game.hand
        val panel = when {
            infoTab == 1 -> rulesPanel()
            result != null -> receipt(result)
            hand != null -> suggestions(hand)
            else -> rulesPanel()
        }
        return tableSidebar(TABS, infoTab, if (metrics.compact && metrics.wide) 35 else 46,
            { next -> infoTab = next; refresh() }, panel, inline = true)
    }

    private fun UiKit.suggestions(hand: PaiGowHand) = column().apply {
        setBackgroundColor(Palette.card)
        val options = hand.legalChoices
        val low = PaiGow.bestSplit(options)
        val high = PaiGow.bestSplit(options, favorHigh = true)
        put(sidebarHeading("合规分法", "${options.size}/21 种"))
        expandTableArea(this, optionRow(if (low.lowIndices == high.lowIndices) "两手兼顾" else "保小手", low))
        rule(Palette.line)
        if (low.lowIndices != high.lowIndices) {
            expandTableArea(this, optionRow("保大手", high))
            rule(Palette.line)
        }
        put(tableNote("点选分法可预填两张小手，确认前还可以调整。"))
    }

    private fun UiKit.optionRow(title: String, split: PaiSplit) = row().apply {
        val selected = game.selected == split.lowIndices
        val low = split.low.joinToString("  ") { it.label + it.symbol }
        gravity = Gravity.CENTER_VERTICAL
        pad(8, 7)
        flex(column().apply {
            put(text("$title · $low", 13f, if (selected) Palette.red else Palette.ink, bold = true, lines = 2))
            gap(3)
            put(text("大手 ${highTitle(split.highScore)}　小手 ${lowTitle(split.lowScore)}",
                11f, Palette.muted, lines = 2))
        }, WRAP)
        gap(5)
        if (selected) put(label("已选", 10f, Palette.red), WRAP, WRAP)
        else put(icon(Glyph.NEXT, size = 16), 22, 24)
        press({
            if (apply(game.useSplit(split.lowIndices), showTop = true)) planDialog?.dismiss()
        }, "采用$title，小手 $low，大手 ${highTitle(split.highScore)}",
            fill = if (selected) Palette.onRed else Palette.card)
        isSelected = selected
    }

    private fun showAllPlans() = with(ui) {
        val hand = game.hand?.takeIf { game.inPlay } ?: return@with
        if (planDialog?.isShowing == true) return@with
        val options = hand.legalChoices
        val bestLow = PaiGow.bestSplit(options)
        val bestHigh = PaiGow.bestSplit(options, favorHigh = true)
        val ordered = (listOf(bestLow, bestHigh) + options.sortedWith(
            compareByDescending<PaiSplit> { it.lowScore }.thenByDescending { it.highScore },
        )).distinctBy { it.lowIndices }
        val content = column().apply {
            put(sidebarHeading("共 ${options.size} 种合规分法", "点选两张小手"))
            for (split in ordered) {
                val title = when (split.lowIndices) {
                    bestLow.lowIndices -> if (bestLow.lowIndices == bestHigh.lowIndices) "两手兼顾" else "保小手"
                    bestHigh.lowIndices -> "保大手"
                    else -> "小手"
                }
                put(optionRow(title, split))
                rule(Palette.line)
            }
        }
        planDialog = MaterialAlertDialogBuilder(this@PaiGowActivity).setTitle("可用分法")
            .setView(bodyScroll(content)).setPositiveButton("关闭", null).show()
            .apply { setOnDismissListener { if (planDialog === this) planDialog = null } }
    }

    private fun UiKit.receipt(result: PaiGowResult) = column().apply {
        put(sidebarHeading("结算明细", result.title))
        expandTableArea(this, infoRow("大手", comparison(result.highOrder)))
        rule(Palette.line)
        expandTableArea(this, infoRow("小手", comparison(result.lowOrder)))
        rule(Palette.ink)
        expandTableArea(this, infoRow("底注", amount(result.wager)))
        if (result.wins == 2) expandTableArea(this, infoRow("5% 手续费", amount(result.wager - result.net)))
        expandTableArea(this, infoRow("返还筹码", amount(result.wager + result.net)))
        expandTableArea(this, resultRow("本手净额", result.net))
    }

    private fun UiKit.rulesPanel() = column().apply {
        put(sidebarHeading("分牌与胜负", "5 张 + 2 张"))
        expandTableArea(this, infoRow("大手", "至少与小手一样强"))
        rule(Palette.line)
        expandTableArea(this, infoRow("小手", "对子或高牌"))
        rule(Palette.line)
        expandTableArea(this, infoRow("同点数", "归庄"))
        rule(Palette.ink)
        expandTableArea(this, infoRow("两手都赢", "净赔 0.95:1"))
        expandTableArea(this, infoRow("只赢一手", "返还底注"))
        expandTableArea(this, infoRow("两手均未赢", "输掉底注"))
        put(tableNote("庄家在合规分法中先取最强小手。小手同分时，选较强大手。"))
    }

    override fun UiKit.actions(): View = if (game.inPlay) {
        tableFooter(null,
            GameAction("查看分法", ::showAllPlans),
            GameAction("确认比牌", if (game.split?.legal == true) ({ advance(game.settle()) }) else null, main = true),
        )
    } else {
        tableFooter(wagerButtons(game.wager, game.balance, true) { apply(game.setWager(it)) },
            GameAction(if (game.result == null) "发牌 · ${amount(game.wager)}" else "下一手 · ${amount(game.wager)}",
                if (game.canDeal) ({ advance(game.deal()) }) else null, main = true))
    }

    private fun advance(next: PaiGowState?) {
        if (next == null) return
        val previous = infoTab
        infoTab = 0
        if (!apply(next, showTop = true)) infoTab = previous
    }

    private fun highTitle(score: FiveCardScore): String = when (score.kind) {
        FiveCardKind.HIGH_CARD -> "${rankName(score.ranks.first())} 高牌"
        FiveCardKind.PAIR -> "对 ${rankName(score.ranks.first())}"
        FiveCardKind.TWO_PAIR -> "两对 ${score.ranks.take(2).joinToString("–", transform = ::rankName)}"
        else -> score.title
    }

    private fun lowTitle(score: LowPokerScore): String = if (score.pair) "对 ${rankName(score.ranks.first())}"
        else "${score.ranks.joinToString("–", transform = ::rankName)} 高牌"

    private fun rankName(rank: Int) = rankLabel(if (rank == 14) 1 else rank)

    private fun comparison(order: Int) = when {
        order > 0 -> "玩家胜"
        order == 0 -> "同点 · 归庄"
        else -> "庄家胜"
    }

    private companion object {
        val TABS = listOf(TableTab("本手", Glyph.CARDS), TableTab("规则", Glyph.LIST))
    }
}
