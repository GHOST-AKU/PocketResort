package app.swiss.baccarat

import android.content.Context
import android.util.AtomicFile
import java.io.File
import java.io.IOException
import org.json.JSONArray
import org.json.JSONObject

internal class VideoPokerStore(context: Context) {
    private val file = AtomicFile(File(context.filesDir, "video_poker_v1.json"))

    fun load(): VideoPokerState = synchronized(lock) { read() }

    fun save(expected: VideoPokerState, next: VideoPokerState): Boolean = synchronized(lock) {
        if (read() != expected) return@synchronized false
        val bytes = VideoPokerSnapshot.encode(next).toByteArray(Charsets.UTF_8)
        val stream = try {
            file.startWrite()
        } catch (_: IOException) {
            return@synchronized false
        }
        try {
            stream.write(bytes)
            file.finishWrite(stream)
        } catch (_: IOException) {
            file.failWrite(stream)
            return@synchronized false
        }
        read() == next
    }

    fun reset() = synchronized(lock) { file.delete() }

    private fun read(): VideoPokerState = runCatching {
        VideoPokerSnapshot.decode(file.readFully().toString(Charsets.UTF_8))
    }.getOrElse { VideoPokerState() }

    private companion object {
        val lock = Any()
    }
}

internal object VideoPokerSnapshot {
    fun encode(state: VideoPokerState): String = JSONObject()
        .put("balance", state.balance)
        .put("wager", state.wager)
        .put("round", state.round?.let { round ->
            JSONObject()
                .put("cards", encodeCards(round.cards))
                .put("wager", round.wager)
                .put("holds", round.holdMask)
                .put("draw", encodeCards(round.drawPile))
        })
        .toString()

    fun decode(snapshot: String): VideoPokerState {
        val data = JSONObject(snapshot)
        val round = data.optJSONObject("round")?.let { round ->
            VideoPokerRound(
                cards = decodeCards(round.getJSONArray("cards")),
                wager = round.getInt("wager"),
                holdMask = round.getInt("holds"),
                drawPile = decodeCards(round.getJSONArray("draw")),
            )
        }
        return VideoPokerState(data.getLong("balance"), data.getInt("wager"), round)
    }

    private fun encodeCards(cards: List<Card>) = JSONArray().apply {
        cards.forEach { put(it.suit * 13 + it.rank - 1) }
    }

    private fun decodeCards(cards: JSONArray) = List(cards.length()) { index ->
        val encoded = cards.getInt(index)
        require(encoded in 0..51)
        Card(encoded % 13 + 1, encoded / 13)
    }
}
