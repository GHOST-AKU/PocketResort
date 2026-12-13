package app.swiss.baccarat

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.view.Gravity
import android.view.View
import kotlin.math.roundToInt

internal class CatWindow(context: Context) : View(context) {
    private val bay = BitmapFactory.decodeResource(resources, R.drawable.cat_harbour)
    private val paint = Paint().apply { isFilterBitmap = false }
    private val source = Rect()
    private val target = Rect()
    val pixel get() = height / 192f
    val sill get() = pixel * 159
    val balcony get() = pixel * 126

    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }

    override fun onDraw(canvas: Canvas) {
        if (height < 1) return
        val half = (width / pixel / 2).roundToInt().coerceIn(1, bay.width / 2)
        source.set(bay.width / 2 - half, 0, bay.width / 2 + half, bay.height)
        target.set(0, 0, width, height)
        canvas.drawBitmap(bay, source, target, paint)
    }
}

internal class CatRoomActivity : ResortActivity() {
    override fun createScreen(): View = with(ui) {
        val wallet = ChipAccount.rewards(context)
        val log = wallet.cat
        val last = log.last
        val quiet = !preferences.showCat
        val still = !allowCatMotion(this@CatRoomActivity)
        val short = metrics.short
        val landscape = metrics.width > metrics.height
        val tip = when {
            quiet -> "已隐藏小满，可在右上角的全局设置中开启。"
            still -> "小满在安静地陪你。已按动效设置暂停动画。"
            short -> "轻抚它，或按住再抱起。"
            else -> "摸摸额头，沿着背轻抚，或按住把它抱到栏杆上。"
        }
        val details = column().apply {
            pad(metrics.gutter, if (short) 6 else 16)
            put(row().apply {
                flex(text("小满", 24f, bold = true), WRAP)
                if (!quiet && !still) put(button("唤它过来", null, small = true) { catLayer?.callCat() }, 105, 41)
            }, MATCH, 44)
            gap(if (short) 2 else 8)
            put(text(tip, 13f, LobbyPalette.muted, lines = 4))
            gap(if (short) 8 else 18)
            rule(LobbyPalette.ink)
            gap(if (short) 7 else 16)
            put(label("窗台手记   /   FIELD NOTES", 10f, LobbyPalette.red))
            gap(6)
            put(text(last?.corner?.story ?: "第一天就挑中了看得见海的窗台。现在，晚霞和沙发都归它。", 15f,
                lines = 5))
            gap(10)
            val note = when {
                log.pending > 0 -> "等你回大厅入账   +${chipAmount(log.pending)}"
                last != null -> "${last.corner.label}捡到 ${last.chips} 筹码   ·   已入账"
                else -> "偶尔，它会把捡到的筹码叼回大厅。"
            }
            put(text(note, 12f, LobbyPalette.muted, lines = 3))
            gap(4)
        }
        column().apply {
            put(header("海湾窗台", "THE BAY WINDOW"), MATCH, if (short) 49 else 62)
            rule(LobbyPalette.ink)
            val view = CatWindow(context)
            if (landscape) {
                flex(row().apply {
                    flex(view)
                    rule(LobbyPalette.ink)
                    put(bodyScroll(details), (metrics.width*.31f).roundToInt().coerceIn(213, 360), MATCH)
                })
            } else {
                put(view, MATCH, minOf((metrics.width*1.03f).toInt(), ((metrics.height-62)*.59f).toInt()))
                rule(LobbyPalette.ink)
                flex(bodyScroll(details))
            }
        }
    }
}
