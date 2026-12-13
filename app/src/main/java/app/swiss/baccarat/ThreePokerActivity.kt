package app.swiss.baccarat

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import app.swiss.baccarat.table.Palette
import java.util.Locale
import java.util.concurrent.Executors
import java.util.concurrent.Future

internal class ThreePokerActivity : PocketTableActivity<ThreePokerState>() {
    override val titleText = "三张扑克"
    override val englishTitle = "THREE-CARD POKER"
    override val detailTitle = "分析与返还"
    override val rulesText = "底注对庄家。看牌后等额跟注，或弃牌并输掉底注和已押的对子副注。" +
        "庄家至少 Q 高才参加比较。未达资格时底注净赢 1:1、跟注返本。只下副注时，按玩家牌型直接结算。" +
        "三张牌里顺子大于同花，A–2–3 是最小顺子。"
    override fun initial(balance: Long) = ThreePokerState(balance)
    override fun available(state: ThreePokerState): Long =
        if (state.result != null) state.balance else state.available - state.ante
    override val tableCaption get() = when {
        game.inPlay -> "第 ${game.rounds + 1} 手 · 等你决定"
        game.result != null -> "第 ${game.rounds} 手 · 已结算"
        else -> "第 ${game.rounds + 1} 手 · 下注"
    }

    private var chip = DEFAULT_TABLE_WAGER
    private var infoTab = 0
    private var freshCards = false
    private val worker = Executors.newSingleThreadExecutor()
    private val handler = Handler(Looper.getMainLooper())
    private var oddsTask: Future<*>? = null
    private var analyzedCards: List<Card>? = null
    private var dealerCounts: Map<ThreePokerComparison, Int>? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        chip = savedInstanceState?.getLong("three_poker_chip")?.takeIf { it in TABLE_WAGERS } ?: DEFAULT_TABLE_WAGER
        infoTab = savedInstanceState?.getInt("three_poker_tab", 0)?.coerceIn(TABS.indices) ?: 0
        super.onCreate(savedInstanceState)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putLong("three_poker_chip", chip)
        outState.putInt("three_poker_tab", infoTab)
        super.onSaveInstanceState(outState)
    }

    override fun onDestroy() {
        worker.shutdownNow()
        handler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    private fun requestOdds(cards: List<Card>?) {
        if (cards == analyzedCards) return
        oddsTask?.cancel(true)
        analyzedCards = cards
        dealerCounts = null
        if (cards == null) return
        oddsTask = worker.submit {
            val counts = ThreePokerRules.dealerCounts(cards)
            handler.post {
                if (!isDestroyed && !isFinishing && game.inPlay && analyzedCards == cards) {
                    dealerCounts = counts
                    refresh()
                }
            }
        }
    }

    override fun UiKit.playArea() = column().apply {
        val hand = game.hand
        val result = game.result
        val decision = game.inPlay
        requestOdds(hand?.takeIf { decision }?.player)
        val animate = freshCards
        freshCards = false
        val paired = metrics.wide || (metrics.compact && metrics.width >= 410)
        val compact = metrics.compact
        val body = tableBodyHeight(hand == null)
        val inlineOutlook = !paired && decision && body >= 510
        val headingHeight = if (compact) 27 else 36
        val stageHeight = if (compact) 29 else 36
        val handRows = if (paired) 1 else 2
        val actionHeight = when {
            hand == null -> if (compact) 95 else 112
            decision -> if (compact) 44 else 64
            else -> if (compact) 51 else 66
        }
        val outlookHeight = if (inlineOutlook) 140 else 0
        val cardHeight = ((body - stageHeight - actionHeight - outlookHeight -
            handRows * (headingHeight + 6) - 4) / handRows).coerceIn(29, if (paired) 180 else 121)
        val shownDealer = result != null && !result.folded && (hand?.ante ?: 0) > 0
        val dealerScore = hand?.takeIf { shownDealer }?.dealerScore
        val dealerDetail = when {
            dealerScore != null -> scoreText(dealerScore) + if (dealerScore.qualifies) " · 合格" else " · 未达 Q 高"
            decision -> "跟注后亮牌"
            result?.folded == true -> "已弃牌"
            result != null -> "仅结算副注"
            else -> "待发牌"
        }
        val deck = cardPanel("庄家", dealerDetail, hand?.takeIf { shownDealer }?.dealer,
            cardHeight, headingHeight, concealed = hand != null && !shownDealer,
            isPlayer = false, entering = shownDealer && animate)
        val player = cardPanel("你的牌", scoreText(hand?.playerScore).ifEmpty { "待发牌" }, hand?.player,
            cardHeight, headingHeight, concealed = false, isPlayer = true,
            entering = hand != null && animate && !shownDealer && result?.folded != true)
        val stageLabel = when {
            decision -> "看牌决定"
            result != null -> "本手结算"
            else -> "选择下注"
        }
        setBackgroundColor(Palette.panel)
        put(phaseHeading(stageLabel, if (hand == null) "当前筹码 ${amount(chip)}" else stakeSummary()), MATCH, stageHeight)
        rule(Palette.ink)
        if (paired) {
            val cardRow = row().apply {
                flex(deck, MATCH)
                rule(Palette.ink)
                flex(player, MATCH)
            }
            expandTableArea(this, cardRow, headingHeight + cardHeight + 6)
        } else {
            expandTableArea(this, player)
            rule(Palette.ink)
            expandTableArea(this, deck)
        }
        rule(Palette.ink)
        when {
            hand == null -> put(bettingArea())
            result != null -> put(resultStrip(result))
            else -> {
                put(decisionCards(), MATCH, actionHeight)
                if (inlineOutlook) {
                    rule(Palette.ink)
                    put(outlook(checkNotNull(hand), compact = true))
                }
            }
        }
    }

    private fun UiKit.phaseHeading(title: String, detail: String) = row().apply {
        setBackgroundColor(Palette.paper)
        pad(8, 2)
        flex(text(title, if (metrics.compact) 12f else 15f, bold = true), WRAP)
        put(text(detail, 11f, Palette.muted, mono = true, gravity = Gravity.END, lines = 2), WRAP, WRAP)
    }

    private fun UiKit.cardPanel(
        title: String, detail: String, cards: List<Card>?, height: Int, header: Int,
        concealed: Boolean, isPlayer: Boolean, entering: Boolean,
    ) = column().apply {
        val active = isPlayer && game.inPlay
        setBackgroundColor(if (isPlayer) Palette.card else Palette.panel)
        put(row().apply {
            setBackgroundColor(if (active) Palette.red else Palette.paper)
            val ink = if (active) Palette.card else Palette.ink
            pad(8, 2)
            put(text(title, if (metrics.compact) 12f else 15f, ink, bold = true), WRAP, WRAP)
            gap(7)
            flex(text(detail, 11f, if (active) ink else Palette.muted, bold = active,
                gravity = Gravity.END, lines = 2), MATCH)
        }, MATCH, header)
        val faces = pokerCards(cards ?: List(3) { null }, height, emptySlots = !concealed).apply {
            if (entering) {
                alpha = .35f
                translationY = -ui.dp(4).toFloat()
                animate().alpha(1f).translationY(0f).setDuration(220).start()
            }
        }
        expandTableArea(this, faces)
    }

    private fun UiKit.bettingArea() = column().apply {
        val compact = metrics.compact
        put(row().apply {
            flex(wagerTile("底注", "ANTE", game.ante, side = false))
            rule(Palette.ink)
            flex(wagerTile("对子副注", "PAIR PLUS", game.pairPlus, side = true))
        }, MATCH, if (compact) 59 else 73)
        rule(Palette.line)
        put(phaseHeading("已下注 ${amount(game.ante + game.pairPlus)}", "预留跟注 ${amount(game.ante)}"), MATCH, 35)
    }

    private fun UiKit.wagerTile(title: String, code: String, total: Long, side: Boolean) = column().apply {
        val next = game.place(chip, side)
        val fill = when {
            total == 0L -> Palette.card
            side -> Palette.red
            else -> Palette.ink
        }
        val color = if (total == 0L) Palette.ink else Palette.card
        gravity = Gravity.CENTER_VERTICAL
        pad(9, 4)
        put(row().apply {
            flex(text(title, if (metrics.compact) 13f else 16f, color, bold = true), WRAP)
            put(text(amount(total), if (metrics.compact) 14f else 20f, color, bold = true, mono = true), WRAP, WRAP)
        })
        if (!metrics.compact) put(label(code, 8f, color))
        put(text(if (next != null) "点按加 ${amount(chip)}" else "所选筹码不可下注", 10f, color))
        press(next?.let { { apply(it); Unit } }, "$title，已押 ${amount(total)}，" +
            if (next != null) "加 ${amount(chip)}" else "可用筹码不足",
            fill = fill, light = total != 0L)
    }

    private fun UiKit.decisionCards() = row().apply {
        flex(decisionCell("跟注", "追加 ${amount(game.ante)} 筹码", Palette.onRed, Palette.red))
        rule(Palette.line)
        flex(decisionCell("弃牌", "净额 ${signedAmount(-game.ante - game.pairPlus)}", Palette.card, Palette.ink))
    }

    private fun UiKit.decisionCell(title: String, detail: String, fill: Int, tone: Int) = column().apply {
        setBackgroundColor(fill)
        pad(9, 4)
        gravity = Gravity.CENTER_VERTICAL
        put(text(title, 11f, Palette.muted))
        put(text(detail, if (metrics.compact) 13f else 18f, tone, bold = true, lines = 2))
    }

    private fun UiKit.resultStrip(result: ThreePokerResult) = tableMetrics(
        "本手净额" to signedAmount(result.net),
        "返还筹码" to amount(game.ante + game.pairPlus + (if (result.folded) 0 else game.ante) + result.net),
    )

    override fun UiKit.sideArea(): View {
        val panel = if (infoTab == 1) payoutGuide() else {
            val result = game.result
            val hand = game.hand
            when {
                result != null -> receipt(result)
                hand != null -> outlook(hand)
                else -> ticket()
            }
        }
        return tableSidebar(TABS, infoTab, if (metrics.compact && metrics.wide) 35 else 46,
            { next -> infoTab = next; refresh() }, panel, inline = true)
    }

    private fun UiKit.ticket() = column().apply {
        put(sidebarHeading("本手注单"))
        expandTableArea(this, infoRow("底注", amount(game.ante)))
        rule(Palette.line)
        expandTableArea(this, infoRow("对子副注", amount(game.pairPlus)))
        rule(Palette.line)
        expandTableArea(this, infoRow("跟注预留", amount(game.ante)))
        rule(Palette.ink)
        if (metrics.height >= 560) {
            put(sidebarHeading("比牌规则"))
            expandTableArea(this, infoRow("庄家资格", "Q 高牌或更强"))
            rule(Palette.line)
            expandTableArea(this, infoRow("跟注金额", "与底注相同"))
            rule(Palette.line)
            expandTableArea(this, infoRow("庄家未达资格", "底注赢，跟注退回"))
        }
        put(tableNote("底注看牌后再决定是否跟注。只押对子副注时，发牌后按自己的牌型结算。"))
    }

    private fun UiKit.outlook(hand: ThreePokerHand, compact: Boolean = false) = column().apply {
        setBackgroundColor(Palette.card)
        val counts = dealerCounts
        val total = counts?.values?.sum() ?: 0
        put(sidebarHeading("跟注结果分布", if (counts != null) "${count(total)} 种庄家牌" else "计算中"))
        put(outlookRow("庄家情形", "概率", "本手净额", headings = true, compact = compact))
        for (comparison in ThreePokerComparison.entries) {
            rule(Palette.line)
            val probability = if (counts == null) "—" else String.format(Locale.US, "%.1f%%", counts.getValue(comparison) * 100.0 / total)
            val profit = comparison.settlement(hand.ante, hand.pairPlus, hand.playerScore.kind).net
            val label = if (comparison == ThreePokerComparison.TIE) "主注平手" else comparison.title
            expandTableArea(this, outlookRow(label, probability, signedAmount(profit), compact = compact))
        }
        if (compact) return@apply
        rule(Palette.ink)
        put(tableNote("按你的三张牌枚举庄家牌。净额含底注、跟注、副注与底注奖励。"))
        val score = hand.playerScore
        if (hand.pairPlus == 0L) {
            val meets = score.kind != ThreeCardKind.HIGH_CARD || compareRanks(score.ranks, listOf(12, 6, 4)) >= 0
            expandTableArea(this, infoRow("Q–6–4 跟注基准", if (meets) "已达到" else "低于基准"))
        }
    }

    private fun UiKit.outlookRow(
        label: String, probability: String, net: String, headings: Boolean = false, compact: Boolean = false,
    ) = row().apply {
        pad(8, if (compact) 4 else 7)
        val tone = if (headings) Palette.muted else Palette.ink
        flex(text(label, 12f, tone, lines = 2), WRAP, 1.6f)
        flex(text(probability, 11f, tone, mono = !headings), WRAP)
        flex(text(net, 12f, tone, bold = !headings, mono = !headings, gravity = Gravity.END), WRAP)
    }

    private fun UiKit.receipt(result: ThreePokerResult) = column().apply {
        put(sidebarHeading("结算明细", result.title))
        if (game.ante > 0) {
            expandTableArea(this, resultRow("底注", result.anteNet))
            rule(Palette.line)
            if (!result.folded) {
                expandTableArea(this, resultRow("跟注", result.playNet))
                rule(Palette.line)
                expandTableArea(this, resultRow("底注奖励", result.bonus))
                rule(Palette.line)
            }
        }
        if (game.pairPlus > 0) {
            expandTableArea(this, resultRow("对子副注", result.pairNet))
            rule(Palette.line)
        }
        expandTableArea(this, resultRow("本手净额", result.net))
    }

    private fun UiKit.payoutGuide() = column().apply {
        put(sidebarHeading("牌型强弱", "净赔率"))
        put(outlookRow("牌型", "对子副注", "底注奖励", headings = true))
        for (kind in ThreeCardKind.entries.reversed()) {
            rule(Palette.line)
            expandTableArea(this, outlookRow(kind.title, if (kind.pairPlusProfit > 0) "${kind.pairPlusProfit}:1" else "—",
                if (kind.anteBonus > 0) "${kind.anteBonus}:1" else "—"))
        }
        put(tableNote("顺子大于同花。底注奖励在跟注后按你的牌型发放。"))
    }

    override fun UiKit.actions(): View = when {
        game.inPlay -> tableFooter(null,
            GameAction("弃牌", { advance(game.fold()) }),
            GameAction("跟注 · ${amount(game.ante)}", if (game.canPlay) ({ advance(game.play(), animate = true) }) else null, main = true),
        )
        game.result != null -> tableFooter(null,
            GameAction("沿用注单", if (game.reuseBets() != null) ({ advance(game.reuseBets()) }) else null),
            GameAction("下一手", { advance(game.next()) }, main = true),
        )
        else -> tableFooter(
            wagerButtons(chip, available(game), true) { chip = it; refresh() },
            GameAction("撤销", if (game.placed.isNotEmpty()) ({ apply(game.undoBet()) }) else null),
            GameAction("清空", if (game.canDeal) ({ apply(game.clearBets()) }) else null),
            GameAction("发牌", if (game.canDeal) ({ advance(game.deal(), animate = true) }) else null, main = true),
        )
    }

    private fun advance(next: ThreePokerState?, animate: Boolean = false) {
        if (next == null) return
        val previous = infoTab
        infoTab = 0
        freshCards = animate && preferences.motion
        if (!apply(next, showTop = true)) {
            infoTab = previous
            freshCards = false
        }
    }

    private fun stakeSummary() = "底注 ${amount(game.ante)} · 副注 ${amount(game.pairPlus)}"

    private fun scoreText(score: ThreeCardScore?): String {
        if (score == null) return ""
        val first = rankLabel(if (score.ranks.first() == 14) 1 else score.ranks.first())
        return when (score.kind) {
            ThreeCardKind.HIGH_CARD -> score.ranks.joinToString("–") { rankLabel(if (it == 14) 1 else it) } + " 高牌"
            ThreeCardKind.PAIR -> "对 $first"
            else -> score.kind.title
        }
    }

    private companion object {
        val TABS = listOf(TableTab("本手", Glyph.CARDS), TableTab("返还", Glyph.BARS))
    }
}
