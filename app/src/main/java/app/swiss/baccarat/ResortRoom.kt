package app.swiss.baccarat
import app.swiss.baccarat.table.BaccaratActivity

import android.app.Activity

internal enum class ResortRoom(
    val title: String,
    val english: String,
    val summary: String,
    val art: ResortArt,
    val destination: Class<out Activity>,
    val table: Boolean = true,
) {
    BACCARAT("百家乐", "BACCARAT", "庄、闲、和与指定对子", ResortArt.CARDS, BaccaratActivity::class.java),
    BLACKJACK("21 点", "BLACKJACK", "要牌、停牌、加倍与分牌", ResortArt.TWENTY_ONE, BlackjackActivity::class.java),
    ROULETTE("欧式轮盘", "EUROPEAN ROULETTE", "单零轮盘，支持内注和外注", ResortArt.WHEEL, RouletteActivity::class.java),
    SLOTS("老虎机", "SLOTS", "三转轴，中央线结算", ResortArt.SLOTS, SlotsActivity::class.java),
    SIC_BO("骰宝", "SIC BO", "三枚骰子，押大小或指定结果", ResortArt.DICE, SicBoActivity::class.java),
    VIDEO_POKER("视频扑克", "VIDEO POKER", "保留手牌，换牌后比牌型", ResortArt.POKER, VideoPokerActivity::class.java),
    KENO("基诺", "KENO", "选 2–5 个号码，按命中数返还", ResortArt.NUMBERS, KenoActivity::class.java),
    CRAPS("美式掷骰", "CRAPS", "两骰开盘，正线反线追点", ResortArt.DICE, CrapsActivity::class.java),
    THREE_POKER("三张扑克", "THREE-CARD POKER", "底注、跟注与对子副注", ResortArt.POKER, ThreePokerActivity::class.java),
    BINGO("75 球宾果", "75 BALL BINGO", "三张卡听号，抢先连线", ResortArt.NUMBERS, BingoActivity::class.java),
    HOLDEM("单挑德州扑克", "HEADS-UP HOLD’EM", "与电脑进行固定限注单挑", ResortArt.TWENTY_ONE, HoldemActivity::class.java),
    PAI_GOW("牌九扑克", "PAI GOW POKER", "七张牌拆成五张和两张", ResortArt.CARDS, PaiGowActivity::class.java),
    LOTTERY("彩票柜台", "LOTTERY", "三位数直选，每天 20:00 开奖", ResortArt.TICKET, LotteryActivity::class.java, table = false),
    LOUNGE("度假村酒廊", "RESORT LOUNGE", "点单、自助调酒与我的饮品", ResortArt.GLASS, LoungeActivity::class.java, table = false),
}
