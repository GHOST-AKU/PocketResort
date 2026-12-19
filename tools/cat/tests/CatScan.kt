package app.swiss.baccarat

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.os.SystemClock
import android.view.*
import android.widget.TextView
import app.swiss.baccarat.table.BaccaratActivity
import java.io.DataOutputStream
import java.io.File
import java.time.Duration
import org.junit.Assert.*
import org.junit.Before
import org.robolectric.shadows.ShadowChoreographer
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.*

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="zh-rCN-w1024dp-h640dp-land-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CatScan {
    val app get() = RuntimeEnvironment.getApplication()
    private val out = File(System.getProperty("cat.proofs.dir", "/tmp/living"), "native").apply { mkdirs() }
    fun oldFile(cats: Long=1) {
        DataOutputStream(File(app.filesDir,"chip_account_v1").outputStream()).use {
            it.writeLong(998812L)
            it.writeInt(if (cats>0) 1 else 0)
            if(cats>0) { it.writeUTF("cat"); it.writeLong(cats) }
        }
    }

    @Before fun configureFrames() { ShadowChoreographer.setFrameDelay(Duration.ofMillis(16)) }
    private fun idle(ms:Long) = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms))
    fun views(v:View):List<View> = listOf(v)+if(v is ViewGroup)(0 until v.childCount).flatMap { views(v.getChildAt(it)) } else emptyList()
    fun layout(activity: Activity, w:Int=1024,h:Int=640): ViewGroup {
        val root=activity.findViewById<ViewGroup>(android.R.id.content)
        repeat(3) {
            root.measure(View.MeasureSpec.makeMeasureSpec(w,1073741824),View.MeasureSpec.makeMeasureSpec(h,1073741824))
            root.layout(0,0,w,h)
            root.viewTreeObserver.dispatchOnGlobalLayout()
            shadowOf(Looper.getMainLooper()).idle()
        }
        return root
    }

    fun save(v: View, name:String) {
        val bmp=Bitmap.createBitmap(v.width,v.height,Bitmap.Config.ARGB_8888)
        v.draw(Canvas(bmp))
        File(out,"$name.png").outputStream().use{bmp.compress(Bitmap.CompressFormat.PNG,100,it)}
        bmp.recycle()
    }

    @Test fun wide() = scan(1024,640)
    @Test @Config(qualifiers="zh-rCN-w393dp-h785dp-port-mdpi") fun phone()=scan(393,785)
    @Test @Config(qualifiers="zh-rCN-w320dp-h568dp-port-mdpi") fun mini()=scan(320,568)
    @Test @Config(qualifiers="zh-rCN-w820dp-h384dp-land-mdpi") fun shortScreen()=scan(820,384)
    fun scan(w:Int,h:Int) {
        oldFile(3)
        val rooms = listOf(CatRoomActivity::class.java,MainActivity::class.java,RewardsActivity::class.java,
            LoungeActivity::class.java,BaccaratActivity::class.java)
        for (cl in rooms) {
            val ctl=Robolectric.buildActivity(cl).setup()
            ctl.windowFocusChanged(true)
            val host=ctl.get()
            val root=layout(host,w,h)
            val cat=views(root).filterIsInstance<CatSprite>().single()
            val places = CatSurvey(host,host.catLayer!!).measure(root)
            File(out,"$w.log").appendText("${cl.simpleName}: $places\n")
            if(host.currentChipSession()!=null) {
                assertFalse(cat.isShown)
                idle(host.currentChipSession()!!.catVisits.delay(SystemClock.uptimeMillis())+1800)
            } else idle(1850)
            layout(host,w,h)
            save(root,"$w-${cl.simpleName}")
            val layer = host.catLayer!!
            fun field(name:String): Any? = CatLayer::class.java.getDeclaredField(name).let { it.isAccessible=true;it.get(layer) }
            assertTrue("${cl.simpleName} $w: $places active=${field("active")} zone=${field("zone")} " +
                "forced=${field("forced")} until=${field("visitUntil")} clock=${SystemClock.uptimeMillis()} " +
                "delay=${host.currentChipSession()?.catVisits?.delay(SystemClock.uptimeMillis())} visibility=${cat.visibility}",cat.isShown)
            ctl.pause().stop().destroy()
        }
    }

    @Test fun legacyDuplicatesStayInHistoryWithoutAnotherDebit() {
        oldFile(3)
        val previous = ChipAccount.rewards(app)
        assertTrue(previous.hasCat)
        assertEquals(RedemptionResult.ALREADY_OWNED, ChipAccount.redeem(app, Reward.CAT))
        assertEquals(previous, ChipAccount.rewards(app))
    }

    @Test fun profileChangesStaySeparateFromTheWallet() {
        oldFile()
        val previous = ChipAccount.rewards(app)
        val preferences = ResortPreferences(app)
        preferences.catName = "  阿福  "
        for (coat in CatCoat.entries) {
            preferences.coat = coat
            assertEquals(coat, ResortPreferences(app).coat)
            assertEquals("阿福", ResortPreferences(app).catName)
        }
        preferences.catName = " "
        assertEquals("小满", ResortPreferences(app).catName)
        assertEquals(previous, ChipAccount.rewards(app))
    }

    @Test fun realAccountOldAndNewWallets() {
        oldFile(0)
        assertFalse(ChipAccount.rewards(app).hasCat)
        val noCat=Robolectric.buildActivity(MainActivity::class.java).setup()
        assertNull(noCat.get().catLayer)
        noCat.pause().stop().destroy()
        assertEquals(RedemptionResult.SUCCESS,ChipAccount.redeem(app,Reward.CAT))
        assertEquals(RedemptionResult.ALREADY_OWNED,ChipAccount.redeem(app,Reward.CAT))
        val balance=ChipAccount.balance(app)
        assertEquals(998812L - 88800L,balance)
        assertEquals(1L,ChipAccount.rewards(app).owned(Reward.CAT))
        val account=ChipAccount.enter(app,"a",null,{it},{it})
        val gift=CatFind(1,1_700_000_000_000,3,Corner.CARPET)
        assertTrue(ChipAccount.recordFind(account,gift))
        assertFalse(ChipAccount.recordFind(account,gift))
        assertEquals(0L,ChipAccount.collectFinds(app))
        assertEquals(balance,ChipAccount.balance(app))
        assertTrue(account.save(balance-200))
        assertSame(account,ChipAccount.enter(app,"a",account.id,{it},{it}))
        assertEquals(300L,ChipAccount.rewards(app).cat.pending)
        assertTrue(ChipAccount.recordFind(account,gift.copy(id=2,at=gift.at+300_000)))
        val second=ChipAccount.enter(app,"b",null,{it},{it})
        assertEquals(balance+400L,second.balance)
        assertFalse(ChipAccount.recordFind(second,gift))
        assertFalse(account.save(balance))
        assertTrue(ChipAccount.recordFind(second,gift.copy(id=3,at=gift.at+600_000)))
        ChipAccount.leave(second)
        // Simulate cold boot by reading a real on-disk account with no live table.
        val lobby=Robolectric.buildActivity(MainActivity::class.java).setup()
        lobby.windowFocusChanged(true)
        val root=layout(lobby.get())
        idle(1700)
        assertEquals(balance+700,ChipAccount.balance(app))
        assertEquals(0,ChipAccount.collectFinds(app))
        save(root,"credited")
        assertEquals(1,views(root).filterIsInstance<CatLayer>().size)
        lobby.pause().resume()
        assertEquals(balance+700,ChipAccount.balance(app))
        lobby.pause().stop().destroy()
        assertEquals(1L,ChipAccount.rewards(app).owned(Reward.CAT))
    }

    @Test fun hiddenOrStillCatKeepsTheGiftAndAccessibleNotice() {
        for ((show,animate) in listOf(false to true,true to false)) {
            oldFile()
            ResortPreferences(app).apply { showCat=show; catMotion=animate }
            val table=Robolectric.buildActivity(BaccaratActivity::class.java).setup()
            table.windowFocusChanged(true)
            val host=table.get()
            val root=layout(host)
            val visits=host.currentChipSession()!!.catVisits
            val seed=(0..1000).first { candidate ->
                val random=kotlin.random.Random(candidate)
                random.nextInt(60,121)
                random.nextInt(4)==0
            }
            CatVisits::class.java.getDeclaredField("random").apply { isAccessible=true }
                .set(visits,kotlin.random.Random(seed))
            idle(visits.delay(SystemClock.uptimeMillis())+100)
            layout(host)
            val find=ChipAccount.rewards(app).cat.pending
            assertTrue(find in 100..500)
            val cat=views(root).filterIsInstance<CatSprite>().single()
            assertEquals(show,cat.isShown)
            val notice=views(root).filterIsInstance<TextView>().first {
                it.isShown && it.contentDescription?.toString()?.contains("入账")==true
            }
            assertEquals(View.ACCESSIBILITY_LIVE_REGION_POLITE,notice.accessibilityLiveRegion)
            host.finish()
            table.pause().stop().destroy()
            val lobby=Robolectric.buildActivity(MainActivity::class.java).setup()
            assertEquals(998812L+find,ChipAccount.balance(app))
            assertEquals(0,ChipAccount.collectFinds(app))
            lobby.pause().stop().destroy()
        }
    }

    @Test fun corruptWalletIsNotOverwrittenOnCollection() {
        val file=File(app.filesDir,"chip_account_v1")
        val broken=byteArrayOf(0,1,2,3,4,5,6,7,8,9,10)
        file.writeBytes(broken)
        assertEquals(0,ChipAccount.collectFinds(app))
        assertArrayEquals(broken,file.readBytes())
    }

    @Test fun focusConfigurationAndDialog() {
        oldFile()
        val table=Robolectric.buildActivity(BaccaratActivity::class.java).setup()
        table.windowFocusChanged(true)
        layout(table.get())
        val session=table.get().currentChipSession()!!
        val before=session.catVisits.remaining
        idle(5300)
        table.windowFocusChanged(false)
        val left=session.catVisits.remaining
        assertTrue(left in before-5600..before-5000)
        assertFalse(table.get().catLayer!!.isShown)
        idle(150_000)
        assertEquals(left,session.catVisits.remaining)
        table.windowFocusChanged(true)
        idle(500)
        table.recreate()
        table.windowFocusChanged(true)
        val root=layout(table.get())
        assertSame(session,table.get().currentChipSession())
        assertTrue(session.catVisits.remaining in left-900..left)
        assertEquals(1,views(root).filterIsInstance<CatLayer>().size)
        table.pause()
        assertNull(table.get().catLayer)
        table.stop().destroy()
    }

    @Test fun disabledAndHidden() {
        oldFile()
        ResortPreferences(app).catMotion=false
        val room=Robolectric.buildActivity(CatRoomActivity::class.java).setup()
        room.windowFocusChanged(true)
        val root=layout(room.get())
        val cat=views(root).filterIsInstance<CatSprite>().single()
        assertTrue(cat.isShown)
        assertFalse(room.get().catLayer!!.interactive)
        assertEquals(View.IMPORTANT_FOR_ACCESSIBILITY_YES,cat.importantForAccessibility)
        assertTrue(cat.contentDescription.toString().contains("动画已暂停"))
        idle(16000)
        assertTrue(cat.isShown)
        room.pause()
        ResortPreferences(app).showCat=false
        room.resume().windowFocusChanged(true)
        layout(room.get())
        assertFalse(views(root).filterIsInstance<CatSprite>().single().isShown)
        room.pause().stop().destroy()
    }
}
