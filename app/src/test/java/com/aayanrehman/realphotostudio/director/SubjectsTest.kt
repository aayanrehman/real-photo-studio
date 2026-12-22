package com.aayanrehman.realphotostudio.director

import com.aayanrehman.realphotostudio.camera.ShotCheck
import com.aayanrehman.realphotostudio.camera.bestShot
import com.aayanrehman.realphotostudio.camera.rotationOf
import com.aayanrehman.realphotostudio.camera.tiltOf
import com.aayanrehman.realphotostudio.shoot.Shots
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SubjectsTest {
    private val light = LightReading(120f, 110f, 9f)
    private fun face(x: Float, y: Float = 0.35f, size: Float = 0.15f) = FaceReading(x, y, size, 0f, 0f, 0f, 0.9f, 0.95f)
    private fun of(vararg faces: FaceReading, subject: Subject = Subject.GROUP, mirror: Boolean = false) =
        FrameReading(faces.toList(), light, around = Around(subject = subject, mirror = mirror))
    private fun cue(reading: FrameReading, skip: Set<Cue> = emptySet()) = nextCue(reading, Shots.of(reading.around.subject).spec, skip)
    private fun words(reading: FrameReading) = cue(reading).lines(reading).first().of(Language.ENGLISH)

    private val three = arrayOf(face(0.3f), face(0.5f), face(0.7f))

    @Test fun aGroupIsNoLongerAFault() {
        assertEquals(Cue.HOLD, cue(of(*three)))
        assertEquals(Cue.HOLD, cue(of(face(0.4f, size = 0.2f), face(0.62f, size = 0.2f), subject = Subject.COUPLE)))
        val director = Director(Shots.group.spec)
        assertTrue((0L..3_000L step 100).any { director.update(of(*three), it).capture })
    }

    @Test fun tellsAGroupWhatIsWrong() {
        assertEquals("I see one person. Bring the others in", words(of(face(0.5f))))
        assertEquals("Someone is cut off on the left. Move together", words(of(face(0.05f), face(0.3f), face(0.5f))))
        // The front camera shows a mirror picture.
        assertEquals("Someone is cut off on the right. Move together", words(of(face(0.05f), face(0.3f), face(0.5f), mirror = true)))
        assertEquals("There is a gap in the group. Close it", words(of(face(0.2f), face(0.36f), face(0.8f))))
        assertEquals("The person on the right is too far back. Come forward", words(of(face(0.35f), face(0.5f), face(0.65f, size = 0.08f))))
        assertEquals("2 people look away. All look here", words(of(three[0].copy(yaw = 40f), three[1].copy(yaw = -35f), three[2])))
        assertEquals("One person has closed eyes", words(of(three[0], three[1].copy(eyesOpen = 0.1f), three[2])))
        val row = Array(6) { face(0.15f + it * 0.14f, size = 0.11f) }
        assertEquals("6 people in one row. Make two rows", words(of(*row)))
        assertEquals(Cue.HOLD, cue(of(*row), setOf(Cue.TWO_ROWS)))
        assertEquals("Too much space between you. Lean in", words(of(face(0.25f, size = 0.18f), face(0.75f, size = 0.18f), subject = Subject.COUPLE)))
    }

    @Test fun ignoresStrangersInTheBackground() {
        val stranger = face(0.9f, size = 0.1f)
        assertEquals(1, of(face(0.5f, size = 0.35f), stranger).people().size)
        val portrait = FrameReading(listOf(face(0.5f, 0.4f, 0.35f), stranger), light)
        assertEquals(Cue.HOLD, nextCue(portrait, Shots.portrait.spec))
    }

    private fun thing(subject: Subject, main: MainThing? = MainThing(0.5f, 0.5f, 0.7f, 0.6f), down: Float = 40f, roll: Float = 0f, light: LightReading = this.light, busy: Float = 0.1f, vararg things: Thing) =
        FrameReading(emptyList(), light, scene = SceneReading(busy), around = Around(subject = subject, tilt = Tilt(down, roll), things = things.toSet()), main = main)

    @Test fun eachThingHasItsOwnRules() {
        assertEquals("Go down to the eyes of the child", words(of(face(0.5f, size = 0.3f), subject = Subject.CHILD).let { it.copy(around = it.around.copy(tilt = Tilt(40f, 0f))) }))
        assertEquals("You look down at it. Go down to its eyes", words(thing(Subject.PET)))
        assertEquals("Good. Make a small sound, so that it looks", words(thing(Subject.PET, down = 5f)))
        assertEquals("Almost from above. Hold the phone flat over the plate", words(thing(Subject.FOOD, down = 70f)))
        assertEquals("Too low for a plate. Raise the phone halfway", words(thing(Subject.FOOD, down = 10f)))
        assertEquals(Cue.HOLD, cue(thing(Subject.FOOD, down = 88f)))
        assertEquals(Cue.HOLD, cue(thing(Subject.FOOD, down = 40f)))
        assertEquals("Move the plate next to a window", words(thing(Subject.FOOD, light = light.copy(ev = 3f))))
        assertEquals("Go closer. The product looks small", words(thing(Subject.THING, MainThing(0.5f, 0.5f, 0.2f, 0.2f))))
        assertEquals("Busy background. Put white paper behind it", words(thing(Subject.THING, busy = 0.5f)))
        assertEquals("The phone leans. Turn it a little to the right", words(thing(Subject.PLACE, null, down = 0f, roll = 8f)))
        assertEquals("The sky is pure white. Show less of it", words(thing(Subject.PLACE, null, down = 0f, light = light.copy(blownBackground = 0.3f))))
        assertEquals(Cue.FIND_THING, cue(thing(Subject.THING, null)))
    }

    @Test fun animalsAndChildrenDoNotWait() {
        fun time(subject: Subject) = Director(Shots.of(subject).spec).let { guide -> (0L..5_000L step 50).first { guide.update(thing(subject, down = 5f), it).capture } }
        assertTrue(time(Subject.PET) < 600)
    }

    @Test fun seesWhatIsInThePicture() {
        assertEquals(Subject.GROUP, of(*three).guessSubject())
        assertEquals(Subject.COUPLE, of(three[0], three[1]).guessSubject())
        assertEquals(Subject.PET, thing(Subject.PERSON, things = arrayOf(Thing.PET)).guessSubject())
        assertEquals(Subject.FOOD, thing(Subject.PERSON, things = arrayOf(Thing.MEAL)).guessSubject())
        assertEquals(Subject.PLACE, thing(Subject.PERSON, things = arrayOf(Thing.MOUNTAIN)).guessSubject())
        assertNull(thing(Subject.PERSON).guessSubject())
    }

    /** One person with closed eyes spoils a group photo. */
    @Test fun theBestGroupPhotoHasAllEyesOpen() {
        val open = face(0.5f)
        val closed = open.copy(eyesOpen = 0.05f)
        assertEquals(1, bestShot(listOf(ShotCheck(open, 12.0, listOf(open, closed)), ShotCheck(open, 10.0, listOf(open, open))), wantsSmile = true))
    }

    @Test fun knowsHowTheUserHoldsThePhone() {
        val g = 9.8f
        assertEquals(0f, tiltOf(0f, g, 0f)!!.down, 0.1f)
        assertEquals(90f, tiltOf(0f, 0.01f, g)!!.down, 0.2f)
        // The phone leans to the left: "up" is now a little to its right.
        assertEquals(10f, tiltOf(1.7f, 9.65f, 0f)!!.roll, 0.2f)
        assertEquals("sideways is also level", 0f, tiltOf(g, 0f, 0f)!!.roll, 0.1f)
        assertEquals(0, rotationOf(0f, g, 0f, 0))
        assertEquals(1, rotationOf(g, 0f, 0f, 0))
        assertEquals(3, rotationOf(-g, 0f, 0f, 0))
        assertEquals("no change near the diagonal", 0, rotationOf(6.8f, 7f, 0f, 0))
        assertEquals("no change when the phone points down", 1, rotationOf(0f, 1f, 9.7f, 1))
    }
}
