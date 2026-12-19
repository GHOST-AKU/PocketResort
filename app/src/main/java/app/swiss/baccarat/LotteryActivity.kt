package app.swiss.baccarat

import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import android.window.OnBackInvokedDispatcher
import androidx.appcompat.app.AlertDialog
import app.swiss.baccarat.table.Palette
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import java.util.UUID

internal const val OPEN_TICKETS = "open_tickets"

internal class LotteryActivity : ResortActivity() {
    private var tab = Tab.DRAW
    private var filter = Filter.ALL
    private var numbers = IntArray(3) { -1 }
    private var cursor = 0
    private var offer: ScratchKind? = null
    private var route = ScratchRoute.REEF
    private var scratchId: String? = null
    private var receiptId: String? = null
    private var scratchOrigin = Tab.INSTANT
    private var shownTickets = PAGE_SIZE

    private lateinit var snapshot: LotterySnapshot
    private lateinit var windowState: LotteryWindow
    private val account get() = snapshot.account
    private val ledger get() = account.lottery
    private val currentScratch get() = account.scratch.firstOrNull { it.id == scratchId }
    private val openScratch get() = account.scratch.firstOrNull { !it.complete }
    private val activeReceipt get() = ledger.tickets.firstOrNull { it.id == receiptId }
    private val twoPanels get() = metrics.wide && resources.configuration.fontScale <= 1.3f
    private val slim get() = metrics.compact || !twoPanels
    private val scrollPositions = mutableMapOf<String, Int>()

    private var scroll: ScrollView? = null
    private var renderedPage = ""
    private var restLabel: TextView? = null
    private var timer: TextView? = null
    private var purchaseButton: MaterialButton? = null
    private var scratchBoard: ScratchBoard? = null
    private var scratchProgress: TextView? = null
    private var drawingScreen = false
    private var confirmation: AlertDialog? = null
    private var restMillis = 0L
    private var watchedDraw: Long? = null
    private var replayDraw: Long? = null
    private var printTicket: String? = null
    private val handler = Handler(Looper.getMainLooper())
    private val second = object : Runnable {
        override fun run() {
            updateTime()
            handler.postDelayed(this, 1_000L)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        if (intent.getBooleanExtra(OPEN_TICKETS, false)) tab = Tab.WALLET
        savedInstanceState?.let { state ->
            tab = Tab.entries[state.getInt("tab").coerceIn(Tab.entries.indices)]
            filter = Filter.entries[state.getInt("filter").coerceIn(Filter.entries.indices)]
            numbers = state.getIntArray("numbers")?.takeIf { it.size == 3 } ?: numbers
            cursor = state.getInt("cursor").coerceIn(numbers.indices)
            offer = ScratchKind.entries.getOrNull(state.getInt("offer", -1))
            route = ScratchRoute.entries[state.getInt("route").coerceIn(ScratchRoute.entries.indices)]
            scratchId = state.getString("scratch")
            receiptId = state.getString("receipt")
            scratchOrigin = Tab.entries[state.getInt("scratch_origin", Tab.INSTANT.ordinal).coerceIn(Tab.entries.indices)]
            shownTickets = state.getInt("shown", PAGE_SIZE)
            for (key in state.getBundle("scroll")?.keySet().orEmpty()) {
                scrollPositions[key] = state.getBundle("scroll")?.getInt(key) ?: 0
            }
        }
        reconcile()
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 33) {
            onBackInvokedDispatcher.registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT, ::back)
        }
    }

    override fun onResume() {
        super.onResume()
        reconcile()
        refresh()
        handler.removeCallbacks(second)
        handler.postDelayed(second, 1_000L)
    }

    override fun onPause() {
        scratchBoard?.flushGesture()
        handler.removeCallbacks(second)
        super.onPause()
    }

    override fun onDestroy() {
        confirmation?.dismiss()
        super.onDestroy()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        scratchBoard?.flushGesture()
        super.onSaveInstanceState(outState)
        outState.putInt("tab", tab.ordinal)
        outState.putInt("filter", filter.ordinal)
        outState.putIntArray("numbers", numbers)
        outState.putInt("cursor", cursor)
        outState.putInt("offer", offer?.ordinal ?: -1)
        outState.putInt("route", route.ordinal)
        outState.putString("scratch", scratchId)
        outState.putString("receipt", receiptId)
        outState.putInt("scratch_origin", scratchOrigin.ordinal)
        outState.putInt("shown", shownTickets)
        rememberScroll()
        outState.putBundle("scroll", Bundle().apply {
            for ((page, position) in scrollPositions) putInt(page, position)
        })
    }

    @Deprecated("Used before Android 13")
    override fun onBackPressed() = back()

    private fun back() {
        when {
            tab == Tab.INSTANT && scratchId != null -> {
                scratchId = null
                tab = scratchOrigin
                refresh()
            }
            tab == Tab.INSTANT && offer != null -> {
                offer = null
                refresh()
            }
            tab == Tab.WALLET && receiptId != null -> {
                receiptId = null
                refresh()
            }
            else -> finish()
        }
    }

    private fun selectTab(next: Tab) {
        if (tab == next) return
        tab = next
        offer = null
        scratchId = null
        receiptId = null
        refresh()
    }

    private fun openScratch(ticket: ScratchTicket, from: Tab) {
        tab = Tab.INSTANT
        offer = null
        scratchId = ticket.id
        scratchOrigin = from
        refresh()
    }

    private fun reconcile(now: Long = System.currentTimeMillis()) {
        snapshot = ChipAccount.syncLottery(this, now, watchedDraw)
        windowState = LotteryRules.window(now, ledger.sealedThrough)
        restMillis = LoungeStore.remainingMillis(this)
    }

    private fun updateTime() {
        if (scratchBoard?.stroking == true) return
        val now = System.currentTimeMillis()
        val previous = windowState
        val computed = LotteryRules.window(now, ledger.sealedThrough)
        val due = ledger.nextPendingDraw
        if (previous.phase != LotteryPhase.CLOCK_CHANGED &&
            previous.period.drawAt <= now && previous.period.drawAt !in ledger.results
        ) watchedDraw = previous.period.drawAt
        if (computed.sealedThrough != ledger.sealedThrough || !snapshot.saved ||
            (due != null && due <= now) || watchedDraw != null ||
            account.scratch.any { it.complete && !it.settled }
        ) {
            val before = snapshot
            reconcile(now)
            if (watchedDraw in ledger.results) {
                if (tab == Tab.DRAW) replayDraw = watchedDraw
                watchedDraw = null
            }
            if (before != snapshot || previous != windowState) {
                refresh()
                return
            }
        } else {
            windowState = computed
            if (previous != windowState) {
                refresh()
                return
            }
        }
        restMillis = LoungeStore.remainingMillis(this)
        updateLabels(now)
    }

    override fun createScreen(): View = with(ui) {
        // A layout rebuild can happen between the user's down and up events.
        drawingScreen = true
        scratchBoard?.flushGesture()
        drawingScreen = false
        rememberScroll()
        restLabel = null
        timer = null
        purchaseButton = null
        scratchBoard = null
        scratchProgress = null
        val panel = when (tab) {
            Tab.DRAW -> drawPage()
            Tab.INSTANT -> currentScratch?.let { scratchPage(it) }
                ?: offer?.let { offerPage(it) } ?: catalogue()
            Tab.WALLET -> activeReceipt?.let { receiptPage(it) } ?: wallet()
        }
        renderedPage = when (tab) {
            Tab.DRAW -> "draw"
            Tab.INSTANT -> scratchId ?: offer?.name ?: "instant"
            Tab.WALLET -> receiptId ?: "wallet"
        }
        val scroller = bodyScroll(panel).apply {
            val position = scrollPositions[renderedPage] ?: 0
            if (position > 0) post { scrollTo(0, position) }
        }
        scroll = scroller
        column().apply {
            setBackgroundColor(Palette.paper)
            put(header("彩票柜台", "LOTTERY", ::showHelp, ::back).apply {
                setBackgroundColor(Palette.paper)
            }, MATCH, if (metrics.short) 53 else 64)
            rule(Palette.ink)
            val caption = when (tab) {
                Tab.DRAW -> "三位直选 · 北京时间"
                Tab.INSTANT -> currentScratch?.kind?.title ?: offer?.title ?: "即开票"
                Tab.WALLET -> "票夹"
            }
            put(tableMetadata(caption, "可用筹码", amount(account.balance)), MATCH, 33)
            restLabel = text("", 12f, Palette.ink, bold = true, lines = 2).apply {
                pad(metrics.gutter, 7)
                setBackgroundColor(Palette.onRed)
                put(this)
            }
            rule(Palette.ink)
            flex(tableSidebar(TABS, tab.ordinal, 48, { selectTab(Tab.entries[it]) }, scroller))
            footer()?.let { action ->
                rule(Palette.line)
                put(action)
            }
            updateLabels(System.currentTimeMillis())
        }
    }

    private fun rememberScroll() {
        scroll?.let { scrollPositions[renderedPage] = it.scrollY }
    }

    private fun updateLabels(now: Long) {
        timer?.text = countdownText(now)
        restLabel?.let { label ->
            label.visibility = if (restMillis > 0L) View.VISIBLE else View.GONE
            if (restMillis > 0L) label.text = "暂停售票 ${countdown(restMillis)} · 已购票可继续揭晓"
        }
        purchaseButton?.isEnabled = when (tab) {
            Tab.DRAW -> canBuyDraw()
            Tab.INSTANT -> offer?.let(::canBuyScratch) ?: false
            Tab.WALLET -> false
        }
    }

    private fun UiKit.page(body: LinearLayout.() -> Unit) = column().apply {
        setBackgroundColor(Palette.paper)
        pad(metrics.gutter, if (slim) 10 else 17)
        body()
    }

    private fun UiKit.split(main: View, side: View, mainWeight: Float = 1.24f): View {
        if (!twoPanels) return column().apply {
            expandTableArea(this, main)
            gap(11)
            expandTableArea(this, side)
        }
        return row().apply {
            gravity = Gravity.TOP
            flex(main, MATCH, mainWeight)
            cardGap(this, if (metrics.compact) 11 else 17)
            flex(side)
        }
    }

    private fun UiKit.drawPage() = page {
        val timeboard = drawTimeboard()
        val form = drawForm()
        if (twoPanels) {
            expandTableArea(this, split(form, column().apply {
                expandTableArea(this, timeboard)
                gap(12)
                expandTableArea(this, drawResults())
            }))
        } else {
            expandTableArea(this, timeboard)
            gap(11)
            expandTableArea(this, form)
            gap(11)
            expandTableArea(this, drawResults())
        }
    }

    private fun UiKit.drawTimeboard() = ticketPaper {
        val date = LotteryRules.date(windowState.period.drawAt)
        put(ticketBand("本期开奖", "$date · 北京时间"))
        expandTableArea(this, row().apply {
            setBackgroundColor(Palette.ink)
            pad(12)
            flex(text(countdownText(System.currentTimeMillis()), if (slim) 18f else 25f, Palette.card,
                bold = true, mono = true, lines = 2).also { timer = it }, WRAP)
            if (metrics.width >= 365) put(LotteryTicketArt(context, null), if (twoPanels) 126 else 86, MATCH)
        }, if (slim) 53 else 82)
        put(row().apply {
            flex(ticketLine("停售", "19:59"), WRAP)
            rule(Palette.line)
            flex(ticketLine("开奖", "20:00"), WRAP)
        })
        if (!snapshot.saved) put(text("开奖记录暂未保存，稍后重试。", 12f, Palette.red, lines = 2).apply { pad(12, 8) })
    }

    private fun countdownText(now: Long): String = when (windowState.phase) {
        LotteryPhase.SELLING -> "距停售  ${countdown(windowState.period.cutoffAt - now)}"
        LotteryPhase.CLOSED -> "距开奖  ${countdown(windowState.period.drawAt - now)}"
        LotteryPhase.CLOCK_CHANGED -> "设备时间早于已封盘期次"
    }

    private fun UiKit.drawForm() = ticketPaper {
        put(ticketBand("三位直选", "全中返还 9,000", Palette.red))
        expandTableArea(this, LotteryNumberPad(this@drawForm, metrics, numbers, cursor) { values, next ->
            numbers = values
            cursor = next
            purchaseButton?.isEnabled = canBuyDraw()
        })
        put(TicketPerforation(context), MATCH, 11)
        put(ticketStub("允许重号和前导零", "10 筹码 / 注"))
    }

    private fun UiKit.drawResults() = ticketPaper {
        val last = ledger.results.maxByOrNull { it.key }
        put(ticketBand("最近开奖", last?.let { LotteryRules.date(it.key) }.orEmpty()))
        if (last == null) {
            expandTableArea(this, text("尚无可回放的开奖号码。", 12f, Palette.muted, lines = 2).apply { pad(12, 12) })
        } else {
            val reveal = DrawNumberReveal(this@drawResults, last.value)
            expandTableArea(this, row().apply {
                pad(12, 7)
                put(reveal, WRAP, 43)
                flex(View(context), 1)
                put(button("回放", Glyph.REPEAT, small = true) { reveal.play(preferences.motion) }, WRAP, 48)
            })
            if (replayDraw == last.key) {
                reveal.post {
                    if (reveal.isAttachedToWindow && replayDraw == last.key) {
                        replayDraw = null
                        reveal.play(preferences.motion)
                    }
                }
            }
        }
        val bought = ledger.tickets.count { it.drawAt == windowState.period.drawAt }
        if (bought > 0) {
            rule(Palette.line)
            put(textButton("本期已购 $bought 张 · 查看票夹") { openWallet(Filter.DRAW) }, MATCH, 48)
        }
    }

    private fun UiKit.catalogue() = page {
        openScratch?.let { ticket ->
            put(ticketPaper {
                put(row().apply {
                    pad(12, 5)
                    val caption = "${ticket.kind.title} · 已揭晓 ${ticket.revealedCount}/${ticket.kind.cells}"
                    flex(text(caption, 13f, Palette.ink, bold = true, lines = 2), WRAP)
                    gap(8)
                    put(button("继续刮票", Glyph.NEXT, small = true) {
                        openScratch(ticket, Tab.INSTANT)
                    }, WRAP, 48)
                })
            })
            gap(12)
        }
        put(text("挑一张即开票", if (slim) 21f else 27f, Palette.ink, bold = true))
        gap(8)
        val beside = !twoPanels || metrics.width < 680
        val artHeight = if (slim) 95 else 135
        val covers = NEW_TICKETS.map { kind ->
            instantCover(kind, beside, slim, artHeight) {
                offer = kind
                refresh()
            }
        }
        if (beside) {
            covers.forEachIndexed { index, cover ->
                if (index > 0) gap(9)
                expandTableArea(this, cover)
            }
        } else expandTableArea(this, row().apply {
            gravity = Gravity.TOP
            covers.forEachIndexed { index, cover ->
                if (index > 0) cardGap(this, 13)
                flex(cover)
            }
        })
    }

    private fun UiKit.offerPage(kind: ScratchKind) = page {
        put(backLink("即开票目录"))
        gap(5)
        expandTableArea(this, split(ticketPaper {
            put(ticketBand(kind.title, kind.subtitle, kind.ticketInk()))
            expandTableArea(this, LotteryTicketArt(context, kind, route), if (slim) 106 else 168)
            if (kind == ScratchKind.TREASURE) {
                put(column().apply {
                    pad(12, 9)
                    put(text("选择航线", 15f, Palette.ink, bold = true))
                    gap(3)
                    put(row().apply {
                        ScratchRoute.entries.forEachIndexed { index, option ->
                            if (index > 0) gap(5)
                            flex(choice(option.caption, option.caption, option == route) {
                                route = option
                                refresh()
                            })
                        }
                    }, MATCH, 48)
                    put(text("三条航线使用同一组奖级和概率。", 12f, Palette.muted, lines = 2))
                })
            }
            put(TicketPerforation(context), MATCH, 11)
            put(ticketStub("${amount(kind.price)} 筹码 / 张", "最高返还 ${count(ScratchRules.highest(kind))}"))
        }, instantRules(kind)))
    }

    private fun UiKit.scratchPage(ticket: ScratchTicket) = page {
        put(backLink(if (scratchOrigin == Tab.WALLET) "我的彩票" else "即开票目录"))
        gap(5)
        val surface = ticketPaper {
            put(ticketBand(ticket.kind.title, ticket.route?.caption ?: ticket.kind.subtitle, ticket.kind.ticketInk()))
            expandTableArea(this, column().apply {
                pad(10, 7)
                if (ticket.kind == ScratchKind.LEGACY) {
                    val target = ScratchSymbol.entries[ticket.target]
                    put(text("目标符号  ${target.face} ${target.title}", 14f, Palette.ink, bold = true))
                    gap(6)
                }
                expandTableArea(this, ScratchBoard(context, ticket, ::scratchChanged).also { scratchBoard = it }, when (ticket.kind) {
                    ScratchKind.LEGACY -> if (slim) 174 else 207
                    ScratchKind.TREASURE -> if (slim) 218 else 270
                    else -> if (slim) 160 else 204
                })
            })
            put(TicketPerforation(context), MATCH, 12)
            if (ticket.complete) put(ticketLine(if (!ticket.settled) "待入账" else when (ticket.payout) {
                0L -> "未中奖"
                ticket.price -> "回本"
                else -> "已发奖"
            },
                "${amount(if (ticket.settled) ticket.payout else ticket.award)} 筹码"))
            put(text(ticket.playNote(), 13f, Palette.ink, bold = true, lines = 2).apply {
                pad(12, 6)
                scratchProgress = this
            })
            put(ticketStub("票号 ${shortId(ticket.id)}", "${amount(ticket.price)} 筹码"))
            put(ticketLine("购票时间 · 北京", LotteryRules.timestamp(ticket.purchasedAt)))
        }
        if (printTicket == ticket.id) {
            printTicket = null
            if (preferences.motion) surface.apply {
                alpha = .65f
                translationY = -dp(12).toFloat()
                animate().alpha(1f).translationY(0f).setDuration(220L).setInterpolator(DecelerateInterpolator()).start()
            }
        }
        expandTableArea(this, split(surface, instantRules(ticket.kind)))
    }

    private fun UiKit.backLink(caption: String) = row().apply {
        put(button(caption, Glyph.BACK, small = true, action = ::back), WRAP, 48)
    }

    private fun UiKit.footer(): View? = when (tab) {
        Tab.DRAW -> buyBar(
            if (account.balance < LotteryRules.PRICE) "可用筹码不足" else "顺序全中 · 概率 1/1,000",
            LotteryRules.PRICE, ::confirmDraw,
        )
        Tab.INSTANT -> {
            val ticket = currentScratch
            val kind = offer
            val pending = openScratch
            when {
                ticket != null && !ticket.complete -> actionBar("在票面拖动刮开，也可逐格点按。",
                    "全部揭晓", Glyph.CARDS, prominent = false) {
                    scratchChanged(ticket.id, List(ticket.kind.cells) { ScratchCoating.FULL })
                }
                ticket != null -> actionBar(
                    ticket.playNote(),
                    if (scratchOrigin == Tab.WALLET) "返回票夹" else "回即开票目录", Glyph.BACK, action = ::back,
                    showNoteOnNarrow = true,
                )
                kind != null && pending != null -> actionBar("先完成手上的${pending.kind.title}。",
                    "继续未刮完的票", Glyph.NEXT) { openScratch(pending, Tab.INSTANT) }
                kind != null -> buyBar(if (account.balance < kind.price) "可用筹码不足" else kind.title, kind.price) {
                    confirmScratch(kind)
                }
                else -> null
            }
        }
        Tab.WALLET -> if (activeReceipt != null) actionBar("票根保存在本地", "返回选号", Glyph.BACK) {
            selectTab(Tab.DRAW)
        } else null
    }

    private fun UiKit.buyBar(note: String, price: Long, confirm: () -> Unit) =
        actionBar(note, "确认购票 · ${amount(price)} 筹码", Glyph.CARDS, purchase = true, action = confirm)

    private fun UiKit.actionBar(
        note: String,
        title: String,
        glyph: Glyph,
        prominent: Boolean = true,
        purchase: Boolean = false,
        showNoteOnNarrow: Boolean = false,
        action: () -> Unit,
    ): View {
        val button = button(title, glyph, prominent = prominent, action = action)
        if (purchase) purchaseButton = button
        val tip = text(note, 12f, Palette.muted, lines = 2)
        return if (twoPanels) row().apply {
            setBackgroundColor(Palette.card)
            pad(metrics.gutter, 4)
            flex(tip, WRAP)
            gap(10)
            flex(button, 48, .82f)
        } else column().apply {
            setBackgroundColor(Palette.card)
            pad(metrics.gutter, 3)
            if (showNoteOnNarrow || (!metrics.short && !purchase && currentScratch?.complete == false)) {
                put(tip.apply { pad(0, 3) })
            } else if (note == "可用筹码不足") put(tip)
            put(button, MATCH, 48)
        }
    }

    private fun canBuyDraw() = windowState.phase == LotteryPhase.SELLING && snapshot.saved &&
        numbers.all { it in 0..9 } && account.balance >= LotteryRules.PRICE && restMillis == 0L

    private fun canBuyScratch(kind: ScratchKind) = account.balance >= kind.price && restMillis == 0L && openScratch == null

    private fun confirmDraw() {
        if (!canBuyDraw() || confirmation?.isShowing == true) return
        val digits = numbers.joinToString("")
        val drawAt = windowState.period.drawAt
        val request = UUID.randomUUID().toString()
        confirm("确认三位直选", "$digits\n${LotteryRules.date(drawAt)} 20:00（北京时间）\n扣除 10 筹码") {
            val change = ChipAccount.buyLottery(this, request, digits.toInt(), drawAt)
            reconcile()
            val ticket = change.ticket
            if (ticket != null) {
                numbers.fill(-1)
                cursor = 0
                tab = Tab.WALLET
                filter = Filter.DRAW
                receiptId = ticket.id
            } else toast(when (change.status) {
                LotterySaleStatus.INSUFFICIENT -> "可用筹码不足。"
                LotterySaleStatus.CLOSED, LotterySaleStatus.PERIOD_CHANGED -> "售票期次已变化，请重新确认。"
                LotterySaleStatus.TABLE_ACTIVE -> "请离开牌桌后购票。"
                LotterySaleStatus.RESTING -> "休息期间暂停售票。"
                else -> "购票未保存，请重试。"
            })
            refresh()
        }
    }

    private fun confirmScratch(kind: ScratchKind) {
        if (!canBuyScratch(kind) || confirmation?.isShowing == true) return
        val voyage = route.takeIf { kind == ScratchKind.TREASURE }
        val name = if (voyage == null) kind.title else "${kind.title} · ${voyage.caption}"
        val request = UUID.randomUUID().toString()
        confirm("确认购买即开票", "$name\n扣除 ${amount(kind.price)} 筹码") {
            val change = ChipAccount.buyScratch(this, request, kind, voyage)
            reconcile()
            val ticket = change.ticket
            if (ticket != null) {
                if (change.status == ScratchStatus.OK) printTicket = ticket.id
                openScratch(ticket, Tab.INSTANT)
            } else {
                toast(scratchError(change.status))
                refresh()
            }
        }
    }

    private fun confirm(title: String, message: String, buy: () -> Unit) {
        confirmation = MaterialAlertDialogBuilder(this)
            .setTitle(title)
            .setMessage(message)
            .setNegativeButton("取消", null)
            .setPositiveButton("确认购买") { _, _ -> buy() }
            .show().apply { setOnDismissListener { if (confirmation === this) confirmation = null } }
    }

    private fun scratchChanged(id: String, delta: List<Long>) {
        val change = ChipAccount.revealScratch(this, id, delta)
        val ticket = change.ticket
        if (ticket == null) {
            account.scratch.firstOrNull { it.id == id }?.let { scratchBoard?.update(it) }
            toast(scratchError(change.status))
            return
        }
        val before = account.scratch.firstOrNull { it.id == id }
        scratchBoard?.update(ticket, preferences.haptics)
        if (ticket.complete && before?.complete != true) {
            reconcile()
            if (!drawingScreen) {
                refresh()
                root.announceForAccessibility(currentScratch?.statusText() ?: ticket.statusText())
            }
        } else {
            snapshot = snapshot.copy(account = account.copy(scratch = account.scratch.map {
                if (it.id == id) ticket else it
            }))
            scratchProgress?.text = ticket.playNote()
        }
    }

    private fun scratchError(status: ScratchStatus) = when (status) {
        ScratchStatus.INSUFFICIENT -> "可用筹码不足。"
        ScratchStatus.TABLE_ACTIVE -> "请离开牌桌后购票。"
        ScratchStatus.RESTING -> "休息期间暂停售票。"
        else -> "即开票未保存，请重试。"
    }

    private fun openWallet(next: Filter) {
        tab = Tab.WALLET
        filter = next
        shownTickets = PAGE_SIZE
        receiptId = null
        refresh()
    }

    private fun UiKit.wallet() = page {
        put(row().apply {
            Filter.entries.forEachIndexed { index, choice ->
                if (index > 0) gap(6)
                flex(choice(choice.caption, choice.caption, choice == filter) { openWallet(choice) })
            }
        }, MATCH, 48)
        gap(10)
        val rows = buildList {
            if (filter != Filter.DRAW) account.scratch.forEach { ticket ->
                val detail = if (ticket.settled) "${ticket.statusText()} · 净额 ${signedAmount(ticket.payout - ticket.price)}"
                    else ticket.statusText()
                add(TicketRow(ticket.purchasedAt, ticket.kind.title, detail, ticket.kind.ticketInk(), "即开") {
                    openScratch(ticket, Tab.WALLET)
                })
            }
            if (filter != Filter.SCRATCH) ledger.tickets.forEach { ticket ->
                val date = LotteryRules.date(ticket.drawAt)
                add(TicketRow(ticket.purchasedAt, LotteryRules.format(ticket.number), "$date · ${drawStatus(ticket)}",
                    Palette.red, "定时") {
                    receiptId = ticket.id
                    refresh()
                })
            }
        }.sortedByDescending { it.time }
        put(ticketPaper {
            put(ticketBand("票根", "${rows.size} 张"))
            if (rows.isEmpty()) put(text("这里还没有${if (filter == Filter.ALL) "" else filter.caption}票根。",
                14f, Palette.muted, lines = 2).apply { pad(12, 15) })
            rows.take(shownTickets).forEachIndexed { index, entry ->
                if (index > 0) rule(Palette.grid)
                put(walletRow(entry))
            }
        })
        if (rows.size < 4) {
            gap(12)
            expandTableArea(this, row().apply {
                val kinds = when (filter) {
                    Filter.DRAW -> listOf(null)
                    Filter.SCRATCH -> NEW_TICKETS
                    Filter.ALL -> listOf(null, ScratchKind.TRIPLE)
                }
                kinds.forEachIndexed { index, kind ->
                    if (index > 0) cardGap(this, 8)
                    flex(column().apply {
                        expandTableArea(this, LotteryTicketArt(context, kind), 96)
                        put(text(kind?.title ?: "三位直选", 14f, bold = true, gravity = Gravity.CENTER), MATCH, 48)
                        press({
                            tab = if (kind == null) Tab.DRAW else Tab.INSTANT
                            offer = kind
                            refresh()
                        }, kind?.title ?: "三位直选", fill = Palette.card)
                    })
                }
            })
        }
        if (rows.size > shownTickets) put(textButton("显示更多") {
            shownTickets += PAGE_SIZE
            refresh()
        }, MATCH, 48)
    }

    private fun UiKit.walletRow(entry: TicketRow) = row().apply {
        pad(12, 8)
        minimumHeight = dp(62)
        put(label(entry.type, 10f, entry.tone), 35, WRAP)
        gap(6)
        flex(column().apply {
            put(text(entry.title, 16f, Palette.ink, bold = true))
            gap(4)
            put(text(entry.detail, 12f, Palette.muted, lines = 2))
        }, WRAP)
        gap(5)
        put(icon(Glyph.NEXT, Palette.muted, 17), 24, 24)
        press(entry.open, "${entry.title}，${entry.detail}", fill = Palette.card)
    }

    private fun UiKit.receiptPage(ticket: LotteryTicket) = page {
        put(backLink("我的彩票"))
        gap(5)
        val result = ledger.results[ticket.drawAt]
        val chosen = LotteryRules.format(ticket.number)
        val actual = result?.let(LotteryRules::format)
        expandTableArea(this, split(ticketPaper {
            put(ticketBand("三位直选票根", shortId(ticket.id), Palette.red))
            expandTableArea(this, column().apply {
                pad(12, 11)
                put(label("我的号码", 11f, Palette.muted))
                gap(5)
                expandTableArea(this, row().apply {
                    chosen.forEachIndexed { index, value ->
                        if (index > 0) gap(5)
                        val match = actual?.get(index) == value
                        flex(text(value.toString(), 34f, if (match) Palette.card else Palette.ink, bold = true,
                            mono = true, gravity = Gravity.CENTER).apply {
                            setBackgroundColor(if (match) Palette.red else Palette.panel)
                        })
                    }
                }, 59)
            })
            put(TicketPerforation(context), MATCH, 12)
            expandTableArea(this, ticketLine("票价", "10 筹码"))
            expandTableArea(this, ticketLine("开奖时间 · 北京", LotteryRules.timestamp(ticket.drawAt)))
        }, ticketPaper {
            put(ticketBand("开奖回执", drawStatus(ticket)))
            expandTableArea(this, ticketLine("开奖号码", actual ?: "待开奖"))
            rule(Palette.line)
            val payout = if (result == ticket.number) LotteryRules.PAYOUT else 0L
            expandTableArea(this, ticketLine("返还", if (result == null) "待开奖" else "${amount(payout)} 筹码"))
            if (result != null) expandTableArea(this, ticketLine("净输赢", "${signedAmount(payout - LotteryRules.PRICE)} 筹码"))
        }))
    }

    private fun drawStatus(ticket: LotteryTicket) = when (ledger.results[ticket.drawAt]) {
        null -> "待开奖"
        ticket.number -> "已发奖"
        else -> "未中奖"
    }

    private fun showHelp() {
        val scratchKind = currentScratch?.kind ?: offer
        val message = when (tab) {
            Tab.DRAW -> "每注 10 筹码。每天北京时间 19:59 停售，20:00 开奖。三个数字和顺序全中返还 9,000 筹码，" +
                "中奖概率 1/1,000。关闭应用后，下次打开会补处理持票期次。"
            Tab.INSTANT -> (scratchKind?.rule ?: "先挑票种，查看奖级和概率，再确认购票。") +
                "\n\n手指可拖动刮开涂层，也可逐格点按或全部揭晓。未刮完的票保存在票夹。"
            Tab.WALLET -> "点开票根可查看开奖号码或已经揭晓的票面。未刮完的即开票也能接着玩。"
        }
        MaterialAlertDialogBuilder(this).setTitle("彩票规则").setMessage(message)
            .setPositiveButton("关闭", null).show()
    }

    private fun toast(message: String) = Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    private fun shortId(id: String) = id.take(8).uppercase()

    private enum class Tab { DRAW, INSTANT, WALLET }
    private enum class Filter(val caption: String) { ALL("全部"), DRAW("定期开奖"), SCRATCH("即开票") }
    private data class TicketRow(
        val time: Long, val title: String, val detail: String, val tone: Int, val type: String, val open: () -> Unit,
    )

    private companion object {
        const val PAGE_SIZE = 24
        val NEW_TICKETS = listOf(ScratchKind.TRIPLE, ScratchKind.ROOM, ScratchKind.TREASURE)
        val TABS = listOf(TableTab("定期开奖", Glyph.ROAD), TableTab("即开票", Glyph.CARDS), TableTab("我的彩票", Glyph.LIST))
    }
}
