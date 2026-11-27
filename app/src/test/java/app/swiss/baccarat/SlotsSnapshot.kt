package app.swiss.baccarat

import org.json.JSONArray
import org.json.JSONObject

internal object SlotsSnapshot {
    fun encode(state: SlotsState): String = JSONObject()
        .put("balance", state.balance)
        .put("stake", state.stake)
        .put("spins", state.spins)
        .put("wins", state.wins)
        .put("recent", JSONArray().apply {
            state.recent.forEach { spin ->
                put(JSONObject()
                    .put("number", spin.number)
                    .put("stake", spin.stake)
                    .put("symbols", JSONArray(spin.symbols.map { it.name }))
                    .put("multiplier", spin.multiplier))
            }
        })
        .toString()

    fun decode(snapshot: String): SlotsState {
        val data = JSONObject(snapshot)
        val history = data.getJSONArray("recent")
        val spins = data.getLong("spins")
        val wins = data.getLong("wins")
        val balance = data.getLong("balance")
        val stake = data.getInt("stake")
        require(balance >= 0 && (stake == 0 || stake in SlotsRules.stakes))
        require(wins in 0..spins && history.length().toLong() == minOf(spins, SlotsState.HISTORY_LIMIT.toLong()))
        return SlotsState(
            balance = balance,
            stake = stake,
            spins = spins,
            wins = wins,
            recent = List(history.length()) { index ->
                val item = history.getJSONObject(index)
                val symbols = item.getJSONArray("symbols")
                val wager = item.getInt("stake")
                val number = item.getLong("number")
                val multiplier = item.getInt("multiplier")
                require(symbols.length() == SlotsRules.REEL_COUNT)
                require(wager in SlotsRules.stakes && number == spins - index)
                require(multiplier in 0..SlotsRules.maxMultiplier)
                SlotsSpin(number, wager, List(symbols.length()) { SlotsSymbol.valueOf(symbols.getString(it)) }, multiplier)
            },
        )
    }
}
