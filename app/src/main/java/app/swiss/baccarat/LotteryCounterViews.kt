package app.swiss.baccarat

import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.accessibility.AccessibilityManager
import android.widget.LinearLayout
import android.widget.TextView
import app.swiss.baccarat.table.Palette

internal fun UiKit.ticketPaper(content: LinearLayout.() -> Unit) = column().apply {
    background = GradientDrawable().apply {
        setColor(Palette.card)
        setStroke(dp(1), Palette.line)
    }
    setPadding(dp(1), dp(1), dp(1), dp(1))
    content()
}

internal fun UiKit.ticketBand(title: String, detail: String, ink: Int = Palette.ink): View = row().apply {
    setBackgroundColor(ink)
    pad(12, 8)
    minimumHeight = dp(36)
    flex(text(title, 14f, Palette.card, bold = true, lines = 2), WRAP)
    if (detail.isNotEmpty()) {
        gap(8)
        put(label(detail, 10f, Palette.card), WRAP)
    }
}

internal fun UiKit.ticketLine(caption: String, value: String): View = row().apply {
    pad(12, 7)
    minimumHeight = dp(34)
    flex(text(caption, 12f, Palette.muted, lines = 2), WRAP)
    gap(8)
    put(text(value, 13f, Palette.ink, bold = true, mono = true, lines = 2, gravity = Gravity.END), WRAP)
}

internal fun UiKit.ticketStub(left: String, right: String): View = row().apply {
    pad(12, 6)
    flex(label(left, 10f, Palette.muted), WRAP)
    gap(6)
    put(label(right, 11f, Palette.ink), WRAP)
}

internal class LotteryNumberPad(
    private val ui: UiKit,
    private val metrics: Metrics,
    initial: IntArray,
    initialCursor: Int,
    private val onEdit: (IntArray, Int) -> Unit,
) : LinearLayout(ui.context) {
    private val values = initial.copyOf()
    private var cursor = initialCursor
    private val slots = mutableListOf<TextView>()
    private val captions = listOf("百位", "十位", "个位")

    init {
        orientation = VERTICAL
        with(ui) {
            pad(12, if (metrics.compact) 6 else 10)
            expandTableArea(this@LotteryNumberPad, row().apply {
                captions.forEachIndexed { index, caption ->
                    if (index > 0) gap(5)
                    flex(column().apply {
                        put(text(caption, 11f, Palette.muted, gravity = Gravity.CENTER))
                        gap(4)
                        expandTableArea(this, text("", if (metrics.compact) 28f else 37f, Palette.ink, bold = true,
                            mono = true, gravity = Gravity.CENTER).also(slots::add),
                            if (metrics.compact) 48 else 66)
                    })
                }
            }, if (metrics.compact) 70 else 88)
            gap(8)
            expandTableArea(this@LotteryNumberPad, numberGrid((0..9).map { digit ->
                choice(digit.toString(), "数字 $digit", false) { enter(digit) }.apply {
                    cornerRadius = dp(4)
                    textSize = 16f
                }
            }, 5, 48, spacing = 5, fill = true), 101)
            put(row().apply {
                flex(textButton("清空号码") {
                    values.fill(-1)
                    changeCursor(0)
                })
                gap(5)
                flex(button("机选", Glyph.SHOE, small = true) {
                    for (index in values.indices) values[index] = NumberDraw.nextInt(10)
                    changeCursor(0)
                })
            }, MATCH, 48)
        }
        showSlots()
    }

    private fun enter(digit: Int) {
        values[cursor] = digit
        val next = (1..3).map { (cursor + it) % 3 }.firstOrNull { values[it] == -1 } ?: (cursor + 1) % 3
        changeCursor(next)
    }

    private fun changeCursor(next: Int) {
        cursor = next
        showSlots()
        onEdit(values.copyOf(), cursor)
    }

    private fun showSlots() = with(ui) {
        slots.forEachIndexed { index, digit ->
            val value = values[index]
            val selected = index == cursor
            val entered = value >= 0
            digit.text = if (entered) value.toString() else "–"
            digit.setTextColor(if (selected) Palette.red else if (entered) Palette.ink else Palette.muted)
            digit.press({ changeCursor(index) }, "${captions[index]}，${if (entered) value else "未选"}",
                fill = if (selected) Palette.onRed else Palette.panel,
                border = if (selected) Palette.red else Palette.line, stroke = if (selected) 2 else 1, radius = 3)
            digit.isSelected = selected
        }
    }
}

internal class DrawNumberReveal(
    private val ui: UiKit,
    private val pick: DrawPick,
) : LinearLayout(ui.context) {
    private val values = pick.tokens()
    private val digits = mutableListOf<TextView>()
    private var step = 0
    private val turn = object : Runnable {
        override fun run() {
            val digit = digits[step]
            digit.text = values[step]
            digit.alpha = .55f
            digit.translationY = ui.dp(6).toFloat()
            digit.animate().alpha(1f).translationY(0f).setDuration(160).start()
            step++
            if (step < digits.size) postDelayed(this, 270)
            else finishReveal(announce = true)
        }
    }

    init {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES
        with(ui) {
            values.forEachIndexed { index, value ->
                if (index > 0) gap(5)
                val digit = text(value, if (pick.game == DrawGame.THREE) 26f else 15f, Palette.card, bold = true, mono = true,
                    gravity = Gravity.CENTER).apply {
                    setBackgroundColor(if (pick.game == DrawGame.THREE) Palette.ink else pick.game.zoneColor(index >= pick.main.size))
                    importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
                }
                digits.add(digit)
                flex(digit)
            }
        }
        finishReveal()
    }

    fun play(motion: Boolean) {
        removeCallbacks(turn)
        val screenReader = context.getSystemService(AccessibilityManager::class.java)?.isTouchExplorationEnabled == true
        if (!motion || screenReader) {
            finishReveal(announce = true)
            return
        }
        step = 0
        contentDescription = "正在揭晓开奖号码"
        digits.forEach {
            it.animate().cancel()
            it.alpha = 1f
            it.translationY = 0f
            it.text = "–"
        }
        postDelayed(turn, 130L)
    }

    private fun finishReveal(announce: Boolean = false) {
        digits.forEachIndexed { index, digit -> digit.text = values[index] }
        val description = "开奖号码 ${pick.display()}"
        contentDescription = description
        if (announce) announceForAccessibility(description)
    }

    override fun onDetachedFromWindow() {
        removeCallbacks(turn)
        digits.forEach { it.animate().cancel() }
        super.onDetachedFromWindow()
    }
}
