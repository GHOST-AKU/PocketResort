package app.swiss.baccarat

import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import android.util.AtomicFile
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.security.SecureRandom
import java.util.Locale
import java.util.UUID

internal enum class DrinkSource(val title: String) {
    ORDER("酒单"), MIX("自助调酒"), GIFT("桌边赠饮"),
}

internal data class DrinkRecord(
    val id: String,
    val title: String,
    val recipe: DrinkRecipe,
    val source: DrinkSource,
    val createdAt: Long,
    val consumed: Boolean = false,
    val guest: GuestOrder? = null,
)

internal data class RestClock(val wall: Long, val elapsed: Long, val boot: Int?)
internal data class DrinkRest(val untilWall: Long, val untilElapsed: Long, val boot: Int?) {
    fun remaining(clock: RestClock): Long {
        val delta = if (boot != null && boot == clock.boot) untilElapsed - clock.elapsed else untilWall - clock.wall
        return delta.coerceIn(0L, DURATION)
    }

    companion object {
        const val DURATION = 8 * 60 * 60 * 1000L

        fun from(clock: RestClock) = DrinkRest(clock.wall + DURATION, clock.elapsed + DURATION, clock.boot)
    }
}

internal enum class DrinkRestResult { STARTED, NOT_AT_BREAK, ALREADY_RESTING, DRINK_USED, SAVE_FAILED }

internal object LoungeStore {
    private val random by lazy { SecureRandom() }
    private var restCache: Pair<File, DrinkRest?>? = null

    private data class Ledger(
        val records: List<DrinkRecord> = emptyList(),
        val lastOffer: String? = null,
        val lastGift: Long = -1,
        val rest: DrinkRest? = null,
    )

    @Synchronized
    fun records(context: Context): List<DrinkRecord> = readLedger(storage(context)).records

    @Synchronized
    fun order(context: Context, menu: LoungeMenu): DrinkRecord? =
        add(context, menu.title, menu.recipe, DrinkSource.ORDER)

    @Synchronized
    fun mix(context: Context, title: String, recipe: DrinkRecipe, guest: GuestOrder? = null): DrinkRecord? =
        add(context, title.trim().ifBlank { "自调饮品" }, recipe, DrinkSource.MIX, guest)

    private fun add(context: Context, title: String, recipe: DrinkRecipe, source: DrinkSource, guest: GuestOrder? = null): DrinkRecord? {
        val file = storage(context)
        val before = readLedger(file)
        val record = DrinkRecord(UUID.randomUUID().toString(), title, recipe, source, System.currentTimeMillis(), guest = guest)
        return record.takeIf { writeLedger(file, before.copy(records = listOf(record) + before.records)) }
    }

    @Synchronized
    fun maybeGift(
        context: Context,
        roundId: String,
        now: Long = System.currentTimeMillis(),
        next: (Int) -> Int = random::nextInt,
    ): DrinkRecord? {
        val file = storage(context)
        val before = readLedger(file)
        val id = "gift:$roundId"
        if (before.lastOffer == id || before.records.any { it.id == id }) return null
        if (before.lastGift >= 0 && now - before.lastGift < GIFT_INTERVAL) return null
        if (next(100) >= 10) {
            writeLedger(file, before.copy(lastOffer = id))
            return null
        }
        val menu = LoungeMenu.entries[next(LoungeMenu.entries.size)]
        val record = DrinkRecord(id, menu.title, menu.recipe, DrinkSource.GIFT, now)
        val after = before.copy(records = listOf(record) + before.records, lastOffer = id, lastGift = now)
        return record.takeIf { writeLedger(file, after) }
    }

    @Synchronized
    fun remainingMillis(context: Context): Long {
        val file = storage(context)
        val cached = restCache
        val rest = if (cached?.first == file.baseFile) cached.second
        else readLedger(file).rest.also { restCache = file.baseFile to it }
        return rest?.remaining(clock(context)) ?: 0L
    }

    @Synchronized
    fun startRest(
        context: Context,
        recordId: String,
        now: RestClock = clock(context),
    ): DrinkRestResult {
        val file = storage(context)
        val before = readLedger(file)
        if ((before.rest?.remaining(now) ?: 0L) > 0L) return DrinkRestResult.ALREADY_RESTING
        val drink = before.records.firstOrNull { it.id == recordId }
        if (drink == null || drink.consumed || drink.recipe.effect != DrinkEffect.DIGITALIS) return DrinkRestResult.DRINK_USED
        val after = before.copy(
            records = before.records.map { if (it.id == recordId) it.copy(consumed = true) else it },
            rest = DrinkRest.from(now),
        )
        return if (writeLedger(file, after)) DrinkRestResult.STARTED else DrinkRestResult.SAVE_FAILED
    }

    private fun storage(context: Context) = AtomicFile(File(context.filesDir, "resort_lounge_v1.json"))

    private fun clock(context: Context) = RestClock(
        System.currentTimeMillis(), SystemClock.elapsedRealtime(),
        if (Build.VERSION.SDK_INT >= 24) {
            runCatching { Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, -1) }
                .getOrDefault(-1).takeIf { it >= 0 }
        } else null,
    )

    private fun readLedger(file: AtomicFile): Ledger = runCatching {
        val root = file.openRead().bufferedReader().use { JSONObject(it.readText()) }
        val array = root.optJSONArray("records") ?: JSONArray()
        val records = buildList {
            for (index in 0 until array.length()) {
                val item = array.optJSONObject(index) ?: continue
                runCatching {
                    DrinkRecord(
                        item.getString("id"), item.getString("title"),
                        item.recipe(),
                        DrinkSource.valueOf(item.getString("source")), item.getLong("created"), item.optBoolean("consumed"),
                        GuestOrder.entries.firstOrNull { it.name == item.optString("guest") },
                    )
                }.getOrNull()?.let(::add)
            }
        }
        val rest = root.optJSONObject("rest")?.let {
            DrinkRest(it.getLong("wall"), it.getLong("elapsed"), it.optInt("boot", -1).takeIf { boot -> boot >= 0 })
        }
        Ledger(records, root.optString("offer").takeIf { it.isNotBlank() }, root.optLong("gift", -1), rest)
    }.getOrElse { Ledger() }

    private fun writeLedger(file: AtomicFile, ledger: Ledger): Boolean {
        val array = JSONArray()
        for (drink in ledger.records) {
            array.put(JSONObject()
                .put("id", drink.id).put("title", drink.title)
                .withRecipe(drink.recipe).put("guest", drink.guest?.name)
                .put("source", drink.source.name).put("created", drink.createdAt).put("consumed", drink.consumed))
        }
        val rest = ledger.rest?.let {
            JSONObject().put("wall", it.untilWall).put("elapsed", it.untilElapsed).put("boot", it.boot ?: -1)
        }
        val bytes = JSONObject().put("records", array).put("offer", ledger.lastOffer)
            .put("gift", ledger.lastGift).put("rest", rest).toString().toByteArray(Charsets.UTF_8)
        val stream = try {
            file.startWrite()
        } catch (_: IOException) {
            return false
        }
        return try {
            stream.write(bytes)
            file.finishWrite(stream)
            val saved = file.openRead().use { it.readBytes().contentEquals(bytes) }
            if (saved) restCache = file.baseFile to ledger.rest
            saved
        } catch (_: IOException) {
            file.failWrite(stream)
            false
        }
    }

    private const val GIFT_INTERVAL = 5 * 60 * 1000L
}

internal fun countdown(millis: Long): String {
    val seconds = (millis.coerceAtLeast(0L) + 999) / 1_000
    return String.format(Locale.ROOT, "%02d:%02d:%02d", seconds / 3_600, seconds / 60 % 60, seconds % 60)
}

internal fun JSONObject.withRecipe(r: DrinkRecipe): JSONObject =
    put("cup", r.cup.name).put("base", r.base.name).put("flavor", r.flavor.name)
        .put("effect", r.effect.name).put("ice", r.ice.name).put("garnish", r.garnish.name)
        .put("mixer", r.mixer.name).put("method", r.method.name)
        .put("baseMl", r.baseMl).put("flavorMl", r.flavorMl).put("mixerMl", r.mixerMl)

internal fun JSONObject.recipe(): DrinkRecipe {
    val initial = DrinkRecipe(
        DrinkCup.valueOf(getString("cup")), DrinkBase.valueOf(getString("base")),
        DrinkFlavor.valueOf(getString("flavor")), DrinkEffect.valueOf(getString("effect")),
        DrinkIce.valueOf(optString("ice", DrinkIce.CUBES.name)),
        DrinkGarnish.valueOf(optString("garnish", DrinkGarnish.NONE.name)),
        DrinkMixer.valueOf(optString("mixer", DrinkMixer.NONE.name)),
    )
    return initial.copy(
        method = initial.methods.firstOrNull { it.name == optString("method") } ?: initial.method,
        baseMl = optInt("baseMl", initial.baseMl).coerceIn(5, 120),
        flavorMl = optInt("flavorMl", initial.flavorMl).coerceIn(5, 40),
        mixerMl = optInt("mixerMl", initial.mixerMl).coerceIn(5, 120),
    )
}
