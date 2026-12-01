package app.swiss.baccarat

internal enum class DrinkCup(val title: String) {
    HIGHBALL("高球杯"), TUMBLER("古典杯"), COUPE("碟形杯"),
    FLUTE("笛形杯"), WINE("高脚杯"), MUG("马口杯"), MARTINI("马天尼杯"),
}

internal enum class DrinkBase(val title: String, val tone: Int, val alcoholic: Boolean = false) {
    SODA("气泡水", 0xffcfebdf.toInt()), TEA("冰茶", 0xffb97745.toInt()),
    RUBY("红色气泡", 0xffc85057.toInt()), COCKTAIL("清冽鸡尾酒", 0xffded3aa.toInt(), true),
    TONIC("汤力水", 0xffe0e9c6.toInt()), GINGER_BEER("姜汁汽水", 0xffedc681.toInt()),
    COLD_BREW("冷萃咖啡", 0xff754633.toInt()), OAT_MILK("燕麦奶", 0xffe7d7b9.toInt()),
    JASMINE("茉莉茶", 0xffd9d49a.toInt()), COCONUT("椰子水", 0xffe0ece1.toInt()),
    GIN("金酒", 0xffd2dcd4.toInt(), true), RUM("朗姆酒", 0xffc49261.toInt(), true),
    WHISKY("威士忌", 0xff9e5b35.toInt(), true), TEQUILA("龙舌兰酒", 0xffe9c46e.toInt(), true),
    VODKA("伏特加", 0xffd4e7ef.toInt(), true), APERITIF("开胃酒", 0xffd5654b.toInt(), true),
}

internal enum class DrinkMixer(val title: String, val base: DrinkBase?) {
    NONE("不加辅料", null), SODA("苏打水", DrinkBase.SODA), TONIC("汤力水", DrinkBase.TONIC),
    GINGER("姜汁汽水", DrinkBase.GINGER_BEER), OAT("燕麦奶", DrinkBase.OAT_MILK),
    COCONUT("椰子水", DrinkBase.COCONUT), TEA("茉莉茶", DrinkBase.JASMINE),
}

internal enum class DrinkFlavor(val title: String, val tone: Int) {
    PLAIN("原味", 0), CITRUS("柠檬", 0xfff4cc69.toInt()), PEACH("蜜桃", 0xffeda399.toInt()),
    BERRY("莓果", 0xffac4d64.toInt()), LIME("青柠", 0xff97ad5f.toInt()),
    ORANGE("甜橙", 0xffe89445.toInt()), GRAPEFRUIT("西柚", 0xffe78a7d.toInt()),
    MINT("薄荷", 0xff66a284.toInt()), HONEY("蜂蜜", 0xffcd9853.toInt()),
    PASSION_FRUIT("百香果", 0xffdf9a43.toInt()), PINEAPPLE("菠萝", 0xfff0c561.toInt()),
    VANILLA("香草", 0xfff0d9ad.toInt()), ROSE("玫瑰", 0xffd7839d.toInt()),
    ELDERFLOWER("接骨木花", 0xffe6dfb0.toInt()),
}

internal enum class DrinkIce(val title: String) {
    CUBES("方冰"), NONE("无冰"), LARGE("大冰块"), CRUSHED("碎冰"),
}

internal enum class DrinkGarnish(val title: String) {
    NONE("无装饰"), LEMON("柠檬片"), LIME("青柠片"), ORANGE("橙皮"),
    MINT("薄荷叶"), CHERRY("红樱桃"), OLIVE("橄榄"), RIM("盐边"),
}

internal enum class DrinkEffect(val title: String) {
    NONE("无特效"), SPARKLE("像素气泡"), BLOOM("花影"), DIGITALIS("毛地黄"),
    AURORA("极光"), FOAM("绵密泡沫"),
}

internal data class DrinkRecipe(
    val cup: DrinkCup = DrinkCup.HIGHBALL,
    val base: DrinkBase = DrinkBase.SODA,
    val flavor: DrinkFlavor = DrinkFlavor.CITRUS,
    val effect: DrinkEffect = DrinkEffect.NONE,
    val ice: DrinkIce = DrinkIce.CUBES,
    val garnish: DrinkGarnish = DrinkGarnish.NONE,
    val mixer: DrinkMixer = DrinkMixer.NONE,
)

internal enum class DrinkCategory(val title: String, val tab: String) {
    ALCOHOL_FREE("无酒精", "无酒精"), CLASSIC("经典鸡尾酒", "经典"), SIGNATURE("度假村特调", "特调"),
}

internal enum class LoungeMenu(
    val title: String,
    val description: String,
    val category: DrinkCategory,
    val recipe: DrinkRecipe,
) {
    LEMON("柠檬苏打", "柠檬清香与细密气泡", DrinkCategory.ALCOHOL_FREE,
        DrinkRecipe(effect = DrinkEffect.SPARKLE, garnish = DrinkGarnish.LEMON)),
    PEACH("蜜桃冰茶", "柔和冰茶带一点蜜桃甜香", DrinkCategory.ALCOHOL_FREE,
        DrinkRecipe(DrinkCup.TUMBLER, DrinkBase.TEA, DrinkFlavor.PEACH)),
    RUBY("红桃气泡", "无酒精 · 莓果酸香，收尾轻盈", DrinkCategory.SIGNATURE,
        DrinkRecipe(DrinkCup.COUPE, DrinkBase.RUBY, DrinkFlavor.BERRY, DrinkEffect.BLOOM, DrinkIce.NONE)),
    MARTINI("晚场马天尼", "清冽干爽，缀一颗橄榄", DrinkCategory.CLASSIC,
        DrinkRecipe(DrinkCup.MARTINI, DrinkBase.COCKTAIL, DrinkFlavor.PLAIN, ice = DrinkIce.NONE, garnish = DrinkGarnish.OLIVE)),
    GINGER("姜汁青柠", "青柠酸爽，尾韵有轻微姜辣", DrinkCategory.ALCOHOL_FREE,
        DrinkRecipe(DrinkCup.MUG, DrinkBase.GINGER_BEER, DrinkFlavor.LIME, garnish = DrinkGarnish.LIME)),
    COLD_COFFEE("燕麦冷萃", "冷萃咖啡与清淡谷物香", DrinkCategory.ALCOHOL_FREE,
        DrinkRecipe(DrinkCup.TUMBLER, DrinkBase.COLD_BREW, DrinkFlavor.VANILLA, DrinkEffect.FOAM, DrinkIce.LARGE,
            mixer = DrinkMixer.OAT)),
    JASMINE("茉莉西柚茶", "茉莉香气托住西柚的微苦", DrinkCategory.ALCOHOL_FREE,
        DrinkRecipe(DrinkCup.HIGHBALL, DrinkBase.JASMINE, DrinkFlavor.GRAPEFRUIT, garnish = DrinkGarnish.MINT)),
    COCONUT("菠萝椰风", "清甜热带果香与碎冰", DrinkCategory.ALCOHOL_FREE,
        DrinkRecipe(DrinkCup.WINE, DrinkBase.COCONUT, DrinkFlavor.PINEAPPLE, ice = DrinkIce.CRUSHED)),
    OLD_FASHIONED("古典鸡尾酒", "威士忌的木香与橙皮香", DrinkCategory.CLASSIC,
        DrinkRecipe(DrinkCup.TUMBLER, DrinkBase.WHISKY, DrinkFlavor.ORANGE, ice = DrinkIce.LARGE, garnish = DrinkGarnish.ORANGE)),
    GIN_TONIC("金汤力", "清爽微苦，带青柠香气", DrinkCategory.CLASSIC,
        DrinkRecipe(DrinkCup.HIGHBALL, DrinkBase.GIN, DrinkFlavor.LIME, DrinkEffect.SPARKLE,
            garnish = DrinkGarnish.LIME, mixer = DrinkMixer.TONIC)),
    MOJITO("莫吉托", "薄荷、青柠和朗姆酒风味", DrinkCategory.CLASSIC,
        DrinkRecipe(DrinkCup.HIGHBALL, DrinkBase.RUM, DrinkFlavor.MINT, DrinkEffect.SPARKLE,
            DrinkIce.CRUSHED, DrinkGarnish.MINT, DrinkMixer.SODA)),
    MARGARITA("玛格丽特", "青柠酸香，杯沿带盐粒", DrinkCategory.CLASSIC,
        DrinkRecipe(DrinkCup.COUPE, DrinkBase.TEQUILA, DrinkFlavor.LIME, ice = DrinkIce.NONE, garnish = DrinkGarnish.RIM)),
    MULE("莫斯科骡子", "姜汁汽水的辛香与青柠", DrinkCategory.CLASSIC,
        DrinkRecipe(DrinkCup.MUG, DrinkBase.VODKA, DrinkFlavor.LIME, DrinkEffect.SPARKLE,
            DrinkIce.CRUSHED, DrinkGarnish.LIME, DrinkMixer.GINGER)),
    ORCHARD("午后果园", "无酒精 · 接骨木花与西柚香", DrinkCategory.SIGNATURE,
        DrinkRecipe(DrinkCup.WINE, DrinkBase.TONIC, DrinkFlavor.ELDERFLOWER, DrinkEffect.SPARKLE, garnish = DrinkGarnish.LEMON)),
    NIGHT("午夜极光", "无酒精 · 蜂蜜茶底映出紫色光泽", DrinkCategory.SIGNATURE,
        DrinkRecipe(DrinkCup.FLUTE, DrinkBase.JASMINE, DrinkFlavor.HONEY, DrinkEffect.AURORA, DrinkIce.NONE)),
    TERRACE("日落露台", "开胃酒 · 甜橙香和悠长微苦", DrinkCategory.SIGNATURE,
        DrinkRecipe(DrinkCup.WINE, DrinkBase.APERITIF, DrinkFlavor.ORANGE, DrinkEffect.SPARKLE,
            garnish = DrinkGarnish.ORANGE, mixer = DrinkMixer.SODA)),
    LAGOON("琥珀海湾", "朗姆酒 · 百香果与热带果香", DrinkCategory.SIGNATURE,
        DrinkRecipe(DrinkCup.TUMBLER, DrinkBase.RUM, DrinkFlavor.PASSION_FRUIT, ice = DrinkIce.CRUSHED, garnish = DrinkGarnish.CHERRY)),
    CLOUD("莓果云顶", "无酒精 · 燕麦奶和莓果酸香", DrinkCategory.SIGNATURE,
        DrinkRecipe(DrinkCup.COUPE, DrinkBase.OAT_MILK, DrinkFlavor.BERRY, DrinkEffect.FOAM, DrinkIce.NONE, DrinkGarnish.CHERRY)),
}
