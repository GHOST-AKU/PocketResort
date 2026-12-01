package app.swiss.baccarat

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.view.View
import android.view.animation.DecelerateInterpolator
import kotlin.math.min
import app.swiss.baccarat.table.Palette

internal class CrapsActivity : PocketTableActivity<CrapsState>() {
    override val titleText = "美式掷骰"
    override val englishTitle = "CRAPS"
    override val rulesText = "正线开盘 7、11 赢，2、3、12 输。反线开盘 2、3 赢，7、11 输，12 返本。" +
        "开盘掷出 4、5、6、8、9、10 建立目标点。之后目标点先出现则正线赢，7 先出现则反线赢。" +
        "其他点数继续掷，赢时净赔 1:1。"
    private var tray: CrapsDiceView? = null

    override fun initial(balance: Long) = CrapsState(balance)
    override fun available(state: CrapsState) = state.balance - if (state.inPlay) state.wager else 0

    override fun UiKit.playArea() = column().apply {
        setBackgroundColor(Palette.panel)
        put(tableTitle("双骰托盘", if (game.inPlay) "POINT ON" else "COME OUT"))
        val dice = game.rolls.lastOrNull()
        put(CrapsDiceView(context, dice).also { tray = it }, MATCH, if (metrics.short) 100 else 128)
        if (dice != null) put(infoRow("${dice.first} + ${dice.second}", "${dice.total} 点"))
        rule(Palette.line)
        put(infoRow("目标点", game.point?.toString() ?: "尚未建立"))
        val result = game.result
        if (result != null) put(resultRow("${result.line.title} · ${result.outcome.title}", result.net))
        else put(tableNote(if (game.inPlay) "继续掷骰，直到出现 ${game.point} 或 7。" else "选线和筹码，然后开盘。"))
        put(row().apply {
            pad(8, 5)
            for ((index, line) in CrapsLine.entries.withIndex()) {
                if (index > 0) gap(6)
                flex(button(line.title, null, prominent = line == game.line,
                    action = if (game.inPlay) null else ({ apply(game.choose(line)) })).apply {
                    contentDescription = "${line.title}，${line.english}"
                    isSelected = line == game.line
                })
            }
        }, MATCH, 48)
    }

    override fun UiKit.sideArea() = column().apply {
        put(tableTitle("投掷记录", game.line.english))
        if (game.rolls.isEmpty()) put(tableNote("开盘后显示本轮的点数。"))
        else put(tableNote(game.rolls.map { it.total }.joinToString("  ·  "), 15f))
        rule(Palette.line)
        put(infoRow("正线", "先中目标点"))
        put(infoRow("反线", "先掷出 7"))
        put(infoRow("返还", "净赔 1:1"))
    }

    override fun UiKit.actions() = gameFooter(
        wagerButtons(game.wager, game.balance, !game.inPlay) { apply(game.setWager(it)) },
        GameAction(if (game.inPlay) "继续掷骰" else "开盘 · ${amount(game.wager)}",
            if (game.canRoll) ::roll else null, main = true),
    )

    private fun roll() {
        if (!apply(game.roll(), showTop = true) || !preferences.motion) return
        val dice = tray ?: return
        dice.translationY = -ui.dp(8).toFloat()
        dice.rotation = -5f
        dice.animate().translationY(0f).rotation(0f).setInterpolator(DecelerateInterpolator()).setDuration(300).start()
    }
}

private class CrapsDiceView(context: Context, private val dice: CrapsDice?) : View(context) {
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
        for ((face, x, rotation) in listOf(Triple(dice?.first, -39f, -9f), Triple(dice?.second, 39f, 9f))) {
            canvas.save()
            canvas.translate(x, 0f)
            canvas.rotate(rotation)
            drawTableDie(canvas, paint, face)
            canvas.restore()
        }
        canvas.restore()
    }
}
