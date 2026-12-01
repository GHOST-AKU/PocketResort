package app.swiss.baccarat.table

import app.swiss.baccarat.*

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.widget.FrameLayout
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.min

internal object Palette {
    val paper = Color.rgb(246, 243, 236)
    val card = Color.rgb(255, 253, 248)
    val panel = Color.rgb(240, 235, 225)
    val ink = Color.rgb(25, 25, 24)
    val muted = Color.rgb(97, 94, 86)
    val line = Color.rgb(191, 184, 171)
    val grid = Color.rgb(221, 215, 205)
    val red = Color.rgb(190, 38, 34)
    val blue = Color.rgb(31, 87, 154)
    val green = Color.rgb(37, 103, 71)
    val onRed = Color.rgb(255, 231, 222)
    val road = Color.rgb(249, 247, 241)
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

internal class CardView(
    context: Context,
    private val card: Card?,
    private val emphasized: Boolean = false,
) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    init {
        if (card != null) contentDescription = card.symbol + card.label
        else importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    override fun onDraw(canvas: Canvas) {
        val scale = min(width / 80f, height / 112f)
        if (scale <= 0f) return
        canvas.save()
        canvas.translate((width - 80 * scale) / 2, (height - 112 * scale) / 2)
        canvas.scale(scale, scale)
        paint.style = Paint.Style.FILL
        paint.color = 0x16000000
        canvas.drawRoundRect(2f, 3f, 79f, 111f, 5f, 5f, paint)
        paint.color = Palette.card
        canvas.drawRoundRect(1f, 1f, 78f, 108f, 4.5f, 4.5f, paint)
        paint.strokeWidth = if (emphasized) 1.6f else 1.1f
        paint.style = Paint.Style.STROKE
        paint.color = if (emphasized) Palette.red else Palette.ink
        canvas.drawRoundRect(1f, 1f, 78f, 108f, 4.5f, 4.5f, paint)
        paint.style = Paint.Style.FILL
        if (card == null) drawBack(canvas) else drawFace(canvas, card)
        canvas.restore()
    }

    private fun drawBack(canvas: Canvas) {
        val inner = RectF(6.5f, 6.5f, 72.5f, 102.5f)
        paint.color = Palette.red
        canvas.drawRect(inner, paint)
        canvas.save()
        canvas.clipRect(inner)
        paint.color = 0x70FFF4E3
        paint.strokeWidth = 0.5f
        for (offset in -96..72 step 6) {
            val x = offset.toFloat()
            canvas.drawLine(x, 6f, x + 96f, 103f, paint)
            canvas.drawLine(x + 96f, 6f, x, 103f, paint)
        }
        paint.color = 0xff9f231e.toInt()
        val diamond = Path().apply {
            moveTo(39.5f, 36f)
            lineTo(58f, 54.5f)
            lineTo(39.5f, 73f)
            lineTo(21f, 54.5f)
            close()
        }
        canvas.drawPath(diamond, paint)
        paint.style = Paint.Style.STROKE
        paint.color = Palette.card
        paint.strokeWidth = 0.85f
        canvas.drawPath(diamond, paint)
        paint.style = Paint.Style.FILL
        val innerDiamond = Path().apply {
            moveTo(39.5f, 45.5f)
            lineTo(48.5f, 54.5f)
            lineTo(39.5f, 63.5f)
            lineTo(30.5f, 54.5f)
            close()
        }
        canvas.drawPath(innerDiamond, paint)
        canvas.restore()
    }

    private fun drawFace(canvas: Canvas, card: Card) {
        paint.color = if (card.isRed) Palette.red else Palette.ink
        faceCorner(canvas, card)
        canvas.save()
        canvas.rotate(180f, 39.5f, 54.5f)
        faceCorner(canvas, card)
        canvas.restore()

        paint.textAlign = Paint.Align.CENTER
        paint.typeface = Typeface.DEFAULT
        paint.textSize = 41f
        val metrics = paint.fontMetrics
        canvas.drawText(card.symbol, 39.5f, 54.5f - (metrics.ascent + metrics.descent) / 2, paint)
    }

    private fun faceCorner(canvas: Canvas, card: Card) {
        paint.textAlign = Paint.Align.CENTER
        paint.typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD)
        paint.textSize = 19f
        canvas.drawText(card.label, 15.6f, 24f, paint)
        paint.typeface = Typeface.DEFAULT
        paint.textSize = 12f
        canvas.drawText(card.symbol, 15.6f, 36f, paint)
    }
}

internal enum class RoadStyle { BIG, EYE, SMALL, COCKROACH }

internal class RoadGridView(
    context: Context,
    private val marks: List<RoadMark>,
    private val style: RoadStyle,
) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun onDraw(canvas: Canvas) {
        if (height <= Roads.ROWS || width <= 1) return
        val cellHeight = (height - 1f) / Roads.ROWS
        val columns = maxOf(1, floor(width / cellHeight).toInt())
        val cellWidth = (width - 1f) / columns
        val latestColumn = marks.lastOrNull()?.column ?: 0
        val furthestColumn = marks.maxOfOrNull { it.column } ?: 0
        val visibleFrom = (furthestColumn - columns + 1).coerceIn(0, latestColumn)
        val radius = min(cellHeight, cellWidth) * 0.34f

        canvas.drawColor(Palette.road)
        paint.strokeWidth = 1f
        paint.color = Palette.grid
        for (col in 0..columns) {
            val x = 0.5f + cellWidth * col
            canvas.drawLine(x, 0f, x, height.toFloat(), paint)
        }
        for (row in 0..Roads.ROWS) {
            val y = 0.5f + cellHeight * row
            canvas.drawLine(0f, y, width.toFloat(), y, paint)
        }

        for (mark in marks) {
            if (mark.column !in visibleFrom until visibleFrom + columns) continue
            val x = 0.5f + (mark.column - visibleFrom + 0.5f) * cellWidth
            val y = 0.5f + (mark.row + 0.5f) * cellHeight
            paint.color = if (mark.color == Outcome.BANKER) Palette.red else Palette.blue
            paint.strokeWidth = maxOf(1.25f, radius * 0.28f)
            paint.strokeCap = Paint.Cap.ROUND
            paint.style = Paint.Style.STROKE
            if (mark.color != Outcome.TIE) {
                when (style) {
                    RoadStyle.BIG, RoadStyle.EYE -> canvas.drawCircle(x, y, radius, paint)
                    RoadStyle.SMALL -> {
                        paint.style = Paint.Style.FILL
                        canvas.drawCircle(x, y, radius * 0.77f, paint)
                    }
                    RoadStyle.COCKROACH -> canvas.drawLine(x - radius, y + radius, x + radius, y - radius, paint)
                }
            }
            if (mark.playerPair || mark.bankerPair) {
                paint.style = Paint.Style.FILL
                if (mark.bankerPair) {
                    paint.color = Palette.red
                    canvas.drawCircle(x - radius, y - radius, radius * 0.43f, paint)
                }
                if (mark.playerPair) {
                    paint.color = Palette.blue
                    canvas.drawCircle(x + radius, y + radius, radius * 0.43f, paint)
                }
            }
            if (mark.ties > 0) {
                paint.color = Palette.green
                canvas.drawLine(x - radius, y + radius * 0.75f, x + radius, y - radius * 0.75f, paint)
                if (mark.ties > 1) {
                    paint.style = Paint.Style.FILL
                    paint.typeface = Typeface.MONOSPACE
                    paint.textAlign = Paint.Align.CENTER
                    paint.textSize = cellHeight * 0.57f
                    canvas.drawText(mark.ties.toString(), x, y + radius * 0.8f, paint)
                }
            }
        }
        paint.style = Paint.Style.FILL
    }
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
