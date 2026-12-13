package app.swiss.baccarat

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import app.swiss.baccarat.table.BaccaratActivity
import java.io.DataOutputStream
import java.io.File
import java.time.Duration
import kotlin.math.abs
import org.junit.Assert.*
import org.junit.Before
import org.robolectric.shadows.ShadowChoreographer
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="zh-rCN-w1024dp-h640dp-land-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CatInteractionTest {
    private val out = File(System.getProperty("cat.proofs.dir", "/tmp/living"), "frames").apply { mkdirs() }
    private val app get() = RuntimeEnvironment.getApplication()
    private fun adopt() {
        DataOutputStream(File(app.filesDir,"chip_account_v1").outputStream()).use {
            it.writeLong(1_000_000)
            it.writeInt(1)
            it.writeUTF("cat")
            it.writeLong(1)
        }
    }
    @Before fun configureFrames() { ShadowChoreographer.setFrameDelay(Duration.ofMillis(16)) }
    private fun idle(ms:Long) = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms))
    private fun views(v:View): List<View> = listOf(v) +
        if (v is ViewGroup) (0 until v.childCount).flatMap { views(v.getChildAt(it)) } else emptyList()
    private fun layout(a:Activity,w:Int=1024,h:Int=640):ViewGroup {
        val root=a.findViewById<ViewGroup>(android.R.id.content)
        repeat(2) {
            root.measure(View.MeasureSpec.makeMeasureSpec(w,1073741824),View.MeasureSpec.makeMeasureSpec(h,1073741824))
            root.layout(0,0,w,h)
            root.viewTreeObserver.dispatchOnGlobalLayout()
            shadowOf(Looper.getMainLooper()).idle()
        }
        return root
    }
    private fun frame(root:View,n:Int,folder:File=out) {
        val image=Bitmap.createBitmap(root.width,root.height,Bitmap.Config.ARGB_8888)
        root.draw(Canvas(image))
        File(folder,"frame%04d.png".format(n)).outputStream().use { image.compress(Bitmap.CompressFormat.PNG,100,it) }
        image.recycle()
    }
    private fun action(layer: CatLayer): CatPose? {
        val field=CatLayer::class.java.getDeclaredField("life")
        field.isAccessible=true
        return (field.get(layer) as CatLife).action
    }
    private fun point(cat:CatSprite):Pair<Float,Float> {
        var best:Pair<Float,Float>?=null
        var distance=Float.MAX_VALUE
        for (y in 0 until cat.height step 2) for (x in 0 until cat.width step 2) {
            if (!cat.hit(x.toFloat(),y.toFloat())) continue
            val d=abs(x-cat.width*.5f)+abs(y-cat.height*.45f)
            if (d<distance) { distance=d;best=Pair(x.toFloat()+cat.x,y.toFloat()+cat.y) }
        }
        return best ?: error("No touchable cat pixels")
    }
    private fun tap(root:View,x:Float,y:Float) {
        val start=SystemClock.uptimeMillis()
        for (action in listOf(MotionEvent.ACTION_DOWN,MotionEvent.ACTION_UP)) {
            val event=MotionEvent.obtain(start,SystemClock.uptimeMillis(),action,x,y,0)
            assertTrue("tap $action at $x,$y", root.dispatchTouchEvent(event))
            event.recycle()
        }
        shadowOf(Looper.getMainLooper()).idle()
    }
    private fun stroke(root:View,x:Float,y:Float) {
        val start=SystemClock.uptimeMillis()
        for ((action,shift) in listOf(MotionEvent.ACTION_DOWN to 0f,MotionEvent.ACTION_MOVE to 26f,MotionEvent.ACTION_UP to 26f)) {
            val event=MotionEvent.obtain(start,SystemClock.uptimeMillis(),action,x+shift,y,0)
            assertTrue(root.dispatchTouchEvent(event))
            event.recycle()
        }
    }
    private fun position(v:View):Pair<Float,Float> {
        val xy=IntArray(2)
        v.getLocationInWindow(xy)
        return Pair(xy[0]+v.width/2f,xy[1]+v.height/2f)
    }

    @Test fun touchPassThroughAndCaptureActualAnimation() {
        adopt()
        val ctl=Robolectric.buildActivity(CatRoomActivity::class.java).setup()
        ctl.windowFocusChanged(true)
        val host=ctl.get()
        val root=layout(host)
        idle(1900)
        val cat=views(root).filterIsInstance<CatSprite>().single()
        val layer=host.catLayer!!
        assertFalse(cat.hit(0f,0f))
        assertTrue(cat.isShown)
        val (x,y)=point(cat)
        tap(root,x,y)
        assertEquals(CatPose.TOUCH,action(layer))
        for (i in 0..179) {
            if (i==40) {
                val (a,b)=point(cat)
                stroke(root,a,b)
                assertEquals(CatPose.SMILE,action(layer))
            }
            if (i==112) {
                val button=views(root).filterIsInstance<Button>().single { it.contentDescription=="唤它过来" }
                val (a,b)=position(button)
                tap(root,a,b)
                assertEquals(CatPose.PERK,action(layer))
            }
            idle(50)
            frame(root,i)
        }
        // A long press lifts the articulated body; release onto the upper rail.
        val (a,b)=point(cat)
        val start=SystemClock.uptimeMillis()
        var event=MotionEvent.obtain(start,start,MotionEvent.ACTION_DOWN,a,b,0)
        assertTrue(root.dispatchTouchEvent(event));event.recycle()
        idle(400)
        event=MotionEvent.obtain(start,SystemClock.uptimeMillis(),MotionEvent.ACTION_MOVE,a+20,b-70,0)
        assertTrue(root.dispatchTouchEvent(event));event.recycle()
        event=MotionEvent.obtain(start,SystemClock.uptimeMillis(),MotionEvent.ACTION_UP,a+20,b-70,0)
        assertTrue(root.dispatchTouchEvent(event));event.recycle()
        assertEquals(CatPose.JUMP,action(layer))
        idle(700)
        frame(root,180)
        ctl.pause().stop().destroy()
    }

    @Test fun captureTableVisitAndReceipt() {
        adopt()
        val ctl=Robolectric.buildActivity(BaccaratActivity::class.java).setup()
        ctl.windowFocusChanged(true)
        val host=ctl.get()
        val root=layout(host)
        val visits=host.currentChipSession()!!.catVisits
        // Reproducible draw for the test; the production generator remains independent.
        val seed=(0..1000).first { candidate ->
            val r=kotlin.random.Random(candidate)
            r.nextInt(60,121)
            r.nextInt(4)==0
        }
        val random=CatVisits::class.java.getDeclaredField("random")
        random.isAccessible=true
        random.set(visits,kotlin.random.Random(seed))
        idle(visits.delay(SystemClock.uptimeMillis())+100)
        layout(host)
        val account=ChipAccount.rewards(app)
        assertTrue(views(root).filterIsInstance<CatSprite>().single().isShown)
        assertTrue(views(root).filterIsInstance<android.widget.TextView>().any {
            it.isShown && it.text.toString().contains("筹码") && it.text.toString().contains("入账")
        })
        assertTrue(account.cat.pending in 100..500)
        assertEquals(1_000_000L,account.balance)
        val output=File(out.parentFile,"tableframes").apply { mkdirs() }
        for (i in 0..119) {
            idle(50)
            frame(root,i,output)
        }
        assertEquals(account.cat.pending,ChipAccount.rewards(app).cat.pending)
        host.finish()
        ctl.pause().stop().destroy()
    }

    private fun checkedRooms(w:Int,h:Int) {
        adopt()
        for (room in ResortRoom.entries.filter { it.table }) {
            val ctl=Robolectric.buildActivity(room.destination).setup()
            ctl.windowFocusChanged(true)
            val host=ctl.get() as ChipSessionActivity
            val root=layout(host,w,h)
            val surface=CatSurvey(host,host.catLayer!!).measure(root)
            assertNotNull("survey ${room.title}",surface)
            assertTrue(surface!!.paths.all { it.key=="header" || it.key=="status" })
            assertTrue("no safe area for ${room.title} at ${w}x$h",surface.paths.isNotEmpty())
            val session=host.currentChipSession()!!
            idle(session.catVisits.delay(SystemClock.uptimeMillis())+1800)
            layout(host,w,h)
            val cat=views(root).filterIsInstance<CatSprite>().single()
            File(out.parentFile,"native/games-$w.log").apply {
                parentFile?.mkdirs()
                appendText("${room.title} ${surface.paths.map { it.key }} shown=${cat.isShown}\n")
            }
            if (cat.isShown) {
                val origin=IntArray(2);cat.getLocationInWindow(origin)
                for (button in views(root).filterIsInstance<Button>().filter { it.isShown }) {
                    val b=IntArray(2);button.getLocationInWindow(b)
                    val lx=(b[0]-origin[0]).coerceAtLeast(0)
                    val rx=(b[0]+button.width-origin[0]).coerceAtMost(cat.width)
                    val ty=(b[1]-origin[1]).coerceAtLeast(0)
                    val by=(b[1]+button.height-origin[1]).coerceAtMost(cat.height)
                    for (y in ty until by step 2) for (x in lx until rx step 2) {
                        assertFalse("${room.title} overlaps ${button.contentDescription}",cat.hit(x.toFloat(),y.toFloat()))
                    }
                }
            }
            host.finish()
            ctl.pause().stop().destroy()
        }
    }
    @Test fun allTablesWide() = checkedRooms(1024,640)
    @Test @Config(qualifiers="zh-rCN-w393dp-h785dp-port-mdpi") fun allTablesPortrait() = checkedRooms(393,785)
    @Test @Config(qualifiers="zh-rCN-w320dp-h568dp-port-mdpi") fun allTablesNarrow() = checkedRooms(320,568)
    @Test @Config(qualifiers="zh-rCN-w393dp-h785dp-port-xhdpi") fun allTablesHighDensity() = checkedRooms(786,1570)
}
