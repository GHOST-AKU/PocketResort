package app.swiss.baccarat

import kotlin.math.PI
import kotlin.math.sin

internal data class RouletteSpinFrame(val offset: Float, val ballAngle: Float, val ballRadius: Float)

internal class RouletteSpinMotion(previousPocket: Int?, pocket: Int) {
    private val start = previousPocket?.let(RouletteRim::landingOffset) ?: 0f
    private val stop = RouletteRim.landingOffset(pocket)
    private val turns = 720f + (stop - start + 360f) % 360f
    private val startRadius = if (previousPocket == null) TRACK_RADIUS else POCKET_RADIUS

    fun frame(elapsed: Float): RouletteSpinFrame {
        val time = elapsed.coerceIn(0f, 1f)
        if (time == 1f) return RouletteSpinFrame(stop, -90f, POCKET_RADIUS)

        val remaining = 1f - time
        val travel = 1f - remaining * remaining * (1f - .35f * time)
        val launch = smooth(time / .12f)
        val drop = smooth((time - .52f) / .43f)
        val bounce = sin(PI * 4 * drop).toFloat() * (1f - drop) * 5f
        val radius = startRadius + (TRACK_RADIUS - startRadius) * launch -
            (TRACK_RADIUS - POCKET_RADIUS) * drop + bounce
        val angle = -90f + sin(PI * 5 * time).toFloat() * 20f * remaining
        return RouletteSpinFrame(start + turns * travel, angle, radius)
    }

    private fun smooth(value: Float): Float {
        val t = value.coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    companion object {
        const val DURATION_MILLIS = 3_450L
        const val POCKET_RADIUS = 190f
        private const val TRACK_RADIUS = 226f
    }
}
