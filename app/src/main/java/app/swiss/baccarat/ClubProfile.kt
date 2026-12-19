package app.swiss.baccarat

internal enum class ClubTier(
    val title: String, val required: Int, val finish: String,
) {
    BAY("海湾", 1, "海湾落日"),
    LAGOON("翡翠", 3, "碧海晨光"),
    PEARL("珍珠", 5, "蓝调夜幕"),
    CROWN("皇冠", 8, "黄金时刻");

    val next get() = entries.getOrNull(ordinal + 1)
}

internal enum class ClubBadge(val title: String, val hint: String, val art: Int) {
    ARRIVAL("初次入住", "领取度假村会员卡", R.drawable.reward_suite),
    DRINK("海风入杯", "在酒廊或客房点一杯饮品", R.drawable.lobby_bar),
    MIX("独家配方", "亲手完成一次自助调酒", R.drawable.lobby_bar),
    TICKET("留作纪念", "收集第一张彩票票根", R.drawable.lobby_ticket),
    SOUVENIR("伴手礼", "兑换任意一款纪念品", R.drawable.lobby_gift),
    CAT("窗台常客", "领养一只度假村猫咪", R.drawable.reward_cat),
    RESORT("特别款待", "兑换任意一项度假村礼遇", R.drawable.reward_dinner),
    SUITE("顶层夜景", "兑换总统套房", R.drawable.reward_crown)
}

// Membership is a projection of the existing local ledgers. No second chip balance.
internal class ClubProfile(val account: ChipSnapshot, drinks: List<DrinkRecord>) {
    val drinkCount = drinks.size
    val gifts = drinks.count { it.source == DrinkSource.GIFT }
    val tickets = account.lottery.tickets.size + account.scratch.size
    val purchases = Reward.entries.filter { account.owned(it) > 0 }
    val privileges = purchases.filter { it.category == RewardCategory.RESORT }
    val badges = buildSet {
        add(ClubBadge.ARRIVAL)
        if (drinks.any { it.source == DrinkSource.ORDER }) add(ClubBadge.DRINK)
        if (drinks.any { it.source == DrinkSource.MIX }) add(ClubBadge.MIX)
        if (tickets > 0) add(ClubBadge.TICKET)
        if (purchases.any { it.category == RewardCategory.SOUVENIRS }) add(ClubBadge.SOUVENIR)
        if (account.hasCat) add(ClubBadge.CAT)
        if (privileges.isNotEmpty()) add(ClubBadge.RESORT)
        if (account.owned(Reward.SUITE) > 0) add(ClubBadge.SUITE)
    }
    val tier = ClubTier.entries.last { it.required <= badges.size }
    fun finish(preference: String?) = ClubTier.entries.firstOrNull {
        it.name == preference && it.required <= badges.size
    } ?: tier
}
