package app.swiss.baccarat

import app.swiss.baccarat.CatPose.*
import kotlin.math.*
import kotlin.random.Random

/** A short choreography queue. Only this class makes behavioural choices.
 * Calls here cannot roll a gift or change the table timer. */
internal class CatLife(
    val memory: CatMemory,
    private val random: Random = Random(java.util.Random().nextLong()),
) {
    private val sequence = ArrayDeque<CatBeat>()
    private var x = 0f
    private var y = 0f
    private var start = 0L
    private var left = memory.leftward
    private var previous = SIT
    private var resident = false
    private var reduced = false
    private var carrying = false
    private var sleepAt = 0L
    private var activeUntil = 0L
    private var lastLook = -2000L
    var surface: CatSpace? = null
        private set
    val done get() = sequence.isEmpty()
    val action get() = sequence.firstOrNull()?.pose

    private fun add(p: CatPose, ms: Long, tx: Float = sequence.lastOrNull()?.target ?: x,
                    ty: Float = sequence.lastOrNull()?.height ?: y, loops: Int = 1, reverse: Boolean = false,
                    door: Int = 0) {
        sequence.add(CatBeat(p, ms, tx, ty, loops, reverse, door))
    }

    fun enter(zone: CatSpace, time: Long, home: Boolean, still: Boolean, gift: Boolean = false) {
        surface = zone
        resident = home
        reduced = still
        carrying = gift
        sequence.clear()
        start = time
        x = zone.x(memory.fraction)
        y = zone.floor
        sleepAt = time + random.nextLong(28_000, 54_000)
        activeUntil = time + 8700
        val face = if (gift) PEEKGIFT else PEEK
        if (still) {
            add(if (zone.small || !home) face else if (memory.asleep) SLEEP else SIT, if (home) 86_400_000 else 6700)
            return
        }
        if (home && memory.asleep && !zone.small) {
            add(SLEEP, 6000, loops = 2)
            return
        }
        add(PEEK, 640, door = 1)
        add(face, if (zone.small) 2750 else 640)
        if (zone.small) {
            if (!home) leave()
            return
        }
        if (!home) {
            if (zone.canJump) {
                add(JUMP, 735, zone.x(if (x > zone.x(.5f)) .15f else .85f))
                if (random.nextBoolean()) add(JUMP, 705, zone.x(.49f))
            } else if (zone.length > 15 * zone.scale) {
                travel(zone, zone.x(if (left) .12f else .88f))
            }
            add(if (gift) GIFT else WASH, if (gift) 3200 else 2180, loops = if (gift) 2 else 1)
            leave()
        } else {
            add(SETTLE, 330, reverse = true)
            add(if (zone.drapes) SILL else SIT, 2120)
            add(BLINK, 280)
        }
    }

    fun hide(now: Long) {
        interrupt(now)
        resident = false
        activeUntil = now + 1200
        leave()
    }

    private fun leave() {
        add(PEEK, 350)
        add(PEEK, 500, door = -1)
    }

    private fun travel(zone: CatSpace, target: Float) {
        val units = abs(target - x) / zone.scale
        val run = units > 118 && random.nextBoolean()
        val steps = (units / if (run) 34 else 21).roundToInt().coerceIn(1, 11)
        add(if (carrying) CARRY else if (run) RUN else WALK, steps * (if (run) 370L else 610L), target, loops = steps)
    }

    private fun idle(zone: CatSpace, now: Long) {
        if (!resident) return
        if (reduced) {
            add(if (zone.small) PEEK else SIT, 86_400_000)
            return
        }
        if (zone.small) {
            add(PEEK, 3800)
            if (random.nextBoolean()) {
                add(PEEK, 450, door = -1)
                add(PEEK, 550, door = 1)
            }
            return
        }
        if (memory.asleep) {
            if (now < sleepAt + 26_000) { add(SLEEP, 6300, loops = 2); return }
            memory.asleep = false
            add(WAKE, 1140)
            add(STRETCH, 2030)
            add(SETTLE, 400, reverse = true)
            sleepAt = now + random.nextLong(32_000, 72_000)
            return
        }
        if (now >= sleepAt) {
            add(YAWN, 1520)
            add(SETTLE, 500)
            add(SLEEP, 6100, loops = 2)
            memory.asleep = true
            return
        }
        val other = zone.x(if (x > zone.x(.5f)) random.nextFloat()*.32f else .68f+random.nextFloat()*.32f)
        when (random.nextInt(12)) {
            0, 1, 2 -> if (zone.canJump) {
                add(JUMP, 770, other, if (y == zone.floor) zone.rail else zone.floor)
            } else if (zone.length > 22 * zone.scale) travel(zone, other)
            3, 4 -> if (zone.length > 22 * zone.scale) travel(zone, other)
            5 -> { add(TURN, 480); add(BACK, 2660); add(TURN, 560, reverse = true) }
            6 -> { add(SETTLE, 420); add(LOAF, 2110); add(ROLL, 1490); add(SETTLE, 460, reverse = true) }
            7 -> { add(YAWN, 1420); add(SETTLE, 365); add(STRETCH, 1850); add(SETTLE, 400, reverse = true) }
            8, 9 -> if (previous != WASH) add(WASH, 2400)
            else -> add(OBSERVE, 1640)
        }
        if (random.nextBoolean()) add(BLINK, 245)
        add(if (zone.drapes && random.nextBoolean()) SILL else SIT, random.nextLong(1800, 3200))
    }

    fun sample(now: Long): CatFrame? {
        val zone = surface ?: return null
        if (!resident && now > activeUntil) sequence.clear()
        while (sequence.isNotEmpty()) {
            val beat = sequence.first()
            if (beat.target != x) left = beat.target < x
            if (now - start < beat.duration) {
                val frame = beat.frame(if (reduced) 0 else now - start, x, y, left, zone)
                memory.leftward = left
                if (zone.length > 0) memory.fraction = ((frame.x - zone.start) / zone.length).coerceIn(0f, 1f)
                return frame
            }
            previous = beat.pose
            x = beat.target
            y = beat.height
            sequence.removeFirst()
            start += beat.duration
            if (done && resident) {
                start = now
                idle(zone, now)
            }
        }
        return null
    }

    private fun interrupt(now: Long) {
        sample(now)?.let { x = it.x; y = it.ground }
        sequence.clear()
        start = now
    }

    fun gaze(now: Long, towardLeft: Boolean) {
        if (reduced || memory.asleep || now - lastLook < 1350 || action !in listOf(SIT, SILL, LOAF)) return
        interrupt(now)
        left = towardLeft
        lastLook = now
        add(OBSERVE, 1030)
        add(SIT, 1640)
        if (!resident) leave()
    }

    fun pet(now: Long, stroke: Boolean) {
        val zone = surface ?: return
        if (done || reduced) return
        val sleeping = action == SLEEP || action == WAKE
        interrupt(now)
        if (zone.small) {
            add(PEEK, 850)
        } else if (sleeping && !stroke) {
            add(WAKE, 845)
            add(SLEEP, 4140)
        } else {
            memory.asleep = false
            sleepAt = now + 42_000
            add(if (stroke) SMILE else TOUCH, 860)
            if (stroke && resident) {
                add(SETTLE, 320)
                add(ROLL, 1360)
                add(SETTLE, 420, reverse = true)
            }
            add(SIT, 2050)
        }
        if (!resident) leave()
    }

    fun drop(now: Long, zone: CatSpace, at: Float, above: Float) {
        if (reduced || zone.small) return
        interrupt(now)
        surface = zone
        memory.asleep = false
        sleepAt = now + 34_000
        x = at.coerceIn(zone.start, zone.end)
        y = above.coerceIn(zone.top + 56 * zone.scale, zone.floor)
        add(JUMP, 545, x, zone.closest(above))
        add(TOUCH, 820)
        add(SIT, 1920)
        if (!resident) leave()
    }

    fun call(now: Long) {
        val zone = surface ?: return
        if (zone.small || reduced) return
        interrupt(now)
        memory.asleep = false
        sleepAt = now + 38_000
        add(PERK, 550)
        val dest = zone.x(if (x > zone.x(.50f)) .18f else .82f)
        if (zone.canJump) add(JUMP, 805, dest, if (y == zone.floor) zone.rail else zone.floor)
        else travel(zone, dest)
        add(SMILE, 1120)
        add(WASH, 2200)
    }
}
