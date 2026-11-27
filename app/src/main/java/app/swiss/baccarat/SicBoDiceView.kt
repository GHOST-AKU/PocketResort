package app.swiss.baccarat

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.view.View
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.sin
import app.swiss.baccarat.table.Palette

internal class SicBoDiceView(context: Context) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    var dice: SicBoDice? = null
        set(value) {
            field = value
            invalidate()
        }
    var motion: Float? = null
        set(value) {
            field = value
            invalidate()
        }

    init {
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val scale = min(width * .83f / 350f, height * .88f / 104f)
        if (scale <= 0f) return
        canvas.save()
        canvas.translate(width / 2f, height / 2f)
        canvas.scale(scale, scale)
        drawTray(canvas)
        for (index in 0..2) {
            val progress = motion
            val stop = 0.65f + index * 0.12f
            val moving = progress != null && progress < stop
            val phase = if (moving) progress / stop else 1f
            val direction = if (index == 1) -1 else 1
            val restingAngle = (index - 1) * 10f
            val angle = restingAngle + direction * (sin(phase * PI * 5).toFloat() * 32f * (1f - phase))
            val lift = if (moving) -sin(phase * PI).toFloat() * 9f else 0f
            val face = if (moving) ((phase * 27).toInt() * 5 + index * 3) % 6 + 1 else dice?.faces?.get(index)
            canvas.save()
            canvas.translate((index - 1) * 94f, lift)
            canvas.rotate(angle)
            drawDie(canvas, face)
            canvas.restore()
        }
        canvas.restore()
    }

    private fun drawTray(canvas: Canvas) {
        paint.color = Palette.ink
        canvas.drawRoundRect(-171f, -48f, 171f, 48f, 39f, 39f, paint)
        paint.color = 0xff52443a.toInt()
        canvas.drawRoundRect(-166f, -43f, 166f, 43f, 35f, 35f, paint)
        paint.color = 0xff2a2927.toInt()
        canvas.drawRoundRect(-162f, -39f, 162f, 39f, 32f, 32f, paint)

        paint.style = Paint.Style.STROKE
        paint.strokeWidth = .6f
        paint.color = 0xff6a5b51.toInt()
        canvas.drawRoundRect(-155f, -34f, 155f, 34f, 26f, 26f, paint)
        for (x in listOf(-47f, 47f)) {
            canvas.drawLine(x, -31f, x, 31f, paint)
        }
        paint.style = Paint.Style.FILL
        paint.color = 0xffac574e.toInt()
        canvas.drawRoundRect(-149f, -1f, -141f, 1f, 1f, 1f, paint)
        canvas.drawRoundRect(141f, -1f, 149f, 1f, 1f, 1f, paint)
    }

    private fun drawDie(canvas: Canvas, face: Int?) {
        paint.color = 0x70000000
        canvas.drawRoundRect(-27f, -24f, 29f, 31f, 5f, 5f, paint)
        paint.color = 0xffc4b69f.toInt()
        canvas.drawRoundRect(-26f, -22f, 27f, 29f, 5f, 5f, paint)
        paint.color = Palette.card
        canvas.drawRoundRect(-26f, -26f, 26f, 26f, 3f, 3f, paint)
        paint.color = Palette.ink
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 1.15f
        canvas.drawRoundRect(-26f, -26f, 26f, 26f, 3f, 3f, paint)
        paint.style = Paint.Style.FILL
        paint.color = if (face == null || face == 1 || face == 4) Palette.red else Palette.ink
        if (face == null) {
            canvas.drawCircle(0f, 0f, 4f, paint)
            return
        }
        if (face % 2 == 1) canvas.drawCircle(0f, 0f, if (face == 1) 5.3f else 3.55f, paint)
        if (face >= 2) {
            canvas.drawCircle(-12f, -12f, 3.55f, paint)
            canvas.drawCircle(12f, 12f, 3.55f, paint)
        }
        if (face >= 4) {
            canvas.drawCircle(12f, -12f, 3.55f, paint)
            canvas.drawCircle(-12f, 12f, 3.55f, paint)
        }
        if (face == 6) {
            canvas.drawCircle(-12f, 0f, 3.55f, paint)
            canvas.drawCircle(12f, 0f, 3.55f, paint)
        }
    }
}
