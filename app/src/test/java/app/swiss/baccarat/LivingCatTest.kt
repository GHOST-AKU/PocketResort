package app.swiss.baccarat

import java.io.*
import kotlin.math.abs
import kotlin.random.Random
import org.junit.Assert.*
import org.junit.Test

class LivingCatTest {
    private val home = CatSpace("test",0f,0f,640f,416f,346f,2.6f,286f)
    @Test fun appearanceUsesOnlyActiveTime() {
        val visits = CatVisits(Random(1))
        assertTrue(visits.remaining in 60_000..120_000)
        assertFalse(visits.due(900_000))
        visits.resume(100)
        val start = visits.remaining
        visits.pause(20_100)
        assertEquals(start-20_000, visits.remaining)
        assertFalse(visits.due(990_000))
        visits.resume(1_000_000)
        visits.resume(1_010_000)
        val next=1_000_000+start-20_000
        assertFalse(visits.due(next-1))
        assertTrue(visits.due(next))
        assertFalse(visits.due(next))
        assertTrue(visits.remaining in 60_000..120_000)
    }

    @Test fun visitWaitsForTheTableAndSurvivesPause() {
        val visits = CatVisits(Random(10))
        visits.resume(100)
        val due = 100 + visits.remaining
        assertFalse(visits.due(due, busy = true))
        assertEquals(250L, visits.delay(due))
        visits.pause(due + 30)
        visits.resume(due + 200_000)
        assertFalse(visits.due(due + 200_001, busy = true))
        assertTrue(visits.due(due + 200_002, busy = false))
        assertFalse(visits.due(due + 200_003, busy = false))
    }

    @Test fun seededGiftRuleAndCooldown() {
        val visits = CatVisits(Random(30))
        val all = List(10_000) { visits.draw(CatLedger(), 1000) }.filterNotNull()
        assertTrue(all.size in 2330..2670)
        assertEquals((1..5).toSet(),all.map { it.chips }.toSet())
        val ledger=CatLedger().withFind(all[0])!!
        assertFalse(ledger.accepts(999))
        assertNull(ledger.withFind(all[0].copy(id=2, at=300999)))
        assertNull(ledger.withFind(all[0].copy(at=301000)))
        assertNull(ledger.copy(pending=0).withFind(all[0]))
        assertNotNull(ledger.withFind(all[0].copy(id=2, at=301000)))
    }

    @Test fun receiptTailCoexistsWithOldAccounts() {
        val legacy = DataInputStream(ByteArrayInputStream(byteArrayOf()))
        assertEquals(CatLedger(), legacy.readCatLedger())
        val receipt = CatLedger().withFind(CatFind(1,50,5,Corner.SOFA))!!
            .withFind(CatFind(2,300050,3,Corner.PIANO))!!
        val bytes = ByteArrayOutputStream()
        DataOutputStream(bytes).writeCatLedger(receipt)
        val restored=DataInputStream(ByteArrayInputStream(bytes.toByteArray())).readCatLedger()
        assertEquals(receipt,restored)
        assertEquals(800L,restored.pending)
        assertEquals(3L,restored.copy(pending=0).nextId)
    }

    @Test fun measureSafeCorridors() {
        assertEquals(listOf(80..134,246..279),CatSpace.gaps(80,280,listOf(150..240,140..217),5))
        assertNull(CatSpace.ledge("tiny",1f,1f,19f,20f,1f,1f))
        assertTrue(CatSpace.ledge("phone",1f,0f,48f,45f,1f,1f)!!.small)
        for (width in 20..1024 step 4) for (height in listOf(30,49,58,65,90)) {
            val space=CatSpace.ledge("x",0f,0f,width.toFloat(),height.toFloat(),1f,.95f) ?: continue
            assertTrue(space.start <= space.end)
            assertTrue(space.x(.1f) in space.start..space.end)
            val side = if (space.small) 21 else 43
            assertTrue(space.end + side*space.scale <= width+.001f)
            assertTrue(space.floor >= (if(space.small) 36 else 54)*space.scale)
        }
    }

    @Test fun everyActionKeepsFramesInsideAtlasAndSafeSurface() {
        val memory=CatMemory()
        val life=CatLife(memory,Random(12))
        life.enter(home,0,true,false)
        val poses=mutableSetOf<CatPose>()
        for (t in 0L..180_000L step 17) {
            val frame=life.sample(t)!!
            poses.add(frame.pose)
            assertTrue(frame.index in 0 until frame.pose.count)
            assertTrue(frame.x in home.start-.01f..home.end+.01f)
            assertTrue(frame.y>=home.top+54*home.scale)
            assertTrue(frame.y<=home.floor+.01f)
        }
        assertTrue(CatPose.SLEEP in poses)
        assertTrue(CatPose.JUMP in poses)
    }

    @Test fun handsAndAutonomousVisitsDoNotNeedAnAccount() {
        val life=CatLife(CatMemory(),Random(4))
        life.enter(home,0,false,false,true)
        assertEquals(CatPose.PEEK,life.sample(400)?.pose)
        assertTrue((0..150).mapNotNull { life.sample(it*50L)?.pose }.contains(CatPose.GIFT))
        assertNull(life.sample(8900))
        life.enter(home,9000,true,false)
        life.pet(11000,true)
        assertEquals(CatPose.SMILE,life.sample(11001)?.pose)
        assertEquals(CatPose.ROLL,life.sample(12400)?.pose)
        life.drop(13000,home,1000f,290f)
        assertEquals(home.rail,life.sample(13600)!!.y,.01f)
        life.enter(home,15000,true,true)
        val frozen=life.sample(15000)
        life.pet(16800,false)
        assertEquals(frozen,life.sample(40000))
    }

    @Test fun crossingPagesKeepsTheSameResidentWithoutHoldingAView() {
        val resident=CatMemory(fraction=.23f,leftward=true,asleep=true)
        val first=CatLife(resident,Random(7))
        first.enter(home,1_000,true,false)
        val before=first.sample(1_020)!!
        val nextSpace=CatSpace("other",0f,0f,360f,200f,180f,1.4f)
        val next=CatLife(resident,Random(8))
        next.enter(nextSpace,2_000,true,false)
        val after=next.sample(2_020)!!
        assertEquals(CatPose.SLEEP,before.pose)
        assertEquals(CatPose.SLEEP,after.pose)
        assertTrue(after.leftward)
        assertEquals(.23f,resident.fraction,.001f)
    }

    @Test fun interactionNeverChangesTheGiftDraw() {
        val first=CatVisits(Random(77))
        val second=CatVisits(Random(77))
        val life=CatLife(CatMemory(),Random(25))
        life.enter(home,0,true,false)
        val ledger=CatLedger()
        repeat(300) {
            val now=1_000L+it*1000L
            life.pet(now,it%2==0)
            if (it%3==0) life.call(now)
            assertEquals(first.draw(ledger,now),second.draw(ledger,now))
        }
    }

    @Test fun takeOffAndLandingArePlanted() {
        val jump=CatBeat(CatPose.JUMP,1000,400f,home.floor)
        fun key(ms:Long) = jump.frame(ms,160f,home.floor,false,home)
        assertEquals(160f,key(210).x,0f)
        assertEquals(400f,key(660).x,.01f)
        assertTrue(key(430).y < home.floor-16)
        assertTrue(abs(key(435).y-key(440).y)<1)
        assertTrue(key(811).impulse>.85f)
    }
}
