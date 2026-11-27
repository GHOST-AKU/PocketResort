package app.swiss.baccarat

internal enum class RewardCategory(val title: String) {
    RESORT("度假村礼遇"),
    SOUVENIRS("不得不品鉴的纪念品"),
}

internal enum class Reward(
    val id: String,
    val category: RewardCategory,
    val title: String,
    val price: Long,
    val art: Int,
    val description: String,
) {
    SUITE("suite", RewardCategory.RESORT, "总统套房", 30_000L, R.drawable.reward_suite,
        "一整层的安静，外加一条比走廊还长的浴袍。今晚唯一需要处理的，是要不要拉开窗帘。"),
    DINNER("dinner", RewardCategory.RESORT, "米其林主厨晚宴", 8_000L, R.drawable.reward_dinner,
        "主厨会用七道菜解释一颗豌豆。最后那道甜点负责把解释变成一件开心的事。"),
    POOL("pool", RewardCategory.RESORT, "私人泳池派对", 5_000L, R.drawable.reward_pool,
        "水温刚好，宾客名单由你决定。邀请一只浮圈也算派对，浮圈对此毫无异议。"),
    OPERA("opera", RewardCategory.RESORT, "歌剧院私人包厢", 12_000L, R.drawable.reward_opera,
        "天鹅绒座椅，恰到好处的距离。台上的误会会唱三幕，你只需在落幕时鼓掌。"),
    WATER("water", RewardCategory.SOUVENIRS, "一杯自来水", 1L, R.drawable.reward_water,
        "来自度假村最稳定的管线。入口平静，回甘自由，定价里没有景观溢价。"),
    BANKRUPTCY("bankruptcy", RewardCategory.SOUVENIRS, "一份破产纪念证书", 10L, R.drawable.reward_bankruptcy,
        "盖了章的重新开始。证书只记你曾经跌倒，签发日期留给站起来的那天。"),
    CAT("cat", RewardCategory.SOUVENIRS, "一只赌场吉祥物猫猫", 888L, R.drawable.reward_cat,
        "领养协议只有一条：沙发归它。它不懂概率，但对每一次开罐都有充分的信心。"),
    DEGREE("degree", RewardCategory.SOUVENIRS, "一张经济学学位证书", 5_000L, R.drawable.reward_degree,
        "毕业课题是沉没成本。典礼很短，离场时忘了拿证书，就算完成了附加题。"),
    CROWN("crown", RewardCategory.SOUVENIRS, "一顶纯金皇冠", 888_888L, R.drawable.reward_crown,
        "戴上以后，每次点头都稍微费劲。权力的重量，第一次可以用颈椎来衡量。"),
    ISLAND("island", RewardCategory.SOUVENIRS, "一座私人岛屿", 100_000_000L, R.drawable.reward_island,
        "附一棵椰树、一小段海岸和一块「今日歇业」的牌子。潮汐每天两次，准时来串门。"),
    BANK("investment_bank", RewardCategory.SOUVENIRS, "一家投资银行", 500_000_000L, R.drawable.reward_bank,
        "有黄铜招牌、会转的门，还有一台全年亮着的咖啡机。每一份预测都预留了改口的余地。"),
    DEED("casino_deed", RewardCategory.SOUVENIRS, "整座赌场的虚拟产权证", 1_000_000_000L, R.drawable.reward_deed,
        "终于，连地毯上那块洗不掉的污渍也归你。回头再看，这份产权里最贵的一栏写着「游戏」。");

    val costCents get() = price * CENTS_PER_CHIP
}
