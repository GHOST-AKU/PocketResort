package app.swiss.baccarat

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.os.SystemClock
import android.view.Gravity
import android.widget.FrameLayout
import android.widget.ImageView
import kotlin.math.roundToInt

internal class FloorScene(
    context: Context, ui: UiKit, private val floor: HotelFloor, private val motion: Boolean,
    val signs: Boolean, visit: (Zone) -> Unit
) : FrameLayout(context) {
    private val targets = floor.stops
    private val paint = Paint()
    private val staff = context.getDrawable(R.drawable.hotel_staff)!!.mutate().apply {
        isFilterBitmap = false
    }
    private val backdrop = ImageView(context).apply {
        setImageResource(floor.art)
        drawable.isFilterBitmap = false
        scaleType = ImageView.ScaleType.FIT_XY
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    init {
        addView(backdrop)
        with(ui) {
            targets.forEach { spot ->
                val lift = spot.action == HotelAction.LIFT
                addView(FrameLayout(context).apply {
                    press({ visit(spot) }, spot.title, light = true)
                    if (signs || lift) {
                        val tag = text(spot.title, if (lift) 12f else 13f,
                            if (lift) SLATE else Color.WHITE, true, gravity = Gravity.CENTER).apply {
                            pad(7, 3)
                            setBackgroundColor(if (lift) SIGNAL else 0xf51b1b32.toInt())
                            importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
                        }
                        addView(tag, LayoutParams(WRAP, WRAP, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL).apply {
                            bottomMargin = dp(6)
                        })
                    }
                })
            }
        }
    }

    override fun onMeasure(wSpec: Int, hSpec: Int) {
        val w = MeasureSpec.getSize(wSpec)
        val h = (w * 352f / 384f).roundToInt()
        setMeasuredDimension(w, h)
        backdrop.measure(exact(w), exact(h))
        targets.forEachIndexed { i, spot ->
            getChildAt(i + 1).measure(exact(w * spot.width / 384), exact(h * (spot.above + spot.below) / 352))
        }
    }

    private fun exact(size: Int) = MeasureSpec.makeMeasureSpec(size, MeasureSpec.EXACTLY)

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        backdrop.layout(0,0,width,height)
        targets.forEachIndexed { i, spot ->
            val x = (spot.x - spot.width / 2) * width / 384
            val y = (spot.y - spot.above) * height / 352
            getChildAt(i+1).apply { layout(x,y,x+measuredWidth,y+measuredHeight) }
        }
    }

    override fun dispatchDraw(canvas: Canvas) {
        super.dispatchDraw(canvas)
        if (!motion || !isShown) return
        val clock = SystemClock.uptimeMillis()
        canvas.save()
        canvas.scale(width / 384f,height / 352f)
        if (floor == HotelFloor.LOBBY) {
            val tick = (clock / 130 % 96).toInt()
            val y = 235 + kotlin.math.abs(48-tick)
            val x = 192 + (11 * kotlin.math.sin(tick * kotlin.math.PI / 48)).roundToInt()
            val step = (tick % 2)
            staff.setBounds(x-11,y-31-step,x+13,y+3-step)
            staff.draw(canvas)
            paint.color = Color.WHITE
            for (i in 0..7) {
                val dx = if (i%2 == 0) 1 else -1
                val phase = (tick + i*5) % 13
                val px = 192f + dx * (phase*2 + i)
                val py = 149f + phase*phase*.22f + i*3
                canvas.drawRect(px,py,px+2,py+2,paint)
            }
        } else {
            paint.color = SIGNAL
            val x = 192f
            val y = 289f - (clock / 190 % 4).toFloat()
            paint.strokeWidth = 2f
            canvas.drawLine(x-5,y,x,y+4,paint)
            canvas.drawLine(x,y+4,x+5,y,paint)
        }
        canvas.restore()
        postInvalidateDelayed(125)
    }
}
