package app.swiss.baccarat

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.Gravity
import android.view.View
import kotlin.math.min
import app.swiss.baccarat.table.Palette

internal class CrapsActivity : PocketTableActivity<CrapsState>() {
    override val catBusy get() = beforeRoll != null
    override val titleText = "美式掷骰"
    override val englishTitle = "CRAPS"
    override val detailTitle = "骰路与赔率"
    override val rulesText = "正线开盘 7、11 赢，2、3、12 输。反线开盘 2、3 赢，7、11 输，12 返本。" +
        "开盘掷出 4、5、6、8、9、10 建立目标点。之后目标点先出现则正线赢，7 先出现则反线赢。" +
        "其他点数继续掷，线注赢时净赔 1:1。建立目标点后可追加或取回赔率注，目标点或 7 出现时与线注一起结算。"
    private val handler = Handler(Looper.getMainLooper())
    private var beforeRoll: CrapsState? = null
    private var rollStarted = 0L
    private val shown get() = beforeRoll ?: game
    private val reveal = Runnable {
        beforeRoll = null
        refresh()
    }

    override fun initial(balance: Long) = CrapsState(balance)
    override fun available(state: CrapsState) = (beforeRoll ?: state).available
    override val tableCaption get() = if (beforeRoll != null) "骰子滚动中" else super.tableCaption

    override fun onDestroy() {
        handler.removeCallbacks(reveal)
        super.onDestroy()
    }

    override fun UiKit.playArea() = column().apply {
        setBackgroundColor(Palette.panel)
        val state = shown
        val rolling = beforeRoll != null
        put(sidebarHeading(if (state.inPlay) "追目标点" else "开盘", state.line.title))
        put(pointTrack(state), MATCH, if (metrics.compact) 39 else 48)
        val dice = state.rolls.lastOrNull()
        val trayHeight = (tableBodyHeight(!state.inPlay) - if (state.inPlay) 190 else 165).coerceIn(54, 211)
        expandTableArea(this, CrapsDiceView(context, dice, rollStarted.takeIf { rolling }), trayHeight)
        if (!metrics.wide && tableBodyHeight(!state.inPlay) >= 530) {
            expandTableArea(this, pointDistribution())
        }
        val point = state.point
        val result = state.result
        val status = when {
            rolling -> "骰子滚动中"
            point != null -> if (state.line == CrapsLine.PASS) "先掷到 $point 赢，先掷到 7 输" else "先掷到 7 赢，先掷到 $point 输"
            result != null -> "${result.line.title} · ${result.outcome.title}"
            else -> "选正线或反线，再掷骰开盘"
        }
        put(row().apply {
            setBackgroundColor(Palette.card)
            pad(8, 3)
            flex(text(status, 12f, bold = true, lines = 2), WRAP)
            gap(5)
            put(text(if (rolling) "—" else if (result != null) signedAmount(result.net) else dice?.let { "${it.total} 点" } ?: "—",
                16f, Palette.red, bold = true, mono = true), WRAP)
        }, MATCH, 37)
        if (!state.inPlay) put(row().apply {
            pad(8, 5)
            for ((index, line) in CrapsLine.entries.withIndex()) {
                if (index > 0) gap(6)
                flex(button(line.title, null, prominent = line == state.line,
                    action = ({ apply(game.choose(line)); Unit }).takeUnless { rolling }).apply {
                    contentDescription = "${line.title}，${line.english}"
                    isSelected = line == state.line
                })
            }
        }, MATCH, 48)
        state.oddsRate?.let { rate ->
            put(sidebarHeading("赔率注 ${amount(state.odds)} / ${amount(state.maxOdds)}", "净赔 ${rate.label}"))
            put(row().apply {
                pad(8, 3)
                flex(button("取回", null, action = { apply(game.setOdds(0)); Unit }.takeIf { !rolling && state.odds > 0 }))
                gap(5)
                flex(button("+${amount(rate.unit)}", null,
                    action = { apply(game.setOdds(state.odds + rate.unit)); Unit }.takeIf { !rolling && state.odds + rate.unit <= state.maxOdds }))
                gap(5)
                flex(button("押满", null,
                    action = { apply(game.setOdds(state.maxOdds)); Unit }.takeIf { !rolling && state.odds < state.maxOdds }))
            }, MATCH, 46)
        }
    }

    private fun UiKit.pointTrack(state: CrapsState) = row().apply {
        pad(8, 2)
        for (point in 4..10) {
            if (point > 4) gap(4)
            val target = point == state.point
            val seven = point == 7 && state.inPlay
            val fill = when {
                target -> Palette.red
                seven -> Palette.ink
                else -> Palette.card
            }
            flex(text(point.toString(), 16f, if (target || seven) Palette.card else Palette.muted,
                bold = true, mono = true, gravity = Gravity.CENTER).apply {
                setBackgroundColor(fill)
                contentDescription = when { target -> "目标 $point"; seven -> "7，结束本局"; else -> "$point 点" }
            })
        }
    }

    private fun UiKit.pointDistribution() = column().apply {
        put(sidebarHeading("双骰点数分布", "36 种组合"))
        expandTableArea(this, row().apply {
            pad(8, 6)
            for (total in 2..12) {
                val ways = 6 - kotlin.math.abs(total - 7)
                val tone = if (total == 7) Palette.red else Palette.ink
                if (total > 2) gap(3)
                flex(column().apply {
                    contentDescription = "$total 点，$ways 种组合"
                    if (ways < 6) flex(View(context), weight = (6 - ways).toFloat())
                    flex(View(context).apply { setBackgroundColor(tone) }, weight = ways.toFloat())
                    put(text(total.toString(), 11f, tone, gravity = Gravity.CENTER), MATCH, 19)
                })
            }
        }, 86)
    }

    override fun UiKit.sideArea() = column().apply {
        val state = shown
        state.point?.let { point ->
            val ways = 6 - kotlin.math.abs(point - 7)
            val targetChance = (100 * ways + (ways + 6) / 2) / (ways + 6)
            put(sidebarHeading("下一次结算", state.line.title))
            put(tableMetrics("$point 先到" to "$targetChance%", "7 先到" to "${100 - targetChance}%"))
            put(row().apply {
                flex(View(context).apply { setBackgroundColor(Palette.red) }, weight = ways.toFloat())
                flex(View(context).apply { setBackgroundColor(Palette.ink) }, weight = 6f)
            }, MATCH, 5)
        }
        if (state.point == null) expandTableArea(this, pointDistribution())
        put(tableTitle("投掷记录", state.line.english))
        if (state.rolls.isEmpty()) put(tableNote("开盘后显示本轮的点数。"))
        else put(column().apply {
            pad(8, 8)
            put(numberGrid(state.rolls.takeLast(16).mapIndexed { i, roll ->
                text(roll.total.toString(), 14f, bold = true, gravity = Gravity.CENTER).apply {
                    val latest = i == minOf(state.rolls.size, 16) - 1
                    setBackgroundColor(if (latest) Palette.red else Palette.card)
                    if (latest) setTextColor(Palette.card)
                    contentDescription = "${roll.first} 加 ${roll.second}，${roll.total} 点"
                }
            }, 8, 31))
        })
        state.result?.takeIf { it.odds > 0 }?.let {
            put(resultRow("线注净额", it.net - it.oddsNet))
            put(resultRow("赔率注净额", it.oddsNet))
        }
        rule(Palette.line)
        expandTableArea(this, infoRow("正线", "先中目标点"))
        expandTableArea(this, infoRow("反线", "先掷出 7"))
        expandTableArea(this, infoRow("线注", "净赔 1:1"))
        expandTableArea(this, infoRow("目标点", "4/10 · 5/9 · 6/8"))
        expandTableArea(this, infoRow("正线赔率注", "2:1 · 3:2 · 6:5"))
        expandTableArea(this, infoRow("反线赔率注", "1:2 · 2:3 · 5:6"))
    }

    override fun UiKit.actions(): View {
        val state = shown
        val rolling = beforeRoll != null
        val action = GameAction(
            when { rolling -> "掷骰中"; state.inPlay -> "继续掷骰"; else -> "开盘 · ${amount(state.wager)}" },
            if (!rolling && state.canRoll) ::roll else null, main = true,
        )
        if (!state.inPlay) return tableFooter(wagerButtons(state.wager, state.balance, !rolling) { apply(game.setWager(it)) }, action)
        if (!metrics.wide) return tableFooter(null, action)
        return row().apply {
            setBackgroundColor(Palette.card)
            flex(text("${state.line.title} ${amount(state.wager)}　·　赔率注 ${amount(state.odds)}",
                12f, bold = true, lines = 2).apply { pad(10) }, MATCH, 1.2f)
            flex(tableFooter(null, action))
        }
    }

    private fun roll() {
        if (beforeRoll != null) return
        val next = game.roll() ?: return
        if (!preferences.motion) {
            apply(next, showTop = true)
            return
        }
        beforeRoll = game
        rollStarted = SystemClock.uptimeMillis()
        if (apply(next, showTop = true)) handler.postDelayed(reveal, ROLL_DURATION)
        else beforeRoll = null
    }
}

private const val ROLL_DURATION = 510L

private class CrapsDiceView(context: Context, private val dice: CrapsDice?, private val runningSince: Long?) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    init {
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    override fun onDraw(canvas: Canvas) {
        val scale = min(width / 206f, height / 98f)
        if (scale <= 0) return
        canvas.save()
        canvas.translate(width / 2f, height / 2f)
        canvas.scale(scale, scale)
        paint.color = Palette.ink
        canvas.drawRoundRect(-90f, -40f, 90f, 40f, 34f, 34f, paint)
        paint.color = 0xff52443a.toInt()
        canvas.drawRoundRect(-87f, -37f, 87f, 37f, 31f, 31f, paint)
        paint.color = 0xff2a2927.toInt()
        canvas.drawRoundRect(-84f, -34f, 84f, 34f, 28f, 28f, paint)
        val elapsed = runningSince?.let { (SystemClock.uptimeMillis() - it).coerceIn(0, ROLL_DURATION) }
        val progress = elapsed?.toFloat()?.div(ROLL_DURATION) ?: 1f
        val bounce = kotlin.math.sin(progress * Math.PI).toFloat()
        for (index in 0..1) {
            val side = if (index == 0) -1 else 1
            val face = if (elapsed == null) (if (index == 0) dice?.first else dice?.second)
                else ((elapsed / 53 + index * 3) % 6 + 1).toInt()
            canvas.save()
            canvas.translate(side * (39f - 14f * bounce), -11f * bounce)
            canvas.rotate(side * (9f + 210f * progress * bounce))
            drawTableDie(canvas, paint, face)
            canvas.restore()
        }
        canvas.restore()
        if (elapsed != null && elapsed < ROLL_DURATION) postInvalidateOnAnimation()
    }
}
