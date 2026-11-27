package app.swiss.baccarat.table

import app.swiss.baccarat.*

import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.LinearLayout
import android.widget.ListView

internal class ReferencePanels(private val ui: UiKit, private val metrics: Metrics) {
    fun roads(rounds: List<Round>, shoe: Int): View = with(ui) {
        val tight = metrics.compact && metrics.wide
        column().apply {
            setBackgroundColor(Palette.road)
            put(row().apply {
                pad(if (metrics.wide) 9 else 13)
                flex(text("第 ${index(shoe)} 靴", if (tight) 11f else 13f, bold = true), MATCH)
                put(label(if (rounds.isEmpty()) "等待首局" else "${count(rounds.size)} 局", if (tight) 9f else 11f),
                    WRAP, MATCH)
            }, MATCH, if (tight) 29 else 42)
            rule(Palette.line)
            val tracks = listOf(
                Triple("大路", "BIG ROAD", Roads.big(rounds)),
                Triple("大眼路", "BIG EYE", Roads.derived(rounds, 1)),
                Triple("小路", "SMALL", Roads.derived(rounds, 2)),
                Triple("蟑螂路", "COCKROACH", Roads.derived(rounds, 3)),
            )
            tracks.forEachIndexed { index, (title, english, marks) ->
                flex(row().apply {
                    pad(if (metrics.wide) 8 else 12, if (tight) 3 else 6)
                    put(column().apply {
                        gravity = Gravity.CENTER_VERTICAL
                        put(text(title, if (tight) 12f else 15f, bold = true))
                        gap(if (tight) 2 else 4)
                        put(label(english, if (tight) 8f else 10f))
                    }, if (tight) 59 else 84, MATCH)
                    flex(RoadGridView(context, marks, RoadStyle.entries[index]).apply {
                        val latest = if (index == 0) rounds.lastOrNull()?.let {
                            "，最新一局${if (it.hand.winner == Outcome.TIE) "和局" else "${it.hand.winner.title}赢"}"
                        }.orEmpty() else ""
                        contentDescription = "${title}，${marks.size} 个标记$latest"
                    })
                }, weight = if (index == 0) 1.33f else 1f)
                if (index < tracks.lastIndex) rule(Palette.grid)
            }
            rule(Palette.line)
            put(row().apply {
                pad(if (metrics.wide) 8 else 12)
                legend("庄", Palette.red)
                gap(if (tight) 10 else 18)
                legend("闲", Palette.blue)
                gap(if (tight) 10 else 18)
                legend("和", Palette.green)
            }, MATCH, if (tight) 24 else 37)
        }
    }

    private fun LinearLayout.legend(name: String, color: Int) = with(ui) {
        put(View(context).apply { setBackgroundColor(color) }, 6, 6)
        gap(3)
        put(text(name, 11f, Palette.muted, bold = true), WRAP, MATCH)
    }

    fun stats(rounds: List<Round>, totalBalance: Long, countInShoe: Int): View = with(ui) {
        val tight = metrics.compact && metrics.wide
        val gap = if (tight) 9 else 15
        val wins = Outcome.entries.associateWith { outcome -> rounds.count { it.hand.winner == outcome } }
        val net = totalBalance - INITIAL_BALANCE
        val staked = rounds.sumOf { it.staked.toLong() } * 100L
        bodyScroll(column().apply {
            pad(if (tight) 10 else 14, gap)
            put(label("本次游戏  /  SESSION"))
            gap(5)
            put(text(signedAmount(net), if (tight) 34f else 52f, if (net < 0) Palette.red else Palette.ink,
                bold = true, mono = true).apply { contentDescription = "累计净输赢 ${signedAmount(net)} 筹码" })
            gap(3)
            put(text("累计净输赢", 12f, Palette.muted))
            gap(gap)
            rule(Palette.ink)
            put(row().apply {
                flex(metric("总局数", count(rounds.size).toString(), tight))
                rule(Palette.line)
                flex(metric("本靴局数", count(countInShoe).toString(), tight))
                rule(Palette.line)
                flex(metric("总投注", amount(staked), tight))
            }, MATCH, if (tight) 46 else 62)
            rule(Palette.ink)
            gap(gap)
            put(text("赛果分布", if (tight) 14f else 18f, bold = true))
            gap(8)
            val chart = row().apply {
                setBackgroundColor(Palette.grid)
                for (outcome in listOf(Outcome.BANKER, Outcome.PLAYER, Outcome.TIE)) {
                    val n = wins.getValue(outcome)
                    if (n > 0) flex(View(context).apply { setBackgroundColor(outcome.color) }, weight = n.toFloat())
                }
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            }
            put(chart, MATCH, if (tight) 7 else 11)
            val order = listOf(Outcome.BANKER, Outcome.PLAYER, Outcome.TIE)
            order.forEach { outcome ->
                val n = wins.getValue(outcome)
                val percentage = if (rounds.isNotEmpty()) n * 100.0 / rounds.size else 0.0
                put(row().apply {
                    legend(outcome.title, outcome.color)
                    flex(View(context))
                    put(text("${count(n)} 局", 12f, mono = true, gravity = Gravity.END), 68, MATCH)
                    put(text(String.format(java.util.Locale.US, "%.1f%%", percentage), 12f, mono = true,
                        gravity = Gravity.END), 65, MATCH)
                }, MATCH, if (tight) 29 else 36)
                rule(Palette.grid)
            }
            put(row().apply {
                flex(text("闲对子  ${count(rounds.count { it.hand.playerPair })}", 11f, Palette.muted, bold = true))
                put(text("庄对子  ${count(rounds.count { it.hand.bankerPair })}", 11f, Palette.muted, bold = true), WRAP)
            }, MATCH, if (tight) 29 else 36)
        })
    }

    private fun metric(name: String, value: String, tight: Boolean): View = with(ui) {
        column().apply {
            gravity = Gravity.CENTER_VERTICAL
            pad(if (tight) 5 else 7)
            put(text(name, if (tight) 9f else 11f, Palette.muted, gravity = Gravity.CENTER))
            gap(3)
            put(text(value, if (tight) 14f else 19f, bold = true, mono = true, gravity = Gravity.CENTER))
        }
    }

    fun history(rounds: List<Round>, open: (Round) -> Unit): View = with(ui) {
        if (rounds.isEmpty()) {
            return@with column().apply {
                pad(16, 14)
                gravity = Gravity.CENTER
                put(icon(Glyph.LIST, Palette.red, 35), 54, 54)
                gap(10)
                put(text("尚无对局", 22f, bold = true, gravity = Gravity.CENTER))
                gap(8)
                put(text("发牌后可在这里查看比分和结算。", 13f, Palette.muted, gravity = Gravity.CENTER, lines = 2))
            }
        }
        val newest = rounds.asReversed()
        column().apply {
            put(row().apply {
                pad(if (metrics.wide) 8 else 12)
                flex(text("靴 / 局", 11f, Palette.muted, bold = true), weight = 1f)
                flex(text("赛果", 11f, Palette.muted, bold = true), weight = 0.75f)
                put(text("闲–庄", 11f, Palette.muted, bold = true, gravity = Gravity.CENTER), 46, MATCH)
                flex(text("净输赢", 11f, Palette.muted, bold = true, gravity = Gravity.END), weight = 1.15f)
                gap(15)
            }, MATCH, 33)
            rule(Palette.ink)
            flex(ListView(context).apply {
                divider = ColorDrawable(Palette.grid)
                dividerHeight = dp(1)
                isVerticalScrollBarEnabled = false
                cacheColorHint = Color.TRANSPARENT
                adapter = object : BaseAdapter() {
                    override fun getCount() = newest.size
                    override fun getItem(position: Int): Round = newest[position]
                    override fun getItemId(position: Int) = (newest.size - position).toLong()
                    override fun getView(position: Int, convertView: View?, parent: ViewGroup): View =
                        historyRow(getItem(position))
                }
                setOnItemClickListener { _, _, position, _ -> open(newest[position]) }
            })
        }
    }

    private fun historyRow(round: Round): View = with(ui) {
        val hand = round.hand
        row().apply {
            minimumHeight = dp(if (metrics.wide) 43 else 55)
            pad(if (metrics.wide) 8 else 12)
            flex(text("${index(round.shoe)} / ${index(round.number)}", if (metrics.wide) 10f else 13f,
                bold = true, mono = true), weight = 1f)
            flex(text(if (hand.winner == Outcome.TIE) "和局" else "${hand.winner.title}赢",
                if (metrics.wide) 11f else 14f, hand.winner.color, bold = true), weight = 0.75f)
            put(text("${hand.playerScore}–${hand.bankerScore}", 11f, mono = true, gravity = Gravity.CENTER), 46)
            flex(text(if (round.staked == 0) "练习" else signedAmount(round.net),
                if (metrics.wide) 10f else 12f,
                if (round.net < 0) Palette.red else Palette.ink, bold = true, mono = true, gravity = Gravity.END), weight = 1.15f)
            gap(3)
            put(icon(Glyph.ARROW, Palette.muted, 11), 12, 18)
        }
    }

    fun help(): View = with(ui) {
        bodyScroll(column().apply {
            pad(metrics.gutter, 18)
            section("01", "下注与结算", "选择筹码档位，再点按下注区。可同时下注多个区域，或直接发牌练习。重押会用上一局的投注替换当前投注。")
            gap(14)
            for (bet in Bet.entries) {
                put(row().apply {
                    flex(text(bet.title, 14f, bold = true), MATCH)
                    put(label(bet.odds, 13f, Palette.ink), WRAP, MATCH)
                }, MATCH, 37)
                rule(Palette.grid)
            }
            gap(9)
            put(text("上表为净盈利赔率。庄赢扣 5% 佣金。和局退回庄、闲主注。对子以该方最初两张牌的牌面是否同级判定。",
                13f, Palette.muted, lines = 5))
            gap(10)
            put(text("指定对子可押庄或闲的任一牌面 A–K。两张起手牌都为该牌面时按 $RANK_PAIR_ODDS:1 支付净盈利，10、J、Q、K 分开计算。可与普通对子同时下注。",
                13f, Palette.muted, lines = 5))
            gap(20)
            section("02", "点数与补牌", "A 计 1 点，2–9 按牌面计点，10、J、Q、K 计 0 点。每手取点数和的个位。任一方起手 8 或 9 点时双方停牌。否则闲 0–5 点补牌，6–7 点停牌。")
            gap(12)
            put(text("闲停牌时，庄 0–5 点补牌。闲补牌时，庄按下表补牌，庄 7 点停牌。",
                13f, Palette.muted, lines = 4))
            for ((score, draws) in listOf(
                "0–2 点" to "总是补牌", "3 点" to "闲第三张不是 8", "4 点" to "闲第三张为 2–7",
                "5 点" to "闲第三张为 4–7", "6 点" to "闲第三张为 6–7",
            )) {
                put(row().apply {
                    flex(text(score, 13f, bold = true), MATCH)
                    put(text(draws, 13f, Palette.muted), WRAP, MATCH)
                }, MATCH, 32)
                rule(Palette.grid)
            }
            gap(20)
            section("03", "牌靴与路单", "每靴混洗 8 副牌。开靴时翻一张，其点数决定额外烧牌数，A 计 1，10 与花牌计 10。剩余 14 张或更少时，本局结算后换靴。")
            gap(10)
            put(text("大路红圈记庄、蓝圈记闲，绿线记和。小点标庄或闲的对子。大眼路、小路和蟑螂路分别比较相隔一、二、三列的走势。衍生路用红色标记比较一致，用蓝色标记有差异。",
                13f, Palette.muted, lines = 6))
            gap(20)
            section("04", "虚拟筹码", "六款游戏共用一个本地筹码账户。离桌会清空牌靴和记录，已结算输赢保留，未结算的下注会退回。")
            gap(12)
        })
    }

    private fun LinearLayout.section(number: String, title: String, description: String) = with(ui) {
        put(row().apply {
            put(label(number, 11f, Palette.red), 29, MATCH)
            flex(text(title, 20f, bold = true), MATCH)
        }, MATCH, 29)
        gap(6)
        put(text(description, 14f, Palette.muted, lines = 8).apply { setLineSpacing(dp(3).toFloat(), 1f) })
    }
}
