package app.swiss.baccarat

import android.app.Activity
import android.content.Context
import android.os.Bundle
import android.util.AtomicFile
import android.widget.Toast
import org.json.JSONObject
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.math.BigDecimal
import java.math.BigInteger
import java.text.NumberFormat
import java.util.Locale
import java.util.UUID

internal const val CENTS_PER_CHIP = 100L

// A round can multiply a wager before settlement. Leave headroom for intermediate payouts.
private const val MAX_BALANCE = Long.MAX_VALUE / 1024

internal data class ChipSnapshot(val balance: Long, val redeemed: Map<String, Long> = emptyMap()) {
    fun owned(reward: Reward): Long = redeemed[reward.id] ?: 0L
}

internal enum class RedemptionResult { SUCCESS, INSUFFICIENT, TABLE_ACTIVE, SAVE_FAILED }

internal object ChipAccount {
    private var active: TableSession<*>? = null

    @Synchronized
    fun balance(context: Context): Long = readAccount(context.applicationContext).balance

    @Synchronized
    fun rewards(context: Context): ChipSnapshot = readAccount(context.applicationContext)

    @Synchronized
    fun redeem(context: Context, reward: Reward): RedemptionResult {
        val app = context.applicationContext
        // A table uses a snapshot of the balance to validate bets. Leave it before spending from the lobby.
        if (active?.context === app) return RedemptionResult.TABLE_ACTIVE
        val before = readAccount(app)
        val quantity = before.owned(reward)
        if (before.balance < reward.costCents) return RedemptionResult.INSUFFICIENT
        if (quantity == Long.MAX_VALUE) return RedemptionResult.SAVE_FAILED
        val after = before.copy(
            balance = before.balance - reward.costCents,
            redeemed = before.redeemed + (reward.id to (quantity + 1)),
        )
        return if (writeAccount(app, after)) RedemptionResult.SUCCESS else RedemptionResult.SAVE_FAILED
    }

    @Synchronized
    fun <S : Any> enter(
        context: Context,
        room: String,
        resumeId: String?,
        create: (Long) -> S,
        settledBalance: (S) -> Long,
    ): TableSession<S> {
        val app = context.applicationContext
        val previous = active
        if (resumeId != null && previous?.id == resumeId && previous.room == room && previous.context === app) {
            // Only the activity that opened this room can request its saved session ID.
            @Suppress("UNCHECKED_CAST")
            return previous as TableSession<S>
        }
        val balance = readAccount(app).balance
        return TableSession(app, room, UUID.randomUUID().toString(), create(balance), balance, settledBalance)
            .also { active = it }
    }

    @Synchronized
    fun isCurrent(session: TableSession<*>) = active === session

    @Synchronized
    fun <S : Any> update(session: TableSession<S>, next: S): Boolean {
        if (active !== session) return false
        val previous = session.settledBalance(session.state)
        val settled = session.settledBalance(next)
        val balance = session.balance + (settled - previous)
        if (settled !in 0..MAX_BALANCE || balance !in 0..MAX_BALANCE) return false
        if (balance != session.balance) {
            val account = readAccount(session.context)
            if (account.balance != session.balance || !writeAccount(session.context, account.copy(balance = balance))) {
                return false
            }
        }
        session.balance = balance
        session.state = next
        return true
    }

    @Synchronized
    fun leave(session: TableSession<*>) {
        if (active === session) active = null
    }

    @Synchronized
    fun reset(context: Context): Boolean {
        val app = context.applicationContext
        val account = readAccount(app)
        if (!writeAccount(app, account.copy(balance = INITIAL_BALANCE))) return false
        active = null
        return true
    }

    private fun wallet(context: Context) = AtomicFile(File(context.filesDir, "chip_account_v1"))

    private fun readAccount(context: Context): ChipSnapshot {
        return try {
            readSnapshot(wallet(context))
        } catch (_: FileNotFoundException) {
            ChipSnapshot(LegacyChipBalances.merged(context)).also { writeAccount(context, it) }
        } catch (_: IOException) {
            ChipSnapshot(INITIAL_BALANCE)
        }
    }

    private fun readSnapshot(file: AtomicFile): ChipSnapshot = DataInputStream(file.openRead()).use { input ->
        val balance = input.readLong().coerceIn(0, MAX_BALANCE)
        // 4.5 wrote just a single Long. The optional tail records the local collection.
        val redeemed = if (input.available() == 0) emptyMap() else buildMap {
            val count = input.readInt()
            if (count !in 0..1024) throw IOException("Invalid rewards collection")
            repeat(count) {
                val id = input.readUTF()
                val quantity = input.readLong()
                if (quantity <= 0 || put(id, quantity) != null) throw IOException("Invalid reward quantity")
            }
        }
        ChipSnapshot(balance, redeemed)
    }

    private fun writeAccount(context: Context, account: ChipSnapshot): Boolean {
        val file = wallet(context)
        val stream = try {
            file.startWrite()
        } catch (_: IOException) {
            return false
        }
        return try {
            val output = DataOutputStream(stream)
            output.writeLong(account.balance)
            output.writeInt(account.redeemed.size)
            for ((id, quantity) in account.redeemed) {
                output.writeUTF(id)
                output.writeLong(quantity)
            }
            file.finishWrite(stream)
            readSnapshot(file) == account
        } catch (_: IOException) {
            file.failWrite(stream)
            false
        }
    }

}

internal class TableSession<S : Any>(
    val context: Context,
    val room: String,
    val id: String,
    initial: S,
    startingBalance: Long,
    val settledBalance: (S) -> Long,
) {
    var state = initial
        internal set
    var balance = startingBalance
        internal set

    fun save(next: S): Boolean = ChipAccount.update(this, next)

    fun formatWholeBalance(chips: Long): String =
        chipAmount(chips * CENTS_PER_CHIP + balance % CENTS_PER_CHIP)
}

internal fun chipAmount(cents: Long): String = NumberFormat.getNumberInstance(Locale.US).apply {
    maximumFractionDigits = 2
}.format(BigDecimal.valueOf(cents, 2))

internal abstract class ChipSessionActivity : Activity() {
    private var chipSession: TableSession<*>? = null

    protected fun <S : Any> openChipSession(
        savedInstanceState: Bundle?,
        create: (Long) -> S,
        settledBalance: (S) -> Long,
    ): TableSession<S> =
        ChipAccount.enter(this, javaClass.name, savedInstanceState?.getString(SESSION_ID), create, settledBalance)
            .also { chipSession = it }

    internal fun currentChipSession(): TableSession<*>? = chipSession

    protected fun <S : Any> commitTable(session: TableSession<S>, next: S): Boolean {
        if (session.save(next)) return true
        Toast.makeText(this, "无法更新统一筹码账户，请重试。", Toast.LENGTH_SHORT).show()
        return false
    }

    override fun onResume() {
        super.onResume()
        chipSession?.let { if (!ChipAccount.isCurrent(it)) finish() }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        chipSession?.let { outState.putString(SESSION_ID, it.id) }
        super.onSaveInstanceState(outState)
    }

    override fun finish() {
        chipSession?.let(ChipAccount::leave)
        super.finish()
    }

    override fun onDestroy() {
        if (isFinishing) chipSession?.let(ChipAccount::leave)
        super.onDestroy()
    }

    private companion object {
        const val SESSION_ID = "chip_table_session"
    }
}

private object LegacyChipBalances {
    private val starting = BigInteger.valueOf(INITIAL_BALANCE)
    private val wholeChip = BigInteger.valueOf(CENTS_PER_CHIP)

    fun merged(context: Context): Long {
        val baccarat = snapshot(context, "baccarat", "table_v1")
        val blackjack = snapshot(context, "blackjack", "table_v1")
        val roulette = snapshot(context, "roulette_v1", "table")
        val slots = snapshot(context, "resort_slots", "table_v1")
        val dice = snapshot(context, "sic_bo", "table_v1")
        val poker = runCatching {
            AtomicFile(File(context.filesDir, "video_poker_v1.json")).openRead().bufferedReader().use {
                JSONObject(it.readText())
            }
        }.getOrNull()
        val activeHand = poker?.optJSONObject("round")?.takeIf { (it.optJSONArray("draw")?.length() ?: 0) > 0 }
        val blackjackField = when (blackjack?.optString("phase")) {
            "INSURANCE", "PLAY" -> "round_start_balance"
            else -> "balance"
        }
        val pokerBalance = whole(poker) + BigInteger.valueOf(activeHand?.optLong("wager") ?: 0) * wholeChip
        val combined = cents(baccarat) + cents(blackjack, blackjackField) +
            whole(roulette) + whole(slots) + whole(dice) + pokerBalance
        return (combined - starting * BigInteger.valueOf(5)).coerceIn(
            BigInteger.ZERO, BigInteger.valueOf(MAX_BALANCE),
        ).toLong()
    }

    private fun cents(data: JSONObject?, key: String = "balance") =
        BigInteger.valueOf(data?.optLong(key, INITIAL_BALANCE)?.coerceAtLeast(0) ?: INITIAL_BALANCE)

    private fun whole(data: JSONObject?) = BigInteger.valueOf(
        data?.optLong("balance", INITIAL_BALANCE / CENTS_PER_CHIP)?.coerceAtLeast(0)
            ?: INITIAL_BALANCE / CENTS_PER_CHIP,
    ) * wholeChip

    private fun snapshot(context: Context, namespace: String, key: String): JSONObject? = runCatching {
        context.getSharedPreferences(namespace, Context.MODE_PRIVATE).getString(key, null)?.let(::JSONObject)
    }.getOrNull()
}

internal fun BlackjackState.settledChips(): Long = when (phase) {
    BlackjackPhase.INSURANCE, BlackjackPhase.PLAY -> roundStartBalance
    BlackjackPhase.BET, BlackjackPhase.RESULT -> balance
}

internal fun VideoPokerState.settledChips(): Long {
    val reserved = round?.takeIf { it.inPlay }?.wager ?: 0
    return (balance + reserved) * CENTS_PER_CHIP
}
