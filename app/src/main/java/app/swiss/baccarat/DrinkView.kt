package app.swiss.baccarat

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView
import kotlin.math.min

internal class DrinkGlass(context: Context, private val recipe: DrinkRecipe) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val cup = Path()

    init {
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    override fun onDraw(canvas: Canvas) {
        val scale = min(width / 112f, height / 111f)
        if (scale <= 0) return
        canvas.save()
        canvas.translate(width / 2f, height / 2f)
        canvas.scale(scale, scale)
        paint.color = Palette.line
        canvas.drawOval(-39f, 40f, 39f, 46f, paint)
        cup.reset()
        when (recipe.cup) {
            DrinkCup.HIGHBALL -> outline(-25f, -41f, 25f, -22f, 34f)
            DrinkCup.TUMBLER -> outline(-36f, -19f, 36f, -31f, 35f)
            DrinkCup.COUPE -> outline(-36f, -30f, 36f, -5f, 9f)
        }
        paint.color = Palette.card
        canvas.drawPath(cup, paint)
        canvas.save()
        canvas.clipPath(cup)
        val drinkTop = if (recipe.cup == DrinkCup.TUMBLER) -10f else if (recipe.cup == DrinkCup.COUPE) -20f else -25f
        paint.color = recipe.base.tone
        canvas.drawRect(-36f, drinkTop, 36f, 36f, paint)
        paint.color = Palette.card
        for (i in 0..2) {
            canvas.drawRect(-16f + i * 12, drinkTop + 5 + (i % 2) * 7, -9f + i * 12, drinkTop + 12 + (i % 2) * 7, paint)
        }
        if (recipe.effect == DrinkEffect.SPARKLE) {
            paint.color = 0xafffffff.toInt()
            canvas.drawCircle(-8f, drinkTop + 21f, 3.5f, paint)
            canvas.drawCircle(5f, drinkTop + 18f, 2.2f, paint)
        }
        canvas.restore()
        paint.color = Palette.ink
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2f
        canvas.drawPath(cup, paint)
        paint.style = Paint.Style.FILL
        if (recipe.cup == DrinkCup.COUPE) {
            canvas.drawRect(-1.5f, 9f, 1.5f, 34f, paint)
            canvas.drawRect(-18f, 34f, 18f, 36f, paint)
        }
        if (recipe.flavor != DrinkFlavor.PLAIN) {
            paint.color = recipe.flavor.tone
            canvas.drawRect(17f, drinkTop - 12f, 28f, drinkTop - 1f, paint)
        }
        if (recipe.effect in listOf(DrinkEffect.BLOOM, DrinkEffect.DIGITALIS)) {
            paint.color = if (recipe.effect == DrinkEffect.BLOOM) 0xffc36b86.toInt() else 0xff593b77.toInt()
            canvas.drawRect(-24f, drinkTop - 8f, -18f, drinkTop + 1f, paint)
            canvas.drawRect(-28f, drinkTop - 5f, -14f, drinkTop - 1f, paint)
        }
        canvas.restore()
    }

    private fun outline(left: Float, top: Float, right: Float, lowerLeft: Float, bottom: Float) {
        cup.moveTo(left, top)
        cup.lineTo(right, top)
        cup.lineTo(-lowerLeft, bottom)
        cup.lineTo(lowerLeft, bottom)
        cup.close()
    }
}

internal fun showDrinkNotice(host: FrameLayout, label: String) {
    host.findViewWithTag<View>("lounge_notice")?.let(host::removeView)
    val units = UiKit(host.context)
    val notice = TextView(host.context).apply {
        tag = "lounge_notice"
        text = "桌边赠饮 · $label"
        textSize = 12f
        setTextColor(Palette.ink)
        gravity = Gravity.CENTER
        setPadding(units.dp(9), units.dp(6), units.dp(9), units.dp(6))
        background = GradientDrawable().apply {
            setColor(Palette.card)
            setStroke(units.dp(1), Palette.line)
            cornerRadius = units.dp(5).toFloat()
        }
        accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
    }
    host.addView(notice, FrameLayout.LayoutParams(WRAP, WRAP, Gravity.TOP or Gravity.END).apply {
        topMargin = units.dp(47)
        marginEnd = units.dp(8)
    })
    host.postDelayed({ host.removeView(notice) }, 2_800)
}
