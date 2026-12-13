package app.swiss.baccarat

import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import app.swiss.baccarat.table.Palette

internal abstract class PocketTableActivity<S : RoundTableState> : ResortActivity() {
    protected abstract val titleText: String
    protected abstract val englishTitle: String
    protected abstract val rulesText: String
    protected abstract fun initial(balance: Long): S
    protected open fun available(state: S) = state.balance

    private lateinit var session: TableSession<S>
    protected val game get() = session.state
    private var playScroll: ScrollView? = null
    private var asideScroll: ScrollView? = null
    private var savedPlayY = 0
    private var savedAsideY = 0
    private var mobileTab = 0
    protected open val detailTitle = "记录与规则"
    protected open val tableCaption get() = if (game.inPlay) "第 ${game.rounds + 1} 局 · 进行中" else "已完成 ${game.rounds} 局"

    override fun onCreate(savedInstanceState: Bundle?) {
        session = openChipSession(savedInstanceState, ::initial, { it.balance }, { it.rounds > 0 && !it.inPlay })
        savedPlayY = savedInstanceState?.getInt("play_y") ?: 0
        savedAsideY = savedInstanceState?.getInt("aside_y") ?: 0
        mobileTab = savedInstanceState?.getInt("table_tab")?.coerceIn(0, 1) ?: 0
        super.onCreate(savedInstanceState)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putInt("play_y", playScroll?.scrollY ?: savedPlayY)
        outState.putInt("aside_y", asideScroll?.scrollY ?: savedAsideY)
        outState.putInt("table_tab", mobileTab)
        super.onSaveInstanceState(outState)
    }

    protected abstract fun UiKit.playArea(): View
    protected abstract fun UiKit.sideArea(): View
    protected abstract fun UiKit.actions(): View

    protected fun apply(next: S?, showTop: Boolean = false): Boolean {
        if (next == null || !commitTable(session, next, next.rounds != game.rounds)) return false
        if (showTop) {
            mobileTab = 0
            playScroll?.scrollTo(0, 0)
            savedPlayY = 0
        }
        refresh()
        return true
    }

    override fun createScreen(): View = with(ui) {
        val playY = playScroll?.scrollY ?: savedPlayY
        val asideY = asideScroll?.scrollY ?: savedAsideY
        savedPlayY = 0
        savedAsideY = 0
        val play = playArea()
        val aside = sideArea()
        column().apply {
            put(gameHeader(titleText, englishTitle, ::showRules), MATCH, gameHeaderHeight)
            rule(Palette.ink)
            put(tableMetadata(tableCaption, "可用筹码", amount(available(game))), MATCH, 31)
            rule(Palette.ink)
            if (metrics.wide) {
                flex(row().apply {
                    val left = bodyScroll(play).at(playY)
                    val right = bodyScroll(aside).at(asideY)
                    playScroll = left
                    asideScroll = right
                    flex(left, weight = 1.85f)
                    rule(Palette.ink)
                    flex(right)
                })
            } else {
                val onTable = mobileTab == 0
                val scroll = if (onTable) bodyScroll(play).at(playY) else bodyScroll(aside).at(asideY)
                playScroll = scroll.takeIf { onTable }
                asideScroll = scroll.takeUnless { onTable }
                savedPlayY = playY
                savedAsideY = asideY
                val tabs = listOf(TableTab("牌桌", Glyph.CARDS), TableTab(detailTitle, Glyph.LIST))
                flex(tableSidebar(tabs, mobileTab, 39, { next -> mobileTab = next; refresh() }, scroll))
            }
            rule(Palette.ink)
            put(actions())
        }
    }

    protected fun UiKit.tableFooter(wagers: View? = null, vararg actions: GameAction) =
        gameFooter(wagers, *actions, inline = metrics.wide)

    protected fun tableBodyHeight(hasWagers: Boolean = false): Int {
        val additionalControls = if (hasWagers && !metrics.wide) 46 else 0
        val mobileTabs = if (metrics.wide) 0 else 40
        return metrics.height - gameHeaderHeight - 31 - 54 - 3 - mobileTabs - additionalControls
    }

    private fun ScrollView.at(y: Int) = apply {
        if (y > 0) addOnLayoutChangeListener(object : View.OnLayoutChangeListener {
            override fun onLayoutChange(view: View, left: Int, top: Int, right: Int, bottom: Int,
                oldLeft: Int, oldTop: Int, oldRight: Int, oldBottom: Int,
            ) {
                removeOnLayoutChangeListener(this)
                scrollTo(0, y)
            }
        })
    }

    private fun showRules() {
        MaterialAlertDialogBuilder(this).setTitle("${titleText}玩法").setMessage(rulesText)
            .setPositiveButton("关闭", null).show()
    }
}

internal data class GameAction(val title: String, val run: (() -> Unit)?, val main: Boolean = false)

internal fun UiKit.gameFooter(wagers: View? = null, vararg actions: GameAction, inline: Boolean = false) = column().apply {
    setBackgroundColor(Palette.card)
    pad(8, 4)
    val controls = row().apply {
        actions.forEachIndexed { index, action ->
            if (index > 0) gap(5)
            flex(button(action.title, null, prominent = action.main, small = !action.main, action = action.run),
                MATCH, if (action.main && actions.size > 1) 1.25f else 1f)
        }
    }
    if (inline && wagers != null) put(row().apply {
        flex(wagers, weight = 1.5f)
        gap(10)
        flex(controls)
    }, MATCH, 46) else {
        if (wagers != null) {
            put(wagers, MATCH, 43)
            gap(3)
        }
        put(controls, MATCH, 46)
    }
}

internal fun UiKit.tableMetrics(vararg values: Pair<String, String>) = row().apply {
    setBackgroundColor(Palette.card)
    values.forEachIndexed { index, (title, value) ->
        if (index > 0) rule(Palette.line)
        flex(column().apply {
            pad(9, 8)
            put(text(title, 11f, Palette.muted, lines = 2))
            gap(3)
            put(text(value, 16f, if (index == 0) Palette.red else Palette.ink, bold = true, mono = true, lines = 2))
        }, WRAP)
    }
}

internal fun UiKit.wagerButtons(selected: Long, balance: Long, enabled: Boolean, choose: (Long) -> Unit) = row().apply {
    TABLE_WAGERS.forEachIndexed { index, stake ->
        if (index > 0) gap(4)
        val label = amount(stake)
        flex(choice(label, "选择 $label 筹码", selected == stake, if (enabled && stake <= balance) ({ choose(stake) }) else null))
    }
}

internal fun UiKit.tableTitle(title: String, detail: String = ""): View = row().apply {
    setBackgroundColor(Palette.ink)
    pad(9, 6)
    flex(text(title, 15f, Palette.card, bold = true, lines = 2), WRAP)
    if (detail.isNotEmpty()) {
        gap(5)
        put(label(detail, 10f, Palette.card), WRAP)
    }
}

internal fun UiKit.infoRow(title: String, value: String, tone: Int = Palette.ink): View = row().apply {
    gravity = Gravity.CENTER_VERTICAL
    pad(9, 7)
    flex(text(title, 12f, Palette.muted, lines = 2), WRAP)
    gap(7)
    put(text(value, 14f, tone, bold = true, mono = true, lines = 2, gravity = Gravity.END), WRAP)
}

internal fun UiKit.tableNote(content: String, size: Float = 12f): View =
    text(content, size, Palette.muted, lines = 20).apply { pad(9, 8) }

internal fun UiKit.resultRow(title: String, net: Long) = infoRow(title, signedAmount(net), if (net < 0) Palette.red else Palette.ink)

internal fun UiKit.numberGrid(items: List<View>, columns: Int, cellHeight: Int, spacing: Int = 3, fill: Boolean = false): LinearLayout =
    column().apply {
        items.chunked(columns).forEachIndexed { rowIndex, section ->
            if (rowIndex > 0) gap(spacing)
            val line = row().apply {
                for (index in 0 until columns) {
                    if (index > 0) gap(spacing)
                    flex(section.getOrNull(index) ?: View(context))
                }
            }
            if (fill) expandTableArea(this, line, cellHeight) else put(line, MATCH, cellHeight)
        }
    }
