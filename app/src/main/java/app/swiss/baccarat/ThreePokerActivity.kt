package app.swiss.baccarat

import android.os.Bundle
import android.view.View
import android.widget.Toast
import app.swiss.baccarat.table.Palette

internal class ThreePokerActivity : PocketTableActivity<ThreePokerState>() {
    override val titleText = "三张扑克"
    override val englishTitle = "THREE-CARD POKER"
    override val rulesText = "底注对庄家。看牌后可等额跟注，或弃牌并输掉底注和已押的对子副注。" +
        "庄家至少 Q 高才参加比较，未达资格时底注赢，跟注返本。只下副注会直接按玩家牌型结算。" +
        "三张牌的顺子大于同花，A–2–3 是最小顺子。"
    override fun initial(balance: Long) = ThreePokerState(balance)
    override fun available(state: ThreePokerState) = state.available

    private var chip = DEFAULT_TABLE_WAGER

    override fun onCreate(savedInstanceState: Bundle?) {
        chip = savedInstanceState?.getLong("three_poker_chip", DEFAULT_TABLE_WAGER) ?: DEFAULT_TABLE_WAGER
        super.onCreate(savedInstanceState)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putLong("three_poker_chip", chip)
        super.onSaveInstanceState(outState)
    }

    override fun UiKit.playArea(): View = column().apply {
        setBackgroundColor(Palette.panel)
        val hand = game.hand
        val result = game.result
        val cardHeight = if (metrics.short) 72 else 101
        val revealDealer = result != null && !result.folded
        put(pokerSection("庄家", if (revealDealer) hand?.dealerScore?.kind?.title.orEmpty() else "",
            pokerCards(if (revealDealer) hand?.dealer ?: List(3) { null } else List(3) { null }, cardHeight)))
        put(pokerSection("玩家", hand?.playerScore?.kind?.title.orEmpty(), pokerCards(hand?.player ?: List(3) { null }, cardHeight)))
        if (result != null) put(resultRow(result.title, result.net))
        if (hand == null) {
            put(tableNote("点下注区增加筹码。下底注时会预留等额跟注筹码。"))
            put(row().apply {
                pad(8, 4)
                flex(button("底注 ${amount(game.ante)}", null, action = { place(false) }))
                gap(6)
                flex(button("对子副注 ${amount(game.pairPlus)}", null, action = { place(true) }))
            }, MATCH, 48)
        } else if (result == null) {
            put(infoRow("底注 · 对子副注", "${amount(game.ante)} · ${amount(game.pairPlus)}"))
        }
    }

    override fun UiKit.sideArea() = column().apply {
        val result = game.result
        if (result != null) {
            put(tableTitle("结算明细", "净额"))
            put(resultRow("底注", result.anteNet))
            put(resultRow("跟注", result.playNet))
            put(resultRow("对子副注", result.pairNet))
            put(resultRow("底注奖励", result.bonus))
            rule(Palette.ink)
        }
        put(tableTitle("返还表", "净赔率"))
        put(infoRow("牌型", "副注 / 底注奖励"))
        for (kind in ThreeCardKind.entries.reversed().filter { it.pairPlusProfit > 0 }) {
            put(infoRow(kind.title, "${kind.pairPlusProfit}:1 / " + if (kind.anteBonus > 0) "${kind.anteBonus}:1" else "—"))
            rule(Palette.line)
        }
    }

    override fun UiKit.actions(): View = when {
        game.inPlay -> gameFooter(null,
            GameAction("弃牌", { apply(game.fold(), showTop = true) }),
            GameAction("跟注 · ${amount(game.ante)}", if (game.canPlay) ({ apply(game.play(), showTop = true) }) else null, main = true),
        )
        game.result != null -> gameFooter(null, GameAction("下一局", { apply(game.next(), showTop = true) }, main = true))
        else -> gameFooter(
            wagerButtons(chip, game.available, true) { chip = it; refresh() },
            GameAction("清空", if (game.canDeal) ({ apply(game.clearBets()) }) else null),
            GameAction("发牌", if (game.canDeal) ({ apply(game.deal(), showTop = true) }) else null, main = true),
        )
    }

    private fun place(side: Boolean) {
        val next = game.place(chip, side)
        if (next == null) Toast.makeText(this, "筹码不足，底注需要预留同额跟注。", Toast.LENGTH_SHORT).show()
        else apply(next)
    }
}
