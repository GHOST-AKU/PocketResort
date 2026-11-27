package app.swiss.baccarat

import android.content.Context

internal class SlotsStore(context: Context) {
    private val preferences = context.getSharedPreferences("resort_slots", Context.MODE_PRIVATE)

    fun load(): SlotsState = preferences.getString(SNAPSHOT, null)
        ?.let { runCatching { SlotsSnapshot.decode(it) }.getOrNull() } ?: SlotsState()

    fun save(state: SlotsState): Boolean =
        preferences.edit().putString(SNAPSHOT, SlotsSnapshot.encode(state)).commit()

    fun reset(): Boolean = preferences.edit().remove(SNAPSHOT).commit()

    private companion object {
        const val SNAPSHOT = "table_v1"
    }
}
