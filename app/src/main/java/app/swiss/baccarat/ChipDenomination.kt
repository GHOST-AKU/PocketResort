package app.swiss.baccarat

import android.content.Context

internal class ChipDenomination(context: Context, namespace: String) {
    private val preferences = context.getSharedPreferences(namespace, Context.MODE_PRIVATE)

    var chip: Long
        get() = (preferences.all["chip"] as? Number)?.toLong() ?: 100L
        set(value) { preferences.edit().putLong("chip", value).apply() }
}
