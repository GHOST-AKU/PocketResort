package app.swiss.baccarat

import java.security.SecureRandom

internal val TABLE_WAGERS = listOf(100L, 1_000L, 5_000L, 10_000L, 50_000L)
internal const val DEFAULT_TABLE_WAGER = 1_000L

internal interface RoundTableState {
    val balance: Long
    val rounds: Long
    val inPlay: Boolean
}

internal object NumberDraw {
    private val random by lazy { SecureRandom() }

    fun nextInt(bound: Int): Int = random.nextInt(bound)

    fun sample(pool: IntRange, size: Int, next: (Int) -> Int = ::nextInt): List<Int> {
        val items = pool.toList().toIntArray()
        require(size in 0..items.size)
        for (index in 0 until size) {
            val chosen = index + next(items.size - index)
            val initial = items[index]
            items[index] = items[chosen]
            items[chosen] = initial
        }
        return items.take(size)
    }
}

internal object KenoRules {
    val pool = 1..80
    const val DRAW_SIZE = 20
    const val MAX_SELECT = 5
    val selections = 2..MAX_SELECT
    val payouts = mapOf(
        2 to listOf(0, 0, 15),
        3 to listOf(0, 0, 3, 35),
        4 to listOf(0, 0, 2, 7, 57),
        5 to listOf(0, 0, 1, 4, 15, 200),
    )

    fun chance(picks: Int, hits: Int): Double =
        combinations(DRAW_SIZE, hits) * combinations(pool.last - DRAW_SIZE, picks - hits) / combinations(pool.last, picks)

    private fun combinations(n: Int, k: Int): Double =
        (1..k).fold(1.0) { value, i -> value * (n - i + 1) / i }
}

internal data class KenoResult(val picks: Set<Int>, val draw: List<Int>, val wager: Long) {
    val hits = draw.filter { it in picks }.toSet()
    val multiplier = KenoRules.payouts.getValue(picks.size)[hits.size]
    val returned = wager * multiplier
    val net = returned - wager
}

internal data class KenoState(
    override val balance: Long,
    override val rounds: Long = 0,
    val wager: Long = DEFAULT_TABLE_WAGER,
    val picks: Set<Int> = emptySet(),
    val result: KenoResult? = null,
    val history: List<KenoResult> = emptyList(),
) : RoundTableState {
    override val inPlay get() = false
    val canDraw get() = result == null && wager <= balance && picks.size in KenoRules.selections

    fun setWager(value: Long): KenoState? =
        if (value in TABLE_WAGERS && value <= balance) copy(wager = value) else null

    fun toggle(number: Int): KenoState? = when {
        number !in KenoRules.pool -> null
        number in picks -> copy(picks = picks - number, result = null)
        picks.size < KenoRules.MAX_SELECT -> copy(picks = picks + number, result = null)
        else -> null
    }

    fun quickPick(count: Int, next: (Int) -> Int = NumberDraw::nextInt): KenoState? =
        if (count in KenoRules.selections) {
            copy(picks = NumberDraw.sample(KenoRules.pool, count, next).toSet(), result = null)
        } else null

    fun clear() = copy(picks = emptySet(), result = null)

    fun nextTicket(): KenoState? = if (result != null) copy(result = null) else null

    fun draw(numbers: List<Int> = NumberDraw.sample(KenoRules.pool, KenoRules.DRAW_SIZE)): KenoState? {
        if (!canDraw || numbers.size != KenoRules.DRAW_SIZE ||
            numbers.toSet().size != numbers.size || numbers.any { it !in KenoRules.pool }
        ) return null
        val settled = KenoResult(picks, numbers, wager)
        return copy(balance = balance + settled.net, rounds = rounds + 1, result = settled,
            history = (listOf(settled) + history).take(12))
    }
}

internal object BingoRules {
    const val CARD_SIZE = 25
    const val FREE = 12
    const val SEATS = 3
    val pool = 1..75
    const val COLUMNS = "BINGO"

    val lines = buildList {
        for (line in 0 until 5) {
            add(mask((0 until 5).map { line * 5 + it }))
            add(mask((0 until 5).map { it * 5 + line }))
        }
        add(mask((0 until 5).map { it * 6 }))
        add(mask((0 until 5).map { 4 + it * 4 }))
    }

    private fun mask(positions: List<Int>) = positions.fold(0) { bits, cell -> bits or (1 shl cell) }

    fun card(next: (Int) -> Int = NumberDraw::nextInt): BingoCard {
        val cells = IntArray(CARD_SIZE)
        for (column in 0 until 5) {
            val source = (column * 15 + 1)..(column * 15 + 15)
            val numbers = NumberDraw.sample(source, if (column == 2) 4 else 5, next).iterator()
            for (row in 0 until 5) {
                val cell = row * 5 + column
                if (cell != FREE) cells[cell] = numbers.next()
            }
        }
        return BingoCard(cells.toList())
    }

    fun displayBall(number: Int) = "${COLUMNS[(number - 1) / 15]}$number"
}

internal enum class BingoPattern(val title: String, val description: String) {
    LINE("经典连线", "完成任意一行、一列或一条对角线"),
    CORNERS("四角", "标记卡片的四个角"),
    FULL("全卡", "标记全部 24 个号码"),
    ;

    val masks get() = when (this) {
        LINE -> BingoRules.lines
        CORNERS -> listOf((1 shl 0) or (1 shl 4) or (1 shl 20) or (1 shl 24))
        FULL -> listOf((1 shl BingoRules.CARD_SIZE) - 1)
    }
}

internal data class BingoCard(val numbers: List<Int>) {
    init {
        require(numbers.size == BingoRules.CARD_SIZE && numbers.toSet().size == numbers.size)
        require(numbers.withIndex().all { (cell, number) ->
            if (cell == BingoRules.FREE) number == 0 else number in (cell % 5 * 15 + 1)..(cell % 5 * 15 + 15)
        })
    }

    fun mark(ball: Int, previous: Int): Int {
        val cell = numbers.indexOf(ball)
        return if (cell < 0) previous else previous or (1 shl cell)
    }
}

internal data class BingoRound(
    val cards: List<BingoCard>,
    val bag: List<Int>,
    val wager: Long,
    val called: Int = 0,
    val marks: List<Int> = List(BingoRules.SEATS) { 1 shl BingoRules.FREE },
    val winners: List<Int> = emptyList(),
    val pattern: BingoPattern = BingoPattern.LINE,
) {
    val balls get() = bag.take(called)
    val lastBall get() = bag.getOrNull(called - 1)
    val started get() = winners.isEmpty()
    val returned get() = if (0 in winners) wager * BingoRules.SEATS / winners.size else 0L
    val net get() = returned - wager

    fun call(): BingoRound? {
        if (!started || called == bag.size) return null
        val nextMarks = cards.mapIndexed { seat, card -> card.mark(bag[called], marks[seat]) }
        val completed = cards.indices.filter { seat ->
            pattern.masks.any { line -> nextMarks[seat] and line == line }
        }
        return copy(called = called + 1, marks = nextMarks, winners = completed)
    }

    fun completedCells(seat: Int): Int =
        pattern.masks.filter { marks[seat] and it == it }.fold(0) { sum, line -> sum or line }

    fun missingForBingo(seat: Int): Set<Int> {
        val marked = marks[seat]
        return pattern.masks.map { it and marked.inv() }.filter { Integer.bitCount(it) == 1 }
            .map { cards[seat].numbers[Integer.numberOfTrailingZeros(it)] }.toSet()
    }

    fun closest(seat: Int): Int = pattern.masks.minOf { Integer.bitCount(it and marks[seat].inv()) }
}

internal data class BingoState(
    override val balance: Long,
    override val rounds: Long = 0,
    val wager: Long = DEFAULT_TABLE_WAGER,
    val round: BingoRound? = null,
    val pattern: BingoPattern = BingoPattern.LINE,
) : RoundTableState {
    override val inPlay get() = round?.started == true
    val canStart get() = !inPlay && wager <= balance

    fun setWager(value: Long): BingoState? =
        if (!inPlay && value in TABLE_WAGERS && value <= balance) copy(wager = value) else null

    fun choosePattern(value: BingoPattern): BingoState? = if (inPlay) null else copy(pattern = value)

    fun start(
        cards: List<BingoCard> = List(BingoRules.SEATS) { BingoRules.card() },
        bag: List<Int> = NumberDraw.sample(BingoRules.pool, BingoRules.pool.count()),
    ): BingoState? {
        if (!canStart || cards.size != BingoRules.SEATS || bag.size != 75 || bag.toSet() != BingoRules.pool.toSet()) return null
        return copy(round = BingoRound(cards, bag, wager, pattern = pattern))
    }

    fun call(): BingoState? {
        val next = round?.call() ?: return null
        return if (next.started) copy(round = next)
        else copy(balance = balance + next.net, rounds = rounds + 1, round = next)
    }
}
