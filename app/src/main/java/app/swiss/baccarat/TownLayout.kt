package app.swiss.baccarat

// Source-pixel positions in resort_town.png. Roof signs, building hit areas and
// entrances are separate so a route can end at street level without hiding a roof.
internal const val TOWN_WIDTH = 1122f
internal const val TOWN_HEIGHT = 1402f
internal data class TownPoint(val x: Int, val y: Int)
internal data class Site(
    val center: TownPoint, val sign: TownPoint, val radiusX: Int, val radiusY: Int,
    val walk: List<TownPoint> = emptyList(),
) {
    fun distance(u: Float, v: Float): Float {
        val dx = (u - center.x) / radiusX
        val dy = (v - center.y) / radiusY
        return dx * dx + dy * dy
    }
}

private val lobby = TownPoint(561, 614)
private val west = listOf(lobby, TownPoint(480, 643), TownPoint(409, 683), TownPoint(352, 713))
private val east = listOf(lobby, TownPoint(645, 645), TownPoint(703, 681), TownPoint(774, 718))
private val south = listOf(lobby, TownPoint(480, 645), TownPoint(454, 680), TownPoint(473, 731),
    TownPoint(552, 787), TownPoint(553, 852), TownPoint(553, 931))

internal val sites = mapOf(
    Venue.CASINO to Site(TownPoint(160, 625), TownPoint(161, 446), 153, 136,
        west + listOf(TownPoint(261, 758), TownPoint(176, 734))),
    Venue.BAR to Site(TownPoint(963, 631), TownPoint(961, 410), 164, 154,
        east + listOf(TownPoint(817, 742), TownPoint(865, 738))),
    Venue.TICKET to Site(TownPoint(350, 859), TownPoint(339, 1018), 97, 89,
        south + listOf(TownPoint(469, 950), TownPoint(383, 924))),
    Venue.CLUB to Site(TownPoint(782, 859), TownPoint(777, 1018), 129, 90,
        south + listOf(TownPoint(637, 945), TownPoint(751, 963), TownPoint(791, 929))),
    Venue.MALL to Site(TownPoint(146, 189), TownPoint(155, 66), 147, 128),
    Venue.FOOD to Site(TownPoint(298, 272), TownPoint(310, 226), 97, 68),
    Venue.SHOW to Site(TownPoint(840, 149), TownPoint(832, 62), 141, 94),
    Venue.RACE to Site(TownPoint(1007, 236), TownPoint(979, 200), 121, 82),
)
