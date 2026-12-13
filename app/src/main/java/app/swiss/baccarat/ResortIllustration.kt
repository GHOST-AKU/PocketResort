package app.swiss.baccarat

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import android.view.View
import kotlin.math.min

internal enum class ResortArt { CARDS, TWENTY_ONE, WHEEL, SLOTS, DICE, POKER, NUMBERS, TICKET, GLASS }

internal class ResortIllustration(context: Context, private val art: ResortArt) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private val mono = Typeface.create("monospace", Typeface.BOLD)

    init {
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    override fun onDraw(canvas: Canvas) {
        val ground = when (art) {
            ResortArt.CARDS, ResortArt.POKER -> LobbyPalette.red
            ResortArt.TWENTY_ONE, ResortArt.SLOTS -> LobbyPalette.ink
            ResortArt.WHEEL, ResortArt.DICE, ResortArt.NUMBERS, ResortArt.TICKET, ResortArt.GLASS -> LobbyPalette.panel
        }
        canvas.drawColor(ground)
        val size = min(width / 288f, height / 220f)
        if (size <= 0) return

        val rule = if (ground == LobbyPalette.panel) 0x26716a5c else 0x34fffdf8
        paint.strokeWidth = 1f
        paint.color = rule
        val spacing = 20 * size
        val xOffset = (width / 2f) % spacing
        val yOffset = (height / 2f) % spacing
        var x = xOffset
        while (x < width) {
            canvas.drawLine(x, 0f, x, height.toFloat(), paint)
            x += spacing
        }
        var y = yOffset
        while (y < height) {
            canvas.drawLine(0f, y, width.toFloat(), y, paint)
            y += spacing
        }

        canvas.save()
        canvas.translate(width / 2f, height / 2f)
        canvas.scale(size, size)
        when (art) {
            ResortArt.CARDS -> {
                card(canvas, -47f, -5f, -15f, null, false)
                card(canvas, 43f, 6f, 13f, null, false)
            }
            ResortArt.TWENTY_ONE -> {
                card(canvas, -42f, 6f, -13f, "A", false)
                card(canvas, 40f, -6f, 13f, "K", true)
            }
            ResortArt.WHEEL -> wheel(canvas)
            ResortArt.SLOTS -> reels(canvas)
            ResortArt.DICE -> {
                die(canvas, -46f, -14f, -14f, 4, LobbyPalette.ink, LobbyPalette.card)
                die(canvas, 42f, 17f, 13f, 5, LobbyPalette.red, LobbyPalette.card)
            }
            ResortArt.POKER -> {
                card(canvas, -57f, 10f, -18f, "J", true)
                card(canvas, -4f, -8f, -1f, "Q", false)
                card(canvas, 52f, 10f, 15f, "K", false)
            }
            ResortArt.NUMBERS -> numberTile(canvas, false)
            ResortArt.TICKET -> numberTile(canvas, true)
            ResortArt.GLASS -> drink(canvas)
        }
        canvas.restore()
    }

    private fun numberTile(canvas: Canvas, ticket: Boolean) {
        paint.color = LobbyPalette.card
        canvas.drawRoundRect(-88f, -63f, 88f, 64f, 8f, 8f, paint)
        paint.color = LobbyPalette.ink
        canvas.drawRect(-88f, -63f, 88f, -39f, paint)
        paint.color = LobbyPalette.card
        paint.typeface = mono
        paint.textAlign = Paint.Align.CENTER
        paint.textSize = 13f
        canvas.drawText(if (ticket) "DAILY DRAW" else "NUMBER DRAW", 0f, -46f, paint)
        for ((index, number) in listOf("0", "7", "4").withIndex()) {
            val x = -51f + index * 51
            paint.color = if (index == 1) LobbyPalette.red else LobbyPalette.ink
            canvas.drawRoundRect(x - 20f, -21f, x + 20f, 33f, 4f, 4f, paint)
            paint.color = LobbyPalette.card
            paint.textSize = 27f
            canvas.drawText(number, x, 15f, paint)
        }
    }

    private fun drink(canvas: Canvas) {
        val silhouette = android.graphics.Path().apply {
            moveTo(-72f, -52f)
            lineTo(72f, -52f)
            lineTo(9f, 19f)
            lineTo(9f, 58f)
            lineTo(43f, 58f)
            lineTo(43f, 66f)
            lineTo(-43f, 66f)
            lineTo(-43f, 58f)
            lineTo(-9f, 58f)
            lineTo(-9f, 19f)
            close()
        }
        paint.color = LobbyPalette.ink
        canvas.drawPath(silhouette, paint)
        paint.color = LobbyPalette.red
        canvas.drawPath(android.graphics.Path().apply {
            moveTo(-51f, -42f)
            lineTo(51f, -42f)
            lineTo(0f, 11f)
            close()
        }, paint)
        paint.color = LobbyPalette.card
        canvas.drawCircle(-15f, -28f, 5f, paint)
        canvas.drawCircle(8f, -22f, 3f, paint)
    }

    private fun card(canvas: Canvas, x: Float, y: Float, angle: Float, rank: String?, red: Boolean) {
        canvas.save()
        canvas.translate(x, y)
        canvas.rotate(angle)
        paint.style = Paint.Style.FILL
        paint.color = LobbyPalette.ink
        canvas.drawRoundRect(-43f, -62f, 47f, 68f, 4f, 4f, paint)
        paint.color = LobbyPalette.card
        canvas.drawRoundRect(-45f, -65f, 45f, 65f, 4f, 4f, paint)
        paint.style = Paint.Style.STROKE
        paint.color = LobbyPalette.ink
        paint.strokeWidth = 1.2f
        canvas.drawRoundRect(-45f, -65f, 45f, 65f, 4f, 4f, paint)
        paint.style = Paint.Style.FILL
        if (rank == null) {
            paint.color = LobbyPalette.red
            canvas.drawRect(-39f, -59f, 39f, 59f, paint)
            canvas.save()
            canvas.clipRect(-39f, -59f, 39f, 59f)
            paint.color = 0x66fffdf8
            paint.strokeWidth = 0.65f
            for (offset in -145..40 step 8) {
                val o = offset.toFloat()
                canvas.drawLine(o, -59f, o + 117f, 59f, paint)
                canvas.drawLine(o + 117f, -59f, o, 59f, paint)
            }
            canvas.restore()
            diamond(canvas, 0f, 0f, 24f, LobbyPalette.card)
            diamond(canvas, 0f, 0f, 20.5f, LobbyPalette.red)
            diamond(canvas, 0f, 0f, 10f, LobbyPalette.card)
        } else {
            val color = if (red) LobbyPalette.red else LobbyPalette.ink
            paint.color = color
            paint.typeface = mono
            paint.textSize = 21f
            paint.textAlign = Paint.Align.LEFT
            canvas.drawText(rank, -33f, -36f, paint)
            canvas.save()
            canvas.rotate(180f)
            canvas.drawText(rank, -33f, -36f, paint)
            canvas.restore()
            paint.textSize = 49f
            paint.textAlign = Paint.Align.CENTER
            canvas.drawText(if (red) "♦" else "♠", 0f, 16f, paint)
        }
        canvas.restore()
    }

    private fun diamond(canvas: Canvas, x: Float, y: Float, radius: Float, color: Int) {
        path.reset()
        path.moveTo(x, y - radius)
        path.lineTo(x + radius, y)
        path.lineTo(x, y + radius)
        path.lineTo(x - radius, y)
        path.close()
        paint.color = color
        canvas.drawPath(path, paint)
    }

    private fun wheel(canvas: Canvas) {
        paint.style = Paint.Style.FILL
        paint.color = LobbyPalette.ink
        canvas.drawCircle(0f, 0f, 91f, paint)
        paint.color = LobbyPalette.card
        canvas.drawCircle(0f, 0f, 86f, paint)
        val slice = 360f / 37
        for (index in 0..36) {
            paint.color = when {
                index == 0 -> LobbyPalette.green
                index % 2 == 1 -> LobbyPalette.red
                else -> LobbyPalette.ink
            }
            canvas.drawArc(-81f, -81f, 81f, 81f, -90f - slice / 2 + index * slice, slice + 0.1f, true, paint)
        }
        paint.color = LobbyPalette.card
        canvas.drawCircle(0f, 0f, 59f, paint)
        paint.color = LobbyPalette.panel
        canvas.drawCircle(0f, 0f, 54f, paint)
        paint.style = Paint.Style.STROKE
        paint.color = LobbyPalette.ink
        paint.strokeWidth = 1.4f
        canvas.drawCircle(0f, 0f, 38f, paint)
        canvas.drawCircle(0f, 0f, 49f, paint)
        paint.style = Paint.Style.FILL
        diamond(canvas, 0f, 0f, 17f, LobbyPalette.red)
        paint.color = LobbyPalette.card
        canvas.drawCircle(0f, -71f, 3.8f, paint)
    }

    private fun reels(canvas: Canvas) {
        paint.style = Paint.Style.FILL
        paint.color = LobbyPalette.red
        canvas.drawRoundRect(-117f, -61f, 117f, 61f, 5f, 5f, paint)
        paint.color = LobbyPalette.ink
        canvas.drawRoundRect(-109f, -53f, 109f, 53f, 4f, 4f, paint)
        for (center in listOf(-72f, 0f, 72f)) {
            paint.color = LobbyPalette.card
            canvas.drawRoundRect(center - 31, -42f, center + 31, 42f, 3f, 3f, paint)
            paint.color = LobbyPalette.grid
            paint.strokeWidth = 1f
            canvas.drawLine(center - 30, -28f, center + 30, -28f, paint)
            canvas.drawLine(center - 30, 28f, center + 30, 28f, paint)
            paint.color = LobbyPalette.red
            paint.typeface = mono
            paint.textAlign = Paint.Align.CENTER
            paint.textSize = 41f
            canvas.drawText("7", center, 15f, paint)
        }
        paint.color = LobbyPalette.card
        canvas.drawCircle(-16f, 72f, 3f, paint)
        canvas.drawCircle(0f, 72f, 3f, paint)
        canvas.drawCircle(16f, 72f, 3f, paint)
    }

    private fun die(canvas: Canvas, x: Float, y: Float, angle: Float, number: Int, fill: Int, pip: Int) {
        canvas.save()
        canvas.translate(x, y)
        canvas.rotate(angle)
        paint.style = Paint.Style.FILL
        paint.color = 0x34000000
        canvas.drawRoundRect(-43f, -41f, 49f, 51f, 8f, 8f, paint)
        paint.color = fill
        canvas.drawRoundRect(-46f, -46f, 46f, 46f, 8f, 8f, paint)
        paint.color = pip
        for (dx in listOf(-23f, 23f)) for (dy in listOf(-23f, 23f)) canvas.drawCircle(dx, dy, 7f, paint)
        if (number == 5) canvas.drawCircle(0f, 0f, 7f, paint)
        canvas.restore()
    }
}
