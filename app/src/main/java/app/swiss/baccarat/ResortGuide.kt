package app.swiss.baccarat

import android.graphics.Color
import android.view.Gravity
import android.view.View

internal enum class ResortPage(val title: String, val code: String) {
    HOME("大堂", "LOBBY"), MAP("地图", "MAP"), FLOORS("楼层", "FLOORS"),
    ROOM("客房", "ROOM"), MEMBER("会员", "CLUB")
}

internal enum class Venue(
    val title: String, val english: String, val floor: String, val target: Class<out android.app.Activity>? = null,
) {
    CASINO("娱乐场", "CASINO", "02", CasinoActivity::class.java),
    BAR("度假酒廊", "LOUNGE", "07", LoungeActivity::class.java),
    TICKET("彩票柜台", "LOTTERY", "B1", LotteryActivity::class.java),
    CLUB("贵宾礼遇", "REWARDS", "01", RewardsActivity::class.java),
    MALL("购物中心", "SHOPPING MALL", "03"),
    SHOW("综艺馆", "SHOW HALL", "06"),
    RACE("赛马会", "RACE CLUB", "05"),
    FOOD("美食中心", "FOOD HALL", "04");

    val floorNumber get() = floor.toIntOrNull() ?: -1
    val floorLabel get() = if (floor == "B1") floor else "${floor}F"
}

private val amber = 0xffffc354.toInt()
private val graphite = 0xff28282c.toInt()

internal fun UiKit.navigation(current: ResortPage, change: (ResortPage) -> Unit) = row().apply {
    for (page in ResortPage.entries) {
        val active = current == page
        val color = if (active) LobbyPalette.red else LobbyPalette.ink
        flex(column().apply {
            press({ change(page) }, page.title, LobbyPalette.card)
            isSelected = active
            put(View(context).apply { setBackgroundColor(if (active) color else LobbyPalette.line) }, MATCH, 2)
            flex(column().apply {
                gravity = Gravity.CENTER
                put(text(page.title, 15f, color, bold = true), WRAP)
                gap(2)
                put(label(page.code, 9f, color), WRAP)
            })
        })
    }
}

private fun UiKit.bind(view: View, venue: Venue, fill: Int, light: Boolean = false) {
    val target = venue.target
    if (target == null) {
        view.setBackgroundColor(fill)
        view.contentDescription = "${venue.title}，施工中"
        view.isEnabled = false
    } else {
        view.press({ context.startActivity(android.content.Intent(context, target)) }, venue.title, fill, light = light)
    }
}

internal fun UiKit.floorPanel(suite: Boolean, room: () -> Unit) = column().apply {
    setBackgroundColor(LobbyPalette.ink)
    pad(12, 12)
    put(row().apply {
        pad(14)
        setBackgroundColor(0xff380f17.toInt())
        flex(text("▲  01 F", 25f, 0xffff5c51.toInt(), bold = true, mono = true))
        put(label("GRAND LOBBY", 12f, amber), WRAP)
    }, MATCH, 60)
    gap(12)
    put(row().apply {
        press(room, "我的客房", amber)
        pad(14)
        put(label(if (suite) "28" else "08", 20f, LobbyPalette.ink), 48)
        flex(text(if (suite) "总统套房" else "海湾客房", 16f, LobbyPalette.ink, true))
        put(label(if (suite) "2801  ›" else "0808  ›", 14f, LobbyPalette.ink), WRAP)
    }, MATCH, 52)
    for (venue in Venue.entries.sortedByDescending { it.floorNumber }) {
        val open = venue.target != null
        gap(5)
        put(row().apply {
            bind(this, venue, graphite, light = true)
            pad(12)
            put(text(venue.floor, 17f, if (open) Color.WHITE else LobbyPalette.line,
                true, true, Gravity.CENTER).apply {
                background = android.graphics.drawable.GradientDrawable().apply {
                    shape = android.graphics.drawable.GradientDrawable.OVAL
                    setStroke(dp(1), if (open) amber else LobbyPalette.muted)
                    setColor(if (open) LobbyPalette.red else LobbyPalette.ink)
                }
            }, 36, 36)
            gap(14)
            flex(text(venue.title, 16f, if (open) Color.WHITE else LobbyPalette.line, true))
            put(label(if (open) venue.english else "施工中", 11f, amber), WRAP)
        }, MATCH, 50)
    }
}

internal fun UiKit.venueIndex(venues: List<Venue>) = column().apply {
    for (venue in venues) {
        val open = venue.target != null
        rule(if (open) LobbyPalette.ink else LobbyPalette.line)
        put(row().apply {
            bind(this, venue, if (open) LobbyPalette.card else LobbyPalette.panel)
            pad(10)
            put(label(venue.floorLabel, 16f, if (open) LobbyPalette.red else LobbyPalette.muted), 49)
            flex(column().apply {
                gravity = Gravity.CENTER_VERTICAL
                put(text(venue.title, 17f, bold = true))
                put(label(venue.english, 10f))
            })
            if (open) {
                put(icon(Glyph.NEXT, size = 18), 25, MATCH)
            } else {
                put(text("施工中", 12f, LobbyPalette.ink, true).apply {
                    setBackgroundColor(amber)
                    pad(8, 4)
                }, WRAP)
            }
        }, MATCH, if (open) 66 else 58)
    }
    rule(LobbyPalette.ink)
}
