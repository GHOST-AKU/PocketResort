package app.swiss.baccarat

import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.HorizontalScrollView
import android.widget.TextView
import android.widget.Toast

internal class MainActivity : ResortActivity() {
    private var selected = 0
    private var direction = 0
    private val handler = Handler(Looper.getMainLooper())
    private var nextLotteryDraw: Long? = null
    private var restLabel: TextView? = null
    private val lobbyTick = Runnable { updateLobbyTime() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        selected = savedInstanceState?.getInt("room")?.coerceIn(ResortRoom.entries.indices) ?: 0
        refresh()
    }

    override fun onResume() {
        super.onResume()
        val collected = ChipAccount.collectFinds(this)
        if (collected > 0) catLayer?.collected(collected)
        nextLotteryDraw = ChipAccount.syncLottery(this).account.lottery.nextPendingDraw
        if (root.childCount > 0) refresh()
        scheduleLobbyTick()
    }

    override fun onPause() {
        handler.removeCallbacks(lobbyTick)
        super.onPause()
    }

    private fun updateLobbyTime() {
        val now = System.currentTimeMillis()
        val draw = nextLotteryDraw
        val remaining = LoungeStore.remainingMillis(this)
        if (draw != null && draw <= now) {
            nextLotteryDraw = ChipAccount.syncLottery(this, now).account.lottery.nextPendingDraw
            refresh()
        } else if ((restLabel != null) != (remaining > 0)) {
            refresh()
        } else {
            restLabel?.text = "游戏休息中 · ${countdown(remaining)}"
        }
        scheduleLobbyTick()
    }

    private fun scheduleLobbyTick() {
        handler.removeCallbacks(lobbyTick)
        val draw = nextLotteryDraw
        if (LoungeStore.remainingMillis(this) > 0) handler.postDelayed(lobbyTick, 1_000L)
        else if (draw != null) handler.postDelayed(lobbyTick, (draw - System.currentTimeMillis()).coerceIn(1_000L, 30_000L))
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putInt("room", selected)
        super.onSaveInstanceState(outState)
    }

    override fun createScreen(): View = with(ui) {
        val room = ResortRoom.entries[selected]
        val compact = metrics.compact
        val inset = if (metrics.wide) metrics.gutter else if (metrics.narrow) 15 else 20
        val deck = SwipeFrame(context, ::move).apply {
            addView(roomCard(room), FrameLayout.LayoutParams(MATCH, MATCH))
            if (direction != 0 && preferences.motion) {
                val artwork = getChildAt(0)
                artwork.translationX = (dp(22) * direction).toFloat()
                artwork.alpha = 0.78f
                artwork.animate().translationX(0f).alpha(1f).setDuration(180).start()
            }
        }
        val rest = LoungeStore.remainingMillis(this@MainActivity)
        val play = button(if (rest > 0 && room.table) "游戏休息中" else "进入${room.title}", Glyph.ARROW,
            prominent = true) { open(room) }
        restLabel = null
        column().apply {
            put(brandBar(inset), MATCH, if (compact) 55 else 72)
            rule(LobbyPalette.ink)
            if (rest > 0) {
                put(text("游戏休息中 · ${countdown(rest)}", 13f, LobbyPalette.red, bold = true).apply {
                    pad(inset)
                    restLabel = this
                }, MATCH, 30)
                rule(LobbyPalette.line)
            }
            put(row().apply {
                val adopted = ChipAccount.rewards(context).hasCat
                flex(rewardsLink(inset, adopted))
                if (adopted) {
                    rule(LobbyPalette.line)
                    put(text("猫咪窗台", 14f, LobbyPalette.red, true, gravity = Gravity.CENTER).apply {
                        press({ startActivity(Intent(context, CatRoomActivity::class.java)) },
                            "${preferences.catName}的猫咪窗台", fill = LobbyPalette.card)
                    }, if (metrics.narrow) 94 else 116, MATCH)
                }
            }, MATCH, if (metrics.compact) 42 else 48)
            rule(LobbyPalette.line)
            flex(column().apply {
                pad(inset, if (compact) 9 else 18)
                flex(deck)
                gap(if (compact) 8 else 13)
                if (metrics.wide) {
                    put(row().apply {
                        flex(gameSelector(), MATCH, 1.8f)
                        gap(13)
                        flex(play)
                    }, MATCH, 45)
                } else {
                    put(gameSelector(), MATCH, 48)
                    gap(if (compact) 7 else 11)
                    put(play, MATCH, 48)
                }
            })
        }
    }

    private fun brandBar(inset: Int): View = with(ui) {
        row().apply {
            pad(inset)
            put(ImageView(context).apply {
                setBackgroundColor(LobbyPalette.red)
                setImageResource(R.drawable.ic_resort_foreground)
                scaleType = ImageView.ScaleType.FIT_CENTER
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            }, if (metrics.compact) 35 else 44, if (metrics.compact) 35 else 44)
            gap(11)
            flex(column().apply {
                gravity = Gravity.CENTER_VERTICAL
                put(text("口袋度假村", if (metrics.compact) 23f else 29f, bold = true))
                gap(2)
                put(label("POCKET RESORT", if (metrics.compact) 8f else 10f, LobbyPalette.ink))
            })
            gap(7)
            put(column().apply {
                gravity = Gravity.CENTER_VERTICAL or Gravity.END
                put(text("统一筹码", 10f, LobbyPalette.muted, bold = true, gravity = Gravity.END))
                gap(2)
                put(text(chipAmount(ChipAccount.balance(context)), if (metrics.narrow) 14f else 17f,
                    LobbyPalette.ink, bold = true, mono = true, gravity = Gravity.END), WRAP)
            }, WRAP, MATCH)
            gap(3)
            put(iconButton(Glyph.SETTINGS, "全局设置", ::openSettings), 42, MATCH)
        }
    }

    private fun rewardsLink(inset: Int, adopted: Boolean): View = with(ui) {
        row().apply {
            pad(inset)
            put(icon(Glyph.CARDS, LobbyPalette.red, 18), 22, MATCH)
            gap(7)
            put(text("贵宾礼遇中心", 14f, LobbyPalette.ink, bold = true), WRAP, MATCH)
            gap(8)
            flex(label(if (adopted && metrics.width < 435) "" else "REWARDS CLUB", 9f))
            put(icon(Glyph.NEXT, size = 18), 22, MATCH)
            press({ startActivity(Intent(this@MainActivity, RewardsActivity::class.java)) }, "贵宾礼遇中心",
                fill = LobbyPalette.card)
        }
    }

    private fun roomCard(room: ResortRoom): View = with(ui) {
        val wide = metrics.wide
        val detail = column().apply {
            setBackgroundColor(LobbyPalette.card)
            gravity = Gravity.CENTER_VERTICAL
            pad(if (metrics.compact) 13 else 19, if (metrics.compact) 7 else 13)
            put(label(room.english, if (metrics.compact) 9f else 11f, LobbyPalette.red))
            gap(if (metrics.compact) 3 else 6)
            put(text(room.title, if (wide) 36f else if (metrics.compact) 25f else 35f, bold = true))
            gap(if (metrics.compact) 4 else 7)
            put(text(room.summary, if (metrics.compact) 12f else 13f, LobbyPalette.muted, lines = 2))
        }
        val art = ResortIllustration(context, room.art)
        val card = if (wide) {
            row().apply {
                flex(art, weight = 1.35f)
                rule(LobbyPalette.ink)
                flex(detail)
            }
        } else {
            column().apply {
                flex(art)
                rule(LobbyPalette.ink)
                put(detail)
            }
        }
        FrameLayout(context).apply {
            press({ open(room) }, "进入${room.title}", fill = LobbyPalette.ink)
            setPadding(dp(1), dp(1), dp(1), dp(1))
            addView(card, FrameLayout.LayoutParams(MATCH, MATCH))
        }
    }

    private fun gameSelector(): View = with(ui) {
        row().apply {
            put(iconButton(Glyph.BACK, "上一款游戏") { move(-1) }, 39, MATCH)
            val tabWidth = if (metrics.narrow) 76 else 82
            val strip = row().apply {
                for ((index, room) in ResortRoom.entries.withIndex()) {
                    val active = index == selected
                    put(column().apply {
                        flex(textButton(room.title) { select(index, if (index > selected) 1 else -1) }.apply {
                            isSelected = active
                            if (active) setTextColor(LobbyPalette.red)
                        })
                        put(View(context).apply {
                            setBackgroundColor(if (active) LobbyPalette.red else LobbyPalette.line)
                        }, MATCH, 2)
                    }, tabWidth, MATCH)
                }
            }
            flex(HorizontalScrollView(context).apply {
                isHorizontalScrollBarEnabled = false
                overScrollMode = View.OVER_SCROLL_NEVER
                addView(strip, FrameLayout.LayoutParams(WRAP, MATCH))
                post { scrollTo((dp(tabWidth) * selected + (dp(tabWidth) - width) / 2).coerceAtLeast(0), 0) }
            })
            put(iconButton(Glyph.NEXT, "下一款游戏") { move(1) }, 39, MATCH)
        }
    }

    private fun move(delta: Int) = select((selected + delta + ResortRoom.entries.size) % ResortRoom.entries.size, delta)

    private fun select(index: Int, delta: Int) {
        if (index == selected) return
        selected = index
        direction = delta
        refresh()
        direction = 0
    }

    private fun open(room: ResortRoom) {
        val remaining = LoungeStore.remainingMillis(this)
        if (room.table && remaining > 0) {
            Toast.makeText(this, "游戏休息中 · ${countdown(remaining)}", Toast.LENGTH_SHORT).show()
            return
        }
        startActivity(Intent(this, room.destination))
    }
}
