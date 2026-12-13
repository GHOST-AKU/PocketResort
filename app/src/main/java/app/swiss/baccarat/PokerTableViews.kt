package app.swiss.baccarat

import android.view.View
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
    val placeholder = if (emptySlots) "—" else null
    cards.withIndex().chunked(columns).forEachIndexed { rowIndex, rowCards ->
        if (rowIndex > 0) gap(4)
        expandTableArea(this, row().apply {
            for (slot in 0 until columns) {
                if (slot > 0) gap(2)
                val entry = rowCards.getOrNull(slot)
                if (entry == null) {
                    flex(View(context))
                } else {
                    val (index, card) = entry
                    val selected = index in marked
                    val face = CardView(context, card, selected, emptyLabel = placeholder).apply {
                        if (click != null && card != null) {
                            press({ click(index) }, "${card.symbol}${card.label}，" + if (selected) "点按收回大手" else "点按移入小手",
                                fill = if (selected) Palette.onRed else Palette.panel)
                            isSelected = selected
                        }
                    }
                    flex(face)
                }
            }
        }, height)
    }
}
