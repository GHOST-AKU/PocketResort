package app.swiss.baccarat

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView
import androidx.core.graphics.ColorUtils
import kotlin.math.min

internal fun showDrinkNotice(host: FrameLayout, label: String) {
    host.findViewWithTag<View>("lounge_notice")?.let(host::removeView)
    val units = UiKit(host.context)
    val notice = TextView(host.context).apply {
        tag = "lounge_notice"
        text = "桌边赠饮 · $label"
        textSize = 12f
        setTextColor(LobbyPalette.ink)
        gravity = Gravity.CENTER
        setPadding(units.dp(9), units.dp(6), units.dp(9), units.dp(6))
        background = GradientDrawable().apply {
            setColor(LobbyPalette.card)
            setStroke(units.dp(1), LobbyPalette.line)
            cornerRadius = units.dp(5).toFloat()
        }
        accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
    }
    host.addView(notice, FrameLayout.LayoutParams(WRAP, WRAP, Gravity.TOP or Gravity.END).apply {
        topMargin = units.dp(47)
        marginEnd = units.dp(8)
    })
    host.postDelayed({ host.removeView(notice) }, 2_800)
}
