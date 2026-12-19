package app.swiss.baccarat

import android.app.Dialog
import android.content.Context
import android.content.DialogInterface
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView

/** One paper surface with a fixed heading and action bar around a scrollable body. */
internal class ResortDialog(private val host: Context) {
    private var heading = ""
    private var message: CharSequence? = null
    private var content: View? = null
    private var entries: Array<out CharSequence>? = null
    private var select: DialogInterface.OnClickListener? = null
    private data class Action(val label: String, val click: DialogInterface.OnClickListener?)
    private val actions = linkedMapOf<Int, Action>()

    fun setTitle(title: String) = apply { heading = title }
    fun setMessage(value: CharSequence) = apply { message = value }
    fun setView(view: View) = apply { content = view }
    fun setItems(items: Array<out CharSequence>, listener: DialogInterface.OnClickListener?) = apply {
        entries = items
        select = listener
    }
    fun setPositiveButton(title: String, listener: DialogInterface.OnClickListener?) = apply {
        actions[DialogInterface.BUTTON_POSITIVE] = Action(title, listener)
    }
    fun setNegativeButton(title: String, listener: DialogInterface.OnClickListener?) = apply {
        actions[DialogInterface.BUTTON_NEGATIVE] = Action(title, listener)
    }
    fun setNeutralButton(title: String, listener: DialogInterface.OnClickListener?) = apply {
        actions[DialogInterface.BUTTON_NEUTRAL] = Action(title, listener)
    }

    fun create(): Dialog = with(UiKit(host)) {
        val dialog = Dialog(host, android.R.style.Theme_Material_Light_Dialog_NoActionBar)
        dialog.setCanceledOnTouchOutside(true)
        dialog.setTitle(heading)
        val compact = host.resources.configuration.screenHeightDp < 420
        val body = content ?: column().apply {
            pad(19, 14)
            message?.let { value ->
                put(text(value.toString(), 15f, LobbyPalette.ink, lines = Int.MAX_VALUE).apply {
                    setLineSpacing(dp(3).toFloat(), 1f)
                    ellipsize = null
                })
            }
            entries?.forEachIndexed { i, value ->
                if (i > 0) rule(LobbyPalette.grid)
                put(text(value.toString(), 15f, LobbyPalette.ink, lines = 5).apply {
                    minHeight = dp(48)
                    pad(0, 10)
                    select?.let { callback ->
                        press({ dialog.dismiss(); callback.onClick(dialog, i) }, value.toString())
                    }
                })
            }
        }
        if (body is EditText) {
            body.setTextColor(LobbyPalette.ink)
            body.setHintTextColor(LobbyPalette.muted)
            body.backgroundTintList = android.content.res.ColorStateList.valueOf(LobbyPalette.red)
            body.pad(18, 16)
        }
        val sheet = column().apply {
            setBackgroundColor(LobbyPalette.paper)
            put(row().apply {
                pad(18, if (compact) 9 else 16)
                put(View(host).apply { setBackgroundColor(LobbyPalette.red) }, 10, 10)
                gap(10)
                flex(text(heading, if (compact) 19f else 23f, LobbyPalette.ink, true, lines = 2), WRAP)
            })
            rule(LobbyPalette.ink)
            val scroll = if (body is ScrollView) body else bodyScroll(body)
            scroll.isVerticalScrollBarEnabled = true
            addView(scroll, LinearLayout.LayoutParams(MATCH, WRAP, 1f))
            rule(LobbyPalette.ink)
            put(row().apply {
                actions.forEach { (id, action) ->
                    val main = id == DialogInterface.BUTTON_POSITIVE
                    flex(text(action.label, 15f, if (main) Color.WHITE else LobbyPalette.ink,
                        true, gravity = Gravity.CENTER).apply {
                        press({
                            dialog.dismiss()
                            action.click?.onClick(dialog, id)
                        }, action.label, fill = if (main) LobbyPalette.ink else LobbyPalette.panel, light = main)
                    })
                }
            }, MATCH, if (compact) 46 else 52)
        }
        dialog.setContentView(sheet)
        dialog.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setDimAmount(.48f)
            setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
            setLayout(minOf(dp(480), dp(host.resources.configuration.screenWidthDp - 32)), WRAP)
        }
        dialog
    }

    fun show() = create().apply { show() }
}
