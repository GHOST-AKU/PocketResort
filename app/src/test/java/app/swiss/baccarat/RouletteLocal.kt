package app.swiss.baccarat

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

internal class RouletteLocal(context: Context) {
    private val preferences = context.getSharedPreferences("roulette_v1", Context.MODE_PRIVATE)

    var chip: Long
        get() = preferences.getLong("chip", 100L)
        set(value) {
            preferences.edit().putLong("chip", value).apply()
        }

    fun load(): RouletteState {
        val snapshot = preferences.getString("table", null) ?: return RouletteState()
        val data = runCatching { JSONObject(snapshot) }.getOrElse { return RouletteState() }
        val balance = data.optLong("balance", ROULETTE_STARTING_CHIPS).coerceAtLeast(0)
        val pending = decodeBets(data.optJSONObject("pending"), rouletteStakeLimit(balance))
        val savedHistory = data.optJSONArray("rounds")
        val history = buildList {
            for (index in 0 until minOf(savedHistory?.length() ?: 0, ROULETTE_HISTORY_LIMIT)) {
                val row = savedHistory?.optJSONObject(index) ?: continue
                val id = row.optLong("id")
                val pocket = row.optInt("pocket", -1)
                val roundBalance = row.optLong("balance", -1)
                if (id <= 0 || pocket !in 0..36 || roundBalance < 0) continue
                val bets = decodeBets(row.optJSONObject("bets"), Long.MAX_VALUE / 36)
                if (bets.isNotEmpty()) add(RouletteRound(id, pocket, bets, row.optLong("net"), roundBalance))
            }
        }
        return RouletteState(balance, pending, history)
    }

    fun save(state: RouletteState) {
        val history = JSONArray()
        for (round in state.history) {
            history.put(JSONObject().apply {
                put("id", round.id)
                put("pocket", round.pocket)
                put("bets", encodeBets(round.bets))
                put("net", round.net)
                put("balance", round.balance)
            })
        }
        val data = JSONObject().apply {
            put("balance", state.balance)
            put("pending", encodeBets(state.pending))
            put("rounds", history)
        }
        preferences.edit().putString("table", data.toString()).apply()
    }

    private fun encodeBets(bets: Map<RouletteBet, Long>) = JSONObject().apply {
        for ((bet, stake) in bets) put(bet.id, stake)
    }

    private fun decodeBets(data: JSONObject?, limit: Long): Map<RouletteBet, Long> = buildMap {
        if (data == null) return@buildMap
        var remaining = limit
        val keys = data.keys()
        while (keys.hasNext()) {
            val id = keys.next()
            val bet = RouletteRules.find(id) ?: continue
            val stake = data.optLong(id)
            if (stake in 1..remaining) {
                put(bet, stake)
                remaining -= stake
            }
        }
    }
}
