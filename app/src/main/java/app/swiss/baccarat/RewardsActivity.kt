package app.swiss.baccarat

import android.graphics.drawable.BitmapDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.ScrollView
import android.widget.Toast
import java.text.NumberFormat
import java.util.Locale

internal class RewardsActivity : ResortActivity() {
    override val showsSettingsShortcut = false

    private var category = RewardCategory.RESORT
    private var offsets = IntArray(RewardCategory.entries.size)
    private var catalogScroll: ScrollView? = null
    private var renderedAccount: ChipSnapshot? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        category = RewardCategory.entries.getOrElse(savedInstanceState?.getInt("rewards_category") ?: 0) {
            RewardCategory.RESORT
        }
        savedInstanceState?.getIntArray("rewards_scroll")?.takeIf { it.size == offsets.size }?.let { offsets = it }
        super.onCreate(savedInstanceState)
    }

    override fun onResume() {
        super.onResume()
        if (renderedAccount != null) refresh()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        rememberPosition()
        outState.putInt("rewards_category", category.ordinal)
        outState.putIntArray("rewards_scroll", offsets)
        super.onSaveInstanceState(outState)
    }

    override fun createScreen(): View = with(ui) {
        rememberPosition()
        val account = ChipAccount.rewards(this@RewardsActivity)
        renderedAccount = account
        column().apply {
            put(header("贵宾礼遇中心", "REWARDS CLUB"), MATCH, if (metrics.short) 52 else 62)
            rule(LobbyPalette.ink)
            put(balanceBar(account), MATCH, if (metrics.short) 42 else 48)
            rule(LobbyPalette.line)
            val nextScroll = bodyScroll(grid(account))
            val target = offsets[category.ordinal]
            if (target > 0) {
                nextScroll.addOnLayoutChangeListener(object : View.OnLayoutChangeListener {
                    override fun onLayoutChange(view: View, left: Int, top: Int, right: Int, bottom: Int,
                        oldLeft: Int, oldTop: Int, oldRight: Int, oldBottom: Int,
                    ) {
                        nextScroll.removeOnLayoutChangeListener(this)
                        nextScroll.scrollTo(0, target)
                    }
                })
            }
            catalogScroll = nextScroll
            flex(tableSidebar(TABS, category.ordinal, 42, ::changeCategory, nextScroll))
        }
    }

    private fun balanceBar(account: ChipSnapshot): View = with(ui) {
        row().apply {
            setBackgroundColor(LobbyPalette.panel)
            pad(metrics.gutter)
            flex(column().apply {
                put(label("可用筹码", 9f))
                gap(2)
                put(text(chipAmount(account.balance), 18f, LobbyPalette.ink, bold = true, mono = true))
            }, WRAP)
            gap(8)
            if (account.hasCat) {
                put(textButton("窗台", ::openCat).apply {
                    contentDescription = "${preferences.catName}的海湾窗台"
                }, 58, 38)
                gap(5)
            }
            val count = account.redeemed.size
            val title = if (metrics.narrow && account.hasCat) "收藏" else if (count > 0) "我的礼遇 · $count" else "我的礼遇"
            put(button(title, Glyph.LIST, small = true, action = ::showCollection).apply {
                contentDescription = "我的礼遇"
            }, WRAP, 38)
        }
    }

    private fun grid(account: ChipSnapshot): View = with(ui) {
        val columns = when {
            metrics.width >= 760 && metrics.wide -> 4
            else -> 2
        }
        val spacing = if (metrics.narrow) 9 else 14
        val tileWidth = (metrics.width - 2 * metrics.gutter - (columns - 1) * spacing) / columns
        val artHeight = (tileWidth * .80f).toInt().coerceIn(94, 214)
        column().apply {
            setBackgroundColor(LobbyPalette.paper)
            pad(metrics.gutter, if (metrics.compact) 9 else 14)
            val items = Reward.entries.filter { it.category == category }
            for ((rowIndex, group) in items.chunked(columns).withIndex()) {
                if (rowIndex != 0) gap(spacing)
                expandTableArea(this, row().apply {
                    gravity = Gravity.TOP
                    for (columnIndex in 0 until columns) {
                        if (columnIndex != 0) cardGap(this, spacing)
                        val item = group.getOrNull(columnIndex)
                        if (item == null) {
                            flex(View(context))
                        } else {
                            flex(card(item, account, artHeight))
                        }
                    }
                })
            }
        }
    }

    private fun card(reward: Reward, account: ChipSnapshot, artHeight: Int): View = with(ui) {
        val affordable = account.balance >= reward.costCents
        val quantity = account.owned(reward)
        val adopted = reward == Reward.CAT && account.hasCat
        val price = "${chipAmount(reward.costCents)} 筹码"
        column().apply {
            press({ showReward(reward) }, if (adopted) "去猫咪窗台" else "查看${reward.title}，$price",
                fill = LobbyPalette.card, border = LobbyPalette.line, stroke = 1, radius = 8)
            clipToOutline = true
            expandTableArea(this, illustration(reward), artHeight)
            put(column().apply {
                pad(if (metrics.narrow) 8 else 11, 8)
                put(text(reward.title, 15f, LobbyPalette.ink, bold = true, lines = 2).apply {
                    minHeight = dp(38)
                    gravity = Gravity.START or Gravity.TOP
                })
                gap(3)
                put(text(reward.description, 12f, LobbyPalette.muted, lines = 3).apply {
                    minHeight = dp(48)
                    gravity = Gravity.START or Gravity.TOP
                })
                gap(6)
                put(text(if (adopted) "已领养" else price, 13f, LobbyPalette.ink, bold = true, mono = true, lines = 2))
                if (quantity > 0) {
                    gap(3)
                    put(label(if (adopted) preferences.catName else "已兑换 ${quantityLabel(quantity)} 件", 9f, LobbyPalette.red))
                }
                gap(5)
                put(button(if (adopted) "去窗台" else if (affordable) "兑换" else "筹码不足", null, prominent = true, small = true,
                    action = if (adopted || affordable) ({ showReward(reward) }) else null).apply {
                    contentDescription = if (adopted) "去猫咪窗台" else if (affordable) "兑换${reward.title}" else "${reward.title}，筹码不足"
                }, MATCH, 38)
            })
        }
    }

    private fun illustration(reward: Reward) = ImageView(this).apply {
        setImageResource(reward.art)
        (drawable as? BitmapDrawable)?.let {
            it.mutate()
            it.isFilterBitmap = false
        }
        scaleType = ImageView.ScaleType.FIT_CENTER
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    private fun openCat() {
        startActivity(android.content.Intent(this, CatRoomActivity::class.java))
    }

    private fun showReward(reward: Reward) = with(ui) {
        if (reward == Reward.CAT && ChipAccount.rewards(context).hasCat) {
            openCat()
            return@with
        }
        val balance = ChipAccount.balance(this@RewardsActivity)
        val affordable = balance >= reward.costCents
        val builder = ResortDialog(this@RewardsActivity)
            .setTitle(reward.title)
            .setView(bodyScroll(column().apply {
                pad(18, 10)
                put(illustration(reward), MATCH, if (metrics.short) 87 else 137)
                gap(12)
                put(text(reward.description, 15f, LobbyPalette.ink, lines = 12))
                gap(11)
                rule()
                gap(9)
                put(receiptLine("兑换价格", reward.costCents))
                gap(3)
                if (affordable) {
                    put(receiptLine("兑换后余额", balance - reward.costCents))
                } else {
                    put(receiptLine("还差", reward.costCents - balance))
                }
                gap(8)
                put(text("兑换物品将存入本机的虚拟收藏。", 11f, LobbyPalette.muted, lines = 2))
            }))
        if (affordable) {
            builder.setNegativeButton("取消", null)
            builder.setPositiveButton("确认兑换") { _, _ -> redeem(reward) }
        } else {
            builder.setPositiveButton("关闭", null)
        }
        builder.show()
        Unit
    }

    private fun receiptLine(title: String, cents: Long): View = with(ui) {
        row().apply {
            flex(text(title, 13f, LobbyPalette.muted), WRAP)
            gap(6)
            put(text("${chipAmount(cents)} 筹码", 14f, LobbyPalette.ink, bold = true, mono = true), WRAP, WRAP)
        }
    }

    private fun redeem(reward: Reward) {
        val result = ChipAccount.redeem(this, reward)
        val message = when (result) {
            RedemptionResult.ALREADY_OWNED -> "已领养，无需重复兑换。"
            RedemptionResult.SUCCESS -> "已兑换${reward.title}"
            RedemptionResult.INSUFFICIENT -> "账户筹码不足。"
            RedemptionResult.TABLE_ACTIVE -> "请先离开当前牌桌，再兑换礼遇。"
            RedemptionResult.SAVE_FAILED -> "兑换未保存，请重试。"
        }
        if (reward == Reward.CAT && result == RedemptionResult.SUCCESS) welcomeCat()
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
        refresh()
    }

    private fun showCollection() = with(ui) {
        val account = ChipAccount.rewards(this@RewardsActivity)
        val owned = Reward.entries.filter { account.owned(it) > 0L }
        ResortDialog(this@RewardsActivity)
            .setTitle("我的礼遇")
            .setView(bodyScroll(column().apply {
                pad(16, 10)
                if (owned.isEmpty()) {
                    put(text("兑换的物品会出现在这里。", 14f, LobbyPalette.muted, lines = 3))
                }
                for ((index, reward) in owned.withIndex()) {
                    if (index != 0) {
                        gap(8)
                        rule()
                        gap(8)
                    }
                    put(row().apply {
                        put(illustration(reward), 58, 48)
                        gap(10)
                        flex(text(reward.title, 14f, LobbyPalette.ink, bold = true, lines = 2), WRAP)
                        gap(5)
                        put(text(if (reward == Reward.CAT) "已领养" else "×${quantityLabel(account.owned(reward))}", 13f, LobbyPalette.red,
                            bold = true, mono = true), WRAP, WRAP)
                    })
                }
            }))
            .setPositiveButton("关闭", null)
            .show()
        Unit
    }

    private fun changeCategory(index: Int) {
        rememberPosition()
        category = RewardCategory.entries[index]
        catalogScroll = null
        refresh()
    }

    private fun quantityLabel(quantity: Long) = NumberFormat.getIntegerInstance(Locale.US).format(quantity)

    private fun rememberPosition() {
        catalogScroll?.let { offsets[category.ordinal] = it.scrollY }
    }

    private companion object {
        val TABS = listOf(
            TableTab(RewardCategory.RESORT.title, Glyph.CARDS),
            TableTab(RewardCategory.SOUVENIRS.title, Glyph.ROAD),
        )
    }
}
