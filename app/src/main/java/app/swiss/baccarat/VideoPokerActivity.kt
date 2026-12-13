package app.swiss.baccarat

import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.roundToInt
import app.swiss.baccarat.table.CardView
import app.swiss.baccarat.table.Palette

internal class VideoPokerActivity : ResortActivity() {
    private lateinit var session: TableSession<VideoPokerState>
    private val game get() = session.state
    private val formatter = NumberFormat.getIntegerInstance(Locale.US)
    private val slots = mutableListOf<CardSlot>()
    private lateinit var holdCount: TextView
    private lateinit var primary: MaterialButton
    private var tableScroll: ScrollView? = null
    private var oddsScroll: ScrollView? = null
    private var animatedPositions = emptySet<Int>()
    private var widget = 0
    private var handSheet: LinearLayout? = null
    private var resetHolds: MaterialButton? = null
    private var holdFooter: TextView? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        session = openChipSession(savedInstanceState, { VideoPokerState(balance = it / CENTS_PER_CHIP) },
            VideoPokerState::settledChips, { it.round != null && !it.inPlay })
        widget = savedInstanceState?.getInt("poker_widget")?.coerceIn(WIDGETS.indices) ?: 0
        super.onCreate(savedInstanceState)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putInt("poker_widget", widget)
        super.onSaveInstanceState(outState)
    }

    override fun createScreen(): View = with(ui) {
        val tableOffset = tableScroll?.scrollY ?: 0
        val oddsOffset = oddsScroll?.scrollY ?: 0
        val twoPanes = metrics.wide
        slots.clear()
        handSheet = null
        resetHolds = null
        holdFooter = null
        column().apply {
            put(gameHeader("视频扑克", "VIDEO POKER", ::showHelp), MATCH, gameHeaderHeight)
            rule(Palette.ink)
            val phase = when {
                game.inPlay -> "保留与换牌"
                game.round != null -> "上一手已结算"
                else -> "等待发牌"
            }
            put(tableMetadata("单副牌 · $phase", "可用筹码", session.formatWholeBalance(game.balance)),
                MATCH, if (metrics.short) 28 else 33)
            rule(Palette.ink)
            val table = scrolling(column().apply {
                setBackgroundColor(Palette.panel)
                val hands = table(twoPanes)
                expandTableArea(this, hands)
                if (!twoPanes) {
                    rule(Palette.ink)
                    expandTableArea(this, oddsSidebar(oddsOffset, inline = true))
                }
            }, tableOffset)
            tableScroll = table
            if (twoPanes) {
                flex(row().apply {
                    flex(table, weight = 1.85f)
                    rule(Palette.ink)
                    flex(oddsSidebar(oddsOffset, inline = false))
                })
            } else {
                oddsScroll = null
                flex(table)
            }
            rule(Palette.ink)
            put(controls())
            animatedPositions = emptySet()
        }
    }

    private fun oddsSidebar(offset: Int, inline: Boolean): View = with(ui) {
        val panel = if (widget == 0) payTable() else handPanel()
        val content = if (inline) panel else scrolling(panel, offset).also { oddsScroll = it }
        tableSidebar(WIDGETS, widget, 34, { index ->
            widget = index
            oddsScroll = null
            refresh()
        }, content, inline = inline)
    }

    private fun scrolling(content: View, offset: Int): ScrollView = ui.bodyScroll(content).apply {
        if (offset > 0) post { scrollTo(0, offset) }
    }

    private fun table(twoPanes: Boolean) = with(ui) {
        val paneWidth = if (twoPanes) ((metrics.width - 1) * 1.85f / 2.85f).roundToInt() else metrics.width
        val tableInset = if (metrics.narrow) 6 else 9
        val surfaceWidth = (paneWidth - 2 * tableInset).coerceAtLeast(1)
        val surfacePadding = if (metrics.narrow) 6 else 9
        val cardRowWidth = surfaceWidth - 2 * surfacePadding
        val cardGap = if (metrics.narrow) 4 else 7
        val maxCardHeight = when {
            metrics.short -> 80
            metrics.compact && twoPanes -> 127
            metrics.compact -> 108
            metrics.roomyTable -> (metrics.height * .43f).toInt().coerceAtLeast(152)
            else -> 152
        }
        val preferredHeight = ((cardRowWidth - 4 * cardGap) / 5f * 1.4f).roundToInt()
        val holdSpace = if (twoPanes && game.inPlay) 7 else 0
        val cardHeight = (preferredHeight - holdSpace).coerceIn(50, maxCardHeight)
        val round = game.round
        val surface = column().apply {
            setBackgroundColor(Palette.ink)
            pad(1, 1)
            put(row().apply {
                pad(surfacePadding)
                flex(column().apply {
                    put(text("五张换牌", if (metrics.short) 15f else 20f, Palette.card, bold = true))
                    put(label("JACKS OR BETTER", 9f, 0xffd3c8ba.toInt()))
                }, WRAP)
                gap(5)
                holdCount = label(holdSummary(), 10f, Palette.card)
                put(holdCount, WRAP, WRAP)
            }, MATCH, if (metrics.short) 37 else 43)
            val cardArea = column().apply {
                gravity = Gravity.CENTER_VERTICAL
                setBackgroundColor(Palette.road)
                pad(surfacePadding, if (metrics.short) 5 else 8)
                put(row().apply {
                    gravity = Gravity.TOP
                    repeat(5) { position ->
                        if (position > 0) gap(cardGap)
                        val slot = cardSlot(round, position, cardHeight)
                        slots.add(slot)
                        flex(slot.view, WRAP)
                    }
                })
            }
            expandTableArea(this, cardArea)
            put(tableResult(round))
        }
        column().apply {
            gravity = Gravity.CENTER_HORIZONTAL
            pad(tableInset, if (metrics.short) 6 else 9)
            expandTableArea(this, surface)
        }
    }

    private fun tableResult(round: VideoPokerRound?): View = with(ui) {
        row().apply {
            val returned = round?.returned
            setBackgroundColor(if (returned != null && returned > 0L) Palette.onRed else Palette.card)
            pad(if (metrics.narrow) 7 else 10, if (metrics.short) 6 else 9)
            flex(column().apply {
                put(text(resultTitle(), if (metrics.short) 15f else 19f, Palette.ink, bold = true, lines = 2))
                gap(4)
                put(text(resultDetail(), 12f, Palette.muted, lines = 3).apply {
                    accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
                })
            }, WRAP)
            gap(7)
            put(column().apply {
                gravity = Gravity.END
                val title = if (returned == null) "本手下注" else "返还"
                put(label(title, 9f))
                val value = returned ?: (round?.wager ?: game.wager).toLong()
                put(text(formatter.format(value), 20f, Palette.red, bold = true, mono = true))
            }, WRAP, WRAP)
        }
    }

    private fun cardSlot(round: VideoPokerRound?, position: Int, cardHeight: Int): CardSlot = with(ui) {
        val card = round?.cards?.get(position)
        val badge = text("", 12f, Palette.muted, bold = true, gravity = Gravity.CENTER, lines = 2)
        val view = column().apply {
            put(CardView(context, card).apply {
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                if (preferences.motion && position in animatedPositions) {
                    alpha = 0.25f
                    translationY = dp(7).toFloat()
                    animate().alpha(1f).translationY(0f).setDuration(160L)
                        .setStartDelay(position * 24L).start()
                }
            }, MATCH, cardHeight)
            if (round?.inPlay == true) {
                gap(3)
                badge.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                badge.minimumHeight = dp(24)
                put(badge)
                press({ toggleHold(position) }, cardDescription(card, position))
                accessibilityDelegate = object : View.AccessibilityDelegate() {
                    override fun onInitializeAccessibilityNodeInfo(host: View, info: AccessibilityNodeInfo) {
                        super.onInitializeAccessibilityNodeInfo(host, info)
                        info.className = "android.widget.ToggleButton"
                        info.isCheckable = true
                        info.isChecked = host.isSelected
                    }
                }
            } else if (card != null) {
                contentDescription = cardDescription(card, position)
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_YES
            } else {
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
            }
        }
        CardSlot(view, badge).also { it.setHeld(round?.inPlay == true && round.isHeld(position)) }
    }

    private fun cardDescription(card: Card?, position: Int): String {
        val suit = when (card?.suit) {
            0 -> "黑桃"
            1 -> "红桃"
            2 -> "梅花"
            3 -> "方块"
            else -> ""
        }
        return "第 ${position + 1} 张，$suit ${card?.label.orEmpty()}"
    }

    private fun holdActions(): View = with(ui) {
        row().apply {
            holdFooter = text(holdSummary(), 12f, Palette.ink, bold = true)
            flex(checkNotNull(holdFooter), WRAP)
            gap(5)
            val held = (game.round?.heldCount ?: 0) > 0
            resetHolds = button("清除保留", null, small = true, action = ::clearHolds).apply { isEnabled = held }
            put(checkNotNull(resetHolds), if (metrics.narrow) 76 else 96, 42)
        }
    }

    private fun controls() = with(ui) {
        column().apply {
            setBackgroundColor(Palette.card)
            pad(metrics.gutter, if (metrics.compact) 5 else 8)
            val wagers = if (game.inPlay) null else {
                row().apply {
                    VIDEO_POKER_WAGERS.forEachIndexed { index, wager ->
                        if (index > 0) gap(5)
                        val action: (() -> Unit)? = if (wager <= game.balance) {
                            { selectWager(wager) }
                        } else null
                        flex(choice(wager.toString(), "下注 $wager 筹码", wager == game.wager, action), 48)
                    }
                }
            }
            val unavailable = when {
                game.inPlay || game.canDeal -> null
                game.balance == 0L -> "筹码不足，可在全局设置中恢复账户。"
                else -> "请调低下注金额以发下一手。"
            }
            val action = if (game.inPlay || game.canDeal) ::play else null
            primary = button(primaryLabel(), if (game.inPlay) Glyph.NEXT else Glyph.PLAY, prominent = true, action = action)
            if (metrics.wide) {
                unavailable?.let {
                    put(text(it, 13f, Palette.muted, lines = 2))
                    gap(4)
                }
                put(row().apply {
                    gravity = Gravity.END or Gravity.CENTER_VERTICAL
                    flex(wagers ?: holdActions(), WRAP)
                    gap(12)
                    val actionWidth = ((metrics.width - 2 * metrics.gutter) / 3).coerceIn(160, 280)
                    put(primary, actionWidth, 48)
                })
            } else {
                put(wagers ?: holdActions())
                gap(4)
                unavailable?.let {
                    put(text(it, 13f, Palette.muted, lines = 2))
                    gap(4)
                }
                put(primary, MATCH, 48)
            }
        }
    }

    private fun payTable() = with(ui) {
        val round = game.round
        val winningRank = round?.takeIf { it.wager == game.wager }?.rank
        val wager = if (game.inPlay) round?.wager ?: game.wager else game.wager
        column().apply {
            setBackgroundColor(Palette.card)
            put(sidebarHeading("返还表", "下注 $wager"))
            rule(Palette.line)
            put(row().apply {
                pad(7, 2)
                flex(label("牌型", 9f), WRAP)
                put(label("倍数", 9f, Palette.muted), 40, WRAP)
                put(text("返还筹码", 9f, Palette.muted, gravity = Gravity.END), 57, WRAP)
            })
            rule(Palette.ink)
            for (rank in VideoPokerRank.entries) {
                if (rank.multiplier == 0) continue
                val winning = rank == winningRank
                val entry = row().apply {
                    pad(7, if (metrics.wide) 2 else 4)
                    if (winning) setBackgroundColor(Palette.onRed)
                    val color = if (winning) Palette.red else Palette.ink
                    flex(text(rank.title, 12f, color, bold = winning, lines = 2), WRAP)
                    put(text("×${rank.multiplier}", 11f, color, bold = true, mono = true), 40, WRAP)
                    put(text(formatter.format(wager.toLong() * rank.multiplier), 11f, color, bold = winning,
                        mono = true, gravity = Gravity.END), 57, WRAP)
                }
                expandTableArea(this, entry)
                rule(Palette.line)
            }
            put(text("返还含本金。", 10f, Palette.muted).apply { pad(7, 5) })
        }
    }

    private fun handPanel(): View = ui.column().apply {
        handSheet = this
        updateHandSheet()
    }

    private fun updateHandSheet(): Unit = with(ui) {
        val sheet = handSheet ?: return
        val round = game.round
        sheet.removeAllViews()
        sheet.setBackgroundColor(Palette.card)
        sheet.apply {
            put(sidebarHeading("本手牌张", if (game.inPlay) "已保留 ${round?.heldCount ?: 0} / 5" else ""))
            rule(Palette.line)
            if (round != null) {
                val rank = round.rank ?: VideoPoker.evaluate(round.cards)
                put(sidebarHeading(if (game.inPlay) "当前牌型" else "结算牌型", rank.title))
                rule(Palette.line)
                round.cards.forEachIndexed { index, card ->
                    expandTableArea(this, row().apply {
                        pad(8, 5)
                        val color = if (card.isRed) Palette.red else Palette.ink
                        put(label((index + 1).toString().padStart(2, '0'), 10f), 27, WRAP)
                        val suit = listOf("黑桃", "红桃", "梅花", "方块")[card.suit]
                        flex(text("$suit ${card.label}", 13f, color, bold = true), WRAP)
                        val status = when {
                            !game.inPlay -> if (round.isHeld(index)) "保留" else "换入"
                            round.isHeld(index) -> "已保留"
                            else -> "待换"
                        }
                        put(text(status, 11f, if (round.isHeld(index)) Palette.red else Palette.muted), WRAP, WRAP)
                    })
                    rule(Palette.line)
                }
                if (game.inPlay) put(text("当前牌型随换牌改变，以结算为准。", 11f, Palette.muted, lines = 2).apply {
                    pad(8, 6)
                })
            } else {
                put(tableNote("发牌后可查看五张牌和保留状态。"))
                for ((action, detail) in listOf("发牌" to "从一副牌中抽五张", "保留" to "点按想留下的牌", "取消保留" to "再次点按已选牌", "换牌" to "替换未保留的牌", "结算" to "J 或以上对子起奖")) {
                    rule(Palette.line)
                    expandTableArea(this, infoRow(action, detail))
                }
            }
        }
    }

    private fun holdSummary() = if (game.inPlay) "已保留 ${game.round?.heldCount ?: 0} / 5" else "单副牌 · 52 张"

    private fun resultTitle() = when {
        game.inPlay -> "选择要保留的牌"
        game.round != null -> checkNotNull(game.round?.rank).title
        else -> "五张牌，一次换牌"
    }

    private fun resultDetail(): String {
        val result = game.round
        return when {
            game.inPlay -> "点按牌面保留或取消。"
            result == null -> "选择下注金额，然后发牌。"
            else -> {
                val returned = checkNotNull(result.returned)
                val net = returned - result.wager
                val netLabel = when {
                    net > 0 -> "净赢 +${formatter.format(net)}"
                    net < 0 -> "净输 −${formatter.format(-net)}"
                    else -> "收回本金"
                }
                netLabel
            }
        }
    }

    private fun primaryLabel(): String {
        if (!game.inPlay) return "发牌"
        val unheld = 5 - checkNotNull(game.round).heldCount
        return if (unheld == 0) "亮牌" else "换 $unheld 张"
    }

    private fun play() {
        val round = game.round
        val positions = if (round?.inPlay == true) {
            round.cards.indices.filterNot(round::isHeld).toSet()
        } else {
            (0..4).toSet()
        }
        if (save(if (game.inPlay) game.draw() else game.deal())) {
            animatedPositions = positions
            tableScroll?.scrollTo(0, 0)
            refresh()
        }
    }

    private fun selectWager(wager: Int) {
        if (game.wager != wager && save(game.selectWager(wager))) refresh()
    }

    private fun toggleHold(position: Int) {
        if (save(game.toggleHold(position))) updateHolds()
    }

    private fun clearHolds() {
        val round = game.round ?: return
        if (round.inPlay && round.heldCount > 0 && save(game.copy(round = round.copy(holdMask = 0)))) updateHolds()
    }

    private fun updateHolds() {
        val round = checkNotNull(game.round)
        slots.forEachIndexed { index, slot -> slot.setHeld(round.isHeld(index)) }
        holdCount.text = holdSummary()
        holdFooter?.text = holdSummary()
        resetHolds?.isEnabled = round.heldCount > 0
        updateHandSheet()
        val label = primaryLabel()
        primary.text = label
        primary.contentDescription = label
    }

    private fun save(next: VideoPokerState?): Boolean {
        if (next == null || !commitTable(session, next, game.inPlay && !next.inPlay)) return false
        if (preferences.haptics) root.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        return true
    }

    private fun showHelp() = with(ui) {
        val rules = column().apply {
            pad(20, 14)
            listOf(
                "发牌" to "选择下注后发五张牌，筹码随即扣除。每局重新洗一副标准 52 张牌。",
                "保留与换牌" to "点按想保留的牌，再换掉其余牌。补牌来自本局同一副牌。若全部保留，点「亮牌」结算。",
                "结算" to "一对 J、Q、K 或 A 起有返还。顺子中的 A 可作 A–2–3–4–5 的低牌，也可作 10–J–Q–K–A 的高牌。皇家同花顺在所有下注档位固定返还 250 倍。返还倍数包含本金。",
                "进度" to "结算后的筹码进入统一账户。离桌自动清除本手牌，未结算的下注会退回。",
            ).forEachIndexed { index, (title, detail) ->
                if (index > 0) {
                    gap(10)
                    rule()
                    gap(10)
                }
                put(text(title, 16f, bold = true))
                gap(5)
                put(text(detail, 14f, Palette.muted, lines = 12).apply {
                    setLineSpacing(dp(3).toFloat(), 1f)
                })
            }
        }
        MaterialAlertDialogBuilder(this@VideoPokerActivity)
            .setTitle("视频扑克玩法")
            .setView(bodyScroll(rules))
            .setPositiveButton("完成", null)
            .show()
        Unit
    }

    private inner class CardSlot(val view: LinearLayout, private val badge: TextView) {
        fun setHeld(held: Boolean) {
            view.isSelected = held
            badge.text = if (held) "已保留" else "保留"
            badge.setTextColor(if (held) Palette.card else Palette.muted)
            badge.background = if (held) GradientDrawable().apply {
                setColor(Palette.red)
                setStroke(ui.dp(1), Palette.red)
            } else GradientDrawable().apply {
                setColor(Palette.paper)
                setStroke(ui.dp(1), Palette.line)
            }
        }
    }

    private companion object {
        val WIDGETS = listOf(TableTab("返还表", Glyph.BARS), TableTab("本手", Glyph.CARDS))
    }
}
