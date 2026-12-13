package app.swiss.baccarat

import android.graphics.*
import androidx.core.graphics.ColorUtils
import kotlin.math.*

internal const val INK = 0xff092326.toInt()
internal const val GOLD = 0xffe7be79.toInt()
internal const val PEARL = 0xfffff4d8.toInt()
internal const val LIT = 0xdfffffff.toInt()
internal const val GLOW = 0x7fffffff
internal const val GLINT = 0x37ffffff
internal const val SHADE = 0x42060f18

internal fun mix(a: Int, b: Int, t: Float) = ColorUtils.blendARGB(a, b, t.coerceIn(0f,1f))
internal val DrinkRecipe.tone: Int get() {
    val body = mixer.base?.let { mix(base.tone, it.tone, mixerDose.toFloat()/total) } ?: base.tone
    if (mixer == DrinkMixer.COFFEE) return 0xff582015.toInt()
    return mix(body, flavor.tone, if (flavorDose == 0) 0f else
        (flavorDose * 2.5f / total).coerceIn(.12f,.75f))
}

internal class BarArt(val c: Canvas) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeJoin = Paint.Join.ROUND; strokeCap = Paint.Cap.ROUND }
    private fun brush(col: Int, line: Float = 0f, shader: Shader? = null): Paint {
        p.shader = shader
        p.color = col
        p.style = if (line == 0f) Paint.Style.FILL else Paint.Style.STROKE
        p.strokeWidth = line
        return p
    }
    fun path(path: Path, color: Int, stroke: Float = 0f) = c.drawPath(path, brush(color,stroke))
    fun metal(path: Path, x: Float, y: Float, x2: Float, y2: Float, vararg tones: Int) =
        c.drawPath(path,brush(Color.WHITE,shader = LinearGradient(x,y,x2,y2,tones,null,Shader.TileMode.CLAMP)))
    fun oval(x: Float,y: Float,rx: Float,ry: Float,col: Int,sw: Float = 0f) =
        c.drawOval(x-rx,y-ry,x+rx,y+ry,brush(col,sw))
    fun line(x: Float,y: Float,x2: Float,y2: Float,col: Int,w: Float=1f) =
        c.drawLine(x,y,x2,y2,brush(col,w))
    fun box(x: Float,y: Float,x2: Float,y2: Float,r: Float,col: Int,sw: Float=0f) =
        c.drawRoundRect(x,y,x2,y2,r,r,brush(col,sw))
    fun aura(x: Float, y: Float, radius: Float, col: Int) =
        c.drawCircle(x,y,radius,brush(Color.WHITE,shader = RadialGradient(x,y,radius,col,col and 0xffffff,Shader.TileMode.CLAMP)))
    fun sparkle(x: Float, y: Float, r: Float) {
        aura(x,y,r*1.6f,0x66ffcf80)
        path(Path().apply {
            moveTo(x-r,y); quadTo(x,y,x,y-r*1.6f); quadTo(x,y,x+r,y)
            quadTo(x,y,x,y+r*1.6f); quadTo(x,y,x-r,y)
        },PEARL)
    }
    fun place(x: Float,y: Float,scale: Float=1f,angle: Float=0f, draw: BarArt.()->Unit) {
        c.save()
        c.translate(x,y)
        c.scale(scale,scale)
        c.rotate(angle)
        draw()
        c.restore()
    }

    // A coastal skyline drawn in a 260-unit high night window.
    fun terrace(w: Float) {
        val sky = Path().apply { addRect(-w,0f,w,260f,Path.Direction.CW) }
        metal(sky,0f,0f,0f,260f,0xff051719.toInt(),0xff0c3538.toInt(),0xff23605c.toInt(),INK,0xff041518.toInt())
        aura(0f,139f,146f,0x557cbe9d)
        repeat(58) {
            val x = ((it*271%107)/53f - 1f)*w
            val y = 5f+it*97%141
            oval(x,y,.52f,.52f,0x94ffde99.toInt())
        }
        for (r in listOf(104f,109f,117f)) oval(0f,142f,r,r,0x75fbd494,.55f)
        for (i in 0..72) {
            val a = Math.PI*i/72
            val x=cos(a).toFloat()
            val y=-sin(a).toFloat()
            val d=if (i%6==0) 117 else 112
            line(x*109,142+y*109,x*d,142+y*d,0xafebc487.toInt(),.55f)
        }
        sparkle(0f,33f,4f)
        val moonX = min(w*.73f,134f)
        aura(-moonX,68f,37f,0x7bffbe60)
        oval(-moonX,68f,13f,13f,0xffffe5ac.toInt())
        for (i in -w.toInt()/8-1..w.toInt()/8) {
            val x=i*8f
            val y=163f-abs(i*79%25)-if(abs(i)%9==3) 17 else 0
            box(x,y,x+8.5f,166f,0f,0xff0b3034.toInt())
            if(abs(i)%9==3) line(x+4,y,x+4,y-11,INK)
            repeat(4) { j ->
                if(y+j*6<159 && (i+j)%3!=0) line(x+2,y+j*6+3,x+3,y+j*6+3,0xb5ffd087.toInt(),1.3f)
            }
            line(x,174f+abs(i*29%20),x+11,174f+abs(i*29%20),0x45f9cf98,.7f)
        }
        line(-w,166f,w,166f,0x9cffd393.toInt(),.6f)
        // Brass bottle shelves frame the view on larger screens.
        for (side in listOf(-1,1)) {
            c.save()
            c.scale(side.toFloat(),1f)
            val start = max(131f,w*.67f)
            if (start < w) {
                box(start,0f,w,208f,0f,0xff071e21.toInt())
                line(start,0f,start,205f,GOLD,1.3f)
                line(start+4,0f,start+4,205f,GOLD,.45f)
                for (y in listOf(64f,126f,188f)) {
                    for (i in 0..((w-start)/24f).toInt()) {
                        val x = start+18+i*24
                        aura(x,y-9,41f,0x51ff9b36)
                        place(x,y-24,.35f+abs(i*19+y.toInt())%9*.012f) {
                            bottle(DrinkBase.entries[(abs(i*3+y.toInt()+side))%DrinkBase.entries.size],false)
                        }
                    }
                    line(start,y,w,y,GOLD,1.4f)
                }
            }
            c.restore()
        }
        box(-w,202f,w,260f,0f,0xff0a1f21.toInt())
        line(-w,202f,w,202f,GOLD,1f)
        line(-w,206f,w,206f,0x60ffdf91,.65f)
        oval(0f,219f,108f,21f,0x6e000000)
        oval(0f,218f,91f,18f,0xff143638.toInt())
        oval(0f,218f,91f,18f,GOLD,1f)
        oval(0f,218f,85f,16f,0x88ffddac.toInt(),.5f)
        sparkle(89f,93f,3.5f)
        sparkle(-93f,115f,2f)
    }

    fun citrus(tone: Int) {
        oval(0f,0f,38f,38f,mix(tone,INK,.25f))
        oval(0f,0f,36f,36f,tone)
        oval(0f,0f,33f,33f,PEARL)
        repeat(10) {
            c.rotate(36f)
            path(Path().apply {
                moveTo(4f,0f); lineTo(29f,-8f); quadTo(34f,0f,29f,8f); close()
            },mix(tone,Color.WHITE,(it%3)*.11f))
            line(11f,0f,25f,3f,GLOW,1.25f)
        }
        oval(0f,0f,3f,3f,PEARL)
    }
    fun leaves() {
        for (i in -1..1) place(0f,35f,if(i==0) 1f else .8f,i*46f) {
            val leaf=Path().apply { moveTo(0f,0f); cubicTo(-33f,-27f,-17f,-54f,0f,-74f); cubicTo(25f,-47f,24f,-22f,0f,0f) }
            metal(leaf,0f,0f,0f,-72f,0xff075842.toInt(),0xff9bcf4d.toInt())
            line(0f,0f,0f,-69f,0xffbada75.toInt(),1.4f)
            for(j in 1..4) for (s in listOf(-1,1)) line(0f,-j*11f,s*12f,-j*11f-11,0x78dbf99d,1.3f)
        }
    }
    fun garnish(g: DrinkGarnish) {
        when(g) {
            DrinkGarnish.NONE -> line(-19f,0f,19f,0f,GOLD,3f)
            DrinkGarnish.LEMON -> citrus(0xffffc323.toInt())
            DrinkGarnish.LIME -> citrus(0xff9cce39.toInt())
            DrinkGarnish.MINT -> leaves()
            DrinkGarnish.ORANGE -> {
                val twist=Path().apply {
                    moveTo(-38f,22f); cubicTo(-62f,-31f,60f,15f,34f,-35f)
                    lineTo(42f,-14f); cubicTo(48f,25f,-33f,-4f,-28f,34f); close()
                }
                path(twist,0xffffac22.toInt(),6f)
                metal(twist,-30f,0f,34f,0f,0xffc74409.toInt(),0xffffda54.toInt(),0xfffa6404.toInt())
                path(Path().apply { moveTo(-36f,27f); cubicTo(-37f,8f,-11f,20f,-4f,33f) },0xffed640c.toInt(),8f)
            }
            DrinkGarnish.OLIVE, DrinkGarnish.CHERRY -> {
                line(-42f,37f,36f,-44f,GOLD,3f)
                oval(36f,-44f,6f,6f,PEARL,2f)
                val olive=g==DrinkGarnish.OLIVE
                for (i in listOf(1,-1)) place(i*14f,-i*14f,1f,38f) {
                    oval(0f,0f,19f,21f,if(olive) 0xff596319.toInt() else 0xff8b092f.toInt())
                    oval(-2f,-3f,16f,17f,if(olive) 0xff9bab3e.toInt() else 0xffeb1746.toInt())
                    oval(-9f,-8f,4f,7f,GLOW)
                    if(olive) oval(4f,-11f,6f,4f,0xffc43915.toInt())
                }
            }
            DrinkGarnish.RIM -> repeat(45) { oval(it*1.7f-38f,sin(it.toFloat())*5f,2f,3f,PEARL) }
            DrinkGarnish.BEANS -> repeat(3) {
                c.rotate(120f)
                oval(0f,-19f,12f,17f,0xff3b160c.toInt())
                line(-2f,-32f,2f,-7f,0xffa65b36.toInt(),2f)
            }
            DrinkGarnish.PETALS -> {
                repeat(6) { c.rotate(60f); oval(0f,-19f,12f,20f,0xdfff719c.toInt()); line(0f,-6f,0f,-25f,PEARL,1.4f) }
                oval(0f,0f,8f,8f,GOLD)
            }
        }
    }

    fun bottle(base: DrinkBase, label: Boolean=true) {
        val w=if(base.ordinal%3==0) 23f else 19f
        val tint=base.tone
        val shoulder=if(base.ordinal%2==0) -13f else -27f
        val shape=Path().apply {
            moveTo(-7f,-48f); lineTo(-7f,-31f); quadTo(-7f,shoulder,-w,-12f)
            lineTo(-w,39f); quadTo(-w,46f,0f,46f); quadTo(w,46f,w,39f); lineTo(w,-12f)
            quadTo(7f,shoulder,7f,-31f); lineTo(7f,-48f); close()
        }
        metal(shape,-w,0f,w,0f,INK,mix(tint,INK,.18f),mix(tint,INK,.75f),tint,INK)
        path(shape,0x99fff3cc.toInt(),1.3f)
        box(-8f,-49f,8f,-40f,1f,GOLD)
        line(-w+4,-10f,-w+4,38f,GLOW,2f)
        if(label) {
            box(-w+2,0f,w-2,29f,1f,PEARL)
            oval(0f,11f,8f,8f,mix(tint,INK,.46f))
            sparkle(0f,11f,3f)
            line(-10f,23f,10f,23f,INK,1f)
        }
    }
}
