package app.swiss.baccarat

import android.graphics.Rect
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import kotlin.math.*

internal data class CatPlaces(val paths: List<CatSpace>, val caption: Rect?, val ticker: CatSpace?)

/** Scan only the rails we know are decorative. Never infer safety from whitespace
 * inside a game custom view: it might contain a card or a bet a frame later. */
internal class CatSurvey(private val activity: ChipSessionActivity, private val layer: View) {
    private val dp = layer.resources.displayMetrics.density
    private val origin = IntArray(2)
    private val pos = IntArray(2)
    private val rails = mutableListOf<CatSpace>()

    private fun rect(v: View): Rect {
        v.getLocationInWindow(pos)
        return Rect(0, 0, v.width, v.height).apply { offset(pos[0] - origin[0], pos[1] - origin[1]) }
    }

    private fun project(v: View, blocks: MutableList<IntRange>) {
        if (v.visibility != View.VISIBLE || v.width == 0) return
        val box = rect(v)
        when {
            v is Button || v.isClickable || v is ImageView -> blocks.add(box.left until box.right)
            v is ViewGroup -> for (i in 0 until v.childCount) project(v.getChildAt(i), blocks)
            v is TextView -> {
                val lines = v.layout ?: run { blocks.add(box.left until box.right); return }
                val start = box.left + v.compoundPaddingLeft - v.scrollX
                for (i in 0 until lines.lineCount) {
                    val left = start + floor(lines.getLineLeft(i)).toInt()
                    val right = start + ceil(lines.getLineRight(i)).toInt()
                    blocks.add(left until right)
                }
            }
            v.javaClass != View::class.java || v.background != null -> blocks.add(box.left until box.right)
        }
    }

    private fun open(v: View, id: String, pixel: Float): List<CatSpace> {
        val bounds = rect(v)
        if (bounds.height() !in (20 * dp).toInt()..(95 * dp).toInt()) return emptyList()
        val blocks = mutableListOf<IntRange>()
        project(v, blocks)
        return CatSpace.gaps(bounds.left, bounds.right, blocks, ceil(5*dp).toInt())
            .mapNotNull { run -> CatSpace.ledge(id, run.first.toFloat(), bounds.top.toFloat(),
                run.last+1f, bounds.bottom.toFloat(), dp, pixel * dp) }
            .sortedByDescending { it.length + it.scale * 32 }
    }

    private fun scenery(v: View) {
        if (!v.isShown || v.width <= 0 || v.height <= 0) return
        if (v is ViewGroup) {
            for (i in 0 until v.childCount) scenery(v.getChildAt(i))
            return
        }
        if (v !is BayView && v !is ResortIllustration && v !is CatWindow && v !is BarStage) return
        val r = rect(v)
        val clipped = Rect()
        if (!v.getLocalVisibleRect(clipped)) return
        r.intersect(r.left + clipped.left, r.top + clipped.top, r.left + clipped.right, r.top + clipped.bottom)
        val l = r.left.toFloat()
        val t = r.top.toFloat()
        val b = r.bottom.toFloat()
        val w = r.width().toFloat()
        when (v) {
            is BayView -> CatSpace.ledge("bay", l, t, l+w, b, dp, 1.4f*dp)?.let { rails.add(it) }
            is CatWindow -> {
                val unit = minOf(w/153f, v.pixel*1.65f, 4.1f*dp)
                if (unit > 0f) rails.add(CatSpace("window", l, t, l+w, b, t+v.sill, unit, t+v.balcony))
            }
            is ResortIllustration -> {
                // Continue a little below the illustration's rule. The left edge
                // of the detail column stays text-safe, even when the deck slides.
                val bleed = min(32*dp, r.height()*.13f)
                val wide = (activity.resources.configuration.screenWidthDp >= 590 &&
                    layer.width > layer.height * 1.18 && ResortPreferences(activity).twoPanes)
                val tail = if (wide) 0f else bleed
                val xmax = if (wide) l+w else l+w*.97f
                val xmin = if (wide) l else l+w*.57f
                CatSpace.ledge("deck", xmin, t, xmax, b+tail, dp, if (wide) 1.72f*dp else 1.4f*dp, tail)
                    ?.let { rails.add(it) }
            }
            is BarStage -> if (!v.isClickable && r.height() > dp*110) {
                CatSpace.ledge("bar", l+4*dp, t, l+w*.31f, b, dp, 1.15f*dp)?.let { rails.add(it) }
            }
        }
    }

    fun measure(content: ViewGroup): CatPlaces? {
        rails.clear()
        layer.getLocationInWindow(origin)
        val root = content.getChildAt(0) as? ViewGroup ?: return null
        val body = root.getChildAt(0) as? ViewGroup ?: return null
        val header = body.getChildAt(0) as? ViewGroup ?: return null
        if (header.height == 0 || !header.isShown) return null
        val h = rect(header)
        if (h.height() > 95*dp || h.top < 0 || h.bottom > layer.height) return null
        if (activity is ResortHubActivity || activity is CatRoomActivity || activity is LoungeActivity) scenery(body)
        val corridor = open(header, "header", .97f)
        corridor.firstOrNull()?.let { rails.add(it) }
        if (activity.currentChipSession() != null && body.childCount >= 3) {
            val info = body.getChildAt(2)
            if (info is ViewGroup && info.height <= 48*dp && info.top >= header.bottom) {
                open(info, "status", .82f).firstOrNull()?.let { rails.add(it) }
            }
        }
        val notice = Rect(h)
        val space = corridor.firstOrNull()
        if (space != null && space.right-space.left >= dp*240) {
            notice.left = space.left.toInt()
            notice.right = space.right.toInt()
        } else {
            // On phones temporarily use only the title, never the row of tools or the balance.
            if (header.childCount < 2) return CatPlaces(rails.toList(), null, null)
            notice.left = rect(header.getChildAt(0)).right
            val right = (1 until header.childCount).map { header.getChildAt(it) }
                .firstOrNull { it is Button || it.isClickable }
            if (right != null) notice.right = rect(right).left
            if (activity is MainActivity && header.childCount >= 3) notice.right = rect(header.getChildAt(2)).right
        }
        notice.inset(ceil(2*dp).toInt(), ceil(2*dp).toInt())
        var ticker: CatSpace? = null
        if (activity.currentChipSession() != null && notice.width() > 142*dp) {
            val w = min(142*dp, notice.width() - 106*dp)
            val right = notice.right
            ticker = CatSpace.ledge("ticker", right-w, h.top.toFloat(), right.toFloat(), h.bottom.toFloat(), dp, .78f*dp)
            if (ticker != null) notice.right -= w.toInt()
        }
        return CatPlaces(rails.toList(), notice.takeIf { it.width() > dp*70 }, ticker)
    }
}
