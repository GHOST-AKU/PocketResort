package app.swiss.baccarat

import android.view.View
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import app.swiss.baccarat.table.Palette

internal class PaiGowActivity : PocketTableActivity<PaiGowState>() {
    override val titleText = "牌九扑克"
    override val englishTitle = "PAI GOW POKER"
    override val detailTitle = "分牌与比牌"
    override val rulesText = "本桌使用 52 张牌，七张手牌分为五张大手和两张小手。小手只比较对子或高牌，大手必须至少与小手一样强。" +
        "和庄家逐手比较，同点数归庄。两手赢按 0.95:1 净赔，一胜一负返本，两手输扣底注。" +
        "A–2–3–4–5 是最小顺子。分牌建议可以优先保小手或优先保大手。"
    override fun initial(balance: Long) = PaiGowState(balance)
    override fun available(state: PaiGowState) = state.available

    override fun UiKit.playArea() = column().apply {
        setBackgroundColor(Palette.panel)
        val result = game.result
        val hand = game.hand
        val height = when {
            metrics.roomyTable -> ((metrics.height - 245) / 3).coerceIn(69, 131)
            metrics.short -> 50
            else -> 65
        }
        if (result == null) {
            put(pokerSection("庄家", "盖牌", pokerCards(List(7) { null }, height, columns = 7)))
            put(pokerSection("你的七张牌", "${game.selected.size}/2 小手",
                pokerCards(hand?.player ?: List(7) { null }, height + 15, columns = 4, marked = game.selected,
                    click = if (game.inPlay) ({ apply(game.toggle(it)) }) else null)))
            val split = game.split
            val instruction = when {
                hand == null -> "选底注后发牌。"
                split == null -> "点两张牌组成小手，余下五张为大手。"
                !split.legal -> "大手弱于小手，请调整分牌。"
                else -> "大手 ${split.highScore.title} · 小手 ${split.lowScore.title}"
            }
            if (split == null) put(tableNote(instruction))
            else {
                put(tableMetrics("大手" to split.highScore.title, "小手" to split.lowScore.title))
                put(infoRow("分牌校验", if (split.legal) "可确认" else "大手弱于小手",
                    if (split.legal) Palette.green else Palette.red))
            }
        } else {
            put(pokerSection("你的大手", result.player.highScore.title, pokerCards(result.player.high, height)))
            put(pokerSection("你的小手", result.player.lowScore.title, pokerCards(result.player.low, height)))
            put(resultRow(result.title, result.net))
        }
    }

    override fun UiKit.sideArea() = column().apply {
        val result = game.result
        if (result == null) {
            put(tableTitle("分牌", "5 + 2"))
            val split = game.split
            if (split != null) {
                put(pokerSection("大手", split.highScore.title, pokerCards(split.high, 53)))
                put(pokerSection("小手", split.lowScore.title, pokerCards(split.low, 53)))
            } else put(tableNote("选两张组成小手后，这里会同时展示两手。"))
            rule(Palette.line)
            if (game.inPlay) put(textButton("比较分牌方案", ::showSuggestions), MATCH, 45)
        } else {
            val height = if (metrics.short) 49 else 65
            put(pokerSection("庄家大手", result.dealer.highScore.title, pokerCards(result.dealer.high, height)))
            put(infoRow("大手比较", comparison(result.highOrder)))
            put(pokerSection("庄家小手", result.dealer.lowScore.title, pokerCards(result.dealer.low, height)))
            put(infoRow("小手比较", comparison(result.lowOrder)))
            rule(Palette.line)
            put(infoRow("底注", amount(result.wager)))
            put(resultRow("净输赢", result.net))
        }
    }

    override fun UiKit.actions(): View = if (game.inPlay) {
        tableFooter(null,
            GameAction("建议分牌", ::showSuggestions),
            GameAction("确认分牌", if (game.split?.legal == true) ({ apply(game.settle(), showTop = true) }) else null, main = true),
        )
    } else {
        tableFooter(wagerButtons(game.wager, game.balance, true) { apply(game.setWager(it)) },
            GameAction("发牌 · ${amount(game.wager)}", if (game.canDeal) ({ apply(game.deal(), showTop = true) }) else null, main = true),
        )
    }

    private fun showSuggestions() {
        val low = game.suggest() ?: return
        val high = game.suggest(favorHigh = true) ?: return
        val options = if (low.selected == high.selected) listOf("两手兼顾" to low)
            else listOf("优先小手" to low, "优先大手" to high)
        val names = options.map { (title, state) ->
            val split = checkNotNull(state.split)
            val cards = split.low.joinToString(" ") { it.symbol + it.label }
            "$title · 小手 $cards\n大手 ${split.highScore.title} · 小手 ${split.lowScore.title}"
        }
        MaterialAlertDialogBuilder(this).setTitle("分牌方案")
            .setItems(names.toTypedArray()) { _, index -> apply(options[index].second, showTop = true) }
            .setNegativeButton("取消", null).show()
    }

    private fun comparison(order: Int) = when {
        order > 0 -> "玩家胜"
        order == 0 -> "同点数 · 归庄"
        else -> "庄家胜"
    }
}
