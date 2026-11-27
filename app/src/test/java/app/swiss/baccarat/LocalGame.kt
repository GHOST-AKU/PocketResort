package app.swiss.baccarat

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

internal class LocalGame(context: Context) {
    private val preferences = context.getSharedPreferences("baccarat", Context.MODE_PRIVATE)

    var selectedChip: Int
        get() = preferences.getInt("chip", 100).takeIf { it in CHIP_VALUES } ?: 100
        set(value) { preferences.edit().putInt("chip", value).apply() }

    fun load(): GameState {
        val saved = preferences.getString("table_v1", null) ?: return GameState()
        return runCatching { BaccaratSnapshot.decode(saved) }.getOrElse { GameState() }
    }

    fun save(state: GameState) {
        preferences.edit().putString("table_v1", BaccaratSnapshot.encode(state)).apply()
    }
}

internal object BaccaratSnapshot {
    fun decode(saved: String): GameState {
        val data = JSONObject(saved)
        val records = data.getJSONArray("history")
        return GameState(
            availableBank = data.getLong("balance"),
            shoe = decodeCards(data.getJSONArray("deck")),
            history = List(records.length()) { index ->
                val item = records.getJSONObject(index)
                Round(
                    shoe = item.getInt("shoe"),
                    number = item.getInt("number"),
                    hand = Hand(decodeCards(item.getJSONArray("player")), decodeCards(item.getJSONArray("banker"))),
                    bets = decodeBets(item.getJSONArray("bets")),
                    net = item.getLong("net"),
                    rankPairs = decodeRankPairs(item.optJSONArray("rank_pairs")),
                )
            },
            pending = decodeBets(data.getJSONArray("pending")),
            shoeNumber = data.getInt("shoe"),
            showingResult = data.getBoolean("showing"),
            pendingRankPairs = decodeRankPairs(data.optJSONArray("pending_rank_pairs")),
        )
    }

    fun encode(state: GameState) = JSONObject()
            .put("balance", state.availableBank)
            .put("deck", encodeCards(state.shoe))
            .put("pending", encodeBets(state.pending))
            .put("pending_rank_pairs", encodeRankPairs(state.pendingRankPairs))
            .put("shoe", state.shoeNumber)
            .put("showing", state.showingResult)
            .put("history", JSONArray().apply {
                state.history.forEach { round ->
                    put(JSONObject()
                        .put("shoe", round.shoe)
                        .put("number", round.number)
                        .put("player", encodeCards(round.hand.player))
                        .put("banker", encodeCards(round.hand.banker))
                        .put("bets", encodeBets(round.bets))
                        .put("rank_pairs", encodeRankPairs(round.rankPairs))
                        .put("net", round.net))
                }
            })
            .toString()

    private fun encodeCards(cards: List<Card>) = JSONArray().apply {
        cards.forEach { card -> put(card.suit * 13 + card.rank - 1) }
    }

    private fun decodeCards(data: JSONArray) = List(data.length()) {
        val card = data.getInt(it)
        Card(card % 13 + 1, card / 13)
    }

    private fun encodeBets(bets: Map<Bet, Int>) = JSONArray().apply {
        Bet.entries.forEach { put(bets[it] ?: 0) }
    }

    private fun decodeBets(data: JSONArray) = buildMap {
        Bet.entries.forEachIndexed { index, bet ->
            val amount = data.optInt(index)
            if (amount > 0) put(bet, amount)
        }
    }

    private fun encodeRankPairs(pairs: Map<RankPair, Int>) = JSONArray().apply {
        for ((pair, stake) in pairs) put(JSONArray().put(pair.side.name).put(pair.rank).put(stake))
    }

    private fun decodeRankPairs(data: JSONArray?): Map<RankPair, Int> = buildMap {
        if (data == null) return@buildMap
        for (index in 0 until data.length()) {
            val entry = data.optJSONArray(index) ?: continue
            val side = PairSide.entries.firstOrNull { it.name == entry.optString(0) } ?: continue
            val rank = entry.optInt(1)
            val stake = entry.optInt(2)
            if (rank in 1..13 && stake > 0) put(RankPair(side, rank), stake)
        }
    }
}
