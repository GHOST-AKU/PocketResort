package app.swiss.baccarat

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.animation.LinearInterpolator
import android.widget.LinearLayout
import android.widget.ScrollView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import java.security.SecureRandom
import java.text.NumberFormat
import java.util.Locale
import app.swiss.baccarat.table.Palette

internal class SlotsActivity : ResortActivity() {
    override val catBusy get() = spinning
    private val random by lazy { SecureRandom() }
    private val integer = NumberFormat.getIntegerInstance(Locale.US)
    private lateinit var session: TableSession<SlotsState>
    private val game get() = session.state
    private var beforeSpin: SlotsState? = null
    private var animator: ValueAnimator? = null
    private var progress = 0f
    private var reelViews = emptyList<SlotsReelView>()
    private var tableScroll: ScrollView? = null
    private var recentScroll: ScrollView? = null
    private var revealReels = false
    private var widget = 0
    private val visibleGame get() = beforeSpin ?: game
    private val spinning get() = beforeSpin != null
    private val expandCabinet get() = !metrics.compact

    override fun onCreate(savedInstanceState: Bundle?) {
        session = openChipSession(savedInstanceState, { SlotsState(balance = it / CENTS_PER_CHIP) },
            { it.balance * CENTS_PER_CHIP }, { it.spins > 0 })
        widget = savedInstanceState?.getInt("slots_widget")?.coerceIn(WIDGETS.indices) ?: 0
        super.onCreate(savedInstanceState)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putInt("slots_widget", widget)
        super.onSaveInstanceState(outState)
    }

    override fun onDestroy() {
        animator?.removeAllListeners()
        animator?.removeAllUpdateListeners()
        animator?.cancel()
        super.onDestroy()
    }

    override fun createScreen(): View = with(ui) {
        val tablePosition = if (revealReels) 0 else tableScroll?.scrollY ?: 0
        val recentPosition = recentScroll?.scrollY ?: 0
        val gutter = metrics.gutter
        revealReels = false
        column().apply {
            put(gameHeader("三轴老虎机", "THREE-REEL SLOTS"), MATCH, gameHeaderHeight)
            rule(Palette.ink)
            val state = visibleGame
            put(tableMetadata("累计转动 ${chips(state.spins)} 局", "可用筹码", session.formatWholeBalance(state.balance)),
                MATCH, if (metrics.short) 28 else 33)
            rule(Palette.ink)
            val table = bodyScroll(column().apply {
                setBackgroundColor(Palette.panel)
                pad(if (metrics.narrow) 9 else 12, 9)
                val cabinet = machine()
                if (expandCabinet) expandTableArea(this, cabinet) else put(cabinet)
                if (!metrics.wide) {
                    gap(10)
                    expandTableArea(this, sidebar(inline = true))
                }
            })
            tableScroll = table
            if (metrics.wide) {
                flex(row().apply {
                    flex(table, weight = 1.85f)
                    rule(Palette.ink)
                    flex(sidebar(inline = false))
                })
            } else {
                recentScroll = null
                flex(table)
            }
            rule(Palette.ink)
            put(controls())
        }.also {
            restoreScroll(tableScroll, tablePosition)
            restoreScroll(recentScroll, recentPosition)
            drawSpin()
        }
    }

    private fun restoreScroll(scroll: ScrollView?, position: Int) {
        if (scroll != null && position > 0) scroll.post { scroll.scrollTo(0, position) }
    }

    private fun selectWidget(index: Int) {
        widget = index
        recentScroll = null
        refresh()
    }

    private fun sidebar(inline: Boolean): View = with(ui) {
        val panel = when (widget) {
            1 -> spinStats()
            2 -> historyPanel()
            else -> payoutPanel()
        }
        val content = if (inline) panel else bodyScroll(panel).also { recentScroll = it }
        tableSidebar(WIDGETS, widget, 34, ::selectWidget, content, inline = inline)
    }

    private fun machine() = with(ui) {
        val latest = visibleGame.recent.firstOrNull()
        val faces = latest?.symbols ?: INITIAL_FACES
        val winning = !spinning && (latest?.net ?: 0) > 0
        column().apply {
            setBackgroundColor(Palette.ink)
            pad(1, 1)
            put(row().apply {
                pad(if (metrics.narrow) 8 else 13)
                put(text("三轴转台", if (metrics.short) 17f else 21f, Palette.card, bold = true), WRAP, WRAP)
                gap(8)
                flex(label("THREE REELS", 9f, 0xffdad0c2.toInt()), WRAP)
                put(textButton("派彩说明", ::showPaytable).apply { setTextColor(Palette.card) }, 92, MATCH)
            }, MATCH, if (metrics.short) 34 else 39)
            val reelHeight = when {
                metrics.wide -> (metrics.height - gameHeaderHeight - 231).coerceIn(70, 173)
                metrics.compact -> 115
                else -> 145
            }
            val reelBay = column().apply {
                pad(if (metrics.narrow) 6 else 9, 4)
                val reelRow = row().apply {
                    reelViews = faces.mapIndexed { index, symbol ->
                        if (index > 0) gap(3)
                        SlotsReelView(context, REEL_NAMES[index], symbol, winning).apply {
                            if (spinning) contentDescription = "${REEL_NAMES[index]}转动中"
                        }.also { flex(it) }
                    }
                }
                if (expandCabinet) expandTableArea(this, reelRow, reelHeight) else put(reelRow, MATCH, reelHeight)
                put(row().apply {
                    faces.forEachIndexed { index, symbol ->
                        if (index > 0) gap(3)
                        flex(text(if (spinning) "—" else symbol.label, 11f, Palette.card,
                            gravity = Gravity.CENTER), MATCH)
                    }
                }, MATCH, 23)
            }
            if (expandCabinet) expandTableArea(this, reelBay) else put(reelBay)
            put(resultLine(latest).apply {
                setBackgroundColor(if (winning) Palette.onRed else Palette.card)
                pad(if (metrics.narrow) 8 else 13, 6)
            })
        }
    }

    private fun resultLine(latest: SlotsSpin?) = with(ui) {
        row().apply {
            minimumHeight = dp(37)
            val title = when {
                spinning -> "转轴转动中"
                latest == null -> "等待首次转动"
                latest.net > 0 -> "获得派彩"
                latest.net == 0L -> "退回本金"
                else -> "未中"
            }
            flex(column().apply {
                put(text(title, 15f, bold = true))
                latest?.takeUnless { spinning }?.let { spin ->
                    gap(3)
                    put(text("下注 ${chips(spin.stake.toLong())}  ·  中线返还 ×${spin.multiplier}",
                        11f, Palette.muted, lines = 2))
                }
            }, WRAP)
            if (!spinning && latest != null) {
                gap(5)
                put(column().apply {
                    put(text(signed(latest.net), 18f, if (latest.net > 0) Palette.red else Palette.ink,
                        bold = true, mono = true, gravity = Gravity.END))
                    put(text("净输赢", 10f, Palette.muted, gravity = Gravity.END))
                }, WRAP, WRAP)
            }
        }
    }

    private fun controls() = with(ui) {
        val state = visibleGame
        column().apply {
            setBackgroundColor(Palette.card)
            pad(metrics.gutter, if (metrics.compact) 5 else 8)
            val summary = when {
                state.stake == 0 -> "未选筹码"
                state.stake > state.balance -> "余额不足"
                else -> "${chips(state.stake.toLong())} 筹码"
            }
            val summaryColor = if (state.stake > state.balance) Palette.red else Palette.muted
            val stakes = row().apply {
                SlotsRules.stakes.forEachIndexed { index, stake ->
                    if (index > 0) gap(5)
                    val enabled = !spinning && state.acceptsStake(stake)
                    val text = chips(stake.toLong())
                    val selected = state.stake == stake
                    val stakeButton = choice(
                        text, "下注 $text 筹码", selected,
                        if (enabled) ({ selectStake(stake) }) else null,
                    )
                    flex(stakeButton, 48)
                }
            }
            val actions = row().apply {
                if (!spinning && state.balance < SlotsRules.stakes.first()) {
                    flex(button("筹码账户", null, prominent = true, action = ::openSettings), 48)
                } else {
                    val canClear = !spinning && state.stake != 0
                    put(button("清除", Glyph.CLEAR, action = if (canClear) ::clearStake else null), 80, 48)
                    gap(7)
                    flex(button(if (spinning) "转动中" else "转动", Glyph.PLAY, prominent = true,
                        action = if (!spinning && state.canSpin) ::spin else null), 48)
                }
            }
            if (metrics.wide) {
                put(row().apply {
                    put(column().apply {
                        put(text("每局下注", 12f, bold = true))
                        gap(3)
                        put(text(summary, 11f, summaryColor, bold = true))
                    }, 75, WRAP)
                    flex(stakes, WRAP, 1.15f)
                    gap(12)
                    flex(actions, WRAP)
                })
            } else {
                put(row().apply {
                    flex(text("每局下注", 15f, bold = true), WRAP)
                    put(text(summary, 12f, summaryColor, bold = true), WRAP, WRAP)
                })
                gap(4)
                put(stakes)
                gap(4)
                put(actions)
            }
        }
    }

    private fun payoutPanel(): View = with(ui) {
        val last = visibleGame.recent.firstOrNull()
        column().apply {
            put(sidebarHeading("中线派彩", "含本金"))
            rule(Palette.line)
            SlotsSymbol.entries.forEach { symbol ->
                val matches = last?.symbols?.all { it == symbol } == true
                expandTableArea(this, payRow("三个${symbol.label}", symbol.triplePayout, symbol, matches))
                rule(Palette.line)
            }
            expandTableArea(this, payRow("两个樱桃", SlotsRules.CHERRY_PAIR_PAYOUT, SlotsSymbol.CHERRIES,
                last?.symbols?.count { it == SlotsSymbol.CHERRIES } == 2))
            rule(Palette.line)
            expandTableArea(this, payRow("其他一对", SlotsRules.OTHER_PAIR_PAYOUT, active = last?.multiplier == SlotsRules.OTHER_PAIR_PAYOUT))
            rule(Palette.line)
            put(text("三个不同符号不返还。", 10f, Palette.muted).apply { pad(7, 5) })
        }
    }

    private fun payRow(name: String, multiplier: Int, symbol: SlotsSymbol? = null, active: Boolean = false) =
        with(ui) {
            row().apply {
                if (active) setBackgroundColor(Palette.onRed)
                pad(7)
                if (metrics.roomyTable) minimumHeight = dp(((metrics.height - 226) / 8).coerceIn(29, 66))
                if (symbol != null) put(SlotsSymbolView(context, symbol), 21, 21) else gap(21)
                gap(6)
                flex(text(name, 12f, if (active) Palette.red else Palette.ink, bold = active), WRAP)
                put(text("×$multiplier", 13f, if (active) Palette.red else Palette.ink,
                    bold = true, mono = true), WRAP, WRAP)
            }
        }

    private fun spinStats(): View = with(ui) {
        val state = visibleGame
        val outcomes = listOf(
            state.recent.count { it.net > 0 },
            state.recent.count { it.net == 0L },
            state.recent.count { it.net < 0 },
        )
        column().apply {
            put(sidebarHeading("累计结果"))
            rule(Palette.line)
            put(row().apply {
                pad(8, 8)
                flex(text("净赢 ${chips(state.wins)} 局", 12f, Palette.ink, bold = true, lines = 2), WRAP)
                put(label("共 ${chips(state.spins)} 局", 10f), WRAP, WRAP)
            })
            rule(Palette.line)
            put(sidebarHeading("最近中线结果", "${count(state.recent.size)} 局"))
            put(tableDistribution(listOf("净赢", "退回本金", "未中"), outcomes,
                listOf(Palette.red, Palette.muted, Palette.ink)).apply { pad(8, 8) })
            put(sidebarHeading("中线符号", "出现次数"))
            for (symbol in SlotsSymbol.entries) {
                rule(Palette.line)
                val hits = state.recent.sumOf { spin -> spin.symbols.count { it == symbol } }
                expandTableArea(this, infoRow(symbol.label, count(hits)))
            }
        }
    }

    private fun historyPanel(): View = with(ui) {
        val state = visibleGame
        column().apply {
            put(sidebarHeading("最近记录", "${count(state.recent.size)} 局"))
            if (state.recent.isEmpty()) {
                put(tableNote("转动结算后显示结果。"))
                expandTableArea(this, spinStats())
            }
            else put(column().apply {
                pad(5, 3)
                records(state.recent)
            })
        }
    }

    private fun LinearLayout.records(rounds: List<SlotsSpin>) = with(ui) {
        rounds.forEach { spin ->
            rule()
            put(row().apply {
                minimumHeight = dp(38)
                pad(3, 5)
                put(label("#${chips(spin.number)}", 10f).apply {
                    maxLines = 2
                }, 44, WRAP)
                flex(row().apply {
                    spin.symbols.forEach { put(SlotsSymbolView(context, it), 20, 20) }
                }, WRAP)
                gap(5)
                val tone = if (spin.net > 0) Palette.red else Palette.ink
                val net = text(signed(spin.net), 14f, tone, bold = true, mono = true, gravity = Gravity.END)
                put(net, WRAP, WRAP)
                val symbols = spin.symbols.joinToString("，") { it.label }
                contentDescription = "第 ${chips(spin.number)} 局，$symbols，" +
                    "下注 ${chips(spin.stake.toLong())}，净输赢 ${signed(spin.net)}"
                if (Build.VERSION.SDK_INT >= 28) isScreenReaderFocusable = true
            })
        }
    }

    private fun selectStake(stake: Int) {
        if (spinning || game.stake == stake) return
        val next = game.select(stake) ?: return
        if (commitTable(session, next)) {
            feedback()
            refresh()
        }
    }

    private fun clearStake() {
        if (!spinning && commitTable(session, game.clearStake())) {
            feedback()
            refresh()
        }
    }

    private fun spin() {
        if (spinning) return
        val next = game.spin(random::nextInt) ?: return
        val previous = game
        if (!commitTable(session, next, roundFinished = true)) return
        revealReels = true
        val useMotion = preferences.motion && (Build.VERSION.SDK_INT < 26 || ValueAnimator.areAnimatorsEnabled())
        if (!useMotion) {
            finishSpin()
            return
        }
        beforeSpin = previous
        progress = 0f
        refresh()
        animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 660
            interpolator = LinearInterpolator()
            addUpdateListener { animation ->
                progress = animation.animatedValue as Float
                drawSpin()
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) { finishSpin() }
            })
        }
        animator?.start()
    }

    private fun drawSpin() {
        val prior = beforeSpin ?: return
        val starting = prior.recent.firstOrNull()?.symbols ?: INITIAL_FACES
        val ending = game.recent.first().symbols
        reelViews.forEachIndexed { index, reel ->
            val fraction = (progress / REEL_STOPS[index]).coerceIn(0f, 1f)
            reel.roll(starting[index], ending[index], fraction, turns = index + 1)
        }
    }

    private fun finishSpin() {
        beforeSpin = null
        animator = null
        refresh()
        val result = game.recent.first()
        feedback(
            if (result.net > 0) HapticFeedbackConstants.LONG_PRESS else HapticFeedbackConstants.CONTEXT_CLICK,
        )
        root.announceForAccessibility(
            result.symbols.joinToString("，") { it.label } + "，净输赢 ${signed(result.net)} 筹码",
        )
    }

    private fun feedback(kind: Int = HapticFeedbackConstants.CONTEXT_CLICK) {
        if (preferences.haptics) root.performHapticFeedback(kind)
    }

    private fun showPaytable() = with(ui) {
        val returnPercent = String.format(Locale.US, "%.2f%%", SlotsRules.returnPercent)
        val content = column().apply {
            pad(20, 10)
            put(text("选择筹码后转动，只按中线结算。每个转轴独立抽取，六种符号等概率出现。",
                14f, lines = 4))
            gap(12)
            put(label("组合", 11f))
            gap(4)
            SlotsSymbol.entries.forEach { symbol ->
                put(payout("三个${symbol.label}", symbol.triplePayout, symbol))
            }
            put(payout("恰好两个樱桃", SlotsRules.CHERRY_PAIR_PAYOUT, SlotsSymbol.CHERRIES))
            put(payout("其他一对", SlotsRules.OTHER_PAIR_PAYOUT))
            put(payout("三个不同", 0))
            rule()
            gap(10)
            put(text("派彩含本金 · 理论返还率 $returnPercent", 13f, bold = true, lines = 2))
            gap(6)
            put(text("使用虚拟筹码练习。", 12f, Palette.muted))
        }
        MaterialAlertDialogBuilder(this@SlotsActivity)
            .setTitle("派彩表")
            .setView(bodyScroll(content))
            .setPositiveButton("关闭", null)
            .show()
    }

    private fun payout(combination: String, multiplier: Int, symbol: SlotsSymbol? = null) = with(ui) {
        column().apply {
            rule()
            put(row().apply {
                minimumHeight = dp(36)
                if (symbol != null) {
                    put(SlotsSymbolView(context, symbol), 26, 26)
                    gap(5)
                } else gap(31)
                flex(text(combination, 14f, lines = 2), WRAP)
                put(text("×$multiplier", 15f, if (multiplier > 1) Palette.red else Palette.ink,
                    bold = true, mono = true), WRAP, WRAP)
            })
        }
    }

    private fun chips(value: Long): String = integer.format(value)
    private fun signed(value: Long): String = (if (value > 0) "+" else "") + chips(value)

    private companion object {
        val WIDGETS = listOf(TableTab("派彩", Glyph.CARDS), TableTab("统计", Glyph.BARS), TableTab("记录", Glyph.LIST))
        val INITIAL_FACES = listOf(SlotsSymbol.SEVEN, SlotsSymbol.BELL, SlotsSymbol.CHERRIES)
        val REEL_NAMES = listOf("左轴", "中轴", "右轴")
        val REEL_STOPS = listOf(.54f, .77f, 1f)
    }
}
