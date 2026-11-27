package app.swiss.baccarat

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

internal class SicBoStore(context: Context) {
    private val preferences = context.getSharedPreferences("sic_bo", Context.MODE_PRIVATE)

    var chip: Long
        get() = preferences.getLong("chip", 100L)
        set(value) { preferences.edit().putLong("chip", value).apply() }

    fun load(): SicBoState {
        val snapshot = preferences.getString("table_v1", null) ?: return SicBoState()
        val data = runCatching { JSONObject(snapshot) }.getOrElse { return SicBoState() }
        val balance = data.optLong("balance", SIC_BO_STARTING_CHIPS).coerceAtLeast(0L)
        val pending = decodeBets(data.optJSONObject("pending"), sicBoStakeLimit(balance))
        val savedRounds = data.optJSONArray("rounds")
        val rounds = buildList {
            for (index in 0 until minOf(savedRounds?.length() ?: 0, SIC_BO_ROUND_LIMIT)) {
                val row = savedRounds?.optJSONObject(index) ?: continue
                val number = row.optLong("number")
                val faces = row.optJSONArray("dice") ?: continue
                val first = faces.optInt(0)
                val second = faces.optInt(1)
                val third = faces.optInt(2)
                if (number <= 0 || first !in 1..6 || second !in 1..6 || third !in 1..6) continue
                val bets = decodeBets(row.optJSONObject("bets"), SIC_BO_HISTORY_STAKE_LIMIT)
                if (bets.isNotEmpty()) add(SicBoRound(number, SicBoDice(first, second, third), bets))
            }
        }
        return SicBoState(balance, pending, rounds)
    }

    fun save(state: SicBoState): Boolean {
        val rounds = JSONArray()
        for (round in state.rounds) {
            rounds.put(JSONObject()
                .put("number", round.number)
                .put("dice", JSONArray(round.dice.faces))
                .put("bets", encodeBets(round.bets)))
        }
        val data = JSONObject()
            .put("balance", state.balance)
            .put("pending", encodeBets(state.pending))
            .put("rounds", rounds)
        return preferences.edit().putString("table_v1", data.toString()).commit()
    }

    fun reset(): Boolean = preferences.edit().clear().commit()

    private fun encodeBets(bets: Map<SicBoBet, Long>) = JSONObject().apply {
        for ((bet, stake) in bets) put(bet.id, stake)
    }

    private fun decodeBets(data: JSONObject?, limit: Long): Map<SicBoBet, Long> = buildMap {
        if (data == null) return@buildMap
        var remaining = limit
        val keys = data.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            val bet = SicBoRules.find(key) ?: continue
            val stake = data.optLong(key)
            if (stake in 1..remaining) {
                put(bet, stake)
                remaining -= stake
            }
        }
    }
}
