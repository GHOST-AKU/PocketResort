package app.swiss.baccarat

import android.content.Intent
import android.os.Bundle
import android.text.Editable
import android.text.InputFilter
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.ScrollView
import android.widget.Toast
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal class LoungeActivity : ResortActivity() {
    override val showsSettingsShortcut = false

    private val tableId get() = intent.getStringExtra(TABLE_SESSION)
    private var page = 0
    private var recipe = DrinkRecipe()
    private var category: DrinkCategory? = null
    private var drinkName = ""
    private var drinks = emptyList<DrinkRecord>()
    private var list: ScrollView? = null
    private var showCount = 24

    override fun onCreate(savedInstanceState: Bundle?) {
        savedInstanceState?.let {
            page = it.getInt("lounge_page").coerceIn(TABS.indices)
            category = DrinkCategory.entries.getOrNull(it.getInt("lounge_category", -1))
            showCount = it.getInt("lounge_count", 24).coerceAtLeast(24)
            drinkName = it.getString("lounge_name").orEmpty()
            recipe = DrinkRecipe(
                DrinkCup.entries[it.getInt("lounge_cup").coerceIn(DrinkCup.entries.indices)],
                DrinkBase.entries[it.getInt("lounge_base").coerceIn(DrinkBase.entries.indices)],
                DrinkFlavor.entries[it.getInt("lounge_flavor").coerceIn(DrinkFlavor.entries.indices)],
                DrinkEffect.entries[it.getInt("lounge_effect").coerceIn(DrinkEffect.entries.indices)],
                DrinkIce.entries[it.getInt("lounge_ice").coerceIn(DrinkIce.entries.indices)],
                DrinkGarnish.entries[it.getInt("lounge_garnish").coerceIn(DrinkGarnish.entries.indices)],
                DrinkMixer.entries[it.getInt("lounge_mixer").coerceIn(DrinkMixer.entries.indices)],
            )
        }
        drinks = LoungeStore.records(this)
        super.onCreate(savedInstanceState)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putInt("lounge_page", page)
        outState.putInt("lounge_category", category?.ordinal ?: -1)
        outState.putInt("lounge_count", showCount)
        outState.putString("lounge_name", drinkName)
        outState.putInt("lounge_cup", recipe.cup.ordinal)
        outState.putInt("lounge_base", recipe.base.ordinal)
        outState.putInt("lounge_flavor", recipe.flavor.ordinal)
        outState.putInt("lounge_effect", recipe.effect.ordinal)
        outState.putInt("lounge_ice", recipe.ice.ordinal)
        outState.putInt("lounge_garnish", recipe.garnish.ordinal)
        outState.putInt("lounge_mixer", recipe.mixer.ordinal)
        super.onSaveInstanceState(outState)
    }

    override fun createScreen(): View = with(ui) {
        val position = list?.scrollY ?: 0
        val pageContent = when (page) {
            1 -> mixer()
            2 -> collection()
            else -> menu()
        }
        val scroll = bodyScroll(pageContent)
        if (position > 0) scroll.post { scroll.scrollTo(0, position) }
        list = scroll

        val panel = if (page == 0) column().apply {
            put(menuFilters(), MATCH, 47)
            rule(Palette.line)
            flex(scroll)
        } else scroll
        column().apply {
            put(header("度假村酒廊", "RESORT LOUNGE"), MATCH, if (metrics.short) 53 else 64)
            rule(Palette.ink)
            flex(tableSidebar(TABS, page, 43, ::select, panel))
        }
    }

    private fun select(next: Int) {
        page = next
        list = null
        refresh()
    }

    private fun UiKit.menuFilters() = row().apply {
        setBackgroundColor(Palette.paper)
        pad(metrics.gutter, 3)
        val options = listOf(null) + DrinkCategory.entries
        options.forEachIndexed { index, filter ->
            if (index > 0) gap(4)
            flex(choice(filter?.tab ?: "全部", filter?.title ?: "全部饮品", filter == category) {
                category = filter
                list = null
                refresh()
            })
        }
    }

    private fun UiKit.menu() = column().apply {
        setBackgroundColor(Palette.paper)
        pad(metrics.gutter, 10)
        val items = when (val selected = category) {
            null -> LoungeMenu.entries
            DrinkCategory.ALCOHOL_FREE -> LoungeMenu.entries.filter { !it.recipe.base.alcoholic }
            else -> LoungeMenu.entries.filter { it.category == selected }
        }
        put(tableTitle(category?.title ?: "酒廊酒单", "${items.size} 杯 · 免费点单"))
        val columns = when {
            metrics.width >= 850 -> 3
            metrics.width >= 360 -> 2
            else -> 1
        }
        items.chunked(columns).forEach { section ->
            gap(7)
            put(row().apply {
                gravity = Gravity.TOP
                repeat(columns) { index ->
                    if (index > 0) gap(7)
                    flex(section.getOrNull(index)?.let { menuCard(it) } ?: View(context), WRAP)
                }
            }, MATCH, WRAP)
        }
    }

    private fun UiKit.menuCard(item: LoungeMenu) = column().apply {
        setBackgroundColor(Palette.card)
        put(DrinkGlass(context, item.recipe).apply {
            setBackgroundColor(Palette.panel)
        }, MATCH, when {
            metrics.roomyTable -> (metrics.height / 4).coerceIn(110, 169)
            metrics.short -> 74
            else -> 108
        })
        rule(Palette.line)
        put(column().apply {
            pad(8, 8)
            put(text(item.title, 16f, bold = true, lines = 2))
            gap(3)
            put(text(item.description, 11f, Palette.muted, lines = 2))
            gap(7)
            put(row().apply {
                flex(button("点单", null, small = true, action = { order(item) }).apply {
                    contentDescription = "点单 ${item.title}"
                })
                gap(4)
                flex(textButton("用此配方") { loadRecipe(item.title, item.recipe) }.apply {
                    textSize = 12f
                    pad(2)
                    contentDescription = "用此配方 ${item.title}"
                }, weight = 1.25f)
            }, MATCH, 43)
        })
    }

    private fun UiKit.recipeSummary() = column().apply {
        put(tableMetrics("基底" to recipe.base.title, "辅料" to recipe.mixer.title))
        rule(Palette.line)
        put(tableMetrics("风味" to recipe.flavor.title, "冰型" to recipe.ice.title))
        rule(Palette.line)
        put(tableMetrics("装饰" to recipe.garnish.title, "特效" to recipe.effect.title))
    }

    private fun UiKit.mixer() = column().apply {
        pad(metrics.gutter, 9)
        if (metrics.wide) {
            put(row().apply {
                gravity = Gravity.TOP
                flex(preview(), WRAP)
                gap(11)
                flex(mixerControls(), WRAP)
            })
        } else {
            put(preview())
            gap(8)
            put(mixerControls())
        }
    }

    private fun UiKit.preview() = column().apply {
        setBackgroundColor(Palette.panel)
        put(tableTitle("预览", recipe.cup.title))
        put(DrinkGlass(context, recipe), MATCH, if (metrics.wide) 162 else 123)
        if (metrics.wide) put(recipeSummary())
    }

    private fun UiKit.mixerControls() = column().apply {
        put(tableTitle("自助调酒", "MIX"))
        put(option("杯型", recipe.cup, DrinkCup.entries, DrinkCup::title) { recipe = recipe.copy(cup = it) }, MATCH, 47)
        put(option("基底", recipe.base, DrinkBase.entries, DrinkBase::title) { recipe = recipe.copy(base = it) }, MATCH, 47)
        put(option("辅料", recipe.mixer, DrinkMixer.entries, DrinkMixer::title) { recipe = recipe.copy(mixer = it) }, MATCH, 47)
        put(option("风味", recipe.flavor, DrinkFlavor.entries, DrinkFlavor::title) { recipe = recipe.copy(flavor = it) }, MATCH, 47)
        put(option("冰型", recipe.ice, DrinkIce.entries, DrinkIce::title) { recipe = recipe.copy(ice = it) }, MATCH, 47)
        put(option("装饰", recipe.garnish, DrinkGarnish.entries, DrinkGarnish::title) { recipe = recipe.copy(garnish = it) }, MATCH, 47)
        put(option("特效", recipe.effect, DrinkEffect.entries, DrinkEffect::title) { recipe = recipe.copy(effect = it) }, MATCH, 47)
        if (recipe.effect == DrinkEffect.DIGITALIS) {
            put(tableNote("毛地黄 ·《007：皇家赌场》彩蛋。主动确认饮用后，全部游戏休息 8 小时。"))
        }
        gap(3)
        put(EditText(context).apply {
            hint = "给饮品取名"
            contentDescription = "饮品名称"
            setSingleLine()
            filters = arrayOf(InputFilter.LengthFilter(24))
            setText(drinkName)
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                    drinkName = s?.toString().orEmpty()
                }
                override fun afterTextChanged(s: Editable?) = Unit
            })
        }, MATCH, 45)
        gap(5)
        put(row().apply {
            flex(textButton("重置") { loadRecipe("", DrinkRecipe()) })
            gap(6)
            flex(button("调制并保存", null, prominent = true, action = ::mix), weight = 2f)
        }, MATCH, 47)
    }

    private fun <T> UiKit.option(field: String, selected: T, options: List<T>, label: (T) -> String, update: (T) -> Unit): View =
        textButton("$field · ${label(selected)}  ›") {
            MaterialAlertDialogBuilder(this@LoungeActivity)
                .setTitle(field)
                .setSingleChoiceItems(options.map(label).toTypedArray(), options.indexOf(selected)) { dialog, index ->
                    update(options[index])
                    dialog.dismiss()
                    refresh()
                }.setNegativeButton("取消", null).show()
        }.apply { gravity = Gravity.START or Gravity.CENTER_VERTICAL }

    private fun UiKit.collection() = column().apply {
        pad(metrics.gutter, 9)
        if (drinks.isEmpty()) put(tableNote("点过的饮品、自调配方和桌边赠饮都会记在这里。"))
        for (drink in drinks.take(showCount)) {
            put(row().apply {
                pad(6, 3)
                put(DrinkGlass(context, drink.recipe), 42, 46)
                gap(7)
                flex(column().apply {
                    put(text(drink.title, 15f, bold = true, lines = 2))
                    put(text(drink.source.title + if (drink.consumed) " · 已饮用" else "", 11f, Palette.muted))
                }, WRAP)
                put(icon(Glyph.NEXT, size = 17), 23, 32)
                press({ showDrink(drink, false) }, "查看饮品 ${drink.title}", fill = Palette.card)
            })
            rule(Palette.line)
        }
        if (showCount < drinks.size) put(textButton("显示更多") {
            showCount += 24
            refresh()
        }, MATCH, 45)
    }

    private fun order(menu: LoungeMenu) = saved(LoungeStore.order(this, menu))

    private fun loadRecipe(title: String, draft: DrinkRecipe) {
        recipe = draft
        drinkName = title
        select(1)
    }

    private fun mix() = saved(LoungeStore.mix(this, drinkName, recipe))

    private fun saved(drink: DrinkRecord?) {
        if (drink == null) {
            toast("饮品保存失败，请重试。")
            return
        }
        drinks = LoungeStore.records(this)
        if (page == 2) refresh()
        showDrink(drink, true)
    }

    private fun showDrink(drink: DrinkRecord, justMade: Boolean) = with(ui) {
        val glass = DrinkGlass(context, drink.recipe)
        val special = drink.recipe.effect == DrinkEffect.DIGITALIS
        val options = MaterialAlertDialogBuilder(this@LoungeActivity)
            .setTitle(drink.title)
            .setView(bodyScroll(column().apply {
                pad(12, 4)
                put(glass, MATCH, if (metrics.short) 104 else 132)
                put(infoRow("饮品来源", drink.source.title))
                put(infoRow("杯型", drink.recipe.cup.title))
                put(infoRow("基底", drink.recipe.base.title))
                put(infoRow("辅料", drink.recipe.mixer.title))
                put(infoRow("风味", drink.recipe.flavor.title))
                put(infoRow("冰型", drink.recipe.ice.title))
                put(infoRow("装饰", drink.recipe.garnish.title))
                put(infoRow("特效", drink.recipe.effect.title))
                put(infoRow("保存时间", date(drink.createdAt)))
                if (special) put(tableNote(if (drink.consumed) "已饮用" else "毛地黄 · 确认饮用后，所有游戏休息 8 小时。"))
            }))
            .setNegativeButton("关闭", null)
        if (special && !drink.consumed) {
            options.setPositiveButton("饮用…") { _, _ -> confirmRest(drink) }
        } else {
            options.setPositiveButton(if (justMade) "收下" else "再调一杯") { _, _ ->
                if (!justMade) loadRecipe(drink.title, drink.recipe)
            }
        }
        options.show()
        if (justMade && preferences.motion) {
            glass.alpha = 0f
            glass.translationY = dp(9).toFloat()
            glass.animate().alpha(1f).translationY(0f).setDuration(260).start()
        }
    }

    private fun confirmRest(drink: DrinkRecord) {
        val remaining = LoungeStore.remainingMillis(this)
        if (remaining > 0) {
            toast("游戏休息中 · ${countdown(remaining)}")
            return
        }
        if (!ChipAccount.mayDrinkAtBreak(this, tableId)) {
            toast("请在大厅，或本局结算后再饮用。")
            return
        }
        val until = date(System.currentTimeMillis() + DrinkRest.DURATION)
        MaterialAlertDialogBuilder(this)
            .setTitle("确认饮用？")
            .setMessage("这杯饮品含有毛地黄。确认后所有游戏会锁定 8 小时，预计 $until 恢复。")
            .setNegativeButton("取消", null)
            .setPositiveButton("确认饮用") { _, _ ->
                when (ChipAccount.startDrinkRest(this, tableId, drink.id)) {
                    DrinkRestResult.STARTED -> {
                        startActivity(Intent(this, MainActivity::class.java)
                            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP))
                        finish()
                    }
                    DrinkRestResult.NOT_AT_BREAK -> toast("请在大厅，或本局结算后再饮用。")
                    DrinkRestResult.ALREADY_RESTING -> toast("游戏仍在休息中。")
                    DrinkRestResult.DRINK_USED -> toast("这杯饮品已饮用。")
                    DrinkRestResult.SAVE_FAILED -> toast("无法保存休息记录，请重试。")
                }
            }.show()
    }

    private fun date(time: Long) = SimpleDateFormat("MM-dd HH:mm", Locale.CHINA).format(Date(time))
    private fun toast(message: String) = Toast.makeText(this, message, Toast.LENGTH_SHORT).show()

    companion object {
        const val TABLE_SESSION = "lounge_table_session"
        private val TABS = listOf(TableTab("酒单", Glyph.DRINK), TableTab("自助调酒", Glyph.CARDS), TableTab("我的饮品", Glyph.LIST))
    }
}
