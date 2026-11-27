package app.swiss.baccarat

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

internal class BlackjackStore(context: Context) {
    private val preferences = context.getSharedPreferences("blackjack", Context.MODE_PRIVATE)
    private var savedHistory: List<BlackjackRoundRecord>? = null

    fun load(): BlackjackState {
        val snapshot = preferences.getString("table_v1", null) ?: return BlackjackState()
        return runCatching {
            val data = JSONObject(snapshot)
            val hands = data.getJSONArray("hands")
            savedHistory = readHistory()
            BlackjackState(
                shoe = decodeCards(data.getJSONArray("shoe")),
                balance = data.getLong("balance"),
                pending = data.getLong("pending"),
                lastBet = data.getLong("last_bet"),
                shoeNumber = data.getInt("shoe_number"),
                roundNumber = data.getInt("round_number"),
                phase = BlackjackPhase.valueOf(data.getString("phase")),
                dealer = decodeCards(data.getJSONArray("dealer")),
                hands = List(hands.length()) { index ->
                    val hand = hands.getJSONObject(index)
                    BlackjackHand(
                        cards = decodeCards(hand.getJSONArray("cards")),
                        wager = hand.getLong("wager"),
                        fromSplit = hand.getBoolean("split"),
                        status = BlackjackStatus.valueOf(hand.getString("status")),
                    )
                },
                activeHand = data.getInt("active_hand"),
                insuranceBet = data.getLong("insurance_bet"),
                insuranceReturn = data.getLong("insurance_return"),
                roundStartBalance = data.getLong("round_start_balance"),
                history = savedHistory.orEmpty(),
            ).recordSettlement()
        }.getOrElse { BlackjackState() }
    }

    fun save(state: BlackjackState) {
        val data = JSONObject()
            .put("shoe", encodeCards(state.shoe))
            .put("balance", state.balance)
            .put("pending", state.pending)
            .put("last_bet", state.lastBet)
            .put("shoe_number", state.shoeNumber)
            .put("round_number", state.roundNumber)
            .put("phase", state.phase.name)
            .put("dealer", encodeCards(state.dealer))
            .put("hands", JSONArray().apply {
                state.hands.forEach { hand ->
                    put(JSONObject()
                        .put("cards", encodeCards(hand.cards))
                        .put("wager", hand.wager)
                        .put("split", hand.fromSplit)
                        .put("status", hand.status.name))
                }
            })
            .put("active_hand", state.activeHand)
            .put("insurance_bet", state.insuranceBet)
            .put("insurance_return", state.insuranceReturn)
            .put("round_start_balance", state.roundStartBalance)
        val edit = preferences.edit().putString("table_v1", data.toString())
        if (savedHistory !== state.history) {
            edit.putString("history_v1", encodeHistory(state.history).toString())
            savedHistory = state.history
        }
        edit.apply()
    }

    private fun readHistory(): List<BlackjackRoundRecord>? {
        val snapshot = preferences.getString("history_v1", null) ?: return null
        return runCatching {
            val records = JSONArray(snapshot)
            List(records.length()) { index ->
                val record = records.getJSONArray(index)
                val hands = record.getJSONArray(3)
                BlackjackRoundRecord(record.getInt(0), record.getLong(1), record.getLong(2), List(hands.length()) { handIndex ->
                    val hand = hands.getJSONArray(handIndex)
                    BlackjackHandRecord(hand.getInt(0), BlackjackStatus.valueOf(hand.getString(1)))
                })
            }
        }.getOrNull()
    }

    private fun encodeHistory(records: List<BlackjackRoundRecord>) = JSONArray().apply {
        records.forEach { round ->
            val hands = JSONArray().apply {
                round.hands.forEach { put(JSONArray().put(it.points).put(it.status.name)) }
            }
            put(JSONArray().put(round.number).put(round.balanceBefore).put(round.balanceAfter).put(hands))
        }
    }

    private fun encodeCards(cards: List<Card>) = JSONArray().apply {
        cards.forEach { card -> put(card.suit * 13 + card.rank - 1) }
    }

    private fun decodeCards(cards: JSONArray) = List(cards.length()) { index ->
        val card = cards.getInt(index)
        Card(card % 13 + 1, card / 13)
    }
}
