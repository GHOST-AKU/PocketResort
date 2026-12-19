package app.swiss.baccarat

import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

internal data class LotteryPeriod(val drawAt: Long, val cutoffAt: Long)
internal enum class LotteryPhase { SELLING, CLOSED, CLOCK_CHANGED }

internal data class LotteryWindow(
    val period: LotteryPeriod,
    val phase: LotteryPhase,
    val sealedThrough: Long,
)

internal data class LotteryTicket(val id: String, val pick: DrawPick, val purchasedAt: Long, val drawAt: Long) {
    val slot get() = DrawSlot(pick.game, drawAt)
}

internal data class LotteryLedger(
    val sealedThrough: Long = 0,
    val tickets: List<LotteryTicket> = emptyList(),
    val results: Map<DrawSlot, DrawPick> = emptyMap(),
) {
    val nextPendingDraw get() = tickets.filter { it.slot !in results }.minOfOrNull { it.drawAt }

    fun advance(
        now: Long,
        watchedDraw: DrawSlot? = null,
        next: (Int) -> Int = NumberDraw::nextInt,
    ): LotteryAdvance {
        val closed = LotteryRules.window(now, sealedThrough).sealedThrough
        val ticketsByDraw = tickets.groupBy(LotteryTicket::slot)
        val due = ticketsByDraw.keys.filterTo(mutableSetOf()) { it.at <= now && it !in results }
        if (watchedDraw != null && watchedDraw.at <= now && watchedDraw !in results) {
            due.add(watchedDraw)
        }
        if (due.isEmpty()) return LotteryAdvance(if (closed == sealedThrough) this else copy(sealedThrough = closed), 0)

        val drawn = results.toMutableMap()
        var paid = 0L
        for (slot in due.sortedBy { it.at }) {
            val result = slot.game.random(result = true, next)
            drawn[slot] = result
            paid += ticketsByDraw[slot].orEmpty().sumOf { it.pick.payout(result) }
        }
        val latest = drawn.keys.groupBy { it.game }.values.map { group -> group.maxBy { it.at } }
        val logged = drawn.filterKeys { it in ticketsByDraw || it in latest }
        return LotteryAdvance(copy(sealedThrough = closed, results = logged), paid)
    }
}

internal data class LotteryAdvance(val ledger: LotteryLedger, val paid: Long)

internal enum class LotterySaleStatus { BOUGHT, CLOSED, PERIOD_CHANGED, INSUFFICIENT, TABLE_ACTIVE, RESTING, SAVE_FAILED }
internal data class LotterySale(val status: LotterySaleStatus, val ticket: LotteryTicket? = null)
internal data class LotterySnapshot(val account: ChipSnapshot, val saved: Boolean = true)

internal object LotteryRules {
    const val PRICE = 10 * CENTS_PER_CHIP
    private const val CUTOFF_LEAD = 60_000L
    private val zone = TimeZone.getTimeZone("Asia/Shanghai")

    private const val HOUR = 3_600_000L
    private const val DAY = 24 * HOUR

    fun window(now: Long, cutoffWatermark: Long, game: DrawGame = DrawGame.THREE): LotteryWindow {
        val midnight = Calendar.getInstance(zone, Locale.ROOT).apply {
            timeInMillis = now
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val today = midnight + game.hour * HOUR
        val next = if (now < today) today else today + DAY
        // A single chronological watermark protects all five daily cutoffs from clock rollback.
        val closed = DrawGame.entries.maxOf {
            val at = midnight + it.hour * HOUR
            if (now >= at - CUTOFF_LEAD) at else at - DAY
        }
        val watermark = maxOf(cutoffWatermark, closed)
        val phase = when {
            now < next - CUTOFF_LEAD && next <= watermark -> LotteryPhase.CLOCK_CHANGED
            now < next - CUTOFF_LEAD -> LotteryPhase.SELLING
            else -> LotteryPhase.CLOSED
        }
        return LotteryWindow(LotteryPeriod(next, next - CUTOFF_LEAD), phase, watermark)
    }

    fun time(at: Long): String = displayTime(at, "HH:mm")

    fun date(drawAt: Long): String = displayTime(drawAt, "yyyy-MM-dd")

    fun timestamp(time: Long): String = displayTime(time, "yyyy-MM-dd HH:mm")

    private fun displayTime(time: Long, pattern: String): String =
        SimpleDateFormat(pattern, Locale.ROOT).apply { timeZone = zone }.format(Date(time))

    fun format(number: Int): String = number.toString().padStart(3, '0')
}

private fun DataInputStream.readPick(version: Int, result: Boolean): DrawPick {
    val pick = if (version == 1) DrawPick.digits(readInt()) else {
        val code = readUnsignedByte()
        val game = DrawGame.entries.firstOrNull { it.code == code } ?: throw IOException("Unknown draw")
        val size = if (game == DrawGame.SIX && result) 1 else game.extraCount
        DrawPick(game, List(game.mainCount) { readUnsignedShort() }, List(size) { readUnsignedShort() })
    }
    if (!pick.valid(result)) throw IOException("Invalid lottery numbers")
    return pick
}

private fun DataOutputStream.writePick(pick: DrawPick) {
    writeByte(pick.game.code)
    pick.main.forEach(::writeShort)
    pick.extra.forEach(::writeShort)
}

internal fun DataInputStream.readLotteryLedger(): LotteryLedger {
    if (available() == 0) return LotteryLedger()
    val version = readInt()
    if (version !in 1..LOTTERY_VERSION) throw IOException("Unknown lottery data version")
    val closed = readLong()
    val count = readInt()
    if (count !in 0..available() / 22) throw IOException("Invalid ticket count")
    val tickets = buildList {
        val ids = mutableSetOf<String>()
        repeat(count) {
            val id = readUTF()
            val pick = readPick(version, false)
            val bought = readLong()
            val draw = readLong()
            if (id.isEmpty() || !ids.add(id) || bought >= draw) throw IOException("Invalid ticket")
            add(LotteryTicket(id, pick, bought, draw))
        }
    }
    val resultCount = readInt()
    if (resultCount !in 0..tickets.size + DrawGame.entries.size) throw IOException("Invalid draw count")
    val results = buildMap {
        repeat(resultCount) {
            val draw = readLong()
            val pick = readPick(version, true)
            if (put(DrawSlot(pick.game, draw), pick) != null) throw IOException("Duplicate draw")
        }
    }
    return LotteryLedger(closed, tickets, results)
}

internal fun DataOutputStream.writeLotteryLedger(ledger: LotteryLedger) {
    writeInt(LOTTERY_VERSION)
    writeLong(ledger.sealedThrough)
    writeInt(ledger.tickets.size)
    for (ticket in ledger.tickets) {
        writeUTF(ticket.id)
        writePick(ticket.pick)
        writeLong(ticket.purchasedAt)
        writeLong(ticket.drawAt)
    }
    writeInt(ledger.results.size)
    for ((slot, pick) in ledger.results) {
        writeLong(slot.at)
        writePick(pick)
    }
}

private const val LOTTERY_VERSION = 2
