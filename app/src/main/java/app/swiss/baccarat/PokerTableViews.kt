package app.swiss.baccarat

import android.view.View
import android.widget.LinearLayout
import app.swiss.baccarat.table.CardView
import app.swiss.baccarat.table.Palette

internal fun UiKit.pokerCards(
    cards: List<Card?>,
    height: Int,
    columns: Int = cards.size,
    marked: Set<Int> = emptySet(),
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
                    flex(CardView(context, card, selected).apply {
                        if (click != null && card != null) {
                            press({ click(index) }, "${card.symbol}${card.label}，" + if (selected) "已选为小手" else "可选为小手",
                                fill = if (selected) Palette.onRed else Palette.panel)
                            isSelected = selected
                        }
                    })
                }
            }
        }, MATCH, height)
    }
}

internal fun UiKit.pokerSection(title: String, detail: String, cards: View): LinearLayout = column().apply {
    put(tableTitle(title, detail))
    put(cards)
}
