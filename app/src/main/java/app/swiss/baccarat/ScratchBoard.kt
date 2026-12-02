package app.swiss.baccarat

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.view.Gravity
import android.view.MotionEvent
import android.widget.LinearLayout
import androidx.appcompat.widget.AppCompatTextView
import app.swiss.baccarat.table.Palette
import kotlin.math.abs
import kotlin.math.ceil

internal class ScratchBoard(
    context: Context,
    private val ticket: ScratchTicket?,
    private val reveal: (Int) -> Unit,
) : LinearLayout(context) {
    private val ui = UiKit(context)
    private val cells = mutableListOf<Tile>()
    private var saved = ticket?.revealed ?: 0
    private var trace = 0
    private var dragging = false
    private var lastX = 0f
    private var lastY = 0f
    private val playable get() = ticket != null && saved != ScratchRules.ALL

    init {
        orientation = VERTICAL
        with(ui) {
            for (rowIndex in 0..2) {
                if (rowIndex != 0) gap(4)
                put(row().apply {
                    repeat(3) { columnIndex ->
                        if (columnIndex != 0) gap(4)
                        val index = rowIndex * 3 + columnIndex
                        val tile = Tile(context).apply {
                            gravity = Gravity.CENTER
                            textSize = 26f
                            setOnClickListener { if (playable && saved and (1 shl index) == 0) reveal(1 shl index) }
                        }
                        cells.add(tile)
                        flex(tile)
                    }
                }, MATCH, 51)
            }
        }
        update(saved)
    }

    fun update(mask: Int) {
        saved = mask
        trace = 0
        render()
    }

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_DOWN && playable && bitAt(event.x, event.y) != 0) {
            dragging = true
            parent.requestDisallowInterceptTouchEvent(true)
            lastX = event.x
            lastY = event.y
            addPoint(lastX, lastY)
            return true
        }
        if (!dragging) return super.dispatchTouchEvent(event)
        when (event.actionMasked) {
            MotionEvent.ACTION_MOVE, MotionEvent.ACTION_UP -> {
                for (index in 0 until event.historySize) addSegment(event.getHistoricalX(index), event.getHistoricalY(index))
                addSegment(event.x, event.y)
                if (event.actionMasked == MotionEvent.ACTION_UP) finishGesture()
            }
            MotionEvent.ACTION_CANCEL -> finishGesture()
        }
        return true
    }

    private fun finishGesture() {
        dragging = false
        parent.requestDisallowInterceptTouchEvent(false)
        val mask = trace
        trace = 0
        if (mask != 0) reveal(mask) else render()
    }

    private fun addSegment(x: Float, y: Float) {
        val step = ui.dp(12).coerceAtLeast(1)
        val points = ceil(maxOf(abs(x - lastX), abs(y - lastY)) / step).toInt().coerceIn(1, 120)
        for (index in 1..points) {
            val fraction = index.toFloat() / points
            addPoint(lastX + (x - lastX) * fraction, lastY + (y - lastY) * fraction)
        }
        lastX = x
        lastY = y
    }

    private fun addPoint(x: Float, y: Float) {
        val bit = bitAt(x, y) and saved.inv()
        if (bit == 0 || trace and bit != 0) return
        trace = trace or bit
        render()
    }

    private fun bitAt(x: Float, y: Float): Int {
        cells.forEachIndexed { index, tile ->
            val row = tile.parent as LinearLayout
            val left = row.left + tile.left
            val top = row.top + tile.top
            if (x >= left && x < left + tile.width && y >= top && y < top + tile.height) return 1 shl index
        }
        return 0
    }

    private fun render() {
        val mask = saved or trace
        cells.forEachIndexed { index, tile ->
            val open = mask and (1 shl index) != 0
            val symbol = if (open) ticket?.faces?.get(index) else null
            val match = symbol != null && symbol == ticket?.target
            tile.covered = !open
            tile.text = symbol?.face ?: "·"
            tile.setBackgroundColor(if (match) Palette.red else if (open) Palette.card else FOIL)
            tile.setTextColor(if (match) Palette.card else Palette.ink)
            tile.isClickable = ticket != null && !open
            tile.isFocusable = tile.isClickable
            tile.importantForAccessibility = if (ticket == null) IMPORTANT_FOR_ACCESSIBILITY_NO else IMPORTANT_FOR_ACCESSIBILITY_YES
            tile.contentDescription = when {
                symbol == null -> "刮开第 ${index + 1} 格"
                match -> "第 ${index + 1} 格，${symbol.title}，命中"
                else -> "第 ${index + 1} 格，${symbol.title}"
            }
            tile.invalidate()
        }
    }

    private class Tile(context: Context) : AppCompatTextView(context) {
        var covered = true
        private val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x306d513e
            strokeWidth = resources.displayMetrics.density
        }

        override fun onDraw(canvas: Canvas) {
            if (covered) {
                val step = (height / 5).coerceAtLeast(4)
                for (x in -height until width step step) {
                    canvas.drawLine(x.toFloat(), height.toFloat(), (x + height).toFloat(), 0f, ink)
                }
            }
            super.onDraw(canvas)
        }
    }

    private companion object {
        val FOIL = 0xffdcc49d.toInt()
    }
}
