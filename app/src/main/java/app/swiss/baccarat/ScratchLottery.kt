package app.swiss.baccarat

import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException

internal enum class ScratchSymbol(val face: String, val title: String) {
    DIAMOND("◆", "钻石"), CROWN("♛", "皇冠"), STAR("★", "星星"), CLUB("♣", "梅花"), SUN("☀", "太阳"),
}

internal object ScratchRules {
    const val PRICE = 10 * CENTS_PER_CHIP
    const val CELLS = 9
    const val ALL = (1 shl CELLS) - 1
    val prizes = listOf(0, 0, 0, 12, 36, 150, 500, 2_000, 2_000, 2_000)

    fun newTicket(id: String, now: Long, next: (Int) -> Int = NumberDraw::nextInt): ScratchTicket {
        val symbols = ScratchSymbol.entries
        return ScratchTicket(id, now, symbols[next(symbols.size)], List(CELLS) { symbols[next(symbols.size)] })
    }
}

internal data class ScratchTicket(
    val id: String,
    val purchasedAt: Long,
    val target: ScratchSymbol,
    val faces: List<ScratchSymbol>,
    val revealed: Int = 0,
) {
    val complete get() = revealed == ScratchRules.ALL
    val revealedCount get() = Integer.bitCount(revealed)
    val matches get() = faces.indices.count { isRevealed(it) && faces[it] == target }
    val payout get() = if (complete) ScratchRules.prizes[matches] * CENTS_PER_CHIP else 0L
    fun isRevealed(cell: Int) = revealed and (1 shl cell) != 0
}

internal enum class ScratchStatus { OK, OPEN_TICKET, INSUFFICIENT, TABLE_ACTIVE, RESTING, SAVE_FAILED }

internal data class ScratchChange(val status: ScratchStatus, val ticket: ScratchTicket? = null)

internal fun DataInputStream.readScratchTickets(): List<ScratchTicket> {
    if (available() == 0) return emptyList()
    if (readInt() != SCRATCH_VERSION) throw IOException("Unknown scratch ticket version")
    val count = readInt()
    if (count < 0 || count > available() / 22) throw IOException("Invalid scratch ticket count")
    val ids = mutableSetOf<String>()
    var pending = false
    fun symbol() = ScratchSymbol.entries.getOrNull(readUnsignedByte()) ?: throw IOException("Invalid scratch symbol")
    return List(count) {
        val id = readUTF()
        val time = readLong()
        val target = symbol()
        val faces = List(ScratchRules.CELLS) { symbol() }
        val mask = readUnsignedShort()
        if (id.isEmpty() || !ids.add(id) || mask > ScratchRules.ALL) throw IOException("Invalid scratch ticket")
        if (mask != ScratchRules.ALL) {
            if (pending) throw IOException("Multiple open scratch tickets")
            pending = true
        }
        ScratchTicket(id, time, target, faces, mask)
    }
}

internal fun DataOutputStream.writeScratchTickets(tickets: List<ScratchTicket>) {
    writeInt(SCRATCH_VERSION)
    writeInt(tickets.size)
    for (ticket in tickets) {
        writeUTF(ticket.id)
        writeLong(ticket.purchasedAt)
        writeByte(ticket.target.ordinal)
        for (face in ticket.faces) writeByte(face.ordinal)
        writeShort(ticket.revealed)
    }
}

private const val SCRATCH_VERSION = 1
