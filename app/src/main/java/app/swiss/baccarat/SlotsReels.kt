package app.swiss.baccarat

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.view.View
import kotlin.math.floor
import app.swiss.baccarat.table.Palette

internal class SlotsReelView(
    context: Context,
    position: String,
    initial: SlotsSymbol,
    private val highlighted: Boolean,
) : View(context) {
    private val symbols = SlotsSymbol.entries
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val symbolArt = SlotsSymbolArt()
    private var offset = initial.ordinal.toFloat()

    init {
        contentDescription = "$position：${initial.label}"
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES
    }

    fun roll(from: SlotsSymbol, to: SlotsSymbol, fraction: Float, turns: Int) {
        val count = symbols.size
        val distance = ((to.ordinal - from.ordinal + count) % count) + turns * count
        val remaining = 1f - fraction
        offset = from.ordinal + distance * (1f - remaining * remaining)
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        val density = resources.displayMetrics.density
        val center = h / 2
        val cell = h * 0.45f
        val symbolSize = minOf(w * 0.67f, h * 0.39f)
        val top = center - cell / 2
        val bottom = center + cell / 2
        paint.color = 0xffdad3c6.toInt()
        canvas.drawRect(0f, 0f, w, h, paint)
        paint.color = Palette.panel
        canvas.drawRect(2 * density, 0f, w - 2 * density, h, paint)
        paint.color = if (highlighted) Palette.onRed else Palette.card
        canvas.drawRect(0f, top, w, bottom, paint)
        paint.color = Palette.line
        paint.strokeWidth = density
        canvas.drawLine(0f, top, w, top, paint)
        canvas.drawLine(0f, bottom, w, bottom, paint)

        val current = floor(offset).toInt()
        for (step in (current - 1)..(current + 2)) {
            val mid = center + (step - offset) * cell
            if (mid + symbolSize / 2 >= 0f && mid - symbolSize / 2 <= h) {
                symbolArt.draw(canvas, symbols[(step % symbols.size + symbols.size) % symbols.size], w / 2, mid, symbolSize)
            }
        }
        paint.style = Paint.Style.STROKE
        paint.color = if (highlighted) Palette.red else Palette.line
        val inset = density / 2
        canvas.drawRect(inset, inset, w - inset, h - inset, paint)
        paint.style = Paint.Style.FILL
        paint.color = Palette.red
        paint.strokeWidth = if (highlighted) density * 2 else density
        val mark = minOf(9 * density, w * .12f)
        canvas.drawLine(0f, center, mark, center, paint)
        canvas.drawLine(w - mark, center, w, center, paint)
    }
}

internal class SlotsSymbolView(context: Context, private val symbol: SlotsSymbol) : View(context) {
    private val art = SlotsSymbolArt()

    init {
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    override fun onDraw(canvas: Canvas) {
        art.draw(canvas, symbol, width / 2f, height / 2f, minOf(width, height) * .75f)
    }
}

private class SlotsSymbolArt {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val shape = Path()

    fun draw(canvas: Canvas, symbol: SlotsSymbol, x: Float, y: Float, size: Float) {
        canvas.save()
        canvas.translate(x, y)
        canvas.scale(size / 48, size / 48)
        paint.style = Paint.Style.FILL
        when (symbol) {
            SlotsSymbol.SEVEN -> {
                fill(canvas, Palette.red,
                    -19f, -19f, 19f, -19f, 19f, -12f, -1f, 21f, -13f, 21f, 4f, -9f, -19f, -9f)
            }
            SlotsSymbol.DIAMOND -> {
                fill(canvas, Palette.ink,
                    -13f, -16f, 13f, -16f, 23f, -5f, 0f, 22f, -23f, -5f)
                fill(canvas, Palette.card, -13f, -12f, 13f, -12f, 19f, -6f, -19f, -6f)
                fill(canvas, Palette.line, -10f, -2f, 10f, -2f, 0f, 14f)
            }
            SlotsSymbol.BELL -> {
                paint.color = Palette.ink
                canvas.drawCircle(0f, -19f, 3.8f, paint)
                canvas.drawCircle(0f, 16f, 5f, paint)
                shape.reset()
                shape.moveTo(-20f, 11f)
                shape.quadTo(-13f, 7f, -13f, -2f)
                shape.cubicTo(-13f, -20f, 13f, -20f, 13f, -2f)
                shape.quadTo(13f, 7f, 20f, 11f)
                shape.close()
                canvas.drawPath(shape, paint)
                paint.color = Palette.card
                canvas.drawRect(-12f, 6f, 12f, 8f, paint)
            }
            SlotsSymbol.SUN -> {
                paint.color = Palette.red
                canvas.drawCircle(0f, 0f, 10f, paint)
                paint.strokeWidth = 3.4f
                repeat(8) {
                    canvas.drawLine(0f, -15f, 0f, -21f, paint)
                    canvas.rotate(45f)
                }
            }
            SlotsSymbol.LEMON -> {
                paint.color = Palette.muted
                canvas.rotate(-36f)
                canvas.drawOval(-20f, -12f, 20f, 12f, paint)
                canvas.drawCircle(-18f, 0f, 4.1f, paint)
                canvas.drawCircle(18f, 0f, 4.1f, paint)
                paint.color = Palette.card
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 2.1f
                canvas.drawArc(-14f, -8f, 14f, 8f, 204f, 72f, false, paint)
            }
            SlotsSymbol.CHERRIES -> {
                paint.color = Palette.ink
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 3.1f
                shape.reset()
                shape.moveTo(-12f, 7f)
                shape.quadTo(-9f, -9f, 4f, -17f)
                shape.quadTo(4f, 0f, 13f, 11f)
                canvas.drawPath(shape, paint)
                paint.style = Paint.Style.FILL
                fill(canvas, Palette.ink, 3f, -17f, 12f, -22f, 21f, -20f, 15f, -13f)
                paint.color = Palette.red
                canvas.drawCircle(-12f, 8f, 9.5f, paint)
                canvas.drawCircle(12f, 12f, 9.5f, paint)
                paint.color = Palette.card
                canvas.drawCircle(-15f, 4f, 1.6f, paint)
                canvas.drawCircle(9f, 8f, 1.6f, paint)
            }
        }
        canvas.restore()
    }

    private fun fill(canvas: Canvas, color: Int, vararg points: Float) {
        shape.reset()
        shape.moveTo(points[0], points[1])
        for (index in 2 until points.size step 2) shape.lineTo(points[index], points[index + 1])
        shape.close()
        paint.color = color
        canvas.drawPath(shape, paint)
    }
}
