package app.swiss.baccarat

import kotlin.math.*

/** All coordinates are local to android.R.id.content, in pixels. The actor
 * moves within one connected safe surface. Portals link disconnected surfaces. */
internal data class CatSpace(
    val key: String, val left: Float, val top: Float, val right: Float, val bottom: Float,
    val floor: Float, val scale: Float, val rail: Float = floor, val small: Boolean = false,
) {
    val start get() = left + (if (small) 21 else 43) * scale
    val end get() = right - (if (small) 21 else 43) * scale
    val length get() = (end - start).coerceAtLeast(0f)
    val canJump get() = !small && length >= 22 * scale && floor - top >= 64 * scale
    val drapes get() = floor + 25 * scale <= bottom
    fun x(fraction: Float) = start + length * fraction.coerceIn(0f, 1f)
    fun closest(y: Float) = if (abs(y - rail) < abs(y - floor)) rail else floor
    fun distance(x: Float, y: Float) = hypot(x - x.coerceIn(left, right), y - closest(y))

    companion object {
        fun ledge(key: String, l: Float, t: Float, r: Float, b: Float, density: Float,
                  maxPixel: Float, overhang: Float = 0f): CatSpace? {
            val width = r - l
            val height = b - t - overhang
            val normal = minOf(width / 87f, height / 58f, maxPixel)
            val small = normal < .66f * density
            val unit = if (small) minOf(width / 44f, height / 40f, maxPixel) else normal
            if (unit < .53f * density) return null
            return CatSpace(key, l, t, r, b, b - overhang - unit * 3, unit, small = small)
        }

        /** Complement of the union of the actual occupied runs, including buttons. */
        fun gaps(left: Int, right: Int, blocks: List<IntRange>, margin: Int): List<IntRange> = buildList {
            var x = left
            for (range in blocks.sortedBy { it.first }) {
                val edge = (range.first - margin).coerceAtMost(right)
                if (edge > x) add(x until edge)
                x = max(x, range.last + margin + 1)
            }
            if (x < right) add(x until right)
        }
    }
}

internal data class CatFrame(
    val pose: CatPose, val index: Int, val x: Float, val y: Float, val leftward: Boolean,
    val ground: Float = y, val reveal: Float = 1f, val impulse: Float = 0f,
)

/** Personality travels between windows. No View, Context or callback survives here. */
internal data class CatMemory(
    var fraction: Float = .72f, var leftward: Boolean = true, var asleep: Boolean = false,
)

/** Frame selection and root motion. Legs are drawn into individual frames, and
 * the take-off, apex and compression keys are kept in sync with the trajectory. */
internal data class CatBeat(
    val pose: CatPose, val duration: Long, val target: Float, val height: Float,
    val loops: Int = 1, val reverse: Boolean = false, val doorway: Int = 0,
) {
    fun frame(elapsed: Long, from: Float, floor: Float, facing: Boolean, zone: CatSpace): CatFrame {
        val t = (elapsed.toFloat() / duration).coerceIn(0f, 1f)
        val phase = if (t >= 1f) .99999f else (t * loops) % 1f
        var key = (phase * pose.count).toInt()
        if (reverse) key = pose.count - 1 - key
        val jump = pose == CatPose.JUMP
        val travel = if (jump) ((t - .235f) / .405f).coerceIn(0f, 1f) else t
        val ease = if (jump) travel else travel * travel * (3f - 2f * travel)
        val x = from + (target - from) * ease
        val ground = floor + (height - floor) * travel
        val room = (min(floor, height) - zone.top - 57 * zone.scale).coerceAtLeast(0f)
        val arc = if (jump) min(room, 14 * zone.scale + abs(target - from) * .14f) else 0f
        val y = ground - arc * 4 * travel * (1 - travel)
        val reveal = when (doorway) {
            1 -> 1 - (1 - t).pow(3)
            -1 -> 1 - t * t
            else -> 1f
        }
        val impact = if (jump && t > .63f) sin((t - .63f) * PI.toFloat() / .37f) else 0f
        return CatFrame(pose, key, x, y, facing, ground, reveal, impact)
    }
}
