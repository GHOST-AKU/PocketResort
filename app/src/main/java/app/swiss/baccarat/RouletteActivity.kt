package app.swiss.baccarat

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.text.TextPaint
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.animation.LinearInterpolator
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import java.text.NumberFormat
import java.util.Locale
import app.swiss.baccarat.table.Palette

internal class RouletteActivity : ResortActivity() {
    override val catBusy get() = spinning
    private lateinit var local: ChipDenomination
    private lateinit var session: TableSession<RouletteState>
    private val game get() = session.state
    private var chip = 100L
    private var heldTable: RouletteState? = null
    private var wheelPreview: RouletteWheelView? = null
    private var spinFrame: RouletteSpinFrame? = null
    private var animator: ValueAnimator? = null
    private val spinning get() = heldTable != null
    private val visibleGame get() = heldTable ?: game
    private var tableScroll: ScrollView? = null
    private var showResult = false
    private var widget = 0
    private val metaHeight get() = if (metrics.short) 28 else 33
    private val horizontalTable get() = metrics.width >= 500 && metrics.width > metrics.height * 1.18
    private val twoPanes get() = preferences.twoPanes && horizontalTable && metrics.width >= 560
    private val inlineControls get() = horizontalTable && metrics.width >= 520
    private val sideInset get() = if (metrics.width >= 760) 20 else if (metrics.short || metrics.narrow) 12 else 16
    private val bodyInset get() = if (metrics.short) 8 else 11

    private val controlHeight get() = if (inlineControls) 52 else 92

    override fun onCreate(savedInstanceState: Bundle?) {
        local = ChipDenomination(this, "roulette_v1")
        chip = local.chip.takeIf { it in CHIP_VALUES } ?: 100L
        session = openChipSession(savedInstanceState, { RouletteState(balance = it / CENTS_PER_CHIP) },
            { it.balance * CENTS_PER_CHIP }, { it.history.isNotEmpty() && it.pending.isEmpty() })
        widget = savedInstanceState?.getInt("roulette_widget")?.coerceIn(WIDGETS.indices) ?: 0
        super.onCreate(savedInstanceState)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putInt("roulette_widget", widget)
        super.onSaveInstanceState(outState)
    }

    override fun onDestroy() {
        cancelAnimation()
        wheelPreview = null
        spinFrame = null
        heldTable = null
        super.onDestroy()
    }

    override fun createScreen(): View = with(ui) {
        val revealResult = showResult
        val position = if (revealResult) 0 else tableScroll?.scrollY ?: 0
        showResult = false
        tableScroll = null
        wheelPreview = null
        var resultTarget: View? = null
        column().apply {
            put(gameHeader("欧式轮盘", "EUROPEAN ROULETTE", ::showHelp), MATCH, gameHeaderHeight)
            rule(Palette.ink)
            val round = (visibleGame.history.firstOrNull()?.id ?: 0L) + 1L
            put(tableMetadata("第 ${chips(round)} 局 · 单零轮盘", "可用筹码", session.formatWholeBalance(visibleGame.available)), MATCH, metaHeight)
            rule(Palette.ink)
            val table = rouletteTable(
                visibleGame,
                landscape = horizontalTable,
                compact = metrics.short || metrics.narrow || (twoPanes && metrics.width < 680),
                onBet = if (spinning) null else { bet -> place(bet) },
                onCombinations = if (spinning) null else ::showCombinations,
            )
            val overview = tableSidebar(WIDGETS, widget, 34, ::selectWidget, wheelWidget(twoPanes),
                inline = !twoPanes)
            val bodyHeight = metrics.height - gameHeaderHeight - metaHeight - controlHeight - 3
            if (twoPanes) {
                val workspace = row().apply {
                    flex(column().apply {
                        setBackgroundColor(Palette.panel)
                        flex(column().apply {
                            pad(if (metrics.short) 7 else 10, 5)
                            flex(table)
                        })
                        rule(Palette.ink)
                        put(wagerStatus(), MATCH, 29)
                    }, weight = 1.85f)
                    rule(Palette.ink)
                    flex(overview)
                }
                val minimumHeight = if (visibleGame.balance == 0L) 280 else 248
                if (bodyHeight >= minimumHeight) {
                    flex(workspace)
                } else {
                    val scroll = bodyScroll(column().apply { put(workspace, MATCH, minimumHeight) })
                    tableScroll = scroll
                    flex(scroll)
                }
            } else {
                val scroll = bodyScroll(column().apply {
                    pad(sideInset, bodyInset)
                    if (horizontalTable) {
                        put(table, MATCH, (bodyHeight - bodyInset * 2).coerceAtLeast(200))
                        gap(bodyInset)
                        put(overview)
                        if (revealResult) resultTarget = overview
                    } else {
                        put(overview)
                        gap(bodyInset)
                        expandTableArea(this, table)
                    }
                })
                tableScroll = scroll
                flex(scroll)
            }
            put(controls())
        }.also { restoreScroll(tableScroll, position, resultTarget) }
    }

    private fun selectWidget(index: Int) {
        if (spinning) return
        widget = index
        refresh()
    }

    private fun wheelWidget(side: Boolean): View = when (widget) {
        1 -> roadPanel().let { if (side) ui.bodyScroll(it) else it }
        2 -> pendingPanel().let { if (side) ui.bodyScroll(it) else it }
        else -> overview(vertical = side)
    }

    private fun wagerStatus(): View = with(ui) {
        val shown = visibleGame
        val hint = when {
            spinning -> "轮盘转动中"
            shown.pending.isEmpty() -> "选择筹码，点按下注区"
            else -> "已选 ${count(shown.pending.size)} 个下注区"
        }
        tableMetadata("▪ $hint", "本局下注", chips(shown.staked)).apply {
            if (shown.pending.isNotEmpty() && !spinning) press(
                { selectWidget(2) }, "$hint，本局下注 ${chips(shown.staked)} 筹码", fill = Palette.card,
            )
        }
    }

    private fun roadPanel(): View = with(ui) {
        val rounds = visibleGame.history.take(28)
        val colors = RouletteColor.entries
        column().apply {
            put(sidebarHeading("最近开奖", "${count(rounds.size)} 局", (::showHistory).takeIf { rounds.isNotEmpty() }))
            rule(Palette.line)
            expandTableArea(this, column().apply {
                pad(7, 8)
                val marks = rounds.asReversed().map { round ->
                    val tone = RouletteRules.color(round.pocket)
                    TableMark(round.pocket.toString(), tone.ink, "${round.pocket}，${tone.title}")
                }
                expandTableArea(this, tableRoad(marks, columns = 7, rows = 4, rowHeight = metrics.roadRowHeight))
                gap(9)
                put(tableDistribution(colors.map { it.title }, colors.map { color ->
                    rounds.count { RouletteRules.color(it.pocket) == color }
                }, colors.map { it.ink }))
            })
        }
    }

    private fun pendingPanel(): View = with(ui) {
        val shown = visibleGame
        column().apply {
            put(sidebarHeading("本局注单", "${chips(shown.staked)} 筹码"))
            rule(Palette.line)
            if (shown.pending.isEmpty()) {
                put(tableNote("点按号码或场外区域添加下注。"))
                if (metrics.wide) {
                    put(sidebarHeading("下注类型", "净赔率"))
                    for ((odds, kinds) in RouletteKind.entries.groupBy { it.odds }.toSortedMap(reverseOrder())) {
                        rule(Palette.line)
                        expandTableArea(this, infoRow(kinds.joinToString(" · ") { it.title }, "$odds:1"))
                    }
                }
            }
            shown.pending.forEach { (bet, stake) ->
                put(row().apply {
                    pad(8, 6)
                    flex(column().apply {
                        put(text(bet.title, 12f, bold = true, lines = 2))
                        put(label("净赔 ${bet.kind.odds}:1", 10f))
                    }, WRAP)
                    gap(6)
                    put(text(chips(stake), 12f, Palette.red, bold = true, mono = true), WRAP, WRAP)
                })
                rule(Palette.line)
            }
        }
    }

    private fun restoreScroll(scroll: ScrollView?, position: Int, target: View?) {
        if (scroll == null || (position == 0 && target == null)) return
        scroll.addOnLayoutChangeListener(object : View.OnLayoutChangeListener {
            override fun onLayoutChange(view: View, left: Int, top: Int, right: Int, bottom: Int,
                oldLeft: Int, oldTop: Int, oldRight: Int, oldBottom: Int) {
                scroll.removeOnLayoutChangeListener(this)
                scroll.scrollTo(0, target?.top ?: position)
            }
        })
    }

    private fun overview(vertical: Boolean): View = with(ui) {
        val round = game.history.firstOrNull().takeUnless { spinning }
        val wheel = RouletteWheelView(this@RouletteActivity).apply {
            setBackgroundColor(Palette.panel)
            val frame = spinFrame
            when {
                frame != null -> showWheel(frame.offset, frame.ballAngle, frame.ballRadius)
                round != null -> showWheel(RouletteRim.landingOffset(round.pocket),
                    ballRadius = RouletteSpinMotion.POCKET_RADIUS, pocket = round.pocket)
                else -> showWheel(0f)
            }
        }
        wheelPreview = wheel
        column().apply {
            if (vertical) setBackgroundColor(Palette.card) else {
                background = outlined(Palette.card)
                pad(1, 1)
            }
            if (vertical) {
                put(sidebarHeading("单零转盘", "37 格"), MATCH, 30)
                rule(Palette.line)
                flex(wheel)
                rule(Palette.ink)
                put(resultFace(round), MATCH, if (metrics.short) 44 else 55)
            } else {
                put(row().apply {
                    flex(wheel, MATCH, 1.1f)
                    rule(Palette.ink)
                    flex(column().apply {
                        put(resultHeading(round != null), MATCH, 32)
                        rule(Palette.ink)
                        flex(resultFace(round))
                    }, MATCH)
                }, MATCH, if (metrics.short) 88 else 94)
            }
            rule(Palette.line)
            if (round != null) put(recent(), MATCH, if (metrics.short) 25 else 30)
            else put(sidebarHeading("最近开出"), MATCH, 25)
            if (!vertical) {
                rule(Palette.ink)
                put(chipSummary(), MATCH, if (metrics.short) 40 else 50)
            }
            if (visibleGame.balance == 0L) {
                rule(Palette.line)
                put(textButton("筹码账户", ::openSettings).apply { setTextColor(Palette.red) }, MATCH, 36)
            }
        }
    }

    private fun resultHeading(hasHistory: Boolean): View = with(ui) {
        row().apply {
            pad(8)
            flex(text("最近开出", 13f, bold = true))
            if (hasHistory) put(textButton("历史 ›", ::showHistory).apply {
                pad(0)
                textSize = 11f
                setTextColor(Palette.red)
                contentDescription = "查看轮盘历史"
            }, 43, MATCH)
        }
    }

    private fun resultFace(round: RouletteRound?): View = with(ui) {
        val tone = round?.let { RouletteRules.color(it.pocket) }
        val tile = text(round?.pocket?.toString() ?: "—", if (metrics.short) 26f else 31f,
            if (tone == null) Palette.muted else Palette.card, bold = true, mono = true, gravity = Gravity.CENTER).apply {
            setBackgroundColor(tone?.ink ?: Palette.panel)
        }
        row().apply {
            pad(8, if (metrics.short) 4 else 5)
            put(tile, if (metrics.narrow) 37 else 44, MATCH)
            gap(8)
            flex(column().apply {
                gravity = Gravity.CENTER_VERTICAL
                if (round == null) {
                    put(text(if (spinning) "轮盘转动中" else "尚无结果", 11f, Palette.muted))
                } else {
                    put(text(RouletteRules.color(round.pocket).title, 12f, bold = true))
                    gap(3)
                    put(text("净输赢 ${signedChips(round.net)}", 11f, netColor(round.net), bold = true).fitValue())
                }
            })
        }
    }

    private fun chipSummary(): View = with(ui) {
        val table = visibleGame
        row().apply {
            flex(column().apply {
                pad(8)
                gravity = Gravity.CENTER_VERTICAL
                put(label("可用筹码", 10f))
                gap(3)
                put(text(session.formatWholeBalance(table.available), 16f, bold = true, mono = true).fitValue())
            })
            rule(Palette.line)
            flex(column().apply {
                pad(8)
                gravity = Gravity.CENTER_VERTICAL
                put(label(if (table.pending.isEmpty()) "本局下注" else "本局下注 ›", 10f))
                gap(3)
                val ink = if (table.staked > 0) Palette.red else Palette.ink
                put(text(chips(table.staked), 16f, ink, bold = true, mono = true).fitValue())
                if (table.pending.isNotEmpty()) press(::showPending, "查看本局下注，${chips(table.staked)} 筹码")
            })
        }
    }

    private fun recent(): View = with(ui) {
        val latest = visibleGame.history.take(if (twoPanes) 4 else 7)
        row().apply {
            pad(8)
            put(label("近期开奖", 10f), WRAP, MATCH)
            gap(6)
            latest.forEachIndexed { index, round ->
                if (index > 0) gap(2)
                val color = RouletteRules.color(round.pocket)
                val number = text(round.pocket.toString(), 11f, Palette.card, bold = true, mono = true, gravity = Gravity.CENTER).apply {
                    setBackgroundColor(color.ink)
                    contentDescription = "${round.pocket}，${color.title}"
                }
                put(number, 20, 19)
            }
        }
    }

    private fun chipChoices(): View = with(ui) {
        row().apply {
            CHIP_VALUES.forEachIndexed { index, value ->
                if (index > 0) gap(4)
                val action: (() -> Unit)? = if (spinning) null else ({ selectChip(value) })
                flex(choice(chips(value), "面额 ${chips(value)} 筹码", value == chip, action).apply {
                    textSize = 12f
                    pad(1)
                    fitValue()
                })
            }
        }
    }

    private fun actionButtons(): View = with(ui) {
        val clear: (() -> Unit)? = if (!spinning && game.pending.isNotEmpty()) ({ if (!spinning) update(game.clear()) }) else null
        val repeat: (() -> Unit)? = if (!spinning && game.repeat() != null) ({ if (!spinning) game.repeat()?.let(::update) }) else null
        val spin: (() -> Unit)? = if (!spinning && game.pending.isNotEmpty()) ::spin else null
        row().apply {
            flex(button("清空", null, small = true, action = clear))
            gap(5)
            flex(button("重下", null, small = true, action = repeat))
            gap(7)
            flex(button(if (spinning) "转动中" else "转动轮盘", Glyph.PLAY, prominent = true, action = spin).apply {
                pad(5)
            }, MATCH, 2.3f)
        }
    }

    private fun controls(): View = with(ui) {
        column().apply {
            setBackgroundColor(Palette.card)
            rule(Palette.ink)
            if (inlineControls) {
                put(row().apply {
                    pad(sideInset, 5)
                    flex(chipChoices())
                    gap(13)
                    put(actionButtons(), if (metrics.width < 610) 216 else 244, MATCH)
                }, MATCH, controlHeight)
            } else {
                put(column().apply {
                    pad(sideInset, 4)
                    put(chipChoices(), MATCH, 40)
                    put(actionButtons(), MATCH, 44)
                }, MATCH, controlHeight)
            }
        }
    }

    private fun TextView.fitValue(): TextView = apply {
        val reference = TextPaint(paint).apply { textScaleX = 1f }
        addOnLayoutChangeListener { _, left, _, right, _, _, _, _, _ ->
            val available = right - left - compoundPaddingLeft - compoundPaddingRight
            val needed = reference.measureText(text.toString())
            if (available > 0 && needed > 0) textScaleX = (available / needed).coerceAtMost(1f)
        }
    }

    private fun selectChip(value: Long) {
        if (spinning || value == chip) return
        chip = value
        local.chip = value
        tick()
        refresh()
    }

    private fun place(bet: RouletteBet): Boolean {
        if (spinning) return false
        val after = game.place(bet, chip)
        if (after == null) {
            Toast.makeText(this, "可用筹码不足，请选择较小面额。", Toast.LENGTH_SHORT).show()
            return false
        }
        if (!update(after)) return false
        tick()
        return true
    }

    private fun tick() {
        if (preferences.haptics) root.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
    }

    private fun update(after: RouletteState): Boolean {
        if (!commitTable(session, after, after.history.firstOrNull()?.id != game.history.firstOrNull()?.id)) return false
        refresh()
        return true
    }

    private fun spin() {
        if (spinning || game.pending.isEmpty()) return
        val before = game
        val roundState = before.settle(RouletteRules.spin())
        val round = roundState.history.first()
        val motion = preferences.motion && (Build.VERSION.SDK_INT < 26 || ValueAnimator.areAnimatorsEnabled())
        val trajectory = if (motion) RouletteSpinMotion(before.history.firstOrNull()?.pocket, round.pocket) else null
        widget = 0
        showResult = true
        if (trajectory != null) {
            heldTable = before
            spinFrame = trajectory.frame(0f)
        }
        if (!update(roundState)) {
            heldTable = null
            spinFrame = null
            showResult = false
            return
        }
        if (trajectory == null) announceResult(round) else animateSpin(trajectory, round)
    }

    private fun animateSpin(trajectory: RouletteSpinMotion, round: RouletteRound) {
        val rotation = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = RouletteSpinMotion.DURATION_MILLIS
            // The trajectory controls wheel speed and the ball's drop independently.
            interpolator = LinearInterpolator()
            addUpdateListener { timing ->
                val frame = trajectory.frame(timing.animatedValue as Float)
                spinFrame = frame
                wheelPreview?.showWheel(frame.offset, frame.ballAngle, frame.ballRadius)
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    animator = null
                    spinFrame = null
                    heldTable = null
                    refresh()
                    announceResult(round)
                }
            })
        }
        animator = rotation
        rotation.start()
    }

    private fun cancelAnimation() {
        animator?.removeAllListeners()
        animator?.removeAllUpdateListeners()
        animator?.cancel()
        animator = null
    }

    private fun announceResult(round: RouletteRound) {
        if (isFinishing || isDestroyed) return
        root.announceForAccessibility("开出 ${round.pocket}，${RouletteRules.color(round.pocket).title}。净输赢 ${signedChips(round.net)}")
        tick()
    }

    private fun outlined(fill: Int) = GradientDrawable().apply {
        setColor(fill)
        setStroke(ui.dp(1), Palette.ink)
    }

    private fun comboCell(bet: RouletteBet, onPlaced: () -> Unit): TextView = with(ui) {
        text(bet.label, 13f, bold = true, gravity = Gravity.CENTER, lines = 2).apply {
            updateComboCell(this, bet, onPlaced)
        }
    }

    private fun updateComboCell(cell: TextView, bet: RouletteBet, onPlaced: () -> Unit): Unit = with(ui) {
        val stake = visibleGame.pending[bet] ?: 0L
        cell.text = if (stake > 0) "${bet.label}\n${chips(stake)}" else bet.label
        cell.isSelected = stake > 0
        val description = "${bet.title}，净赔 ${bet.kind.odds} 比 1" + if (stake > 0) "，已押 ${chips(stake)}" else ""
        cell.press({
            if (place(bet)) {
                updateComboCell(cell, bet, onPlaced)
                onPlaced()
            }
        }, description,
            fill = if (stake > 0) Palette.panel else Palette.card,
            border = if (stake > 0) Palette.ink else Palette.line, stroke = 1, radius = 2)
    }

    private fun grid(items: List<View>, columns: Int, height: Int): LinearLayout = with(ui) {
        column().apply {
            items.chunked(columns).forEachIndexed { index, group ->
                if (index > 0) gap(4)
                put(row().apply {
                    for (columnIndex in 0 until columns) {
                        if (columnIndex > 0) gap(4)
                        flex(group.getOrNull(columnIndex) ?: View(this@RouletteActivity))
                    }
                }, MATCH, height)
            }
        }
    }

    private fun showCombinations() {
        if (spinning) return
        MaterialAlertDialogBuilder(this)
            .setTitle("组合下注")
            .setItems(COMBINATIONS.map { "${it.title}  ·  ${it.odds}:1" }.toTypedArray()) { _, which ->
                showWagers(COMBINATIONS[which])
            }
            .setNegativeButton("取消", null)
            .show()
    }

    private fun showWagers(kind: RouletteKind) = with(ui) {
        if (spinning) return@with
        val status = text(chooserStatus(), 12f, Palette.muted, lines = 2)
        val options = RouletteRules.options(kind)
        val cells = options.map { comboCell(it) { status.text = chooserStatus() } }
        val columns = 3
        val rows = (options.size + columns - 1) / columns
        val gridHeight = rows * 48 - 4
        val visibleHeight = minOf(gridHeight, (metrics.height - 180).coerceIn(88, 330))
        MaterialAlertDialogBuilder(this@RouletteActivity)
            .setTitle("${kind.title}  ·  ${kind.odds}:1")
            .setView(column().apply {
                pad(19, 4)
                put(status, MATCH, 39)
                put(bodyScroll(grid(cells, columns, 44)), MATCH, visibleHeight)
            })
            .setPositiveButton("完成", null)
            .show()
    }

    private fun chooserStatus() = "每次 ${chips(chip)} 筹码  ·  可用 ${session.formatWholeBalance(game.available)}"

    private fun showPending() {
        val shown = visibleGame
        if (shown.pending.isEmpty()) return
        MaterialAlertDialogBuilder(this)
            .setTitle("本局下注  ·  ${chips(shown.staked)} 筹码")
            .setItems(shown.pending.map { (bet, stake) -> "${bet.title}  ·  ${chips(stake)}" }.toTypedArray(), null)
            .setPositiveButton("关闭", null)
            .show()
    }

    private fun showHistory() {
        val rounds = visibleGame.history
        if (rounds.isEmpty()) return
        MaterialAlertDialogBuilder(this)
            .setTitle("轮盘历史")
            .setItems(rounds.map { "第 ${chips(it.id)} 局 · ${it.pocket} ${RouletteRules.color(it.pocket).title} · ${signedChips(it.net)}" }.toTypedArray()) { _, which ->
                showRound(rounds[which])
            }
            .setPositiveButton("关闭", null)
            .show()
    }

    private fun showRound(round: RouletteRound) {
        val details = buildString {
            appendLine("下注 ${chips(round.staked)}  ·  净输赢 ${signedChips(round.net)}")
            appendLine("结算后筹码 ${session.formatWholeBalance(round.balance)}")
            for ((bet, stake) in round.bets) {
                val delta = bet.grossReturn(round.pocket, stake) - stake
                appendLine()
                appendLine("${bet.title}  ·  押 ${chips(stake)}  ·  ${signedChips(delta)}")
            }
        }.trimEnd()
        MaterialAlertDialogBuilder(this)
            .setTitle("第 ${chips(round.id)} 局 · ${round.pocket} ${RouletteRules.color(round.pocket).title}")
            .setMessage(details)
            .setPositiveButton("关闭", null)
            .show()
    }

    private fun showHelp() {
        MaterialAlertDialogBuilder(this)
            .setTitle("欧式轮盘玩法")
            .setMessage(
                "轮盘有 0–36 共 37 个格，每格开出的概率相同。0 是绿色，红黑、单双、大小、打注和列注遇到 0 均输。\n\n" +
                    "先选筹码面额，再点想押的选项。可同时押多个选项，重复点同一选项会加注。清空会退回本局筹码，重下会复制上一局整张注单。\n\n" +
                    "净赔率\n单号 35:1 · 分注 17:1\n街注、零号三数 11:1\n角注、首四数 8:1 · 六线注 5:1\n打注、列注 2:1 · 红黑、单双、大小 1:1\n\n" +
                    "列注从 1、2 或 3 起，每隔三个数取下一个。中奖时返还本金并支付净赢筹码。",
            )
            .setPositiveButton("了解", null)
            .show()
    }

    private fun netColor(net: Long) = when {
        net > 0L -> Palette.ink
        net < 0L -> Palette.red
        else -> Palette.muted
    }

    private fun chips(value: Long): String = CHIP_FORMAT.format(value)
    private fun signedChips(value: Long) = if (value > 0) "+${chips(value)}" else chips(value)

    companion object {
        private val WIDGETS = listOf(TableTab("轮盘", Glyph.CARDS), TableTab("路单", Glyph.ROAD), TableTab("注单", Glyph.LIST))
        private val CHIP_VALUES = listOf(1L, 10L, 50L, 100L, 500L, 1_000L)
        private val CHIP_FORMAT = NumberFormat.getIntegerInstance(Locale.US)
        private val COMBINATIONS = listOf(RouletteKind.SPLIT, RouletteKind.STREET, RouletteKind.CORNER,
            RouletteKind.SIX_LINE, RouletteKind.TRIO, RouletteKind.FIRST_FOUR)
    }
}
