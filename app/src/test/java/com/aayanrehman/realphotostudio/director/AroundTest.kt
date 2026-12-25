package com.aayanrehman.realphotostudio.director

import com.aayanrehman.realphotostudio.camera.lookDegrees
import com.aayanrehman.realphotostudio.camera.turnTo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AroundTest {
    private val shot = ShotSpec("test", 0.25f..0.45f, 0.3f..0.5f, 0f..12f, wantsSmile = false)
    private val face = FaceReading(0.5f, 0.4f, 0.35f, 0f, 0f, 0f, 0.8f, 0.9f)
    private fun frame(ev: Float = 7f, spot: BrightSpot? = null, around: Around = Around()) =
        FrameReading(listOf(face), LightReading(118f, 110f, ev, spot = spot), around = around)
    private fun words(cue: Cue, reading: FrameReading) = cue.lines(reading).map { it.of(Language.ENGLISH) }

    @Test fun tellsTheUserToRemoveABrightLight() {
        val lamp = BrightSpot(0.85f, 0.2f, 0.02f)
        val night = frame(spot = lamp, around = Around(late = true, nightMode = true))
        assertEquals(Cue.REMOVE_LIGHT, nextCue(night, shot))
        assertEquals("Bright light behind you, on the right. Turn it off", words(Cue.REMOVE_LIGHT, night).first())
        // The front camera shows a mirror picture.
        assertTrue("left" in words(Cue.REMOVE_LIGHT, night.copy(around = night.around.copy(mirror = true))).first())
        assertTrue("curtain" in words(Cue.REMOVE_LIGHT, frame(spot = lamp)).first())
        assertEquals("a very small light is not a problem", Cue.HOLD, nextCue(frame(spot = lamp.copy(size = 0.002f)), shot))
        assertEquals("nobody can remove the day sky", Cue.HOLD, nextCue(frame(13f, lamp), shot))
    }

    @Test fun theAdviceFitsThePlace() {
        val dark = Cue.MORE_LIGHT
        assertTrue("street light" in words(dark, frame(3f, around = Around(late = true, things = setOf(Thing.STREET)))).first())
        assertTrue("lamp" in words(dark, frame(3f, around = Around(late = true, things = setOf(Thing.ROOM)))).first())
        assertTrue("Open the curtain" in words(dark, frame(3f, around = Around(things = setOf(Thing.CURTAIN)))).first())
        assertTrue("laundry" in words(Cue.PLAIN_BACKGROUND, frame(around = Around(things = setOf(Thing.LAUNDRY)))).first())
        assertTrue("sun" in words(Cue.LESS_LIGHT, frame(14f)).first())
        assertFalse("no window at night", Cue.entries.any { cue -> words(cue, frame(3f, around = Around(late = true))).any { "window" in it && "shop" !in it } && cue in setOf(dark, Cue.REMOVE_LIGHT, Cue.USE_LIGHT) })
    }

    @Test fun nightModeNeedsLessLight() {
        assertEquals(Cue.MORE_LIGHT, nextCue(frame(3.5f), shot))
        assertEquals(Cue.HOLD, nextCue(frame(3.5f, around = Around(late = true, nightMode = true)), shot))
        assertEquals("very dark: also ask for a light", Cue.USE_LIGHT, nextCue(frame(1.5f, around = Around(late = true, nightMode = true)), shot))
        assertEquals(Cue.MORE_LIGHT, nextCue(frame(-2f, around = Around(late = true, nightMode = true)), shot))
    }

    @Test fun doesNotSayTheSameWordsAgain() {
        val reading = frame(3f, around = Around(late = true))
        val director = Director(shot)
        val spoken = (0L..25_000L step 100).map { director.update(reading, it) }.filter { it.speak }
            .map { state -> state.cue.lines(reading).let { it[state.turn % it.size] }.of(Language.ENGLISH) }
        assertEquals(3, spoken.size)
        assertEquals("$spoken", 3, spoken.toSet().size)
    }

    @Test fun theUserCanTurnTheAutomaticPhotoOff() {
        val good = frame()
        val director = Director(shot).apply { auto = false }
        val states = (0L..30_000L step 100).map { director.update(good, it) }
        assertFalse(states.any { it.capture || it.holdProgress > 0f })
        assertEquals(Cue.HOLD, states.last().cue)
        assertEquals("Perfect. Take the photo now", Cue.HOLD.lines(good, auto = false).single().of(Language.ENGLISH))
        // After the change, the person gets the full time to be ready.
        director.auto = true
        assertFalse(director.update(good, 30_100).capture)
        assertTrue(director.update(good, 30_100 + Director.HOLD_MS).capture)
    }

    // An artificial room. The window is in direction 3, a shelf in 6, plants in 0, and plain walls in the other directions.
    private fun room(window: Float = 9f, back: RoomLook = RoomLook(6f, 0f, 0.05f, 180f), directions: IntRange = 0..11, change: (Int, RoomLook) -> RoomLook = { _, it -> it }) = RoomScan().apply {
        for (index in directions) repeat(3) {
            val look = when (index) {
                2, 4 -> RoomLook(window - 1.5f, 0.05f, 0.1f)
                3 -> RoomLook(window, 0.25f, 0.1f, things = setOf(Thing.CURTAIN))
                6 -> RoomLook(5.5f, 0f, 0.6f, things = setOf(Thing.SHELF, Thing.LAUNDRY))
                0 -> RoomLook(6f, 0f, 0.3f, 120f, 110f, 115f, setOf(Thing.PLANTS))
                else -> back
            }
            add(index * 30f + it * 4f - 4f, change(index, look))
        }
    }
    private fun RoomPlan.text(kind: PlanKind) = items.firstOrNull { it.kind == kind }?.let { "${it.title.of(Language.ENGLISH)}. ${it.detail.of(Language.ENGLISH)}" }

    @Test fun putsTheWindowBehindTheCamera() {
        val scan = room()
        assertTrue(scan.complete)
        val plan = scan.plan(shot.copy(plainBackground = true), late = false)!!
        println("PLAN ${plan.scores} best ${plan.best} ${plan.items.map { it.title.of(Language.ENGLISH) }}")
        assertEquals("the wall across from the window", 9, plan.best)
        assertEquals(3, plan.light)
        assertEquals("the worst place is in front of the window or the shelf", true, plan.scores.indexOf(plan.scores.minBy { it!! }) in setOf(3, 6))
        assertTrue(plan.text(PlanKind.LIGHT)!!, "window lights the face" in plan.text(PlanKind.LIGHT)!!)
        assertTrue("deep color" in plan.text(PlanKind.CLOTHES)!!)
        assertNull("no pose ideas for a formal photo", plan.text(PlanKind.POSE))
    }

    @Test fun thePlanChangesWithThePlace() {
        // Only the messy side is visible: the app must say what to remove.
        val messy = room(directions = 5..8) { _, look -> look.copy(busy = 0.6f, things = setOf(Thing.LAUNDRY)) }.plan(null, false)!!
        assertTrue(messy.text(PlanKind.BACKGROUND)!!, "laundry" in messy.text(PlanKind.BACKGROUND)!!)
        // The user showed only the window side: close the curtain. At night it is a lamp.
        val window = room(directions = 2..5) { i, look -> if (i == 3) look else look.copy(busy = 0.9f, things = setOf(Thing.SHELF, Thing.JUNK)) }
        assertTrue(window.plan(null, false)!!.text(PlanKind.LIGHT)!!, "Close the curtain" in window.plan(null, false)!!.text(PlanKind.LIGHT)!!)
        assertTrue("Turn off the lamp" in window.plan(null, true)!!.text(PlanKind.LIGHT)!!)

        val night = room { _, _ -> RoomLook(2f, 0f, 0.1f, 40f) }.plan(null, true)!!
        assertTrue("Turn on one more light" in night.text(PlanKind.LIGHT)!!)
        assertTrue("Night mode" in night.text(PlanKind.CAMERA)!!)
        val noon = room { _, look -> look.copy(level = 15f, things = setOf(Thing.SKY, Thing.GARDEN), u = 105f, v = 112f) }.plan(null, false)!!
        assertTrue("Use the shade" in noon.text(PlanKind.LIGHT)!!)
        assertTrue("maroon" in noon.text(PlanKind.CLOTHES)!!)
        assertTrue("garden" in noon.text(PlanKind.BACKGROUND)!!)
        assertNull(RoomScan().plan(null, false))
    }

    @Test fun knowsTheDirectionOfThePhone() {
        val north = floatArrayOf(1f, 0f, 0f, 0f, 0f, -1f, 0f, 1f, 0f)
        val east = floatArrayOf(0f, 0f, -1f, -1f, 0f, 0f, 0f, 1f, 0f)
        assertEquals(0f, lookDegrees(north)!!, 0.1f)
        assertEquals(90f, lookDegrees(east)!!, 0.1f)
        assertNull("flat on a table", lookDegrees(floatArrayOf(1f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 1f)))
        assertEquals("from north to east is a right turn", 90f, turnTo(90f, 0f), 0.1f)
        assertEquals(-20f, turnTo(350f, 10f), 0.1f)
        assertEquals(20f, turnTo(10f, 350f), 0.1f)
        assertEquals(0, RoomScan.sectorOf(355f))
        assertNotNull(Thing.of("Laundry"))
    }

    @Test fun oneWrongFrameIsIgnored() {
        val scan = RoomScan()
        val plain = RoomLook(8f, 0f, 0.05f, 128f)
        repeat(3) { i -> scan.add(0f, if (i == 1) plain.copy(things = setOf(Thing.STAIRS)) else plain) }
        repeat(3) { scan.add(30f, plain) }
        val plan = scan.plan(null, false)!!
        assertTrue("one noisy frame must not add stairs", Thing.STAIRS !in plan.looks[0]!!.things)
    }

    @Test fun quickTurnConfirmsThingWithNeighbour() {
        val scan = RoomScan()
        val plain = RoomLook(8f, 0f, 0.05f, 128f)
        val chair = plain.copy(things = setOf(Thing.CHAIR))
        // Seen once in sector 0 and once in neighbour sector 1 during a quick turn.
        scan.add(0f, chair)
        scan.add(0f, plain)
        scan.add(0f, plain)
        scan.add(30f, chair)
        scan.add(30f, plain)
        scan.add(30f, plain)
        // One sudden exposure spike in sector 0 must not corrupt the median level.
        scan.add(0f, plain.copy(level = 16f))
        val plan = scan.plan(null, false)!!
        assertTrue("neighbour sighting confirms chair", Thing.CHAIR in plan.looks[0]!!.things)
        assertTrue("neighbour sighting confirms chair in next sector", Thing.CHAIR in plan.looks[1]!!.things)
        assertEquals(8f, plan.looks[0]!!.level, 0.1f)
    }
}
