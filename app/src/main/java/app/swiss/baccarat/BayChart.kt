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

internal const val SIGNAL = 0xffffcf3b.toInt()
internal const val SLATE = 0xff11191f.toInt()
internal const val MIST = 0xffa9bcc3.toInt()

// Coordinates on the square 2D atlas. Label offsets point out to sea.
internal data class Berth(val x: Float, val y: Float, val dx: Float, val dy: Float)
internal val Venue.berth: Berth get() = when (this) {
    Venue.CASINO -> Berth(.289f, .342f, -.105f, -.115f)
    Venue.BAR -> Berth(.61f, .204f, .096f, -.106f)
    Venue.TICKET -> Berth(.711f, .529f, .132f, .096f)
    Venue.CLUB -> Berth(.399f, .187f, -.087f, -.137f)
    Venue.MALL -> Berth(.18f, .578f, -.041f, .122f)
    Venue.SHOW -> Berth(.82f, .334f, .062f, -.1f)
    Venue.RACE -> Berth(.601f, .758f, .06f, .155f)
    Venue.FOOD -> Berth(.39f, .664f, -.046f, .152f)
}

internal class BayChart(
    context: Context,
    initial: Venue,
    private val motion: Boolean,
    private val selected: (Venue) -> Unit
) : FrameLayout(context) {
    private val d = resources.displayMetrics.density
    private val art = resources.getDrawable(R.drawable.bay_atlas, context.theme).mutate()
    private val pen = Paint(Paint.ANTI_ALIAS_FLAG)
    private val coast = Path()
    private val route = Path()
    private val trace = Path()
    private val measure = PathMeasure()
    private val lettering = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.MONOSPACE
        textSize = 9f*d
        color = 0x9ccee6eb.toInt()
        textAlign = Paint.Align.CENTER
        letterSpacing = .18f
    }
    private var progress = 1f
    private var animation: ValueAnimator? = null
    private var zoom = if (motion) 1.32f else 1f
    private var cx = .5f
    private var cy = .48f
    private val viewportHeight get() = if (width < height * 1.55f) height - 55*d else height.toFloat()
    private val unit get() = min(width * 1.025f, viewportHeight * .985f).coerceAtLeast(0f)
    private val span get() = unit * zoom
    private fun x(u: Float) = width / 2f + span * (u - cx)
    private fun y(v: Float) = viewportHeight / 2f + span * (v - cy)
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
            setCenter(cx + (detector.focusX - width/2) * step, cy + (detector.focusY - viewportHeight/2) * step)
            return true
        }
    })

    init {
        setWillNotDraw(false)
        art.isFilterBitmap = true
        (art as? android.graphics.drawable.BitmapDrawable)?.setMipMap(true)
        for (pin in pins.values) addView(pin, LayoutParams(WRAP, WRAP))
        pins.getValue(initial).isSelected = true
        // Bathymetric lines in chart coordinates, independent of screen density.
        for (j in 0..21) {
            for (i in 0..180) {
                val a = 2 * PI * i / 180
                val r = .41 + j*.024 + .044*cos(4*a+1.5) + .015*sin(9*a+.16*j) + .009*sin(17*a-.1*j)
                val u = (.5 + r*cos(a)).toFloat()
                val v = (.49 + r*sin(a)).toFloat()
                if (i == 0) coast.moveTo(u,v) else coast.lineTo(u,v)
            }
            coast.close()
        }
    }

    fun filter(hideWorks: Boolean) {
        openOnly = hideWorks
        pins.forEach { (venue, pin) -> pin.visibility = if (hideWorks && venue.target == null) GONE else VISIBLE }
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
        val b = venue.berth
        val scale = if (venue.target == null) 1.45f else 1.63f
        moveTo(b.x, b.y, scale)
    }

    fun changeZoom(factor: Float) {
        val b = current.berth
        val next = (zoom * factor).coerceIn(1f, 3f)
        if (next <= 1f) reset() else if (zoom <= 1f) moveTo(b.x, b.y, next)
        else moveTo(cx, cy, next)
    }

    fun reset() = moveTo(.5f, .48f, 1f)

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
        val range = .5f*(1f-1f/zoom)
        cx = u.coerceIn(.5f-range,.5f+range)
        cy = v.coerceIn(.48f-range,.48f+range)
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
            setCenter(cx-(event.x-downX)/span, cy-(event.y-downY)/span)
            downX = event.x
            downY = event.y
        }
        if (event.actionMasked == MotionEvent.ACTION_UP && !dragging && !multi) {
            val nearest = pins.values.filter { it.visibility == VISIBLE }.minByOrNull { it.distance(event) }
            if (nearest != null && nearest.distance(event) < max(24*d, .095f*span)) nearest.performClick()
            else if (zoom > 1f) reset()
        }
        return true
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        super.onLayout(changed,l,t,r,b)
        position()
    }

    private fun position() {
        for (pin in pins.values) {
            val b = pin.berth
            val offset = min(span, 470*d)
            val left = x(b.x) + b.dx*offset - pin.width/2
            pin.translationX = if (zoom == 1f) left.coerceIn(3*d, max(3*d, width-pin.width-3*d)) else left
            pin.translationY = y(b.y) + b.dy*offset - pin.height/2
            val outside = pin.translationX < 0 || pin.translationX + pin.width > width ||
                pin.translationY + pin.height*.22f < 0 || pin.translationY + pin.height*.78f > height
            pin.alpha = if (outside) 0f else 1f
            pin.isClickable = !outside
            pin.invalidate()
        }
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        pen.shader = null
        ocean = RadialGradient(w*.5f,h*.43f,max(w,h)*.69f,0xff306270.toInt(),0xff101d28.toInt(),Shader.TileMode.CLAMP)
    }

    private var ocean: Shader? = null
    override fun onDraw(canvas: Canvas) {
        if (span <= 0) return
        pen.style = Paint.Style.FILL
        pen.shader = ocean
        canvas.drawRect(0f,0f,width.toFloat(),height.toFloat(),pen)
        pen.shader = null
        canvas.save()
        canvas.translate(x(0f), y(0f))
        canvas.scale(span,span)
        pen.style = Paint.Style.STROKE
        pen.strokeWidth = .55f*d/span
        pen.color = 0x3087bfcd
        canvas.drawPath(coast,pen)
        canvas.restore()
        val step = span / 8
        pen.color = 0x267ac7da
        pen.strokeWidth = max(.5f*d,1f)
        var u = x(.5f) % step
        while (u < width) {
            canvas.drawLine(u,0f,u,height.toFloat(),pen)
            u += step
        }
        var v = y(.5f) % step
        while (v < height) {
            canvas.drawLine(0f,v,width.toFloat(),v,pen)
            v += step
        }
        drawSurveyMarks(canvas)
        art.setBounds(x(0f).roundToInt(),y(0f).roundToInt(),x(1f).roundToInt(),y(1f).roundToInt())
        art.draw(canvas)
        if (current.target != null) drawRoute(canvas)
        for ((venue,pin) in pins) {
            if (pin.visibility != VISIBLE || pin.alpha == 0f) continue
            val b = pin.berth
            val px = x(b.x)
            val py = y(b.y)
            val tint = if (venue == current) SIGNAL else if (venue.target == null) 0xffd7bc82.toInt() else Color.WHITE
            pen.style = Paint.Style.FILL
            pen.strokeWidth = 3f*d
            pen.color = SLATE
            canvas.drawLine(px,py,pin.x+pin.width/2,pin.y+pin.height/2,pen)
            canvas.drawCircle(px,py,5*d,pen)
            pen.strokeWidth = 1.2f*d
            pen.color = tint
            canvas.drawLine(px,py,pin.x+pin.width/2,pin.y+pin.height/2,pen)
            canvas.drawCircle(px,py,3*d,pen)
            if (venue == current) {
                pen.style = Paint.Style.STROKE
                canvas.drawCircle(px,py,9*d,pen)
                canvas.drawCircle(px,py,13*d,pen)
            }
        }
    }

    private fun drawSurveyMarks(canvas: Canvas) {
        pen.color = 0x769cc1cb
        pen.strokeWidth = max(.65f*d,1f)
        for (side in 0..1) {
            val edge = if (side == 0) 0f else width.toFloat()
            val sign = if (side == 0) 1 else -1
            for (i in -40..40) {
                val tick = y(.5f + i/40f)
                if (tick < 65*d || tick > height-60*d) continue
                val len = if (i%5 == 0) 8 else 3
                canvas.drawLine(edge,tick,edge+sign*len*d,tick,pen)
            }
        }
        if (viewportHeight - span > 64*d) {
            canvas.drawText("NORTH   /   COVE", x(.5f), y(-.04f), lettering)
            canvas.drawText("SOUTH   /   BAY", x(.5f), y(1.01f), lettering)
        }
    }

    private fun drawRoute(canvas: Canvas) {
        val b = current.berth
        route.rewind()
        route.moveTo(x(.5f),y(.546f))
        when (current) {
            Venue.CASINO -> route.lineTo(x(.417f),y(.398f))
            Venue.TICKET -> route.lineTo(x(.602f),y(.54f))
            Venue.CLUB, Venue.BAR -> {
                route.lineTo(x(.437f),y(.437f))
                route.lineTo(x(.505f),y(.399f))
                route.lineTo(x(.572f),y(.324f))
                if (current == Venue.CLUB) route.lineTo(x(.517f),y(.257f))
            }
            else -> return
        }
        route.lineTo(x(b.x),y(b.y))
        measure.setPath(route,false)
        trace.rewind()
        measure.getSegment(0f,measure.length*progress,trace,true)
        pen.style = Paint.Style.STROKE
        pen.strokeJoin = Paint.Join.ROUND
        pen.strokeWidth = d*5
        pen.color = SLATE
        canvas.drawPath(trace,pen)
        pen.color = SIGNAL
        pen.strokeWidth = d*2.6f
        canvas.drawPath(trace,pen)
        pen.style = Paint.Style.FILL
        canvas.drawCircle(x(.5f),y(.546f),6*d,pen)
        pen.color = SLATE
        canvas.drawCircle(x(.5f),y(.546f),3*d,pen)
    }

    private inner class Pin(val venue: Venue) : View(this@BayChart.context) {
        val berth = venue.berth
        private val built = venue.target != null
        private val title = venue.title
        private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.CENTER
            textSize = d * if (built) 13f else 11f
        }
        private val badge = textPaint.measureText(title) + d * if (built) 17f else 20f
        init {
            contentDescription = title + if (built) "，查看路线" else "，施工中"
            isFocusable = true
            setOnClickListener { choose(venue) }
        }
        fun distance(e: MotionEvent) = hypot(e.x-this@BayChart.x(berth.x),e.y-this@BayChart.y(berth.y))
        override fun onMeasure(ws: Int, hs: Int) = setMeasuredDimension(badge.toInt(),(46*d).toInt())
        override fun onDraw(canvas: Canvas) {
            val mid = height*.5f
            val h = if (built) 13*d else 10*d
            pen.style = Paint.Style.FILL
            pen.color = if (isSelected || isFocused || isPressed) SIGNAL else if (built) SLATE else 0xee232b30.toInt()
            canvas.drawRect(0f,mid-h,width.toFloat(),mid+h,pen)
            textPaint.color = if (pen.color == SIGNAL) SLATE else if (built) Color.WHITE else 0xffded4bf.toInt()
            if (!built) {
                pen.strokeWidth = 2*d
                pen.color = if (isSelected) SLATE else SIGNAL
                for (j in 0..1) canvas.drawLine((4+j*4)*d,mid+4*d,(7+j*4)*d,mid-4*d,pen)
            }
            canvas.drawText(title,width*.5f + (if (built) 0f else 5*d),mid-(textPaint.ascent()+textPaint.descent())/2,textPaint)
        }
    }
}
