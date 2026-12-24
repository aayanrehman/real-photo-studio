package com.aayanrehman.realphotostudio.director

import com.aayanrehman.realphotostudio.shoot.GUIDES
import com.aayanrehman.realphotostudio.shoot.Shots
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StencilTest {
    private val light = LightReading(120f, 130f)
    private val shot = Shots.portrait.spec
    private val face = FaceReading(0.5f, 0.4f, 0.36f, 0f, 0f, 0f, smile = 0.9f, eyesOpen = 0.9f, width = 0.36f)
    private fun see(vararg faces: FaceReading, mirror: Boolean = false, body: BodyReading? = null, main: MainThing? = null, tilt: Tilt? = null, side: Float = 0f) =
        FrameReading(faces.toList(), light.copy(side = side), body, around = Around(mirror = mirror, tilt = tilt), main = main)

    private inline fun <reified T : Mark> Stencil.find() = marks.filterIsInstance<T>()
    private fun Stencil.fixed() = find<Mark.Ring>().filter { it.tone == Tone.FIX }

    /** The frame must contain the person that the director wants. */
    @Test fun aCorrectPersonIsInTheFrame() {
        for (item in Shots.all.filter { it.spec.subject == Subject.PERSON || it.spec.subject == Subject.CHILD } + GUIDES.map { it.shot }.filter { it.spec.subject == Subject.PERSON }) {
            val spec = item.spec
            val frame = goal(spec)
            val left = frame.x - frame.width / 2
            val top = frame.y - frame.height / 2
            assertTrue(item.id, left > 0f && left + frame.width < FRAME_WIDTH && top > 0f && top + frame.height < 1f)
            if (spec.fullBody) assertTrue("the feet: ${item.id}", top + frame.height in 0.8f..0.95f)
            val size = if (spec.fullBody) 0.088f.coerceIn(spec.faceHeight) else (spec.faceHeight.start + spec.faceHeight.endInclusive) / 2
            assertTrue(item.id, frame.width >= size * 1.2f)
        }
    }

    /** One frame at most, and one mark. More marks at the same time are not a help. */
    @Test fun showsOneThingAtATime() {
        val near = stencil(shot, see(face.copy(centerX = 0.56f)), Cue.SMILE)
        assertTrue(near.locked)
        assertTrue(near.marks.single() is Mark.Smile)

        val far = stencil(shot, see(face.copy(centerX = 0.2f)), Cue.CENTER)
        assertFalse(far.locked)
        assertEquals(2, far.marks.size)
        assertEquals(Tone.GUIDE, far.find<Mark.Corners>().single().tone)
        assertTrue(far.find<Mark.Arrow>().single().let { it.to.x > it.from.x })

        val empty = stencil(shot, null, Cue.FIND_FACE)
        assertTrue(empty.marks.single() is Mark.Corners)
        assertEquals(Tone.GOOD, stencil(shot, see(face), Cue.HOLD).find<Mark.Corners>().single().tone)
    }
    @Test fun aSelfieIsAMirror() {
        val arrow = stencil(shot, see(face.copy(centerX = 0.2f), mirror = true), Cue.CENTER).find<Mark.Arrow>().single()
        assertTrue(arrow.to.x < arrow.from.x)
        assertTrue(stencil(shot, see(face, side = -0.6f), Cue.EVEN_LIGHT).find<Mark.Sun>().single().x < 0.2f)
        assertTrue(stencil(shot, see(face, side = -0.6f, mirror = true), Cue.EVEN_LIGHT).find<Mark.Sun>().single().x > 0.5f)
    }

    private val body = BodyReading(
        leftShoulder = Spot(0.5f, 0.6f), rightShoulder = Spot(0.25f, 0.62f), leftElbow = Spot(0.52f, 0.75f), rightElbow = Spot(0.23f, 0.75f),
        leftWrist = Spot(0.52f, 0.9f), rightWrist = Spot(0.23f, 0.9f), leftEye = Spot(0.42f, 0.36f), rightEye = Spot(0.33f, 0.4f),
    )

    @Test fun marksThePartToCorrect() {
        fun marks(cue: Cue, spec: ShotSpec = shot) = stencil(spec, see(face, body = body), cue)
        assertEquals(listOf(Tone.GUIDE, Tone.FIX), marks(Cue.LEVEL_HEAD).find<Mark.Line>().map { it.tone })
        assertEquals(listOf(body.leftShoulder, body.rightShoulder), marks(Cue.LEVEL_SHOULDERS).find<Mark.Line>().last().points)
        assertEquals(listOf(body.leftShoulder, body.leftElbow, body.leftWrist), marks(Cue.LEFT_ARM).find<Mark.Line>().single().points)
        assertEquals(1, marks(Cue.SMILE).find<Mark.Smile>().size)
        assertTrue(marks(Cue.CHIN_DOWN).find<Mark.Arrow>().single().let { it.to.y > it.from.y })
        assertTrue(marks(Cue.CHIN_UP).find<Mark.Arrow>().single().let { it.to.y < it.from.y })
        assertTrue(marks(Cue.HOLD).let { it.ready && it.marks.size == 1 })
        val hand = stencil(shot, see(face, body = body.copy(leftWrist = Spot(0.42f, 0.45f))), Cue.HANDS_DOWN)
        assertEquals(0.42f, hand.find<Mark.Ring>().single().x, 0.001f)
    }

    /** Each cue that the user can correct in the picture has a mark. */
    @Test fun eachPositionAndPoseCueHasAMark() {
        val words = setOf(Cue.PLAIN_BACKGROUND, Cue.PLAIN_CLOTHES, Cue.OTHER_COLOR)
        val group = setOf(Cue.EVERYONE_IN, Cue.TWO_ROWS, Cue.CLOSE_GAP, Cue.SAME_DISTANCE, Cue.EVERYONE_LOOKS, Cue.FOOD_ANGLE, Cue.LEVEL_PHONE)
        val aside = face.copy(centerX = 0.3f)
        for (cue in Cue.entries.filter { (it.stage == Stage.POSITION || it.stage == Stage.POSE) && it !in words && it !in group }) {
            val hand = if (cue == Cue.HANDS_DOWN) body.copy(leftWrist = Spot(0.3f, 0.45f)) else body
            assertTrue("$cue", stencil(shot, see(aside, body = hand, mirror = cue == Cue.LOOK_AT_CAMERA), cue).marks.any { it !is Mark.Corners })
        }
    }

    @Test fun showsWhoIsWrongInAGroup() {
        val spec = Shots.group.spec
        val a = face.copy(centerX = 0.25f, height = 0.15f, width = 0.18f)
        val b = a.copy(centerX = 0.5f, yaw = 50f, smile = 0.1f)
        val c = a.copy(centerX = 0.8f, eyesOpen = 0.1f)
        val seen = see(a, b, c)
        assertEquals(0.375f, stencil(spec, seen, Cue.EVERYONE_LOOKS).fixed().single().x, 0.001f)
        assertEquals(0.6f, stencil(spec, seen, Cue.OPEN_EYES).fixed().single().x, 0.001f)
        assertEquals(1, stencil(spec, seen, Cue.SMILE).find<Mark.Smile>().size)
        // The arrows are in the largest gap, between the second and the third person.
        assertTrue(stencil(spec, seen, Cue.CLOSE_GAP).find<Mark.Arrow>().let { arrows -> arrows.size == 2 && arrows.all { it.from.x in 0.4f..0.6f } })
        val cut = stencil(spec, see(a.copy(centerX = 0.05f), b, c), Cue.EVERYONE_IN)
        assertEquals(1, cut.fixed().size)
        assertTrue(cut.find<Mark.Arrow>().single().let { it.to.x > it.from.x })
        assertTrue(stencil(spec, see(a), Cue.FIND_PEOPLE).marks.single() is Mark.Corners)
    }

    @Test fun drawsThingsWithoutAFace() {
        val plate = MainThing(0.5f, 0.5f, 0.8f, 0.5f)
        val food = Shots.food.spec
        val low = stencil(food, see(tilt = Tilt(20f, 0f)), Cue.FIND_THING).find<Mark.Ring>().single()
        val above = stencil(food, see(tilt = Tilt(88f, 0f)), Cue.FIND_THING).find<Mark.Ring>().single()
        assertTrue(low.height < low.width * 0.4f && above.height > above.width * 0.98f)
        val ready = stencil(food, see(main = plate, tilt = Tilt(40f, 0f)), Cue.HOLD)
        assertTrue(ready.locked)
        assertEquals(Tone.GOOD, ready.find<Mark.Corners>().single().tone)
        assertNotNull(stencil(food, see(main = plate, tilt = Tilt(68f, 0f)), Cue.FOOD_ANGLE).find<Mark.Angle>().singleOrNull())

        assertEquals(1, stencil(Shots.pet.spec, see(), Cue.FIND_THING).find<Mark.Corners>().size)
        assertEquals(1, stencil(Shots.product.spec, see(), Cue.FIND_THING).find<Mark.Corners>().size)
        val view = Shots.view.spec
        assertEquals(Tone.FIX, stencil(view, see(tilt = Tilt(5f, 8f)), Cue.LEVEL_PHONE).find<Mark.Horizon>().single().tone)
        assertEquals(Tone.GOOD, stencil(view, see(tilt = Tilt(5f, 1f)), Cue.HOLD).find<Mark.Horizon>().single().tone)
    }
}
