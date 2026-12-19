package app.swiss.baccarat

import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException
import kotlin.random.Random

internal enum class Corner(val label: String, val story: String) {
    SOFA("沙发底下", "沙发吃掉过一只袜子。今天总算吐出点东西。"),
    CURTAIN("窗帘后", "有一小片阳光，躲在窗帘后面不肯走。"),
    CARPET("地毯缝里", "沿着地毯上的金线，一直走到花纹尽头。"),
    WINDOW("窗台上", "海鸥飞过时，玻璃里的另一只猫也抬起了头。"),
    PIANO("钢琴脚边", "琴声停了，还有一声很轻的叮。"),
}

internal data class CatFind(val id: Long, val at: Long, val chips: Int, val corner: Corner) {
    fun note(name: String) = "${name}从${corner.label}捡到 $chips 筹码 · 回大厅入账"
}

// IDs are consecutive within this wallet. The high-water mark survives settlement,
// so even a replay after a crash or after the last receipt changes is harmless.
internal data class CatLedger(val last: CatFind? = null, val pending: Long = 0L) {
    val nextId get() = (last?.id ?: 0L) + 1
    fun accepts(at: Long) = at > 0 && (last == null || at - last.at >= 300_000L)
    fun withFind(find: CatFind): CatLedger? {
        if (find.id != nextId || find.id <= 0 || !accepts(find.at) || find.chips !in 1..5) return null
        val total = pending + find.chips * CENTS_PER_CHIP
        return if (total > pending) CatLedger(find, total) else null
    }
}

// Append only when a receipt exists. Unchanged wallets remain byte-compatible.
private const val CAT_V1 = 0x43415401

internal fun DataOutputStream.writeCatLedger(ledger: CatLedger) {
    val last = ledger.last ?: return
    writeInt(CAT_V1)
    writeLong(last.id)
    writeLong(last.at)
    writeInt(last.chips)
    writeUTF(last.corner.name)
    writeLong(ledger.pending)
}

internal fun DataInputStream.readCatLedger(): CatLedger {
    if (available() == 0) return CatLedger()
    if (readInt() != CAT_V1) throw IOException("Unknown cat receipt")
    val id = readLong()
    val at = readLong()
    val chips = readInt()
    val name = readUTF()
    val place = Corner.entries.firstOrNull { it.name == name } ?: throw IOException("Unknown corner")
    val pending = readLong()
    if (id <= 0 || at <= 0 || chips !in 1..5 || pending < 0 || pending % CENTS_PER_CHIP != 0L) {
        throw IOException("Invalid cat receipt")
    }
    return CatLedger(CatFind(id, at, chips, place), pending)
}

// Session owned. Only foreground uptime goes into the timer. The five-minute
// exclusion uses persisted wall time, including time spent outside the app.
internal class CatVisits(private val random: Random = Random(java.util.Random().nextLong())) {
    private fun interval() = random.nextInt(60, 121) * 1000L
    var remaining = interval()
        private set
    private var since: Long? = null
    private var deferred = false

    fun resume(now: Long) { if (since == null) since = now }
    fun pause(now: Long) {
        since?.let { remaining = (remaining - (now - it).coerceAtLeast(0)).coerceAtLeast(0) }
        since = null
    }

    fun delay(now: Long) = since?.let { if (deferred) 250L else (remaining - (now - it)).coerceAtLeast(0L) } ?: Long.MAX_VALUE

    fun due(now: Long, busy: Boolean = false): Boolean {
        val start = since ?: return false
        if (deferred) {
            if (busy) return false
            deferred = false
            since = now
            return true
        }
        if (now - start < remaining) return false
        remaining = interval()
        since = now
        if (busy) {
            deferred = true
            return false
        }
        return true
    }

    fun draw(ledger: CatLedger, epoch: Long): CatFind? {
        if (!ledger.accepts(epoch) || random.nextInt(4) != 0) return null
        return CatFind(ledger.nextId, epoch, random.nextInt(1, 6), Corner.entries.random(random))
    }
}
