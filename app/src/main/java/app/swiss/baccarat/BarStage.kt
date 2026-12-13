package app.swiss.baccarat

import android.content.Context
import android.graphics.Canvas
import android.graphics.Path
import android.os.SystemClock
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import kotlin.math.*

internal enum class BarStep { MEASURE, MIX, POUR, FINISH }

internal fun DrinkRecipe.stepTitle(step: BarStep) = when (step) {
    BarStep.MEASURE -> "量取基底"
    BarStep.MIX -> method.title
    BarStep.POUR -> if (method == BarMethod.BUILD) "沿杯补满" else "滤冰入杯"
    BarStep.FINISH -> if (garnish == DrinkGarnish.NONE) "上杯" else "装饰杯口"
}

internal fun DrinkRecipe.instruction(step: BarStep) = when (step) {
    BarStep.MEASURE -> "按住量杯，量取 ${baseMl} ml ${base.title}。松手可暂停。"
    BarStep.MIX -> when(method) {
        BarMethod.SHAKE -> "在摇壶上来回上下滑动，摇至杯身冰凉。"
        BarMethod.STIR -> "沿杯口画圈，搅拌三圈。"
        BarMethod.BUILD -> "在杯身从下向上轻划两次，提起吧勺。"
    }
    BarStep.POUR -> if (method == BarMethod.BUILD) "向下滑动，让酒液沿杯壁慢慢落下。"
        else "向下滑动，滤掉工作冰。${if (fizz) "最后补入${mixer.title}。" else "留下清亮酒液。"}"
    BarStep.FINISH -> if (garnish == DrinkGarnish.NONE) "轻点杯身，送上这杯饮品。" else "轻点杯身，放上${garnish.title}。"
}

internal class BarStage(
    context: Context, private val recipe: DrinkRecipe, private val motion: Boolean,
    private val step: BarStep?=null, initial: Float=0f, private val haptic: Boolean=false,
    private val change: (Float)->Unit = {}, private val arriving:Boolean=false,
) : View(context) {
    private var progress = initial
    private var lastX = 0f
    private var lastY = 0f
    private var lastTick = 0L
    private var held = false
    private var tilt = 0f
    private val born = SystemClock.uptimeMillis()
    private val measuring = object:Runnable {
        override fun run() {
            if (!held || progress>=1f) return
            val now=SystemClock.uptimeMillis()
            advance((now-lastTick)/1600f)
            lastTick=now
            postOnAnimation(this)
        }
    }

    init {
        if(step!=null) {
            contentDescription=recipe.instruction(step)
            isClickable=true
            isFocusable=true
        } else importantForAccessibility=IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    private fun advance(delta: Float) {
        if(progress>=1f) return
        val before=progress
        progress=(progress+delta).coerceIn(0f,1f)
        if(haptic && (before*4).toInt()!=(progress*4).toInt()) performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        change(progress)
        invalidate()
    }

    override fun performClick(): Boolean {
        super.performClick()
        advance(1f)
        return true
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        if(step==null) return false
        val x=e.x-width*.5f
        val y=e.y-height*.5f
        val d=max(1,height).toFloat()
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                parent?.requestDisallowInterceptTouchEvent(true)
                held=true
                lastTick=SystemClock.uptimeMillis()
                if(step==BarStep.MEASURE) postOnAnimation(measuring)
            }
            MotionEvent.ACTION_MOVE -> if(held) {
                val dy=(y-lastY)/d
                when(step) {
                    BarStep.MIX -> when(recipe.method) {
                        BarMethod.BUILD -> advance(max(0f,-dy)*1.25f)
                        BarMethod.SHAKE -> {
                            tilt=((y/d)*70).coerceIn(-22f,22f)
                            advance(abs(dy)*.36f)
                        }
                        BarMethod.STIR -> {
                            val a=atan2(y,x)-atan2(lastY,lastX)
                            if(hypot(x,y)>d*.045f) advance(abs(atan2(sin(a),cos(a)))/(6f*PI.toFloat()))
                        }
                    }
                    BarStep.POUR -> advance(max(0f,dy)*1.9f)
                    else -> Unit
                }
            }
            MotionEvent.ACTION_UP,MotionEvent.ACTION_CANCEL -> {
                held=false
                removeCallbacks(measuring)
                parent?.requestDisallowInterceptTouchEvent(false)
                if(e.actionMasked==MotionEvent.ACTION_UP && step==BarStep.FINISH) performClick()
            }
        }
        lastX=x; lastY=y
        return true
    }

    override fun onDetachedFromWindow() {
        removeCallbacks(measuring)
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        val scale=min(height/260f,width/240f)
        if (scale<=0) return
        val elapsed=SystemClock.uptimeMillis()-born
        val pouring=arriving && motion && elapsed<920
        val phase=if (motion) (SystemClock.uptimeMillis()-born)%6000/6000f else 0f
        canvas.translate(width/2f,height/2f)
        canvas.scale(scale,scale)
        canvas.translate(0f,-130f)
        val art=BarArt(canvas)
        with(art) {
            terrace(width/scale/2f)
            when (step) {
                BarStep.MEASURE -> jigger(progress)
                BarStep.MIX -> if (recipe.method==BarMethod.SHAKE) {
                    shaker(tilt,tilt*.5f)
                } else {
                    val angle=progress*6f*PI.toFloat()
                    val x=if(recipe.method==BarMethod.STIR) cos(angle)*27 else 7f
                    val y=if(recipe.method==BarMethod.STIR) 0f else -34f*(progress*2%1f)
                    val cup=if(recipe.method==BarMethod.STIR) DrinkCup.TUMBLER else recipe.cup
                    glass(recipe.copy(cup=cup,ice=if (recipe.method==BarMethod.STIR) DrinkIce.CUBES else recipe.ice),.69f,phase,false)
                    val tip=if(cup in listOf(DrinkCup.TUMBLER,DrinkCup.MUG,DrinkCup.HIGHBALL)) 186f else 115f
                    line(x,tip+y,x+16,49+y,INK,5f)
                    line(x,tip+y,x+16,49+y,GOLD,3.4f)
                    oval(x+16,46+y,5f,6f,PEARL)
                    oval(x,tip+y,6f,11f,GOLD)
                }
                BarStep.POUR -> {
                    glass(recipe,progress,phase,false)
                    if(progress in .001f..0.999f) line(-6f,0f,-6f,92f-progress*40,GOLD,3f)
                }
                BarStep.FINISH -> glass(recipe,1f,phase,progress>=1f)
                null -> {
                    val level=if(pouring) 1f-(1f-elapsed/920f).pow(2) else 1f
                    glass(recipe,level,phase)
                    if (pouring && level<.96f) line(-5f,0f,-5f,95f-level*37,GOLD,2.7f)
                }
            }
        }
        if(pouring) postInvalidateOnAnimation()
        else if (motion && isShown && (recipe.effect in listOf(DrinkEffect.BLOOM,DrinkEffect.SPARKLE,DrinkEffect.MIST) ||
            recipe.carbonated) && step!=BarStep.MEASURE) postInvalidateDelayed(50)
    }
}

// Miniatures share the same geometry as the centrepiece, without the scenery.
internal class BarSample(context: Context, private val value: Any) : View(context) {
    override fun onDraw(canvas: Canvas) {
        val s=min(width,height)/108f
        if (s<=0) return
        canvas.translate(width/2f,height/2f)
        canvas.scale(s,s)
        with(BarArt(canvas)) {
            when(value) {
                is DrinkBase -> bottle(value)
                is DrinkMixer -> value.base?.let { bottle(it) } ?: garnish(DrinkGarnish.NONE)
                is DrinkFlavor -> when(value) {
                    DrinkFlavor.PLAIN -> garnish(DrinkGarnish.NONE)
                    DrinkFlavor.MINT -> leaves()
                    DrinkFlavor.BERRY,DrinkFlavor.PLUM,DrinkFlavor.LYCHEE,DrinkFlavor.PEACH -> {
                        place(7f,-19f,.55f,25f) { leaves() }
                        for(i in 0..2) place(if(i==2) 0f else i*39f-19f,if(i==2) 20f else -5f) {
                            oval(0f,0f,22f,22f,mix(value.tone,INK,.48f))
                            oval(-3f,-3f,18f,18f,value.tone)
                            oval(-10f,-11f,6f,4f,GLOW)
                        }
                    }
                    DrinkFlavor.PASSION_FRUIT -> {
                        oval(0f,0f,45f,39f,0xffb83d60.toInt())
                        oval(0f,0f,39f,34f,PEARL)
                        oval(0f,0f,34f,30f,value.tone)
                        repeat(21) { oval(sin(it*7f)*28f,cos(it*7f)*22f,2f,3f,INK) }
                    }
                    DrinkFlavor.PINEAPPLE -> {
                        place(0f,-20f,.7f) { leaves() }
                        oval(0f,13f,29f,37f,GOLD)
                        for(i in -2..2) for(j in -2..2) {
                            place(i*10f,13+j*12f,.85f,45f) {
                                box(-4f,-4f,4f,4f,1f,0xffce7800.toInt())
                            }
                        }
                    }
                    DrinkFlavor.CITRUS,DrinkFlavor.LIME,DrinkFlavor.ORANGE,DrinkFlavor.GRAPEFRUIT -> citrus(value.tone)
                    DrinkFlavor.ROSE, DrinkFlavor.ELDERFLOWER -> garnish(DrinkGarnish.PETALS)
                    else -> {
                        val vial=Path().apply { addRoundRect(-26f,-16f,26f,40f,9f,9f,Path.Direction.CW) }
                        metal(vial,-26f,0f,26f,0f,INK,value.tone,mix(value.tone,INK,.5f),value.tone)
                        path(vial,LIT,1.6f)
                        box(-11f,-27f,11f,-15f,2f,GOLD)
                        box(-7f,-45f,7f,-25f,5f,PEARL)
                        oval(0f,12f,14f,14f,INK)
                        sparkle(0f,12f,7f)
                    }
                }
                is DrinkIce -> when(value) {
                    DrinkIce.NONE -> garnish(DrinkGarnish.NONE)
                    DrinkIce.LARGE -> ice(0f,0f,70f,-12f)
                    DrinkIce.CUBES -> { ice(-16f,14f,48f,16f); ice(13f,-17f,47f,-14f) }
                    DrinkIce.CRUSHED -> repeat(15){ ice((it*19%67-33f),(it*47%69-33f),23f,it*13f) }
                }
                is DrinkGarnish -> garnish(value)
                is DrinkRecipe -> place(0f,-52f,.42f) { glass(value,small=true) }
                is BarMethod -> place(0f,-52f,.42f) {
                    if (value==BarMethod.SHAKE) shaker(-16f,0f)
                    else {
                        glass(DrinkRecipe(if(value==BarMethod.STIR) DrinkCup.TUMBLER else DrinkCup.HIGHBALL),.62f,small=true)
                        line(1f,163f,44f,17f,GOLD,6f)
                        oval(44f,17f,7f,9f,PEARL)
                    }
                }
            }
        }
    }
}
