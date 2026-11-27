package app.swiss.baccarat
import app.swiss.baccarat.table.BaccaratActivity

import android.app.Activity

internal enum class ResortRoom(
    val title: String,
    val english: String,
    val summary: String,
    val art: ResortArt,
    val destination: Class<out Activity>,
) {
    BACCARAT("百家乐", "BACCARAT", "庄、闲、和与指定对子", ResortArt.CARDS, BaccaratActivity::class.java),
    BLACKJACK("21 点", "BLACKJACK", "要牌、停牌、加倍与分牌", ResortArt.TWENTY_ONE, BlackjackActivity::class.java),
    ROULETTE("欧式轮盘", "EUROPEAN ROULETTE", "单零轮盘，支持内注和外注", ResortArt.WHEEL, RouletteActivity::class.java),
    SLOTS("老虎机", "SLOTS", "三转轴，中央线结算", ResortArt.SLOTS, SlotsActivity::class.java),
    SIC_BO("骰宝", "SIC BO", "三枚骰子，押大小或指定结果", ResortArt.DICE, SicBoActivity::class.java),
    VIDEO_POKER("视频扑克", "VIDEO POKER", "保留手牌，换牌后比牌型", ResortArt.POKER, VideoPokerActivity::class.java),
}
