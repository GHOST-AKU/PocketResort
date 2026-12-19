package app.swiss.baccarat

import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import com.google.android.material.dialog.MaterialAlertDialogBuilder

internal abstract class ResortHubActivity : ResortActivity() {
    private val handler = Handler(Looper.getMainLooper())
    private var nextLotteryDraw: Long? = null
    protected var restLabel: TextView? = null
    private val lobbyTick = Runnable { updateLobbyTime() }

    override fun onResume() {
        super.onResume()
        val collected = ChipAccount.collectFinds(this)
        if (collected > 0) catLayer?.collected(collected)
        nextLotteryDraw = ChipAccount.syncLottery(this).account.lottery.nextPendingDraw
        if (root.childCount > 0) refresh()
        scheduleLobbyTick()
    }

    override fun onPause() {
        handler.removeCallbacks(lobbyTick)
        super.onPause()
    }

    private fun updateLobbyTime() {
        val now = System.currentTimeMillis()
        val draw = nextLotteryDraw
        val remaining = LoungeStore.remainingMillis(this)
        if (draw != null && draw <= now) {
            nextLotteryDraw = ChipAccount.syncLottery(this, now).account.lottery.nextPendingDraw
            refresh()
        } else if ((restLabel != null) != (remaining > 0)) {
            refresh()
        } else {
            restLabel?.text = "游戏休息中 · ${countdown(remaining)}"
        }
        scheduleLobbyTick()
    }

    private fun scheduleLobbyTick() {
        handler.removeCallbacks(lobbyTick)
        val draw = nextLotteryDraw
        if (LoungeStore.remainingMillis(this) > 0) handler.postDelayed(lobbyTick, 1_000L)
        else if (draw != null) handler.postDelayed(lobbyTick, (draw - System.currentTimeMillis()).coerceIn(1_000L, 30_000L))
    }
}

internal class MainActivity : ResortHubActivity() {
    private val settings by lazy { getSharedPreferences("resort_settings", MODE_PRIVATE) }
    private var page = ResortPage.HOME

    override fun onCreate(savedInstanceState: android.os.Bundle?) {
        page = ResortPage.entries.firstOrNull { it.name == settings.getString("resort_page", null) }
            ?.takeUnless { it == ResortPage.MAP } ?: ResortPage.HOME
        super.onCreate(savedInstanceState)
    }

    private fun selectPage(next: ResortPage) {
        if (next == ResortPage.MAP) return visit(BayMapActivity::class.java)
        if (page == next) return
        page = next
        settings.edit().putString("resort_page", next.name).apply()
        refresh()
    }

    private fun brandBar(inset: Int, balance: String): View = with(ui) {
        row().apply {
            pad(inset)
            put(ImageView(context).apply {
                setBackgroundColor(LobbyPalette.red)
                setImageResource(R.drawable.ic_resort_foreground)
                scaleType = ImageView.ScaleType.FIT_CENTER
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            }, if (metrics.compact) 35 else 44, if (metrics.compact) 35 else 44)
            gap(11)
            flex(column().apply {
                gravity = Gravity.CENTER_VERTICAL
                put(text("口袋度假村", if (metrics.narrow || metrics.compact) 21f else 26f, bold = true))
                gap(2)
                put(label("POCKET RESORT", if (metrics.compact) 8f else 10f, LobbyPalette.ink))
            })
            gap(7)
            put(column().apply {
                gravity = Gravity.CENTER_VERTICAL or Gravity.END
                press({ visit(ClubActivity::class.java) }, "会员中心，$balance 筹码")
                put(text("会员卡  ›", 11f, LobbyPalette.red, bold = true, gravity = Gravity.END))
                gap(2)
                put(text(balance, if (metrics.narrow) 14f else 17f,
                    LobbyPalette.ink, bold = true, mono = true, gravity = Gravity.END), WRAP)
            }, WRAP, MATCH)
            gap(3)
            put(iconButton(Glyph.SETTINGS, "全局设置", ::openSettings), 42, MATCH)
        }
    }

    override fun createScreen(): View = with(ui) {
        val account = ChipAccount.rewards(context)
        val inset = metrics.gutter
        val gapSize = if (metrics.compact) 10 else 16
        val available = metrics.width - inset * 2
        val bayWidth = if (metrics.wide) (available - gapSize) / 2 else available
        val rest = LoungeStore.remainingMillis(context)
        restLabel = null
        column().apply {
            put(brandBar(inset, chipAmount(account.balance)), MATCH, if (metrics.compact) 54 else 70)
            rule(LobbyPalette.ink)
            if (rest > 0) {
                put(text("游戏休息中 · ${countdown(rest)}", 13f, LobbyPalette.red, bold = true).apply {
                    pad(inset)
                    restLabel = this
                }, MATCH, 30)
            }
            val body = if (metrics.wide) row() else column()
            body.apply {
                pad(inset, gapSize)
                val key = roomKey(account, bayWidth)
                val note = conciergeNote(account)
                val guide = when (page) {
                    ResortPage.HOME, ResortPage.MAP -> directory(account)
                    ResortPage.LIFT -> floorPanel(account.owned(Reward.SUITE) > 0) { selectPage(ResortPage.ROOM) }
                    ResortPage.INDEX -> column().apply {
                        put(label("POCKET RESORT  /  DIRECTORY", 11f, LobbyPalette.red))
                        gap(5)
                        put(text("全馆导览", 26f, bold = true))
                        gap(14)
                        put(venueIndex(Venue.entries))
                    }
                    ResortPage.ROOM -> roomMenu(account)
                }
                if (metrics.wide) {
                    flex(bodyScroll(column().apply {
                        put(key)
                        gap(12)
                        put(note)
                    }))
                    gap(gapSize)
                    flex(bodyScroll(guide))
                } else {
                    if (page == ResortPage.HOME || page == ResortPage.ROOM) {
                        put(key)
                        gap(18)
                    }
                    put(guide)
                    if (page == ResortPage.HOME || page == ResortPage.ROOM) {
                        gap(18)
                        put(note)
                    }
                }
            }
            flex(if (metrics.wide) body else bodyScroll(body))
            put(navigation(page, ::selectPage), MATCH, if (metrics.compact) 48 else 58)
        }
    }

    private fun roomMenu(account: ChipSnapshot) = with(ui) {
        column().apply {
            put(label("客房服务  /  IN-ROOM SERVICES", 11f, LobbyPalette.red))
            put(shortcut("会员中心") { visit(ClubActivity::class.java) }, MATCH, 52)
            gap(10)
            rule(LobbyPalette.ink)
            put(shortcut("我的饮品") { openDrinks() }, MATCH, 56)
            rule()
            put(shortcut("贵宾礼遇") { visit(RewardsActivity::class.java) }, MATCH, 56)
            rule()
            if (account.hasCat) {
                put(shortcut("小满的窗台") { visit(CatRoomActivity::class.java) }, MATCH, 56)
                rule()
            }
            put(shortcut("度假酒廊") { visit(LoungeActivity::class.java) }, MATCH, 56)
            rule()
        }
    }

    private fun conciergeNote(account: ChipSnapshot): View = with(ui) {
        val draw = account.lottery.nextPendingDraw
        val message = when {
            draw != null -> {
                val time = java.text.SimpleDateFormat("HH:mm", java.util.Locale.CHINA).format(java.util.Date(draw))
                "您的彩票将在 $time 开奖，票根已存放在彩票柜台。"
            }
            account.owned(Reward.SUITE) > 0 -> "总统套房已为您留好。点房卡，送一杯「天鹅绒落日」上楼吧。"
            account.hasCat -> "小满喜欢在窗台看海。去它的窗台翻翻今天的手记吧。"
            else -> "欢迎入住。轻触房卡，免费点一杯「岛屿来信」吧。"
        }
        column().apply {
            put(label("前台留言  /  FRONT DESK", 10f, LobbyPalette.red))
            gap(5)
            put(text(message, 13f, LobbyPalette.muted, lines = 3))
        }
    }

    private fun roomKey(account: ChipSnapshot, widthDp: Int): View = with(ui) {
        val suite = account.owned(Reward.SUITE) > 0
        val room = if (suite) "总统套房" else "海湾客房"
        val number = if (suite) "2801" else "0808"
        column().apply {
            if (page == ResortPage.HOME) {
                put(FrameLayout(context).apply {
                    press({ selectPage(ResortPage.MAP) }, "打开度假村地图")
                    addView(BayView(context, town = true), FrameLayout.LayoutParams(MATCH, MATCH))
                    addView(text("探索地图   ↗", 13f, SLATE, true, gravity = Gravity.CENTER).apply {
                        setBackgroundColor(SIGNAL)
                    }, FrameLayout.LayoutParams(dp(98), dp(34), Gravity.BOTTOM or Gravity.END))
                }, MATCH, widthDp * 62 / 100)
            } else {
                put(BayView(context), MATCH, widthDp * 184 / 360)
                press({ roomService(room, number) }, "$room $number，客房送饮", fill = SLATE, light = true)
            }
            put(row().apply {
                if (page == ResortPage.HOME) {
                    press({ roomService(room, number) }, "$room $number，客房送饮", fill = SLATE, light = true)
                }
                pad(14)
                put(column().apply {
                    gravity = Gravity.CENTER_VERTICAL
                    put(label("ROOM", 9f, 0xffffbd65.toInt()))
                    put(text(number, 20f, LobbyPalette.card, bold = true, mono = true))
                }, 62, MATCH)
                put(View(context).apply { setBackgroundColor(LobbyPalette.muted) }, 1, 31)
                gap(12)
                flex(text(room, 17f, LobbyPalette.card, bold = true))
                put(text("客房送饮", 13f, 0xffffbd65.toInt(), bold = true), WRAP, MATCH)
                put(icon(Glyph.NEXT, 0xffffbd65.toInt(), 18), 19, MATCH)
            }, MATCH, if (metrics.compact) 53 else 64)
        }
    }

    private fun directory(account: ChipSnapshot): View = with(ui) {
        val count = ResortRoom.entries.count { it.table }
        column().apply {
            put(row().apply {
                flex(text("大堂指南", 19f, bold = true))
                put(label("LOBBY  /  01F", 11f, LobbyPalette.red), WRAP)
            }, MATCH, 29)
            gap(10)
            put(row().apply {
                press({ visit(CasinoActivity::class.java) }, "娱乐场，$count 款游戏", LobbyPalette.red, light = true)
                pad(15)
                flex(column().apply {
                    gravity = Gravity.CENTER_VERTICAL
                    put(label("CASINO  /  $count", 11f, LobbyPalette.card))
                    gap(3)
                    put(text("娱乐场", 27f, LobbyPalette.card, bold = true))
                })
                put(art(R.drawable.lobby_casino), if (metrics.narrow) 108 else 134, MATCH)
                put(icon(Glyph.NEXT, LobbyPalette.card, 24), 24, MATCH)
            }, MATCH, if (metrics.compact) 76 else 96)
            gap(10)
            put(row().apply {
                flex(service(Venue.BAR, R.drawable.lobby_bar))
                gap(8)
                flex(service(Venue.TICKET, R.drawable.lobby_ticket))
                gap(8)
                flex(service(Venue.CLUB, R.drawable.lobby_gift))
            }, MATCH, if (metrics.compact) 96 else 116)
            gap(14)
            rule(LobbyPalette.ink)
            put(row().apply {
                flex(shortcut("我的饮品") { openDrinks() })
                if (account.hasCat) {
                    put(View(context).apply { setBackgroundColor(LobbyPalette.line) }, 1, 20)
                    flex(shortcut("小满的窗台") { visit(CatRoomActivity::class.java) })
                }
            }, MATCH, 48)
            gap(18)
            put(label("扩建工程  /  UNDER CONSTRUCTION", 11f, LobbyPalette.muted))
            gap(10)
            put(venueIndex(Venue.entries.filter { it.target == null }))
        }
    }

    private fun art(resource: Int) = ImageView(this).apply {
        setImageResource(resource)
        drawable.isFilterBitmap = false
        scaleType = ImageView.ScaleType.FIT_CENTER
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    private fun service(venue: Venue, resource: Int) = with(ui) {
        column().apply {
            press({ visit(requireNotNull(venue.target)) }, venue.title, LobbyPalette.card, LobbyPalette.ink, 1)
            gravity = Gravity.CENTER
            put(art(resource), 58, if (metrics.compact) 35 else 44)
            gap(6)
            put(text(venue.title, 15f, bold = true), WRAP)
            gap(3)
            put(label(venue.english, 10f), WRAP)
        }
    }

    private fun shortcut(title: String, action: () -> Unit) = with(ui) {
        row().apply {
            press(action, title)
            pad(9)
            flex(text(title, 14f, bold = true))
            put(icon(Glyph.NEXT, size = 18), 20, MATCH)
        }
    }

    private fun visit(target: Class<*>) = startActivity(Intent(this, target))
}

internal fun ResortActivity.openDrinks() = startActivity(Intent(this, LoungeActivity::class.java)
    .putExtra(OPEN_COLLECTION, true))

internal fun ResortActivity.roomService(room: String, number: String) {
    val drinks = listOf(LoungeMenu.ISLAND, LoungeMenu.FOREST, LoungeMenu.VELVET)
    var choice = drinks.first()
    MaterialAlertDialogBuilder(this)
        .setTitle("$room $number · 免费送饮")
        .setSingleChoiceItems(drinks.map { it.title }.toTypedArray(), 0) { _, index ->
            choice = drinks[index]
        }
        .setNegativeButton("取消", null)
        .setPositiveButton("送到房间") { _, _ ->
            if (LoungeStore.order(this, choice) != null) {
                Toast.makeText(this, "${choice.title} 已送达 $number", Toast.LENGTH_SHORT).show()
                openDrinks()
            } else {
                Toast.makeText(this, "送饮未成功，请重试", Toast.LENGTH_SHORT).show()
            }
        }
        .show()
}

internal class BayView(context: android.content.Context, private val town: Boolean = false) : ImageView(context) {
    init {
        setImageResource(if (town) R.drawable.resort_town else R.drawable.lobby_bay)
        drawable.isFilterBitmap = town
        scaleType = if (town) ScaleType.MATRIX else ScaleType.FIT_XY
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (town) {
            val scale = w / TOWN_WIDTH
            imageMatrix = android.graphics.Matrix().apply {
                setScale(scale, scale)
                postTranslate(0f, -125f * scale)
            }
        }
    }
}
