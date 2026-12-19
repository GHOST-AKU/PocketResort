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
    private fun updateProfile() {
        refresh()
        refreshCat()
    }

    private fun rename() {
        val input = android.widget.EditText(this).apply {
            setSingleLine()
            hint = "留空恢复默认名「小满」"
            filters = arrayOf(android.text.InputFilter.LengthFilter(10))
            setText(preferences.catName)
            selectAll()
        }
        ResortDialog(this).setTitle("给猫咪取名").setView(input)
            .setNegativeButton("取消", null)
            .setPositiveButton("保存") { _, _ ->
                preferences.catName = input.text.toString()
                updateProfile()
            }.show()
        input.requestFocus()
    }

    override fun onResume() {
        super.onResume()
        if (root.childCount > 0) refresh()
    }

    override fun createScreen(): View = with(ui) {
        val wallet = ChipAccount.rewards(context)
        val log = wallet.cat
        val last = log.last
        val quiet = !preferences.showCat
        val still = !allowCatMotion(this@CatRoomActivity)
        val short = metrics.short
        val landscape = metrics.width > metrics.height
        val name = preferences.catName
        val tip = when {
            quiet -> "已隐藏猫咪。可在右上角设置中重新开启。"
            still -> "动效暂停中，仍可改名和更换外观。"
            else -> "轻触摸头，沿背轻抚，长按抱起。"
        }
        val details = column().apply {
            pad(metrics.gutter, if (short) 6 else 12)
            put(row().apply {
                flex(text(name, 22f, bold = true), WRAP)
                put(textButton("改名", ::rename), 64, MATCH)
            }, MATCH, 44)
            val response = text(tip, 13f, LobbyPalette.muted, lines = 3).apply {
                accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
            }
            put(response)
            if (!quiet && !still) {
                for (group in CatPlay.entries.chunked(if (landscape && metrics.width < 880) 2 else 3)) {
                    gap(7)
                    put(row().apply {
                        group.forEachIndexed { index, play ->
                            if (index > 0) gap(6)
                            flex(button(play.title, null, small = true) {
                                catLayer?.play(play)
                                response.text = name + play.response
                            })
                        }
                    }, MATCH, 44)
                }
            }
            gap(14)
            rule(LobbyPalette.ink)
            gap(10)
            put(label("毛色   /   COAT", 11f, LobbyPalette.red))
            gap(6)
            put(row().apply {
                for (coat in CatCoat.entries) {
                    if (coat.ordinal > 0) gap(5)
                    val chosen = preferences.coat == coat
                    flex(button(coat.title, null, prominent = chosen, small = true) {
                        if (!chosen) {
                            preferences.coat = coat
                            updateProfile()
                        }
                    }.apply { isSelected = chosen })
                }
            }, MATCH, 44)
            gap(14)
            rule(LobbyPalette.ink)
            gap(10)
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
                put(view, MATCH, minOf((metrics.width*1.03f).toInt(), ((metrics.height-62)*.49f).toInt()))
                rule(LobbyPalette.ink)
                flex(bodyScroll(details))
            }
        }
    }
}
