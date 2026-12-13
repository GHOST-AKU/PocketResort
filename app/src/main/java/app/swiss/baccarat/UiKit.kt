package app.swiss.baccarat

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.os.Build
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import app.swiss.baccarat.table.Palette
import com.google.android.material.R as MaterialR
import com.google.android.material.button.MaterialButton
import com.google.android.material.color.MaterialColors
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.roundToInt

internal const val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
internal const val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT

internal data class Metrics(val width: Int, val height: Int, val wide: Boolean) {
    val compact = height < 480
    val short = height < 335
    val narrow = width < 365
    val gutter = when {
        short -> 12
        wide -> 24
        narrow -> 12
        else -> 16
    }
}

internal val Outcome.color: Int
    get() = when (this) {
        Outcome.PLAYER -> Palette.blue
        Outcome.BANKER -> Palette.red
        Outcome.TIE -> Palette.green
    }

private val integerFormat = NumberFormat.getIntegerInstance(Locale.US)
internal fun count(value: Int): String = integerFormat.format(value)
internal fun amount(cents: Long): String = chipAmount(cents)
internal fun signedAmount(cents: Long): String = if (cents > 0) "+${amount(cents)}" else amount(cents)
internal fun index(number: Int) = number.toString().padStart(2, '0')

internal class UiKit(val context: Context) {
    private val density = context.resources.displayMetrics.density
    private val ink = MaterialColors.getColor(context, MaterialR.attr.colorOnSurface, LobbyPalette.ink)
    private val muted = MaterialColors.getColor(context, MaterialR.attr.colorOnSurfaceVariant, LobbyPalette.muted)
    private val divider = MaterialColors.getColor(context, R.attr.resortDividerColor, LobbyPalette.line)

    fun dp(value: Int) = if (value < 0) value else (value * density).roundToInt()

    fun column() = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
    fun row() = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setBaselineAligned(false)
    }

    fun text(
        content: String,
        size: Float,
        color: Int = ink,
        bold: Boolean = false,
        mono: Boolean = false,
        gravity: Int = Gravity.START,
        lines: Int = 1,
        spacing: Float = 0f,
    ) = TextView(context).apply {
        text = content
        textSize = size
        setTextColor(color)
        typeface = Typeface.create(if (mono) "monospace" else "sans-serif", if (bold) Typeface.BOLD else Typeface.NORMAL)
        this.gravity = gravity or Gravity.CENTER_VERTICAL
        includeFontPadding = false
        maxLines = lines
        ellipsize = TextUtils.TruncateAt.END
        letterSpacing = spacing
    }

    fun label(content: String, size: Float = 10f, color: Int = muted) =
        text(content, size, color, bold = true, mono = true, spacing = 0.05f)

    fun View.pad(horizontal: Int, vertical: Int = 0) =
        setPadding(dp(horizontal), dp(vertical), dp(horizontal), dp(vertical))

    fun LinearLayout.put(child: View, width: Int = MATCH, height: Int = WRAP) =
        addView(child, LinearLayout.LayoutParams(dp(width), dp(height)))

    fun LinearLayout.flex(child: View, crossSize: Int = MATCH, weight: Float = 1f) {
        val params = if (orientation == LinearLayout.HORIZONTAL) {
            LinearLayout.LayoutParams(0, dp(crossSize), weight)
        } else {
            LinearLayout.LayoutParams(dp(crossSize), 0, weight)
        }
        addView(child, params)
    }

    fun LinearLayout.gap(size: Int) {
        if (orientation == LinearLayout.HORIZONTAL) put(View(context), size, 1)
        else put(View(context), 1, size)
    }

    fun LinearLayout.rule(color: Int = divider) {
        val line = View(context).apply { setBackgroundColor(color) }
        if (orientation == LinearLayout.HORIZONTAL) put(line, 1, MATCH)
        else put(line, MATCH, 1)
    }

    fun bodyScroll(content: View) = ScrollView(context).apply {
        isFillViewport = true
        isVerticalScrollBarEnabled = false
        overScrollMode = View.OVER_SCROLL_IF_CONTENT_SCROLLS
        addView(content, android.widget.FrameLayout.LayoutParams(MATCH, WRAP))
    }

    private fun shape(fill: Int, border: Int, stroke: Int, radius: Int = 0) = GradientDrawable().apply {
        setColor(fill)
        cornerRadius = dp(radius).toFloat()
        if (stroke > 0) setStroke(dp(stroke), border)
    }

    fun View.press(
        action: (() -> Unit)?,
        description: String? = null,
        fill: Int = Color.TRANSPARENT,
        border: Int = divider,
        stroke: Int = 0,
        radius: Int = 0,
        light: Boolean = false,
    ) {
        background = RippleDrawable(
            ColorStateList.valueOf(if (light) 0x3affffff else 0x26000000),
            shape(fill, border, stroke, radius),
            shape(Color.WHITE, border, 0, radius),
        )
        setOnClickListener(if (action == null) null else View.OnClickListener { action() })
        isClickable = action != null
        isFocusable = action != null
        isEnabled = action != null
        if (description != null) contentDescription = description
        if (action != null && Build.VERSION.SDK_INT >= 28 && description != null) {
            isScreenReaderFocusable = true
        }
    }

    fun icon(glyph: Glyph, color: Int = ink, size: Int = 20): View = FrameLayout(context).apply {
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
        addView(ImageView(context).apply {
            setImageResource(glyph.drawable)
            imageTintList = ColorStateList.valueOf(color)
            scaleType = ImageView.ScaleType.FIT_CENTER
        }, FrameLayout.LayoutParams(dp(size), dp(size), Gravity.CENTER))
    }

    fun iconButton(glyph: Glyph, label: String, action: (() -> Unit)?): MaterialButton =
        actionButton("", label, glyph, R.attr.resortTextButtonStyle, 14f, 0, 22, action)

    fun backMark(label: String, action: () -> Unit): MaterialButton =
        actionButton("", label, Glyph.BACK, R.attr.resortFilledButtonStyle, 14f, 0, 18, action).apply {
            cornerRadius = 0
            insetTop = 0
            insetBottom = 0
        }

    fun wordmark(title: String, english: String, metrics: Metrics): View = column().apply {
        gravity = Gravity.CENTER_VERTICAL
        val titleHeight = if (metrics.short) 29 else 37
        val titleSize = when {
            metrics.wide && !metrics.short -> 31
            metrics.wide -> 24
            metrics.narrow -> 23
            else -> 28
        }
        put(wordmarkLine(title, titleSize, titleHeight), WRAP, titleHeight)
        put(wordmarkLine(english, if (metrics.wide) 11 else 9, 14, .07f), WRAP, 14)
    }

    private fun wordmarkLine(content: String, size: Int, height: Int, spacing: Float = 0f) =
        text(content, size.toFloat(), bold = true, spacing = spacing).apply {
            val maximum = minOf(size, (height * .84f).toInt())
            setTextSize(TypedValue.COMPLEX_UNIT_DIP, maximum.toFloat())
            if (Build.VERSION.SDK_INT >= 26) {
                setAutoSizeTextTypeUniformWithConfiguration(8, maximum, 1, TypedValue.COMPLEX_UNIT_DIP)
            }
        }

    fun textButton(label: String, action: (() -> Unit)?): MaterialButton =
        actionButton(label, label, null, R.attr.resortTextButtonStyle, 14f, 8, 0, action)

    fun choice(label: String, description: String, selected: Boolean, action: (() -> Unit)?): MaterialButton =
        actionButton(label, description, null,
            if (selected) R.attr.resortFilledButtonStyle else R.attr.resortOutlineButtonStyle,
            14f, 3, 0, action).apply {
            isSelected = selected
            typeface = Typeface.create("monospace", Typeface.BOLD)
        }

    fun button(
        label: String,
        glyph: Glyph?,
        prominent: Boolean = false,
        small: Boolean = false,
        action: (() -> Unit)?,
    ): MaterialButton = actionButton(label, label, glyph,
        if (prominent) R.attr.resortFilledButtonStyle else R.attr.resortOutlineButtonStyle,
        if (prominent) 16f else if (small) 13f else 14f,
        if (small) 7 else 12, if (small) 15 else 19, action)

    private fun actionButton(
        label: String,
        description: String,
        glyph: Glyph?,
        style: Int,
        size: Float,
        padding: Int,
        glyphSize: Int,
        action: (() -> Unit)?,
    ) = MaterialButton(context, null, style).apply {
        minWidth = 0
        minimumWidth = 0
        minHeight = 0
        minimumHeight = 0
        setPaddingRelative(dp(padding), 0, dp(padding), 0)
        setAllCaps(false)
        text = label
        textSize = size
        maxLines = 1
        ellipsize = TextUtils.TruncateAt.END
        gravity = Gravity.CENTER
        iconGravity = MaterialButton.ICON_GRAVITY_TEXT_START
        iconPadding = if (label.isEmpty()) 0 else dp(4)
        if (glyph != null) {
            setIconResource(glyph.drawable)
            iconSize = dp(glyphSize)
        }
        contentDescription = description
        setOnClickListener(if (action == null) null else View.OnClickListener { action() })
        isEnabled = action != null
    }
}
