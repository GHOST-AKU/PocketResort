package app.swiss.baccarat

import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.accessibility.AccessibilityManager
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.TextView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import app.swiss.baccarat.table.CardView
import app.swiss.baccarat.table.Palette

internal class BlackjackActivity : ResortActivity() {
    private lateinit var session: TableSession<BlackjackState>
    private val game get() = session.state
    private enum class Panel(val title: String, val glyph: Glyph) {
        TABLE("牌桌", Glyph.CARDS),
        OVERVIEW("概览", Glyph.ROAD),
        STATS("统计", Glyph.BARS),
        HISTORY("记录", Glyph.LIST),
    }

    private var panel = Panel.OVERVIEW
    private var activeHandPanel: View? = null
    private var activeHeading: TextView? = null

    private val largeText: Boolean get() = resources.configuration.fontScale > 1.35f
    private val compactHands: Boolean get() = metrics.wide && metrics.height < 390
    private val actionHeight: Int get() = when {
        resources.configuration.fontScale >= 1.65f -> 62
        largeText -> 56
        metrics.short -> 44
        else -> 46
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        session = openChipSession(savedInstanceState, { BlackjackState(balance = it) }, BlackjackState::settledChips,
            { it.history.isNotEmpty() && (it.phase == BlackjackPhase.RESULT || it.phase == BlackjackPhase.BET && it.pending == 0L) })
        panel = Panel.entries.getOrElse(savedInstanceState?.getInt("panel") ?: Panel.OVERVIEW.ordinal) {
            Panel.OVERVIEW
        }
        super.onCreate(savedInstanceState)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putInt("panel", panel.ordinal)
        super.onSaveInstanceState(outState)
    }

    override fun createScreen(): View = with(ui) {
        activeHandPanel = null
        activeHeading = null
        val stats = BlackjackStatsPanel(ui, metrics, BlackjackStatistics.from(game))
        column().apply {
            setBackgroundColor(Palette.paper)
            put(gameHeader("21 点", "BLACKJACK", ::showHelp), MATCH, gameHeaderHeight)
            rule(Palette.ink)
            put(metadata(), MATCH, if (largeText) 48 else if (metrics.short) 30 else 35)
            rule(Palette.ink)
            if (metrics.wide) {
                flex(row().apply {
                    flex(table(), weight = 1.85f)
                    rule(Palette.ink)
                    flex(panelDeck(stats, wide = true))
                })
            } else {
                flex(panelDeck(stats, wide = false))
            }
            if (metrics.wide || selectedPanel(wide = false) == Panel.TABLE) {
                rule(Palette.ink)
                put(controls())
            }
        }
    }

    private fun selectedPanel(wide: Boolean) = when {
        wide && panel == Panel.TABLE -> Panel.OVERVIEW
        !wide && panel == Panel.OVERVIEW -> Panel.TABLE
        else -> panel
    }

    private fun panelDeck(stats: BlackjackStatsPanel, wide: Boolean): View = with(ui) {
        val panels = if (wide) listOf(Panel.OVERVIEW, Panel.STATS, Panel.HISTORY)
            else listOf(Panel.TABLE, Panel.STATS, Panel.HISTORY)
        val selected = selectedPanel(wide)
        fun select(target: Panel) {
            if (target == selected) return
            panel = target
            refresh()
        }

        column().apply {
            setBackgroundColor(Palette.card)
            put(row().apply {
                for (tab in panels) {
                    val active = tab == selected
                    val tint = if (active) Palette.ink else Palette.muted
                    flex(column().apply {
                        flex(row().apply {
                            gravity = Gravity.CENTER
                            if (!metrics.short || !largeText) {
                                put(icon(tab.glyph, tint, 14), 15, MATCH)
                                gap(4)
                            }
                            put(text(tab.title, if (metrics.short) 12f else 13f, tint, bold = active), WRAP, MATCH)
                        })
                        put(View(context).apply {
                            setBackgroundColor(if (active) Palette.red else Palette.paper)
                        }, MATCH, 3)
                        press({ select(tab) }, tab.title)
                        isSelected = active
                    })
                }
            }, MATCH, if (largeText) 48 else if (metrics.short) 34 else 38)
            rule(Palette.ink)
            val content = when (selected) {
                Panel.TABLE -> table()
                Panel.OVERVIEW -> stats.overview()
                Panel.STATS -> stats.view()
                Panel.HISTORY -> stats.history(game.history)
            }
            if (selected == Panel.TABLE) {
                flex(content)
            } else {
                flex(SwipeFrame(context) { swipe ->
                    panels.getOrNull(panels.indexOf(selected) + swipe)?.let(::select)
                }.apply { addView(content, FrameLayout.LayoutParams(MATCH, MATCH)) })
            }
        }
    }

    private fun metadata(): View = with(ui) {
        val round = game.roundNumber + if (game.phase == BlackjackPhase.BET) 1 else 0
        row().apply {
            pad(metrics.gutter)
            flex(row().apply {
                put(label("靴", 9f), WRAP, MATCH)
                gap(4)
                put(text(index(game.shoeNumber), 13f, Palette.ink, bold = true, mono = true), WRAP, MATCH)
                gap(if (metrics.narrow) 5 else 10)
                put(text("/", 11f, Palette.muted), WRAP, MATCH)
                gap(if (metrics.narrow) 5 else 10)
                put(label("局", 9f), WRAP, MATCH)
                gap(4)
                put(text(index(round), 13f, Palette.ink, bold = true, mono = true), WRAP, MATCH)
                if (metrics.wide) {
                    gap(12)
                    put(label("余 ${count(game.shoe.size)} 张", 10f), WRAP, MATCH)
                }
            })
            put(label("可用筹码", 10f), WRAP, MATCH)
            gap(6)
            put(text(amount(game.available), if (metrics.short || metrics.narrow) 16f else 19f, Palette.ink,
                bold = true, mono = true, gravity = Gravity.END), WRAP, MATCH)
        }
    }

    private fun table(): View = with(ui) {
        column().apply {
            if (metrics.wide) {
                flex(row().apply {
                    flex(bodyScroll(column().apply {
                        setBackgroundColor(Palette.panel)
                        val dealer = dealerPanel()
                        if (metrics.roomyTable) expandTableArea(this, dealer) else put(dealer)
                    }))
                    rule(Palette.ink)
                    flex(scrollHands(column().apply {
                        setBackgroundColor(Palette.road)
                        val hands = playerPanels()
                        if (metrics.roomyTable && game.hands.size <= 1) expandTableArea(this, hands) else put(hands)
                    }))
                })
            } else {
                flex(scrollHands(column().apply {
                    expandTableArea(this, dealerPanel().apply { setBackgroundColor(Palette.panel) })
                    rule(Palette.line)
                    expandTableArea(this, playerPanels().apply { setBackgroundColor(Palette.road) })
                }))
            }
            rule(Palette.ink)
            put(tableStatus(), MATCH, if (largeText) WRAP else if (metrics.short) 30 else 35)
        }
    }

    private fun tableStatus() = with(ui) {
        val caption = when (game.phase) {
            BlackjackPhase.BET -> "选择筹码，设置本局主注"
            BlackjackPhase.INSURANCE -> "请选择是否购买保险"
            BlackjackPhase.PLAY -> if (game.hands.size > 1) "轮到你 · 第 ${game.activeHand + 1} 手" else "轮到你"
            BlackjackPhase.RESULT -> "本局已结算"
        }
        val staked = if (game.phase == BlackjackPhase.BET) game.pending else game.hands.sumOf { it.wager }
        row().apply {
            setBackgroundColor(Palette.card)
            pad(if (metrics.wide) 8 else metrics.gutter, if (largeText) 5 else 0)
            put(View(context).apply { setBackgroundColor(Palette.ink) }, 4, 4)
            gap(5)
            flex(text(caption, 11f, Palette.ink, bold = true, lines = 2), WRAP)
            gap(5)
            put(label("本局主注", 9f), WRAP, WRAP)
            gap(5)
            put(text(amount(staked), 15f, Palette.red, bold = true, mono = true), WRAP, WRAP)
        }
    }

    private fun scrollHands(contents: View) = with(ui) {
        val active = activeHandPanel
        bodyScroll(contents).apply {
            if (active != null) post {
                val bounds = Rect()
                active.getDrawingRect(bounds)
                offsetDescendantRectToMyCoords(active, bounds)
                when {
                    bounds.top < scrollY || bounds.height() > height -> scrollTo(0, bounds.top)
                    bounds.bottom > scrollY + height -> scrollTo(0, bounds.bottom - height)
                }
            }
        }
    }

    private fun playerPanels(): View = with(ui) {
        val split = game.hands.size > 1
        if (!split) return playerPanel(game.hands.singleOrNull(), 0, split = false)
        column().apply {
            if (metrics.width >= 900 && !largeText) {
                game.hands.indices.chunked(2).forEachIndexed { rowIndex, hands ->
                    if (rowIndex > 0) rule()
                    put(row().apply {
                        flex(playerPanel(game.hands[hands.first()], hands.first(), split = true), WRAP)
                        rule()
                        if (hands.size == 2) {
                            flex(playerPanel(game.hands[hands.last()], hands.last(), split = true), WRAP)
                        } else {
                            flex(View(context), WRAP)
                        }
                    })
                }
            } else {
                game.hands.forEachIndexed { index, hand ->
                    if (index > 0) rule()
                    put(playerPanel(hand, index, split = true))
                }
            }
        }
    }

    private fun dealerPanel(): View {
        val revealed = game.phase == BlackjackPhase.RESULT
        val cards = if (revealed) game.dealer else game.dealer.take(1)
        val score = cards.takeIf { it.isNotEmpty() }?.let(Blackjack::score)
        val status = when {
            score == null -> "等待发牌"
            !revealed -> "暗牌未翻开"
            Blackjack.hasNatural(cards) -> "黑杰克"
            score.total > 21 -> "爆牌"
            score.total >= 17 -> "停牌"
            else -> "未补牌"
        }
        return handPanel("庄家", "DEALER", status, score, cards, faceDown = cards.isNotEmpty() && !revealed)
    }

    private fun playerPanel(hand: BlackjackHand?, index: Int, split: Boolean): View {
        val active = game.phase == BlackjackPhase.PLAY && game.activeHand == index
        val pending = hand?.cards?.size == 1
        val title = if (split) "第 ${index + 1} 手" else "你的手牌"
        val status = when (hand?.status) {
            null -> "等待发牌"
            BlackjackStatus.ACTIVE -> when {
                pending -> "等待补牌"
                game.phase == BlackjackPhase.INSURANCE -> "等待保险选择"
                active && split -> "当前手牌"
                else -> "正在操作"
            }
            BlackjackStatus.STAND -> "已停牌"
            BlackjackStatus.BUST -> "爆牌"
            BlackjackStatus.SURRENDER -> "已投降"
            BlackjackStatus.BLACKJACK -> "黑杰克"
            BlackjackStatus.WIN -> "胜出"
            BlackjackStatus.LOSE -> "落败"
            BlackjackStatus.PUSH -> "和局"
        }
        return handPanel(
            title, if (split) null else "PLAYER", status, hand?.score?.takeUnless { pending },
            hand?.cards.orEmpty(), active = active, wager = hand?.takeIf { split }?.wager,
        ).also { if (active) activeHandPanel = it }
    }

    private fun handPanel(
        title: String,
        english: String?,
        status: String,
        score: BlackjackScore?,
        cards: List<Card>,
        faceDown: Boolean = false,
        active: Boolean = false,
        wager: Long? = null,
    ) = with(ui) {
        column().apply {
            val split = wager != null
            val compact = compactHands || metrics.short || split
            pad(if (metrics.wide) 10 else metrics.gutter, if (metrics.short) 7 else 12)
            val caption = if (wager == null) status else "$status · 下注 ${amount(wager)}"
            val headlineColor = if (active) Palette.red else Palette.ink
            val heading = row().apply {
                val titleView = text(title, if (compact || largeText) 18f else 24f,
                    headlineColor, bold = true, lines = 2).apply {
                    if (Build.VERSION.SDK_INT >= 28) isAccessibilityHeading = true
                    if (active && split) {
                        contentDescription = "$title，$caption"
                        isFocusable = true
                    }
                }
                if (active && split) activeHeading = titleView
                put(titleView, WRAP, WRAP)
                if (english != null) {
                    gap(4)
                    put(label(english, 9f).apply {
                        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                    }, WRAP, WRAP)
                }
            }
            val points = score?.let {
                row().apply {
                    put(text(score.total.toString(), if (compact || !metrics.wide) 25f else 34f,
                        headlineColor, bold = true, mono = true).apply {
                        contentDescription = if (score.soft) "软 ${score.total} 点" else "${score.total} 点"
                    }, WRAP, WRAP)
                    if (score.soft) {
                        gap(2)
                        put(text("软", 9f, Palette.muted).apply {
                            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                        }, WRAP, WRAP)
                    }
                }
            }
            val captionView = text(caption, 11f, if (active) Palette.red else Palette.muted,
                gravity = Gravity.START, lines = 2).apply {
                if (active && split) importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            }
            val height = cardHeight(split)
            val rail = cardRail(cards, faceDown, height)
            if (metrics.wide) {
                put(row().apply {
                    flex(heading, WRAP)
                    points?.let { put(it, WRAP, WRAP) }
                })
                val cardsAndCaption = column().apply {
                    gravity = Gravity.CENTER_VERTICAL
                    gap(if (compact) 6 else 12)
                    put(rail, MATCH, height)
                    gap(if (compact) 4 else 6)
                    put(captionView)
                }
                if (!split) expandTableArea(this, cardsAndCaption) else put(cardsAndCaption)
            } else {
                put(row().apply {
                    flex(heading, WRAP)
                    points?.let { put(it, WRAP, WRAP) }
                })
                gap(5)
                put(rail, MATCH, height)
                gap(4)
                put(captionView)
            }
        }
    }

    private fun cardHeight(split: Boolean): Int = when {
        split -> if (metrics.short) 64 else 82
        metrics.wide -> {
            val laneWidth = ((metrics.width - 2) * 1.85f / 2.85f / 2f).toInt()
            val widthLimit = (laneWidth - 34) * 7 / 10
            val heightLimit = metrics.height - gameHeaderHeight - 35 - actionHeight - 139
            val maximum = if (metrics.roomyTable) (metrics.height * .48f).toInt() else 152
            minOf(heightLimit.coerceIn(50, maximum), widthLimit)
        }
        metrics.short -> 66
        else -> minOf(metrics.width * .56f, (metrics.height - 475) / 2f).toInt().coerceAtLeast(76)
    }

    private fun cardRail(cards: List<Card>, faceDown: Boolean, height: Int) = with(ui) {
        val cardWidth = height * 5 / 7
        val separation = if (height < 84) 5 else 8
        val rail = row().apply {
            gravity = Gravity.CENTER
            cards.forEachIndexed { index, card ->
                if (index > 0) gap(separation)
                put(CardView(context, card), cardWidth, height)
            }
            if (faceDown) {
                gap(separation)
                put(FrameLayout(context).apply {
                    contentDescription = "庄家暗牌"
                    importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_YES
                    addView(CardView(context, null), FrameLayout.LayoutParams(MATCH, MATCH))
                }, cardWidth, height)
            } else {
                repeat((2 - cards.size).coerceAtLeast(0)) { index ->
                    if (cards.isNotEmpty() || index > 0) gap(separation)
                    put(CardView(context, null), cardWidth, height)
                }
            }
        }
        HorizontalScrollView(context).apply {
            isFillViewport = true
            isHorizontalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_IF_CONTENT_SCROLLS
            addView(rail, FrameLayout.LayoutParams(WRAP, MATCH))
            if (cards.size > 2) post { scrollTo((rail.width - width).coerceAtLeast(0), 0) }
        }
    }

    private fun controls() = with(ui) {
        column().apply {
            setBackgroundColor(Palette.card)
            pad(metrics.gutter, if (metrics.short) 6 else 9)
            put(when (game.phase) {
                BlackjackPhase.BET -> bettingControls()
                BlackjackPhase.INSURANCE -> insuranceControls()
                BlackjackPhase.PLAY -> playerControls()
                BlackjackPhase.RESULT -> resultControls()
            })
        }
    }

    private fun bettingControls(): View = with(ui) {
        if (game.balance < Blackjack.ONE_CHIP) return row().apply {
            flex(text("余额不足 1 筹码。", 13f, Palette.muted, lines = 2), WRAP)
            gap(6)
            put(footerButton("筹码账户", primary = true, action = ::openSettings), WRAP, actionHeight)
        }
        val chips = row().apply {
            listOf(1, 10, 50, 100, 500).forEachIndexed { index, chip ->
                if (index > 0) gap(5)
                val enabled = chip * Blackjack.ONE_CHIP <= game.available
                flex(choice(chip.toString(), "下注 $chip 筹码", selected = false, action = change(enabled) {
                    game.place(chip)
                }).apply {
                    if (metrics.narrow && largeText) setPaddingRelative(dp(1), 0, dp(1), 0)
                }, actionHeight)
            }
        }
        val actions = row().apply {
            flex(footerButton("清空", action = change(game.pending > 0L) { game.clearBet() }), actionHeight)
            gap(5)
            flex(footerButton("沿用上局", action = change(game.lastBet in 1..game.balance) { game.repeatBet() }),
                actionHeight, 1.6f)
            gap(5)
            flex(footerButton("发牌", primary = true, action = change(game.pending > 0L) { game.deal() }), actionHeight, 1.35f)
        }
        if (metrics.wide && (!largeText || metrics.width >= 700)) row().apply {
            if (metrics.width >= 610) {
                put(column().apply {
                    put(text("筹码", 11f, Palette.ink, bold = true))
                    put(label("CHIPS", 8f))
                }, WRAP, WRAP)
                gap(12)
            }
            flex(chips, actionHeight, 1.35f)
            gap(10)
            put(View(context).apply { setBackgroundColor(Palette.line) }, 1, 24)
            gap(10)
            flex(actions, actionHeight)
        } else column().apply {
            put(chips)
            gap(6)
            put(actions)
        }
    }

    private fun insuranceControls(): View = with(ui) {
        val detail = column().apply {
            put(text("保险 ${amount(game.insurancePrice)} 筹码", 13f, bold = true, lines = 2))
            gap(3)
            put(text("庄家拿到黑杰克时，保险按 2:1 支付。", 11f, Palette.muted, lines = 2))
        }
        val actions = row().apply {
            flex(footerButton("跳过", action = play(BlackjackAction.DECLINE_INSURANCE)), actionHeight)
            gap(5)
            flex(footerButton("买保险", primary = true, action = play(BlackjackAction.INSURE)), actionHeight, 1.3f)
        }
        if (metrics.wide) row().apply {
            flex(detail, WRAP, 1.7f)
            gap(8)
            flex(actions, actionHeight)
        } else column().apply {
            put(detail)
            gap(6)
            put(actions)
        }
    }

    private fun playerControls() = with(ui) {
        val actions = row().apply {
            flex(footerButton("投降", action = play(BlackjackAction.SURRENDER)), actionHeight)
            gap(5)
            flex(footerButton("分牌", action = play(BlackjackAction.SPLIT)), actionHeight)
            gap(5)
            flex(footerButton("加倍", action = play(BlackjackAction.DOUBLE)), actionHeight)
            gap(5)
            flex(footerButton("停牌", action = play(BlackjackAction.STAND)), actionHeight)
            gap(5)
            flex(footerButton("要牌", primary = true, action = play(BlackjackAction.HIT)), actionHeight, 1.3f)
        }
        if (game.insuranceBet > 0L && !metrics.wide) column().apply {
            put(label("保险未中", 10f))
            gap(5)
            put(actions)
        } else row().apply {
            if (metrics.wide && (metrics.width >= 740 || game.insuranceBet > 0L)) {
                put(label(if (game.insuranceBet > 0L) "保险未中" else "轮到你", 10f, Palette.ink), WRAP, WRAP)
                gap(14)
            }
            flex(actions, actionHeight)
        }
    }

    private fun resultControls() = with(ui) {
        row().apply {
            flex(column().apply {
                put(label("本局结算", 10f))
                gap(3)
                put(text(signedAmount(game.net), 23f, if (game.net > 0L) Palette.red else Palette.ink,
                    bold = true, mono = true, lines = 2))
                if (game.insuranceBet > 0L) {
                    val insurance = signedAmount(game.insuranceReturn - game.insuranceBet)
                    put(text("保险 $insurance", 11f, Palette.muted, lines = 2))
                }
            }, WRAP)
            gap(8)
            put(footerButton("下一局", primary = true, action = { applyState(game.nextRound()) }),
                if (metrics.wide) 144 else 112, actionHeight)
        }
    }

    private fun footerButton(label: String, primary: Boolean = false, action: (() -> Unit)?) = with(ui) {
        val glyph = when (label) {
            "清空" -> Glyph.CLEAR
            "沿用上局" -> Glyph.REPEAT
            "发牌" -> Glyph.PLAY
            "下一局" -> Glyph.NEXT
            else -> null
        }
        button(label, glyph.takeUnless { metrics.narrow || largeText }, prominent = primary, small = true, action = action).apply {
            setSingleLine(false)
            if (label == "沿用上局" && !largeText) textSize = 12f
            maxLines = 2
            includeFontPadding = false
            setPaddingRelative(dp(5), 0, dp(5), 0)
        }
    }

    private fun change(enabled: Boolean, next: () -> BlackjackState?): (() -> Unit)? =
        if (enabled) ({ applyState(next()) }) else null

    private fun play(action: BlackjackAction) = change(game.can(action)) { game.play(action) }

    private fun applyState(next: BlackjackState?) {
        if (next == null) return
        if (preferences.haptics) root.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        val previous = game
        val usedKeyboard = root.findFocus() != null
        if (!commitTable(session, next, next.history.size > previous.history.size)) return
        refresh()
        if (game.phase == BlackjackPhase.PLAY && game.hands.size > 1 &&
            (game.activeHand != previous.activeHand || game.hands.size != previous.hands.size)) {
            activeHeading?.let { heading ->
                heading.post {
                    val accessibility = getSystemService(AccessibilityManager::class.java)
                    if (accessibility?.isTouchExplorationEnabled == true) {
                        heading.performAccessibilityAction(AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS, null)
                    } else if (usedKeyboard) {
                        heading.requestFocus()
                    }
                }
            }
        }
    }

    private fun showHelp() = with(ui) {
        val rules = column().apply {
            pad(20, 14)
            val sections = listOf(
                "目标" to "在不超过 21 点的前提下，让你的点数高于庄家。2–9 按牌面计点，10、J、Q、K 均为 10 点。A 可算 1 或 11 点。A 计 11 点的手牌为软点。",
                "庄家与保险" to "使用六副牌。庄家 17 点及以上停牌，包括软 17。明牌为 A 时，玩家可以用主注的一半买保险，庄家查牌后若为黑杰克，保险净赢 2:1。明牌为 10 点时，庄家先查牌。",
                "操作" to "要牌加一张牌，停牌即结束当前手。手中有两张牌时，可以加倍下注，只再拿一张。两张牌点值相同可以分牌，最多分成四手。分牌后可加倍。分 A 后每手只发一张牌，不能再分。",
                "投降" to "庄家完成查牌后，可对尚未操作的原始两张牌投降，收回一半主注。",
                "结算" to "原始两张牌为 A 和 10 点牌时是黑杰克，净赢 3:2。其他胜局净赢 1:1，同点退回下注。超过 21 点立即爆牌，即使庄家随后爆牌也会输。最低下注 1 筹码。",
            )
            sections.forEachIndexed { index, (title, copy) ->
                if (index != 0) {
                    gap(12)
                    rule()
                    gap(11)
                }
                put(text(title, 16f, bold = true))
                gap(6)
                put(text(copy, 13f, Palette.muted, lines = 10).apply { setLineSpacing(ui.dp(4).toFloat(), 1f) })
            }
        }
        MaterialAlertDialogBuilder(this@BlackjackActivity)
            .setTitle("21 点玩法")
            .setView(bodyScroll(rules))
            .setPositiveButton("了解", null)
            .show()
        Unit
    }
}
