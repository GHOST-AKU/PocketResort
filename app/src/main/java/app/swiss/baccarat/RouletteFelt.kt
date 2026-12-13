package app.swiss.baccarat

import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import app.swiss.baccarat.table.Palette

internal fun UiKit.rouletteTable(
    table: RouletteState,
    landscape: Boolean,
    compact: Boolean,
    onBet: ((RouletteBet) -> Unit)?,
    onCombinations: (() -> Unit)?,
): View {
    val straight = RouletteRules.options(RouletteKind.STRAIGHT)
    val columns = RouletteRules.options(RouletteKind.COLUMN)
    val dozens = RouletteRules.options(RouletteKind.DOZEN)
    val ranges = RouletteRules.options(RouletteKind.HIGH_LOW)
    val parity = RouletteRules.options(RouletteKind.PARITY)
    val colors = RouletteRules.options(RouletteKind.COLOR)
    val outside = listOf(ranges[0], parity[1], colors[0], colors[1], parity[0], ranges[1])
    val pocketWon = table.history.firstOrNull()?.pocket

    fun spot(bet: RouletteBet, title: String = bet.label): View {
        val stake = table.pending[bet] ?: 0L
        val number = bet.kind == RouletteKind.STRAIGHT
        val colored = number || bet.kind == RouletteKind.COLOR
        val winning = number && bet.pockets.first() == pocketWon
        val fill = if (colored) RouletteRules.color(bet.pockets.first()).ink else Palette.card
        val foreground = if (colored) Palette.card else Palette.ink
        val label = text(title, if (number) if (compact) 15f else 19f else 11f,
            foreground, bold = true, mono = number, gravity = Gravity.CENTER, lines = 2)
        val description = buildString {
            append("${bet.title}，净赔 ${bet.kind.odds} 比 1")
            if (winning) append("，上一局开出")
            if (stake > 0) append("，已押 $stake 筹码")
        }
        return FrameLayout(context).apply {
            val action: (() -> Unit)? = onBet?.let { listener -> { listener(bet) } }
            press(action, description, fill, border = Palette.card, stroke = if (winning) 2 else 0, light = colored)
            isSelected = stake > 0
            label.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            addView(label, FrameLayout.LayoutParams(MATCH, MATCH).apply {
                if (stake > 0) bottomMargin = dp(16)
            })
            if (stake > 0) {
                val marker = text(if (stake < 1_000) stake.toString() else "+", 8f,
                    if (colored) fill else Palette.card, bold = true, mono = true, gravity = Gravity.CENTER).apply {
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(if (colored) Palette.card else Palette.red)
                        setStroke(dp(1), if (colored) 0xffb99c76.toInt() else Palette.card)
                    }
                    importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                }
                addView(marker, FrameLayout.LayoutParams(dp(16), dp(16), Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL).apply {
                    bottomMargin = dp(1)
                })
            }
        }
    }

    fun LinearLayout.pockets(bets: List<RouletteBet>, title: (RouletteBet) -> String = { it.label }) {
        for ((index, bet) in bets.withIndex()) {
            if (index > 0) gap(1)
            flex(spot(bet, title(bet)))
        }
    }

    fun columnTitle(bet: RouletteBet) = "${bet.pockets.first()} 列"

    fun tableCaption(title: String) = text(title, 10f, Palette.muted, bold = true,
        gravity = Gravity.CENTER).apply { setBackgroundColor(Palette.panel) }

    fun landscapeGrid(): View {
        val zeroWidth = if (compact) 29 else 38
        val columnWidth = if (compact) 33 else 46
        return column().apply {
            setBackgroundColor(Palette.ink)
            pad(1, 1)
            flex(row().apply {
                put(spot(straight[0]), zeroWidth, MATCH)
                gap(1)
                flex(column().apply {
                    for (first in 3 downTo 1) {
                        if (first < 3) gap(1)
                        flex(row().apply { pockets((first..36 step 3).map(straight::get)) })
                    }
                })
                gap(1)
                put(column().apply {
                    for (index in columns.indices.reversed()) {
                        if (index < columns.lastIndex) gap(1)
                        flex(spot(columns[index], columnTitle(columns[index])))
                    }
                }, columnWidth, MATCH)
            }, MATCH, 3.3f)
            for ((index, rail) in listOf(dozens, outside).withIndex()) {
                gap(1)
                flex(row().apply {
                    put(tableCaption(if (index == 0) "打注" else "场外"), zeroWidth, MATCH)
                    gap(1)
                    flex(row().apply { pockets(rail) })
                    gap(1)
                    put(tableCaption(if (index == 0) "2:1" else "1:1"), columnWidth, MATCH)
                })
            }
        }
    }

    fun portraitGrid(): View {
        val height = if (compact) 35 else 39
        val outsideWeight = 1.15f
        val dozenWeight = 0.90f
        return column().apply {
            setBackgroundColor(Palette.ink)
            pad(1, 1)
            put(row().apply {
                flex(tableCaption("场外"), MATCH, outsideWeight)
                gap(1)
                flex(tableCaption("打注"), MATCH, dozenWeight)
                gap(1)
                flex(spot(straight[0]), MATCH, 3f)
            }, MATCH, height)
            gap(1)
            val numberHeight = dp(height)
            val separator = dp(1)
            addView(row().apply {
                flex(column().apply {
                    for ((index, bet) in outside.withIndex()) {
                        if (index > 0) gap(1)
                        flex(spot(bet, bet.label.replace(' ', '\n')))
                    }
                }, MATCH, outsideWeight)
                gap(1)
                flex(column().apply {
                    for ((index, bet) in dozens.withIndex()) {
                        if (index > 0) gap(1)
                        flex(spot(bet))
                    }
                }, MATCH, dozenWeight)
                gap(1)
                flex(column().apply {
                    straight.drop(1).chunked(3).forEachIndexed { index, bets ->
                        if (index > 0) gap(1)
                        expandTableArea(this, row().apply { pockets(bets) }, height)
                    }
                }, MATCH, 3f)
            }, LinearLayout.LayoutParams(MATCH, numberHeight * 12 + separator * 11, 1f))
            gap(1)
            put(row().apply {
                flex(tableCaption("1:1"), MATCH, outsideWeight)
                gap(1)
                flex(tableCaption("2:1"), MATCH, dozenWeight)
                gap(1)
                flex(row().apply { pockets(columns, ::columnTitle) }, MATCH, 3f)
            }, MATCH, height)
        }
    }

    return column().apply {
        put(row().apply {
            put(text("下注桌", 16f, bold = true), WRAP, MATCH)
            gap(9)
            flex(label("单号 35:1", 10f), MATCH)
            put(textButton("组合下注 ›", onCombinations).apply {
                setTextColor(Palette.red)
                contentDescription = "组合下注"
            }, 88, MATCH)
        }, MATCH, if (compact) 34 else 40)
        if (landscape) flex(landscapeGrid()) else expandTableArea(this, portraitGrid())
    }
}
