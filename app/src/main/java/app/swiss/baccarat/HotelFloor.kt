package app.swiss.baccarat

/** Coordinates refer to the 384 × 352 floor paintings in tools/floors.py.
 * Each zone owns its floor space, not just the text tag. */
internal enum class HotelAction {
    FRONT, SHOP, SERVICE, CASINO, LOUNGE, LIFT,
    DRAW, SCRATCH, WALLET, CARDS, WHEEL, POKER, MACHINES,
    MENU, MIX, DRINKS, ROOM, COLLECTION, SUITE
}

internal data class Zone(
    val title: String, val x: Int, val y: Int, val action: HotelAction,
    val width: Int = 124, val above: Int = 78, val below: Int = 22
)

internal enum class HotelFloor(
    val code: String, val title: String, val english: String, val art: Int,
    val zones: List<Zone>
) {
    TICKETS("B1", "彩票柜台", "LOTTERY", R.drawable.floor_tickets, listOf(
        Zone("我的票夹",192,115,HotelAction.WALLET,156),
        Zone("定期彩",94,267,HotelAction.DRAW,108,115),
        Zone("即开票",290,267,HotelAction.SCRATCH,108,115)
    )),
    LOBBY("1F", "酒店大堂", "GRAND LOBBY", R.drawable.floor_lobby, listOf(
        Zone("会员前台",192,125,HotelAction.FRONT,112),
        Zone("娱乐场 ↑",76,146,HotelAction.CASINO,112),
        Zone("酒廊 ↑",308,146,HotelAction.LOUNGE,112),
        Zone("贵宾礼遇",76,298,HotelAction.SHOP,120),
        Zone("客房送饮",308,298,HotelAction.SERVICE,120)
    )),
    CASINO("2F", "娱乐场", "CASINO", R.drawable.floor_casino, listOf(
        Zone("经典牌桌",94,121,HotelAction.CARDS,142,100),
        Zone("轮盘骰台",290,121,HotelAction.WHEEL,142,100),
        Zone("扑克厅",94,275,HotelAction.POKER,108,96),
        Zone("街机厅",290,275,HotelAction.MACHINES,108,96)
    )),
    LOUNGE("7F", "度假酒廊", "SKY LOUNGE", R.drawable.floor_lounge, listOf(
        Zone("吧台酒单",192,171,HotelAction.MENU,152,83),
        Zone("自助调酒",86,286,HotelAction.MIX,120,91),
        Zone("我的饮品",298,286,HotelAction.DRINKS,120,91)
    )),
    ROOM("8F", "海湾客房", "ROOM 0808", R.drawable.floor_rooms, listOf(
        Zone("迷你吧",79,183,HotelAction.DRINKS,106,94),
        Zone("0808",192,183,HotelAction.ROOM,106,94),
        Zone("客房送饮",305,183,HotelAction.SERVICE,106,94)
    )),
    SUITE("28F", "总统套房", "SUITE 2801", R.drawable.floor_suite, listOf(
        Zone("池畔送饮",192,127,HotelAction.SERVICE,165,45),
        Zone("2801",94,279,HotelAction.SUITE,108,110),
        Zone("我的收藏",292,279,HotelAction.COLLECTION,108,110)
    ));

    val stops get() = zones + Zone("电梯",192,322,HotelAction.LIFT,88,36,26)

    companion object {
        fun available(suite: Boolean) = listOf(TICKETS, LOBBY, CASINO, LOUNGE, if (suite) SUITE else ROOM)
        fun forVenue(venue: Venue) = when (venue) {
            Venue.CASINO -> CASINO
            Venue.BAR -> LOUNGE
            Venue.TICKET -> TICKETS
            Venue.CLUB -> LOBBY
            else -> null
        }
    }
}

internal val tableSections = mapOf(
    HotelAction.CARDS to listOf(ResortRoom.BACCARAT, ResortRoom.BLACKJACK, ResortRoom.PAI_GOW),
    HotelAction.WHEEL to listOf(ResortRoom.ROULETTE, ResortRoom.SIC_BO, ResortRoom.CRAPS),
    HotelAction.POKER to listOf(ResortRoom.HOLDEM, ResortRoom.THREE_POKER, ResortRoom.VIDEO_POKER),
    HotelAction.MACHINES to listOf(ResortRoom.SLOTS, ResortRoom.KENO, ResortRoom.BINGO)
)
