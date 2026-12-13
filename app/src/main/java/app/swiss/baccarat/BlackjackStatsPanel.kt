package app.swiss.baccarat

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.view.View
import android.widget.LinearLayout
import app.swiss.baccarat.table.Palette

internal class BlackjackStatsPanel(
    private val ui: UiKit,
    private val metrics: Metrics,
    private val stats: BlackjackStatistics,
) {
    private val inset get() = if (metrics.wide) 9 else metrics.gutter

    private fun LinearLayout.firstHandGuide() {
        with(ui) {
            for ((key, value) in listOf("目标" to "接近 21 点且不爆牌", "A" to "1 或 11 点", "J、Q、K" to "每张 10 点", "要牌" to "再拿一张", "停牌" to "保留当前点数")) {
                rule(Palette.line)
                expandTableArea(this@firstHandGuide, infoRow(key, value))
            }
        }
    }

    fun view(): View = with(ui) {
        sidebar {
            if (stats.rounds == 0) {
                put(section("暂无结算记录") {
                    put(text("完成一局后可查看余额走势、胜负结果和手牌点数。", 12f, Palette.muted, lines = 3))
                })
                firstHandGuide()
            } else {
                expandTableArea(this, balance(compact = metrics.wide))
                rule(Palette.line)
                put(outcomes())
                rule(Palette.line)
                put(points())
            }
        }
    }

    fun overview(): View = with(ui) {
        sidebar {
            put(outcomes())
            rule(Palette.line)
            if (stats.rounds > 0) {
                expandTableArea(this, balance())
            } else {
                put(section("筹码余额走势") {
                    put(text("首局结算后显示筹码变化。", 12f, Palette.muted, lines = 2))
                })
                firstHandGuide()
            }
        }
    }

    fun history(rounds: List<BlackjackRoundRecord>): View = with(ui) {
        sidebar {
            if (rounds.isEmpty()) {
                put(section("暂无结算记录") {
                    put(text("结算后的手牌点数和筹码变动会显示在这里。", 12f, Palette.muted, lines = 3))
                })
                firstHandGuide()
            }
            for (round in rounds.asReversed().take(60)) {
                val net = round.balanceAfter - round.balanceBefore
                put(column().apply {
                    pad(inset, 8)
                    put(row().apply {
                        flex(text("第 ${count(round.number)} 局", 13f, Palette.ink, bold = true), WRAP)
                        put(text(signedAmount(net), 14f, if (net > 0) Palette.red else Palette.ink,
                            bold = true, mono = true), WRAP, WRAP)
                    })
                    gap(4)
                    put(text(round.hands.joinToString(" · ") { "${it.points} 点 ${result(it.status)}" },
                        11f, Palette.muted, lines = 3))
                })
                rule(Palette.line)
            }
            if (rounds.size > 60) {
                put(text("显示最近 60 局", 11f, Palette.muted).apply { pad(inset, 7) })
            }
        }
    }

    private fun result(status: BlackjackStatus): String = when (status) {
        BlackjackStatus.BLACKJACK -> "黑杰克"
        BlackjackStatus.WIN -> "胜出"
        BlackjackStatus.LOSE -> "落败"
        BlackjackStatus.PUSH -> "和局"
        BlackjackStatus.BUST -> "爆牌"
        BlackjackStatus.SURRENDER -> "投降"
        BlackjackStatus.STAND -> "停牌"
        BlackjackStatus.ACTIVE -> "进行中"
    }

    private fun sidebar(content: LinearLayout.() -> Unit): View = with(ui) {
        bodyScroll(column().apply {
            setBackgroundColor(Palette.card)
            put(column().apply {
                setBackgroundColor(Palette.road)
                pad(inset, 4)
                put(text("已记录 ${count(stats.rounds)} 局 · ${count(stats.hands)} 手", 12f, Palette.ink,
                    bold = true, lines = 2))
                if (stats.unrecordedRounds > 0) {
                    gap(3)
                    put(text("早期 ${count(stats.unrecordedRounds)} 局未保存明细。", 11f, Palette.muted, lines = 2))
                }
            })
            rule(Palette.line)
            content()
        })
    }

    private fun balance(compact: Boolean = false) = with(ui) {
        val trend = stats.trend
        val first = trend.balances.first()
        val last = trend.balances.last()
        val low = trend.balances.min()
        val high = trend.balances.max()
        section("筹码余额走势") {
            if (!compact) {
                val range = if (trend.firstRound == trend.lastRound) "第 ${count(trend.lastRound)} 局"
                    else "第 ${count(trend.firstRound)}–${count(trend.lastRound)} 局"
                put(text("$range · 含保险", 10f, Palette.muted, lines = 2))
            }
            put(text("最高 ${amount(high)} · 最低 ${amount(low)}", 10f, Palette.muted, lines = 2, mono = true))
            gap(4)
            val chartHeight = when {
                metrics.roomyTable -> ((metrics.height - 210) * (if (compact) .24f else .40f)).toInt().coerceAtLeast(38)
                metrics.short || compact -> 26
                metrics.wide -> 30
                else -> 100
            }
            expandTableArea(this, BlackjackBalanceChart(context, trend.balances), chartHeight)
            if (!compact) {
                gap(5)
                put(row().apply {
                    flex(balanceValue("起点", first), WRAP)
                    gap(6)
                    flex(balanceValue("期末", last), WRAP)
                    gap(6)
                    flex(balanceValue("净变动", last - first, signed = true), WRAP)
                })
            }
        }
    }

    private fun balanceValue(label: String, value: Long, signed: Boolean = false) = with(ui) {
        column().apply {
            put(text(label, if (metrics.wide) 9f else 11f, Palette.muted, lines = 2))
            gap(3)
            val number = if (signed) signedAmount(value) else amount(value)
            put(text(number, if (metrics.wide || metrics.narrow) 13f else 15f, bold = true, mono = true, lines = 2).apply {
                contentDescription = "$number 筹码"
            })
        }
    }

    private fun outcomes() = with(ui) {
        section("按手胜负", sideLabel = metrics.wide) {
            distribution(listOf("胜出", "落败", "和局"), stats.outcomes, listOf(Palette.red, Palette.ink, Palette.muted))
        }
    }

    private fun points() = with(ui) {
        section("最终手牌点数", sideLabel = metrics.wide) {
            val titles = if (metrics.wide) listOf("≤16", "17–20", "21", "≥22")
                else listOf("16 点及以下", "17–20 点", "21 点", "爆牌（22 点及以上）")
            distribution(titles, stats.points, listOf(Palette.ink, Palette.ink, Palette.red, Palette.ink))
        }
    }

    private fun section(title: String, sideLabel: Boolean = false, content: LinearLayout.() -> Unit) = with(ui) {
        val heading = text(title, if (metrics.wide) 14f else 18f, Palette.ink, bold = true, lines = 2)
        if (sideLabel) row().apply {
            pad(inset, 4)
            put(heading, 63, WRAP)
            gap(5)
            flex(column().apply(content), WRAP)
        } else column().apply {
            pad(inset, if (metrics.wide) 4 else 12)
            put(heading)
            gap(4)
            content()
        }
    }

    private fun LinearLayout.distribution(titles: List<String>, values: List<Int>, colors: List<Int>) = with(ui) {
        val total = values.sum().coerceAtLeast(1)
        if (metrics.wide) {
            put(row().apply {
                titles.forEachIndexed { index, title ->
                    if (index > 0) gap(6)
                    val value = values[index]
                    flex(column().apply {
                        put(text(title, 10f, Palette.muted, lines = 2))
                        put(text("${count(value)} 手", 12f, colors[index], bold = true, mono = true, lines = 2))
                        gap(3)
                        put(distributionBar(value, total, colors[index]), MATCH, 4)
                    }, WRAP)
                }
            })
        } else {
            titles.forEachIndexed { index, title ->
                val value = values[index]
                if (index > 0) gap(3)
                put(row().apply {
                    put(text(title, 11f, Palette.ink, lines = 2), 104, WRAP)
                    gap(4)
                    flex(distributionBar(value, total, colors[index]), 5)
                    gap(6)
                    put(text("${count(value)} 手", 10f, Palette.ink, bold = true, mono = true), WRAP, WRAP)
                })
            }
        }
    }

    private fun distributionBar(value: Int, total: Int, color: Int): View = with(ui) {
        row().apply {
            setBackgroundColor(Palette.grid)
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
            if (value > 0) flex(View(context).apply { setBackgroundColor(color) }, MATCH, value.toFloat())
            if (total > value) flex(View(context), MATCH, (total - value).toFloat())
        }
    }

}

private class BlackjackBalanceChart(context: Context, private val values: List<Long>) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private val low = values.min().toDouble()
    private val high = values.max().toDouble()
    private val density = resources.displayMetrics.density

    init {
        setBackgroundColor(Palette.road)
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val inset = 5 * density
        val chartWidth = width - inset * 2
        val chartHeight = height - inset * 2
        if (chartWidth <= 0 || chartHeight <= 0) return
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = density
        paint.color = Palette.grid
        for (step in 0..2) {
            val y = inset + chartHeight * step / 2
            canvas.drawLine(inset, y, width - inset, y, paint)
        }

        fun chartY(value: Long): Float {
            val fraction = if (high == low) 0.5 else (value - low) / (high - low)
            return inset + chartHeight * (1 - fraction).toFloat()
        }
        path.reset()
        path.moveTo(inset, chartY(values.first()))
        values.drop(1).forEachIndexed { index, value ->
            path.lineTo(inset + chartWidth * (index + 1) / values.lastIndex, chartY(value))
        }
        paint.color = Palette.red
        paint.strokeWidth = 2 * density
        paint.strokeJoin = Paint.Join.ROUND
        canvas.drawPath(path, paint)
        paint.style = Paint.Style.FILL
        canvas.drawCircle(width - inset, chartY(values.last()), 3 * density, paint)
    }
}
