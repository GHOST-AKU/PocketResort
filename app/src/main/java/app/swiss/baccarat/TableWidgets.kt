package app.swiss.baccarat

import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import app.swiss.baccarat.table.Palette

internal data class TableTab(val title: String, val glyph: Glyph)

internal fun UiKit.tableSidebar(
    tabs: List<TableTab>,
    selected: Int,
    height: Int,
    change: (Int) -> Unit,
    content: View,
    inline: Boolean = false,
): View = column().apply {
    setBackgroundColor(Palette.card)
    put(row().apply {
        tabs.forEachIndexed { index, tab ->
            val active = index == selected
            val tone = if (active) Palette.ink else Palette.muted
            flex(column().apply {
                flex(row().apply {
                    gravity = Gravity.CENTER
                    put(icon(tab.glyph, tone, 13), 14, MATCH)
                    gap(4)
                    put(text(tab.title, 12f, tone, bold = active), WRAP, MATCH)
                })
                put(View(context).apply {
                    setBackgroundColor(if (active) Palette.red else Palette.paper)
                }, MATCH, 3)
                press({ if (!active) change(index) }, tab.title)
                isSelected = active
            })
        }
    }, MATCH, height)
    rule(Palette.ink)
    val pages = SwipeFrame(context) { direction ->
        (selected + direction).takeIf { it in tabs.indices }?.let(change)
    }.apply { addView(content, FrameLayout.LayoutParams(MATCH, MATCH)) }
    if (inline) expandTableArea(this, pages) else flex(pages)
}

internal fun UiKit.expandTableArea(column: LinearLayout, child: View, preferredHeight: Int = WRAP) {
    column.addView(child, LinearLayout.LayoutParams(MATCH, dp(preferredHeight), 1f))
}

// In a wrap-content row with MATCH-height cards, even a 1dp-high spacer
// can become the only child LinearLayout uses to decide the row height.
internal fun UiKit.cardGap(row: LinearLayout, width: Int) {
    row.addView(View(context), LinearLayout.LayoutParams(dp(width), MATCH))
}

internal val Metrics.roomyTable get() = wide && !compact

internal val Metrics.roadRowHeight get() = if (roomyTable) {
    ((height - 210) / 8).coerceIn(29, 66)
} else 21

internal fun UiKit.tableMetadata(left: String, rightLabel: String, value: String): View = row().apply {
    setBackgroundColor(Palette.paper)
    pad(12)
    flex(label(left, 10f, Palette.ink), MATCH)
    gap(7)
    put(label(rightLabel, 10f, Palette.muted), WRAP, MATCH)
    gap(6)
    put(text(value, 16f, Palette.ink, bold = true, mono = true), WRAP, MATCH)
}

internal fun UiKit.sidebarHeading(
    title: String,
    detail: String = "",
    onDetails: (() -> Unit)? = null,
): View = row().apply {
    setBackgroundColor(Palette.road)
    pad(8, 6)
    flex(text(title, 12f, Palette.ink, bold = true, lines = 2), WRAP)
    if (detail.isNotEmpty()) {
        gap(4)
        put(label(detail, 9f, Palette.muted), WRAP, WRAP)
    }
    if (onDetails != null) {
        gap(3)
        put(iconButton(Glyph.LIST, "查看$title", onDetails), 29, 29)
    }
}

internal data class TableMark(val title: String, val tone: Int, val description: String)

internal fun UiKit.tableRoad(marks: List<TableMark>, columns: Int, rows: Int, rowHeight: Int = 21): View = column().apply {
    setBackgroundColor(Palette.line)
    pad(1, 1)
    repeat(rows) { rowIndex ->
        if (rowIndex != 0) { gap(1) }
        expandTableArea(this, row().apply {
            repeat(columns) { columnIndex ->
                if (columnIndex != 0) { gap(1) }
                val mark = marks.getOrNull(columnIndex * rows + rowIndex)
                flex(FrameLayout(context).apply {
                    setBackgroundColor(Palette.road)
                    if (mark != null) {
                        contentDescription = mark.description
                        val size = (rowHeight - 2).coerceIn(19, 29)
                        addView(text(mark.title, if (rowHeight > 30) 13f else 10f, Palette.card, bold = true, mono = true,
                            gravity = Gravity.CENTER).apply {
                            background = GradientDrawable().apply {
                                shape = GradientDrawable.OVAL
                                setColor(mark.tone)
                            }
                        }, FrameLayout.LayoutParams(dp(size), dp(size), Gravity.CENTER))
                    }
                })
            }
        }, rowHeight)
    }
}

internal fun UiKit.tableDistribution(
    labels: List<String>,
    values: List<Int>,
    tones: List<Int>,
    totalCount: Int = values.sum(),
): View = row().apply {
    val total = totalCount.coerceAtLeast(1)
    labels.forEachIndexed { index, label ->
        if (index != 0) {
            gap(5)
            rule(Palette.grid)
            gap(5)
        }
        flex(column().apply {
            put(text(label, 10f, Palette.muted, lines = 2))
            gap(3)
            put(text(count(values[index]), 15f, tones[index], bold = true, mono = true))
            gap(4)
            put(row().apply {
                setBackgroundColor(Palette.grid)
                if (values[index] > 0) {
                    val bar = View(context).apply { setBackgroundColor(tones[index]) }
                    flex(bar, MATCH, values[index].toFloat())
                }
                if (values[index] < total) {
                    flex(View(context), MATCH, (total - values[index]).toFloat())
                }
            }, MATCH, 4)
        }, WRAP)
    }
}
