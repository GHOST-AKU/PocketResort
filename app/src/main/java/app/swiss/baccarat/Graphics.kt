package app.swiss.baccarat

import android.content.Context
import android.graphics.Color
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.widget.FrameLayout
import kotlin.math.abs
import kotlin.math.min

internal object LobbyPalette {
    val paper = Color.rgb(246, 246, 245)
    val card = Color.WHITE
    val panel = Color.rgb(239, 239, 238)
    val ink = Color.rgb(22, 22, 22)
    val muted = Color.rgb(86, 86, 86)
    val line = Color.rgb(185, 185, 184)
    val grid = Color.rgb(223, 223, 222)
    val red = Color.rgb(213, 31, 36)
    val green = Color.rgb(37, 103, 71)
}

internal enum class Glyph(val drawable: Int) {
    SHOE(R.drawable.ic_material_refresh),
    SETTINGS(R.drawable.ic_material_settings),
    PLAY(R.drawable.ic_material_play),
    NEXT(R.drawable.ic_material_next),
    CLEAR(R.drawable.ic_material_clear),
    REPEAT(R.drawable.ic_material_repeat),
    BACK(R.drawable.ic_material_back),
    ARROW(R.drawable.ic_material_next),
    CARDS(R.drawable.ic_material_cards),
    ROAD(R.drawable.ic_material_grid),
    BARS(R.drawable.ic_material_chart),
    LIST(R.drawable.ic_material_list),
    HELP(R.drawable.ic_material_help),
    DRINK(R.drawable.ic_material_local_bar),
}

internal class SwipeFrame(
    context: Context,
    private val onSwipe: (direction: Int) -> Unit,
) : FrameLayout(context) {
    private val slop = ViewConfiguration.get(context).scaledTouchSlop
    private var startX = 0f
    private var startY = 0f
    private var verticalGesture = false

    override fun onInterceptTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> start(event)
            MotionEvent.ACTION_MOVE -> {
                val x = abs(event.x - startX)
                val y = abs(event.y - startY)
                if (y > slop && y > x) verticalGesture = true
                if (!verticalGesture && x > slop && x > y * 1.25f) return true
            }
        }
        return false
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> start(event)
            MotionEvent.ACTION_UP -> {
                val x = event.x - startX
                val y = event.y - startY
                val threshold = min(width * 0.23f, 58 * resources.displayMetrics.density)
                if (!verticalGesture && abs(x) > threshold && abs(x) > abs(y) * 1.25f) {
                    onSwipe(if (x < 0) 1 else -1)
                } else {
                    performClick()
                }
            }
        }
        return true
    }

    override fun performClick(): Boolean = super.performClick()

    private fun start(event: MotionEvent) {
        startX = event.x
        startY = event.y
        verticalGesture = false
    }
}
