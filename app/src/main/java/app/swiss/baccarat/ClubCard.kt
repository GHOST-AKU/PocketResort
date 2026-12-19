package app.swiss.baccarat

import android.content.Context
import android.graphics.ColorMatrixColorFilter

/** The room key and membership card share the same hand-pixelled bay.
 * Map the warm sky to other times of day without filtering the pixel edges. */
internal fun clubBay(context: Context, finish: ClubTier) = BayView(context).apply {
    val matrix = when (finish) {
        ClubTier.BAY -> null
        ClubTier.LAGOON -> floatArrayOf(
            0.08f, .26f, .66f, 0f, 0f,
            .67f, .33f, 0f, 0f, 0f,
            .42f, .12f, .46f, 0f, 0f,
            0f, 0f, 0f, 1f, 0f)
        ClubTier.PEARL -> floatArrayOf(
            .3f, .42f, .28f, 0f, 0f,
            .15f, .65f, .2f, 0f, 0f,
            .95f, -.45f, .55f, 0f, 0f,
            0f, 0f, 0f, 1f, 0f)
        ClubTier.CROWN -> floatArrayOf(
            .95f, .2f, 0f, 0f, 0f,
            .44f, .58f, 0f, 0f, 0f,
            -.26f, .65f, .49f, 0f, 0f,
            0f, 0f, 0f, 1f, 0f)
    }
    if (matrix != null) colorFilter = ColorMatrixColorFilter(matrix)
}
