package app.swiss.baccarat

import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import app.swiss.baccarat.table.Palette

internal class ThreePokerActivity : PocketTableActivity<ThreePokerState>() {
    override val titleText = "三张扑克"
    override val englishTitle = "THREE-CARD POKER"
    override val detailTitle = "结算与赔率"
    override val rulesText = "底注对庄家。看牌后等额跟注，或弃牌并输掉底注和已押的对子副注。" +
        "庄家至少 Q 高才参加比较，未达资格时底注赢、跟注返本。只下副注会直接按玩家牌型结算。" +
        "三张牌的顺子大于同花，A–2–3 是最小顺子。"
    override fun initial(balance: Long) = ThreePokerState(balance)
    override fun available(state: ThreePokerState): Long =
        if (state.result != null) state.balance else state.available - state.ante

    private var chip = DEFAULT_TABLE_WAGER
    private var freshCards = false

    override fun onCreate(savedInstanceState: Bundle?) {
        chip = savedInstanceState?.getLong("three_poker_chip", DEFAULT_TABLE_WAGER) ?: DEFAULT_TABLE_WAGER
        super.onCreate(savedInstanceState)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putLong("three_poker_chip", chip)
        super.onSaveInstanceState(outState)
    }

    override fun UiKit.playArea() = column().apply {
        val hand = game.hand
        val result = game.result
        val inDecision = game.inPlay
        val animateCards = freshCards
        freshCards = false
        val height = ((tableBodyHeight(hasWagers = hand == null) - if (hand == null) 120 else 106) / 2)
            .coerceIn(35, if (metrics.wide) 142 else 103)
        setBackgroundColor(Palette.panel)
        pad(if (metrics.compact) 5 else 11, 5)
        put(sidebarHeading(when {
            hand == null -> "下底注或对子副注"
            inDecision -> "轮到你决定"
            else -> "本局结算"
        }, if (hand == null) "当前筹码 ${amount(chip)}" else "每席三张"))
        gap(4)
        if (hand == null) {
            put(row().apply {
                flex(wagerTile("底注", game.ante, false))
                gap(5)
                flex(wagerTile("对子副注", game.pairPlus, true))
            }, MATCH, 61)
            put(text("底注会预留等额跟注 · 已预留 ${amount(game.ante)}",
                11f, Palette.muted, lines = 2).apply { pad(3, 4) })
            gap(4)
        }
        put(column().apply {
            pad(5, 4)
            background = GradientDrawable().apply {
                setColor(FELT)
                cornerRadius = dp(13).toFloat()
                setStroke(dp(1), RAIL)
            }
            val revealDealer = result != null && !result.folded && hand != null && hand.ante > 0
            val dealerCards = if (revealDealer) hand?.dealer else null
            val dealerDetail = when {
                revealDealer -> scoreText(hand?.dealerScore)
                inDecision -> "等你跟注"
                result?.folded == true -> "已弃牌"
                else -> ""
            }
            put(cardBand("庄家", dealerDetail, dealerCards, height, hide = inDecision).apply {
                if (animateCards && revealDealer) raiseCards()
            }, MATCH, height + 6)
            gap(3)
            put(cardBand("你的牌", scoreText(hand?.playerScore), hand?.player, height, hide = false).apply {
                if (animateCards && hand != null && !revealDealer && result?.folded != true) raiseCards()
            }, MATCH, height + 6)
        })
        gap(4)
        if (result != null) {
            put(summary(result.title, signedAmount(result.net), if (result.net < 0) Palette.red else Palette.green))
        } else if (hand != null) {
            val score = hand.playerScore
            val aboveThreshold = score.kind != ThreeCardKind.HIGH_CARD || compareRanks(score.ranks, listOf(12, 6, 4)) >= 0
            val decision = if (aboveThreshold) "达到 Q–6–4 跟注基准" else "低于 Q–6–4 跟注基准"
            put(summary(decision, "跟注加 ${amount(game.ante)}", Palette.ink))
            put(text("弃牌扣除底注和副注，共 ${amount(game.ante + game.pairPlus)}。",
                11f, Palette.muted, lines = 2).apply { pad(3, 4) })
        }
    }

    private fun UiKit.cardBand(title: String, detail: String, cards: List<Card>?, height: Int, hide: Boolean) = row().apply {
        flex(column().apply {
            pad(5)
            put(text(title, 13f, Palette.card, bold = true))
            if (detail.isNotEmpty()) {
                gap(3)
                put(text(detail, 11f, RAIL, bold = true, lines = 2))
            }
        }, WRAP)
        flex(pokerCards(cards ?: List(3) { null }, height, emptySlots = !hide), WRAP, 2.9f)
    }

    private fun UiKit.wagerTile(title: String, total: Long, side: Boolean) = column().apply {
        gravity = Gravity.CENTER_VERTICAL
        pad(8, 4)
        val next = game.place(chip, side)
        val active = total > 0
        put(row().apply {
            flex(text(title, 13f, Palette.ink, bold = true))
            put(text(amount(total), 17f, if (active) Palette.red else Palette.ink, bold = true, mono = true), WRAP)
        })
        gap(3)
        put(text(if (next != null) "+${amount(chip)} 筹码" else "所选筹码不可下注", 11f, Palette.muted))
        press(next?.let { { apply(it); Unit } }, "加$title ${amount(chip)}",
            fill = Palette.card, border = if (active) Palette.red else Palette.line, stroke = 1, radius = 5)
    }

    private fun UiKit.summary(title: String, value: String, tone: Int) = row().apply {
        setBackgroundColor(Palette.card)
        pad(7, 5)
        flex(text(title, 13f, Palette.ink, bold = true, lines = 2), WRAP)
        gap(5)
        put(text(value, 14f, tone, bold = true, mono = true), WRAP)
    }

    private fun View.raiseCards() {
        alpha = .35f
        translationY = -ui.dp(4).toFloat()
        animate().alpha(1f).translationY(0f).setDuration(240).start()
    }

    private fun scoreText(score: ThreeCardScore?): String {
        if (score == null) return ""
        if (score.kind != ThreeCardKind.HIGH_CARD) return score.kind.title
        return score.ranks.joinToString("–") { rank ->
            when (rank) { 14 -> "A"; 13 -> "K"; 12 -> "Q"; 11 -> "J"; else -> rank.toString() }
        } + " 高牌"
    }

    override fun UiKit.sideArea() = column().apply {
        val result = game.result
        if (result != null) {
            put(tableTitle("结算明细", "净额"))
            if (game.ante > 0) {
                put(resultRow("底注", result.anteNet))
                put(resultRow("跟注", result.playNet))
                if (result.bonus > 0) put(resultRow("底注奖励", result.bonus))
            }
            if (game.pairPlus > 0) put(resultRow("对子副注", result.pairNet))
            put(resultRow("合计", result.net))
            rule(Palette.ink)
        } else if (game.inPlay && game.pairPlus > 0) {
            val kind = checkNotNull(game.hand).playerScore.kind
            val profit = kind.pairPlusProfit
            put(sidebarHeading("对子副注 · 跟注后"))
            put(resultRow(kind.title, game.pairPlus * if (profit > 0) profit else -1))
        }
        put(sidebarHeading("返还表", "净赔率"))
        put(infoRow("牌型", "副注 / 底注奖励"))
        for (kind in ThreeCardKind.entries.reversed().filter { it.pairPlusProfit > 0 }) {
            put(infoRow(kind.title, "${kind.pairPlusProfit}:1 / " + if (kind.anteBonus > 0) "${kind.anteBonus}:1" else "—"))
            rule(Palette.line)
        }
    }

    override fun UiKit.actions(): View = when {
        game.inPlay -> tableFooter(null,
            GameAction("弃牌", { playRound(game.fold()) }),
            GameAction("跟注 · ${amount(game.ante)}", if (game.canPlay) ({ playRound(game.play()) }) else null, main = true),
        )
        game.result != null -> tableFooter(null,
            GameAction("沿用注单", ({ apply(game.reuseBets(), showTop = true); Unit }).takeIf { game.reuseBets() != null }),
            GameAction("下一局", { apply(game.next(), showTop = true) }, main = true))
        else -> tableFooter(
            wagerButtons(chip, available(game), true) { chip = it; refresh() },
            GameAction("撤销", if (game.placed.isNotEmpty()) ({ apply(game.undoBet()) }) else null),
            GameAction("清空", if (game.canDeal) ({ apply(game.clearBets()) }) else null),
            GameAction("发牌", if (game.canDeal) ({ playRound(game.deal()) }) else null, main = true),
        )
    }

    private fun playRound(next: ThreePokerState?) {
        freshCards = preferences.motion
        if (!apply(next, showTop = true)) freshCards = false
    }

    private companion object {
        val FELT = 0xff5c302e.toInt()
        val RAIL = 0xffe4c9a4.toInt()
    }
}
