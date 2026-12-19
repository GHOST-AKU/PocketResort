package app.swiss.baccarat

import android.content.Context
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.view.View
import app.swiss.baccarat.table.Palette
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

internal fun ScratchKind.ticketInk() = when (this) {
    ScratchKind.STARS -> 0xff352c61.toInt()
    ScratchKind.SUM -> 0xff165073.toInt()
    ScratchKind.EXPRESS -> 0xff8c321d.toInt()
    ScratchKind.ROOM -> 0xff674626.toInt()
    ScratchKind.TREASURE -> 0xff21564d.toInt()
    else -> Palette.red
}

internal class TicketPerforation(context: Context, private val paper: Int = Palette.paper) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val density = resources.displayMetrics.density
    private val dash = DashPathEffect(floatArrayOf(4 * density, 4 * density), 0f)

    init {
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    override fun onDraw(canvas: Canvas) {
        val axis = height / 2f
        paint.color = Palette.line
        paint.strokeWidth = density
        paint.pathEffect = dash
        canvas.drawLine(8 * density, axis, width - 8 * density, axis, paint)
        paint.pathEffect = null
        paint.color = paper
        canvas.drawCircle(0f, axis, axis, paint)
        canvas.drawCircle(width.toFloat(), axis, axis, paint)
    }
}

internal data class TreasureStop(val x: Float, val y: Float)

internal fun ScratchRoute.stops(): List<TreasureStop> = when (this) {
    ScratchRoute.REEF -> listOf(TreasureStop(.17f, .67f), TreasureStop(.36f, .31f),
        TreasureStop(.62f, .61f), TreasureStop(.83f, .32f))
    ScratchRoute.LIGHTHOUSE -> listOf(TreasureStop(.17f, .32f), TreasureStop(.39f, .69f),
        TreasureStop(.60f, .29f), TreasureStop(.83f, .58f))
    ScratchRoute.PALMS -> listOf(TreasureStop(.17f, .65f), TreasureStop(.40f, .65f),
        TreasureStop(.60f, .30f), TreasureStop(.83f, .47f))
}

internal class LotteryTicketArt(
    context: Context,
    private val kind: ScratchKind,
    private val route: ScratchRoute = ScratchRoute.REEF,
    private val chart: Boolean = false,
) : View(context) {
    // The background follows the ticket bounds. Printed motifs keep their aspect ratio.
    private val aspectCorrection get() = width * 128f / (height * 320f)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private val shore = Path()
    private val routeDash = DashPathEffect(floatArrayOf(4f, 4f), 0f)

    init {
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    override fun onDraw(canvas: Canvas) {
        if (width == 0 || height == 0) return
        canvas.save()
        canvas.scale(width / 320f, height / 128f)
        when (kind) {
            ScratchKind.STARS -> constellation(canvas)
            ScratchKind.SUM -> summit(canvas)
            ScratchKind.EXPRESS -> express(canvas)
            ScratchKind.ROOM -> hotel(canvas)
            ScratchKind.TREASURE -> island(canvas)
            else -> stamps(canvas)
        }
        canvas.restore()
    }

    private fun constellation(canvas: Canvas) {
        canvas.drawColor(kind.ticketInk())
        outline(0x45fffbdf, 1f)
        repeat(13) { canvas.drawLine(it * 30f, 0f, it * 30f - 50f, 128f, paint) }
        outline(0xffd4caff.toInt(), 2f)
        canvas.drawLines(floatArrayOf(0f,92f,74f,42f, 74f,42f,158f,73f,
            158f,73f,238f,30f, 238f,30f,320f,87f), paint)
        for ((x,y) in listOf(74f to 42f,158f to 73f,238f to 30f,38f to 106f,280f to 97f)) {
            canvas.save()
            canvas.translate(x,y)
            canvas.scale(1f,aspectCorrection.coerceAtMost(1.3f))
            val size = if (x == 158f) 35f else 12f
            filled(if (size > 20) 0xffffd26c.toInt() else Palette.card)
            star(canvas,0f,0f,size,size*.38f)
            canvas.restore()
        }
    }

    private fun summit(canvas: Canvas) {
        canvas.drawColor(0xffacd5de.toInt())
        filled(Palette.red)
        canvas.save()
        canvas.translate(218f,38f)
        canvas.scale(1f,aspectCorrection)
        canvas.drawCircle(0f,0f,27f,paint)
        canvas.restore()
        for ((x,y) in listOf(47f to 45f,255f to 53f,145f to 10f)) {
            path.rewind()
            path.moveTo(x - 125,128f)
            path.lineTo(x,y)
            path.lineTo(x + 114,128f)
            path.close()
            filled(if (y == 10f) kind.ticketInk() else 0xff477795.toInt())
            canvas.drawPath(path,paint)
            canvas.save()
            canvas.clipPath(path)
            filled(0x55041a30)
            canvas.drawRect(x,y,320f,128f,paint)
            path.rewind()
            path.moveTo(x-100,y+43)
            path.lineTo(x-14,y+28)
            path.lineTo(x,y+47)
            path.lineTo(x+15,y+25)
            path.lineTo(x+95,y+55)
            path.lineTo(x,y-20)
            path.close()
            filled(0xfffff9e9.toInt())
            canvas.drawPath(path,paint)
            canvas.restore()
        }
    }

    private fun express(canvas: Canvas) {
        canvas.drawColor(0xffecad53.toInt())
        filled(kind.ticketInk())
        for (i in 0..4) canvas.drawRect(0f,18f+i*18,190f-i*21,22f+i*18,paint)
        canvas.drawRect(0f,105f,320f,112f,paint)
        filled(0xfffff6df.toInt())
        path.rewind()
        path.moveTo(25f,34f)
        path.lineTo(186f,34f)
        path.cubicTo(246f,34f,303f,78f,304f,93f)
        path.lineTo(25f,93f)
        path.close()
        canvas.drawPath(path,paint)
        canvas.save()
        canvas.clipPath(path)
        filled(0xff202832.toInt())
        for (i in 0..4) canvas.drawRect(35f+i*33,47f,59f+i*33,66f,paint)
        canvas.drawRect(202f,44f,300f,66f,paint)
        filled(Palette.red)
        canvas.drawRect(0f,77f,320f,87f,paint)
        canvas.restore()
    }

    private fun stamps(canvas: Canvas) {
        canvas.drawColor(Palette.red)
        outline(0x35fff6e8, 1f)
        for (x in -128..320 step 9) canvas.drawLine(x.toFloat(), 128f, x + 128f, 0f, paint)
        if (aspectCorrection < .64f) {
            stamp(canvas, 92f, 39f, -13f)
            stamp(canvas, 223f, 40f, 9f)
            stamp(canvas, 160f, 90f, -8f)
        } else {
            stamp(canvas, 79f, 67f, -13f)
            stamp(canvas, 160f, 60f, 9f)
            stamp(canvas, 241f, 67f, -12f)
        }
    }

    private fun stamp(canvas: Canvas, x: Float, y: Float, rotation: Float) {
        canvas.save()
        canvas.translate(x, y)
        val size = if (aspectCorrection < .64f) 1.53f else minOf(1.12f, 1.4f / aspectCorrection)
        canvas.scale(size, size * aspectCorrection)
        canvas.rotate(rotation)
        filled(Palette.onRed)
        canvas.drawRoundRect(-31f, -31f, 31f, 31f, 5f, 5f, paint)
        outline(Palette.red, 1.3f)
        canvas.drawRoundRect(-26f, -26f, 26f, 26f, 3f, 3f, paint)
        canvas.drawCircle(0f, 0f, 21f, paint)
        filled(Palette.red)
        star(canvas, 0f, 0f, 16f, 7f)
        canvas.restore()
    }

    private fun hotel(canvas: Canvas) {
        canvas.drawColor(0xffe8d6b3.toInt())
        val ink = ScratchKind.ROOM.ticketInk()
        outline(0x45674626, 1f)
        for (y in 4..128 step 8) canvas.drawLine(0f, y.toFloat(), 320f, y.toFloat(), paint)
        for (x in listOf(24f, 96f, 168f, 240f)) {
            filled(0xffcbb18a.toInt())
            canvas.drawRoundRect(x, 13f, x + 56f, 123f, 26f, 26f, paint)
            outline(ink, 1.6f)
            canvas.drawRoundRect(x + 4, 18f, x + 52, 120f, 23f, 23f, paint)
            canvas.drawLine(x + 9f, 99f, x + 47f, 99f, paint)
        }
        canvas.save()
        canvas.translate(163f, 63f)
        val scale = minOf(1.85f, 1.4f / aspectCorrection)
        canvas.scale(scale, scale * aspectCorrection)
        canvas.rotate(-18f)
        filled(ink)
        canvas.drawRoundRect(-62f, -22f, 60f, 24f, 4f, 4f, paint)
        outline(0xffe8d6b3.toInt(), 2f)
        canvas.drawRoundRect(-57f, -17f, 55f, 19f, 3f, 3f, paint)
        filled(Palette.card)
        canvas.drawCircle(-24f, 0f, 14f, paint)
        canvas.drawRect(-23f, -4f, 37f, 4f, paint)
        canvas.drawRect(21f, 1f, 27f, 10f, paint)
        canvas.drawRect(31f, 1f, 37f, 7f, paint)
        filled(ink)
        canvas.drawCircle(-26f, 0f, 5f, paint)
        canvas.restore()
    }

    private fun island(canvas: Canvas) {
        val ink = ScratchKind.TREASURE.ticketInk()
        canvas.drawColor(if (chart) 0xffe6ece0.toInt() else ink)
        val coastline = if (chart) 0x4a21564d else 0x52e6ece0
        outline(coastline, .8f)
        for (x in 16..320 step 24) canvas.drawLine(x.toFloat(), 0f, x.toFloat(), 128f, paint)
        for (y in 16..128 step 16) canvas.drawLine(0f, y.toFloat(), 320f, y.toFloat(), paint)
        val shift = route.ordinal * 7f
        shore.rewind()
        shore.moveTo(-20f, 79f)
        shore.cubicTo(49f, 57f - shift, 8f, 16f, 63f, 12f)
        shore.cubicTo(106f, -8f, 129f, 28f + shift, 162f, 20f)
        shore.cubicTo(220f, 15f, 220f, 82f, 267f, 87f - shift)
        shore.cubicTo(299f, 90f, 287f, 117f, 340f, 138f)
        shore.lineTo(-20f, 138f)
        shore.close()
        filled(if (chart) 0xffc7d7c4.toInt() else 0xffe2d5ae.toInt())
        canvas.drawPath(shore, paint)
        outline(ink, 1.3f)
        canvas.drawPath(shore, paint)
        val stops = route.stops()
        path.rewind()
        path.moveTo(stops.first().x * 320f, stops.first().y * 128f)
        stops.drop(1).forEach { path.lineTo(it.x * 320f, it.y * 128f) }
        outline(if (chart) ink else Palette.red, 2.2f)
        paint.pathEffect = routeDash
        canvas.drawPath(path, paint)
        paint.pathEffect = null
        if (!chart) {
            stops.forEach {
                canvas.save()
                canvas.translate(it.x * 320f, it.y * 128f)
                canvas.scale(1f, aspectCorrection)
                filled(Palette.card)
                canvas.drawCircle(0f, 0f, 7f, paint)
                outline(Palette.red, 1.7f)
                canvas.drawCircle(0f, 0f, 6f, paint)
                canvas.restore()
            }
        }
        filled(if (chart) ink else Palette.card)
        canvas.translate(289f, 21f)
        canvas.scale(1f, aspectCorrection)
        star(canvas, 0f, 0f, 13f, 4f, points = 4)
        outline(if (chart) ink else Palette.card, .8f)
        canvas.drawCircle(0f, 0f, 10f, paint)
    }

    private fun star(canvas: Canvas, x: Float, y: Float, outer: Float, inner: Float, points: Int = 5) {
        path.rewind()
        repeat(points * 2) { index ->
            val angle = (index * PI / points - PI / 2).toFloat()
            val radius = if (index % 2 == 0) outer else inner
            val px = x + radius * cos(angle)
            val py = y + radius * sin(angle)
            if (index == 0) path.moveTo(px, py) else path.lineTo(px, py)
        }
        path.close()
        canvas.drawPath(path, paint)
    }

    private fun outline(color: Int, width: Float) {
        paint.color = color
        paint.strokeWidth = width
        paint.style = Paint.Style.STROKE
    }

    private fun filled(color: Int) {
        paint.color = color
        paint.style = Paint.Style.FILL
    }
}

internal fun Canvas.ticketOutline(paint: Paint, rect: RectF, color: Int, density: Float) {
    paint.color = color
    paint.style = Paint.Style.STROKE
    paint.strokeWidth = density
    drawRoundRect(rect, 3 * density, 3 * density, paint)
    paint.style = Paint.Style.FILL
}
