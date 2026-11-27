package app.swiss.baccarat.table

import app.swiss.baccarat.*

import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout

internal class TablePanels(
    private val ui: UiKit,
    private val metrics: Metrics,
    private val state: GameState,
    private val selectedChip: Int,
    private val revealStep: Int?,
    private val place: (Bet) -> Unit,
    private val choosePair: (PairSide) -> Unit,
) {
    private val compact = metrics.compact
    private val dealing = revealStep != null

    fun table(): View = with(ui) {
        val hand = state.last?.hand?.takeIf { state.showingResult }
        val shown = revealStep ?: 6
        val playerShown = ((shown + 1) / 2).coerceAtMost(2) + if (shown >= 5 && hand?.player?.size == 3) 1 else 0
        val bankerThirdStep = if (hand?.player?.size == 3) 6 else 5
        val bankerShown = (shown / 2).coerceAtMost(2) + if (shown >= bankerThirdStep) 1 else 0

        column().apply {
            val hands = row().apply {
                flex(handSide(Outcome.PLAYER, hand?.player.orEmpty().take(playerShown), hand?.winner,
                    revealStep?.let { it == 1 || it == 3 || (it == 5 && hand?.player?.size == 3) }))
                rule(Palette.line)
                flex(handSide(Outcome.BANKER, hand?.banker.orEmpty().take(bankerShown), hand?.winner,
                    revealStep?.let { it == 2 || it == 4 || (it == bankerThirdStep && hand?.banker?.size == 3) }))
            }
            flex(hands)
            rule(Palette.ink)
            put(status(), MATCH, if (metrics.short) 30 else if (compact) 35 else 45)
            rule(Palette.line)
            put(bets(), MATCH, if (metrics.short) 67 else if (compact) 79 else 108)
            if (!metrics.short) {
                rule(Palette.line)
                put(rankBets(), MATCH, if (metrics.wide) 36 else 44)
            }
        }
    }

    private fun handSide(
        side: Outcome,
        cards: List<Card>,
        winner: Outcome?,
        animateLast: Boolean?,
    ): View = with(ui) {
        column().apply {
            val sidePadding = if (metrics.narrow || compact) 10 else 15
            val topPadding = if (metrics.short) 6 else if (compact) 9 else 18
            setPadding(dp(sidePadding), dp(topPadding), dp(sidePadding), dp(if (compact) 7 else 15))
            setBackgroundColor(if (side == Outcome.PLAYER) Palette.panel else Palette.road)
            put(row().apply {
                put(text(side.title, if (compact) 21f else 28f, bold = true), WRAP, MATCH)
                gap(if (metrics.narrow) 4 else 6)
                flex(label(side.english, if (compact || metrics.narrow) 9f else 11f), MATCH)
                if (cards.isNotEmpty()) {
                    val score = cards.sumOf { it.points } % 10
                    put(text(score.toString(), if (compact) 22f else 33f,
                        color = if (!dealing && winner == side) side.color else Palette.ink,
                        bold = true, mono = true, gravity = Gravity.END).apply {
                        contentDescription = "${side.title}家 ${score} 点"
                    }, WRAP, MATCH)
                }
            }, MATCH, if (metrics.short) 25 else if (compact) 29 else 36)
            gap(if (metrics.short) 3 else if (compact) 5 else 11)
            flex(row().apply {
                gravity = Gravity.CENTER
                val count = maxOf(2, cards.size)
                for (slot in 0 until count) {
                    if (slot > 0) gap(if (metrics.short) 3 else if (cards.size == 3) 5 else 8)
                    val card = cards.getOrNull(slot)
                    val view = CardView(context, card, !dealing && winner == side)
                    if (animateLast == true && card != null && slot == cards.lastIndex) {
                        view.scaleX = 0.64f
                        view.alpha = 0.64f
                        view.animate().alpha(1f).scaleX(1f).setDuration(140).start()
                    }
                    flex(view)
                }
            })
        }
    }

    private fun status(): View = with(ui) {
        val round = state.last
        val result = round != null && state.showingResult && !dealing
        val main: String
        val tail: String
        val accent: Int
        when {
            dealing -> {
                main = "发牌中"
                tail = ""
                accent = Palette.red
            }
            result -> {
                val hand = round.hand
                val winner = if (hand.winner == Outcome.TIE) "和局" else "${hand.winner.title}赢"
                val pairs = listOfNotNull(
                    "闲${hand.player.first().label}对子".takeIf { hand.playerPair },
                    "庄${hand.banker.first().label}对子".takeIf { hand.bankerPair },
                )
                main = (listOf(winner) + pairs).joinToString(" · ")
                tail = if (round.staked == 0) "练习局" else signedAmount(round.net)
                accent = hand.winner.color
            }
            state.needsShoe -> {
                main = "本靴结束"
                tail = "请换牌靴"
                accent = Palette.red
            }
            state.staked != 0 -> {
                main = "本局已押"
                tail = count(state.staked)
                accent = Palette.red
            }
            else -> {
                main = "选择筹码，点按下注区"
                tail = ""
                accent = Palette.ink
            }
        }
        row().apply {
            pad(if (compact) 10 else 12)
            setBackgroundColor(Palette.card)
            put(View(context).apply { setBackgroundColor(accent) }, 5, 5)
            gap(8)
            flex(text(main, if (compact) 12f else 13f, color = accent, bold = true), MATCH)
            if (tail.isNotEmpty()) {
                gap(6)
                put(text(tail, if (compact) 12f else 14f, bold = true, mono = result && round?.staked != 0,
                    gravity = Gravity.END), WRAP, MATCH)
            }
            if (metrics.short) {
                gap(6)
                put(rankTile(PairSide.PLAYER, inline = true), 57, MATCH)
                put(rankTile(PairSide.BANKER, inline = true), 57, MATCH)
            }
        }
    }

    private fun rankBets(): View = with(ui) {
        row().apply {
            flex(rankTile(PairSide.PLAYER))
            rule(Palette.line)
            flex(rankTile(PairSide.BANKER))
        }
    }

    private fun rankTile(side: PairSide, inline: Boolean = false): View = with(ui) {
        val shown = if (state.showingResult && !dealing) state.last?.rankPairs.orEmpty() else state.pendingRankPairs
        val staked = shown.entries.sumOf { (bet, stake) -> if (bet.side == side) stake else 0 }
        val action = if (dealing || state.needsShoe) null else { { choosePair(side) } }
        val caption = if (inline) "${side.title}指定" else "${side.title}指定对子"
        row().apply {
            pad(if (inline) 4 else if (metrics.narrow) 7 else 10)
            val tint = if (action == null) Palette.muted else if (side == PairSide.BANKER) Palette.red else Palette.ink
            flex(text(caption, if (inline) 10f else 12f, tint, bold = true, gravity = if (inline) Gravity.CENTER else Gravity.START), MATCH)
            if (!inline) {
                gap(3)
                val value = if (staked > 0) count(staked) else "$RANK_PAIR_ODDS:1"
                put(label(value, 10f, if (staked > 0) tint else Palette.muted), WRAP, MATCH)
            }
            press(action, "${side.title}指定对子，赔率 $RANK_PAIR_ODDS:1" + if (staked > 0) "，已押 ${count(staked)}" else "",
                fill = if (staked > 0) Palette.panel else Palette.paper)
        }
    }

    private fun bets(): View = with(ui) {
        row().apply {
            Bet.entries.forEachIndexed { index, bet ->
                if (index > 0) rule(Palette.line)
                val weight = when (bet) {
                    Bet.PLAYER, Bet.BANKER -> 1.25f
                    Bet.TIE -> 0.82f
                    else -> 0.88f
                }
                flex(tile(bet), weight = weight)
            }
        }
    }

    private fun tile(bet: Bet): View = with(ui) {
        val fill = when (bet) {
            Bet.PLAYER -> Palette.ink
            Bet.BANKER -> Palette.red
            else -> Palette.card
        }
        val light = bet == Bet.PLAYER || bet == Bet.BANKER
        val titleColor = if (light) Palette.card else Palette.ink
        val subColor = when (bet) {
            Bet.PLAYER -> Palette.paper
            Bet.BANKER -> Palette.onRed
            else -> Palette.muted
        }
        val sideBet = bet == Bet.PLAYER_PAIR || bet == Bet.BANKER_PAIR
        val isResult = state.showingResult && !dealing
        val wager = if (isResult) state.last?.bets?.get(bet) else state.pending[bet]
        val active = wager != null && !isResult
        val size = when {
            sideBet && (compact || metrics.narrow) -> 12f
            sideBet -> 14f
            compact -> 23f
            else -> 31f
        }
        val oddsLabel = "赔率 ${bet.odds}"
        val actionLabel = "${bet.title}，$oddsLabel" + if (wager != null) "，已押 ${count(wager)}" else ""
        val title = text(bet.title, size, titleColor, bold = true, gravity = Gravity.CENTER)
        val english = text(bet.english, if (compact || metrics.narrow) 8f else 9f,
            subColor, bold = true, mono = true, gravity = Gravity.CENTER)
        val odds = text(bet.odds, if (compact) 9f else 11f, subColor, bold = true, mono = true, gravity = Gravity.CENTER)
        column().apply {
            gravity = Gravity.CENTER
            setPadding(dp(1), 0, dp(1), 0)
            put(title)
            gap(if (compact) 1 else 3)
            put(english)
            gap(if (compact) 2 else 5)
            if (wager != null) {
                val chip = text(count(wager), if (compact) 10f else 13f,
                    if (light) fill else Palette.card, bold = true, mono = true, gravity = Gravity.CENTER).apply {
                    pad(4)
                    setBackgroundColor(if (light) Palette.card else Palette.ink)
                }
                put(chip, WRAP, if (compact) 14 else 19)
                if (!compact) {
                    gap(3)
                    put(odds)
                }
            } else {
                put(odds)
            }
            val action = if (dealing || state.needsShoe) null else { { place(bet) } }
            press(action, actionLabel, fill = fill, border = if (light) Palette.card else Palette.red,
                stroke = if (active) 2 else 0, light = light)
            isSelected = active
        }
    }

    fun footer(
        chooseChip: (Int) -> Unit,
        clear: (() -> Unit)?,
        repeat: (() -> Unit)?,
        primary: () -> Unit,
    ): View = with(ui) {
        val inline = metrics.width >= if (compact) 520 else 650
        val buttonHeight = if (metrics.short) 44 else 46
        val chips = chipGroup(inline, chooseChip)
        val primaryLabel = when {
            dealing -> "发牌中"
            state.needsShoe -> "换牌靴"
            state.showingResult -> "下一局"
            else -> "发牌"
        }
        val primaryIcon = when {
            state.needsShoe && !dealing -> Glyph.SHOE
            state.showingResult && !dealing -> Glyph.NEXT
            else -> Glyph.PLAY
        }
        val actions = row().apply {
            flex(button("清除", Glyph.CLEAR, small = inline, action = clear), buttonHeight)
            gap(if (inline) 6 else 8)
            flex(button("重押", Glyph.REPEAT, small = inline, action = repeat), buttonHeight)
            gap(if (inline) 6 else 8)
            flex(button(primaryLabel, primaryIcon, prominent = true, action = primary.takeUnless { dealing }),
                buttonHeight, if (inline) 1.55f else 1.6f)
        }
        if (inline) {
            row().apply {
                flex(chips, buttonHeight, 1.27f)
                gap(10)
                put(View(context).apply { setBackgroundColor(Palette.ink) }, 1, 25)
                gap(10)
                flex(actions, buttonHeight, 1f)
            }
        } else {
            column().apply {
                put(chips, MATCH, if (compact) 36 else 42)
                gap(6)
                put(actions, MATCH, buttonHeight)
            }
        }
    }

    private fun chipGroup(inline: Boolean, chooseChip: (Int) -> Unit): LinearLayout = with(ui) {
        row().apply {
            val labels = column().apply {
                gravity = Gravity.CENTER_VERTICAL
                put(text("筹码", 12f, bold = true))
                if (inline || !metrics.narrow) {
                    gap(2)
                    put(label("CHIPS", 8f))
                }
            }
            put(labels, if (inline) 44 else if (metrics.narrow) 35 else 46, MATCH)
            CHIP_VALUES.forEachIndexed { index, chip ->
                if (index > 0) gap(if (inline) 5 else 6)
                val selected = selectedChip == chip
                flex(choice(chip.toString(), "$chip 筹码", selected) { chooseChip(chip) })
            }
        }
    }
}
