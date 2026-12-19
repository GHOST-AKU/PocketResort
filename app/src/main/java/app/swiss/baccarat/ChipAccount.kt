package app.swiss.baccarat

import android.app.Activity
import android.content.Context
import android.content.Intent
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

internal data class ChipSnapshot(
    val balance: Long,
    val redeemed: Map<String, Long> = emptyMap(),
    val lottery: LotteryLedger = LotteryLedger(),
    val scratch: List<ScratchTicket> = emptyList(),
    val cat: CatLedger = CatLedger(),
) {
    val hasCat get() = owned(Reward.CAT) > 0
    fun owned(reward: Reward): Long = redeemed[reward.id] ?: 0L
}

internal enum class RedemptionResult { SUCCESS, ALREADY_OWNED, INSUFFICIENT, TABLE_ACTIVE, SAVE_FAILED }

internal object ChipAccount {
    private var active: TableSession<*>? = null

    @Synchronized
    fun balance(context: Context): Long = readAccount(context.applicationContext).balance

    @Synchronized
    fun rewards(context: Context): ChipSnapshot = readAccount(context.applicationContext)

    @Synchronized
    fun recordFind(session: TableSession<*>, find: CatFind): Boolean {
        if (active !== session) return false
        val account = readVerifiedAccount(session.context) ?: return false
        if (!account.hasCat || account.balance != session.balance) return false
        val next = account.cat.withFind(find) ?: return false
        if (next.pending > MAX_BALANCE - account.balance) return false
        return writeAccount(session.context, account.copy(cat = next))
    }

    @Synchronized
    fun collectFinds(context: Context): Long {
        val app = context.applicationContext
        if (active?.context === app) return 0L
        val before = readVerifiedAccount(app) ?: return 0L
        val pending = before.cat.pending
        if (pending <= 0 || pending > MAX_BALANCE - before.balance) return 0L
        val after = before.copy(balance = before.balance + pending, cat = before.cat.copy(pending = 0))
        return if (writeAccount(app, after)) pending else 0L
    }

    @Synchronized
    fun redeem(context: Context, reward: Reward): RedemptionResult {
        val app = context.applicationContext
        // A table uses a snapshot of the balance to validate bets. Leave it before spending from the lobby.
        if (active?.context === app) return RedemptionResult.TABLE_ACTIVE
        val before = readAccount(app)
        val quantity = before.owned(reward)
        if (reward == Reward.CAT && before.hasCat) return RedemptionResult.ALREADY_OWNED
        if (before.balance < reward.costCents) return RedemptionResult.INSUFFICIENT
        if (quantity == Long.MAX_VALUE) return RedemptionResult.SAVE_FAILED
        val after = before.copy(
            balance = before.balance - reward.costCents,
            redeemed = before.redeemed + (reward.id to (quantity + 1)),
        )
        return if (writeAccount(app, after)) RedemptionResult.SUCCESS else RedemptionResult.SAVE_FAILED
    }

    @Synchronized
    fun syncLottery(
        context: Context,
        now: Long = System.currentTimeMillis(),
        watchedDraw: DrawSlot? = null,
        draw: (Int) -> Int = NumberDraw::nextInt,
    ): LotterySnapshot {
        val app = context.applicationContext
        val before = readVerifiedAccount(app) ?: return LotterySnapshot(ChipSnapshot(0), saved = false)
        if (active?.context === app) return LotterySnapshot(before)
        return settleLottery(app, before, now, watchedDraw, draw)
    }

    @Synchronized
    fun buyLottery(
        context: Context,
        id: String,
        pick: DrawPick,
        drawAt: Long,
        clock: () -> Long = System::currentTimeMillis,
    ): LotterySale {
        require(id.isNotEmpty() && id.length <= 64 && pick.valid(result = false))
        val app = context.applicationContext
        val before = readVerifiedAccount(app) ?: return LotterySale(LotterySaleStatus.SAVE_FAILED)
        before.lottery.tickets.firstOrNull { it.id == id }?.let { return LotterySale(LotterySaleStatus.BOUGHT, it) }
        if (active?.context === app) return LotterySale(LotterySaleStatus.TABLE_ACTIVE)
        if (LoungeStore.remainingMillis(app) > 0) return LotterySale(LotterySaleStatus.RESTING)

        val now = clock()
        val settled = settleLottery(app, before, now, null, NumberDraw::nextInt)
        if (!settled.saved) return LotterySale(LotterySaleStatus.SAVE_FAILED)
        val account = settled.account
        val window = LotteryRules.window(now, account.lottery.sealedThrough, pick.game)
        if (window.phase != LotteryPhase.SELLING) return LotterySale(LotterySaleStatus.CLOSED)
        if (window.period.drawAt != drawAt) return LotterySale(LotterySaleStatus.PERIOD_CHANGED)
        if (account.balance < LotteryRules.PRICE) return LotterySale(LotterySaleStatus.INSUFFICIENT)

        val ticket = LotteryTicket(id, pick, now, drawAt)
        val after = account.copy(
            balance = account.balance - LotteryRules.PRICE,
            lottery = account.lottery.copy(tickets = listOf(ticket) + account.lottery.tickets),
        )
        return if (writeAccount(app, after)) LotterySale(LotterySaleStatus.BOUGHT, ticket)
        else LotterySale(LotterySaleStatus.SAVE_FAILED)
    }

    private fun settleLottery(
        app: Context, before: ChipSnapshot, now: Long, watchedDraw: DrawSlot?, draw: (Int) -> Int,
    ): LotterySnapshot {
        val change = before.lottery.advance(now, watchedDraw, draw)
        val ready = before.scratch.filter { it.complete && !it.settled }
        if (change.ledger == before.lottery && ready.isEmpty()) return LotterySnapshot(before)
        val balance = before.balance + change.paid + ready.sumOf { it.award }
        if (balance > MAX_BALANCE) return LotterySnapshot(before, saved = false)
        val scratch = if (ready.isEmpty()) before.scratch else before.scratch.map {
            if (it.complete && !it.settled) it.copy(settled = true) else it
        }
        val after = before.copy(balance = balance, lottery = change.ledger, scratch = scratch)
        return if (writeAccount(app, after)) LotterySnapshot(after) else LotterySnapshot(before, saved = false)
    }

    @Synchronized
    fun buyScratch(context: Context, id: String, kind: ScratchKind, route: ScratchRoute? = null): ScratchChange {
        require(id.isNotEmpty() && id.length <= 64 && kind != ScratchKind.LEGACY)
        val app = context.applicationContext
        val before = readVerifiedAccount(app) ?: return ScratchChange(ScratchStatus.SAVE_FAILED)
        before.scratch.firstOrNull { it.id == id }?.let { return ScratchChange(ScratchStatus.OK, it) }
        if (active?.context === app) return ScratchChange(ScratchStatus.TABLE_ACTIVE)
        if (LoungeStore.remainingMillis(app) > 0) return ScratchChange(ScratchStatus.RESTING)
        before.scratch.firstOrNull { !it.complete }?.let { return ScratchChange(ScratchStatus.OPEN_TICKET, it) }
        if (before.balance < kind.price) return ScratchChange(ScratchStatus.INSUFFICIENT)
        val ticket = ScratchRules.newTicket(id, System.currentTimeMillis(), kind, route)
        val after = before.copy(balance = before.balance - ticket.price, scratch = listOf(ticket) + before.scratch)
        return if (writeAccount(app, after)) ScratchChange(ScratchStatus.OK, ticket) else ScratchChange(ScratchStatus.SAVE_FAILED)
    }

    @Synchronized
    fun revealScratch(context: Context, id: String, stroke: List<Long>): ScratchChange {
        val app = context.applicationContext
        val before = readVerifiedAccount(app) ?: return ScratchChange(ScratchStatus.SAVE_FAILED)
        val ticket = before.scratch.firstOrNull { it.id == id } ?: return ScratchChange(ScratchStatus.SAVE_FAILED)
        val scratched = ticket.withStroke(stroke)
        val credit = scratched.complete && !scratched.settled &&
            active?.context !== app && before.balance + scratched.award <= MAX_BALANCE
        val next = if (credit) scratched.copy(settled = true) else scratched
        if (next == ticket) return ScratchChange(ScratchStatus.OK, ticket)
        val balance = before.balance + if (credit) next.award else 0L
        val after = before.copy(balance = balance, scratch = before.scratch.map { if (it.id == id) next else it })
        return if (writeAccount(app, after)) ScratchChange(ScratchStatus.OK, next) else ScratchChange(ScratchStatus.SAVE_FAILED)
    }

    @Synchronized
    fun mayDrinkAtBreak(context: Context, sessionId: String?): Boolean {
        val table = active?.takeIf { it.context === context.applicationContext }
        return if (table == null) sessionId == null else table.id == sessionId && table.mayDrink()
    }

    @Synchronized
    fun startDrinkRest(context: Context, sessionId: String?, drinkId: String): DrinkRestResult {
        if (!mayDrinkAtBreak(context, sessionId)) return DrinkRestResult.NOT_AT_BREAK
        return LoungeStore.startRest(context, drinkId)
    }

    @Synchronized
    fun <S : Any> enter(
        context: Context,
        room: String,
        resumeId: String?,
        create: (Long) -> S,
        settledBalance: (S) -> Long,
        atDrinkBreak: (S) -> Boolean = { false },
    ): TableSession<S> {
        val app = context.applicationContext
        val previous = active
        if (resumeId != null && previous?.id == resumeId && previous.room == room && previous.context === app) {
            // Only the activity that opened this room can request its saved session ID.
            @Suppress("UNCHECKED_CAST")
            return previous as TableSession<S>
        }
        // A different table supersedes the old snapshot. Resuming above never collects.
        active = null
        collectFinds(app)
        val balance = syncLottery(app).account.balance
        return TableSession(app, room, UUID.randomUUID().toString(), create(balance), balance, settledBalance, atDrinkBreak)
            .also { active = it }
    }

    @Synchronized
    fun isCurrent(session: TableSession<*>) = active === session

    @Synchronized
    fun <S : Any> update(session: TableSession<S>, next: S): Boolean {
        if (active !== session || LoungeStore.remainingMillis(session.context) > 0) return false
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
        val restored = readAccount(app).copy(balance = INITIAL_BALANCE)
        if (!writeAccount(app, restored)) {
            return false
        }
        active = null
        return true
    }

    private fun wallet(context: Context) = AtomicFile(File(context.filesDir, "chip_account_v1"))

    // A failed read must never turn a receipt into a fresh starting balance.
    // In particular, a transient I/O error must not make a gift overwrite a wallet.
    private fun readVerifiedAccount(context: Context): ChipSnapshot? = try {
        readSnapshot(wallet(context))
    } catch (_: FileNotFoundException) {
        val initial = ChipSnapshot(LegacyChipBalances.merged(context))
        initial.takeIf { writeAccount(context, it) }
    } catch (_: IOException) {
        null
    }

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
        ChipSnapshot(balance, redeemed, input.readLotteryLedger(), input.readScratchTickets(), input.readCatLedger())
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
            output.writeLotteryLedger(account.lottery)
            output.writeScratchTickets(account.scratch)
            output.writeCatLedger(account.cat)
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
    private val atDrinkBreak: (S) -> Boolean,
) {
    val catVisits by lazy { CatVisits() }
    private var completedRounds = 0L

    fun nextRoundSequence() = ++completedRounds
    fun mayDrink() = atDrinkBreak(state)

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
        atDrinkBreak: (S) -> Boolean = { false },
    ): TableSession<S> =
        ChipAccount.enter(this, javaClass.name, savedInstanceState?.getString(SESSION_ID), create, settledBalance, atDrinkBreak)
            .also { chipSession = it }

    internal fun currentChipSession(): TableSession<*>? = chipSession

    protected fun <S : Any> commitTable(session: TableSession<S>, next: S, roundFinished: Boolean = false): Boolean {
        if (LoungeStore.remainingMillis(this) > 0) {
            finish()
            return false
        }
        if (!session.save(next)) {
            Toast.makeText(this, "无法更新统一筹码账户，请重试。", Toast.LENGTH_SHORT).show()
            return false
        }
        if (roundFinished && ResortPreferences(this).tableDrinks) {
            val round = session.nextRoundSequence()
            LoungeStore.maybeGift(this, "${session.id}:$round")?.let { drink ->
                findViewById<android.view.ViewGroup>(android.R.id.content)?.let { content ->
                    content.post {
                        if (!isDestroyed && !isFinishing) {
                            val host = content.getChildAt(0) as? android.widget.FrameLayout
                            if (host != null) showDrinkNotice(host, drink.title)
                        }
                    }
                }
            }
        }
        return true
    }

    protected fun openTableLounge() {
        val current = chipSession ?: return
        startActivity(Intent(this, LoungeActivity::class.java).putExtra(LoungeActivity.TABLE_SESSION, current.id))
    }

    internal open val catBusy get() = false
    internal var catLayer: CatLayer? = null
        private set

    protected fun refreshCat() {
        catLayer?.uninstall()
        catLayer = null
        welcomeCat()
    }

    protected fun welcomeCat() {
        if (catLayer != null || isFinishing || this is SettingsActivity || !ChipAccount.rewards(this).hasCat) return
        val content = findViewById<android.view.ViewGroup>(android.R.id.content) ?: return
        catLayer = CatLayer(this, content).also { it.install() }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        catLayer?.focus(hasFocus)
    }

    override fun dispatchTouchEvent(event: android.view.MotionEvent): Boolean {
        catLayer?.watch(event)
        return super.dispatchTouchEvent(event)
    }

    override fun dispatchGenericMotionEvent(event: android.view.MotionEvent): Boolean {
        catLayer?.watch(event)
        return super.dispatchGenericMotionEvent(event)
    }

    override fun onPause() {
        catLayer?.uninstall()
        catLayer = null
        super.onPause()
    }

    override fun onResume() {
        super.onResume()
        chipSession?.let { if (!ChipAccount.isCurrent(it) || LoungeStore.remainingMillis(this) > 0) finish() }
        welcomeCat()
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
