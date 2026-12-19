package app.swiss.baccarat

import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.text.InputFilter
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Toast
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

internal const val OPEN_COLLECTION = "open_collection"

internal class LoungeActivity : ResortActivity() {
    override val catBusy get() = step != null
    private val tableId get() = intent.getStringExtra(TABLE_SESSION)
    private var page=0
    private var menu=LoungeMenu.VELVET
    private var filter=0
    private var byTaste=false
    private var field=Field.BASE
    private var recipe=menu.recipe
    private var drinkName=""
    private var drinks=emptyList<DrinkRecord>()
    private var selectedId:String?=null
    private val selected get()=drinks.find { it.id==selectedId } ?: drinks.firstOrNull()
    private var step:BarStep?=null
    private var progress=0f
    private var served=false
    private var guest:GuestOrder?=null
    private var namingCustom=false
    private var freshPour=false
    private var showCount=24
    private var scroll:ScrollView?=null
    private val compact get()=metrics.compact || (metrics.height<660 && !metrics.wide)
    private val gutter get()=if (compact) 9 else 15
    private val special get()=recipe.effect==DrinkEffect.DIGITALIS

    override fun onCreate(savedInstanceState: Bundle?) {
        drinks=LoungeStore.records(this)
        if (intent.getBooleanExtra(OPEN_COLLECTION, false)) page = 2
        savedInstanceState?.let {
            page=it.getInt("page")
            menu=LoungeMenu.entries[it.getInt("menu")]
            filter=it.getInt("filter")
            byTaste=it.getBoolean("taste")
            field=Field.entries[it.getInt("field")]
            recipe=it.getString("draft")?.let { json -> JSONObject(json).recipe() } ?: menu.recipe
            drinkName=it.getString("name").orEmpty()
            step=BarStep.entries.getOrNull(it.getInt("step",-1))
            progress=it.getFloat("progress")
            selectedId=it.getString("selected")
            served=it.getBoolean("served") && selected!=null
            guest=GuestOrder.entries.getOrNull(it.getInt("guest",-1))
            namingCustom=it.getBoolean("custom")
            showCount=it.getInt("count",24)
        }
        super.onCreate(savedInstanceState)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        with(outState) {
            putInt("page",page); putInt("menu",menu.ordinal); putInt("filter",filter)
            putBoolean("taste",byTaste); putInt("field",field.ordinal)
            putString("draft",JSONObject().withRecipe(recipe).toString())
            putString("name",drinkName); putInt("step",step?.ordinal ?: -1)
            putFloat("progress",progress); putString("selected",selectedId)
            putInt("guest",guest?.ordinal ?: -1)
            putBoolean("custom",namingCustom)
            putBoolean("served",served); putInt("count",showCount)
        }
    }

    private fun replace() {
        scroll=null
        refresh()
    }

    private fun select(index:Int) {
        page=index
        step=null
        progress=0f
        served=false
        replace()
    }

    @Deprecated("Activity back handling")
    override fun onBackPressed() = back()

    private fun back() {
        when {
            served -> select(page)
            step!=null -> select(1)
            else -> finish()
        }
    }

    override fun createScreen():View = with(ui) {
        column().apply {
            put(header("度假村酒廊","RESORT LOUNGE",back=::back),MATCH,if (compact) 51 else 64)
            rule(LobbyPalette.ink)
            val stage=step
            when {
                served -> flex(receipt(checkNotNull(selected)))
                stage!=null -> flex(ritual(stage))
                else -> {
                    val body=when(page) {
                        0 -> menuPage()
                        1 -> bench()
                        else -> collection()
                    }
                    flex(tableSidebar(TABS,page,if(compact) 38 else 45,::select,body))
                }
            }
        }
    }

    // Keep the stage and action strip fixed. Only the catalogue or recipe scrolls.
    private fun UiKit.split(scene:View, panel:View, fraction:Float=.46f) =
        if(metrics.wide) row().apply {
            flex(scene,weight=fraction)
            flex(panel,weight=1f-fraction)
        } else column().apply {
            flex(scene,weight=fraction)
            flex(panel,weight=1f-fraction)
        }

    private fun UiKit.scrolled(items:View):ScrollView {
        val y=scroll?.scrollY ?: 0
        return bodyScroll(items).also { view ->
            scroll=view
            view.isVerticalScrollBarEnabled=true
            if(y>0) view.post { view.scrollTo(0,y) }
        }
    }

    private fun UiKit.scene(r:DrinkRecipe, title:String, caption:String, tag:String) = column().apply {
        setBackgroundColor(INK)
        put(row().apply {
            pad(gutter)
            flex(label(tag,10f,GOLD),MATCH)
            put(text(if (r.hasAlcohol) "含酒精" else "无酒精",11f,PEARL),WRAP,MATCH)
        },MATCH,if(compact) 23 else 30)
        flex(BarStage(context,r,preferences.motion,arriving=freshPour))
        freshPour=false
        put(text(title,if(compact) 17f else if(metrics.wide) 25f else 21f,PEARL,true,gravity=Gravity.CENTER).apply {
            pad(9)
        },MATCH,if(compact) 25 else 34)
        put(text(caption,if(compact) 11f else 13f,GOLD,gravity=Gravity.CENTER,spacing=.04f).apply {
            typeface=Typeface.create("serif",Typeface.ITALIC)
            pad(8)
        },MATCH,if(compact) 18 else 22)
        gap(if(compact) 4 else 9)
    }

    private fun UiKit.actions(left:String,right:String,first:()->Unit,last:()->Unit) = row().apply {
        pad(gutter,5)
        flex(button(left,null,small=true,action=first))
        gap(9)
        flex(button(right,Glyph.DRINK,prominent=true,small=true,action=last),weight=1.35f)
    }
    private fun LinearLayout.footer(bar:View) = with(ui) {
        rule(LobbyPalette.line)
        put(bar,MATCH,if(compact) 54 else 62)
    }

    private fun matches(m:LoungeMenu):Boolean = if(!byTaste) when(filter) {
        1 -> m.category==DrinkCategory.SIGNATURE
        2 -> m.category==DrinkCategory.CLASSIC
        3 -> !m.recipe.hasAlcohol
        else -> true
    } else when(filter) {
        1 -> m.recipe.flavor in listOf(DrinkFlavor.LIME,DrinkFlavor.CITRUS,DrinkFlavor.GRAPEFRUIT,DrinkFlavor.PINEAPPLE)
        2 -> m.recipe.flavor in listOf(DrinkFlavor.LYCHEE,DrinkFlavor.PEACH,DrinkFlavor.BERRY,DrinkFlavor.ELDERFLOWER,DrinkFlavor.PLUM)
        3 -> m.recipe.effect==DrinkEffect.FOAM || m.recipe.base in listOf(DrinkBase.WHISKY,DrinkBase.BRANDY)
        else -> m.recipe.base in listOf(DrinkBase.GIN,DrinkBase.APERITIF,DrinkBase.TONIC)
    }

    private fun updateFilter(index:Int) {
        filter=index
        menu=LoungeMenu.entries.first(::matches)
        replace()
    }

    private fun UiKit.menuPage() = column().apply {
        val items=LoungeMenu.entries.filter(::matches)
        val hero=scene(menu.recipe,menu.title,menu.english,"N° ${index(menu.ordinal+1)}   /   ${menu.category.title}")
        val panel=column().apply {
            put(row().apply {
                pad(gutter,2)
                val titles=if(byTaste) listOf("微苦","清爽","花果","醇厚") else listOf("全部","特调","经典","无酒精")
                titles.forEachIndexed { i,s ->
                    flex(text(s,if(metrics.narrow) 12f else 14f,if(i==filter) Color.WHITE else INK,true,
                        gravity=Gravity.CENTER).apply {
                        press({updateFilter(i)},s,fill=if(i==filter) INK else Color.WHITE)
                        isSelected=i==filter
                    })
                }
                gap(4)
                put(textButton(if(byTaste) "按酒单" else "按口味") { byTaste=!byTaste; updateFilter(0) },
                    if(metrics.narrow) 63 else 75,MATCH)
            },MATCH,if(compact) 40 else 47)
            rule(LobbyPalette.ink)
            flex(scrolled(column().apply {
                for (m in items) {
                    val r=m.recipe
                    val active=m==menu
                    val cell=row().apply {
                        pad(gutter,6)
                        val side=if(compact) 48 else if(metrics.width>=740) 74 else 60
                        put(BarSample(context,r).apply { setBackgroundColor(INK) },side,side)
                        gap(if(compact) 9 else 12)
                        flex(column().apply {
                            put(row().apply {
                                flex(text(m.title,if(compact) 15f else 17f,if(active) LobbyPalette.red else INK,true),WRAP)
                                put(label(index(m.ordinal+1),10f,LobbyPalette.muted),WRAP)
                            })
                            gap(3)
                            put(text(m.description,12f,LobbyPalette.muted,lines=2))
                            if(active) {
                                gap(4)
                                put(text(r.portions.joinToString("  ·  ") { it.first }+"   /   "+r.method.title,
                                    11f,INK,true,lines=2))
                            }
                        },WRAP)
                        press({menu=m;refresh()},"预览${m.title}",fill=if(active) CHOSEN else Color.WHITE)
                        isSelected=active
                    }
                    expandTableArea(this,cell)
                    rule(LobbyPalette.grid)
                }
            }))
        }
        flex(split(hero,panel))
        footer(actions("以此改调","免费点单",{loadRecipe(menu.title,menu.recipe)},{saved(LoungeStore.order(context,menu))}))
    }

    private enum class Field(val title:String) {
        BASE("基底"), FLAVOR("风味"), MIXER("辅料"), METHOD("手法"),
        CUP("杯型"), ICE("用冰"), GARNISH("装饰"), EFFECT("效果")
    }

    private fun loadRecipe(title:String,draft:DrinkRecipe) {
        recipe=draft
        drinkName=title
        namingCustom=false
        field=Field.BASE
        select(1)
    }

    private fun UiKit.bench()=column().apply {
        val r=recipe
        val title=drinkName.ifBlank { r.shortName }
        val hero=scene(r,title,guest?.cue ?: "${r.method.title}   /   ${r.cup.title}   /   ${r.ice.title}","自调   ·   ${r.total} ml")
        val panel=column().apply {
            put(numberGrid(Field.entries.map { target ->
                text(target.title,13f,if(target==field) Color.WHITE else INK,true,gravity=Gravity.CENTER).apply {
                    press({field=target;replace()},"调酒选项 ${target.title}",fill=if(target==field) INK else LobbyPalette.panel)
                    isSelected=target==field
                }
            },4,if(compact) 32 else 40,1))
            val options=when(field) {
                Field.BASE -> tiles(DrinkBase.entries,r.base,DrinkBase::title) { r.copy(base=it,baseMl=if(it.alcoholic) 45 else 80) }
                Field.MIXER -> tiles(DrinkMixer.entries,r.mixer,DrinkMixer::title) { r.copy(mixer=it,mixerMl=if(it.base?.alcoholic==true) 15 else 45) }
                Field.FLAVOR -> tiles(DrinkFlavor.entries,r.flavor,DrinkFlavor::title) { r.copy(flavor=it,flavorMl=if(it==DrinkFlavor.BITTER) 5 else 15) }
                Field.CUP -> tiles(DrinkCup.entries,r.cup,DrinkCup::title) { r.copy(cup=it) }
                Field.ICE -> tiles(DrinkIce.entries,r.ice,DrinkIce::title) { r.copy(ice=it) }
                Field.GARNISH -> tiles(DrinkGarnish.entries,r.garnish,DrinkGarnish::title) { r.copy(garnish=it) }
                Field.EFFECT -> tiles(DrinkEffect.entries,r.effect,DrinkEffect::title) { r.copy(effect=it) }
                Field.METHOD -> tiles(r.methods,r.method,BarMethod::title) { r.copy(method=it) }
            }
            val dose=when(field) {
                Field.BASE -> r.baseMl
                Field.MIXER -> r.mixerDose
                Field.FLAVOR -> r.flavorDose
                else -> 0
            }
            if(dose>0) {
                val limit=if(field==Field.FLAVOR) 40 else 120
                put(row().apply {
                    pad(8)
                    flex(text(when(field) {
                        Field.BASE -> r.base.title
                        Field.MIXER -> r.mixer.title
                        else -> r.flavor.title
                    },14f,INK,true),WRAP)
                    put(textButton("− 5",if(dose<=5) null else ({adjust(dose-5)})),54,MATCH)
                    put(text("$dose ml",14f,INK,true,true,Gravity.CENTER),77,MATCH)
                    put(textButton("+ 5",if(dose>=limit) null else ({adjust(dose+5)})),54,MATCH)
                },MATCH,if(compact) 37 else 44)
            }
            if(field==Field.EFFECT && special) put(tableNote("虚构彩蛋，确认饮用后，所有游戏暂停 8 小时。"))
            flex(scrolled(column().apply {
                pad(7,7)
                if(field==Field.METHOD) put(tableNote(if(r.methods.size==1) "含气基底只用直调，避免密闭摇和。" else r.directions))
                expandTableArea(this,options)
            }))
        }
        flex(split(hero,panel,if(metrics.wide) .44f else .40f))
        footer(row().apply {
            pad(7,5)
            put(textButton("命名",::rename),54,MATCH)
            gap(4)
            flex(button(if(guest==null) "接客单" else "查看客单",null,small=true,action=::orderSheet))
            gap(7)
            flex(button("开始调制",if(metrics.narrow) null else Glyph.DRINK,prominent=true,small=true) {
                if(guest!=null && special) toast("客单不能使用休息彩蛋。请更换效果，或先结束客单。")
                else { step=BarStep.MEASURE;progress=0f;replace() }
            },weight=1.45f)
        })
    }

    private fun orderSheet() = with(ui) {
        val items=column().apply { pad(14,6) }
        val dialog=MaterialAlertDialogBuilder(this@LoungeActivity)
            .setTitle("吧台客单")
            .setView(bodyScroll(items))
            .setNegativeButton("关闭",null)
            .apply {
                if(guest!=null) setNeutralButton("自由调酒") { _,_ -> guest=null;refresh() }
            }.create()
        for(order in GuestOrder.entries.sortedByDescending { it==guest }) {
            items.put(column().apply {
                pad(10,10)
                put(text((if(guest==order) "已接 · " else "")+order.guest,16f,INK,true))
                gap(6)
                put(text("“${order.request}”",14f,LobbyPalette.muted,lines=4))
                press({ guest=order;dialog.dismiss();refresh() },"接单 ${order.guest}",fill=if (order==guest) CHOSEN else Color.WHITE)
            })
            items.rule(LobbyPalette.grid)
        }
        dialog.show()
    }

    private fun adjust(dose:Int) {
        if(!namingCustom) drinkName=""
        recipe=when(field) {
            Field.BASE -> recipe.copy(baseMl=dose)
            Field.FLAVOR -> recipe.copy(flavorMl=dose)
            else -> recipe.copy(mixerMl=dose)
        }
        refresh()
    }

    private fun <T:Any> UiKit.tiles(items:List<T>, current:T, name:(T)->String, edit:(T)->DrinkRecipe):View {
        val cols=if(metrics.width>=740) 4 else 3
        return numberGrid(items.map { item ->
            val active=item==current
            val draft=edit(item)
            val preview=when(item) {
                is DrinkCup,is DrinkEffect -> draft
                else -> item
            }
            column().apply {
                pad(3,3)
                flex(BarSample(context,preview).apply { setBackgroundColor(INK) })
                put(text(name(item),12f,if(active) Color.WHITE else INK,active,gravity=Gravity.CENTER),MATCH,23)
                press({
                    if(!active) {
                        recipe=if(field in listOf(Field.BASE,Field.MIXER,Field.FLAVOR)) draft.copy(
                            method=suggestedMethod(draft.base,draft.flavor,draft.mixer)) else draft
                        if(!namingCustom) drinkName=""
                        refresh()
                    }
                },"${field.title} ${name(item)}",fill=if(active) LobbyPalette.red else LobbyPalette.panel)
                isSelected=active
            }
        },minOf(items.size,cols),if(compact) 82 else 105,5,fill=true)
    }

    private fun rename() {
        val input=EditText(this).apply {
            hint=recipe.shortName
            setSingleLine()
            filters=arrayOf(InputFilter.LengthFilter(24))
            setText(drinkName)
        }
        MaterialAlertDialogBuilder(this).setTitle("给这杯酒起个名字").setView(input)
            .setNegativeButton("取消",null).setPositiveButton("确定") { _,_ ->
                drinkName=input.text.toString().trim()
                namingCustom=drinkName.isNotBlank()
                refresh()
            }.show()
    }

    private fun UiKit.ritual(stage:BarStep)=column().apply {
        val title=recipe.stepTitle(stage)
        put(row().apply {
            pad(gutter)
            put(label("0${stage.ordinal+1} / 04",12f,LobbyPalette.red),WRAP,MATCH)
            gap(13)
            flex(text(title,17f,INK,true),MATCH)
            put(textButton("改配方") { select(1) },86,MATCH)
        },MATCH,43)
        val status=text("",15f,INK,true,mono=true)
        val meter=android.widget.ProgressBar(context,null,android.R.attr.progressBarStyleHorizontal).apply {
            max=100
            progressTintList=android.content.res.ColorStateList.valueOf(LobbyPalette.red)
        }
        val button=button("交给调酒师",Glyph.NEXT,prominent=true) {
            if(progress<1f) {
                progress=1f
                refresh()
            } else if(stage!=BarStep.FINISH) {
                progress=0f
                step=BarStep.entries[stage.ordinal+1]
                replace()
            } else {
                saved(LoungeStore.mix(context,drinkName.ifBlank { recipe.shortName },recipe,guest))
            }
        }
        fun update(f:Float) {
            progress=f
            val percent=(100*f).toInt()
            meter.progress=percent
            status.text=when {
                f>=1 -> "$title · 完成"
                stage==BarStep.MEASURE -> "${(recipe.baseMl*f).toInt()} / ${recipe.baseMl} ml"
                else -> "$title   $percent%"
            }
            if(f>=1f) {
                val next=if(stage==BarStep.FINISH) "上杯并收藏" else "下一步 · ${recipe.stepTitle(BarStep.entries[stage.ordinal+1])}"
                button.text=next
                button.contentDescription=next
            }
        }
        update(progress)
        val stageView=BarStage(context,recipe,preferences.motion,stage,progress,preferences.haptics,::update).apply {
            setBackgroundColor(INK)
        }
        val details=scrolled(column().apply {
            pad(gutter,10)
            put(status)
            put(meter,MATCH,14)
            gap(6)
            put(text(recipe.instruction(stage),16f,INK,true,lines=3))
            gap(9)
            put(text(recipe.directions,13f,LobbyPalette.muted,lines=4))
            gap(9)
            put(sidebarHeading(drinkName.ifBlank { recipe.shortName },"${recipe.total} ml"))
            for((ingredient,ml) in recipe.portions) {
                rule(LobbyPalette.grid)
                expandTableArea(this,infoRow(ingredient,"$ml ml"))
            }
        })
        flex(split(stageView,details,if(metrics.wide) .54f else .51f))
        footer(row().apply {
            pad(gutter,5)
            put(textButton("重做本步") { progress=0f;refresh() },98,MATCH)
            gap(6)
            flex(button)
        })
    }

    private fun UiKit.collection()=column().apply {
        val record=selected
        if(record==null) {
            flex(scene(menu.recipe,"第一杯，想喝什么？",menu.english,"私人酒册"))
            footer(actions("浏览酒单","自助调酒",{select(0)},{select(1)}))
        } else {
            val hero=scene(record.recipe,record.title,date(record.createdAt),record.source.title)
            val list=scrolled(column().apply {
                put(sidebarHeading("私人酒册","${drinks.size} 杯"))
                for(drink in drinks.take(showCount)) {
                    put(row().apply {
                        pad(9,5)
                        put(BarSample(context,drink.recipe).apply { setBackgroundColor(INK) },55,56)
                        gap(10)
                        flex(column().apply {
                            put(text(drink.title,16f,INK,true))
                            gap(4)
                            put(text(drink.source.title+"  ·  "+date(drink.createdAt)+if(drink.consumed) " · 已饮用" else "",11f))
                        },WRAP)
                        put(icon(Glyph.NEXT),24,32)
                        press({selectedId=drink.id;served=true;replace()},"查看饮品 ${drink.title}",
                            fill=if(drink.id==record.id) CHOSEN else Color.WHITE)
                    })
                    rule(LobbyPalette.grid)
                }
                if(drinks.size<=3) {
                    rule(LobbyPalette.ink)
                    expandTableArea(this,notes(record.recipe))
                }
                if(drinks.size>showCount) put(textButton("显示更多") { showCount+=24;refresh() },MATCH,48)
            })
            flex(split(hero,list))
            footer(actions("查看酒谱","再调一杯",{served=true;replace()},{loadRecipe(record.title,record.recipe)}))
        }
    }

    private fun UiKit.notes(r:DrinkRecipe)=column().apply {
        put(text(r.tasting,14f,INK,true,lines=2).apply { pad(gutter,10) })
        put(sidebarHeading("酒谱","${r.method.title}  ·  ${r.total} ml"))
        for((label,ml) in r.portions) {
            rule(LobbyPalette.grid)
            expandTableArea(this,infoRow(label,"$ml ml"))
        }
        for((k,v) in listOf("器具" to r.method.tool,"上杯" to "${r.cup.title} · ${r.ice.title}",
            "杯饰" to "${r.garnish.title} · ${r.effect.title}")) {
            rule(LobbyPalette.grid)
            expandTableArea(this,infoRow(k,v))
        }
        put(tableNote(r.directions))
    }

    private fun UiKit.receipt(record:DrinkRecord)=column().apply {
        val r=record.recipe
        val hero=scene(r,record.title,date(record.createdAt),"私人酒册   /   ${record.source.title}")
        val rest=r.effect==DrinkEffect.DIGITALIS && !record.consumed
        val panel=scrolled(column().apply {
            record.guest?.let { order ->
                val misses=order.unmet(r)
                put(sidebarHeading(order.guest,if(misses.isEmpty()) "合心意" else "再调整"))
                val response=if(misses.isEmpty()) "“${order.reply}”" else misses.joinToString(" · ")
                put(text(response,15f,INK,true,lines=5).apply { pad(gutter,11);setBackgroundColor(CHOSEN) })
            }
            if(r.effect==DrinkEffect.DIGITALIS) put(tableNote(if(rest) "虚构彩蛋 · 另行确认饮用后，所有游戏暂停 8 小时。" else "已饮用"))
            expandTableArea(this,notes(r))
        })
        flex(split(hero,panel,.49f))
        footer(actions("返回",if(rest) "饮用…" else "以此改调",::back,{
            if(rest) confirmRest(record) else {
                guest=record.guest
                loadRecipe(record.title,r)
            }
        }))
    }

    private fun saved(drink:DrinkRecord?) {
        if(drink==null) {
            toast("饮品保存失败，请重试。")
            return
        }
        drinks=LoungeStore.records(this)
        selectedId=drink.id
        freshPour=true
        if(drink.guest!=null) guest=null
        step=null
        served=true
        replace()
    }

    private fun confirmRest(drink: DrinkRecord) {
        val remaining = LoungeStore.remainingMillis(this)
        if (remaining > 0) {
            toast("游戏休息中 · ${countdown(remaining)}")
            return
        }
        if (!ChipAccount.mayDrinkAtBreak(this, tableId)) {
            toast("请在大厅，或本局结算后再饮用。")
            return
        }
        val until = date(System.currentTimeMillis() + DrinkRest.DURATION)
        MaterialAlertDialogBuilder(this)
            .setTitle("确认饮用？")
            .setMessage("这是毛地黄虚构彩蛋，现实中有毒，切勿食用。确认后所有游戏会锁定 8 小时，预计 $until 恢复。")
            .setNegativeButton("取消", null)
            .setPositiveButton("确认饮用") { _, _ ->
                when (ChipAccount.startDrinkRest(this, tableId, drink.id)) {
                    DrinkRestResult.STARTED -> {
                        startActivity(Intent(this, MainActivity::class.java)
                            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP))
                        finish()
                    }
                    DrinkRestResult.NOT_AT_BREAK -> toast("请在大厅，或本局结算后再饮用。")
                    DrinkRestResult.ALREADY_RESTING -> toast("游戏仍在休息中。")
                    DrinkRestResult.DRINK_USED -> toast("这杯饮品已饮用。")
                    DrinkRestResult.SAVE_FAILED -> toast("无法保存休息记录，请重试。")
                }
            }.show()
    }

    private fun date(time: Long) = SimpleDateFormat("MM-dd HH:mm", Locale.CHINA).format(Date(time))
    private fun toast(message: String) = Toast.makeText(this, message, Toast.LENGTH_SHORT).show()

    companion object {
        private const val CHOSEN = 0xfffaf0e1.toInt()
        const val TABLE_SESSION = "lounge_table_session"
        private val TABS = listOf(TableTab("酒单", Glyph.DRINK), TableTab("自助调酒", Glyph.CARDS), TableTab("我的饮品", Glyph.LIST))
    }
}
