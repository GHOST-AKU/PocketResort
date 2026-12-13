package app.swiss.baccarat.table

import app.swiss.baccarat.*

import android.app.AlertDialog
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.Toast
import android.window.OnBackInvokedDispatcher
import kotlin.math.roundToInt

internal class BaccaratActivity : ChipSessionActivity() {
    override val catBusy get() = screen != Screen.GAME || revealStep != null
    private enum class Page(val label: String, val english: String, val glyph: Glyph) {
        TABLE("牌桌", "TABLE", Glyph.CARDS),
        ROADS("路单", "ROADS", Glyph.ROAD),
        STATS("统计", "STATS", Glyph.BARS),
        HISTORY("记录", "HISTORY", Glyph.LIST),
    }

    private enum class Screen { GAME, HELP }

    private lateinit var local: ChipDenomination
    private val preferences by lazy { ResortPreferences(this) }
    private var appliedOptions: ResortOptions? = null
    private var selectedChip: Int
        get() = local.chip.takeIf { it in 1L..Int.MAX_VALUE }?.toInt()?.takeIf { it in CHIP_VALUES } ?: 100
        set(value) { local.chip = value.toLong() }
    private lateinit var ui: UiKit
    private lateinit var root: FrameLayout
    private lateinit var session: TableSession<GameState>
    private val game get() = session.state
    private var metrics = Metrics(0, 0, false)
    private var screen = Screen.GAME
    private var page = Page.TABLE
    private var companion = Page.ROADS
    private var revealStep: Int? = null
    private var preDealBalance = 0L
    private val handler = Handler(Looper.getMainLooper())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        appliedOptions = preferences.snapshot()
        local = ChipDenomination(this, "baccarat")
        ui = UiKit(this)
        session = openChipSession(savedInstanceState, { GameState(availableBank = it) }, GameState::availableBank,
            { it.history.isNotEmpty() && it.staked == 0 })
        screen = enumValueOr(savedInstanceState?.getString("screen"), Screen.GAME)
        page = enumValueOr(savedInstanceState?.getString("page"), Page.TABLE)
        companion = enumValueOr(savedInstanceState?.getString("companion"), Page.ROADS)

        if (Build.VERSION.SDK_INT >= 33) {
            onBackInvokedDispatcher.registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT) { goBack() }
        }
        root = resortRoot(::resize)
        val configuration = resources.configuration
        metrics = screenMetrics(configuration.screenWidthDp, configuration.screenHeightDp)
        setContentView(root)
        configureResortWindow()
        render()
        root.requestApplyInsets()
    }

    override fun onResume() {
        super.onResume()
        val next = preferences.snapshot()
        if (next != appliedOptions) {
            appliedOptions = next
            metrics = screenMetrics(metrics.width, metrics.height)
            render()
        }
    }

    private inline fun <reified E : Enum<E>> enumValueOr(value: String?, fallback: E): E =
        enumValues<E>().firstOrNull { it.name == value } ?: fallback

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString("screen", screen.name)
        outState.putString("page", page.name)
        outState.putString("companion", companion.name)
        super.onSaveInstanceState(outState)
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    @Deprecated("Used on Android versions before API 33")
    override fun onBackPressed() = goBack()

    private fun goBack() {
        when (screen) {
            Screen.HELP -> open(Screen.GAME)
            Screen.GAME -> when {
                revealStep != null -> Unit
                page != Page.TABLE && !metrics.wide -> switch(Page.TABLE)
                else -> finish()
            }
        }
    }

    private fun resize() {
        val density = resources.displayMetrics.density
        val width = ((root.width - root.paddingLeft - root.paddingRight) / density).roundToInt()
        val height = ((root.height - root.paddingTop - root.paddingBottom) / density).roundToInt()
        if (width <= 0 || height <= 0) return
        val next = screenMetrics(width, height)
        if (next != metrics || root.childCount == 0) {
            metrics = next
            render()
        }
    }

    private fun screenMetrics(width: Int, height: Int) =
        Metrics(width, height, preferences.twoPanes && width >= 635 && width > height * 1.2)

    private fun open(target: Screen) {
        screen = target
        if (target == Screen.GAME) resize()
        render()
    }

    private fun render(direction: Int = 0) = with(ui) {
        if (metrics.width == 0) return@with
        val reference = ReferencePanels(ui, metrics)
        val content = column().apply {
            if (screen == Screen.GAME) {
                put(topBar(), MATCH, if (metrics.short) 49 else if (metrics.compact) 58 else 65)
                rule(Palette.ink)
                put(metadata(), MATCH, if (metrics.short) 30 else if (metrics.compact) 35 else 43)
                rule(Palette.ink)
                val table = TablePanels(ui, metrics, game, selectedChip, revealStep, ::placeBet, ::chooseRankPair)
                flex(workspace(table, reference, direction))
                if (metrics.wide || page == Page.TABLE) {
                    rule(Palette.ink)
                    put(column().apply {
                        val y = if (metrics.short) 5 else if (metrics.compact) 7 else 10
                        pad(metrics.gutter, y)
                        put(table.footer(::chooseChip, clearAction(), repeatAction(), ::primary))
                    })
                }
            } else {
                put(secondaryBar("玩法说明", "HOW TO PLAY"), MATCH, if (metrics.compact) 49 else 65)
                rule(Palette.ink)
                flex(reference.help())
            }
        }
        root.removeAllViews()
        root.addView(content, FrameLayout.LayoutParams(MATCH, MATCH))
    }

    private fun topBar(): View = with(ui) {
        row().apply {
            pad(metrics.gutter)
            put(iconButton(Glyph.BACK, "返回游戏选择", ::finish), 38, MATCH)
            gap(if (metrics.short) 8 else 10)
            put(column().apply {
                gravity = Gravity.CENTER_VERTICAL
                put(text("百家乐", if (metrics.short) 23f else 28f, bold = true), WRAP)
                gap(2)
                put(label("BACCARAT", if (metrics.short) 8f else 10f, Palette.ink), WRAP)
            }, if (metrics.short) 79 else 96, MATCH)
            if (metrics.width >= 425) {
                gap(14)
                put(View(context).apply { setBackgroundColor(Palette.ink) }, 1, 30)
                gap(12)
                put(column().apply {
                    gravity = Gravity.CENTER_VERTICAL
                    put(text("单机模式", 12f, bold = true), WRAP)
                    gap(2)
                    put(label("OFFLINE", 8f), WRAP)
                }, 58, MATCH)
            }
            flex(View(context))
            val shoeAction: (() -> Unit)? = if (revealStep == null) ::confirmNewShoe else null
            val help: (() -> Unit)? = if (revealStep == null) ({ open(Screen.HELP) }) else null
            val settings: (() -> Unit)? = if (revealStep == null) ({
                startActivity(Intent(this@BaccaratActivity, SettingsActivity::class.java))
            }) else null
            put(iconButton(Glyph.SHOE, "换牌靴", shoeAction), 42, MATCH)
            put(iconButton(Glyph.HELP, "查看百家乐玩法", help), 42, MATCH)
            val loungeAction: (() -> Unit)? = if (revealStep == null) ::openTableLounge else null
            put(iconButton(Glyph.DRINK, "桌边点单", loungeAction), 38, MATCH)
            put(iconButton(Glyph.SETTINGS, "全局设置", settings), 42, MATCH)
        }
    }

    private fun secondaryBar(title: String, english: String): View = with(ui) {
        row().apply {
            pad(metrics.gutter)
            put(iconButton(Glyph.BACK, "返回", ::goBack), 44, MATCH)
            gap(8)
            flex(column().apply {
                gravity = Gravity.CENTER_VERTICAL
                put(text(title, if (metrics.compact) 21f else 27f, bold = true))
                gap(2)
                put(label(english, 9f))
            })
        }
    }

    private fun metadata(): View = with(ui) {
        val latest = game.last
        val round = when {
            latest?.shoe != game.shoeNumber -> 1
            game.showingResult -> latest.number
            else -> latest.number + 1
        }
        val balance = if (revealStep == null) game.available else preDealBalance
        row().apply {
            pad(metrics.gutter)
            flex(row().apply {
                put(label("靴", if (metrics.short) 9f else 10f), WRAP, MATCH)
                gap(5)
                put(text(index(game.shoeNumber), if (metrics.short) 12f else 14f, bold = true, mono = true),
                    WRAP, MATCH)
                gap(10)
                put(text("/", 12f, Palette.muted, mono = true), WRAP, MATCH)
                gap(10)
                put(label("局", if (metrics.short) 9f else 10f), WRAP, MATCH)
                gap(5)
                put(text(index(round), if (metrics.short) 12f else 14f, bold = true, mono = true), WRAP, MATCH)
                if (metrics.width < 405 && metrics.width >= 345) {
                    gap(12)
                    put(label("单机", 9f), WRAP, MATCH)
                }
            })
            put(label("余额", if (metrics.short) 9f else 10f), WRAP, MATCH)
            gap(8)
            put(text(amount(balance), if (metrics.short) 15f else 19f,
                bold = true, mono = true, gravity = Gravity.END).apply {
                contentDescription = "余额 ${amount(balance)} 筹码"
            }, WRAP, MATCH)
        }
    }

    private fun workspace(table: TablePanels, reference: ReferencePanels, direction: Int): View = with(ui) {
        val visible = if (metrics.wide && page == Page.TABLE) companion else page
        val rounds = if (revealStep == null) game.history else game.history.dropLast(1)
        val currentShoe = rounds.takeLastWhile { it.shoe == game.shoeNumber }
        val shownBalance = if (revealStep == null) game.availableBank else preDealBalance + (game.last?.staked ?: 0) * 100L
        fun widget(target: Page): View = when (target) {
            Page.TABLE -> table.table()
            Page.ROADS -> reference.roads(currentShoe, game.shoeNumber)
            Page.STATS -> reference.stats(rounds, shownBalance, currentShoe.size)
            Page.HISTORY -> reference.history(rounds, ::showRound)
        }

        val pages = if (metrics.wide) Page.entries.drop(1) else Page.entries
        val gesture: (Int) -> Unit = { swipe ->
            val target = pages.getOrNull(pages.indexOf(visible) + swipe)
            if (target != null) switch(target, swipe)
        }
        val deck = column().apply {
            put(tabs(pages, visible), MATCH, if (metrics.short) 34 else if (metrics.wide) 38 else 46)
            rule(Palette.ink)
            flex(SwipeFrame(context, gesture).apply {
                val child = widget(visible)
                addView(child, FrameLayout.LayoutParams(MATCH, MATCH))
                if (direction != 0 && preferences.motion) slide(child, direction)
            })
        }
        if (metrics.wide) {
            row().apply {
                flex(SwipeFrame(context, gesture).apply {
                    addView(table.table(), FrameLayout.LayoutParams(MATCH, MATCH))
                }, weight = 1.85f)
                rule(Palette.ink)
                flex(deck, weight = 1f)
            }
        } else {
            deck
        }
    }

    private fun slide(view: View, direction: Int) {
        view.translationX = (direction * ui.dp(18)).toFloat()
        view.alpha = 0.7f
        view.animate().alpha(1f).translationX(0f).setDuration(175).start()
    }

    private fun tabs(pages: List<Page>, selected: Page): View = with(ui) {
        row().apply {
            for (target in pages) {
                val active = target == selected
                val tint = if (active) Palette.ink else Palette.muted
                flex(column().apply {
                    put(row().apply {
                        gravity = Gravity.CENTER
                        if (!metrics.short || !metrics.wide) {
                            put(icon(target.glyph, tint, 14), 15, MATCH)
                            gap(4)
                        }
                        put(text(target.label, if (metrics.short) 12f else 13f, tint, bold = active), WRAP, MATCH)
                    }, MATCH, if (metrics.short) 31 else if (metrics.wide) 35 else 43)
                    put(View(context).apply { setBackgroundColor(if (active) Palette.red else Palette.paper) }, MATCH, 3)
                    press({ switch(target) }, target.label)
                    isSelected = active
                })
            }
        }
    }

    private fun switch(target: Page, direction: Int = 0) {
        if (revealStep != null) return
        val current = if (metrics.wide && page == Page.TABLE) companion else page
        if (current == target) return
        page = target
        if (target != Page.TABLE) companion = target
        render(if (direction != 0) direction else if (target.ordinal > current.ordinal) 1 else -1)
    }

    private fun chooseChip(chip: Int) {
        if (revealStep != null || selectedChip == chip) return
        selectedChip = chip
        tick()
        render()
    }

    private fun placeBet(bet: Bet) {
        if (revealStep != null) return
        acceptWager(game.place(bet, selectedChip))
    }

    private fun acceptWager(next: GameState?): Boolean {
        if (next == null) {
            Toast.makeText(this, "可用筹码不足", Toast.LENGTH_SHORT).show()
            return false
        }
        if (!update(next)) return false
        tick()
        return true
    }

    private fun chooseRankPair(side: PairSide) = with(ui) {
        if (revealStep != null || game.needsShoe) return@with
        val dialog = AlertDialog.Builder(this@BaccaratActivity)
            .setTitle("${side.title}指定对子")
            .setNegativeButton("取消", null)
            .create()
        val chip = selectedChip
        val content = column().apply {
            pad(18, 14)
            put(text("点按牌面下注 ${count(chip)} 筹码 · 赔率 $RANK_PAIR_ODDS:1", 13f, Palette.muted, lines = 2))
            gap(10)
            for (rowIndex in 0..2) {
                if (rowIndex > 0) gap(5)
                put(row().apply {
                    for (columnIndex in 0..4) {
                        if (columnIndex > 0) gap(5)
                        val rank = rowIndex * 5 + columnIndex + 1
                        if (rank > 13) {
                            flex(View(context))
                            continue
                        }
                        val pair = RankPair(side, rank)
                        val placed = game.pendingRankPairs[pair]
                        val ink = if (placed == null) Palette.ink else Palette.card
                        val action: () -> Unit = {
                            if (acceptWager(game.place(pair, chip))) dialog.dismiss()
                        }
                        flex(column().apply {
                            gravity = Gravity.CENTER
                            put(text(rankLabel(rank), 18f, ink, bold = true, mono = true, gravity = Gravity.CENTER))
                            if (placed != null) put(text(count(placed), 9f, ink, mono = true, gravity = Gravity.CENTER))
                            press(action, "${pair.title}，下注 ${count(chip)} 筹码" + if (placed == null) "" else "，已押 ${count(placed)}",
                                fill = if (placed == null) Palette.card else Palette.ink, stroke = 1,
                                light = placed != null)
                        }, 49)
                    }
                }, MATCH, 49)
            }
        }
        dialog.setView(bodyScroll(content))
        dialog.show()
    }

    private fun clearAction(): (() -> Unit)? = if (revealStep != null || game.staked == 0) null
        else { { update(game.clearWagers()) } }

    private fun repeatAction(): (() -> Unit)? {
        if (revealStep != null || game.needsShoe || (game.last?.staked ?: 0) == 0) return null
        return {
            val next = game.repeat()
            if (next == null) Toast.makeText(this, "余额不足，无法重押", Toast.LENGTH_SHORT).show()
            else update(next)
        }
    }

    private fun primary() {
        if (revealStep != null) return
        when {
            game.needsShoe -> update(game.newShoe())
            game.showingResult -> update(game.copy(showingResult = false))
            else -> {
                val settled = game.deal() ?: return
                preDealBalance = game.available
                if (preferences.motion) revealStep = 0
                if (!update(settled)) {
                    revealStep = null
                    return
                }
                if (revealStep != null) advanceReveal(settled.last!!.hand.cardsUsed)
            }
        }
        tick()
    }

    private fun advanceReveal(total: Int) {
        handler.postDelayed({
            val step = revealStep ?: return@postDelayed
            revealStep = if (step < total) step + 1 else null
            render()
            if (revealStep != null) advanceReveal(total)
        }, if (revealStep == 0) 85L else 145L)
    }

    private fun tick() {
        if (preferences.haptics) root.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
    }

    private fun update(next: GameState): Boolean {
        if (!commitTable(session, next, next.history.size > game.history.size)) return false
        render()
        return true
    }

    private fun confirmNewShoe() {
        AlertDialog.Builder(this)
            .setTitle("换一靴牌")
            .setMessage("开始新牌靴并清空当前路单。余额与历史记录会保留，未结算的投注会退回。")
            .setNegativeButton("取消", null)
            .setPositiveButton("换牌靴") { _, _ -> update(game.newShoe()) }
            .show()
    }

    private fun showRound(round: Round) {
        val hand = round.hand
        val winner = if (hand.winner == Outcome.TIE) "和局" else "${hand.winner.title}赢"
        val description = buildString {
            appendLine("闲  ${hand.player.joinToString("  ") { it.symbol + it.label }}    ${hand.playerScore} 点")
            appendLine("庄  ${hand.banker.joinToString("  ") { it.symbol + it.label }}    ${hand.bankerScore} 点")
            if (hand.playerPair || hand.bankerPair) {
                appendLine(listOfNotNull("闲对子".takeIf { hand.playerPair }, "庄对子".takeIf { hand.bankerPair }).joinToString(" · "))
            }
            appendLine()
            if (round.staked == 0) append("练习局")
            else {
                for ((bet, stake) in round.bets) {
                    appendLine("${bet.title}  ${count(stake)}  →  ${signedAmount(Baccarat.payout(hand, bet, stake))}")
                }
                for ((bet, stake) in round.rankPairs) {
                    appendLine("${bet.title}  ${count(stake)}  →  ${signedAmount(Baccarat.payout(hand, bet, stake))}")
                }
                append("净输赢  ${signedAmount(round.net)}")
            }
        }
        AlertDialog.Builder(this)
            .setTitle("靴 ${index(round.shoe)} / 局 ${index(round.number)} · $winner")
            .setMessage(description)
            .setPositiveButton("关闭", null)
            .show()
    }
}
