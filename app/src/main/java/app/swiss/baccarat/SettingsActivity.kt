package app.swiss.baccarat

import android.content.Intent
import android.view.Gravity
import android.widget.Toast
import android.view.View
import android.widget.LinearLayout
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.materialswitch.MaterialSwitch

internal class SettingsActivity : ResortActivity() {
    override val showsSettingsShortcut = false

    override fun createScreen(): View = with(ui) {
        column().apply {
            put(header("全局设置", "PREFERENCES"), MATCH, if (metrics.short) 48 else 62)
            rule(LobbyPalette.ink)
            val options = panel()
            val records = maintenance()
            if (metrics.wide) {
                flex(bodyScroll(row().apply {
                    gravity = Gravity.TOP
                    pad(metrics.gutter, 15)
                    flex(options)
                    gap(26)
                    flex(records)
                }))
            } else {
                flex(bodyScroll(column().apply {
                    pad(metrics.gutter, 15)
                    expandTableArea(this, options)
                    gap(24)
                    expandTableArea(this, records)
                }))
            }
        }
    }

    private fun panel(): View = with(ui) {
        column().apply {
            put(text("显示与反馈", 18f, bold = true))
            gap(10)
            rule(LobbyPalette.ink)
            expandTableArea(this, toggle("游戏动效", "逐张翻牌、转盘、转轴和骰子动画", preferences.motion) { preferences.motion = it }, 64)
            rule()
            expandTableArea(this, toggle("触感反馈", "下注和操作时使用系统触感", preferences.haptics) { preferences.haptics = it }, 64)
            rule()
            expandTableArea(this, toggle("宽屏双栏", "空间充足时并排显示牌桌和控制区", preferences.twoPanes) {
                preferences.twoPanes = it
            }, 64)
            rule()
            expandTableArea(this, toggle("桌边赠饮", "每局结算后有机会收到酒廊饮品", preferences.tableDrinks) {
                preferences.tableDrinks = it
            }, 64)
            rule()
            expandTableArea(this, toggle("显示小满", "兑换吉祥物后出场。隐藏不影响拾取和入账", preferences.showCat) {
                preferences.showCat = it
            }, 64)
            rule()
            expandTableArea(this, toggle("猫猫动效", "关闭后静止陪伴，保留赠礼文字提示", preferences.catMotion) {
                preferences.catMotion = it
            }, 64)
            rule(LobbyPalette.ink)
        }
    }

    private fun toggle(title: String, detail: String, enabled: Boolean, change: (Boolean) -> Unit): View = with(ui) {
        row().apply {
            flex(column().apply {
                gravity = Gravity.CENTER_VERTICAL
                put(text(title, 15f, bold = true))
                gap(3)
                put(text(detail, 12f, LobbyPalette.muted, lines = 2))
            }, MATCH)
            gap(10)
            put(MaterialSwitch(context).apply {
                contentDescription = title
                isChecked = enabled
                setOnCheckedChangeListener { _, checked -> change(checked) }
            }, 58, MATCH)
        }
    }

    private fun maintenance(): View = with(ui) {
        column().apply {
            put(text("统一筹码账户", 18f, bold = true))
            gap(6)
            expandTableArea(this, text(chipAmount(ChipAccount.balance(context)), 27f, LobbyPalette.red, bold = true, mono = true))
            gap(6)
            expandTableArea(this, text("所有牌桌共享余额。返回大厅清除本桌进度，未结算的下注会退回。", 13f, LobbyPalette.muted, lines = 3))
            gap(11)
            put(button("恢复 10,000 筹码", null, small = true, action = ::confirmReset), MATCH, 44)
            gap(15)
            rule()
            put(row().apply {
                flex(label("口袋度假村  ${getString(R.string.resort_version)}", 10f))
                put(textButton("开源许可", ::openNotices), 85, MATCH)
            }, MATCH, 47)
        }
    }

    private fun confirmReset() {
        MaterialAlertDialogBuilder(this)
            .setTitle("恢复统一筹码账户？")
            .setMessage("将共享余额设为 10,000 筹码，并退出当前牌桌。已兑换的礼遇、票根和饮品会保留。")
            .setNegativeButton("取消", null)
            .setPositiveButton("恢复") { _, _ ->
                if (ChipAccount.reset(this)) {
                    startActivity(Intent(this, MainActivity::class.java)
                        .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP))
                    finish()
                } else {
                    Toast.makeText(this, "无法恢复账户，请重试。", Toast.LENGTH_SHORT).show()
                }
            }
            .show()
    }

    private fun openNotices() {
        val notices = assets.open("licenses/google-material.txt").bufferedReader().use { it.readText() }
        MaterialAlertDialogBuilder(this)
            .setTitle("开源许可")
            .setMessage(notices)
            .setPositiveButton("关闭", null)
            .show()
    }
}
