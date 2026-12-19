package app.swiss.baccarat

import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import app.swiss.baccarat.table.Palette

internal fun UiKit.instantCover(kind: ScratchKind, beside: Boolean, compact: Boolean, artHeight: Int, open: () -> Unit): View =
    ticketPaper {
        press(open, "${kind.title}，${amount(kind.price)} 筹码，查看票面", fill = Palette.card,
            border = Palette.line, stroke = 1)
        val art = LotteryTicketArt(context, kind)
        val caption = column().apply {
            gravity = Gravity.CENTER_VERTICAL
            pad(12, if (compact) 8 else 12)
            put(label(kind.subtitle, 9f, kind.ticketInk()))
            gap(5)
            put(text(kind.title, if (compact) 19f else 24f, Palette.ink, bold = true, lines = 2))
            gap(4)
            put(text(coverRule(kind), 12f, Palette.muted, lines = 3))
        }
        if (beside) {
            expandTableArea(this, row().apply {
                flex(art, MATCH, .59f)
                flex(caption)
            })
        } else {
            expandTableArea(this, art, artHeight)
            put(caption)
        }
        put(TicketPerforation(context), MATCH, 10)
        put(row().apply {
            pad(12)
            flex(label("${amount(kind.price)} 筹码 / 张", 11f, kind.ticketInk()), WRAP)
            put(text("查看票面", 11f, Palette.ink, bold = true), WRAP)
            gap(4)
            put(icon(Glyph.NEXT, kind.ticketInk(), 15), 18, MATCH)
        }, MATCH, 36)
    }

internal fun UiKit.instantRules(kind: ScratchKind) = ticketPaper {
    val tone = kind.ticketInk()
    put(ticketBand("玩法与奖级", "返还含票价", tone))
    put(text(kind.rule, 13f, Palette.ink, lines = 5).apply { pad(12, 10) })
    rule(Palette.line)
    if (kind == ScratchKind.LEGACY) {
        val prizes = ScratchRules.legacyPrizes()
        for (hits in 3..7) {
            if (hits > 3) rule(Palette.grid)
            expandTableArea(this, ticketLine(if (hits == 7) "7–9 格命中" else "$hits 格命中", "${count(prizes[hits])} 筹码"))
        }
    } else {
        put(oddsLine(if (kind == ScratchKind.TREASURE) "票面" else "条件", "返还", "概率", header = true))
        for (tier in ScratchRules.tiers(kind)) {
            rule(Palette.grid)
            val condition = if (kind == ScratchKind.TREASURE && tier.chips == 0) "全为空箱" else tier.condition
            expandTableArea(this, oddsLine(condition, "${count(tier.chips)}", "${tier.weight}%"))
        }
        rule(Palette.line)
        put(text("理论返还率 90% · 每张独立", 12f, Palette.muted, lines = 2).apply { pad(12, 9) })
    }
}

private fun UiKit.oddsLine(condition: String, chips: String, odds: String, header: Boolean = false): View = row().apply {
    setBackgroundColor(if (header) Palette.panel else Palette.card)
    pad(12, 6)
    minimumHeight = dp(if (header) 26 else 32)
    val color = if (header) Palette.muted else Palette.ink
    val size = if (header) 11f else 13f
    flex(text(condition, size, color, lines = 2), WRAP)
    put(text(chips, size, color, bold = !header, mono = true, gravity = Gravity.END), 54, WRAP)
    put(text(odds, size, color, mono = true, gravity = Gravity.END), 49, WRAP)
}

private fun coverRule(kind: ScratchKind) = when (kind) {
    ScratchKind.TRIPLE -> "刮 6 枚印章，找出三枚一样的。"
    ScratchKind.ROOM -> "拿到钥匙，在五扇门里找同号房。"
    ScratchKind.TREASURE -> "选航线，沿地图开箱，把筹码带回岸。"
    ScratchKind.STARS -> "九格找星星，横竖斜都能连线。"
    ScratchKind.SUM -> "六格数字相加，挑战正好 21 点。"
    ScratchKind.EXPRESS -> "揭开三列筹码和倍数，逐列相乘。"
    ScratchKind.LEGACY -> kind.rule
}

internal fun ScratchTicket.statusText() = when {
    !started -> "未揭晓"
    !complete -> "刮奖中 · $revealedCount/${kind.cells}"
    !settled -> "待入账"
    payout == 0L -> "未中奖"
    payout == price -> "回本"
    else -> "已返还 ${amount(payout)} 筹码"
}

internal fun ScratchTicket.playNote(): String {
    if (complete) {
        if (!settled) return "离开牌桌后自动入账"
        val detail = when (kind) {
            ScratchKind.STARS -> "连成 ${ScratchRules.lines.count { line -> line.all { faces[it] == 1 } }} 条线"
            ScratchKind.SUM -> "合计 ${faces.sum()} 点"
            ScratchKind.EXPRESS -> (0..2).joinToString(" + ") { (faces[it] * faces[it + 3]).toString() }
            else -> "本票"
        }
        return "$detail · 净输赢 ${signedAmount(payout - price)} 筹码"
    }
    val progress = "整格已揭晓 $revealedCount/${kind.cells}"
    return when (kind) {
        ScratchKind.TRIPLE -> {
            val stamps = faces.filterIndexed { index, _ -> isRevealed(index) }.groupingBy { it }.eachCount()
            val highest = stamps.maxByOrNull { it.value }
            if (highest != null && highest.value >= 2) {
                "$progress · ${ScratchSymbol.entries[highest.key].title} ×${highest.value}"
            } else progress
        }
        ScratchKind.ROOM -> when {
            !isRevealed(0) -> "$progress · 先刮钥匙房号"
            faces.indices.any { isMatch(it) } -> "$progress · 已找到同号房"
            else -> "$progress · 找 ${faces[0]} 号房"
        }
        ScratchKind.TREASURE -> {
            val seen = faces.filterIndexed { index, _ -> isRevealed(index) }.sum()
            "$progress · 宝箱累计 $seen 筹码"
        }
        ScratchKind.STARS -> {
            val n = ScratchRules.lines.count { line -> line.all { isRevealed(it) && faces[it] == 1 } }
            "$progress · 已连 $n 条线"
        }
        ScratchKind.SUM -> "$progress · 合计 ${faces.indices.filter { isRevealed(it) }.sumOf { faces[it] }} 点"
        ScratchKind.EXPRESS -> {
            val sum = (0..2).filter { isRevealed(it) && isRevealed(it + 3) }.sumOf { faces[it] * faces[it + 3] }
            "$progress · 已配对 $sum 筹码"
        }
        ScratchKind.LEGACY -> "$progress · ${faces.indices.count { isMatch(it) }} 格命中"
    }
}
