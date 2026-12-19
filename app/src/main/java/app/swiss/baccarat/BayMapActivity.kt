package app.swiss.baccarat

import android.content.Intent
import android.graphics.*
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout

internal class BayMapActivity : ResortActivity() {
    private var venue = Venue.CASINO
    private var hideWorks = false
    private lateinit var chart: BayChart
    private lateinit var panel: FrameLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        venue = Venue.entries.firstOrNull { it.name == savedInstanceState?.getString("venue") } ?: Venue.CASINO
        hideWorks = savedInstanceState?.getBoolean("open") ?: false
        super.onCreate(savedInstanceState)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString("venue", venue.name)
        outState.putBoolean("open", hideWorks)
        super.onSaveInstanceState(outState)
    }

    private val sidePanel get() = metrics.width >= 540 && metrics.width > metrics.height * 1.15
    private val dense get() = metrics.height < 630 && !sidePanel

    override fun createScreen() = with(ui) {
        panel = FrameLayout(context)
        chart = BayChart(context, venue, preferences.motion, ::show)
        chart.filter(hideWorks)
        show(venue)
        column().apply {
            setBackgroundColor(SLATE)
            put(row().apply {
                put(arrow(false, "返回", ::finish), 48, MATCH)
                flex(column().apply {
                    gravity = Gravity.CENTER_VERTICAL
                    put(text("海湾地图", 19f, Color.WHITE, true))
                    put(label("POCKET RESORT  /  MAP", 9f, MIST))
                })
                put(text(filterTitle(), 12f, SIGNAL, true, gravity = Gravity.CENTER).apply {
                    press({
                        hideWorks = !hideWorks
                        text = filterTitle()
                        chart.filter(hideWorks)
                    }, fill = 0xff253137.toInt(), light = true)
                }, 100, 40)
                gap(12)
            }, MATCH, if (dense || metrics.compact) 52 else 65)
            put(View(context).apply { setBackgroundColor(0xff475861.toInt()) }, MATCH, 1)
            val sea = FrameLayout(context).apply {
                addView(chart, FrameLayout.LayoutParams(MATCH, MATCH))
                addView(compass(), FrameLayout.LayoutParams(dp(50),dp(65),Gravity.TOP or Gravity.START))
                addView(row().apply {
                    put(control("−", "缩小") { chart.changeZoom(.7f) }, 44, 44)
                    gap(1)
                    put(control("+", "放大") { chart.changeZoom(1.45f) }, 44, 44)
                    gap(5)
                    put(control("全图", "重置视角") { chart.reset() }, 52, 44)
                }, FrameLayout.LayoutParams(WRAP, WRAP, Gravity.BOTTOM or Gravity.END).apply {
                    bottomMargin = dp(10)
                    rightMargin = dp(10)
                })
                addView(column().apply {
                    put(label("BAY  /  01", 10f, Color.WHITE), WRAP)
                    gap(2)
                    put(text("黄线 · 大堂出发", 11f, SIGNAL, true), WRAP)
                }.apply { setBackgroundColor(0xc011191f.toInt()); pad(8, 5) },
                    FrameLayout.LayoutParams(WRAP, WRAP, Gravity.START or Gravity.BOTTOM).apply {
                        bottomMargin = dp(10)
                        leftMargin = dp(10)
                    })
            }
            if (sidePanel) {
                flex(row().apply {
                    flex(sea)
                    put(bodyScroll(panel), if (metrics.width > 700) 240 else 195, MATCH)
                })
            } else {
                flex(sea)
                put(panel)
            }
        }
    }

    private fun filterTitle() = if (hideWorks) "显示施工区" else "仅看开放区"

    private fun arrow(next: Boolean, desc: String, action: () -> Unit) = with(ui) {
        FrameLayout(context).apply {
            press(action, desc, light = true)
            addView(icon(if (next) Glyph.NEXT else Glyph.BACK, Color.WHITE, 22))
        }
    }

    private fun control(title: String, desc: String, action: () -> Unit) = with(ui) {
        text(title, if (title.length == 1) 24f else 13f, Color.WHITE, true, gravity = Gravity.CENTER).apply {
            press(action, desc, 0xee11191f.toInt(), light = true)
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
            Venue.TICKET -> "三位直选 · 即开刮票"
            else -> "施工区域暂不开放"
        }
        val info = column().apply {
            gravity = Gravity.CENTER_VERTICAL
            put(label("${index(place.ordinal + 1)}   /   ${place.english}", 10f, SIGNAL))
            gap(2)
            put(text(place.title, if (dense) 21f else 26f, Color.WHITE, true))
        }
        val browse = row().apply {
            put(arrow(false, "上一处") { chart.step(-1) }, 44, MATCH)
            put(View(context).apply { setBackgroundColor(0xff475861.toInt()) }, 1, 18)
            put(arrow(true, "下一处") { chart.step(1) }, 44, MATCH)
        }
        panel.addView(column().apply {
            pad(if (dense) 12 else 17, if (dense) 8 else 14)
            if (sidePanel) {
                put(browse, WRAP, 44)
                gap(12)
                put(info)
            } else {
                put(row().apply {
                    flex(info)
                    put(browse, WRAP, MATCH)
                }, MATCH, if (dense) 44 else 54)
            }
            gap(4)
            put(text("${place.floor}F   ·   $subtitle", 13f, MIST, lines = 2))
            gap(if (dense) 9 else 16)
            put(row().apply {
                pad(15)
                if (target != null) {
                    press({ startActivity(Intent(context, target)) }, "前往${place.title}", SIGNAL)
                    flex(text("前往${place.title}", 16f, SLATE, true))
                    put(icon(Glyph.NEXT, SLATE, 23), 24, MATCH)
                } else {
                    setBackgroundColor(0xff303b41.toInt())
                    put(text("施工中   /   CLOSED", 14f, MIST, true), WRAP, MATCH)
                    isEnabled = false
                }
            }, MATCH, if (dense) 44 else 48)
        }, FrameLayout.LayoutParams(MATCH, WRAP))
    }

    private fun compass() = object : View(this@BayMapActivity) {
        val pen = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.DEFAULT_BOLD
        }
        val needle = Path().apply {
            moveTo(0f,-12f); lineTo(-6f,9f); lineTo(0f,5f); lineTo(6f,9f); close()
        }
        override fun onDraw(c: Canvas) {
            c.scale(width/50f,width/50f)
            pen.color = Color.WHITE
            pen.textSize = 10f
            c.drawText("N",25f,17f,pen)
            c.translate(25f,37f)
            pen.strokeWidth = .8f
            pen.style = Paint.Style.STROKE
            c.drawCircle(0f,0f,15f,pen)
            pen.style = Paint.Style.FILL
            pen.color = SIGNAL
            c.drawPath(needle,pen)
        }
    }
}
