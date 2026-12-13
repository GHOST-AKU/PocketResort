package app.swiss.baccarat

import android.os.Handler
import android.os.Looper
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.TextView
import java.util.Locale
import app.swiss.baccarat.table.Palette

internal class KenoActivity : PocketTableActivity<KenoState>() {
    override val catBusy get() = revealCount != null
    override val titleText = "基诺"
    override val englishTitle = "KENO"
    override val detailTitle = "返还与票根"
    override val rulesText = "从 1–80 选 2–5 个不同的号码，也可以机选。每局随机抽出 20 个不同号码。" +
        "命中后按选了几个、中了几个查询返还表，倍率含本金。"
    override fun initial(balance: Long) = KenoState(balance)

    private val handler = Handler(Looper.getMainLooper())
    private var revealCount: Int? = null
    private var drawCells = emptyList<TextView>()
    private val boardCells = mutableMapOf<Int, TextView>()
    private var drawStatus: TextView? = null
    private var numberPage = 0
    private var quickCount = 5
    private val fullBoard get() = metrics.wide || metrics.width >= 560
    private val reveal = object : Runnable {
        override fun run() {
            val count = revealCount?.plus(1) ?: return
            val result = game.result ?: return
            if (count >= result.draw.size) {
                finishReveal()
                return
            }
            revealCount = count
            val number = result.draw[count - 1]
            drawCells.getOrNull(count - 1)?.showBall(number, result)
            boardCells[number]?.showBall(number, result)
            drawStatus?.text = drawCaption(result, count)
            handler.postDelayed(this, BALL_DELAY)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        numberPage = savedInstanceState?.getInt("keno_page")?.coerceIn(0, 1) ?: 0
        quickCount = savedInstanceState?.getInt("keno_quick", 5)?.coerceIn(KenoRules.selections) ?: 5
        super.onCreate(savedInstanceState)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putInt("keno_page", numberPage)
        outState.putInt("keno_quick", quickCount)
        super.onSaveInstanceState(outState)
    }

    override fun onDestroy() {
        handler.removeCallbacks(reveal)
        super.onDestroy()
    }

    override fun UiKit.playArea() = column().apply {
        drawCells = emptyList()
        boardCells.clear()
        drawStatus = null
        setBackgroundColor(Palette.panel)
        val visible = game.result?.draw?.take(revealCount ?: KenoRules.DRAW_SIZE).orEmpty().toSet()
        val shown = game.result.takeIf { revealCount == null }
        put(row().apply {
            setBackgroundColor(Palette.card)
            pad(8, 3)
            flex(text(if (game.picks.isEmpty()) "选 2–5 个号码" else "已选 ${game.picks.size}/5",
                13f, bold = true), WRAP)
            repeat(KenoRules.MAX_SELECT) { i ->
                if (i > 0) gap(3)
                val pick = game.picks.sorted().getOrNull(i)
                put(text(pick?.let(::index) ?: "·", 12f, if (pick == null) Palette.muted else Palette.card,
                    bold = true, mono = true, gravity = Gravity.CENTER).apply {
                    setBackgroundColor(if (pick == null) Palette.panel else Palette.ink)
                }, 24, 25)
            }
        }, MATCH, 37)
        if (!fullBoard) put(row().apply {
            pad(6, 3)
            listOf("01–40", "41–80").forEachIndexed { i, title ->
                if (i > 0) gap(5)
                flex(choice(title, "号码区 $title", numberPage == i) { numberPage = i; refresh() })
            }
        }, MATCH, 40)
        if (!metrics.wide && game.result != null) {
            put(drawPanel(checkNotNull(game.result), small = true))
        }
        if (!metrics.wide && shown != null) put(resultRow("命中 ${shown.hits.size} · 净输赢", shown.net))
        expandTableArea(this, column().apply {
            pad(7, 5)
            val display = if (fullBoard) KenoRules.pool else (1 + numberPage * 40)..(40 + numberPage * 40)
            val usedHeight = 37 + 10 + 14 + (if (!fullBoard) 40 else 0) +
                if (!metrics.wide && game.result != null) (if (shown == null) 70 else 104) else 0
            val cellHeight = ((tableBodyHeight(hasWagers = true) - usedHeight) / 8).coerceIn(24, 56)
            expandTableArea(this, numberGrid(display.map { number -> numberCell(number, number in visible) },
                if (fullBoard) 10 else 5, cellHeight, spacing = 2, fill = true))
        })
    }

    private fun drawCaption(result: KenoResult, count: Int): String {
        val hits = result.draw.take(count).count { it in result.picks }
        return "已开 $count / 20　·　命中 $hits / ${result.picks.size}"
    }

    private fun UiKit.drawPanel(result: KenoResult, small: Boolean = false) = column().apply {
        setBackgroundColor(Palette.card)
        val shown = revealCount ?: KenoRules.DRAW_SIZE
        put(text(drawCaption(result, shown), 12f, Palette.ink, bold = true).apply {
            pad(8, 5)
            drawStatus = this
        })
        drawCells = List(KenoRules.DRAW_SIZE) { index ->
            text("·", 12f, bold = true, mono = true, gravity = Gravity.CENTER).apply {
                setBackgroundColor(Palette.panel)
                if (index < shown) showBall(result.draw[index], result)
            }
        }
        put(column().apply {
            pad(6, 3)
            put(numberGrid(drawCells, if (small) 10 else if (metrics.width < 780) 5 else 10, if (small) 19 else 26))
        })
    }

    private fun TextView.showBall(number: Int, result: KenoResult) {
        val hit = number in result.picks
        text = index(number)
        setBackgroundColor(if (hit) Palette.red else Palette.green)
        setTextColor(Palette.card)
        contentDescription = if (hit) "$number，命中" else "$number，开出"
    }

    private fun UiKit.numberCell(number: Int, drawn: Boolean): View {
        val picked = number in game.picks
        val hit = picked && drawn
        val state = when {
            hit -> "命中"
            picked -> "已选"
            drawn -> "开出"
            else -> ""
        }
        val color = when {
            hit -> Palette.red
            picked -> Palette.ink
            drawn -> Palette.green
            else -> Palette.card
        }
        val face = if (hit) "$number✓" else if (drawn) "$number·" else number.toString()
        return text(face, if (metrics.narrow) 12f else 14f,
            if (state.isNotEmpty()) Palette.card else Palette.ink, bold = true, gravity = Gravity.CENTER).apply {
            val selectable = game.result == null && revealCount == null
            press(if (selectable) ({ apply(game.toggle(number)) }) else null,
                "号码 $number" + if (state.isEmpty()) "" else "，$state",
                fill = color, border = Palette.line, stroke = 1, radius = 3)
            isSelected = picked
            boardCells[number] = this
        }
    }

    override fun UiKit.sideArea() = column().apply {
        if (metrics.wide) game.result?.let {
            put(sidebarHeading("开出号码"))
            put(drawPanel(it))
        }
        if (game.result == null) {
            put(sidebarHeading("机选个数"))
            put(quickOptions(), MATCH, 34)
        }
        val picked = game.picks.size.takeIf { it in KenoRules.selections }
        put(tableTitle("返还表", if (picked == null) "倍率含本金" else "选 $picked 个"))
        if (picked != null) {
            val payouts = KenoRules.payouts.getValue(picked)
            expandTableArea(this, infoRow("命中格数与概率", "返还筹码"))
            for (hits in 2..picked) {
                rule(Palette.line)
                val chance = String.format(Locale.US, "%.3f%%", KenoRules.chance(picked, hits) * 100)
                expandTableArea(this, infoRow("$hits 中 · $chance", amount(game.wager * payouts[hits])))
            }
            put(tableNote("未达到两中时没有返还。"))
        } else {
            for ((picks, payouts) in KenoRules.payouts) {
                val columns = payouts.drop(2).joinToString(" · ") { "${it}×" }
                expandTableArea(this, infoRow("选 $picks 个", columns))
                rule(Palette.line)
            }
        }
        val result = game.result.takeIf { revealCount == null }
        if (result != null) {
            put(tableTitle("开奖结果", "命中 ${result.hits.size}"))
            put(tableMetrics("票价" to amount(result.wager), "返还" to amount(result.returned),
                "本票净额" to signedAmount(result.net)))
        } else put(tableNote("■ 已选    ● 开出    ✓ 命中"))
        val history = game.history.drop(if (revealCount != null) 1 else 0)
        if (history.isNotEmpty()) {
            put(tableTitle("本桌近期票根"))
            for (ticket in history) {
                expandTableArea(this, infoRow("${ticket.picks.sorted().joinToString(" · ")}  /  ${ticket.hits.size} 中", signedAmount(ticket.net)))
                rule(Palette.line)
            }
        }
    }

    override fun UiKit.actions(): View {
        val ready = revealCount == null
        val choosing = ready && game.result == null
        return tableFooter(
            wagerButtons(game.wager, game.balance, choosing) { apply(game.setWager(it)) },
            GameAction("机选 $quickCount", if (choosing) ({ apply(game.quickPick(quickCount)) }) else null),
            GameAction("清空", if (choosing && game.picks.isNotEmpty()) ({ apply(game.clear()) }) else null),
            when {
                !ready -> GameAction("直接看结果", ::finishReveal, main = true)
                game.result != null -> GameAction("下一局", { apply(game.nextTicket(), showTop = true) }, main = true)
                else -> GameAction("抽号 · ${amount(game.wager)}", if (game.canDraw) ::draw else null, main = true)
            },
        )
    }

    private fun UiKit.quickOptions() = row().apply {
        pad(6)
        for (count in KenoRules.selections) {
            if (count > 2) gap(3)
            flex(choice("$count", "机选 $count 个号码", quickCount == count) {
                quickCount = count
                apply(game.quickPick(count), showTop = true)
            })
        }
    }

    private fun finishReveal() {
        handler.removeCallbacks(reveal)
        revealCount = null
        refresh()
    }

    private fun draw() {
        if (revealCount != null) return
        val next = game.draw() ?: return
        if (preferences.motion) revealCount = 0
        if (apply(next, showTop = true)) {
            if (revealCount != null) handler.postDelayed(reveal, BALL_DELAY)
        } else revealCount = null
    }

    private companion object {
        const val BALL_DELAY = 93L
    }
}
