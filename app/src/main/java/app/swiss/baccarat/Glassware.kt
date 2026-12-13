package app.swiss.baccarat

import android.graphics.*
import kotlin.math.*

private data class Bowl(val rim: Float, val top: Float, val foot: Float, val bottom: Float, val stem: Boolean=false)
private val bowls = mapOf(
    DrinkCup.TUMBLER to Bowl(73f,80f,62f,216f),
    DrinkCup.HIGHBALL to Bowl(48f,37f,43f,216f),
    DrinkCup.COUPE to Bowl(85f,53f,5f,128f,true),
    DrinkCup.MARTINI to Bowl(88f,41f,4f,137f,true),
    DrinkCup.FLUTE to Bowl(32f,24f,4f,152f,true),
    DrinkCup.WINE to Bowl(56f,40f,6f,155f,true),
    DrinkCup.MUG to Bowl(62f,72f,52f,216f)
)

internal fun BarArt.ice(x: Float, y: Float, size: Float, angle: Float) {
    place(x,y,size/40,angle) {
        val cube=Path().apply { addRoundRect(-20f,-20f,20f,20f,6f,6f,Path.Direction.CW) }
        metal(cube,-16f,-20f,16f,20f,0xcde5fffe.toInt(),GLINT,0x73b3e5dc,0xc7ffffff.toInt())
        path(cube,0x99fffaed.toInt(),.8f)
        path(Path().apply {
            moveTo(-17f,-13f); lineTo(-13f,-18f); lineTo(15f,-17f); lineTo(7f,-11f)
            lineTo(-9f,-10f); lineTo(-14f,9f); close()
        },0x8fffffff.toInt())
        line(15f,-8f,10f,10f,GLINT,2f)
        line(10f,10f,14f,14f,GLOW,1f)
        oval(-5f,5f,1f,1f,GLOW)
    }
}

internal fun BarArt.glass(r: DrinkRecipe, fill: Float=1f, phase: Float=0f, dress: Boolean=true, small: Boolean=false) {
    val (w,t,f,b,stem)=bowls.getValue(r.cup)
    val body = Path().apply {
        moveTo(-w,t)
        when(r.cup) {
            DrinkCup.COUPE -> {
                cubicTo(-w+6,b-9,-36f,b-9,-f,b)
                lineTo(f,b); cubicTo(36f,b-9,w-6,b-9,w,t)
            }
            DrinkCup.FLUTE -> {
                cubicTo(-w,b-29,-w+6,b-19,-f,b)
                lineTo(f,b); cubicTo(w-6,b-19,w,b-29,w,t)
            }
            DrinkCup.WINE,DrinkCup.MUG -> {
                cubicTo(-w-22,t+56,-w-10,b-9,-f,b)
                lineTo(f,b); cubicTo(w+10,b-9,w+22,t+56,w,t)
            }
            else -> { lineTo(-f,b); quadTo(0f,b+9,f,b); lineTo(w,t) }
        }
        quadTo(0f,t-13,-w,t); close()
    }
    val rimTone=if (small) 0xffd7e6d9.toInt() else LIT
    oval(0f,220f,78f,11f,0x64030a0b)
    if(stem) {
        oval(0f,218f,47f,6f,GLINT)
        oval(0f,218f,47f,6f,rimTone,1.7f)
        val stemShape=Path().apply {
            moveTo(-10f,b-5); quadTo(-2f,b+2,-3f,201f); quadTo(-3f,215f,-43f,218f)
            lineTo(43f,218f); quadTo(3f,215f,3f,201f); quadTo(2f,b+2,10f,b-5); close()
        }
        metal(stemShape,-5f,0f,5f,0f,GLOW,PEARL,0x2abdd9dd,LIT,GLINT)
        line(-2f,b,-2f,205f,LIT,1.5f)
    }
    if (r.cup==DrinkCup.MUG) {
        val handle=Path().apply { moveTo(w-2,t+20); cubicTo(131f,70f,105f,186f,60f,184f) }
        path(handle,0xff733918.toInt(),12f)
        path(handle,0xfff4b56d.toInt(),6f)
        path(handle,PEARL,1.3f)
    }
    metal(body,-w,0f,w,0f,0x99abc1bf.toInt(),0x29ffffff,SHADE,0x17ffffff,0x89f2ffff.toInt())
    oval(0f,t,w,6.5f,GLINT)
    val bottom=if (stem) b else b-11f
    val liquid = bottom-(bottom-t-12f)*fill.coerceIn(0f,1f)
    val tone=r.tone
    c.save()
    c.clipPath(body)
    if(fill>0f) {
        val liquidPath=Path().apply { addRect(-110f,liquid,110f,bottom,Path.Direction.CW) }
        val dark = mix(tone,0xff320411.toInt(),.53f)
        val light = mix(tone,0xffffdb78.toInt(),.43f)
        if (r.effect==DrinkEffect.AURORA) {
            metal(liquidPath,0f,liquid,19f,bottom,0xff63dfcb.toInt(),0xff4c67b7.toInt(),0xffa444ac.toInt())
        } else {
            metal(liquidPath,0f,liquid,0f,bottom,light,tone,dark,mix(tone,dark,.3f))
        }
        metal(liquidPath,-w,0f,w,0f,0x9d220609.toInt(),0x42ffda75,0x00000000,0x28fff0b6,0x83120212.toInt())
        if (r.cup==DrinkCup.MUG) metal(body,-w,0f,w,0f,0xff74311c.toInt(),0xfff4ad74.toInt(),0xffae5023.toInt(),0xff723115.toInt(),0xffdb7847.toInt())
        val surfaceW=when(r.cup){
            DrinkCup.MARTINI -> w*(bottom-liquid)/(bottom-t)
            else -> w-3
        }
        oval(0f,liquid,surfaceW,6f,light)
        oval(0f,liquid,surfaceW,5.5f,0xaffff3c9.toInt(),1f)
        c.save()
        c.clipRect(-110f,liquid-7,110f,bottom)
        val depth=bottom-liquid
        when (r.ice) {
            DrinkIce.NONE -> Unit
            DrinkIce.LARGE -> ice(0f,liquid+depth*.49f,min(w*1.45f,depth*.87f),-12f)
            DrinkIce.CUBES -> repeat(if (small) 3 else 6) {
                ice((if (it%2==0) -1 else 1)*w*.38f,liquid+depth*(.12f+.152f*it),w*.83f,23f+it*31)
            }
            DrinkIce.CRUSHED -> repeat(if (small) 12 else 38) {
                ice((it*37%83-41)*w/47f,liquid+(it*73%97)/104f*depth,w*.36f,19f*it)
            }
        }
        if(r.effect==DrinkEffect.SPARKLE || r.carbonated) {
            repeat(if(small) 15 else 52) {
                val x=(it*79%107-53)*w/61f
                val y=bottom-((it*41%97)/97f+phase*(1+it%3))%1f*depth
                val d=1f+it%4*.52f
                oval(x,y,d,d,LIT,.75f)
                oval(x-.4f,y-.6f,.5f,.5f,LIT)
            }
        }
        c.restore()
        if(r.effect==DrinkEffect.FOAM) {
            box(-w,liquid,w,liquid+12f,4f,0xffeeb970.toInt())
            oval(0f,liquid,w,8f,PEARL)
            repeat(33) { oval((it*79%107-53)*w/55f,liquid+it%6,1.1f,1.1f,GOLD) }
        }
        if(r.effect==DrinkEffect.BLOOM || r.effect==DrinkEffect.DIGITALIS) {
            repeat(10) {
                place((it*71%103-51)*w/61f,liquid+depth*((it*31%101)/110f),.22f,it*137f+phase*360) {
                    garnish(DrinkGarnish.PETALS)
                }
            }
        }
    }
    // Polished bevels, etched facets and the thick transparent heel.
    if(!stem) {
        box(-w,b-10,w,b+6,0f,0x6dfafffa)
        line(-f+6,b-5,f-6,b-5,PEARL,1.6f)
        if (r.cup==DrinkCup.TUMBLER || r.cup==DrinkCup.MUG) {
            for (i in -6..6) {
                val x=i*14f
                line(x-14,b-9,x+14,b-55,0x6cfff6d1,1.1f)
                line(x+14,b-9,x-14,b-55,0x6cfff6d1,1.1f)
                line(x,b-9,x,b-32,GLINT,2.5f)
            }
        }
    }
    val slope=when(r.cup) { DrinkCup.MARTINI -> .88f; DrinkCup.COUPE -> .40f; DrinkCup.WINE, DrinkCup.MUG -> -.12f; else -> .06f }
    for (side in listOf(-1,1)) {
        val x=side*(w-8)
        val length=(b-t)*.67f
        line(x,t+5,x-side*slope*length,t+length,GLINT,8f)
        line(x,t+5,x-side*slope*length*.73f,t+length*.73f,if(side<0) LIT else GLOW,2.3f)
        line(x-side*6,t+6,x-side*(6+slope*length*.43f),t+length*.43f,GLOW,1.5f)
    }
    c.restore()
    path(body,rimTone,if(small) 3.3f else 1.8f)
    oval(0f,t,w,6.5f,LIT,1.7f)
    if (dress && fill>.8f) {
        when(val g=r.garnish) {
            DrinkGarnish.NONE -> Unit
            DrinkGarnish.RIM -> repeat(76) {
                val x=(it/37.5f-1)*w
                oval(x,t+sin(it*.042f)*6f,1f+it%2,2.3f,PEARL)
            }
            DrinkGarnish.BEANS -> place(0f,liquid,.39f) { garnish(g) }
            DrinkGarnish.PETALS -> place(-w*.41f,liquid,.52f) { garnish(g) }
            DrinkGarnish.ORANGE -> place(-w*.67f,t+9,.87f,-20f) { garnish(g) }
            else -> place(w*.73f,t+1,if(t<30) .56f else .8f,-12f) { garnish(g) }
        }
        if (r.effect==DrinkEffect.MIST) repeat(14) {
            aura((it*31%55-27f),t-(it*11%28)-phase*6,16f,0x35f5ffff)
        }
        if (r.effect==DrinkEffect.DIGITALIS) place(-w*.6f,t,.6f) { garnish(DrinkGarnish.PETALS) }
    }
    if (!small) {
        sparkle(-w+3,t+1,5f)
        sparkle(if(stem) 29f else f*.79f,if(stem) 218f else b-6,3f)
    }
}

internal fun BarArt.shaker(angle: Float, offset: Float) {
    place(0f,122f+offset,1f,angle) {
        val body=Path().apply {
            moveTo(-36f,-12f); lineTo(-27f,-91f); lineTo(26f,-91f); lineTo(34f,-12f)
            lineTo(42f,-12f); lineTo(32f,89f); lineTo(-32f,89f); lineTo(-42f,-12f); close()
        }
        metal(body,-42f,0f,42f,0f,INK,0xffa88655.toInt(),0xffffedbf.toInt(),0xffc48345.toInt(),
            0xff643323.toInt(),0xffa6683e.toInt(),GOLD)
        path(body,PEARL,1.5f)
        line(-42f,-12f,42f,-12f,INK,4f)
        line(-42f,-10f,42f,-10f,PEARL,2f)
        line(-32f,83f,32f,83f,GOLD,2f)
        oval(0f,34f,17f,17f,INK,1.4f)
        sparkle(0f,34f,9f)
    }
}

internal fun BarArt.jigger(progress: Float) {
    val shape=Path().apply {
        moveTo(-56f,45f); lineTo(-11f,150f); lineTo(-48f,217f); lineTo(48f,217f)
        lineTo(11f,150f); lineTo(56f,45f); close()
    }
    metal(shape,-53f,0f,53f,0f,INK,GOLD,PEARL,0xff844529.toInt(),GOLD,INK)
    path(shape,PEARL,1.6f)
    box(-18f,145f,18f,156f,3f,INK)
    box(-18f,148f,18f,151f,1f,GOLD)
    c.save()
    c.clipPath(shape)
    box(-56f,142f-95f*progress,56f,144f,0f,0xdfcd4f13.toInt())
    repeat(5) { line(-47f,52f+it*18,0f,52f+it*18,PEARL,1.6f) }
    c.restore()
    oval(0f,45f,56f,5f,INK)
    oval(0f,45f,56f,5f,PEARL,1.6f)
    if(progress>0 && progress<1f) line(0f,0f,0f,44f,GOLD,5f)
}
