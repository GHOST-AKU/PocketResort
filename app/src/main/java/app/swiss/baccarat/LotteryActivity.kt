package app.swiss.baccarat

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.InputFilter
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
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
    private var entry: EditText? = null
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
    }

    override fun createScreen(): View = with(ui) {
        remainingLabel = null
        saleButton = null
        entry = null
        val panel = if (page == 0) sellingPage() else ticketsPage()
        column().apply {
            put(header("彩票柜台", "LOTTERY", ::showHelp), MATCH, if (metrics.short) 53 else 64)
            rule(Palette.ink)
            put(tableMetadata("三位直选 · 北京时间", "可用筹码", amount(snapshot.account.balance)), MATCH, 33)
            rule(Palette.ink)
            flex(tableSidebar(TABS, page, 42, { next -> page = next; refresh() }, bodyScroll(panel)))
        }
    }

    private fun UiKit.sellingPage() = column().apply {
        setBackgroundColor(Palette.paper)
        pad(metrics.gutter, 9)
        if (metrics.wide) {
            put(row().apply {
                gravity = Gravity.TOP
                flex(drawSchedule(), WRAP)
                gap(12)
                flex(ticketForm(), WRAP)
            })
        } else {
            put(drawSchedule())
            gap(9)
            put(ticketForm())
        }
        val last = snapshot.account.lottery.results.maxByOrNull { it.key }
        if (last != null) {
            gap(12)
            put(tableTitle("最近一次开奖", LotteryRules.date(last.key)))
            put(infoRow("开奖号码", LotteryRules.format(last.value)))
        }
    }

    private fun UiKit.drawSchedule() = column().apply {
        setBackgroundColor(Palette.card)
        val period = windowState.period
        put(tableTitle("本期开奖", LotteryRules.date(period.drawAt)))
        put(infoRow("停售", "19:59"))
        rule(Palette.line)
        put(infoRow("开奖", "20:00"))
        rule(Palette.line)
        put(text(timerText(System.currentTimeMillis()), 16f, Palette.red, bold = true, lines = 3).apply {
            pad(9, 9)
            remainingLabel = this
        })
        if (!snapshot.saved) put(tableNote("开奖记录暂未保存，稍后会自动重试。"))
    }

    private fun UiKit.ticketForm() = column().apply {
        setBackgroundColor(Palette.card)
        put(tableTitle("三位直选", "每注 10 筹码"))
        put(row().apply {
            pad(8, 4)
            flex(EditText(context).apply {
                contentDescription = "三位彩票号码"
                hint = "000–999"
                setSingleLine()
                inputType = InputType.TYPE_CLASS_NUMBER
                filters = arrayOf(InputFilter.LengthFilter(3))
                setText(number)
                addTextChangedListener(object : TextWatcher {
                    override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                    override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                        number = s?.toString().orEmpty()
                        saleButton?.isEnabled = canBuy()
                    }
                    override fun afterTextChanged(s: Editable?) = Unit
                })
                entry = this
            })
            gap(6)
            put(button("机选", null, small = true, action = {
                val picked = LotteryRules.format(NumberDraw.nextInt(1_000))
                entry?.setText(picked)
                entry?.setSelection(picked.length)
            }), 72, MATCH)
        }, MATCH, 52)
        put(tableNote("三个数字和顺序全中，返还 9,000 筹码。重复数字和前导零都可以。"))
        put(column().apply {
            pad(8, 4)
            put(button("购票", null, prominent = true, action = ::confirmPurchase).apply {
                isEnabled = canBuy()
                saleButton = this
            }, MATCH, 48)
        })
        if (snapshot.account.balance < LotteryRules.PRICE) put(tableNote("可用筹码不足 10。"))
    }

    private fun UiKit.ticketsPage() = column().apply {
        pad(metrics.gutter, 9)
        val ledger = snapshot.account.lottery
        put(tableTitle("我的彩票", "${ledger.tickets.size} 张"))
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
        if (countLimit < ledger.tickets.size) put(textButton("显示更多") {
            countLimit += 24
            refresh()
        }, MATCH, 45)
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
                    page = 1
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
        MaterialAlertDialogBuilder(this).setTitle("彩票规则")
            .setMessage("每注 10 筹码。每天北京时间 19:59 停售，20:00 开奖。三个数字及顺序全中返还 9,000 筹码。关闭应用后，下次打开会补开奖和发奖。")
            .setPositiveButton("关闭", null).show()
    }

    private companion object {
        val TABS = listOf(TableTab("本期售票", Glyph.CARDS), TableTab("我的彩票", Glyph.LIST))
    }
}
