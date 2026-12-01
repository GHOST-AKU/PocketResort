package app.swiss.baccarat

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import app.swiss.baccarat.table.Palette

internal class BingoActivity : PocketTableActivity<BingoState>() {
    override val titleText = "75 球宾果"
    override val englishTitle = "75 BALL BINGO"
    override val detailTitle = "叫号与进度"
    override val rulesText = "你和两位电脑对手各持一张 5×5 的卡，中格免费。每次叫出的球为所有人自动标记。" +
        "开卡前可选经典连线、四角或全卡。最先完成指定图案者拿走三倍票价的奖池。同一球有多位赢家时平分。"
    override fun initial(balance: Long) = BingoState(balance)

    private val handler = Handler(Looper.getMainLooper())
    private var automatic = false
    private var fast = false
    private var foreground = false
    private val tick = Runnable { if (automatic && foreground) call() }

    override fun onCreate(savedInstanceState: Bundle?) {
        automatic = savedInstanceState?.getBoolean("automatic_bingo") ?: false
        fast = savedInstanceState?.getBoolean("fast_bingo") ?: false
        super.onCreate(savedInstanceState)
    }

    override fun onResume() {
        super.onResume()
        foreground = !isFinishing
        schedule()
    }

    override fun onPause() {
        foreground = false
        handler.removeCallbacks(tick)
        super.onPause()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putBoolean("automatic_bingo", automatic)
        outState.putBoolean("fast_bingo", fast)
        super.onSaveInstanceState(outState)
    }

    private fun schedule() {
        handler.removeCallbacks(tick)
        if (foreground && automatic && game.inPlay) handler.postDelayed(tick, if (fast) 330L else 880L)
    }

    private fun call() {
        val next = game.call()
        if (next == null || !next.inPlay) automatic = false
        if (!apply(next)) automatic = false
        schedule()
    }

    override fun available(state: BingoState) = state.balance - if (state.inPlay) state.wager else 0L

    override fun UiKit.playArea() = column().apply {
        setBackgroundColor(Palette.panel)
        val round = game.round
        put(tableTitle("你的宾果卡", round?.pattern?.title ?: game.pattern.title))
        put(tableMetrics("最新球" to (round?.lastBall?.let(BingoRules::displayBall) ?: "—"),
            "已叫号码" to "${round?.called ?: 0}/75", "奖池" to amount((round?.wager ?: game.wager) * BingoRules.SEATS)))
        put(cardGrid(round, 0))
        if (round?.started != true) {
            put(row().apply {
                pad(8, 4)
                BingoPattern.entries.forEachIndexed { i, pattern ->
                    if (i > 0) gap(5)
                    flex(choice(pattern.title, "选择${pattern.title}", game.pattern == pattern) { apply(game.choosePattern(pattern)) })
                }
            }, MATCH, 46)
            put(tableNote(game.pattern.description + "。"))
        }
        if (round != null && !round.started) {
            val message = when {
                0 !in round.winners -> "电脑先完成"
                round.winners.size > 1 -> "${round.winners.size} 席分池"
                else -> "宾果！"
            }
            put(resultRow(message, round.net))
        }
    }

    private fun UiKit.cardGrid(round: BingoRound?, seat: Int): View = column().apply {
        pad(8, 7)
        put(numberGrid(BingoRules.COLUMNS.map { letter ->
            text(letter.toString(), 14f, Palette.red, bold = true, mono = true, gravity = Gravity.CENTER)
        }, 5, 29))
        val winning = round?.takeIf { seat in it.winners }?.completedCells(seat) ?: 0
        val missing = round?.takeIf { it.started && seat == 0 }?.missingForBingo(seat).orEmpty()
        put(numberGrid((0 until BingoRules.CARD_SIZE).map { cell ->
            val free = cell == BingoRules.FREE
            val marked = free || (round?.marks?.get(seat) ?: 0) and (1 shl cell) != 0
            val wins = winning and (1 shl cell) != 0
            val value = round?.cards?.get(seat)?.numbers?.get(cell)
            val label = if (free) "免费" else (value?.toString() ?: "·") + if (marked) "✓" else ""
            text(label, 15f, if (marked) Palette.card else Palette.ink, bold = true, gravity = Gravity.CENTER).apply {
                val latest = value == round?.lastBall && value != null
                setBackgroundColor(when {
                    wins || latest -> Palette.red
                    marked -> Palette.ink
                    value in missing -> 0xfff0d8c1.toInt()
                    else -> Palette.card
                })
                contentDescription = when {
                    free -> "免费格"
                    value == null -> "空格"
                    marked -> "$value，已标记"
                    value in missing -> "$value，单球可完成"
                    else -> value.toString()
                }
            }
        }, 5, when {
            metrics.roomyTable -> ((metrics.height - 285) / 5).coerceIn(46, 85)
            metrics.short -> 35
            else -> 42
        }))
    }

    override fun UiKit.sideArea() = column().apply {
        val round = game.round
        if (round != null) {
            put(tableTitle("离完成图案还差", round.pattern.title))
            put(tableMetrics(*round.cards.indices.map { seat ->
                (if (seat == 0) "你的卡" else "电脑 $seat") to "${round.closest(seat)} 格"
            }.toTypedArray()))
            val missing = round.takeIf { it.started }?.missingForBingo(0).orEmpty()
            if (missing.isNotEmpty()) put(infoRow("差一球", missing.sorted().joinToString(" · ", transform = BingoRules::displayBall)))
        }
        put(tableTitle("叫号记录", "${round?.called ?: 0}/75"))
        if (round == null || round.called == 0) put(tableNote("开卡后可手动或自动叫号。"))
        else {
            put(infoRow("最新球号", BingoRules.displayBall(round.lastBall!!)))
            rule(Palette.line)
            put(column().apply {
                pad(8, 7)
                put(numberGrid(round.balls.asReversed().mapIndexed { i, ball ->
                    text(BingoRules.displayBall(ball), 11f, if (i == 0) Palette.card else Palette.ink, bold = true,
                        mono = true, gravity = Gravity.CENTER).apply {
                        setBackgroundColor(if (i == 0) Palette.red else Palette.card)
                    }
                }, 5, 27))
            })
            if (!round.started) {
                put(infoRow("玩家返还", amount(round.returned)))
                for (seat in round.winners.filter { it != 0 }) {
                    put(textButton("查看电脑 $seat 的连线") { showOpponent(round, seat) }, MATCH, 43)
                }
            }
        }
    }

    private fun showOpponent(round: BingoRound, seat: Int) {
        MaterialAlertDialogBuilder(this).setTitle("电脑 $seat 的胜出卡")
            .setView(ui.cardGrid(round, seat)).setPositiveButton("关闭", null).show()
    }

    override fun UiKit.actions(): View {
        if (game.inPlay) return tableFooter(null,
            GameAction(if (fast) "快速" else "标准", {
                fast = !fast
                refresh()
                schedule()
            }),
            GameAction(if (automatic) "暂停自动" else "自动叫号", {
                automatic = !automatic
                refresh()
                schedule()
            }),
            GameAction("叫下一球", ::call, main = true),
        )
        return tableFooter(wagerButtons(game.wager, game.balance, true) { apply(game.setWager(it)) },
            GameAction("开卡 · ${amount(game.wager)}", if (game.canStart) ({ apply(game.start(), showTop = true); Unit }) else null, main = true),
        )
    }
}
