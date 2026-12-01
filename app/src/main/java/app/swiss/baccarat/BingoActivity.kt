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
    override val rulesText = "你和两位电脑对手各持一张 5×5 的卡，中格免费。每次叫出的球为所有人自动标记。" +
        "先完成任意横、竖或对角线者拿走三倍票价的奖池。同一球有多位赢家时平分。"
    override fun initial(balance: Long) = BingoState(balance)

    private val handler = Handler(Looper.getMainLooper())
    private var automatic = false
    private var foreground = false
    private val tick = Runnable { if (automatic && foreground) call() }

    override fun onCreate(savedInstanceState: Bundle?) {
        automatic = savedInstanceState?.getBoolean("automatic_bingo") ?: false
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
        super.onSaveInstanceState(outState)
    }

    private fun schedule() {
        handler.removeCallbacks(tick)
        if (foreground && automatic && game.inPlay) handler.postDelayed(tick, 790)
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
        put(tableTitle("你的宾果卡", game.round?.lastBall?.let(BingoRules::displayBall) ?: "BINGO"))
        put(cardGrid(game.round, 0))
        val round = game.round
        if (round == null) put(tableNote("选好票价后开卡，三张卡共享同一组 75 颗球。"))
        else if (round.started) put(infoRow("当前奖池", amount(round.wager * BingoRules.SEATS)))
        else {
            val message = when {
                0 !in round.winners -> "电脑先连线"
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
        put(numberGrid((0 until BingoRules.CARD_SIZE).map { cell ->
            val free = cell == BingoRules.FREE
            val marked = free || (round?.marks?.get(seat) ?: 0) and (1 shl cell) != 0
            val wins = winning and (1 shl cell) != 0
            val value = round?.cards?.get(seat)?.numbers?.get(cell)
            val label = if (free) "免费" else (value?.toString() ?: "·") + if (marked) "✓" else ""
            text(label, 15f, if (marked) Palette.card else Palette.ink, bold = true, gravity = Gravity.CENTER).apply {
                setBackgroundColor(if (wins) Palette.red else if (marked) Palette.ink else Palette.card)
                contentDescription = if (free) "免费格" else if (value == null) "空格" else "$value" + if (marked) "，已标记" else ""
            }
        }, 5, if (metrics.short) 35 else 42))
    }

    override fun UiKit.sideArea() = column().apply {
        val round = game.round
        put(tableTitle("叫号记录", "${round?.called ?: 0}/75"))
        if (round == null || round.called == 0) put(tableNote("开卡后可手动或自动叫号。"))
        else {
            put(infoRow("最新球号", BingoRules.displayBall(round.lastBall!!)))
            rule(Palette.line)
            put(tableNote(round.balls.takeLast(25).asReversed().joinToString(" · ", transform = BingoRules::displayBall)))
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
        if (game.inPlay) return gameFooter(null,
            GameAction(if (automatic) "暂停自动" else "自动叫号", {
                automatic = !automatic
                refresh()
                schedule()
            }),
            GameAction("叫下一球", ::call, main = true),
        )
        return gameFooter(wagerButtons(game.wager, game.balance, true) { apply(game.setWager(it)) },
            GameAction("开卡 · ${amount(game.wager)}", if (game.canStart) ({ apply(game.start(), showTop = true); Unit }) else null, main = true),
        )
    }
}
