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

internal data class LotteryTicket(val id: String, val number: Int, val purchasedAt: Long, val drawAt: Long)

internal data class LotteryLedger(
    val sealedThrough: Long = 0,
    val tickets: List<LotteryTicket> = emptyList(),
    val results: Map<Long, Int> = emptyMap(),
) {
    val nextPendingDraw get() = tickets.filter { it.drawAt !in results }.minOfOrNull { it.drawAt }

    fun advance(
        now: Long,
        watchedDraw: Long? = null,
        next: (Int) -> Int = NumberDraw::nextInt,
    ): LotteryAdvance {
        val closed = LotteryRules.window(now, sealedThrough).sealedThrough
        val ticketsByDraw = tickets.groupBy(LotteryTicket::drawAt)
        val due = ticketsByDraw.keys.filterTo(mutableSetOf()) { it <= now && it !in results }
        if (watchedDraw != null && watchedDraw <= now && watchedDraw !in results) {
            due.add(watchedDraw)
        }
        if (due.isEmpty()) return LotteryAdvance(if (closed == sealedThrough) this else copy(sealedThrough = closed), 0)

        val drawn = results.toMutableMap()
        var paid = 0L
        for (drawAt in due.sorted()) {
            val number = next(1_000)
            drawn[drawAt] = number
            paid += ticketsByDraw[drawAt].orEmpty().count { it.number == number } * LotteryRules.PAYOUT
        }
        val latest = drawn.keys.maxOrNull()
        val logged = drawn.filterKeys { it in ticketsByDraw || it == latest }
        return LotteryAdvance(copy(sealedThrough = closed, results = logged), paid)
    }
}

internal data class LotteryAdvance(val ledger: LotteryLedger, val paid: Long)

internal enum class LotterySaleStatus { BOUGHT, CLOSED, PERIOD_CHANGED, INSUFFICIENT, TABLE_ACTIVE, RESTING, SAVE_FAILED }
internal data class LotterySale(val status: LotterySaleStatus, val ticket: LotteryTicket? = null)
internal data class LotterySnapshot(val account: ChipSnapshot, val saved: Boolean = true)

internal object LotteryRules {
    const val PRICE = 10 * CENTS_PER_CHIP
    const val PAYOUT = 9_000 * CENTS_PER_CHIP
    private const val CUTOFF_LEAD = 60_000L
    private val zone = TimeZone.getTimeZone("Asia/Shanghai")

    fun window(now: Long, cutoffWatermark: Long): LotteryWindow {
        val calendar = Calendar.getInstance(zone, Locale.ROOT).apply {
            timeInMillis = now
            set(Calendar.HOUR_OF_DAY, 20)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val today = calendar.timeInMillis
        val closed = if (now >= today - CUTOFF_LEAD) today else {
            (calendar.clone() as Calendar).apply { add(Calendar.DATE, -1) }.timeInMillis
        }
        if (now >= today) calendar.add(Calendar.DATE, 1)
        val next = calendar.timeInMillis
        val watermark = maxOf(cutoffWatermark, closed)
        val phase = when {
            now < next - CUTOFF_LEAD && next <= watermark -> LotteryPhase.CLOCK_CHANGED
            now < next - CUTOFF_LEAD -> LotteryPhase.SELLING
            else -> LotteryPhase.CLOSED
        }
        return LotteryWindow(LotteryPeriod(next, next - CUTOFF_LEAD), phase, watermark)
    }

    fun date(drawAt: Long): String = displayTime(drawAt, "yyyy-MM-dd")

    fun timestamp(time: Long): String = displayTime(time, "yyyy-MM-dd HH:mm")

    private fun displayTime(time: Long, pattern: String): String =
        SimpleDateFormat(pattern, Locale.ROOT).apply { timeZone = zone }.format(Date(time))

    fun format(number: Int): String = number.toString().padStart(3, '0')
}

internal fun DataInputStream.readLotteryLedger(): LotteryLedger {
    if (available() == 0) return LotteryLedger()
    if (readInt() != LOTTERY_VERSION) throw IOException("Unknown lottery data version")
    val closed = readLong()
    val count = readInt()
    if (count < 0) throw IOException("Invalid ticket count")
    val tickets = buildList {
        val ids = mutableSetOf<String>()
        repeat(count) {
            val id = readUTF()
            val number = readInt()
            val bought = readLong()
            val draw = readLong()
            if (id.isEmpty() || !ids.add(id) || number !in 0..999 || bought >= draw) throw IOException("Invalid ticket")
            add(LotteryTicket(id, number, bought, draw))
        }
    }
    val resultCount = readInt()
    if (resultCount !in 0..tickets.size + 1) throw IOException("Invalid draw count")
    val results = buildMap {
        repeat(resultCount) {
            val draw = readLong()
            val number = readInt()
            if (number !in 0..999 || put(draw, number) != null) throw IOException("Invalid draw result")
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
        writeInt(ticket.number)
        writeLong(ticket.purchasedAt)
        writeLong(ticket.drawAt)
    }
    writeInt(ledger.results.size)
    for ((time, number) in ledger.results) {
        writeLong(time)
        writeInt(number)
    }
}

private const val LOTTERY_VERSION = 1
