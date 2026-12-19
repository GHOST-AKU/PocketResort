package app.swiss.baccarat

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import app.swiss.baccarat.table.Palette

/** Fixed digit positions avoid any movement of the separators as the seconds change. */
internal class SwissCountdown(context: Context) : View(context) {
    private val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create("sans-serif-black", Typeface.NORMAL)
        fontFeatureSettings = "tnum"
        textAlign = Paint.Align.CENTER
    }
    private var digits = "--:--:--"

    fun show(remaining: Long?) {
        val value = remaining?.let(::countdown) ?: "--:--:--"
        if (digits == value && contentDescription != null) return
        digits = value
        contentDescription = if (remaining == null) "设备时间异常" else "距开奖 $digits"
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val scale = minOf((width - paddingLeft - paddingRight) / 400f, height / 86f)
        if (scale <= 0) return
        canvas.save()
        canvas.translate((width - 400 * scale) / 2, (height - 86 * scale) / 2)
        canvas.scale(scale, scale)
        ink.textSize = 94f
        for (i in digits.indices) {
            if (i == 2 || i == 5) {
                ink.color = Palette.ink
                val x = if (i == 2) 130f else 270f
                canvas.drawRect(x-5, 25f, x+5, 35f, ink)
                canvas.drawRect(x-5, 54f, x+5, 64f, ink)
            } else {
                ink.color = if (i > 5) Palette.red else Palette.ink
                canvas.drawText(digits, i, i+1, 32f + i/3*140f + i%3*56f, 76f, ink)
            }
        }
        canvas.restore()
    }
}

internal fun UiKit.drawSelector(active: DrawGame, small: Boolean, change: (DrawGame) -> Unit) =
    row().apply {
        DrawGame.entries.forEachIndexed { i, game ->
            if (i > 0) gap(2)
            val chosen = game == active
            val color = if (chosen) Palette.card else Palette.ink
            flex(column().apply {
                gravity = Gravity.CENTER
                put(text(game.title, if (small) 12f else 14f, color, bold = true, gravity = Gravity.CENTER))
                gap(2)
                put(text("${game.hour}:00", 10f, if (chosen) Palette.card else Palette.muted,
                    mono = true, gravity = Gravity.CENTER))
                press({ if (!chosen) change(game) }, "${game.title}，每天 ${game.hour} 点开奖",
                    fill = if (chosen) Palette.ink else Palette.panel)
                isSelected = chosen
            })
        }
    }

internal fun DrawGame.zoneColor(bonus: Boolean) = when (this) {
    DrawGame.POWER -> if (bonus) Palette.red else Palette.ink
    else -> if (bonus) Palette.blue else Palette.red
}

internal fun DrawPick.tokens() = if (game == DrawGame.THREE) display().map { it.toString() }
    else (main + extra).map { index(it) }

internal class BallPad(
    private val ui: UiKit,
    private val game: DrawGame,
    private val columns: Int,
    initial: DrawPick,
    private val onEdit: (DrawPick) -> Unit,
) : LinearLayout(ui.context) {
    private val main = initial.main.toMutableSet()
    private val extra = initial.extra.toMutableSet()
    private val summary = ui.text("", 14f, Palette.ink, bold = true, mono = true, lines = 2)
    private val update = mutableListOf<() -> Unit>()

    init {
        orientation = VERTICAL
        with(ui) {
            pad(10, 8)
            put(text(game.rule, 12f, Palette.muted, lines = 3))
            gap(6)
            put(summary)
            put(row().apply {
                flex(textButton("清空号码") { main.clear(); extra.clear(); render() })
                gap(6)
                flex(button("机选", Glyph.SHOE, small = true) {
                    val pick = game.random(result = false)
                    main.clear()
                    main.addAll(pick.main)
                    extra.clear()
                    extra.addAll(pick.extra)
                    render()
                })
            }, MATCH, 48)
        }
        zone(game.mainName, game.mainCount, game.mainMax, main, game.zoneColor(false))
        if (game.extraCount > 0) zone(game.extraName, game.extraCount, game.extraMax, extra, game.zoneColor(true))
        render()
    }

    private fun zone(name: String, size: Int, max: Int, selected: MutableSet<Int>, color: Int) = with(ui) {
        val heading = text("", 13f, color, bold = true)
        put(heading, MATCH, 34)
        update += { heading.text = "$name   ${selected.size} / $size" }
        val cells = (1..max).map { number ->
            val cell = text(index(number), 15f, bold = true, mono = true, gravity = Gravity.CENTER)
            val toggle = fun() {
                if (!selected.remove(number)) {
                    if (size == 1) selected.clear()
                    if (selected.size < size) selected.add(number)
                    else {
                        val message = "$name 已选满，请先取消一个号码。"
                        android.widget.Toast.makeText(context, message, android.widget.Toast.LENGTH_SHORT).show()
                        return
                    }
                }
                render()
            }
            update += {
                val chosen = number in selected
                if (cell.background == null || cell.isSelected != chosen) {
                    cell.isSelected = chosen
                    cell.press(toggle, "$name $number", fill = if (chosen) color else Palette.panel)
                    cell.setTextColor(if (chosen) Palette.card else Palette.ink)
                }
            }
            cell
        }
        put(numberGrid(cells, columns, 45, spacing = 3))
    }

    private fun render() {
        val pick = DrawPick(game, main.sorted(), extra.sorted())
        summary.text = if (main.isEmpty() && extra.isEmpty()) "请选择号码或机选" else pick.display()
        update.forEach { it() }
        onEdit(pick)
    }
}

internal fun UiKit.prizeSheet(game: DrawGame) = ticketPaper {
    put(ticketBand("模拟奖级", "返还含票价"))
    put(text("头奖概率  1 / ${game.odds}", 13f, Palette.ink, bold = true, mono = true).apply { pad(12, 9) })
    if (game != DrawGame.THREE) put(text("命中数按${game.mainName} + ${game.extraName}计算", 12f,
        Palette.muted, lines = 2).apply { pad(12, 5) })
    game.prizes.entries.groupBy { it.value }.forEach { (prize, tiers) ->
        rule(Palette.grid)
        put(ticketLine(tiers.joinToString("、") { it.key }, "${count(prize)} 筹码"))
    }
}
