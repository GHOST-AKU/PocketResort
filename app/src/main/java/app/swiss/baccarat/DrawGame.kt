package app.swiss.baccarat

/** Local daily simulations. Hours (Beijing) and chip returns are specific to the resort. */
internal enum class DrawGame(
    val code: Int, val title: String, val hour: Int,
    val mainCount: Int, val mainMax: Int, val extraCount: Int, val extraMax: Int,
    val mainName: String, val extraName: String, val odds: String,
    val prizes: Map<String, Int>,
) {
    THREE(0, "三位直选", 20, 1, 999, 0, 0, "号码", "", "1,000", mapOf("全中" to 9_000)),
    POWER(1, "强力球", 22, 5, 69, 1, 26, "白球", "强力球", "292,201,338", linkedMapOf(
        "5+1" to 100_000_000, "5+0" to 5_000_000, "4+1" to 300_000, "4+0" to 25_000,
        "3+1" to 10_000, "3+0" to 700, "2+1" to 600, "1+1" to 120, "0+1" to 120,
    )),
    DOUBLE(2, "双色球", 21, 6, 33, 1, 16, "红球", "蓝球", "17,721,088", linkedMapOf(
        "6+1" to 10_000_000, "6+0" to 1_000_000, "5+1" to 80_000, "5+0" to 5_000,
        "4+1" to 5_000, "4+0" to 200, "3+1" to 200, "2+1" to 50, "1+1" to 50, "0+1" to 50,
    )),
    LOTTO(3, "大乐透", 12, 5, 35, 2, 12, "前区", "后区", "21,425,712", linkedMapOf(
        "5+2" to 10_000_000, "5+1" to 1_000_000, "5+0" to 150_000, "4+2" to 80_000,
        "4+1" to 5_000, "4+0" to 1_800, "3+2" to 1_800, "3+1" to 200, "2+2" to 200,
        "3+0" to 60, "2+1" to 60, "1+2" to 60, "0+2" to 60,
    )),
    SIX(4, "六合彩", 16, 6, 49, 0, 0, "正码", "特别号", "13,983,816", linkedMapOf(
        "6+0" to 10_000_000, "5+1" to 1_000_000, "5+0" to 80_000, "4+1" to 30_000,
        "4+0" to 1_200, "3+1" to 700, "3+0" to 180,
    ));

    val rule get() = when (this) {
        THREE -> "输入三位数字，可重复、可用零开头。数字和顺序必须完全相同。"
        SIX -> "49 选 6。另从剩余 43 球中开出特别号，选号时无需另选。"
        else -> "$mainName $mainMax 选 $mainCount，$extraName $extraMax 选 $extraCount。区内不重复，顺序不限。"
    }

    fun random(result: Boolean, next: (Int) -> Int = NumberDraw::nextInt): DrawPick {
        if (this == THREE) return DrawPick.digits(next(1_000))
        val special = this == SIX && result
        val balls = NumberDraw.sample(1..mainMax, mainCount + (if (special) 1 else 0), next)
        val bonus = if (special) balls.takeLast(1) else NumberDraw.sample(1..extraMax, extraCount, next).sorted()
        return DrawPick(this, balls.take(mainCount).sorted(), bonus)
    }
}

internal data class DrawPick(val game: DrawGame, val main: List<Int>, val extra: List<Int> = emptyList()) {
    companion object {
        fun digits(number: Int) = DrawPick(DrawGame.THREE, listOf(number))
    }

    fun valid(result: Boolean): Boolean {
        if (game == DrawGame.THREE) return main.singleOrNull() in 0..999 && extra.isEmpty()
        fun validZone(values: List<Int>, size: Int, max: Int) = values.size == size &&
            values.all { it in 1..max } && values.zipWithNext().all { (a, b) -> a < b }
        if (!validZone(main, game.mainCount, game.mainMax)) return false
        return if (game == DrawGame.SIX && result) {
            validZone(extra, 1, game.mainMax) && extra.first() !in main
        } else validZone(extra, game.extraCount, game.extraMax)
    }

    fun display(): String {
        if (game == DrawGame.THREE) return LotteryRules.format(main.single())
        fun zone(numbers: List<Int>) = numbers.joinToString(" ") { it.toString().padStart(2, '0') }
        return zone(main) + if (extra.isEmpty()) "" else " + " + zone(extra)
    }

    fun hits(result: DrawPick): String {
        require(result.game == game)
        if (game == DrawGame.THREE) return if (main == result.main) "全中" else "未中"
        val regular = main.count { it in result.main }
        val bonus = (if (game == DrawGame.SIX) main else extra).count { it in result.extra }
        return "$regular+$bonus"
    }

    fun payout(result: DrawPick) = (game.prizes[hits(result)] ?: 0) * CENTS_PER_CHIP
}

internal data class DrawSlot(val game: DrawGame, val at: Long)
