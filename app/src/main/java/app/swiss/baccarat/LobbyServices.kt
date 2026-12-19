package app.swiss.baccarat

import android.content.Context
import android.content.Intent
import android.widget.Toast
import com.google.android.material.dialog.MaterialAlertDialogBuilder

internal class GuestRoom(account: ChipSnapshot) {
    val suite = account.owned(Reward.SUITE) > 0
    val title = if (suite) "总统套房" else "海湾客房"
    val number = if (suite) "2801" else "0808"
}

internal fun Context.guestName() =
    getSharedPreferences("club_profile", Context.MODE_PRIVATE).getString("guest", null) ?: "海湾旅客"

internal fun Context.lastTable(): ResortRoom? {
    val last = getSharedPreferences("resort_settings", Context.MODE_PRIVATE).getString("last_table", null)
    return ResortRoom.entries.firstOrNull { it.table && it.name == last }
}

internal fun ResortActivity.openTickets() =
    startActivity(Intent(this, LotteryActivity::class.java).putExtra(OPEN_TICKETS, true))

internal enum class DeskLink { TICKETS, CASINO, ROOM }
internal data class DeskNotice(val text: String, val destination: DeskLink)

internal fun deskNotice(account: ChipSnapshot, last: ResortRoom?): DeskNotice {
    val ledger = account.lottery
    val ticket = ledger.tickets.filter { it.slot !in ledger.results }.minByOrNull { it.drawAt }
    return when {
        ticket != null -> DeskNotice("${ticket.pick.game.title} · 北京时间 ${LotteryRules.time(ticket.drawAt)} 开奖", DeskLink.TICKETS)
        account.scratch.any { !it.complete } -> DeskNotice("有一张即开票等你继续刮开", DeskLink.TICKETS)
        last != null && last.table -> DeskNotice("上次游玩 · ${last.title}", DeskLink.CASINO)
        else -> DeskNotice("欢迎入住，点一杯免费饮品吧", DeskLink.ROOM)
    }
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

internal class BayView(context: Context) : android.widget.ImageView(context) {
    init {
        setImageResource(R.drawable.lobby_bay)
        drawable.isFilterBitmap = false
        scaleType = ScaleType.FIT_XY
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
    }
}
