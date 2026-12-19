package app.swiss.baccarat

import android.content.Intent
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.Toast

internal class CasinoActivity : ResortHubActivity() {
    private val tables = ResortRoom.entries.filter { it.table }
    private var selected = 0
    private var direction = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        selected = savedInstanceState?.getInt("room")?.coerceIn(tables.indices)
            ?: tables.indexOf(lastTable()).coerceAtLeast(0)
        refresh()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putInt("room", selected)
        super.onSaveInstanceState(outState)
    }

    override fun createScreen(): View = with(ui) {
        val room = tables[selected]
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
        val rest = LoungeStore.remainingMillis(this@CasinoActivity)
        val play = button(if (rest > 0) "游戏休息中" else "进入${room.title}", Glyph.ARROW,
            prominent = true) { playTable(room) }
        restLabel = null
        column().apply {
            put(header("娱乐场", "CASINO"), MATCH, if (compact) 55 else 72)
            rule(LobbyPalette.ink)
            if (rest > 0) {
                put(text("游戏休息中 · ${countdown(rest)}", 13f, LobbyPalette.red, bold = true).apply {
                    pad(inset)
                    restLabel = this
                }, MATCH, 30)
                rule(LobbyPalette.line)
            }
            put(text("可用筹码   ${chipAmount(ChipAccount.balance(context))}", 14f, bold = true, mono = true).apply { pad(inset) }, MATCH, if (compact) 28 else 38)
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
            press({ playTable(room) }, "进入${room.title}", fill = LobbyPalette.ink)
            setPadding(dp(1), dp(1), dp(1), dp(1))
            addView(card, FrameLayout.LayoutParams(MATCH, MATCH))
        }
    }

    private fun gameSelector(): View = with(ui) {
        row().apply {
            put(iconButton(Glyph.BACK, "上一款游戏") { move(-1) }, 39, MATCH)
            val tabWidth = if (metrics.narrow) 76 else 82
            val strip = row().apply {
                for ((index, room) in tables.withIndex()) {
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

    private fun move(delta: Int) = select((selected + delta + tables.size) % tables.size, delta)

    private fun select(index: Int, delta: Int) {
        if (index == selected) return
        selected = index
        direction = delta
        refresh()
        direction = 0
    }

}

internal fun ResortActivity.playTable(room: ResortRoom) {
    val remaining = LoungeStore.remainingMillis(this)
    if (remaining > 0) {
        Toast.makeText(this, "游戏休息中 · ${countdown(remaining)}", Toast.LENGTH_SHORT).show()
        return
    }
    getSharedPreferences("resort_settings", android.content.Context.MODE_PRIVATE).edit().putString("last_table", room.name).apply()
    startActivity(Intent(this, room.destination))
}
