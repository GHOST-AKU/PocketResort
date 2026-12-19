package app.swiss.baccarat

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.*
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import android.view.ViewConfiguration
import android.widget.FrameLayout
import kotlin.math.*

internal const val SIGNAL = 0xffffd357.toInt()
internal const val SLATE = 0xff202137.toInt()
internal const val PAPER = 0xfffff9e8.toInt()

internal class BayChart(
    context: Context,
    initial: Venue,
    private val motion: Boolean,
    private val selected: (Venue) -> Unit
) : FrameLayout(context) {
    private val d = resources.displayMetrics.density
    private val art = resources.getDrawable(R.drawable.resort_town, context.theme).mutate()
    private val pen = Paint(Paint.ANTI_ALIAS_FLAG)
    private val route = Path()
    private val measure = PathMeasure()
    private var progress = 1f
    private var animation: ValueAnimator? = null
    private var zoom = if (motion) 1.32f else 1f
    private var cx = .5f
    private var cy = .42f
    private val base get() = max(width / TOWN_WIDTH, height / TOWN_HEIGHT)
    private val span get() = TOWN_WIDTH * base * zoom
    private val rise get() = TOWN_HEIGHT * base * zoom
    private fun x(u: Int) = width / 2f + span * (u / TOWN_WIDTH - cx)
    private fun y(v: Int) = height / 2f + rise * (v / TOWN_HEIGHT - cy)
    private var showLabels = true
    private var current = initial
    private var openOnly = false
    private val pins = Venue.entries.associateWith { Pin(it) }
    private val slop = ViewConfiguration.get(context).scaledTouchSlop
    private var downX = 0f
    private var downY = 0f
    private var dragging = false
    private var multi = false
    private val pinch = ScaleGestureDetector(context, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
        override fun onScale(detector: ScaleGestureDetector): Boolean {
            val before = zoom
            zoom = (zoom * detector.scaleFactor).coerceIn(1f, 3f)
            if (span <= 0) return false
            val step = (zoom / before - 1) / span
            setCenter(cx + (detector.focusX - width/2) * step, cy + (detector.focusY - height/2) * step * TOWN_WIDTH / TOWN_HEIGHT)
            return true
        }
    })

    init {
        setWillNotDraw(false)
        art.isFilterBitmap = true
        (art as? android.graphics.drawable.BitmapDrawable)?.setMipMap(true)
        for (pin in pins.values) addView(pin, LayoutParams(WRAP, WRAP))
        pins.getValue(initial).isSelected = true
    }

    fun labels(visible: Boolean) {
        showLabels = visible
        updateLabels()
        invalidate()
    }

    private fun updateLabels() {
        pins.forEach { (venue, pin) ->
            pin.visibility = if (!showLabels || openOnly && venue.target == null) INVISIBLE else VISIBLE
        }
    }

    fun filter(hideWorks: Boolean) {
        openOnly = hideWorks
        updateLabels()
        if (hideWorks && current.target == null) choose(Venue.CASINO)
        reset()
    }

    fun step(delta: Int) {
        val choices = Venue.entries.filter { !openOnly || it.target != null }
        choose(choices[(choices.indexOf(current) + delta + choices.size) % choices.size])
    }

    fun choose(venue: Venue) {
        current = venue
        pins.forEach { (v, pin) -> pin.isSelected = venue == v }
        selected(venue)
        val b = sites.getValue(venue).center
        val scale = if (venue.target == null) 1.70f else 1.85f
        moveTo(b.x/TOWN_WIDTH, b.y/TOWN_HEIGHT, scale)
    }

    fun changeZoom(factor: Float) {
        val b = sites.getValue(current).center
        val next = (zoom * factor).coerceIn(1f, 3f)
        if (next <= 1f) reset() else if (zoom <= 1f) moveTo(b.x/TOWN_WIDTH, b.y/TOWN_HEIGHT, next)
        else moveTo(cx, cy, next)
    }

    fun reset() = moveTo(.5f, .42f, 1f)

    private fun moveTo(u: Float, v: Float, scale: Float) {
        animation?.cancel()
        val sx = cx
        val sy = cy
        val start = zoom
        if (!motion) {
            progress = 1f
            zoom = scale
            setCenter(u,v)
            return
        }
        animation = ValueAnimator.ofFloat(0f,1f).apply {
            duration = 460
            addUpdateListener {
                progress = it.animatedValue as Float
                zoom = start + (scale-start)*progress
                setCenter(sx+(u-sx)*progress, sy+(v-sy)*progress)
            }
            start()
        }
    }

    private fun setCenter(u: Float, v: Float) {
        if (width == 0 || height == 0) return
        val halfX = min(.5f, width / (2f * span))
        val halfY = min(.5f, height / (2f * rise))
        cx = u.coerceIn(halfX, 1f - halfX)
        cy = v.coerceIn(halfY, 1f - halfY)
        position()
        invalidate()
    }

    override fun onDetachedFromWindow() {
        animation?.cancel()
        super.onDetachedFromWindow()
    }

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                animation?.cancel()
                progress = 1f
                invalidate()
                dragging = false
                multi = false
                downX = event.x
                downY = event.y
            }
            MotionEvent.ACTION_POINTER_DOWN -> multi = true
            MotionEvent.ACTION_MOVE -> if (hypot(event.x-downX, event.y-downY) > slop) dragging = true
        }
        pinch.onTouchEvent(event)
        return super.dispatchTouchEvent(event)
    }

    override fun onInterceptTouchEvent(ev: MotionEvent) = dragging || multi

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (span == 0f) return false
        if (event.actionMasked == MotionEvent.ACTION_MOVE && dragging && !multi) {
            setCenter(cx-(event.x-downX)/span, cy-(event.y-downY)/rise)
            downX = event.x
            downY = event.y
        }
        if (event.actionMasked == MotionEvent.ACTION_UP && !dragging && !multi) {
            val u = (cx + (event.x - width/2f)/span) * TOWN_WIDTH
            val v = (cy + (event.y - height/2f)/rise) * TOWN_HEIGHT
            val nearest = sites.entries.filter { !openOnly || it.key.target != null }
                .minByOrNull { it.value.distance(u, v) }
            if (nearest != null && nearest.value.distance(u,v) <= 1f) {
                choose(nearest.key)
            } else if (zoom > 1f) reset()
        }
        return true
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        super.onLayout(changed,l,t,r,b)
        setCenter(cx, cy)
    }

    private fun position() {
        for (pin in pins.values) {
            val b = pin.site.sign
            val px = x(b.x)
            val py = if (zoom == 1f && height < width && pin.site.center.y in 200..300) {
                max(58*d, y(b.y))
            } else y(b.y)
            // Keep the whole badge visible at the edge of the street, including at 320dp.
            val visible = px in 0f..width.toFloat() && (zoom == 1f || py in 0f..height.toFloat())
            pin.translationX = (px - pin.width/2).coerceIn(3*d, max(3*d, width-pin.width-3*d))
            pin.translationY = (py - pin.height/2).coerceIn(-4*d, max(-4*d, height - pin.height + 4*d))
            pin.alpha = if (visible) 1f else 0f
            pin.isClickable = visible
            pin.invalidate()
        }
    }

    override fun onDraw(canvas: Canvas) {
        if (span <= 0) return
        art.setBounds(x(0).roundToInt(), y(0).roundToInt(),
            x(TOWN_WIDTH.toInt()).roundToInt(), y(TOWN_HEIGHT.toInt()).roundToInt())
        art.draw(canvas)
        if (showLabels && current.target != null) drawRoute(canvas)
    }

    private val point = FloatArray(2)
    private fun drawRoute(canvas: Canvas) {
        val walk = sites.getValue(current).walk
        route.rewind()
        walk.forEachIndexed { i, p ->
            if (i == 0) route.moveTo(x(p.x), y(p.y)) else route.lineTo(x(p.x), y(p.y))
        }
        measure.setPath(route, false)
        val end = measure.length * progress
        pen.style = Paint.Style.FILL
        var distance = 0f
        while (distance < end) {
            measure.getPosTan(distance, point, null)
            pen.color = SLATE
            canvas.drawCircle(point[0], point[1], 3.2f*d, pen)
            pen.color = SIGNAL
            canvas.drawCircle(point[0], point[1], 2.1f*d, pen)
            distance += 9*d
        }
        measure.getPosTan(end, point, null)
        pen.color = SLATE
        canvas.drawCircle(point[0], point[1], 6*d, pen)
        pen.color = PAPER
        canvas.drawCircle(point[0], point[1], 4.5f*d, pen)
        pen.color = 0xffdf332b.toInt()
        canvas.drawCircle(point[0], point[1], 3*d, pen)
    }

    private inner class Pin(venue: Venue) : View(this@BayChart.context) {
        val site = sites.getValue(venue)
        private val below = site.sign.y > site.center.y
        private val built = venue.target != null
        private val title = venue.title
        private val type = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.CENTER
            textSize = d * if (built) 13f else 11f
        }
        private val badge = type.measureText(title) + d * if (built) 22f else 23f
        init {
            contentDescription = title + if (built) "，查看路线" else "，施工中"
            isFocusable = true
            setOnClickListener { choose(venue) }
        }
        override fun onMeasure(ws: Int, hs: Int) = setMeasuredDimension(badge.toInt(), (44*d).toInt())

        override fun onDraw(canvas: Canvas) {
            val active = isSelected || isFocused || isPressed
            val h = if (built || active) 25f else 21f
            val w = width/d
            val mid = if (below) 24f else 20f
            val top = mid-h/2
            val fill = if (active) SIGNAL else if (built) PAPER else SLATE
            canvas.save()
            canvas.scale(d,d)
            canvas.translate(0f,top)
            if (below) {
                canvas.translate(0f,h)
                canvas.scale(1f,-1f)
            }
            pen.style = Paint.Style.FILL
            pen.color = SLATE
            canvas.drawRect(0f,3f,w,h-1,pen)
            canvas.drawRect(3f,0f,w-3,h+2,pen)
            canvas.drawRect(w/2-6,h,w/2+6,h+4,pen)
            canvas.drawRect(w/2-3,h+4,w/2+3,h+7,pen)
            pen.color = fill
            canvas.drawRect(2f,4f,w-2,h-4,pen)
            canvas.drawRect(4f,2f,w-4,h-2,pen)
            canvas.drawRect(w/2-4,h-2,w/2+4,h+1,pen)
            canvas.drawRect(w/2-2,h+1,w/2+2,h+3,pen)
            if (!built) {
                pen.color = if (active) SLATE else SIGNAL
                pen.strokeWidth = 2f
                for (j in 0..1) canvas.drawLine(5f+j*4,h/2+3,8f+j*4,h/2-3,pen)
            }
            canvas.restore()
            type.color = if (active || built) SLATE else PAPER
            canvas.drawText(title, width*.5f + (if (built) 0f else 5*d),
                mid*d - (type.ascent()+type.descent())/2, type)
        }
    }
}
