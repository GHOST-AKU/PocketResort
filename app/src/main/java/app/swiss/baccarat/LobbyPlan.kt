package app.swiss.baccarat

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import android.view.Gravity
import android.widget.FrameLayout

/** Ground floor. Plan, doorways and native touch targets use a shared 360 x 256 grid. */
internal class LobbyPlan(
    context: Context, ui: UiKit, member: () -> Unit, rewards: () -> Unit,
    lift: () -> Unit, map: () -> Unit
) : FrameLayout(context) {
    private val pen = Paint(Paint.ANTI_ALIAS_FLAG)
    private val outline = Path().apply {
        moveTo(18f, 60f)
        lineTo(102f, 60f)
        lineTo(122f, 40f)
        lineTo(238f, 40f)
        lineTo(258f, 60f)
        lineTo(342f, 60f)
        lineTo(342f, 193f)
        lineTo(256f, 193f)
        lineTo(232f, 217f)
        lineTo(128f, 217f)
        lineTo(104f, 193f)
        lineTo(18f, 193f)
        close()
    }
    private val mono = Typeface.create("monospace", Typeface.BOLD)
    private val stations = listOf(
        Station(24, 66, "会员前台", "CLUB", member),
        Station(244, 66, "贵宾礼遇", "REWARDS", rewards),
        Station(24, 133, "电梯厅", "LIFT", lift),
        Station(244, 133, "园区地图", "MAP", map)
    )
    private class Station(val x: Int, val y: Int, val name: String, val code: String, val visit: () -> Unit)

    init {
        setBackgroundColor(SLATE)
        with(ui) {
            stations.forEach { spot ->
                addView(column().apply {
                    gravity = Gravity.CENTER
                    press(spot.visit, "${spot.name}，一层", 0xff393d56.toInt())
                    put(text(spot.name, 14f, PAPER, true, gravity = Gravity.CENTER))
                    gap(3)
                    put(label(spot.code + "  ↗", 9f, SIGNAL), WRAP)
                })
            }
        }
    }

    override fun onMeasure(widthSpec: Int, heightSpec: Int) {
        super.onMeasure(widthSpec, heightSpec)
        for (i in stations.indices) {
            getChildAt(i).measure(MeasureSpec.makeMeasureSpec(measuredWidth * 92 / 360, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(measuredHeight * 54 / 256, MeasureSpec.EXACTLY))
        }
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        stations.forEachIndexed { i, spot ->
            val x = spot.x * width / 360
            val y = spot.y * height / 256
            getChildAt(i).apply { layout(x, y, x + measuredWidth, y + measuredHeight) }
        }
    }

    override fun onDraw(canvas: Canvas) = with(canvas) {
        save()
        scale(this@LobbyPlan.width / 360f, this@LobbyPlan.height / 256f)
        pen.color = 0xff484b60.toInt()
        pen.strokeWidth = 1f
        for (x in 0..30) for (y in 0..21) drawPoint(x*12f, y*12f, pen)
        pen.style = Paint.Style.FILL
        pen.color = 0xff2a3046.toInt()
        drawPath(outline, pen)
        pen.color = 0xff364057.toInt()
        for (i in 0..6) {
            drawLine(132f+16*i, 54f, 132f+16*i, 201f, pen)
            drawLine(124f, 78f+16*i, 236f, 78f+16*i, pen)
        }
        pen.color = PAPER
        pen.textSize = 11f
        pen.typeface = mono
        pen.textAlign = Paint.Align.LEFT
        drawText("01F   /   GRAND LOBBY", 16f, 24f, pen)
        pen.color = SIGNAL
        pen.textAlign = Paint.Align.RIGHT
        drawText("N ↑", 340f, 24f, pen)
        pen.style = Paint.Style.STROKE
        pen.strokeWidth = 2f
        pen.color = PAPER
        drawPath(outline, pen)
        for (side in 0..1) {
            save()
            if (side == 1) scale(-1f, 1f, 180f, 128f)
            pen.color = PAPER
            drawLine(18f, 126f, 122f, 126f, pen)
            for (y in 60..127 step 67) {
                drawLine(122f, y.toFloat(), 122f, y+21f, pen)
                drawLine(122f, y+46f, 122f, y+66f, pen)
                pen.color = SIGNAL
                drawLine(122f, y+21f, 112f, y+21f, pen)
                drawLine(122f, y+46f, 112f, y+46f, pen)
                pen.color = PAPER
            }
            for (y in 67..187 step 40) drawRect(137f, y.toFloat(), 141f, y+4f, pen)
            pen.color = SIGNAL
            drawLine(150f, 217f, 166f, 217f, pen)
            restore()
        }
        pen.strokeWidth = 1f
        pen.color = 0xff567085.toInt()
        for (i in 0..35) {
            rotate(10f, 180f, 126f)
            drawLine(180f, 89f, 180f, 94f, pen)
        }
        pen.style = Paint.Style.FILL
        pen.color = 0xff244863.toInt()
        drawCircle(180f, 126f, 24f, pen)
        pen.style = Paint.Style.STROKE
        pen.color = 0xff89c4d9.toInt()
        for (radius in 20..30 step 5) drawCircle(180f, 126f, radius.toFloat(), pen)
        for (i in 0..7) {
            rotate(45f, 180f, 126f)
            drawLine(180f, 112f, 180f, 117f, pen)
        }
        pen.style = Paint.Style.FILL
        pen.textAlign = Paint.Align.CENTER
        pen.color = SIGNAL
        drawCircle(180f,126f,4f,pen)
        drawText("ATRIUM", 180f, 80f, pen)
        pen.color = SLATE
        drawRect(166f,215f,194f,219f,pen)
        pen.color = SIGNAL
        for (i in 0..4) drawRect(179f, 164f+i*7, 181f, 168f+i*7, pen)
        drawCircle(180f,204f,6f,pen)
        drawText("▲  ENTRY",180f,240f,pen)
        restore()
    }
}
