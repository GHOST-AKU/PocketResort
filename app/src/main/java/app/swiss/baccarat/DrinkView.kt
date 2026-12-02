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
import androidx.core.graphics.ColorUtils
import kotlin.math.min

internal class DrinkGlass(context: Context, private val recipe: DrinkRecipe) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val cup = Path()
    var fillFraction = 1f
        set(value) {
            field = value
            invalidate()
        }
    private val shape = when (recipe.cup) {
        DrinkCup.HIGHBALL -> GlassShape(25f, -41f, 22f, 34f, -25f)
        DrinkCup.TUMBLER -> GlassShape(36f, -19f, 31f, 35f, -10f)
        DrinkCup.COUPE -> GlassShape(36f, -30f, 5f, 9f, -20f, stem = true)
        DrinkCup.FLUTE -> GlassShape(17f, -43f, 7f, 10f, -30f, stem = true)
        DrinkCup.WINE -> GlassShape(27f, -36f, 7f, 11f, -15f, stem = true)
        DrinkCup.MUG -> GlassShape(29f, -30f, 27f, 35f, -19f)
        DrinkCup.MARTINI -> GlassShape(38f, -33f, 1.5f, 11f, -20f, stem = true)
    }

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
        if (recipe.cup == DrinkCup.MUG) {
            paint.color = 0xff9c5c3c.toInt()
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 5f
            canvas.drawRoundRect(20f, -20f, 46f, 17f, 12f, 12f, paint)
            paint.style = Paint.Style.FILL
        }

        cup.reset()
        val (rim, top, foot, bottom, drinkTop) = shape
        cup.moveTo(-rim, top)
        cup.lineTo(rim, top)
        if (recipe.cup == DrinkCup.WINE) {
            cup.cubicTo(42f, -16f, 32f, bottom, foot, bottom)
            cup.lineTo(-foot, bottom)
            cup.cubicTo(-32f, bottom, -42f, -16f, -rim, top)
        } else {
            cup.lineTo(foot, bottom)
            cup.lineTo(-foot, bottom)
        }
        cup.close()
        paint.color = Palette.card
        canvas.drawPath(cup, paint)
        canvas.save()
        canvas.clipPath(cup)
        val baseTone = recipe.base.tone
        val tone = recipe.mixer.base?.let { ColorUtils.blendARGB(baseTone, it.tone, .34f) } ?: baseTone
        paint.color = if (recipe.flavor == DrinkFlavor.PLAIN) tone else ColorUtils.blendARGB(tone, recipe.flavor.tone, .28f)
        val surface = bottom + (drinkTop - bottom) * fillFraction
        canvas.drawRect(-46f, surface, 46f, bottom, paint)
        if (fillFraction > .18f) {
            drawIce(canvas, surface)
            drawEffect(canvas, surface, bottom)
        }
        canvas.restore()
        paint.color = Palette.ink
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2f
        canvas.drawPath(cup, paint)
        paint.style = Paint.Style.FILL
        if (shape.stem) {
            canvas.drawRect(-1.5f, bottom, 1.5f, 38f, paint)
            canvas.drawRoundRect(-19f, 37f, 19f, 40f, 1f, 1f, paint)
        }
        drawGarnish(canvas, rim, top)
        canvas.restore()
    }

    private fun drawIce(canvas: Canvas, y: Float) {
        paint.color = 0xbafffff6.toInt()
        when (recipe.ice) {
            DrinkIce.NONE -> Unit
            DrinkIce.CUBES -> repeat(3) { i ->
                val x = -15f + i * 12
                val top = y + 4 + i % 2 * 6
                canvas.drawRoundRect(x, top, x + 8, top + 8, 1f, 1f, paint)
            }
            DrinkIce.LARGE -> {
                canvas.save()
                canvas.rotate(-12f, 0f, y + 12)
                canvas.drawRoundRect(-10f, y + 2, 10f, y + 22, 3f, 3f, paint)
                canvas.restore()
            }
            DrinkIce.CRUSHED -> repeat(14) { i ->
                val x = -23f + i % 7 * 7.4f
                val top = y + (i / 7) * 5 + i % 3
                canvas.drawRect(x, top, x + 3, top + 3, paint)
            }
        }
    }

    private fun drawEffect(canvas: Canvas, y: Float, bottom: Float) {
        when (recipe.effect) {
            DrinkEffect.NONE -> Unit
            DrinkEffect.SPARKLE -> {
                paint.color = 0xbbffffef.toInt()
                repeat(8) { i ->
                    canvas.drawCircle(-20f + i % 4 * 13, y + 7 + i % 5 * 6, if (i % 2 == 0) 2f else 1f, paint)
                }
            }
            DrinkEffect.BLOOM, DrinkEffect.DIGITALIS -> {
                paint.color = if (recipe.effect == DrinkEffect.BLOOM) 0xccbd557c.toInt() else 0xcc593b77.toInt()
                repeat(5) { i -> canvas.drawCircle(-10f + i * 5, y + 10 + (i % 2) * 3, 2.4f, paint) }
            }
            DrinkEffect.AURORA -> {
                paint.color = 0x90665aaf.toInt()
                canvas.drawRect(-45f, y + (bottom - y) * .34f, 45f, bottom, paint)
                paint.color = 0x906fc3ad.toInt()
                canvas.drawRect(-45f, y + (bottom - y) * .65f, 45f, bottom, paint)
            }
            DrinkEffect.FOAM -> {
                paint.color = 0xfffbf0d9.toInt()
                canvas.drawRect(-45f, y - 1, 45f, y + 6, paint)
                repeat(12) { i -> canvas.drawCircle(-40f + i * 7, y - 1, 3.5f, paint) }
            }
        }
    }

    private fun drawGarnish(canvas: Canvas, rim: Float, top: Float) {
        when (recipe.garnish) {
            DrinkGarnish.NONE -> Unit
            DrinkGarnish.RIM -> {
                paint.color = 0xffe9d8b8.toInt()
                repeat(13) { i -> canvas.drawCircle(-rim + i * rim / 6f, top, 1.5f, paint) }
            }
            DrinkGarnish.MINT -> {
                paint.color = 0xff48795a.toInt()
                canvas.drawOval(rim - 15, top - 11, rim - 4, top + 1, paint)
                canvas.drawOval(rim - 9, top - 9, rim + 4, top - 1, paint)
            }
            DrinkGarnish.CHERRY, DrinkGarnish.OLIVE -> {
                paint.color = 0xff865744.toInt()
                canvas.drawRect(rim - 9, top - 11, rim - 7, top - 2, paint)
                paint.color = if (recipe.garnish == DrinkGarnish.CHERRY) Palette.red else 0xff71854d.toInt()
                canvas.drawCircle(rim - 8, top - 1, 4.5f, paint)
            }
            else -> {
                paint.color = when (recipe.garnish) {
                    DrinkGarnish.LIME -> 0xff9bb454.toInt()
                    DrinkGarnish.ORANGE -> 0xffe89445.toInt()
                    else -> 0xffe8bf4d.toInt()
                }
                canvas.drawArc(rim - 15, top - 10, rim + 5, top + 10, 180f, 180f, true, paint)
                paint.color = 0xaffffbe9.toInt()
                canvas.drawArc(rim - 12, top - 7, rim + 2, top + 7, 180f, 180f, true, paint)
            }
        }
    }

    private data class GlassShape(
        val rim: Float,
        val top: Float,
        val foot: Float,
        val bottom: Float,
        val liquid: Float,
        val stem: Boolean = false,
    )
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
