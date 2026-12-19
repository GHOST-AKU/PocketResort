package app.swiss.baccarat

import android.content.Intent
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView

internal class BayMapActivity : ResortActivity() {
    private var venue = Venue.CASINO
    private var hideWorks = false
    private var labels = true
    private lateinit var chart: BayChart
    private lateinit var panel: FrameLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        venue = Venue.entries.firstOrNull { it.name == savedInstanceState?.getString("venue") } ?: Venue.CASINO
        hideWorks = savedInstanceState?.getBoolean("open") ?: false
        labels = savedInstanceState?.getBoolean("labels", true) ?: true
        super.onCreate(savedInstanceState)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString("venue", venue.name)
        outState.putBoolean("open", hideWorks)
        outState.putBoolean("labels", labels)
        super.onSaveInstanceState(outState)
    }

    private val wide get() = metrics.width >= 540 && metrics.width > metrics.height * 1.15
    private val compact get() = metrics.height < 670 && !wide
    private val headingHeight get() = if (compact) 48 else 60

    override fun createScreen() = with(ui) {
        panel = FrameLayout(context)
        chart = BayChart(context, venue, preferences.motion, ::show)
        chart.filter(hideWorks)
        chart.labels(labels)
        show(venue)
        if (wide) {
            row().apply {
                setBackgroundColor(SLATE)
                flex(chart)
                put(column().apply {
                    setBackgroundColor(PAPER)
                    put(heading(), MATCH, headingHeight)
                    put(controls(), MATCH, 51)
                    flex(bodyScroll(panel))
                }, (metrics.width * .39f).toInt().coerceAtLeast(244), MATCH)
            }
        } else {
            column().apply {
                setBackgroundColor(PAPER)
                put(heading(), MATCH, headingHeight)
                val available = metrics.height - headingHeight - if (compact) 161 else 195
                put(chart, MATCH, minOf(available.coerceAtLeast(140), (metrics.width * 1.27f).toInt()))
                put(controls(), MATCH, if (compact) 44 else 50)
                flex(bodyScroll(panel))
            }
        }
    }

    private fun heading() = with(ui) {
        row().apply {
            setBackgroundColor(SLATE)
            put(arrow(false, "返回", PAPER, ::finish), 45, MATCH)
            flex(column().apply {
                gravity = Gravity.CENTER_VERTICAL
                put(text("度假村地图", 18f, PAPER, true))
                put(label("RESORT MAP", 9f, SIGNAL))
            })
            put(text(labelTitle(), 13f, PAPER, true, gravity = Gravity.CENTER).apply {
                press({
                    labels = !labels
                    text = labelTitle()
                    chart.labels(labels)
                }, fill = 0xff373954.toInt(), light = true)
            }, 80, 38)
            gap(10)
        }
    }

    private fun labelTitle() = if (labels) "隐藏标记" else "显示标记"
    private fun filterTitle() = if (hideWorks) "显示施工区" else "仅看开放区"

    private fun controls() = with(ui) {
        row().apply {
            setBackgroundColor(SLATE)
            pad(6)
            put(text(filterTitle(), 13f, SIGNAL, true, gravity = Gravity.CENTER).apply {
                press({
                    hideWorks = !hideWorks
                    text = filterTitle()
                    chart.filter(hideWorks)
                }, light = true)
            }, 85, MATCH)
            flex(View(context))
            put(control("−", "缩小") { chart.changeZoom(.68f) }, 43, MATCH)
            put(control("+", "放大") { chart.changeZoom(1.45f) }, 43, MATCH)
            put(View(context).apply { setBackgroundColor(0xff65647a.toInt()) }, 1, 19)
            put(control("复位", "重置视角") { chart.reset() }, 54, MATCH)
        }
    }

    private fun arrow(next: Boolean, desc: String, color: Int, action: () -> Unit) = with(ui) {
        FrameLayout(context).apply {
            press(action, desc, light = color == PAPER)
            addView(icon(if (next) Glyph.NEXT else Glyph.BACK, color, 22))
        }
    }

    private fun control(title: String, desc: String, action: () -> Unit) = with(ui) {
        text(title, if (title.length == 1) 24f else 13f, PAPER, true, gravity = Gravity.CENTER).apply {
            press(action, desc, light = true)
        }
    }

    private fun show(place: Venue) = with(ui) {
        venue = place
        panel.removeAllViews()
        val target = place.target
        val subtitle = when (place) {
            Venue.CASINO -> "选桌游玩 · ${ResortRoom.entries.count { it.table }} 款游戏"
            Venue.CLUB -> "兑换礼遇 · 查看收藏"
            Venue.BAR -> "酒单 · 调酒 · 我的饮品"
            Venue.TICKET -> "5 种定期彩 · 6 种即开票"
            else -> "施工区域暂不开放"
        }
        val badge = when (place) {
            Venue.CASINO -> R.drawable.lobby_casino
            Venue.CLUB -> R.drawable.lobby_gift
            Venue.BAR -> R.drawable.lobby_bar
            Venue.TICKET -> R.drawable.lobby_ticket
            else -> null
        }
        panel.addView(column().apply {
            pad(if (compact) 12 else 16, if (compact) 5 else 10)
            put(row().apply {
                put(arrow(false, "上一处", SLATE) { chart.step(-1) }, 42, MATCH)
                flex(column().apply {
                    gravity = Gravity.CENTER
                    put(label("${index(place.ordinal+1)}  /  ${place.english}", 10f, LobbyPalette.red), WRAP)
                    put(text(place.title, if (compact) 20f else 24f, SLATE, true), WRAP)
                    put(text(subtitle, 12f, SLATE, gravity = Gravity.CENTER))
                })
                put(arrow(true, "下一处", SLATE) { chart.step(1) }, 42, MATCH)
            }, MATCH, if (compact) 58 else 68)
            if (wide && badge != null && metrics.height > 345) {
                gap(12)
                put(ImageView(context).apply {
                    setImageResource(badge)
                    drawable.isFilterBitmap = false
                    importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                }, MATCH, (metrics.height - 290).coerceIn(45, 120))
            }
            gap(if (compact) 5 else 10)
            put(row().apply {
                pad(15)
                if (target != null) {
                    press({ startActivity(Intent(context, target)) }, "前往${place.title}", SIGNAL, SLATE, 2)
                    flex(text("前往${place.title}", 16f, SLATE, true))
                    put(icon(Glyph.NEXT, SLATE, 23), 24, MATCH)
                } else {
                    setBackgroundColor(SLATE)
                    put(text("施工中   /   CLOSED", 14f, PAPER, true, gravity = Gravity.CENTER))
                    isEnabled = false
                }
            }, MATCH, if (compact) 44 else 48)
        }, FrameLayout.LayoutParams(MATCH, WRAP))
    }
}
