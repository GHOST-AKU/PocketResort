package app.swiss.baccarat

import android.animation.ValueAnimator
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
    private var mixerField = MixerField.CUP
    private var optionScroll: ScrollView? = null
    private var drinkName = ""
    private var drinks = emptyList<DrinkRecord>()
    private var list: ScrollView? = null
    private var showCount = 24

    override fun onCreate(savedInstanceState: Bundle?) {
        savedInstanceState?.let {
            page = it.getInt("lounge_page").coerceIn(TABS.indices)
            category = DrinkCategory.entries.getOrNull(it.getInt("lounge_category", -1))
            mixerField = MixerField.entries.getOrNull(it.getInt("lounge_field")) ?: MixerField.CUP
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
        outState.putInt("lounge_field", mixerField.ordinal)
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
        val panel = if (page == 1) mixer() else {
            val position = list?.scrollY ?: 0
            val scroll = bodyScroll(if (page == 2) collection() else menu())
            if (position > 0) scroll.post { scroll.scrollTo(0, position) }
            list = scroll
            if (page == 0) column().apply {
                put(menuFilters(), MATCH, 47)
                rule(Palette.line)
                flex(scroll)
            } else scroll
        }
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

    private fun UiKit.mixer() = column().apply {
        pad(metrics.gutter.coerceAtMost(16), if (metrics.compact) 5 else 9)
        if (metrics.wide) {
            flex(row().apply {
                flex(preview(), weight = .72f)
                gap(12)
                flex(mixerControls(), weight = 1.28f)
            })
        } else {
            put(preview(), MATCH, (metrics.height / 5).coerceIn(62, 152))
            gap(5)
            flex(mixerControls())
        }
        gap(5)
        put(mixerFooter(), MATCH, 49)
    }

    private fun UiKit.preview() = column().apply {
        setBackgroundColor(0xffe9dcc5.toInt())
        put(sidebarHeading("杯中预览", recipe.cup.title))
        flex(DrinkGlass(context, recipe))
        if (metrics.wide || !metrics.compact) {
            put(text(recipe.base.title + " · " + recipe.flavor.title, 12f, bold = true, gravity = Gravity.CENTER), MATCH, 26)
        }
    }

    private fun UiKit.mixerControls() = column().apply {
        val fields = MixerField.entries
        put(numberGrid(fields.map { field ->
            choice(field.title, "调酒选项 ${field.title}", field == mixerField) {
                mixerField = field
                optionScroll = null
                refresh()
            }
        }, 4, if (metrics.compact) 31 else 36))
        gap(6)
        val earlierY = optionScroll?.scrollY ?: 0
        val options = when (mixerField) {
            MixerField.CUP -> tiles(DrinkCup.entries, recipe.cup, DrinkCup::title, { recipe.copy(cup = it) }) { _, draft -> DrinkGlass(context, draft) }
            MixerField.BASE -> tiles(DrinkBase.entries, recipe.base, DrinkBase::title, { recipe.copy(base = it) }) { base, _ -> swatch(base.tone) }
            MixerField.MIXER -> tiles(DrinkMixer.entries, recipe.mixer, DrinkMixer::title, { recipe.copy(mixer = it) }) { mixer, _ -> swatch(mixer.base?.tone) }
            MixerField.FLAVOR -> tiles(DrinkFlavor.entries, recipe.flavor, DrinkFlavor::title, { recipe.copy(flavor = it) }) { flavor, _ ->
                swatch(flavor.tone.takeIf { flavor != DrinkFlavor.PLAIN })
            }
            MixerField.ICE -> tiles(DrinkIce.entries, recipe.ice, DrinkIce::title, { recipe.copy(ice = it) }) { _, draft -> DrinkGlass(context, draft) }
            MixerField.GARNISH -> tiles(DrinkGarnish.entries, recipe.garnish, DrinkGarnish::title, { recipe.copy(garnish = it) }) { _, draft -> DrinkGlass(context, draft) }
            MixerField.EFFECT -> tiles(DrinkEffect.entries, recipe.effect, DrinkEffect::title, { recipe.copy(effect = it) }) { _, draft -> DrinkGlass(context, draft) }
        }
        val scroll = bodyScroll(column().apply {
            put(options)
            if (mixerField == MixerField.EFFECT && recipe.effect == DrinkEffect.DIGITALIS) {
                put(tableNote("游戏彩蛋。主动确认饮用后触发 8 小时休息。"))
            }
        })
        scroll.isVerticalScrollBarEnabled = true
        optionScroll = scroll
        if (earlierY > 0) scroll.post { scroll.scrollTo(0, earlierY) }
        flex(scroll)
    }

    private fun UiKit.swatch(color: Int?) = text(if (color == null) "—" else "", 15f, Palette.muted, gravity = Gravity.CENTER).apply {
        setBackgroundColor(color ?: Palette.panel)
    }

    private fun <T> UiKit.tiles(
        choices: List<T>, selected: T, title: (T) -> String, draft: (T) -> DrinkRecipe,
        example: (T, DrinkRecipe) -> View,
    ): View {
        val columns = if (metrics.wide) 4 else 3
        return numberGrid(choices.map { value ->
            val active = value == selected
            val next = draft(value)
            column().apply {
                pad(5, 3)
                val sample = example(value, next).apply { importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO }
                flex(sample)
                put(text(title(value), 11f, if (active) Palette.red else Palette.ink, bold = active,
                    gravity = Gravity.CENTER, lines = 2), MATCH, 24)
                press({ recipe = next; refresh() }, "${mixerField.title} ${title(value)}",
                    fill = Palette.card, border = if (active) Palette.red else Palette.line, stroke = if (active) 2 else 1)
                isSelected = active
            }
        }, columns, if (metrics.compact) 57 else 72, spacing = 4)
    }

    private fun UiKit.mixerFooter() = row().apply {
        setBackgroundColor(Palette.card)
        pad(5, 2)
        flex(EditText(context).apply {
            textSize = 14f
            hint = "饮品名称"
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
        })
        gap(4)
        put(textButton("重置") { loadRecipe("", DrinkRecipe()) }, 46, MATCH)
        gap(3)
        put(button("调制并保存", null, prominent = true, action = ::mix), 115, MATCH)
    }

    private enum class MixerField(val title: String) {
        CUP("杯型"), BASE("基底"), MIXER("辅料"), FLAVOR("风味"),
        ICE("冰型"), GARNISH("装饰"), EFFECT("特效"),
    }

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
        mixerField = MixerField.CUP
        optionScroll = null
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
            glass.fillFraction = 0f
            ValueAnimator.ofFloat(0f, 1f).apply {
                duration = 480
                addUpdateListener { glass.fillFraction = it.animatedValue as Float }
                start()
            }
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
