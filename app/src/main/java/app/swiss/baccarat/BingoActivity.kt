package app.swiss.baccarat

import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import app.swiss.baccarat.table.Palette

internal class BingoActivity : PocketTableActivity<BingoState>() {
    override val catBusy get() = automatic
    override val titleText = "75 球宾果"
    override val englishTitle = "75 BALL BINGO"
    override val detailTitle = "叫号与进度"
    override val rulesText = "你和两位电脑对手各有一张 5×5 的卡，中格免费。叫到的号码会自动落在三张卡上。" +
        "开卡前可选经典连线、四角或全卡。最先完成指定图案者拿走三倍票价的奖池，同一球完成者平分。"
    override fun initial(balance: Long) = BingoState(balance)
    override fun available(state: BingoState) = state.balance - if (state.inPlay) state.wager else 0L

    private val handler = Handler(Looper.getMainLooper())
    private var automatic = false
    private var fast = false
    private var foreground = false
    private var seat = 0
    private var pulse = false
    private val tick = Runnable { if (automatic && foreground) call() }

    override fun onCreate(savedInstanceState: Bundle?) {
        automatic = savedInstanceState?.getBoolean("automatic_bingo") ?: false
        fast = savedInstanceState?.getBoolean("fast_bingo") ?: false
        seat = savedInstanceState?.getInt("bingo_card")?.coerceIn(0, BingoRules.SEATS - 1) ?: 0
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
        outState.putInt("bingo_card", seat)
        super.onSaveInstanceState(outState)
    }

    private fun schedule() {
        handler.removeCallbacks(tick)
        if (foreground && automatic && game.inPlay) handler.postDelayed(tick, if (fast) 330L else 880L)
    }

    private fun call() {
        val next = game.call() ?: return
        if (!next.inPlay) automatic = false
        pulse = preferences.motion
        if (!apply(next)) {
            automatic = false
            pulse = false
        }
        schedule()
    }

    override fun UiKit.playArea() = column().apply {
        val round = game.round
        val pattern = round?.pattern ?: game.pattern
        val ready = !game.inPlay
        val body = tableBodyHeight(ready)
        val room = body - (if (metrics.wide) 126 else 219) - if (round?.started == false) 23 else 0
        val cell = (room / 5).coerceIn(22, if (metrics.wide) 70 else 58)
        val activeSeat = if (round == null) 0 else seat
        setBackgroundColor(Palette.panel)
        pad(if (metrics.compact) 5 else 9, 5)
        put(sidebarHeading("宾果大厅", pattern.title))
        if (metrics.wide) expandTableArea(this, row().apply {
            gravity = Gravity.CENTER_VERTICAL
            put(caller(round, pattern, stacked = true), if (metrics.compact) 96 else 132, MATCH)
            gap(7)
            flex(cardGrid(round, activeSeat, cell))
        }) else {
            put(caller(round, pattern, stacked = false), MATCH, 57)
            gap(5)
            if (round != null) {
                put(seats(round), MATCH, 39)
                gap(4)
            }
            expandTableArea(this, cardGrid(round, activeSeat, cell))
        }
        gap(4)
        if (metrics.wide && round != null) put(seats(round), MATCH, if (metrics.compact) 33 else 40)
        if (round?.started == false) {
            val title = when {
                0 !in round.winners -> "电脑先完成"
                round.winners.size > 1 -> "宾果 · ${round.winners.size} 席分池"
                else -> "宾果！"
            }
            put(resultRow(title, round.net))
        }
        if (ready) put(patternChoices(), MATCH, if (metrics.compact) 34 else 40)
    }

    private fun UiKit.caller(round: BingoRound?, pattern: BingoPattern, stacked: Boolean): View {
        val number = round?.lastBall
        val ball = text(number?.let(BingoRules::displayBall) ?: "—",
            if (stacked) 23f else 19f, Palette.card, bold = true, mono = true, gravity = Gravity.CENTER).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(if (number == null) INK else Palette.red)
                setStroke(dp(2), Palette.card)
            }
            contentDescription = "最新叫号 ${number?.let(BingoRules::displayBall) ?: "待叫号"}"
            if (pulse) {
                pulse = false
                scaleX = .75f
                scaleY = .75f
                animate().scaleX(1f).scaleY(1f).setDuration(190).start()
            }
        }
        val description = when {
            round == null -> pattern.description
            round.started && round.closest(0) == 1 -> "你差一球"
            round.started -> "你还差 ${round.closest(0)} 格"
            0 in round.winners -> "你的卡已完成"
            else -> "本局结束"
        }
        val status = column().apply {
            gravity = if (stacked) Gravity.CENTER else Gravity.CENTER_VERTICAL
            put(text("${round?.called ?: 0}/75  ·  奖池 ${amount((round?.wager ?: game.wager) * BingoRules.SEATS)}",
                10f, Palette.card, mono = true, gravity = if (stacked) Gravity.CENTER else Gravity.START, lines = 2), MATCH)
            gap(4)
            put(text(description, 11f, Palette.card, bold = true, gravity = if (stacked) Gravity.CENTER else Gravity.START,
                lines = 2))
        }
        return if (stacked) column().apply {
            gravity = Gravity.CENTER
            setBackgroundColor(INK)
            pad(4, 6)
            val diameter = if (metrics.compact) 56 else 69
            put(ball, diameter, diameter)
            gap(7)
            put(status, MATCH)
        } else row().apply {
            pad(8, 4)
            setBackgroundColor(INK)
            put(ball, 46, 46)
            gap(9)
            flex(status)
        }
    }

    private fun UiKit.cardGrid(round: BingoRound?, seat: Int, cellHeight: Int): View = column().apply {
        setBackgroundColor(Palette.card)
        pad(5, 5)
        put(numberGrid(BingoRules.COLUMNS.map { letter ->
            text(letter.toString(), 13f, Palette.card, bold = true, mono = true, gravity = Gravity.CENTER)
                .apply { setBackgroundColor(INK) }
        }, 5, 21, 2))
        gap(2)
        val winning = round?.takeIf { seat in it.winners }?.completedCells(seat) ?: 0
        val missing = round?.takeIf { it.started }?.missingForBingo(seat).orEmpty()
        val mask = round?.marks?.get(seat) ?: 0
        expandTableArea(this, numberGrid((0 until BingoRules.CARD_SIZE).map { cell ->
            val free = cell == BingoRules.FREE
            val value = round?.cards?.get(seat)?.numbers?.get(cell)
            val marked = free || mask and (1 shl cell) != 0
            val wins = winning and (1 shl cell) != 0
            val latest = value != null && value == round?.lastBall
            val tint = when {
                wins || latest -> Palette.red
                marked -> INK
                value in missing -> 0xfff4d8ba.toInt()
                else -> Palette.panel
            }
            text(if (free) "免费" else value?.toString() ?: "·", if (cellHeight < 28) 12f else 16f,
                if (marked) Palette.card else Palette.ink, bold = true, mono = true, gravity = Gravity.CENTER).apply {
                background = GradientDrawable().apply {
                    setColor(tint)
                    cornerRadius = dp(if (marked) 6 else 2).toFloat()
                }
                val detail = when {
                    free -> "免费"
                    marked -> "$value，已标记"
                    value in missing -> "$value，单球可完成"
                    else -> value?.toString() ?: "空格"
                }
                contentDescription = "宾果格 ${cell + 1}，$detail"
            }
        }, 5, cellHeight, 2, fill = true))
    }

    private fun UiKit.patternChoices() = row().apply {
        BingoPattern.entries.forEachIndexed { index, pattern ->
            if (index > 0) gap(4)
            flex(choice(pattern.title, "选择${pattern.title}", game.pattern == pattern) { apply(game.choosePattern(pattern)) })
        }
    }

    private fun UiKit.seats(round: BingoRound) = row().apply {
        round.cards.indices.forEach { index ->
            if (index > 0) gap(4)
            val title = if (index == 0) "你的卡" else "电脑 $index"
            val progress = if (index in round.winners) "完成" else "差 ${round.closest(index)}"
            flex(choice("$title · $progress", "查看$title", seat == index) { seat = index; refresh() }.apply {
                textSize = if (metrics.narrow) 11f else 12f
            })
        }
    }

    override fun UiKit.sideArea() = column().apply {
        val round = game.round
        if (round == null) {
            val demo = if (game.pattern == BingoPattern.LINE) 0b11111 shl 10 else game.pattern.masks.first()
            put(sidebarHeading("赛制", game.pattern.title))
            expandTableArea(this, column().apply {
                pad(8, 7)
                expandTableArea(this, numberGrid((0 until BingoRules.CARD_SIZE).map { i ->
                    View(context).apply { setBackgroundColor(if (demo and (1 shl i) != 0) INK else Palette.panel) }
                }, 5, 16, 2, fill = true))
            })
            put(tableNote(game.pattern.description + "。"))
        } else {
            put(sidebarHeading("叫号记录", "${round.called}/75"))
            if (round.called == 0) put(tableNote("叫第一球，或开启自动叫号。"))
            else put(column().apply {
                pad(7, 6)
                put(numberGrid(round.balls.asReversed().mapIndexed { index, ball ->
                    text(BingoRules.displayBall(ball), 11f, if (index == 0) Palette.card else Palette.ink,
                        bold = true, mono = true, gravity = Gravity.CENTER).apply {
                        setBackgroundColor(if (index == 0) Palette.red else Palette.card)
                    }
                }, 5, 26))
            })
            val missing = round.takeIf { it.started }?.missingForBingo(seat).orEmpty()
            if (missing.isNotEmpty()) put(infoRow("差一球", missing.sorted().joinToString(" · ", transform = BingoRules::displayBall)))
            if (!round.started) put(infoRow("玩家返还", amount(round.returned)))
        }
    }

    override fun UiKit.actions(): View {
        if (game.inPlay) return tableFooter(null,
            GameAction(if (fast) "快速叫号" else "标准叫号", { fast = !fast; refresh(); schedule() }),
            GameAction(if (automatic) "暂停自动" else "自动叫号", { automatic = !automatic; refresh(); schedule() }),
            GameAction("叫下一球", ::call, main = true),
        )
        return tableFooter(wagerButtons(game.wager, game.balance, true) { apply(game.setWager(it)) },
            GameAction("开卡 · ${amount(game.wager)}", if (game.canStart) ({
                seat = 0
                apply(game.start(), showTop = true)
                Unit
            }) else null, main = true),
        )
    }

    private companion object {
        val INK = 0xff17483c.toInt()
    }
}
