package app.swiss.baccarat

import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.TextView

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
    private var floor = HotelFloor.LOBBY
    private var directory = false
    private var signs = true
    private lateinit var room: GuestRoom
    private lateinit var profile: ClubProfile
    private val openFloors get() = HotelFloor.available(room.suite)
    private val wide get() = metrics.wide || metrics.width > 720 && metrics.height < 840

    override fun onCreate(savedInstanceState: Bundle?) {
        floor = HotelFloor.entries.firstOrNull { it.name == savedInstanceState?.getString("floor") } ?: HotelFloor.LOBBY
        directory = savedInstanceState?.getBoolean("directory") ?: false
        signs = savedInstanceState?.getBoolean("signs", true) ?: true
        super.onCreate(savedInstanceState)
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            onBackInvokedDispatcher.registerOnBackInvokedCallback(
                android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT, ::back)
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString("floor", floor.name)
        outState.putBoolean("directory", directory)
        outState.putBoolean("signs", signs)
        super.onSaveInstanceState(outState)
    }

    @Deprecated("Legacy Android navigation")
    override fun onBackPressed() = back()

    private fun back() {
        when {
            directory -> go(floor)
            floor != HotelFloor.LOBBY -> go(HotelFloor.LOBBY)
            else -> finish()
        }
    }

    private fun go(next: HotelFloor) {
        directory = false
        floor = next
        refresh()
    }

    private fun lift() {
        directory = true
        refresh()
    }

    private fun visit(target: Class<*>) = startActivity(Intent(this, target))
    private fun service() = roomService(room.title, room.number)

    private fun enter(zone: Zone) {
        when (zone.action) {
            HotelAction.LIFT -> lift()
            HotelAction.FRONT -> visit(ClubActivity::class.java)
            HotelAction.SHOP -> visit(RewardsActivity::class.java)
            HotelAction.SERVICE -> service()
            HotelAction.CASINO -> go(HotelFloor.CASINO)
            HotelAction.LOUNGE -> go(HotelFloor.LOUNGE)
            HotelAction.WALLET -> openTickets()
            HotelAction.DRAW -> visit(LotteryActivity::class.java)
            HotelAction.SCRATCH -> startActivity(Intent(this, LotteryActivity::class.java).putExtra(OPEN_SCRATCH, true))
            HotelAction.MENU -> visit(LoungeActivity::class.java)
            HotelAction.MIX -> startActivity(Intent(this, LoungeActivity::class.java).putExtra(OPEN_MIXER, true))
            HotelAction.DRINKS -> openDrinks()
            HotelAction.COLLECTION -> startActivity(Intent(this, ClubActivity::class.java).putExtra(OPEN_PURCHASES, true))
            HotelAction.ROOM, HotelAction.SUITE -> roomMenu()
            else -> {
                val tables = tableSections.getValue(zone.action)
                ResortDialog(this).setTitle(zone.title)
                    .setItems(tables.map { "${it.title}    /    ${it.english}" }.toTypedArray()) { _, i ->
                        playTable(tables[i])
                    }.setNegativeButton("返回", null)
                    .setPositiveButton("全部游戏") { _, _ -> visit(CasinoActivity::class.java) }.show()
            }
        }
    }

    private fun roomMenu() {
        val actions = mutableListOf<Pair<String, () -> Unit>>(
            "免费客房送饮" to ::service, "我的饮品" to ::openDrinks,
            "我的票夹" to ::openTickets, "会员中心" to { visit(ClubActivity::class.java) }
        )
        if (profile.account.hasCat) actions.add("${preferences.catName}的窗台" to { visit(CatRoomActivity::class.java) })
        ResortDialog(this).setTitle("${room.title}  ${room.number}")
            .setItems(actions.map { it.first }.toTypedArray()) { _, i -> actions[i].second() }
            .setNegativeButton("关闭", null).show()
    }

    override fun createScreen(): View = with(ui) {
        val account = ChipAccount.rewards(context)
        profile = ClubProfile(account, LoungeStore.records(context))
        room = GuestRoom(account)
        if (floor !in openFloors) floor = openFloors.last()
        val rest = LoungeStore.remainingMillis(context)
        val short = metrics.height < 655
        val head = if (short) 52 else 62
        val foot = if (short) 53 else 64
        val remaining = metrics.height - head - foot - if (rest > 0) 30 else 0
        restLabel = null
        column().apply {
            setBackgroundColor(PAPER)
            put(brand(), MATCH, head)
            if (rest > 0) {
                put(text("游戏休息中 · ${countdown(rest)}", 13f, LobbyPalette.red, true).apply {
                    pad(metrics.gutter)
                    restLabel = this
                }, MATCH, 30)
            }
            if (directory) {
                flex(bodyScroll(building()))
            } else if (wide) {
                flex(row().apply {
                    setBackgroundColor(SLATE)
                    val size = minOf((remaining * 384 / 352), metrics.width - 265).coerceAtLeast(200)
                    put(scene(), size, WRAP)
                    flex(bodyScroll(column().apply {
                        setBackgroundColor(PAPER)
                        put(heading(), MATCH, 54)
                        put(concierge())
                        put(quickLinks())
                    }))
                })
            } else {
                val width = minOf(metrics.width, ((remaining - 150) * 384 / 352).coerceAtLeast(315))
                val mapHeight = width * 352 / 384
                val titleHeight = if (short) 44 else 54
                flex(bodyScroll(column().apply {
                    gravity = Gravity.CENTER_HORIZONTAL
                    put(heading(), MATCH, titleHeight)
                    put(row().apply {
                        setBackgroundColor(SLATE)
                        gravity = Gravity.CENTER
                        put(scene(), width.coerceAtMost(metrics.width))
                    })
                    put(concierge().apply {
                        minimumHeight = dp((remaining - mapHeight - titleHeight - 94).coerceIn(75, 152))
                    })
                    put(quickLinks())
                }))
            }
            put(stops(), MATCH, foot)
        }
    }

    private fun scene() = FloorScene(this, ui, floor, preferences.motion, signs, ::enter)

    private fun brand() = with(ui) {
        row().apply {
            pad(if (metrics.narrow) 9 else 14)
            setBackgroundColor(PAPER)
            put(ImageView(context).apply {
                setImageResource(R.drawable.ic_resort_foreground)
                setBackgroundColor(LobbyPalette.red)
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            }, 34, 34)
            gap(9)
            flex(column().apply {
                gravity = Gravity.CENTER_VERTICAL
                put(text("口袋度假村", if (metrics.narrow) 17f else 20f, SLATE, true))
                put(label("POCKET RESORT", 9f, SLATE))
            })
            val chips = chipAmount(profile.account.balance)
            put(column().apply {
                gravity = Gravity.CENTER_VERTICAL or Gravity.END
                minimumWidth = dp(70)
                press({ visit(ClubActivity::class.java) }, "会员中心，$chips 筹码")
                put(text("${profile.tier.title}会员  ›", 11f, LobbyPalette.red, true, gravity = Gravity.END))
                put(text(chips, if (chips.length > 9) 11f else 16f, SLATE, true, true, Gravity.END), WRAP)
            }, WRAP, MATCH)
            put(iconButton(Glyph.SETTINGS, "全局设置", ::openSettings), 42, MATCH)
        }
    }

    private fun heading() = with(ui) {
        row().apply {
            pad(12)
            setBackgroundColor(SLATE)
            put(text(floor.code, 23f, SIGNAL, true, true), WRAP)
            gap(10)
            flex(column().apply {
                gravity = Gravity.CENTER_VERTICAL
                put(text(floor.title, 16f, PAPER, true))
                put(label(floor.english, 9f, SIGNAL))
            })
            put(text(if (signs) "隐藏标记" else "显示标记", 12f, PAPER, true, gravity = Gravity.CENTER).apply {
                press({ signs = !signs; refresh() }, if (signs) "隐藏标记" else "显示标记", light = true)
            }, 62, MATCH)
            gap(4)
            put(text("楼层总览", 13f, SLATE, true, gravity = Gravity.CENTER).apply {
                press(::lift, "全馆楼层", SIGNAL)
            }, 75, 36)
        }
    }

    private fun concierge() = with(ui) {
        val notice = deskNotice(profile.account, lastTable())
        val (caption, message, action) = when (floor) {
            HotelFloor.LOBBY -> Triple("前台  /  CONCIERGE", if (notice.destination == DeskLink.ROOM) "欢迎入住，${guestName()}。送杯饮品到 ${room.number} 吗？" else notice.text) {
                when (notice.destination) {
                    DeskLink.ROOM -> service()
                    DeskLink.CASINO -> go(HotelFloor.CASINO)
                    DeskLink.TICKETS -> openTickets()
                }
            }
            HotelFloor.TICKETS -> Triple("彩票柜台  /  TICKETS", if (notice.destination == DeskLink.TICKETS) notice.text
                else "你的票夹里有 ${profile.tickets} 张票。点这里查看票根。", ::openTickets)
            HotelFloor.CASINO -> Triple("领台  /  CASINO", lastTable()?.let { "上次玩的是${it.title}，要回到选桌台吗？" }
                ?: "点桌区直接选游戏，或到选桌台浏览全部 12 款。") { visit(CasinoActivity::class.java) }
            HotelFloor.LOUNGE -> Triple("调酒师  /  BAR", "今晚想喝点什么？试试招牌的「岛屿来信」。") {
                visit(LoungeActivity::class.java)
            }
            else -> Triple("客房管家  /  ROOM ${room.number}", "欢迎回房，${guestName()}。今晚的送饮由酒店招待。", ::service)
        }
        row().apply {
            press(action, "前台留言，$message", PAPER)
            pad(14, if (metrics.height < 620) 8 else 12)
            put(ImageView(context).apply {
                setImageResource(R.drawable.hotel_staff)
                drawable.isFilterBitmap = false
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            }, 43, 59)
            gap(12)
            flex(column().apply {
                put(label(caption, 10f, LobbyPalette.red))
                gap(5)
                put(text(message, 15f, SLATE, true, lines = 3))
            }, WRAP)
            put(icon(Glyph.NEXT, SLATE, 18), 22, 44)
        }
    }

    private fun quickLinks() = with(ui) {
        val compact = metrics.height < 625 && !wide
        column().apply {
            rule(0xffd6cab0.toInt())
            put(row().apply {
                fun link(name: String, art: Int, onTap: () -> Unit) {
                    flex(column().apply {
                        press(onTap, name)
                        gravity = Gravity.CENTER
                        if (!compact) {
                            put(ImageView(context).apply {
                                setImageResource(art)
                                drawable.isFilterBitmap = false
                                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                            }, 51, 34)
                            gap(5)
                        }
                        put(text(name, if (metrics.narrow || wide) 13f else 14f, SLATE, true, gravity = Gravity.CENTER))
                    })
                }
                fun split() = put(View(context).apply { setBackgroundColor(0xffd6cab0.toInt()) }, 1, if (compact) 20 else 34)
                when (floor) {
                    HotelFloor.CASINO -> link("全部游戏", R.drawable.lobby_casino) { visit(CasinoActivity::class.java) }
                    HotelFloor.TICKETS -> link("我的票夹", R.drawable.lobby_ticket, ::openTickets)
                    else -> link("会员卡", R.drawable.hotel_card) { visit(ClubActivity::class.java) }
                }
                split()
                if (profile.account.hasCat) link("${preferences.catName}的窗台", Reward.CAT.art) { visit(CatRoomActivity::class.java) }
                else link("我的饮品", R.drawable.lobby_bar, ::openDrinks)
                split()
                link("客房 ${room.number}", R.drawable.hotel_key, ::roomMenu)
            }, MATCH, if (compact) 49 else 87)
        }
    }

    private fun stops() = with(ui) {
        row().apply {
            setBackgroundColor(SLATE)
            for (stop in openFloors) {
                val active = !directory && floor == stop
                val color = if (active) SLATE else PAPER
                flex(column().apply {
                    gravity = Gravity.CENTER
                    press({ go(stop) }, "${stop.code} ${stop.title}", if (active) SIGNAL else SLATE, light = !active)
                    isSelected = active
                    put(text(stop.code, 16f, if (active) SLATE else SIGNAL, true, true), WRAP)
                    gap(2)
                    put(text(when(stop) {
                        HotelFloor.LOBBY -> "大堂"
                        HotelFloor.LOUNGE -> "酒廊"
                        HotelFloor.TICKETS -> "彩票"
                        HotelFloor.CASINO -> "娱乐场"
                        else -> "客房"
                    }, 13f, color, true), WRAP)
                })
            }
        }
    }

    private fun building() = with(ui) {
        column().apply {
            setBackgroundColor(SLATE)
            pad(metrics.gutter, 10)
            put(row().apply {
                put(icon(Glyph.BACK, PAPER, 21).apply { press({ go(floor) }, "返回楼层") }, 44, MATCH)
                flex(text("全馆楼层", 21f, PAPER, true))
                put(label("ELEVATOR  /  ${floor.code}", 11f, SIGNAL), WRAP)
            }, MATCH, 50)
            for (level in openFloors.reversed()) {
                if (level == HotelFloor.CASINO) {
                    for (site in Venue.entries.filter { it.target == null }.sortedByDescending { it.floorNumber }) {
                        put(row().apply {
                            pad(10)
                            isEnabled = false
                            contentDescription = "${site.title}，施工中"
                            put(label(site.floorLabel, 15f, LobbyPalette.line), 56)
                            flex(text(site.title, 14f, LobbyPalette.line, true))
                            put(label("///  施工中", 12f, SIGNAL), WRAP)
                        }, MATCH, 38)
                        rule(0xff444764.toInt())
                    }
                }
                put(row().apply {
                    val active = level == floor
                    val color = if (active) SLATE else PAPER
                    press({ go(level) }, "${level.title}，${level.code}", if (active) SIGNAL else 0xff333651.toInt(), light = !active)
                    gap(10)
                    put(label(level.code, 20f, color), 55)
                    flex(column().apply {
                        gravity = Gravity.CENTER_VERTICAL
                        put(text(level.title, 16f, color, true))
                        put(label(level.english, 9f, color))
                    })
                    put(ImageView(context).apply {
                        setImageResource(level.art)
                        drawable.isFilterBitmap = false
                        scaleType = ImageView.ScaleType.CENTER_CROP
                        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                    }, if (metrics.narrow) 89 else 115, MATCH)
                }, MATCH, 66)
                gap(4)
            }
        }
    }
}
