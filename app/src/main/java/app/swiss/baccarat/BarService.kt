package app.swiss.baccarat

// The guest describes a style rather than prescribing a single winning recipe.
internal enum class GuestOrder(
    val guest:String, val request:String, val cue:String, val reply:String,
) {
    TERRACE("露台的钢琴师","下一场还要弹琴。想喝杯没酒精的，有点茶香，有气泡就更好了。",
        "无酒精 · 茶香 · 气泡","好清亮。杯底的气泡像一串断奏。"),
    SUITE("住在 706 的客人","喜欢威士忌，想慢慢喝。只放一块大冰，用吧勺搅凉，再给我一点橙皮香。",
        "威士忌 · 大冰 · 搅拌 · 橙皮","就是这股橙皮香。剩下的时间，留给冰慢慢融化。"),
    OPERA("刚散场的歌手","想喝粉红色的花果特调。摇过，滤净冰，用碟形杯送来。",
        "红果 · 摇和 · 无冰 · 碟形杯","颜色像今晚谢幕时的灯。谢谢你记得滤掉冰。"),
    HARBOR("夜航归来的船长","咖啡要浓，酒就免了。想要一层绵密的泡沫，别忘了咖啡豆。",
        "无酒精 · 咖啡 · 泡沫 · 咖啡豆","刚凑近就闻到咖啡香。我从海上就惦记这一口。"),
    ORCHARD("花园里的常客","来杯清爽的金酒长饮，汤力多一点，加片青柠，用高球杯。",
        "金酒 · 多汤力 · 青柠片 · 高球杯","青柠的香气先到，尾调才是汤力的苦。刚刚好。");

    fun unmet(r:DrinkRecipe):List<String> = buildList {
        if(r.effect==DrinkEffect.DIGITALIS) add("客单不能使用休息彩蛋")
        when(this@GuestOrder) {
            TERRACE -> {
                if(r.hasAlcohol) add("这杯需要完全无酒精")
                if(r.base !in listOf(DrinkBase.TEA,DrinkBase.JASMINE,DrinkBase.MATCHA,DrinkBase.HIBISCUS) &&
                    r.mixer!=DrinkMixer.TEA) add("用茶作基底或辅料")
                if(!r.carbonated) add("试试加入苏打水，视觉气泡不能代替含气饮料")
            }
            SUITE -> {
                if(r.base!=DrinkBase.WHISKY) add("改用威士忌基底")
                if(r.ice!=DrinkIce.LARGE) add("用一块大冰")
                if(r.method!=BarMethod.STIR) add("用吧勺搅拌")
                if(r.garnish!=DrinkGarnish.ORANGE) add("杯沿添一弯橙皮")
            }
            OPERA -> {
                if(r.flavor !in listOf(DrinkFlavor.BERRY,DrinkFlavor.PLUM,DrinkFlavor.ROSE,DrinkFlavor.GRAPEFRUIT) &&
                    r.base!=DrinkBase.HIBISCUS) add("试试莓果风味或洛神花茶")
                if(r.method!=BarMethod.SHAKE) add("选不含气的基底，再用摇壶")
                if(r.ice!=DrinkIce.NONE) add("上杯时不留冰")
                if(r.cup!=DrinkCup.COUPE) add("用碟形杯")
            }
            HARBOR -> {
                if(r.hasAlcohol) add("客人要无酒精饮品")
                if(r.base!=DrinkBase.COLD_BREW && r.mixer!=DrinkMixer.COFFEE) add("用冷萃基底或浓缩咖啡")
                if(r.effect!=DrinkEffect.FOAM) add("加一层绵密泡沫")
                if(r.garnish!=DrinkGarnish.BEANS) add("点缀咖啡豆")
            }
            ORCHARD -> {
                if(r.base!=DrinkBase.GIN) add("改用金酒")
                if(r.mixer!=DrinkMixer.TONIC || r.mixerMl<=r.baseMl) add("汤力水的用量要比基底多")
                if(r.garnish!=DrinkGarnish.LIME) add("杯口放一片青柠")
                if(r.cup!=DrinkCup.HIGHBALL) add("用高球杯")
            }
        }
    }
}

internal val DrinkRecipe.tasting:String get() {
    val nose=when {
        garnish==DrinkGarnish.ORANGE -> "橙皮先香"
        garnish==DrinkGarnish.MINT -> "薄荷清凉"
        garnish==DrinkGarnish.BEANS -> "烘焙香"
        flavorDose*4>=total -> "${flavor.title}主调"
        flavorDose>0 -> "${flavor.title}轻香"
        else -> "${base.title}原香"
    }
    val body=when {
        effect==DrinkEffect.FOAM -> "绵密"
        carbonated -> "清爽有气"
        mixerDose>=baseMl -> "轻盈"
        method==BarMethod.SHAKE -> "柔和"
        else -> "醇厚"
    }
    val finish=when {
        mixer==DrinkMixer.TONIC || base==DrinkBase.APERITIF || flavor==DrinkFlavor.BITTER -> "微苦收尾"
        ice==DrinkIce.CRUSHED -> "冰爽短尾"
        flavor in listOf(DrinkFlavor.LIME,DrinkFlavor.CITRUS,DrinkFlavor.GRAPEFRUIT) -> "酸亮回味"
        ice==DrinkIce.LARGE -> "慢融"
        else -> "${base.title}余韵"
    }
    return "$nose  ·  $body  ·  $finish"
}
