package app.swiss.baccarat

import android.content.Context
import android.graphics.*
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import kotlin.math.*

/** One small render node. Both rendering and touch use the same inverse transform,
 * including the occlusion line as the head emerges behind a ledge. */
internal class CatSprite(context: Context, private val stage: CatLayer) : View(context) {
    private val profile = ResortPreferences(context)
    private val description = "${profile.catName}，度假村的${profile.coat.title}猫。"
    private val atlas by lazy { BitmapFactory.decodeResource(resources, profile.coat.atlas) }
    private val brush = Paint().apply { isFilterBitmap = false }
    private val cell = Rect()
    private val tile = Rect(0, 0, 88, 88)
    private val clip = RectF()
    private val slop = ViewConfiguration.get(context).scaledTouchSlop
    private var pointer = -1
    private var downX = 0f
    private var downY = 0f
    private var stroke = false
    private var current: CatFrame? = null
    private var responds = true
    private var unit = 1f
    private var invisibleRows = 0f
    private var lift = false
    private val handleHold = Runnable {
        if (pointer >= 0 && !stroke && stage.hold(downX, downY)) lift = true
    }

    init {
        visibility = INVISIBLE
        contentDescription = "${description}轻触摸摸它"
        isClickable = true
        isFocusable = true
    }

    fun show(frame: CatFrame, space: CatSpace, moving: Boolean) {
        if (frame == current && visibility == VISIBLE && unit == space.scale && clip.left == space.left &&
            clip.top == space.top && clip.right == space.right && clip.bottom == space.bottom && responds == moving) return
        visibility = VISIBLE
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES
        responds = moving
        isClickable = moving
        contentDescription = if (moving) "${description}轻触摸摸它" else "${description}动画已暂停"
        current = frame
        unit = space.scale
        val size = ceil(88 * unit).toInt()
        if (layoutParams.width != size) {
            layoutParams = layoutParams.apply { width = size; height = size }
        }
        clip.set(space.left, space.top, space.right, space.bottom)
        translationX = (frame.x - 44 * unit).roundToInt().toFloat()
        translationY = (frame.y - 60 * unit).roundToInt().toFloat()
        val index = frame.pose.cell + frame.index
        cell.set(0, 0, 88, 88)
        cell.offset((index % 16)*88, (index / 16)*88)
        invisibleRows = (1f - frame.reveal) * 40f
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val f = current ?: return
        canvas.save()
        canvas.clipRect(clip.left - x, clip.top - y, clip.right - x, clip.bottom - y)
        canvas.scale(unit, unit)
        val liftOff = ((f.ground - f.y) / unit).coerceAtLeast(0f)
        val shadow = (21 - liftOff * .30f).coerceAtLeast(6f) + f.impulse * 5
        if (f.pose != CatPose.LIFT) {
            brush.color = 0x4925162b
            brush.alpha = (74 * f.reveal / (1f + liftOff / 12f)).toInt()
            canvas.drawOval(44-shadow, 58+liftOff, 44+shadow, 63+liftOff, brush)
        }
        if (f.leftward) { canvas.translate(88f, 0f); canvas.scale(-1f, 1f) }
        if (invisibleRows > 0) {
            canvas.clipRect(0f, 0f, 88f, 62f)
            canvas.translate(0f, invisibleRows)
        }
        brush.color = Color.WHITE
        canvas.drawBitmap(atlas, cell, tile, brush)
        if (f.pose == CatPose.GIFT || f.pose == CatPose.CARRY || f.pose == CatPose.TOUCH || f.pose == CatPose.SMILE) {
            val radius = intArrayOf(0, 1, 2, 3, 2, 1, 0, 0)[f.index % 8]
            if (radius > 0) {
                val sx = if (f.pose == CatPose.CARRY) 78f else 68f
                val sy = 24f - f.index
                brush.color = 0xffffc229.toInt()
                canvas.drawRect(sx-radius, sy, sx+radius+1, sy+1, brush)
                canvas.drawRect(sx, sy-radius-1, sx+1, sy+radius+2, brush)
                brush.color = Color.WHITE
                canvas.drawRect(sx, sy, sx+1, sy+1, brush)
            }
        }
        canvas.restore()
    }

    internal fun hit(localX: Float, localY: Float): Boolean {
        if (!isShown || !clip.contains(localX + x, localY + y)) return false
        val f = current ?: return false
        val at = floor(localX / unit).toInt()
        val row = floor(localY / unit - invisibleRows).toInt()
        if (at !in 0..87 || row !in 0..87 || (invisibleRows > 0 && localY > 62 * unit)) return false
        return atlas.getPixel(cell.left + if (f.leftward) 87-at else at, cell.top + row) ushr 24 != 0
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val px = event.x + x
        val py = event.y + y
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                if (!stage.interactive || !hit(event.x, event.y)) return false
                pointer = event.getPointerId(0)
                downX = px
                downY = py
                stroke = false
                postDelayed(handleHold, 315)
            }
            MotionEvent.ACTION_MOVE -> if (pointer == event.getPointerId(0)) {
                if (lift) stage.carry(px, py)
                else if (!stroke && hypot(px-downX, py-downY) > slop) {
                    removeCallbacks(handleHold)
                    stroke = true
                    stage.stroke()
                }
            }
            MotionEvent.ACTION_UP -> {
                if (pointer >= 0 && !lift && !stroke) performClick()
                cancelTouch()
            }
            MotionEvent.ACTION_POINTER_DOWN, MotionEvent.ACTION_CANCEL -> cancelTouch()
        }
        return true
    }

    override fun performClick(): Boolean {
        super.performClick()
        stage.pat()
        return true
    }

    fun cancelTouch() {
        pointer = -1
        removeCallbacks(handleHold)
        if (lift) stage.release()
        lift = false
    }
}
