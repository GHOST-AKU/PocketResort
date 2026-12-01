package app.swiss.baccarat

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.os.Build
import android.os.Bundle
import android.text.SpannableString
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.RelativeSizeSpan
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.accessibility.AccessibilityNodeInfo
import android.view.animation.LinearInterpolator
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import java.text.NumberFormat
import java.util.Locale
import app.swiss.baccarat.table.Palette

internal class SicBoActivity : ResortActivity() {
    private lateinit var store: ChipDenomination
    private lateinit var session: TableSession<SicBoState>
    private val table get() = session.state
    private var chip = 100L
    private var group = SicBoGroup.SIZE_PARITY
    private var previousTable: SicBoState? = null
    private var animator: ValueAnimator? = null
    private var frame = 0f
    private var revealResult = false
    private var widget = 0
    private val rolling get() = previousTable != null
    private val visibleTable get() = previousTable ?: table

    private var boardScroll: ScrollView? = null
    private var resultScroll: ScrollView? = null
    private var diceView: SicBoDiceView? = null
    private lateinit var betPanel: LinearLayout
    private lateinit var availableValue: TextView
    private lateinit var stakeValue: TextView
    private lateinit var clearButton: View
    private lateinit var repeatButton: View
    private lateinit var rollButton: View
    private val tabs = mutableMapOf<SicBoGroup, TextView>()
    private val chips = mutableMapOf<Long, TextView>()
    private val cells = mutableMapOf<SicBoBet, TextView>()

    override fun onCreate(savedInstanceState: Bundle?) {
        store = ChipDenomination(this, "sic_bo")
        session = openChipSession(savedInstanceState, { SicBoState(balance = it / CENTS_PER_CHIP) },
            { it.balance * CENTS_PER_CHIP }, { it.rounds.isNotEmpty() && it.pending.isEmpty() })
        chip = store.chip.takeIf { it in CHIP_VALUES } ?: 100L
        group = SicBoGroup.entries.getOrNull(savedInstanceState?.getInt("sic_bo_group") ?: 0)
            ?: SicBoGroup.SIZE_PARITY
        widget = savedInstanceState?.getInt("sic_bo_widget")?.coerceIn(WIDGETS.indices) ?: 0
        super.onCreate(savedInstanceState)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putInt("sic_bo_group", group.ordinal)
        outState.putInt("sic_bo_widget", widget)
        super.onSaveInstanceState(outState)
    }

    override fun onDestroy() {
        animator?.removeAllListeners()
        animator?.cancel()
        super.onDestroy()
    }

    override fun createScreen(): View = with(ui) {
        val boardPosition = if (revealResult && !metrics.wide) 0 else boardScroll?.scrollY ?: 0
        val resultPosition = if (revealResult) 0 else resultScroll?.scrollY ?: 0
        revealResult = false
        tabs.clear()
        chips.clear()
        column().apply {
            put(gameHeader("骰宝", "SIC BO", ::showHelp), MATCH, gameHeaderHeight)
            rule(Palette.ink)
            put(bankroll(), MATCH, if (metrics.short) 28 else 33)
            rule(Palette.ink)
            val board = bodyScroll(column().apply {
                setBackgroundColor(Palette.card)
                val tray = resultPanel()
                if (metrics.roomyTable) expandTableArea(this, tray) else put(tray)
                rule(Palette.ink)
                put(bettingPanel())
                if (!metrics.wide) {
                    rule(Palette.ink)
                    put(resultSidebar(inline = true))
                }
            })
            boardScroll = board
            if (metrics.wide) {
                flex(row().apply {
                    flex(board, weight = 1.85f)
                    rule(Palette.ink)
                    flex(resultSidebar(inline = false))
                })
            } else {
                resultScroll = null
                flex(board)
            }
            put(actions())
            updateWagerControls()
        }.also {
            restoreScroll(boardScroll, boardPosition)
            restoreScroll(resultScroll, resultPosition)
        }
    }

    private fun restoreScroll(scroll: ScrollView?, position: Int) {
        if (scroll == null || position == 0) return
        scroll.addOnLayoutChangeListener(object : View.OnLayoutChangeListener {
            override fun onLayoutChange(
                view: View, left: Int, top: Int, right: Int, bottom: Int,
                oldLeft: Int, oldTop: Int, oldRight: Int, oldBottom: Int,
            ) {
                scroll.removeOnLayoutChangeListener(this)
                scroll.scrollTo(0, position)
            }
        })
    }

    private fun resultPanel(): View = with(ui) {
        val round = visibleTable.rounds.firstOrNull()
        val faceResult = if (rolling) table.rounds.first().dice else round?.dice
        column().apply {
            setBackgroundColor(Palette.panel)
            put(row().apply {
                pad(9)
                put(text("骰台", 19f, Palette.ink, bold = true), WRAP, MATCH)
                gap(6)
                flex(label("DICE TRAY", 9f, Palette.muted), MATCH)
                val number = if (rolling) "—" else round?.dice?.sum?.toString() ?: "—"
                put(text(number, 26f, Palette.red, bold = true, mono = true, gravity = Gravity.END), WRAP, MATCH)
                gap(5)
                put(label("总点数", 9f), WRAP, MATCH)
            }, MATCH, if (metrics.short) 29 else 34)
            val tray = SicBoDiceView(this@SicBoActivity).apply {
                dice = faceResult
                motion = frame.takeIf { rolling }
                diceView = this
            }
            val trayHeight = when {
                metrics.short -> 53
                metrics.wide -> 66
                else -> 82
            }
            if (metrics.roomyTable) expandTableArea(this, tray, 100) else put(tray, MATCH, trayHeight)
            rule(Palette.line)
            put(row().apply {
                setBackgroundColor(Palette.road)
                pad(9)
                val result = when {
                    rolling -> "掷骰中"
                    round != null -> "${round.dice.faces.joinToString(" · ")}  /  ${resultKind(round.dice)}"
                    else -> "等待掷骰"
                }
                flex(text(result, 12f, Palette.ink, bold = true, lines = 2).apply {
                    if (round != null && !rolling) contentDescription = spokenResult(round)
                }, WRAP)
                if (round != null && !rolling) {
                    gap(6)
                    put(text(signed(round.net), 14f, if (round.net > 0) Palette.red else Palette.ink,
                        bold = true, mono = true), WRAP, WRAP)
                }
            }, MATCH, 25)
        }
    }

    private fun bankroll(): View = with(ui) {
        row().apply {
            setBackgroundColor(Palette.paper)
            pad(10)
            val round = (visibleTable.rounds.firstOrNull()?.number ?: 0L) + 1L
            flex(label("第 ${format(round)} 局", 10f, Palette.ink), MATCH)
            put(label("本局下注", 9f), WRAP, MATCH)
            gap(4)
            stakeValue = text("", 14f, Palette.red, bold = true, mono = true)
            put(stakeValue, WRAP, MATCH)
            gap(10)
            put(label("可用筹码", 9f), WRAP, MATCH)
            gap(4)
            availableValue = text("", 16f, Palette.ink, bold = true, mono = true)
            put(availableValue, WRAP, MATCH)
        }
    }

    private fun resultSidebar(inline: Boolean): View = with(ui) {
        val panel = when (widget) {
            1 -> distributionContents()
            2 -> historyContents()
            else -> roadContents()
        }
        val content = if (inline) panel else bodyScroll(panel).also { resultScroll = it }
        tableSidebar(WIDGETS, widget, 34, { index ->
            widget = index
            resultScroll = null
            refresh()
        }, content, inline = inline)
    }

    private fun roadContents(): View = with(ui) {
        val rounds = visibleTable.rounds
        column().apply {
            put(sidebarHeading("最近点数", "${count(rounds.size)} 局", (::showHistory).takeIf { rounds.isNotEmpty() }))
            rule(Palette.line)
            put(column().apply {
                pad(7, 8)
                put(tableRoad(rounds.asReversed().map { round ->
                    TableMark(round.dice.sum.toString(), resultTone(round.dice), spokenResult(round))
                }, columns = 6, rows = 4, rowHeight = metrics.roadRowHeight))
                gap(8)
                put(tableDistribution(listOf("大", "小", "围骰"), sizeCounts(rounds),
                    listOf(Palette.red, Palette.ink, Palette.green)))
            })
        }
    }

    private fun sizeCounts(rounds: List<SicBoRound>) = listOf(
        rounds.count { !it.dice.triple && it.dice.sum >= 11 },
        rounds.count { !it.dice.triple && it.dice.sum <= 10 },
        rounds.count { it.dice.triple },
    )

    private fun resultTone(dice: SicBoDice) = when {
        dice.triple -> Palette.green
        dice.sum >= 11 -> Palette.red
        else -> Palette.ink
    }

    private fun distributionContents(): View = with(ui) {
        val rounds = visibleTable.rounds
        column().apply {
            put(sidebarHeading("点数分布", "${count(rounds.size)} 局"))
            rule(Palette.line)
            put(column().apply {
                pad(8, 8)
                for (values in (3..18).chunked(4)) {
                    put(tableDistribution(values.map { "$it 点" },
                        values.map { total -> rounds.count { it.dice.sum == total } },
                        values.map { if (it >= 11) Palette.red else Palette.ink },
                        totalCount = rounds.size))
                    gap(6)
                }
            })
            rule(Palette.line)
            put(sidebarHeading("按大小统计"))
            put(tableDistribution(listOf("大", "小", "围骰"), sizeCounts(rounds),
                listOf(Palette.red, Palette.ink, Palette.green)).apply { pad(8, 7) })
        }
    }

    private fun historyContents(): View = with(ui) {
        val rounds = visibleTable.rounds
        column().apply {
            put(sidebarHeading("已结算牌局", "${count(rounds.size)} 局"))
            rule(Palette.line)
            if (rounds.isEmpty()) put(text("掷骰结算后显示记录。", 12f, Palette.muted).apply { pad(8, 8) })
            for (round in rounds) {
                put(row().apply {
                    pad(8, 6)
                    put(text(round.dice.sum.toString(), 16f, Palette.card, bold = true, mono = true,
                        gravity = Gravity.CENTER).apply { setBackgroundColor(resultTone(round.dice)) }, 32, 32)
                    gap(8)
                    flex(column().apply {
                        put(text("第 ${format(round.number)} 局", 12f, Palette.ink, bold = true))
                        put(label(round.dice.faces.joinToString(" · "), 10f))
                    }, WRAP)
                    put(text(signed(round.net), 13f, if (round.net > 0) Palette.red else Palette.ink,
                        bold = true, mono = true), WRAP, WRAP)
                })
                rule(Palette.line)
            }
        }
    }

    private fun bettingPanel(): View = with(ui) {
        column().apply {
            pad(8, 5)
            put(row().apply {
                SicBoGroup.entries.forEachIndexed { index, item ->
                    if (index > 0) gap(4)
                    val tab = text(item.title, 13f, bold = true, gravity = Gravity.CENTER).apply { asButton() }
                    tabs[item] = tab
                    flex(tab)
                }
            }, MATCH, if (metrics.short) 32 else 35)
            gap(5)
            betPanel = column()
            put(betPanel)
            renderBets()
        }
    }

    private fun renderBets(): Unit = with(ui) {
        betPanel.removeAllViews()
        cells.clear()
        betPanel.apply {
            put(text(group.tip, 12f, Palette.muted, lines = 3))
            gap(7)
            val bets = SicBoRules.options(group)
            val boardWidth = if (metrics.wide) (metrics.width - 1) * 1.85f / 2.85f else metrics.width.toFloat()
            val availableWidth = boardWidth - 16
            when (group) {
                SicBoGroup.SIZE_PARITY -> put(grid(bets, 4))
                SicBoGroup.TOTAL -> put(grid(bets, if (availableWidth >= 365) 7 else 4))
                SicBoGroup.FACE -> put(grid(bets, 3))
                SicBoGroup.TRIPLE -> {
                    put(betCell(bets.first()))
                    gap(5)
                    put(grid(bets.drop(1), 3))
                }
            }
        }
        updateTabs()
        updateBetCells()
    }

    private fun grid(bets: List<SicBoBet>, columns: Int): View = with(ui) {
        column().apply {
            for ((rowIndex, rowBets) in bets.chunked(columns).withIndex()) {
                if (rowIndex > 0) gap(5)
                put(row().apply {
                    for (column in 0 until columns) {
                        if (column > 0) gap(5)
                        flex(if (column < rowBets.size) betCell(rowBets[column]) else View(this@SicBoActivity), WRAP)
                    }
                })
            }
        }
    }

    private fun betCell(bet: SicBoBet): TextView = with(ui) {
        text("", 16f, bold = true, gravity = Gravity.CENTER, lines = 3).apply {
            minHeight = dp(if (metrics.roomyTable) (metrics.height / 9).coerceIn(58, 88) else if (metrics.short) 42 else 49)
            pad(1, 3)
            asButton()
            cells[bet] = this
        }
    }

    private fun updateTabs(): Unit = with(ui) {
        for ((option, tab) in tabs) {
            val selected = option == group
            tab.isSelected = selected
            tab.setTextColor(if (selected) Palette.card else Palette.ink)
            tab.press(if (rolling) null else ({
                if (group != option) {
                    group = option
                    renderBets()
                }
            }),
                option.title,
                fill = if (selected) Palette.ink else Palette.panel,
                radius = 2,
                light = selected,
            )
        }
    }

    private fun updateBetCells(): Unit = with(ui) {
        for ((bet, cell) in cells) {
            val shown = visibleTable
            val stake = shown.pending[bet]
            val outcome = shown.rounds.firstOrNull()?.takeIf { shown.pending.isEmpty() && !rolling }
            val winning = outcome != null && bet in outcome.bets && bet.netOdds(outcome.dice) > 0
            val primary = bet.id in listOf("big", "small")
            val fill = when (bet.id) {
                "big" -> Palette.red
                "small" -> Palette.ink
                else -> if (stake != null || winning) Palette.onRed else Palette.card
            }
            cell.setTextColor(if (primary) Palette.card else Palette.ink)
            val amount = stake?.let { "押 ${format(it)}" }
            val odds = bet.odds
            val caption = if (amount == null) odds else "$odds\n$amount"
            val detailStart = bet.title.length + 1
            cell.text = SpannableString("${bet.title}\n$caption").apply {
                setSpan(RelativeSizeSpan(0.74f), detailStart, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                setSpan(ForegroundColorSpan(if (primary) Palette.card else Palette.muted), detailStart, detailStart + odds.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                if (amount != null) setSpan(ForegroundColorSpan(if (primary) Palette.card else Palette.red), detailStart + odds.length + 1, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
            val description = "${group.title}，${bet.title}，净赔 ${odds.replace(":", " 比 ")}" +
                (stake?.let { "，已押 ${format(it)} 筹码" } ?: "")
            cell.isSelected = stake != null
            cell.press(if (rolling) null else ({ place(bet) }), description,
                fill = fill,
                border = if (primary && (stake != null || winning)) Palette.card
                    else if (stake != null || winning) Palette.red else Palette.line,
                stroke = if (stake != null || winning) 2 else 1,
                light = primary,
            )
        }
    }

    private fun actions(): View = with(ui) {
        column().apply {
            setBackgroundColor(Palette.card)
            rule(Palette.ink)
            gap(5)
            if (metrics.wide) {
                put(row().apply {
                    pad(metrics.gutter)
                    flex(chipPicker(2), MATCH, 0.95f)
                    gap(10)
                    flex(rollControls(), MATCH, 1.05f)
                }, MATCH, 48)
            } else {
                put(chipPicker(if (metrics.narrow) 1 else 4).apply { pad(metrics.gutter) }, MATCH, 48)
                gap(4)
                put(rollControls().apply { pad(metrics.gutter) }, MATCH, 48)
            }
            gap(5)
        }
    }

    private fun chipPicker(spacing: Int) = with(ui) {
        row().apply {
            CHIP_VALUES.forEachIndexed { index, value ->
                if (index > 0) gap(spacing)
                val picker = text(format(value), 12f, bold = true, mono = true, gravity = Gravity.CENTER).apply { asButton() }
                chips[value] = picker
                flex(picker)
            }
        }
    }

    private fun rollControls() = with(ui) {
        row().apply {
            clearButton = button("清空", Glyph.CLEAR, small = true) { updateTable(table.clear()) }
            repeatButton = button("重下", Glyph.REPEAT, small = true) { table.repeat()?.let { updateTable(it) } }
            val refill = !rolling && table.balance == 0L
            rollButton = button(when {
                rolling -> "掷骰中"
                refill -> "筹码账户"
                else -> "掷骰"
            }, Glyph.PLAY, prominent = true, action = if (refill) ::openSettings else ::roll)
            flex(clearButton)
            gap(6)
            flex(repeatButton)
            gap(6)
            flex(rollButton, MATCH, 1.65f)
        }
    }

    private fun updateWagerControls(): Unit = with(ui) {
        availableValue.text = session.formatWholeBalance(visibleTable.available)
        stakeValue.text = format(visibleTable.staked)
        clearButton.setAvailable(!rolling && table.pending.isNotEmpty())
        repeatButton.setAvailable(!rolling && table.repeat() != null)
        rollButton.setAvailable(!rolling && (table.pending.isNotEmpty() || table.balance == 0L))
        for ((value, picker) in chips) {
            val selected = value == chip
            picker.isSelected = selected
            picker.setTextColor(if (selected) Palette.card else Palette.ink)
            picker.press(if (rolling) null else ({ chooseChip(value) }), "每次下注 ${format(value)} 筹码",
                fill = if (selected) Palette.red else Palette.card,
                border = if (selected) Palette.red else Palette.line,
                stroke = 1,
                radius = 2,
                light = selected,
            )
        }
    }

    private fun chooseChip(value: Long) {
        chip = value
        store.chip = value
        updateWagerControls()
    }

    private fun place(bet: SicBoBet) {
        val next = table.place(bet, chip)
        if (next == null) {
            Toast.makeText(this, "无法加注，请选择更小面额。", Toast.LENGTH_SHORT).show()
        } else {
            updateTable(next)
        }
    }

    private fun updateTable(next: SicBoState) {
        if (rolling || !commitTable(session, next)) return
        updateBetCells()
        updateWagerControls()
    }

    private fun roll() {
        if (rolling || table.pending.isEmpty()) return
        val before = table
        if (!commitTable(session, table.settle(SicBoRules.roll()), roundFinished = true)) return
        if (preferences.haptics) rollButton.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
        revealResult = true
        val motionEnabled = preferences.motion && (Build.VERSION.SDK_INT < 26 || ValueAnimator.areAnimatorsEnabled())
        if (!motionEnabled) {
            finishRoll()
            return
        }
        previousTable = before
        frame = 0f
        refresh()
        animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 760L
            interpolator = LinearInterpolator()
            addUpdateListener {
                frame = it.animatedValue as Float
                diceView?.motion = frame
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) = finishRoll()
            })
            start()
        }
    }

    private fun finishRoll() {
        previousTable = null
        animator = null
        refresh()
        if (hasWindowFocus()) {
            val round = table.rounds.first()
            root.announceForAccessibility("${spokenResult(round)}，净输赢 ${signed(round.net)}")
        }
    }

    private fun showHelp() {
        MaterialAlertDialogBuilder(this)
            .setTitle("骰宝玩法")
            .setMessage(
                "先选虚拟筹码面额，再点想押的选项。可同时押多项，重复点按可加注。清空退回本局筹码，重下复制上一局注单。\n\n" +
                    "掷出三颗独立骰子，每颗骰子的六个点数等概率。\n\n" +
                    "大小单双　小为 4–10 点，大为 11–17 点。按总点数判定单双。三骰相同则这四项均输。净赔 1:1。\n\n" +
                    "总点数　4–17 点，围骰也计入。每个选项显示对应净赔率。\n\n" +
                    "单骰　选一个点数。出现一、二、三颗时分别净赔 1、2、3 倍。\n\n" +
                    "围骰　三颗点数相同。任意围骰净赔 30:1，指定围骰净赔 150:1。\n\n" +
                    "命中时返还本金，并支付净赢筹码。",
            )
            .setPositiveButton("了解", null)
            .show()
    }

    private fun showHistory() {
        val last = table.rounds.firstOrNull() ?: return
        val details = buildString {
            appendLine("第 ${format(last.number)} 局")
            appendLine(spokenResult(last))
            appendLine("下注 ${format(last.staked)}  ·  净输赢 ${signed(last.net)}")
            for ((bet, stake) in last.bets) {
                val label = if (bet.id.startsWith("face-")) "单骰 ${bet.title}" else bet.title
                appendLine("$label  ·  押 ${format(stake)}  ·  ${signed(bet.grossReturn(last.dice, stake) - stake)}")
            }
            for (round in table.rounds.drop(1)) {
                appendLine()
                appendLine("第 ${format(round.number)} 局  ·  ${round.dice.faces.joinToString("、")}  ·  ${round.dice.sum} 点  ·  ${signed(round.net)}")
            }
        }.trimEnd()
        MaterialAlertDialogBuilder(this)
            .setTitle("骰宝记录")
            .setMessage(details)
            .setPositiveButton("关闭", null)
            .show()
    }

    private fun spokenResult(round: SicBoRound): String =
        "开出 ${round.dice.faces.joinToString("、")}，共 ${round.dice.sum} 点，${resultKind(round.dice)}"

    private fun resultKind(dice: SicBoDice): String {
        if (dice.triple) return "围骰"
        val size = if (dice.sum <= 10) "小" else "大"
        val parity = if (dice.sum % 2 == 0) "双" else "单"
        return "$size · $parity"
    }

    private fun View.setAvailable(available: Boolean) {
        isEnabled = available
    }

    private fun TextView.asButton() {
        accessibilityDelegate = object : View.AccessibilityDelegate() {
            override fun onInitializeAccessibilityNodeInfo(host: View, info: AccessibilityNodeInfo) {
                super.onInitializeAccessibilityNodeInfo(host, info)
                info.className = Button::class.java.name
            }
        }
    }

    private fun format(value: Long) = CHIP_FORMAT.format(value)
    private fun signed(value: Long) = if (value > 0) "+${format(value)}" else format(value)

    private companion object {
        val WIDGETS = listOf(TableTab("路单", Glyph.ROAD), TableTab("统计", Glyph.BARS), TableTab("记录", Glyph.LIST))
        val CHIP_VALUES = listOf(1L, 10L, 50L, 100L, 500L, 1_000L)
        val CHIP_FORMAT: NumberFormat = NumberFormat.getIntegerInstance(Locale.US)
    }
}
