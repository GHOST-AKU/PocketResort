package app.swiss.baccarat

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Button
import android.widget.TextView
import app.swiss.baccarat.table.Palette
import kotlin.math.ceil
import kotlin.math.hypot
import kotlin.math.roundToInt

internal class ScratchBoard(
    context: Context,
    private var ticket: ScratchTicket,
    private val onScratch: (String, List<Long>) -> Unit,
) : ViewGroup(context) {
    private val density = resources.displayMetrics.density
    private val brush = 14f * density
    private val slop = ViewConfiguration.get(context).scaledTouchSlop
    private val map = ticket.route?.let { LotteryTicketArt(context, ScratchKind.TREASURE, it, chart = true) }
    private val tiles = ticket.faces.indices.map(::Tile)
    private val bounds = List(tiles.size) { Rect() }
    private val stops = ticket.route?.stops()
    private var stroke = MutableList(tiles.size) { 0L }
    private var activePointer = MotionEvent.INVALID_POINTER_ID
    private var pressedCell = -1
    private var startX = 0f
    private var startY = 0f
    private var previousX = 0f
    private var previousY = 0f
    private var moved = false

    val stroking get() = activePointer != MotionEvent.INVALID_POINTER_ID

    init {
        map?.let(::addView)
        tiles.forEach(::addView)
        update(ticket)
    }

    fun update(saved: ScratchTicket, haptic: Boolean = false) {
        val opened = saved.revealedCount > ticket.revealedCount
        ticket = saved
        redraw()
        if (opened && haptic) performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
    }

    // Flush the current gesture before a view is rebuilt or the app is backgrounded.
    fun flushGesture() {
        if (stroking) finishGesture()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = MeasureSpec.getSize(widthMeasureSpec)
        val h = MeasureSpec.getSize(heightMeasureSpec)
        setMeasuredDimension(w, h)
        map?.measure(exact(w), exact(h))
        val gap = (6 * density).roundToInt()
        tiles.forEachIndexed { index, tile ->
            val rect = bounds[index]
            if (stops != null) {
                val stop = stops[index]
                val halfW = w * .112f
                val halfH = h * .145f
                rect.set(
                    (w * stop.x - halfW).roundToInt(), (h * stop.y - halfH).roundToInt(),
                    (w * stop.x + halfW).roundToInt(), (h * stop.y + halfH).roundToInt(),
                )
            } else {
                val rows = tiles.size / 3
                val col = index % 3
                val row = index / 3
                val availableWidth = w - 2 * gap
                val availableHeight = h - (rows - 1) * gap
                rect.set(
                    availableWidth * col / 3 + col * gap,
                    availableHeight * row / rows + row * gap,
                    availableWidth * (col + 1) / 3 + col * gap,
                    availableHeight * (row + 1) / rows + row * gap,
                )
            }
            tile.measure(exact(rect.width()), exact(rect.height()))
        }
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        map?.layout(0, 0, width, height)
        tiles.forEachIndexed { index, tile ->
            val rect = bounds[index]
            tile.layout(rect.left, rect.top, rect.right, rect.bottom)
        }
    }

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_DOWN && !ticket.complete) {
            val cell = bounds.indexOfFirst { it.contains(event.x.toInt(), event.y.toInt()) }
            if (cell >= 0 && !ticket.isRevealed(cell)) {
                activePointer = event.getPointerId(0)
                pressedCell = cell
                moved = false
                startX = event.x
                startY = event.y
                previousX = startX
                previousY = startY
                parent.requestDisallowInterceptTouchEvent(true)
                sample(startX, startY)
                redraw()
                return true
            }
        }
        if (!stroking) return super.dispatchTouchEvent(event)
        if (event.actionMasked == MotionEvent.ACTION_CANCEL) {
            finishGesture()
            return true
        }
        val pointer = event.findPointerIndex(activePointer)
        if (pointer == -1) return true
        when (event.actionMasked) {
            MotionEvent.ACTION_MOVE, MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
                for (history in 0 until event.historySize) {
                    segment(event.getHistoricalX(pointer, history), event.getHistoricalY(pointer, history))
                }
                segment(event.getX(pointer), event.getY(pointer))
                val released = event.actionMasked == MotionEvent.ACTION_UP ||
                    (event.actionMasked == MotionEvent.ACTION_POINTER_UP && event.actionIndex == pointer)
                if (released) {
                    if (!moved) stroke[pressedCell] = ScratchCoating.FULL
                    finishGesture()
                } else redraw()
            }
        }
        return true
    }

    private fun exact(size: Int) = MeasureSpec.makeMeasureSpec(size.coerceAtLeast(0), MeasureSpec.EXACTLY)

    private fun finishGesture() {
        activePointer = MotionEvent.INVALID_POINTER_ID
        parent?.requestDisallowInterceptTouchEvent(false)
        val saved = stroke.toList()
        stroke.fill(0L)
        if (saved.any { it != 0L }) onScratch(ticket.id, saved) else redraw()
    }

    private fun segment(x: Float, y: Float) {
        if (hypot(x - startX, y - startY) > slop) moved = true
        val steps = ceil(hypot(x - previousX, y - previousY) / (brush / 2)).toInt().coerceIn(1, 120)
        for (step in 1..steps) {
            val fraction = step.toFloat() / steps
            sample(previousX + (x - previousX) * fraction, previousY + (y - previousY) * fraction)
        }
        previousX = x
        previousY = y
    }

    private fun sample(x: Float, y: Float) {
        bounds.forEachIndexed { i, rect ->
            if (ticket.isRevealed(i) || stroke[i] == ScratchCoating.FULL ||
                x < rect.left - brush || x > rect.right + brush ||
                y < rect.top - brush || y > rect.bottom + brush
            ) return@forEachIndexed
            val dx = rect.width().toFloat() / ScratchCoating.COLUMNS
            val dy = rect.height().toFloat() / ScratchCoating.ROWS
            var marks = stroke[i]
            repeat(ScratchCoating.ROWS) { row ->
                repeat(ScratchCoating.COLUMNS) { col ->
                    val distanceX = (rect.left + (col + .5f) * dx - x) / (brush + dx * .29f)
                    val distanceY = (rect.top + (row + .5f) * dy - y) / (brush + dy * .29f)
                    if (distanceX * distanceX + distanceY * distanceY <= 1f) {
                        marks = marks or (1L shl (row * ScratchCoating.COLUMNS + col))
                    }
                }
            }
            stroke[i] = ScratchCoating.merge(ticket.coating[i], marks)
        }
    }

    private fun redraw() {
        val preview = ticket.coating.mapIndexed { index, mask -> ScratchCoating.merge(mask, stroke[index]) }
        tiles.forEachIndexed { index, tile ->
            val open = ticket.isRevealed(index)
            tile.show(preview[index], ticket.isMatch(index, preview), open, faceLabel(index))
        }
    }

    private fun faceLabel(index: Int): String = when (ticket.kind) {
        ScratchKind.STARS -> if (ticket.faces[index] == 1) "星星" else "空格"
        ScratchKind.SUM -> "${ticket.faces[index]} 点"
        ScratchKind.EXPRESS -> if (index < 3) "${ticket.faces[index]} 筹码" else "${ticket.faces[index]} 倍"
        ScratchKind.ROOM -> ticket.faces[index].toString()
        ScratchKind.TREASURE -> if (ticket.faces[index] > 0) "+${ticket.faces[index]} 筹码" else "空箱"
        else -> ScratchSymbol.entries[ticket.faces[index]].title
    }

    private inner class Tile(private val index: Int) : View(context) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val foil = Path()
        private val border = RectF()
        private val monospace = Typeface.create("monospace", Typeface.BOLD)
        private val sans = Typeface.create("sans-serif", Typeface.BOLD)
        private var mask = 0L
        private var match = false
        private val label = when (ticket.kind) {
            ScratchKind.EXPRESS -> "第 ${index % 3 + 1} 列" + if (index < 3) "筹码" else "倍数"
            ScratchKind.ROOM -> if (index == 0) "钥匙房号" else "房门 $index"
            ScratchKind.TREASURE -> "宝箱 ${index + 1}"
            else -> "第 ${index + 1} 格"
        }

        init {
            importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES
            setOnClickListener {
                if (!ticket.isRevealed(index)) {
                    onScratch(ticket.id, List(tiles.size) { if (it == index) ScratchCoating.FULL else 0L })
                }
            }
        }

        fun show(coating: Long, matched: Boolean, open: Boolean, face: String) {
            val description = if (open) "$label，$face${if (matched) "，命中" else ""}" else "揭晓$label"
            val damaged = mask != coating || match != matched
            mask = coating
            match = matched
            if (description != contentDescription) contentDescription = description
            isClickable = !open
            isFocusable = !open
            if (damaged) invalidate()
        }

        override fun onInitializeAccessibilityNodeInfo(info: AccessibilityNodeInfo) {
            super.onInitializeAccessibilityNodeInfo(info)
            info.className = if (isClickable) Button::class.java.name else TextView::class.java.name
        }

        override fun onDraw(canvas: Canvas) {
            val w = width.toFloat()
            val h = height.toFloat()
            val tone = ticket.kind.ticketInk()
            border.set(.5f * density, .5f * density, w - .5f * density, h - .5f * density)
            paint.color = if (match) tone else Palette.card
            canvas.drawRoundRect(border, 3 * density, 3 * density, paint)
            val tinted = if (match) Palette.card else tone
            val value = ticket.faces[index]
            val face = when (ticket.kind) {
                ScratchKind.STARS -> if (value == 1) "★" else "·"
                ScratchKind.SUM -> value.toString()
                ScratchKind.EXPRESS -> if (index < 3) "$value" else "×$value"
                ScratchKind.ROOM -> value.toString()
                ScratchKind.TREASURE -> if (value == 0) "空箱" else "+$value"
                else -> ScratchSymbol.entries[value].face
            }
            print(canvas, face, w / 2, h * .53f, minOf(h * .36f, 32 * density), tinted, mono = face.first().isDigit() ||
                face.startsWith("+"), maxWidth = w - 12 * density)
            val note = when (ticket.kind) {
                ScratchKind.EXPRESS -> if (index < 3) "筹码" else "倍数"
                ScratchKind.SUM -> "点"
                ScratchKind.ROOM -> label
                ScratchKind.TREASURE -> if (value == 0) label else "筹码"
                else -> faceLabel(index)
            }
            print(canvas, note,
                w / 2, h * .83f, minOf(h * .16f, 11 * density), if (match) Palette.onRed else Palette.muted,
                maxWidth = w - 8 * density)
            if (mask != ScratchCoating.FULL) drawFoil(canvas, w, h, tone)
            canvas.ticketOutline(paint, border, if (match) tone else Palette.line, density)
            if (isFocused) {
                border.inset(2 * density, 2 * density)
                canvas.ticketOutline(paint, border, Palette.red, density * 1.6f)
            }
        }

        override fun onFocusChanged(gainFocus: Boolean, direction: Int, previouslyFocusedRect: Rect?) {
            super.onFocusChanged(gainFocus, direction, previouslyFocusedRect)
            invalidate()
        }

        private fun drawFoil(canvas: Canvas, w: Float, h: Float, tone: Int) {
            foil.rewind()
            val dx = w / ScratchCoating.COLUMNS
            val dy = h / ScratchCoating.ROWS
            for (row in 0 until ScratchCoating.ROWS) {
                for (col in 0 until ScratchCoating.COLUMNS) {
                    val bit = 1L shl (row * ScratchCoating.COLUMNS + col)
                    if (mask and bit == 0L) {
                        foil.addRect(col * dx, row * dy, (col + 1) * dx, (row + 1) * dy, Path.Direction.CW)
                    }
                }
            }
            canvas.save()
            canvas.clipPath(foil)
            paint.color = when (ticket.kind) {
                ScratchKind.ROOM -> 0xffd8cbb4.toInt()
                ScratchKind.TREASURE -> 0xffe9e6ce.toInt()
                else -> 0xffe1ded8.toInt()
            }
            canvas.drawRoundRect(border, 3 * density, 3 * density, paint)
            paint.color = 0x36ffffff
            paint.strokeWidth = 1.7f * density
            var x = -h
            while (x < w) {
                canvas.drawLine(x, h, x + h, 0f, paint)
                x += 5f * density
            }
            val seal = when (ticket.kind) {
                ScratchKind.EXPRESS -> if (index < 3) "筹码" else "× ?"
                ScratchKind.ROOM -> if (index == 0) "钥匙" else index.toString().padStart(2, '0')
                ScratchKind.TREASURE -> "◇"
                else -> "✳"
            }
            print(canvas, seal, w / 2, h * .48f, minOf(22 * density, h * .32f), tone, maxWidth = w - 12 * density)
            print(canvas, label, w / 2, h * .80f, minOf(11 * density, h * .17f), Palette.muted,
                maxWidth = w - 8 * density)
            canvas.restore()
        }

        private fun print(canvas: Canvas, value: String, x: Float, y: Float, size: Float, color: Int,
            mono: Boolean = false, maxWidth: Float) {
            if (size <= 0f || maxWidth <= 0f) return
            paint.typeface = if (mono) monospace else sans
            paint.textAlign = Paint.Align.CENTER
            paint.textSize = size
            paint.color = color
            val textWidth = paint.measureText(value)
            if (textWidth > maxWidth) paint.textSize *= maxWidth / textWidth
            canvas.drawText(value, x, y - (paint.ascent() + paint.descent()) / 2, paint)
        }
    }
}
