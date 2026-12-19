package app.swiss.baccarat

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
