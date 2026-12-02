package app.swiss.baccarat

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.widget.TextView
import android.widget.Toast
import app.swiss.baccarat.table.Palette as TablePalette
import androidx.appcompat.app.AlertDialog
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import java.util.UUID

internal class LotteryActivity : ResortActivity() {
    override val showsSettingsShortcut = false

    private lateinit var snapshot: LotterySnapshot
    private lateinit var windowState: LotteryWindow
    private var page = 0
    private var number = ""
    private var countLimit = 24
    private var remainingLabel: TextView? = null
    private var saleButton: MaterialButton? = null
    private var digits = emptyList<TextView>()
    private var eraseButton: MaterialButton? = null
    private var selectedScratch: String? = null
    private var scratchBoard: ScratchBoard? = null
    private var scratchProgress: TextView? = null
    private var scratchBuyButton: MaterialButton? = null
    private var confirmation: AlertDialog? = null
    private var watchedDrawPending: Long? = null
    private val handler = Handler(Looper.getMainLooper())
    private val second = object : Runnable {
        override fun run() {
            updateTime()
            handler.postDelayed(this, 1_000)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        page = savedInstanceState?.getInt("lottery_page")?.coerceIn(TABS.indices) ?: 0
        number = savedInstanceState?.getString("lottery_number").orEmpty()
        selectedScratch = savedInstanceState?.getString("scratch_ticket")
        countLimit = savedInstanceState?.getInt("lottery_count", 24)?.coerceAtLeast(24) ?: 24
        reconcile()
        super.onCreate(savedInstanceState)
    }

    override fun onResume() {
        super.onResume()
        reconcile()
        refresh()
        handler.removeCallbacks(second)
        handler.postDelayed(second, 1_000)
    }

    override fun onPause() {
        handler.removeCallbacks(second)
        super.onPause()
    }

    override fun onDestroy() {
        confirmation?.dismiss()
        super.onDestroy()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putInt("lottery_page", page)
        outState.putInt("lottery_count", countLimit)
        outState.putString("lottery_number", number)
        outState.putString("scratch_ticket", selectedScratch)
        super.onSaveInstanceState(outState)
    }

    private fun reconcile(now: Long = System.currentTimeMillis(), watchedDraw: Long? = null) {
        snapshot = ChipAccount.syncLottery(this, now, watchedDraw)
        windowState = LotteryRules.window(now, snapshot.account.lottery.sealedThrough)
    }

    private fun updateTime() {
        val now = System.currentTimeMillis()
        val previous = windowState
        val computed = LotteryRules.window(now, snapshot.account.lottery.sealedThrough)
        val due = snapshot.account.lottery.nextPendingDraw
        previous.period.drawAt.takeIf {
            previous.phase != LotteryPhase.CLOCK_CHANGED && it <= now && it !in snapshot.account.lottery.results
        }?.let { watchedDrawPending = it }
        if (computed.sealedThrough != snapshot.account.lottery.sealedThrough || !snapshot.saved ||
            (due != null && due <= now) || watchedDrawPending != null
        ) {
            val old = snapshot
            reconcile(now, watchedDrawPending)
            if (watchedDrawPending in snapshot.account.lottery.results) watchedDrawPending = null
            if (old != snapshot || previous != windowState) {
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
        remainingLabel?.text = timerText(now)
        saleButton?.isEnabled = canBuy()
        scratchBuyButton?.isEnabled = canBuyScratch()
    }

    override fun createScreen(): View = with(ui) {
        remainingLabel = null
        saleButton = null
        digits = emptyList()
        eraseButton = null
        scratchBuyButton = null
        scratchBoard = null
        scratchProgress = null
        val panel = when (page) {
            SCRATCH -> scratchPage()
            RECEIPTS -> ticketsPage()
            else -> sellingPage()
        }
        column().apply {
            put(header("彩票柜台", "LOTTERY", ::showHelp), MATCH, if (metrics.short) 53 else 64)
            rule(Palette.ink)
            val caption = if (page == SCRATCH) "九格刮票" else if (page == RECEIPTS) "票根与返还" else "三位直选 · 北京时间"
            put(tableMetadata(caption, "可用筹码", amount(snapshot.account.balance)), MATCH, 33)
            rule(Palette.ink)
            flex(tableSidebar(TABS, page, 42, { next -> page = next; refresh() }, bodyScroll(panel)))
            if (page == 0) {
                rule(TablePalette.line)
                put(row().apply {
                    setBackgroundColor(TablePalette.card)
                    pad(metrics.gutter, 3)
                    if (metrics.wide) {
                        flex(text("三位顺序全中 · 返还 9,000", 12f, TablePalette.ink, bold = true), MATCH)
                        gap(9)
                    }
                    flex(button("购票 · 10 筹码", null, prominent = true, action = ::confirmPurchase).apply {
                        isEnabled = canBuy()
                        saleButton = this
                    }, MATCH, if (metrics.wide) 1.17f else 1f)
                }, MATCH, 48)
            }
        }
    }

    private fun UiKit.sellingPage() = column().apply {
        setBackgroundColor(Palette.paper)
        pad(metrics.gutter, if (metrics.compact) 6 else 12)
        if (metrics.wide) {
            put(row().apply {
                gravity = Gravity.TOP
                flex(drawSchedule(), WRAP, .83f)
                gap(16)
                flex(ticketForm(), WRAP, 1.17f)
            })
        } else {
            put(drawSchedule())
            gap(12)
            put(ticketForm())
        }
    }

    private fun UiKit.drawSchedule() = column().apply {
        val period = windowState.period
        val ledger = snapshot.account.lottery
        val bought = ledger.tickets.count { it.drawAt == period.drawAt }
        val last = ledger.results.maxByOrNull { it.key }
        put(column().apply {
            setBackgroundColor(TablePalette.red)
            pad(13, if (metrics.compact) 9 else 15)
            put(label("本期开奖　${LotteryRules.date(period.drawAt)}", 11f, TablePalette.card))
            put(text("20:00", if (metrics.compact) 34f else 49f, TablePalette.card, bold = true, mono = true))
            put(text(timerText(System.currentTimeMillis()), 13f, TablePalette.card, bold = true, lines = 2).apply {
                remainingLabel = this
            })
        })
        put(infoRow("停售 · 北京时间", "19:59"))
        if (!snapshot.saved) put(tableNote("开奖记录暂未保存，稍后会自动重试。"))
        if (last != null) {
            gap(7)
            put(sidebarHeading("最近一次开奖", LotteryRules.date(last.key)))
            put(row().apply {
                for (value in LotteryRules.format(last.value)) {
                    put(text(value.toString(), 19f, TablePalette.card, bold = true, mono = true,
                        gravity = Gravity.CENTER).apply { setBackgroundColor(TablePalette.ink) }, 34, 33)
                    gap(4)
                }
            })
        }
        if (bought > 0) put(textButton("查看本期票根 · $bought 张") { page = RECEIPTS; refresh() }, MATCH, 38)
        if (metrics.wide) {
            gap(7)
            put(textButton("九格即开票  ›") { page = SCRATCH; refresh() }, MATCH, 42)
        }
    }

    private fun UiKit.ticketForm() = column().apply {
        setBackgroundColor(TablePalette.card)
        put(tableTitle("三位直选", "全中返还 9,000"))
        put(column().apply {
            pad(12, if (metrics.compact) 4 else 8)
            digits = List(3) {
                text("", if (metrics.compact) 27f else 34f, bold = true, mono = true, gravity = Gravity.CENTER)
            }
            put(row().apply {
                digits.forEachIndexed { index, digit ->
                    if (index > 0) gap(5)
                    flex(digit)
                }
            }, MATCH, if (metrics.compact) 35 else 55)
            gap(if (metrics.compact) 4 else 6)
            put(numberGrid((0..9).map { digit ->
                button(digit.toString(), null, small = true, action = {
                    changeNumber(if (number.length == 3) digit.toString() else number + digit)
                }).apply { contentDescription = "数字 $digit" }
            }, 5, if (metrics.compact) 33 else 43))
            put(row().apply {
                flex(textButton("退格") { changeNumber(number.dropLast(1)) }.also { eraseButton = it })
                gap(5)
                flex(textButton("机选") { changeNumber(LotteryRules.format(NumberDraw.nextInt(1_000))) })
            }, MATCH, if (metrics.compact) 34 else 39)
            changeNumber(number)
        })
        if (snapshot.account.balance < LotteryRules.PRICE) put(tableNote("可用筹码不足 10。"))
    }

    private fun changeNumber(value: String) {
        number = value
        digits.forEachIndexed { index, digit ->
            val char = value.getOrNull(index)
            val entered = char != null
            digit.text = char?.toString() ?: "·"
            digit.setTextColor(if (entered) TablePalette.card else TablePalette.muted)
            digit.setBackgroundColor(if (entered) TablePalette.ink else TablePalette.panel)
            digit.contentDescription = "第 ${index + 1} 位 ${char ?: "未选"}"
        }
        saleButton?.isEnabled = canBuy()
        eraseButton?.isEnabled = value.isNotEmpty()
    }

    private fun UiKit.ticketsPage() = column().apply {
        pad(metrics.gutter, 9)
        val instant = snapshot.account.scratch
        put(tableTitle("即开票票根", "${instant.size} 张"))
        if (instant.isEmpty()) put(tableNote("刮票进度和结算结果会保存在这里。"))
        for (ticket in instant.take(countLimit)) {
            val detail = when {
                !ticket.complete -> "已刮 ${ticket.revealedCount}/9 · 继续刮票"
                ticket.payout > 0 -> "命中 ${ticket.matches} 格 · 返还 ${amount(ticket.payout)}"
                else -> "命中 ${ticket.matches} 格 · 未中奖"
            }
            put(row().apply {
                gravity = Gravity.CENTER_VERTICAL
                pad(9, 7)
                put(text(ticket.target.face, 22f, TablePalette.red, gravity = Gravity.CENTER), 38, 37)
                flex(column().apply {
                    put(text("九格刮票 · ${LotteryRules.date(ticket.purchasedAt)}", 14f, bold = true))
                    put(text(detail, 12f, Palette.muted, lines = 2))
                }, WRAP)
                put(icon(Glyph.NEXT, size = 17), 25, 32)
                press({
                    selectedScratch = ticket.id
                    page = SCRATCH
                    refresh()
                }, "九格刮票，$detail", fill = Palette.card)
            })
            rule(Palette.line)
        }
        gap(12)
        val ledger = snapshot.account.lottery
        put(tableTitle("定期开奖票根", "${ledger.tickets.size} 张"))
        if (ledger.tickets.isEmpty()) put(tableNote("购票后会在这里保存票根和开奖号码。"))
        for (ticket in ledger.tickets.take(countLimit)) {
            put(row().apply {
                setBackgroundColor(Palette.card)
                pad(8, 7)
                val chosen = LotteryRules.format(ticket.number)
                put(text(chosen, 22f, Palette.red, bold = true, mono = true), 54, WRAP)
                gap(8)
                flex(column().apply {
                    put(text(LotteryRules.date(ticket.drawAt), 14f, bold = true))
                    put(text(ticketStatus(ticket), 12f, Palette.muted, lines = 2))
                }, WRAP)
                put(icon(Glyph.NEXT, size = 18), 26, 32)
                press({ showReceipt(ticket, false) }, "票根 $chosen，${LotteryRules.date(ticket.drawAt)}，${ticketStatus(ticket)}",
                    fill = Palette.card)
            })
            rule(Palette.line)
        }
        if (countLimit < maxOf(ledger.tickets.size, instant.size)) put(textButton("显示更多") {
            countLimit += 24
            refresh()
        }, MATCH, 45)
    }

    private fun UiKit.scratchPage() = column().apply {
        pad(metrics.gutter, 9)
        val tickets = snapshot.account.scratch
        val pending = tickets.firstOrNull { !it.complete }
        val ticket = tickets.firstOrNull { it.id == selectedScratch } ?: pending
        if (metrics.wide) put(row().apply {
            gravity = Gravity.TOP
            flex(scratchTicket(ticket, pending), WRAP, 1.3f)
            gap(12)
            flex(scratchPayouts(), WRAP)
        }) else {
            put(scratchTicket(ticket, pending))
            gap(10)
            put(scratchPayouts())
        }
    }

    private fun UiKit.scratchTicket(ticket: ScratchTicket?, pending: ScratchTicket?) = column().apply {
        setBackgroundColor(Palette.card)
        put(tableTitle("九格刮票", ticket?.id?.take(8)?.uppercase() ?: "每张 10 筹码"))
        put(column().apply {
            pad(9, 8)
            val target = ticket?.target
            put(row().apply {
                gravity = Gravity.CENTER_VERTICAL
                if (target != null) {
                    put(text(target.face, 27f, TablePalette.red, gravity = Gravity.CENTER), 38, MATCH)
                    gap(7)
                }
                flex(text(if (target != null) "目标符号 · ${target.title}" else "命中至少三个目标符号即可得奖",
                    15f, bold = true, lines = 2), WRAP)
            }, MATCH, 40)
            gap(4)
            put(ScratchBoard(context, ticket) { cells ->
                if (ticket != null) revealScratch(ticket.id, cells)
            }.also { scratchBoard = it })
            put(text(ticket?.let(::scratchStatus) ?: "购票后显示这张票的目标符号", 13f, bold = true, lines = 2).apply {
                pad(1, 8)
                accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
                scratchProgress = this
            })
            if (ticket?.complete == true) put(resultRow("本票净额", ticket.payout - ScratchRules.PRICE))
            val continuePending = pending != null && pending.id != ticket?.id
            val scratchAction = when {
                ticket != null && !ticket.complete -> button("全部刮开", null, prominent = true,
                    action = { revealScratch(ticket.id, ScratchRules.ALL) })
                continuePending -> button("继续未刮完的票", null, prominent = true,
                    action = { selectedScratch = pending?.id; refresh() })
                else -> button("购票 · 10 筹码", null, prominent = true, action = ::buyScratch).apply {
                    isEnabled = canBuyScratch()
                    scratchBuyButton = this
                }
            }
            put(scratchAction, MATCH, 47)
            if (ticket != null && !ticket.complete) put(tableNote("在票面滑动或点按格子。"))
            else if (!continuePending && snapshot.account.balance < ScratchRules.PRICE) put(tableNote("可用筹码不足 10。"))
        })
    }

    private fun UiKit.scratchPayouts() = column().apply {
        setBackgroundColor(Palette.card)
        put(tableTitle("即开票奖级", "返还含票价"))
        put(tableNote("每格独立出现五种符号之一。九格都刮开后，按目标符号的个数自动结算。"))
        for (matches in 3..7) {
            rule(Palette.line)
            put(infoRow(if (matches == 7) "7–9 格命中" else "$matches 格命中",
                "${count(ScratchRules.prizes[matches])} 筹码"))
        }
    }

    private fun canBuyScratch() = snapshot.account.balance >= ScratchRules.PRICE &&
        LoungeStore.remainingMillis(this) == 0L

    private fun buyScratch() {
        if (!canBuyScratch()) return
        val change = ChipAccount.buyScratch(this, UUID.randomUUID().toString())
        if (change.ticket != null) selectedScratch = change.ticket.id else showScratchError(change.status)
        reconcile()
        refresh()
    }

    private fun revealScratch(id: String, cells: Int) {
        val change = ChipAccount.revealScratch(this, id, cells)
        val ticket = change.ticket
        if (ticket == null) {
            val mask = snapshot.account.scratch.firstOrNull { it.id == id }?.revealed ?: 0
            scratchBoard?.update(mask)
            showScratchError(change.status)
            return
        }
        reconcile()
        if (ticket.complete) {
            refresh()
            root.announceForAccessibility(scratchStatus(ticket))
        } else {
            scratchBoard?.update(ticket.revealed)
            scratchProgress?.text = scratchStatus(ticket)
        }
    }

    private fun scratchStatus(ticket: ScratchTicket) = when {
        !ticket.complete -> "已刮 ${ticket.revealedCount}/9 · 命中 ${ticket.matches} 格"
        ticket.payout > 0 -> "命中 ${ticket.matches} 格 · 已返还 ${amount(ticket.payout)} 筹码"
        else -> "命中 ${ticket.matches} 格 · 未中奖"
    }

    private fun showScratchError(status: ScratchStatus) {
        val message = when (status) {
            ScratchStatus.INSUFFICIENT -> "可用筹码不足。"
            ScratchStatus.TABLE_ACTIVE -> "请先离开牌桌。"
            ScratchStatus.RESTING -> "游戏正在休息。"
            else -> "即开票未保存，请重试。"
        }
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }

    private fun canBuy() = windowState.phase == LotteryPhase.SELLING &&
        snapshot.account.balance >= LotteryRules.PRICE && snapshot.saved &&
        number.length == 3 && number.all { it in '0'..'9' } && LoungeStore.remainingMillis(this) == 0L

    private fun timerText(now: Long): String {
        val remaining = LoungeStore.remainingMillis(this)
        if (remaining > 0) return "游戏休息中 · ${countdown(remaining)}"
        val period = windowState.period
        return when (windowState.phase) {
            LotteryPhase.SELLING -> "距停售  ${countdown(period.cutoffAt - now)}"
            LotteryPhase.CLOSED -> "本期已停售 · 距开奖  ${countdown(period.drawAt - now)}"
            LotteryPhase.CLOCK_CHANGED -> "设备时间早于已封盘期次"
        }
    }

    private fun ticketStatus(ticket: LotteryTicket): String = when (snapshot.account.lottery.results[ticket.drawAt]) {
        null -> "待开奖"
        ticket.number -> "已发奖 · 9,000 筹码"
        else -> "未中奖"
    }

    private fun confirmPurchase() {
        if (confirmation?.isShowing == true || !canBuy()) return
        val chosen = number.toIntOrNull() ?: return
        val drawAt = windowState.period.drawAt
        val request = UUID.randomUUID().toString()
        confirmation = MaterialAlertDialogBuilder(this).setTitle("确认购票")
            .setMessage("${LotteryRules.format(chosen)}\n${LotteryRules.date(drawAt)} 北京时间 20:00 开奖\n扣除 10 筹码")
            .setNegativeButton("取消", null)
            .setPositiveButton("确认购买") { _, _ ->
                val result = ChipAccount.buyLottery(this, request, chosen, drawAt)
                reconcile()
                val ticket = result.ticket
                if (ticket != null) {
                    page = RECEIPTS
                    number = ""
                    refresh()
                    showReceipt(ticket, true)
                } else {
                    val message = when (result.status) {
                        LotterySaleStatus.INSUFFICIENT -> "可用筹码不足。"
                        LotterySaleStatus.CLOSED, LotterySaleStatus.PERIOD_CHANGED -> "售票期次已变化，请重新确认。"
                        LotterySaleStatus.TABLE_ACTIVE -> "请先离开牌桌，再购票。"
                        LotterySaleStatus.RESTING -> "游戏正在休息。"
                        else -> "购票未保存，请重试。"
                    }
                    Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
                    refresh()
                }
            }.show().apply { setOnDismissListener { if (confirmation === this) confirmation = null } }
    }

    private fun showReceipt(ticket: LotteryTicket, purchased: Boolean) = with(ui) {
        val result = snapshot.account.lottery.results[ticket.drawAt]
        MaterialAlertDialogBuilder(this@LotteryActivity)
            .setTitle(if (purchased) "购票成功" else "彩票票根")
            .setView(bodyScroll(column().apply {
                pad(13, 6)
                put(infoRow("票号", ticket.id.take(8).uppercase()))
                put(infoRow("选中号码", LotteryRules.format(ticket.number)))
                put(infoRow("开奖时间", "${LotteryRules.date(ticket.drawAt)} 20:00 北京时间"))
                put(infoRow("票价", "10 筹码"))
                put(infoRow("开奖号码", result?.let(LotteryRules::format) ?: "待开奖"))
                put(infoRow("票根状态", ticketStatus(ticket)))
            })).setPositiveButton("关闭", null).show()
    }

    private fun showHelp() {
        val message = if (page == SCRATCH) {
            "每张 10 筹码。购票时即确定九格的符号。滑动或点按可刮开格子，也可以一次揭晓。九格全部揭开后，命中至少三个目标符号即自动返还。"
        } else if (page == RECEIPTS) {
            "这里保留定期开奖和即开票的票根。点即开票可查看完整票面，或继续刮开剩余格子。"
        } else {
            "每注 10 筹码。每天北京时间 19:59 停售，20:00 开奖。三个数字及顺序全中返还 9,000 筹码。关闭应用后，下次打开会补开奖和发奖。"
        }
        MaterialAlertDialogBuilder(this).setTitle("彩票规则")
            .setMessage(message)
            .setPositiveButton("关闭", null).show()
    }

    private companion object {
        const val SCRATCH = 1
        const val RECEIPTS = 2
        val TABS = listOf(TableTab("定期开奖", Glyph.CARDS), TableTab("即开票", Glyph.CARDS),
            TableTab("我的彩票", Glyph.LIST))
    }
}
