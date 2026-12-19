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
    private var page = ResortPage.HOME
    private var lift = false
    private val offsets = mutableMapOf<ResortPage, Int>()
    private var scroll: android.widget.ScrollView? = null

    override fun onCreate(savedInstanceState: android.os.Bundle?) {
        page = ResortPage.entries.firstOrNull { it.name == savedInstanceState?.getString("page") } ?: ResortPage.HOME
        lift = savedInstanceState?.getBoolean("lift") ?: false
        offsets[page] = savedInstanceState?.getInt("y") ?: 0
        super.onCreate(savedInstanceState)
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            onBackInvokedDispatcher.registerOnBackInvokedCallback(
                android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT, ::back)
        }
    }

    override fun onSaveInstanceState(outState: android.os.Bundle) {
        outState.putString("page", page.name)
        outState.putBoolean("lift", lift)
        outState.putInt("y", scroll?.scrollY ?: 0)
        super.onSaveInstanceState(outState)
    }

    @Deprecated("Legacy Android navigation")
    override fun onBackPressed() = back()

    private fun back() {
        when {
            page == ResortPage.FLOORS && lift -> setLift(false)
            page != ResortPage.HOME -> selectPage(ResortPage.HOME)
            else -> finish()
        }
    }

    private fun setLift(value: Boolean) {
        lift = value
        scroll = null
        offsets[ResortPage.FLOORS] = 0
        refresh()
    }

    private fun selectPage(next: ResortPage) {
        when (next) {
            ResortPage.MAP -> return visit(BayMapActivity::class.java)
            ResortPage.MEMBER -> return visit(ClubActivity::class.java)
            else -> Unit
        }
        if (page == next) {
            scroll?.smoothScrollTo(0, 0)
            return
        }
        offsets[page] = scroll?.scrollY ?: 0
        scroll = null
        page = next
        if (page == ResortPage.FLOORS) {
            lift = false
            offsets[page] = 0
        }
        refresh()
    }

    private fun brandBar(inset: Int, profile: ClubProfile): View = with(ui) {
        val balance = chipAmount(profile.account.balance)
        row().apply {
            pad(inset)
            put(ImageView(context).apply {
                setBackgroundColor(LobbyPalette.red)
                setImageResource(R.drawable.ic_resort_foreground)
                scaleType = ImageView.ScaleType.FIT_CENTER
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            }, if (metrics.height < 620) 36 else 44, if (metrics.height < 620) 36 else 44)
            gap(if (metrics.narrow) 7 else 11)
            flex(column().apply {
                gravity = Gravity.CENTER_VERTICAL
                put(text("口袋度假村", if (metrics.narrow || metrics.compact) 20f else 26f, bold = true))
                gap(2)
                put(label("POCKET RESORT", if (metrics.compact) 8f else 10f, LobbyPalette.ink))
            })
            gap(7)
            put(column().apply {
                gravity = Gravity.CENTER_VERTICAL or Gravity.END
                minimumWidth = dp(62)
                press({ visit(ClubActivity::class.java) }, "会员中心，$balance 筹码")
                put(text("${profile.tier.title}会员  ›", 11f, LobbyPalette.red, bold = true, gravity = Gravity.END))
                gap(2)
                put(text(balance, if (balance.length > 10) 11f else if (metrics.narrow) 14f else 17f,
                    LobbyPalette.ink, bold = true, mono = true, gravity = Gravity.END), WRAP)
            }, WRAP, MATCH)
            gap(3)
            put(iconButton(Glyph.SETTINGS, "全局设置", ::openSettings), 42, MATCH)
        }
    }

    override fun createScreen(): View = with(ui) {
        val account = ChipAccount.rewards(context)
        val profile = ClubProfile(account, LoungeStore.records(context))
        val room = GuestRoom(account)
        val rest = LoungeStore.remainingMillis(context)
        val inset = metrics.gutter
        val gapSize = if (metrics.height < 690) 8 else 12
        val available = metrics.width - inset * 2
        val pane = if (metrics.wide) (available - gapSize) / 2 else available
        restLabel = null
        column().apply {
            put(brandBar(inset, profile), MATCH, if (metrics.height < 620) 54 else 64)
            rule(LobbyPalette.ink)
            if (rest > 0) {
                put(text("游戏休息中 · ${countdown(rest)}", 13f, LobbyPalette.red, bold = true).apply {
                    pad(inset)
                    restLabel = this
                }, MATCH, 30)
            }
            val hero = when (page) {
                ResortPage.FLOORS -> floorGuide(room, pane)
                else -> roomKey(room, pane)
            }
            val services = when (page) {
                ResortPage.ROOM -> roomMenu(profile, room)
                ResortPage.FLOORS -> if (metrics.wide || !lift) floorList() else null
                else -> directory(account, room)
            }
            val y = scroll?.scrollY ?: offsets[page] ?: 0
            val right = column().apply {
                if (!metrics.wide) {
                    put(hero)
                    gap(gapSize)
                }
                if (services != null) put(services)
                gap(8)
            }
            val nextScroll = bodyScroll(right)
            scroll = nextScroll
            if (y > 0) nextScroll.post { nextScroll.scrollTo(0, y) }
            flex(row().apply {
                pad(inset, gapSize)
                if (metrics.wide) {
                    flex(bodyScroll(hero))
                    gap(gapSize)
                }
                flex(nextScroll)
            })
            put(navigation(page, ::selectPage), MATCH, if (metrics.height < 620) 48 else 56)
        }
    }

    private fun roomKey(room: GuestRoom, pane: Int) = with(ui) {
        val home = page == ResortPage.HOME
        val height = if (home) (pane * .59f).toInt().coerceAtMost(
            if (metrics.wide) (metrics.height - 185).coerceAtLeast(130)
            else minOf((metrics.height * .30f).toInt(), metrics.height - 395).coerceAtLeast(118)
        ) else pane * 184 / 360
        column().apply {
            if (home) {
                put(FrameLayout(context).apply {
                    press({ selectPage(ResortPage.MAP) }, "打开度假村地图")
                    addView(BayView(context, town = true), FrameLayout.LayoutParams(MATCH, MATCH))
                    addView(text("探索地图   ↗", 13f, SLATE, true, gravity = Gravity.CENTER).apply {
                        setBackgroundColor(SIGNAL)
                    }, FrameLayout.LayoutParams(dp(96), dp(34), Gravity.BOTTOM or Gravity.END))
                }, MATCH, height)
            } else put(BayView(context), MATCH, height)
            put(row().apply {
                setBackgroundColor(SLATE)
                flex(row().apply {
                    press({ if (home) selectPage(ResortPage.ROOM) else selectPage(ResortPage.MEMBER) },
                        "查看${room.title}，${room.number}，${guestName()}", light = true)
                    pad(if (metrics.narrow) 10 else 14)
                    put(column().apply {
                        gravity = Gravity.CENTER_VERTICAL
                        put(label("ROOM", 9f, SIGNAL))
                        put(text(room.number, 19f, LobbyPalette.card, true, true))
                    }, 58, MATCH)
                    flex(column().apply {
                        gravity = Gravity.CENTER_VERTICAL
                        put(text(room.title, 16f, LobbyPalette.card, true))
                        gap(2)
                        put(text(guestName(), 11f, LobbyPalette.card))
                    })
                })
                put(View(context).apply { setBackgroundColor(0xff646579.toInt()) }, 1, 28)
                put(row().apply {
                    press({ roomService(room.title, room.number) }, "${room.title} ${room.number}，客房送饮", light = true)
                    gravity = Gravity.CENTER
                    put(icon(Glyph.DRINK, SIGNAL, 18), 22, MATCH)
                    gap(4)
                    put(text("客房送饮", 13f, SIGNAL, true), WRAP)
                }, if (metrics.narrow) 97 else 112, MATCH)
            }, MATCH, if (metrics.height < 620) 54 else 62)
        }
    }

    private fun directory(account: ChipSnapshot, room: GuestRoom) = with(ui) {
        val compact = metrics.height < 690
        column().apply {
            put(row().apply {
                flex(text("大堂指南", 20f, bold = true))
                put(text("全馆楼层  ↗", 13f, LobbyPalette.red, true, gravity = Gravity.END).apply {
                    press({ selectPage(ResortPage.FLOORS) }, "全馆楼层")
                }, 100, MATCH)
            }, MATCH, if (compact) 34 else 42)
            gap(6)
            val tileHeight = if (compact) 74 else 89
            put(row().apply {
                flex(service(Venue.CASINO, R.drawable.lobby_casino))
                gap(9)
                flex(service(Venue.BAR, R.drawable.lobby_bar))
            }, MATCH, tileHeight)
            gap(9)
            put(row().apply {
                flex(service(Venue.TICKET, R.drawable.lobby_ticket))
                gap(9)
                flex(service(Venue.CLUB, R.drawable.lobby_gift))
            }, MATCH, tileHeight)
            gap(if (compact) 10 else 14)
            rule(LobbyPalette.ink)
            val notice = deskNotice(account, lastTable())
            put(row().apply {
                press({
                    when (notice.destination) {
                        DeskLink.TICKETS -> openTickets()
                        DeskLink.CASINO -> visit(CasinoActivity::class.java)
                        DeskLink.ROOM -> roomService(room.title, room.number)
                    }
                }, "前台留言，${notice.text}")
                put(label("前台留言", 11f, LobbyPalette.red), 64)
                flex(text(notice.text, 13f, LobbyPalette.ink, true, lines = 2))
                put(icon(Glyph.NEXT, size = 18), 21, MATCH)
            }, MATCH, 52)
            rule()
            put(row().apply {
                flex(shortcut("我的饮品") { openDrinks() })
                if (account.hasCat) {
                    flex(shortcut("${preferences.catName}的窗台") { visit(CatRoomActivity::class.java) })
                } else flex(shortcut("我的票夹") { openTickets() })
            }, MATCH, 48)
            rule()
        }
    }

    private fun service(venue: Venue, resource: Int) = with(ui) {
        val primary = venue == Venue.CASINO
        val color = if (primary) LobbyPalette.card else LobbyPalette.ink
        val narrow = metrics.narrow || metrics.wide && metrics.width < 740
        column().apply {
            press({ visit(requireNotNull(venue.target)) }, "${venue.title}，${venue.floorLabel}",
                if (primary) LobbyPalette.red else LobbyPalette.card,
                if (primary) LobbyPalette.red else LobbyPalette.ink, 1, light = primary)
            pad(if (narrow) 9 else 12, 8)
            put(row().apply {
                flex(label("${venue.floorLabel}  /  ${venue.english}", if (narrow) 9f else 10f, color))
                put(icon(Glyph.NEXT, color, 17), 17, MATCH)
            }, MATCH, 19)
            flex(row().apply {
                put(text(venue.title, if (narrow) 15f else 18f, color, true), WRAP)
                gap(5)
                flex(ImageView(context).apply {
                    setImageResource(resource)
                    drawable.isFilterBitmap = false
                    scaleType = ImageView.ScaleType.FIT_CENTER
                    importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                })
            })
        }
    }

    private fun floorGuide(room: GuestRoom, width: Int) = with(ui) {
        column().apply {
            put(row().apply {
                for ((i, title) in listOf("大堂平面", "全馆电梯").withIndex()) {
                    val selected = lift == (i == 1)
                    flex(text(title, 15f, if (selected) LobbyPalette.card else LobbyPalette.ink,
                        true, gravity = Gravity.CENTER).apply {
                        isSelected = selected
                        press({ setLift(i == 1) }, title, if (selected) LobbyPalette.ink else LobbyPalette.card,
                            LobbyPalette.ink, 1, light = selected)
                    })
                }
            }, MATCH, 44)
            if (lift) put(floorPanel(room.suite) { selectPage(ResortPage.ROOM) })
            else put(LobbyPlan(context, ui, { selectPage(ResortPage.MEMBER) }, { visit(RewardsActivity::class.java) },
                { setLift(true) }, { selectPage(ResortPage.MAP) }), MATCH, (width * .71f).toInt())
        }
    }

    private fun floorList() = with(ui) {
        column().apply {
            put(label("开放场馆  /  OPEN", 11f, LobbyPalette.red), MATCH, 32)
            put(venueIndex(Venue.entries.filter { it.target != null }.sortedByDescending { it.floorNumber }))
            gap(12)
            put(label("扩建工程  /  UNDER CONSTRUCTION", 11f), MATCH, 32)
            put(venueIndex(Venue.entries.filter { it.target == null }.sortedByDescending { it.floorNumber }))
        }
    }

    private fun roomMenu(profile: ClubProfile, room: GuestRoom) = with(ui) {
        column().apply {
            put(label("客房服务  /  IN-ROOM SERVICES", 11f, LobbyPalette.red), MATCH, 34)
            rule(LobbyPalette.ink)
            fun item(title: String, action: () -> Unit) {
                put(shortcut(title, action), MATCH, 53)
                rule()
            }
            item("免费送饮") { roomService(room.title, room.number) }
            item("我的饮品 · ${profile.drinkCount} 杯") { openDrinks() }
            item("我的票夹 · ${profile.tickets} 张") { openTickets() }
            if (profile.account.hasCat) item("${preferences.catName}的窗台") { visit(CatRoomActivity::class.java) }
            item("会员中心") { selectPage(ResortPage.MEMBER) }
            item("贵宾礼遇") { visit(RewardsActivity::class.java) }
            item("度假酒廊") { visit(LoungeActivity::class.java) }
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
                postTranslate(0f, (h / 2f - 430f * scale).coerceIn(minOf(0f, h - TOWN_HEIGHT * scale), 0f))
            }
        }
    }
}
