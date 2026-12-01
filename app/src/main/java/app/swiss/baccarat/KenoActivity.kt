package app.swiss.baccarat

import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.widget.TextView
import java.util.Locale
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import app.swiss.baccarat.table.Palette

internal class KenoActivity : PocketTableActivity<KenoState>() {
    override val titleText = "基诺"
    override val englishTitle = "KENO"
    override val detailTitle = "返还与票根"
    override val rulesText = "从 1–80 选 2–5 个不同的号码，也可以机选。每局随机抽出 20 个不同号码。" +
        "命中后按选了几个、中了几个查询返还表，倍率含本金。"
    override fun initial(balance: Long) = KenoState(balance)

    private val handler = Handler(Looper.getMainLooper())
    private var revealCount: Int? = null
    private var drawCells = emptyList<TextView>()
    private val reveal = object : Runnable {
        override fun run() {
            val count = revealCount?.plus(1) ?: return
            val result = game.result ?: return
            if (count >= result.draw.size) {
                revealCount = null
                refresh()
                return
            }
            revealCount = count
            drawCells.getOrNull(count - 1)?.showBall(result.draw[count - 1], result)
            handler.postDelayed(this, BALL_DELAY)
        }
    }

    override fun onDestroy() {
        handler.removeCallbacks(reveal)
        super.onDestroy()
    }

    override fun UiKit.playArea() = column().apply {
        setBackgroundColor(Palette.panel)
        put(tableTitle("选号票", "${game.picks.size}/5"))
        val showing = game.result.takeIf { revealCount == null }
        put(infoRow("已选号码", game.picks.sorted().joinToString(" · ").ifEmpty { "选 2–5 个号码" }))
        rule(Palette.line)
        game.result?.let { result ->
            val shown = revealCount ?: KenoRules.DRAW_SIZE
            drawCells = List(KenoRules.DRAW_SIZE) { index ->
                text("·", 12f, bold = true, mono = true, gravity = Gravity.CENTER).apply {
                    setBackgroundColor(Palette.paper)
                    if (index < shown) showBall(result.draw[index], result)
                }
            }
            put(column().apply {
                pad(8, 6)
                put(numberGrid(drawCells, 10, 29))
            })
            rule(Palette.line)
        }
        if (showing != null) put(resultRow("命中 ${showing.hits.size} · 净输赢", showing.net))
        put(column().apply {
            pad(8, 5)
            val boardWidth = if (metrics.wide) metrics.width * 0.64f else metrics.width.toFloat()
            val columns = if (boardWidth >= 475) 10 else 5
            val cellHeight = if (metrics.roomyTable && columns == 10) ((metrics.height - 315) / 8).coerceIn(42, 60) else 42
            KenoRules.pool.chunked(20).forEach { group ->
                put(label("${group.first()}–${group.last()}", 11f).apply { pad(1, 5) })
                put(numberGrid(group.map { number ->
                    numberCell(number, showing)
                }, columns, cellHeight))
                gap(4)
            }
        })
    }

    private fun TextView.showBall(number: Int, result: KenoResult) {
        val hit = number in result.picks
        text = index(number)
        setBackgroundColor(if (hit) Palette.red else Palette.green)
        setTextColor(Palette.card)
        contentDescription = if (hit) "$number，命中" else "$number，开出"
    }

    private fun UiKit.numberCell(number: Int, result: KenoResult?): View {
        val picked = number in game.picks
        val drawn = result?.draw?.contains(number) == true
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
        return text(face, if (metrics.narrow) 11f else 13f,
            if (state.isNotEmpty()) Palette.card else Palette.ink, bold = true, gravity = Gravity.CENTER).apply {
            press(if (revealCount == null) ({ apply(game.toggle(number)) }) else null,
                "号码 $number" + if (state.isEmpty()) "" else "，$state", fill = color, border = Palette.line, stroke = 1)
            isSelected = picked
        }
    }

    override fun UiKit.sideArea() = column().apply {
        val picked = game.picks.size.takeIf { it in KenoRules.selections }
        put(tableTitle("返还表", if (picked == null) "倍率含本金" else "选 $picked 个"))
        if (picked != null) {
            val payouts = KenoRules.payouts.getValue(picked)
            put(infoRow("命中格数与概率", "返还筹码"))
            for (hits in 2..picked) {
                rule(Palette.line)
                val chance = String.format(Locale.US, "%.3f%%", KenoRules.chance(picked, hits) * 100)
                put(infoRow("$hits 中 · $chance", amount(game.wager * payouts[hits])))
            }
            put(tableNote("未达到两中时没有返还。"))
        } else {
            for ((picks, payouts) in KenoRules.payouts) {
                val columns = payouts.drop(2).joinToString(" · ") { "${it}×" }
                put(infoRow("选 $picks 个", columns))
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
                put(infoRow("${ticket.picks.sorted().joinToString(" · ")}  /  ${ticket.hits.size} 中", signedAmount(ticket.net)))
                rule(Palette.line)
            }
        }
    }

    override fun UiKit.actions(): View {
        val ready = revealCount == null
        return tableFooter(
            wagerButtons(game.wager, game.balance, ready) { apply(game.setWager(it)) },
            GameAction("机选", if (ready) (::quickPick) else null),
            GameAction("清空", if (ready && game.picks.isNotEmpty()) ({ apply(game.clear()) }) else null),
            when {
                !ready -> GameAction("抽号中", null, main = true)
                game.result != null -> GameAction("下一局", { apply(game.nextTicket(), showTop = true) }, main = true)
                else -> GameAction("抽号 · ${amount(game.wager)}", if (game.canDraw) ::draw else null, main = true)
            },
        )
    }

    private fun quickPick() {
        MaterialAlertDialogBuilder(this).setTitle("机选几个号码")
            .setItems(KenoRules.selections.map { "$it 个号码" }.toTypedArray()) { _, item ->
                apply(game.quickPick(KenoRules.selections.first + item), showTop = true)
            }.show()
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
        const val BALL_DELAY = 68L
    }
}
