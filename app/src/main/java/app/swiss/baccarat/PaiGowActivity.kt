package app.swiss.baccarat

import android.graphics.drawable.GradientDrawable
import android.view.View
import app.swiss.baccarat.table.Palette

internal class PaiGowActivity : PocketTableActivity<PaiGowState>() {
    override val titleText = "牌九扑克"
    override val englishTitle = "PAI GOW POKER"
    override val detailTitle = "分牌与比牌"
    override val rulesText = "用 52 张牌，七张手牌分为五张大手和两张小手。小手比较对子或高牌，大手必须至少与小手一样强。" +
        "同点数归庄。两手赢按 0.95:1 净赔，一胜一负返本，两手输扣底注。A–2–3–4–5 是最小顺子。"
    override fun initial(balance: Long) = PaiGowState(balance)
    override fun available(state: PaiGowState) = state.available

    override fun UiKit.playArea() = column().apply {
        val result = game.result
        val hand = game.hand
        val body = tableBodyHeight(hasWagers = !game.inPlay)
        setBackgroundColor(Palette.panel)
        pad(if (metrics.compact) 5 else 9, 5)

        if (result != null) {
            val height = if (metrics.wide) ((body - 94) / 2).coerceIn(32, 105)
                else ((body - 137) / 4).coerceIn(26, 73)
            val high = comparisonTable("大手对决", result.highOrder, result.player.highScore.title,
                result.dealer.highScore.title, result.player.high, result.dealer.high, height)
            val low = comparisonTable("小手对决", result.lowOrder, lowTitle(result.player.lowScore),
                lowTitle(result.dealer.lowScore), result.player.low, result.dealer.low, height)
            if (metrics.wide) put(row().apply {
                flex(high, WRAP, 1.65f)
                gap(6)
                flex(low, WRAP)
            }) else {
                put(high)
                gap(5)
                put(low)
            }
            gap(4)
            put(resultRow(result.title, result.net))
        } else {
            val height = ((body - 113) / 2).coerceIn(37, if (metrics.wide) 128 else 87)
            val split = game.split
            val high = hand?.player?.indices?.filterNot { it in game.selected }.orEmpty()
            val low = game.selected.sorted()
            val faceUp = hand?.player.orEmpty()
            val highCards = if (hand == null) List(5) { null } else high.map(faceUp::get)
            val lowCards = List(2) { index -> low.getOrNull(index)?.let(faceUp::get) }
            put(splitTray("大手区", split?.highScore?.title
                ?: if (hand == null) "5 张" else "${high.size} 张 · 点牌移入小手",
                highCards, false, height, if (game.inPlay && low.size < 2) ({ apply(game.toggle(high[it])) }) else null))
            gap(5)
            put(splitTray("小手区", split?.let { lowTitle(it.lowScore) } ?: "${low.size}/2",
                lowCards, true, height, if (game.inPlay) ({ index -> low.getOrNull(index)?.let { apply(game.toggle(it)) } }) else null))
            val instruction = when {
                hand == null -> "选好底注，发七张牌"
                split == null -> "选两张组成小手"
                !split.legal -> "大手偏弱 · 点小手撤回重分"
                else -> "分牌合法 · 可以比牌"
            }
            put(row().apply {
                pad(6, 4)
                flex(text(instruction, 12f, if (split?.legal == false) Palette.red else Palette.ink,
                    bold = true, lines = 2), WRAP)
                if (game.inPlay && low.isNotEmpty()) {
                    put(textButton("收回小手") { apply(game.clearSplit()) }, 84, MATCH)
                }
            }, MATCH, if (metrics.compact) 34 else 40)
        }
    }

    private fun UiKit.splitTray(
        title: String,
        detail: String,
        cards: List<Card?>,
        low: Boolean,
        height: Int,
        choose: ((Int) -> Unit)?,
    ) = column().apply {
        background = GradientDrawable().apply {
            setColor(Palette.card)
            setStroke(dp(1), if (low) Palette.red else Palette.line)
            cornerRadius = dp(5).toFloat()
        }
        put(sidebarHeading(title, detail))
        val columns = if (low) 4 else cards.size
        put(pokerCards(cards, height, columns, marked = if (low) cards.indices.toSet() else emptySet(),
            emptySlots = true, click = choose))
    }

    private fun UiKit.comparisonTable(
        title: String, order: Int, player: String, dealer: String,
        userCards: List<Card>, dealerCards: List<Card>, height: Int,
    ) = column().apply {
        setBackgroundColor(Palette.card)
        put(sidebarHeading(title, comparison(order)))
        rule(if (order > 0) Palette.green else Palette.red)
        put(compareRow("你 · $player", userCards, height, order > 0), MATCH, height + 6)
        rule(Palette.line)
        put(compareRow("庄 · $dealer", dealerCards, height, order <= 0), MATCH, height + 6)
    }

    private fun UiKit.compareRow(title: String, cards: List<Card>, height: Int, wins: Boolean) = row().apply {
        pad(2)
        flex(text(title, 10f, if (wins) Palette.red else Palette.muted, bold = wins, lines = 2)
            .apply { pad(3) }, WRAP)
        flex(pokerCards(cards, height, if (cards.size == 2 && !metrics.wide) 4 else cards.size), WRAP, 4f)
    }

    override fun UiKit.sideArea() = column().apply {
        val result = game.result
        if (result != null) {
            put(sidebarHeading("两手结算"))
            put(infoRow("大手比较", comparison(result.highOrder)))
            put(infoRow("小手比较", comparison(result.lowOrder)))
            rule(Palette.line)
            put(infoRow("底注", amount(result.wager)))
            put(resultRow("净输赢", result.net))
        } else {
            val hand = game.hand
            if (game.inPlay && hand != null) {
                put(sidebarHeading("两种分法"))
                val low = PaiGow.recommend(hand.player)
                val high = PaiGow.recommend(hand.player, favorHigh = true)
                val onlyOne = low.lowIndices == high.lowIndices
                put(splitChoice(if (onlyOne) "两手兼顾" else "保小手", low, false))
                if (!onlyOne) put(splitChoice("保大手", high, true))
            } else {
                put(sidebarHeading("大小手", "5 + 2"))
                put(infoRow("大手", "保留 5 张"))
                put(infoRow("小手", "选出 2 张"))
            }
            rule(Palette.line)
            put(infoRow("两手都赢", "净赔 0.95:1"))
            put(infoRow("只赢一手", "返还底注"))
            put(infoRow("两手都输", "扣除底注"))
        }
    }

    private fun UiKit.splitChoice(title: String, split: PaiSplit, favorHigh: Boolean) = column().apply {
        pad(8, 6)
        val low = split.low.joinToString(" ") { it.symbol + it.label }
        put(text("$title · $low", 13f, Palette.ink, bold = true))
        gap(3)
        put(text("大手 ${split.highScore.title}　小手 ${lowTitle(split.lowScore)}",
            11f, Palette.muted, lines = 2))
        press({ apply(game.suggest(favorHigh), showTop = true) }, "采用$title",
            fill = Palette.card, border = if (game.selected == split.lowIndices) Palette.red else Palette.line, stroke = 1)
    }

    override fun UiKit.actions(): View = if (game.inPlay) {
        tableFooter(null,
            GameAction("保小手", { apply(game.suggest(), showTop = true) }),
            GameAction("保大手", { apply(game.suggest(favorHigh = true), showTop = true) }),
            GameAction("确认分牌", if (game.split?.legal == true) ({ apply(game.settle(), showTop = true) }) else null, main = true),
        )
    } else {
        tableFooter(wagerButtons(game.wager, game.balance, true) { apply(game.setWager(it)) },
            GameAction(if (game.result == null) "发牌 · ${amount(game.wager)}" else "下一局 · ${amount(game.wager)}",
                if (game.canDeal) ({ apply(game.deal(), showTop = true) }) else null, main = true),
        )
    }

    private fun lowTitle(score: LowPokerScore): String {
        val short = score.ranks.joinToString("–") { rank ->
            when (rank) { 14 -> "A"; 13 -> "K"; 12 -> "Q"; 11 -> "J"; else -> rank.toString() }
        }
        return if (score.pair) "对$short" else "$short 高牌"
    }

    private fun comparison(order: Int) = when {
        order > 0 -> "玩家胜"
        order == 0 -> "同点数 · 归庄"
        else -> "庄家胜"
    }
}
