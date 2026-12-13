package app.swiss.baccarat

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.view.View
import app.swiss.baccarat.table.Palette
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

internal val RouletteColor.ink: Int
    get() = when (this) {
        RouletteColor.RED -> Palette.red
        RouletteColor.BLACK -> 0xff232426.toInt()
        RouletteColor.GREEN -> 0xff18654c.toInt()
    }

internal class RouletteWheelView(context: Context) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        textSize = 17.5f
        typeface = Typeface.create("monospace", Typeface.BOLD)
    }
    private val guide = Path().apply {
        moveTo(CX - 4.5f, 4f)
        lineTo(CX + 4.5f, 4f)
        lineTo(CX, 12f)
        close()
    }
    private val ringPath = Path()
    private val outerBounds = RectF()
    private val innerBounds = RectF()

    var angleOffset = 0f
        private set
    private var ballAngle = -90f
    private var ballRadius = 226f
    private var landedPocket: Int? = null

    init {
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    fun showWheel(offset: Float, ballAngle: Float = -90f, ballRadius: Float = 226f, pocket: Int? = null) {
        angleOffset = offset
        this.ballAngle = ballAngle
        this.ballRadius = ballRadius
        landedPocket = pocket
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val scale = min(width / 284f, height / 123f)
        if (scale <= 0f) return
        canvas.save()
        canvas.translate((width - 284f * scale) / 2, (height - 123f * scale) / 2)
        canvas.scale(scale, scale)

        paint.color = Palette.line
        paint.strokeWidth = 1f
        canvas.drawLine(18f, 117f, 266f, 117f, paint)
        canvas.drawLine(18f, 113f, 18f, 120f, paint)
        canvas.drawLine(266f, 113f, 266f, 120f, paint)
        paint.color = Palette.red
        canvas.drawPath(guide, paint)

        drawRing(canvas, 242f, 164f, Palette.ink)
        drawRing(canvas, 240f, 237f, 0xffb1aba0.toInt())
        drawRing(canvas, 235f, 219f, 0xff343334.toInt())
        drawRing(canvas, 219f, 216f, 0xffc4b5a0.toInt())
        drawRing(canvas, 216f, 181f, 0xffece6dc.toInt())

        for ((index, number) in RouletteRules.wheel.withIndex()) {
            val angle = RouletteRim.center(index, angleOffset)
            val start = maxOf(RouletteRim.START, angle - RouletteRim.POCKET_WIDTH / 2f + 0.26f)
            val end = minOf(RouletteRim.END, angle + RouletteRim.POCKET_WIDTH / 2f - 0.26f)
            if (end <= start) continue
            val selected = number == landedPocket
            drawRing(canvas, 216f, 182f, RouletteRules.color(number).ink, start, end)
            if (selected) drawRing(canvas, 185f, 182f, Color.WHITE, start, end)
            if (angle !in RouletteRim.START + 3.2f..RouletteRim.END - 3.2f) continue
            canvas.save()
            canvas.rotate(angle + 90f, CX, CY)
            paint.color = Color.WHITE
            canvas.drawText(number.toString(), CX, CY - 199f - (paint.ascent() + paint.descent()) / 2, paint)
            canvas.restore()
        }

        drawRing(canvas, 181f, 178f, 0xffb9a98f.toInt())
        drawRing(canvas, 178f, 167f, 0xff363437.toInt())
        drawRing(canvas, 167f, 165f, 0xffb1aba0.toInt())

        val radians = Math.toRadians(ballAngle.toDouble())
        val x = CX + cos(radians).toFloat() * ballRadius
        val y = CY + sin(radians).toFloat() * ballRadius
        paint.color = 0x70000000
        canvas.drawCircle(x + 1.2f, y + 1.9f, 7.5f, paint)
        paint.color = 0xffe4dfd6.toInt()
        canvas.drawCircle(x, y, 6.5f, paint)
        paint.color = Color.WHITE
        canvas.drawCircle(x - 1.6f, y - 1.6f, 3f, paint)
        canvas.restore()
    }

    private fun drawRing(
        canvas: Canvas,
        outer: Float,
        inner: Float,
        color: Int,
        start: Float = RouletteRim.START,
        end: Float = RouletteRim.END,
    ) {
        outerBounds.set(CX - outer, CY - outer, CX + outer, CY + outer)
        innerBounds.set(CX - inner, CY - inner, CX + inner, CY + inner)
        ringPath.rewind()
        ringPath.arcTo(outerBounds, start, end - start, true)
        ringPath.arcTo(innerBounds, end, start - end, false)
        ringPath.close()
        paint.color = color
        canvas.drawPath(ringPath, paint)
    }

    companion object {
        private const val CX = 142f
        private const val CY = 255f
    }
}
