package app.swiss.baccarat

import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException

internal enum class ScratchSymbol(val face: String, val title: String) {
    DIAMOND("◆", "钻石"), CROWN("♛", "皇冠"), STAR("★", "星星"), CLUB("♣", "梅花"), SUN("☀︎", "太阳"),
}

internal data class ScratchTier(val chips: Int, val weight: Int, val condition: String)

internal enum class ScratchKind(
    val wireId: Int,
    val title: String,
    val subtitle: String,
    val rule: String,
    val cells: Int,
    val price: Long = 10 * CENTS_PER_CHIP,
) {
    LEGACY(0, "九格刮票", "NINE GRID", "刮开九格，至少三格与目标符号相同。", 9),
    TRIPLE(1, "度假村三连", "RESORT TRIO", "刮出三枚相同的印章，按印章兑奖。", 6),
    ROOM(2, "幸运房号", "LUCKY ROOM", "先刮出钥匙房号，再找五扇门中与它同号的一扇。命中楼层决定返还。", 6),
    TREASURE(3, "海岛寻宝", "ISLAND TREASURE", "选一条航线，刮开沿途四个宝箱。每个宝箱的筹码相加就是本票返还。", 4),
    STARS(4, "星轨连线", "STAR LINES", "刮出整行、整列或对角线的三颗星即连线。交叉的星可以重复计线。", 9),
    SUM(5, "雪峰 21", "SUMMIT 21", "将六块路标上的数字相加。总和 18 至 21 有奖，超过 21 不中奖。", 6),
    EXPRESS(6, "倍数快车", "EXPRESS", "每列上方的筹码乘以下方倍数，再把三列的结果相加。", 6),
}

internal enum class ScratchRoute(val caption: String) {
    REEF("珊瑚礁"), LIGHTHOUSE("灯塔湾"), PALMS("椰林岸"),
}

internal object ScratchRules {
    private val legacyPrizes = listOf(0, 0, 0, 12, 36, 150, 500, 2_000, 2_000, 2_000)
    private val stamps = listOf(ScratchSymbol.SUN, ScratchSymbol.DIAMOND, ScratchSymbol.STAR, ScratchSymbol.CROWN)
    private val stampPrizes = listOf(10, 20, 50, 250)
    private val rooms = (2..8).flatMap { floor -> (1..12).map { floor * 100 + it } }

    val lines = listOf(
        listOf(0, 1, 2), listOf(3, 4, 5), listOf(6, 7, 8),
        listOf(0, 3, 6), listOf(1, 4, 7), listOf(2, 5, 8),
        listOf(0, 4, 8), listOf(2, 4, 6),
    )
    private val patterns by lazy {
        (0 until 512).map { mask -> List(9) { mask shr it and 1 } }
            .groupBy { cells -> lines.count { line -> line.all { cells[it] == 1 } }.coerceAtMost(4) }
    }

    fun tiers(kind: ScratchKind): List<ScratchTier> = when (kind) {
        ScratchKind.STARS -> listOf(
            ScratchTier(0, 60, "没有连线"), ScratchTier(10, 25, "1 条线"),
            ScratchTier(20, 10, "2 条线"), ScratchTier(50, 4, "3 条线"), ScratchTier(250, 1, "4 条及以上"),
        )
        ScratchKind.SUM -> listOf(
            ScratchTier(0, 50, "低于 18 或超出 21"), ScratchTier(5, 24, "合计 18"),
            ScratchTier(15, 16, "合计 19"), ScratchTier(35, 8, "合计 20"), ScratchTier(130, 2, "合计 21"),
        )
        ScratchKind.EXPRESS -> listOf(
            ScratchTier(0, 40, "三列均为零"), ScratchTier(4, 25, "合计 4"), ScratchTier(8, 20, "合计 8"),
            ScratchTier(20, 10, "合计 20"), ScratchTier(50, 4, "合计 50"), ScratchTier(240, 1, "合计 240"),
        )
        ScratchKind.LEGACY -> emptyList()
        ScratchKind.TRIPLE -> listOf(
            ScratchTier(0, 60, "未成三连"),
            ScratchTier(10, 25, "三枚太阳"),
            ScratchTier(20, 10, "三枚钻石"),
            ScratchTier(50, 4, "三枚星星"),
            ScratchTier(250, 1, "三枚皇冠"),
        )
        ScratchKind.ROOM -> listOf(
            ScratchTier(0, 50, "没有同号房"),
            ScratchTier(5, 24, "命中 2–3 层"),
            ScratchTier(15, 16, "命中 4–5 层"),
            ScratchTier(35, 8, "命中 6–7 层"),
            ScratchTier(130, 2, "命中 8 层"),
        )
        ScratchKind.TREASURE -> listOf(
            ScratchTier(0, 40, "宝箱合计"),
            ScratchTier(4, 25, "宝箱合计"),
            ScratchTier(8, 20, "宝箱合计"),
            ScratchTier(20, 10, "宝箱合计"),
            ScratchTier(50, 4, "宝箱合计"),
            ScratchTier(240, 1, "宝箱合计"),
        )
    }

    fun legacyPrizes() = legacyPrizes
    fun highest(kind: ScratchKind) = tiers(kind).lastOrNull()?.chips ?: legacyPrizes.last()

    fun newTicket(
        id: String,
        now: Long,
        kind: ScratchKind,
        route: ScratchRoute? = null,
        next: (Int) -> Int = NumberDraw::nextInt,
    ): ScratchTicket {
        require(kind != ScratchKind.LEGACY && (route != null) == (kind == ScratchKind.TREASURE))
        var roll = next(100)
        val prize = tiers(kind).first { tier ->
            roll -= tier.weight
            roll < 0
        }.chips
        val faces = when (kind) {
            ScratchKind.TRIPLE -> {
                val winning = stamps.getOrNull(stampPrizes.indexOf(prize))
                val pool = stamps.filter { it != winning }.flatMap { listOf(it.ordinal, it.ordinal) }
                val fillers = shuffled(pool, next).take(kind.cells - if (winning == null) 0 else 3)
                shuffled(if (winning == null) fillers else fillers + List(3) { winning.ordinal }, next)
            }
            ScratchKind.ROOM -> {
                val targets = if (prize == 0) rooms else rooms.filter { roomPrize(it) == prize }
                val key = targets[next(targets.size)]
                val otherDoors = shuffled(rooms.filter { it != key }, next).take(if (prize == 0) 5 else 4)
                listOf(key) + shuffled(if (prize == 0) otherDoors else otherDoors + key, next)
            }
            ScratchKind.TREASURE -> {
                val cuts = (List(kind.cells - 1) { next(prize + 1) } + listOf(0, prize)).sorted()
                shuffled(cuts.zipWithNext { left, right -> right - left }, next)
            }
            ScratchKind.STARS -> {
                val count = tiers(kind).indexOfFirst { it.chips == prize }
                val pool = patterns.getValue(count)
                pool[next(pool.size)]
            }
            ScratchKind.SUM -> {
                val tier = tiers(kind).indexOfFirst { it.chips == prize }
                var total = if (tier > 0) 17 + tier else if (next(2) == 0) 10 + next(8) else 22 + next(9)
                shuffled(List(6) { i ->
                    val low = maxOf(1, total - (5 - i) * 6)
                    val high = minOf(6, total - (5 - i))
                    (low + next(high - low + 1)).also { total -= it }
                }, next)
            }
            ScratchKind.EXPRESS -> {
                val cuts = listOf(0, next(prize + 1), next(prize + 1), prize).sorted()
                val totals = cuts.zipWithNext { a, b -> b - a }
                val factors = totals.map { total ->
                    val factors = (1..5).filter { total % it == 0 }
                    factors[next(factors.size)]
                }
                totals.zip(factors) { value, factor -> value / factor } + factors
            }
            ScratchKind.LEGACY -> error("Legacy tickets can only be restored")
        }
        check(payoutFor(kind, faces) == prize)
        return ScratchTicket(id, now, kind, faces, prize * CENTS_PER_CHIP, route = route)
    }

    // Validate the printed result independently of the selected prize tier.
    fun payoutFor(kind: ScratchKind, faces: List<Int>, target: Int = -1): Int? {
        if (faces.size != kind.cells || (kind != ScratchKind.LEGACY && target != -1)) return null
        return when (kind) {
            ScratchKind.STARS -> {
                if (faces.any { it !in 0..1 }) return null
                val count = lines.count { line -> line.all { faces[it] == 1 } }
                tiers(kind)[minOf(count, 4)].chips
            }
            ScratchKind.SUM -> {
                if (faces.any { it !in 1..6 }) return null
                val total = faces.sum()
                if (total in 18..21) tiers(kind)[total - 17].chips else 0
            }
            ScratchKind.EXPRESS -> {
                if (faces.take(3).any { it !in 0..240 } || faces.drop(3).any { it !in 1..5 }) return null
                val total = (0..2).sumOf { faces[it] * faces[it + 3] }
                total.takeIf { tiers(kind).any { tier -> tier.chips == total } }
            }
            ScratchKind.LEGACY -> {
                if (target !in ScratchSymbol.entries.indices || faces.any { it !in ScratchSymbol.entries.indices }) {
                    return null
                }
                legacyPrizes[faces.count { it == target }]
            }
            ScratchKind.TRIPLE -> {
                if (faces.any { face -> stamps.none { it.ordinal == face } }) return null
                val triples = faces.groupingBy { it }.eachCount().filterValues { it >= 3 }
                if (triples.size > 1 || triples.values.any { it != 3 }) return null
                val mark = triples.keys.singleOrNull() ?: return 0
                stampPrizes[stamps.indexOf(ScratchSymbol.entries[mark])]
            }
            ScratchKind.ROOM -> {
                if (faces.any { it !in rooms }) return null
                val doors = faces.drop(1)
                if (doors.distinct().size != doors.size) return null
                if (faces.first() in doors) roomPrize(faces.first()) else 0
            }
            ScratchKind.TREASURE -> {
                if (faces.any { it !in 0..240 }) return null
                faces.sum().takeIf { total -> tiers(kind).any { it.chips == total } }
            }
        }
    }

    private fun roomPrize(room: Int) = when (room / 100) {
        2, 3 -> 5
        4, 5 -> 15
        6, 7 -> 35
        else -> 130
    }

    private fun <T> shuffled(items: List<T>, next: (Int) -> Int): List<T> = items.toMutableList().apply {
        for (i in lastIndex downTo 1) {
            val j = next(i + 1)
            val item = this[i]
            this[i] = this[j]
            this[j] = item
        }
    }
}

internal object ScratchCoating {
    const val COLUMNS = 10
    const val ROWS = 6
    const val FULL = (1L shl (COLUMNS * ROWS)) - 1
    private const val CLEAR_AT = 39

    fun merge(previous: Long, stroke: Long): Long {
        val mask = (previous or stroke) and FULL
        return if (java.lang.Long.bitCount(mask) >= CLEAR_AT) FULL else mask
    }
}

internal data class ScratchTicket(
    val id: String,
    val purchasedAt: Long,
    val kind: ScratchKind,
    val faces: List<Int>,
    val award: Long,
    val price: Long = kind.price,
    val route: ScratchRoute? = null,
    val target: Int = -1,
    val coating: List<Long> = List(kind.cells) { 0L },
    val settled: Boolean = false,
) {
    val complete get() = coating.all { it == ScratchCoating.FULL }
    val revealedCount get() = coating.count { it == ScratchCoating.FULL }
    val started get() = coating.any { it != 0L }
    val payout get() = if (settled) award else 0L
    fun isRevealed(cell: Int) = coating[cell] == ScratchCoating.FULL

    fun withStroke(stroke: List<Long>): ScratchTicket {
        require(stroke.size == kind.cells)
        val next = coating.mapIndexed { index, mask -> ScratchCoating.merge(mask, stroke[index]) }
        return if (next == coating) this else copy(coating = next)
    }

    fun isMatch(cell: Int, masks: List<Long> = coating): Boolean {
        if (masks[cell] != ScratchCoating.FULL) return false
        return when (kind) {
            ScratchKind.STARS -> ScratchRules.lines.any { line ->
                cell in line && line.all { masks[it] == ScratchCoating.FULL && faces[it] == 1 }
            }
            ScratchKind.SUM -> masks.all { it == ScratchCoating.FULL } && award > 0
            ScratchKind.EXPRESS -> {
                val col = cell % 3
                masks[col] == ScratchCoating.FULL && masks[col + 3] == ScratchCoating.FULL && faces[col] > 0
            }
            ScratchKind.LEGACY -> faces[cell] == target
            ScratchKind.TRIPLE -> faces.indices.count {
                masks[it] == ScratchCoating.FULL && faces[it] == faces[cell]
            } >= 3
            ScratchKind.ROOM -> cell != 0 && masks[0] == ScratchCoating.FULL && faces[cell] == faces[0]
            ScratchKind.TREASURE -> faces[cell] > 0
        }
    }
}

internal enum class ScratchStatus { OK, OPEN_TICKET, INSUFFICIENT, TABLE_ACTIVE, RESTING, SAVE_FAILED }
internal data class ScratchChange(val status: ScratchStatus, val ticket: ScratchTicket? = null)

internal fun DataInputStream.readScratchTickets(): List<ScratchTicket> {
    if (available() == 0) return emptyList()
    val version = readInt()
    if (version !in 1..SCRATCH_VERSION) throw IOException("Unknown scratch ticket version")
    val count = readInt()
    if (count < 0 || count > available() / 22) throw IOException("Invalid scratch ticket count")
    val ids = mutableSetOf<String>()
    var pending = false
    return List(count) {
        val id = readUTF()
        val time = readLong()
        if (id.isEmpty() || id.length > 64 || !ids.add(id)) throw IOException("Invalid scratch ticket id")
        val ticket = if (version == 1) readLegacyTicket(id, time) else readPrintedTicket(id, time)
        if (!ticket.complete) {
            if (pending) throw IOException("Multiple open scratch tickets")
            pending = true
        }
        ticket
    }
}

private fun DataInputStream.readLegacyTicket(id: String, time: Long): ScratchTicket {
    val kind = ScratchKind.LEGACY
    val target = readUnsignedByte()
    val faces = List(kind.cells) { readUnsignedByte() }
    val mask = readUnsignedShort()
    val all = (1 shl kind.cells) - 1
    val prize = ScratchRules.payoutFor(kind, faces, target) ?: throw IOException("Invalid legacy scratch symbols")
    if (mask > all) throw IOException("Invalid legacy scratch mask")
    return ScratchTicket(id, time, kind, faces, prize * CENTS_PER_CHIP, target = target,
        coating = List(kind.cells) { if (mask and (1 shl it) != 0) ScratchCoating.FULL else 0L },
        settled = mask == all)
}

private fun DataInputStream.readPrintedTicket(id: String, time: Long): ScratchTicket {
    val kindId = readUnsignedByte()
    val kind = ScratchKind.entries.firstOrNull { it.wireId == kindId } ?: throw IOException("Invalid ticket kind")
    if (readUnsignedByte() != 1) throw IOException("Unknown ticket rules")
    val routeId = readByte().toInt()
    val route = if (routeId == -1) null else ScratchRoute.entries.getOrNull(routeId)
        ?: throw IOException("Invalid route")
    val target = readByte().toInt()
    val price = readLong()
    val award = readLong()
    val settled = readBoolean()
    val faces = List(kind.cells) { readUnsignedShort() }
    val coating = List(kind.cells) { readLong() }
    val result = ScratchRules.payoutFor(kind, faces, target)
    if ((route != null) != (kind == ScratchKind.TREASURE) || price != kind.price ||
        result == null || award != result * CENTS_PER_CHIP ||
        coating.any { it !in 0..ScratchCoating.FULL || ScratchCoating.merge(0L, it) != it } ||
        (settled && coating.any { it != ScratchCoating.FULL })
    ) {
        throw IOException("Invalid printed scratch ticket")
    }
    return ScratchTicket(id, time, kind, faces, award, price, route, target, coating, settled)
}

internal fun DataOutputStream.writeScratchTickets(tickets: List<ScratchTicket>) {
    writeInt(SCRATCH_VERSION)
    writeInt(tickets.size)
    for (ticket in tickets) {
        writeUTF(ticket.id)
        writeLong(ticket.purchasedAt)
        writeByte(ticket.kind.wireId)
        writeByte(1) // Rules used when this ticket was printed.
        writeByte(ticket.route?.ordinal ?: -1)
        writeByte(ticket.target)
        writeLong(ticket.price)
        writeLong(ticket.award)
        writeBoolean(ticket.settled)
        ticket.faces.forEach(::writeShort)
        ticket.coating.forEach(::writeLong)
    }
}

private const val SCRATCH_VERSION = 2
