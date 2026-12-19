package app.swiss.baccarat

import android.animation.ValueAnimator
import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import android.view.*
import android.view.accessibility.AccessibilityManager
import android.widget.FrameLayout
import android.widget.TextView
import kotlin.math.*

// Memory contains three primitives only. No activity or timer is process-global.
private val residentMemory = CatMemory()

internal fun allowCatMotion(context: Context): Boolean {
    val prefs = ResortPreferences(context)
    if (!prefs.motion || !prefs.catMotion) return false
    if (Build.VERSION.SDK_INT >= 26 && !ValueAnimator.areAnimatorsEnabled()) return false
    return Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f
}

/** Attached above, never inserted into, the routinely rebuilt game column. */
internal class CatLayer(
    private val host: ChipSessionActivity,
    private val content: ViewGroup,
    private val clock: () -> Long = SystemClock::uptimeMillis,
) : FrameLayout(host), ViewTreeObserver.OnGlobalLayoutListener, ViewTreeObserver.OnScrollChangedListener {
    private val session = host.currentChipSession()
    private val schedule = session?.catVisits
    private val life = CatLife(residentMemory)
    private val survey = CatSurvey(host, this)
    private val name = ResortPreferences(host).catName
    private val shown = ResortPreferences(host).showCat
    private val motion = allowCatMotion(host)
    private val lowRam = host.getSystemService(ActivityManager::class.java).isLowRamDevice
    private val cat = CatSprite(host, this)
    private val notice = TextView(host).apply {
        gravity = Gravity.CENTER
        setTextColor(LobbyPalette.ink)
        setBackgroundColor(LobbyPalette.paper)
        includeFontPadding = false
        maxLines = 2
        visibility = INVISIBLE
        accessibilityLiveRegion = ACCESSIBILITY_LIVE_REGION_POLITE
    }
    private var world: CatPlaces? = null
    private var active = false
    private var paused = 0L
    private var elapsed = 0L
    private val time get() = clock() - elapsed
    private var receipt = ""
    private var through = 0L
    private var visitUntil = 0L
    private var withGift = false
    private var at = 0
    private var portal = 0L
    private var zone: CatSpace? = null
    private var lifted: CatFrame? = null
    private var forced = false
    private var inTransition = false
    private val step = Runnable { tick() }
    private val pointerOrigin = IntArray(2)
    private val touchExploration get() = host.getSystemService(AccessibilityManager::class.java).isTouchExplorationEnabled
    val interactive get() = active && motion && shown && !host.catBusy && !inTransition
    private val home get() = session == null
    private val dp get() = resources.displayMetrics.density

    init {
        addView(cat, LayoutParams(0, 0))
        addView(notice, LayoutParams(0, 0))
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        isSaveEnabled = false
    }

    fun install() {
        content.addView(this, ViewGroup.LayoutParams(-1, -1))
        viewTreeObserver.addOnGlobalLayoutListener(this)
        if (host is LoungeActivity) viewTreeObserver.addOnScrollChangedListener(this)
        focus(host.hasWindowFocus())
    }

    fun uninstall() {
        focus(false)
        if (viewTreeObserver.isAlive) {
            viewTreeObserver.removeOnGlobalLayoutListener(this)
            viewTreeObserver.removeOnScrollChangedListener(this)
        }
        removeCallbacks(step)
        cat.cancelTouch()
        content.removeView(this)
    }

    fun focus(gained: Boolean) {
        if (active == gained) return
        active = gained
        val now = clock()
        if (active) {
            if (paused > 0L) elapsed += now - paused
            schedule?.resume(now)
            visibility = VISIBLE
            onGlobalLayout()
            tick()
        } else {
            paused = now
            schedule?.pause(now)
            cat.cancelTouch()
            removeCallbacks(step)
            visibility = INVISIBLE
        }
    }

    override fun onScrollChanged() = onGlobalLayout()

    override fun onGlobalLayout() {
        if (!active || width <= 0) return
        val next = survey.measure(content)
        if (world != next || knownBusy != host.catBusy) {
            world = next
            knownBusy = host.catBusy
            at = 0
            if (lifted != null) cat.cancelTouch()
            tick()
        }
    }

    private fun announce(message: String) {
        receipt = message
        through = time + 6200
        // A single polite live region reads the amount, origin and settlement state.
        notice.contentDescription = message
        notice.text = message
        notice.visibility = INVISIBLE
    }

    fun collected(cents: Long) {
        announce("${name}带回 +${chipAmount(cents)} · 已入账")
        if (active) tick()
    }

    private fun positionNotice() {
        val box = world?.caption
        if (box == null || time >= through) {
            notice.visibility = INVISIBLE
            return
        }
        val p = notice.layoutParams
        if (notice.visibility != VISIBLE || p.width != box.width() || p.height != box.height()) {
            val short = box.width() < 201 * dp
            val text = if (short) receipt.replace(" · ", "\n").replace("${name}从", "") else receipt
            notice.text = text
            val sp = minOf(13f * dp, box.width() / (text.lines().maxOf { it.length } + .3f),
                box.height() / if (short) 2.9f else 1.6f)
            notice.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, sp)
            notice.layoutParams = LayoutParams(box.width(), box.height())
            notice.visibility = VISIBLE
        }
        notice.translationX = box.left.toFloat()
        notice.translationY = box.top.toFloat()
    }

    private fun visit() {
        val table = session ?: return
        val ledger = ChipAccount.rewards(host).cat
        val found = table.catVisits.draw(ledger, System.currentTimeMillis())
            ?.takeIf { ChipAccount.recordFind(table, it) }
        withGift = found != null
        if (found != null) announce(found.note(name))
        visitUntil = time + 8600
        forced = true
    }

    private fun path(w: CatPlaces): CatSpace? {
        if (!shown || (!home && time >= visitUntil)) return null
        if (!home && withGift) {
            return w.ticker ?: w.paths.firstOrNull { it.key == "status" } ?: w.paths.firstOrNull()
        }
        return w.paths.getOrNull(at)
    }

    private fun tick() {
        removeCallbacks(step)
        if (!active || !isAttachedToWindow || host.isFinishing || host.isDestroyed) return
        if (schedule?.due(clock(), host.catBusy) == true && session != null && ChipAccount.isCurrent(session)) visit()
        val now = time
        positionNotice()
        val w = world
        val old = zone
        var dest = w?.let(::path)
        val busy = host.catBusy
        val still = busy || !motion
        if (home && !still && w != null && w.paths.size > 1 && host !is CatRoomActivity &&
            now > portal && old != null && !forced && lifted == null && !residentMemory.asleep &&
            life.action == CatPose.SIT) {
            life.hide(now)
            inTransition = true
            portal = now + 18_000
        }
        if (inTransition && life.done && w != null) {
            at = if (w.paths.isEmpty()) 0 else (at+1) % w.paths.size
            dest = path(w)
            inTransition = false
            forced = true
        }
        if (dest == null) {
            cat.visibility = INVISIBLE
            zone = null
            inTransition = false
        } else {
            if (dest != old || forced || lastStill != still) {
                lastStill = still
                forced = false
                zone = dest
                inTransition = false
                portal = now + if (dest.key == "header") 8_000 else 19_000
                life.enter(dest, now, home, still, withGift)
            }
            val frame = lifted?.copy(index = ((now / 94) % CatPose.LIFT.count).toInt()) ?: life.sample(now)
            if (frame == null) cat.visibility = INVISIBLE else {
                val bounds = if (lifted == null) dest else dest.copy(
                    left = 0f, top = 0f, right = width.toFloat(), bottom = height.toFloat())
                cat.show(frame, bounds, !still)
            }
        }
        val animating = dest != null && !still && (!life.done || inTransition || lifted != null)
        if (animating) {
            val fast = lifted != null || life.action in FAST
            when {
                fast && !lowRam -> postDelayed(step, 16L)
                else -> postDelayed(step, if (fast) 33L else if (lowRam) 100L else 60L)
            }
        } else {
            // No idle render loop on empty tables, hidden or static companions.
            val next = minOf(if (schedule != null) schedule.delay(clock()) else Long.MAX_VALUE,
                if (through > now) through - now else Long.MAX_VALUE,
                if (!home && visitUntil > now) visitUntil - now else Long.MAX_VALUE)
            if (next != Long.MAX_VALUE) postDelayed(step, next.coerceAtLeast(1))
        }
    }

    private var lastStill = false
    private var knownBusy = false
    fun watch(e: MotionEvent) {
        if (!interactive || cat.visibility != VISIBLE || lifted != null || touchExploration) return
        if (e.actionMasked != MotionEvent.ACTION_MOVE && e.actionMasked != MotionEvent.ACTION_HOVER_MOVE) return
        getLocationOnScreen(pointerOrigin)
        val dx = e.rawX - pointerOrigin[0] - (cat.x + cat.width / 2)
        val dy = e.rawY - pointerOrigin[1] - (cat.y + cat.height / 2)
        if (abs(dx) in 30*dp..157*dp && abs(dy) < 107*dp) life.gaze(time, dx < 0)
    }

    fun pat() { if (interactive) { life.pet(time, false); tick() } }
    fun stroke() { if (interactive) { life.pet(time, true); tick() } }
    fun play(game: CatPlay) {
        if (!interactive || lifted != null || zone?.key != "window") return
        life.play(time, game)
        tick()
    }

    fun callCat() { if (interactive) { life.call(time); tick() } }

    fun hold(px: Float, py: Float): Boolean {
        if (!interactive || zone?.small != false || touchExploration) return false
        carry(px, py)
        return lifted != null
    }

    fun carry(px: Float, py: Float) {
        val z = zone ?: return
        val u = z.scale
        val tx = px.coerceIn(43*u, width-43*u)
        val ty = (py+25*u).coerceIn(55*u, max(55*u, height-19*u))
        lifted = CatFrame(CatPose.LIFT, 0, tx, ty, residentMemory.leftward)
        tick()
    }

    fun release() {
        val f = lifted ?: return
        lifted = null
        // Only land on surveyed surfaces, never on a control or a live game board.
        if (home) {
            val paths = world?.paths.orEmpty()
            val landing = paths.indices.filter { !paths[it].small }
                .minByOrNull { paths[it].distance(f.x, f.y) }
            if (landing != null) {
                at = landing
                zone = paths[at]
                portal = time + 19_000
            }
        }
        zone?.let { life.drop(time, it, f.x, f.y) }
        if (active) tick()
    }

    companion object {
        private val FAST = setOf(CatPose.JUMP, CatPose.RUN, CatPose.WALK, CatPose.CARRY, CatPose.PEEK, CatPose.SETTLE)
    }
}
