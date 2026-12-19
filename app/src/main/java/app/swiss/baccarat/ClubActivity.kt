package app.swiss.baccarat

import android.content.Intent
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.os.Bundle
import android.text.InputFilter
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.ScrollView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import java.util.UUID

internal class ClubActivity : ResortActivity() {
    private enum class Section(val title: String) {
        PRIVILEGES("我的礼遇"), ITEMS("已购收藏"), BADGES("成就徽章")
    }

    private val ink = LobbyPalette.ink
    private val red = LobbyPalette.red
    private val quiet = LobbyPalette.muted
    private val edge = LobbyPalette.line
    private val store by lazy { getSharedPreferences("club_profile", MODE_PRIVATE) }
    private val number by lazy {
        store.getString("number", null) ?: UUID.randomUUID().toString().take(8).uppercase()
            .chunked(4).joinToString("  ").also { store.edit().putString("number", it).apply() }
    }
    private val name get() = store.getString("guest", null) ?: "海湾旅客"
    private var section = Section.PRIVILEGES
    private lateinit var profile: ClubProfile
    private var scroll: ScrollView? = null
    private var offset = 0
    private val inset get() = metrics.gutter
    private val split get() = metrics.wide

    override fun onCreate(savedInstanceState: Bundle?) {
        section = Section.entries.getOrNull(savedInstanceState?.getInt("tab") ?: 0) ?: Section.PRIVILEGES
        offset = savedInstanceState?.getInt("scroll") ?: 0
        super.onCreate(savedInstanceState)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putInt("tab", section.ordinal)
        outState.putInt("scroll", scroll?.scrollY ?: offset)
        super.onSaveInstanceState(outState)
    }

    override fun onResume() {
        super.onResume()
        if (root.childCount > 0) refresh()
    }

    override fun createScreen(): View = with(ui) {
        profile = ClubProfile(ChipAccount.rewards(this@ClubActivity), LoungeStore.records(this@ClubActivity))
        val width = if (split) metrics.width / 2 else metrics.width
        val summary = column().apply {
            pad(inset)
            gap(if (metrics.compact) 6 else 10)
            val tier = profile.tier
            val cardWidth = (width - inset * 2).coerceIn(1, 460)
            val finish = profile.finish(store.getString("finish", null))
            gravity = Gravity.CENTER_HORIZONTAL
            put(memberCard(tier, finish, cardWidth), cardWidth)
            put(levelBar(), MATCH, 48)
            rule(edge)
            put(wallet(), MATCH, if (metrics.compact) 60 else 72)
        }
        val shelf = column().apply {
            pad(inset)
            if (split) gap(6)
            rule(ink)
            put(tabs(), MATCH, 49)
            when (section) {
                Section.PRIVILEGES -> {
                    val suite = profile.account.owned(Reward.SUITE) > 0
                    val room = if (suite) "总统套房" else "海湾客房"
                    val number = if (suite) "2801" else "0808"
                    put(entry("客房送饮", "$room $number  ·  免费点单", R.drawable.lobby_bar, {
                        roomService(room, number)
                    }))
                    if (profile.account.hasCat) put(entry("小满的窗台", "查看窗台手记", Reward.CAT.art, {
                        startActivity(Intent(context, CatRoomActivity::class.java))
                    }))
                    for (gift in profile.privileges) put(owned(gift))
                    put(entry("会员卡面", "已解锁 ${tierCount()} 款  ·  选一张随身携带", R.drawable.reward_crown, ::finishes))
                    put(entry("桌边赠饮", if (profile.gifts == 0) "游玩时有机会收到免费饮品" else "已收到 ${profile.gifts} 杯  ·  查看酒册",
                        R.drawable.lobby_gift, ::openDrinks))
                }
                Section.ITEMS -> {
                    put(entry("我的饮品", "酒册中有 ${profile.drinkCount} 杯", R.drawable.lobby_bar, ::openDrinks))
                    put(entry("我的票夹", "彩票与即开票  ·  ${profile.tickets} 张", R.drawable.lobby_ticket, {
                        startActivity(Intent(context, LotteryActivity::class.java).putExtra(OPEN_TICKETS, true))
                    }))
                    gap(18)
                    put(label("兑换收藏   /   ${profile.purchases.size} 种", 11f, red))
                    gap(10)
                    rule(ink)
                    if (profile.purchases.isEmpty()) put(entry("挑一件纪念品", "兑换后会保存在这里", R.drawable.lobby_gift, ::rewards))
                    for (gift in profile.purchases) put(owned(gift))
                }
                Section.BADGES -> {
                    for (item in ClubBadge.entries.sortedByDescending { it in profile.badges }) {
                        val earned = item in profile.badges
                        put(entry(item.title, item.hint, item.art, {
                            MaterialAlertDialogBuilder(context).setTitle(item.title)
                                .setMessage("${if (earned) "已获得" else "待解锁"}\n${item.hint}")
                                .setPositiveButton("知道了", null).show()
                        }, if (earned) "已获得" else "未解锁", earned))
                    }
                }
            }
            gap(14)
        }
        val target = scroll?.scrollY ?: offset
        val body = if (split) shelf else column().apply { put(summary); put(shelf) }
        val content = bodyScroll(body).apply {
            scroll = this
            if (target > 0) post { scrollTo(0, target) }
        }
        column().apply {
            setBackgroundColor(LobbyPalette.paper)
            put(row().apply {
                flex(header("会员中心", "MEMBERS CLUB"))
                put(text("编辑昵称", 14f, red, true, gravity = Gravity.CENTER).apply {
                    press(::rename, "编辑昵称")
                }, 84, MATCH)
                gap(6)
            }, MATCH, if (metrics.short) 52 else 62)
            rule(ink)
            if (split) flex(row().apply {
                flex(bodyScroll(summary))
                flex(content)
            }) else flex(content)
        }
    }

    override val showsSettingsShortcut = false

    private fun memberCard(tier: ClubTier, finish: ClubTier, width: Int) = with(ui) {
        val cardHeight = width * 184 / 360
        val artHeight = if (split) minOf(cardHeight, (metrics.height - 240).coerceAtLeast(112)) else cardHeight
        column().apply {
            press(::finishes, "${this@ClubActivity.name}，${tier.title}会员，编号 $number，查看等级与卡面", light = true)
            put(FrameLayout(context).apply {
                addView(clubBay(context, finish).apply {
                    if (artHeight < cardHeight) scaleType = ImageView.ScaleType.CENTER_CROP
                }, FrameLayout.LayoutParams(MATCH, MATCH))
                addView(row().apply {
                    setBackgroundColor(SLATE)
                    pad(12)
                    put(label("LV.${index(tier.ordinal + 1)}", 12f, SIGNAL), WRAP)
                    gap(9)
                    put(text("${tier.title}会员", 17f, Color.WHITE, true), WRAP)
                }, FrameLayout.LayoutParams(WRAP, dp(if (metrics.narrow) 32 else 38), Gravity.BOTTOM or Gravity.START))
            }, MATCH, artHeight)
            put(row().apply {
                setBackgroundColor(SLATE)
                pad(12)
                flex(column().apply {
                    gravity = Gravity.CENTER_VERTICAL
                    put(text(this@ClubActivity.name, 16f, Color.WHITE, true))
                    gap(3)
                    put(label("PR  $number", 11f, Color.WHITE))
                })
                put(text("更换卡面", 13f, SIGNAL, true), WRAP)
                put(icon(Glyph.NEXT, SIGNAL, 18), 21, MATCH)
            }, MATCH, 56)
        }
    }

    private fun tierCount() = profile.tier.ordinal + 1

    private fun levelBar() = with(ui) {
        val next = profile.tier.next
        val count = profile.badges.size
        row().apply {
            press(::finishes, "等级与卡面，已获得 $count 枚徽章")
            put(text("徽章  $count / ${ClubBadge.entries.size}", 12f, red, true), WRAP)
            gap(9)
            flex(row().apply {
                for (i in ClubBadge.entries.indices) {
                    if (i > 0) gap(3)
                    flex(View(context).apply { setBackgroundColor(if (i < count) red else edge) }, 4)
                }
            })
            gap(9)
            flex(text(if (next == null) "最高等级" else "距${next.title}还差 ${next.required-count} 枚", 12f,
                quiet, gravity = Gravity.END), weight = 1.32f)
            put(icon(Glyph.NEXT, red, 15), 18, MATCH)
        }
    }

    private fun wallet() = with(ui) {
        val amount = chipAmount(profile.account.balance)
        row().apply {
            flex(column().apply {
                gravity = Gravity.CENTER_VERTICAL
                put(label("可用筹码   /   CHIPS", 10f, quiet))
                gap(2)
                put(text(amount, 26f, ink, true, mono = true).apply {
                    if (android.os.Build.VERSION.SDK_INT >= 26) setAutoSizeTextTypeUniformWithConfiguration(
                        10, 26, 1, android.util.TypedValue.COMPLEX_UNIT_SP)
                    else if (amount.length > 10) textSize = 12f
                }, MATCH, 35)
            })
            put(text("兑换礼遇", 14f, Color.WHITE, true, gravity = Gravity.CENTER).apply {
                press(::rewards, fill = red, light = true)
            }, 96, 42)
        }
    }

    private fun tabs() = with(ui) {
        row().apply {
            for (item in Section.entries) {
                val active = item == section
                flex(column().apply {
                    press({
                        if (section != item) {
                            section = item
                            refresh()
                        }
                    }, item.title)
                    isSelected = active
                    flex(text(item.title, if (metrics.narrow) 14f else 15f,
                        if (active) red else ink, active, gravity = Gravity.CENTER))
                    put(View(context).apply { setBackgroundColor(if (active) red else edge) }, MATCH, if (active) 3 else 1)
                })
            }
        }
    }

    private fun entry(title: String, hint: String, art: Int, action: () -> Unit,
                      stamp: String? = null, earned: Boolean = true): View = with(ui) {
        column().apply {
            put(row().apply {
                press(action, "$title，$hint ${stamp.orEmpty()}")
                pad(6)
                put(ImageView(context).apply {
                    setImageResource(art)
                    drawable.isFilterBitmap = false
                    if (!earned) {
                        colorFilter = ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(0f) })
                        alpha = .45f
                    }
                }, if (metrics.narrow) 38 else 48, 48)
                gap(12)
                flex(column().apply {
                    pad(0, 12)
                    put(text(title, 16f, ink, true, lines = 2))
                    gap(4)
                    put(text(hint, 12f, quiet, lines = 2))
                }, WRAP)
                gap(6)
                if (stamp == null) put(icon(Glyph.NEXT, red, 18), 22, 40)
                else put(text(stamp, 12f, if (earned) red else quiet, true), WRAP)
            })
            rule(edge)
        }
    }

    private fun owned(item: Reward) = entry(item.title,
        "已兑换 × ${profile.account.owned(item)}", item.art, {
            MaterialAlertDialogBuilder(this).setTitle(item.title).setMessage(item.description)
                .setPositiveButton("收好", null).show()
        })

    private fun rewards() = startActivity(Intent(this, RewardsActivity::class.java))

    private fun finishes() = with(ui) {
        val current = profile.finish(store.getString("finish", null))
        val rows = column().apply { pad(18) }
        val dialog = MaterialAlertDialogBuilder(context).setTitle("等级与卡面")
            .setView(bodyScroll(rows))
            .setNeutralButton("会籍说明") { _, _ ->
                MaterialAlertDialogBuilder(context).setTitle("本机会籍")
                    .setMessage("每枚成就徽章只计一次。收集 1、3、5、8 枚徽章依次解锁海湾、翡翠、珍珠和皇冠会籍。可随时换回已解锁的卡面。\n\n会籍与筹码余额无关。会员号、昵称和收藏保存在本机，卸载或清除游戏数据后会丢失。")
                    .setPositiveButton("知道了", null).show()
            }
            .setNegativeButton("关闭", null).create()
        for (tier in ClubTier.entries) {
            val status = when {
                tier == current -> "使用中"
                tier <= profile.tier -> "已解锁"
                else -> "还差 ${tier.required - profile.badges.size} 枚徽章"
            }
            rows.apply {
                put(row().apply {
                    press({
                        store.edit().putString("finish", tier.name).apply()
                        dialog.dismiss()
                        refresh()
                    }, "${tier.title} · ${tier.finish}，$status")
                    isEnabled = tier <= profile.tier
                    isSelected = tier == current
                    put(clubBay(context, tier), 78, 40)
                    gap(12)
                    flex(column().apply {
                        gravity = Gravity.CENTER_VERTICAL
                        put(text(tier.finish, 15f, ink, true))
                        gap(3)
                        put(text("${tier.title}  /  $status", 12f, if (tier == current) red else quiet))
                    })
                }, MATCH, 62)
                rule(edge)
            }
        }
        dialog.show()
    }

    private fun rename() {
        val input = EditText(this).apply {
            setSingleLine()
            filters = arrayOf(InputFilter.LengthFilter(8))
            setText(this@ClubActivity.name)
            selectAll()
        }
        MaterialAlertDialogBuilder(this).setTitle("会员昵称 · 最多 8 字")
            .setView(input).setNegativeButton("取消", null)
            .setPositiveButton("保存") { _, _ ->
                val value = input.text.toString().trim()
                if (value.isNotEmpty()) {
                    store.edit().putString("guest", value).apply()
                    refresh()
                }
            }.show()
    }
}
