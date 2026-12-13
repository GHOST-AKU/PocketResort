package app.swiss.baccarat

import android.content.Context

internal data class ResortOptions(val motion: Boolean, val haptics: Boolean, val twoPanes: Boolean)

internal class ResortPreferences(context: Context) {
    private val shared = context.getSharedPreferences("resort_settings", Context.MODE_PRIVATE)
    private val baccarat = context.getSharedPreferences("baccarat", Context.MODE_PRIVATE)
    private val blackjack = context.getSharedPreferences("blackjack", Context.MODE_PRIVATE)

    var motion: Boolean
        get() = shared.getBoolean("motion", baccarat.getBoolean("motion", true))
        set(value) { shared.edit().putBoolean("motion", value).apply() }

    var showCat: Boolean
        get() = shared.getBoolean("show_cat", true)
        set(value) { shared.edit().putBoolean("show_cat", value).apply() }

    var catMotion: Boolean
        get() = shared.getBoolean("cat_motion", true)
        set(value) { shared.edit().putBoolean("cat_motion", value).apply() }

    var haptics: Boolean
        get() = shared.getBoolean("haptics", baccarat.getBoolean("haptics", blackjack.getBoolean("haptics", true)))
        set(value) { shared.edit().putBoolean("haptics", value).apply() }

    var twoPanes: Boolean
        get() = shared.getBoolean("two_panes", baccarat.getBoolean("two_panes", true))
        set(value) { shared.edit().putBoolean("two_panes", value).apply() }

    var tableDrinks: Boolean
        get() = shared.getBoolean("table_drinks", true)
        set(value) { shared.edit().putBoolean("table_drinks", value).apply() }

    fun snapshot() = ResortOptions(motion, haptics, twoPanes)
}
