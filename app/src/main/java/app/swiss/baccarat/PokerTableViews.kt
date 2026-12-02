package app.swiss.baccarat

import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import app.swiss.baccarat.table.CardView
import app.swiss.baccarat.table.Palette

internal fun UiKit.pokerCards(
    cards: List<Card?>,
    height: Int,
    columns: Int = cards.size,
    marked: Set<Int> = emptySet(),
    emptySlots: Boolean = false,
    click: ((Int) -> Unit)? = null,
): View = column().apply {
    pad(8, 3)
    cards.withIndex().chunked(columns).forEachIndexed { rowIndex, rowCards ->
        if (rowIndex > 0) gap(4)
        put(row().apply {
            for (slot in 0 until columns) {
                if (slot > 0) gap(2)
                val entry = rowCards.getOrNull(slot)
                if (entry == null) {
                    flex(View(context))
                } else {
                    val (index, card) = entry
                    val selected = index in marked
                    val face = if (card == null && emptySlots) {
                        text("—", 11f, Palette.muted, gravity = Gravity.CENTER).apply {
                            background = GradientDrawable().apply {
                                setColor(Palette.panel)
                                setStroke(dp(1), Palette.line)
                                cornerRadius = dp(4).toFloat()
                            }
                            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                        }
                    } else CardView(context, card, selected).apply {
                        if (click != null && card != null) {
                            press({ click(index) }, "${card.symbol}${card.label}，" + if (selected) "点按收回大手" else "点按移入小手",
                                fill = if (selected) Palette.onRed else Palette.panel)
                            isSelected = selected
                        }
                    }
                    flex(face)
                }
            }
        }, MATCH, height)
    }
}
