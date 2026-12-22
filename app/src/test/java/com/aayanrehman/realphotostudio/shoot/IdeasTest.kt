package com.aayanrehman.realphotostudio.shoot

import com.aayanrehman.realphotostudio.director.Cue
import com.aayanrehman.realphotostudio.director.FaceReading
import com.aayanrehman.realphotostudio.director.FrameReading
import com.aayanrehman.realphotostudio.director.LightReading
import com.aayanrehman.realphotostudio.director.nextCue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class IdeasTest {
    @Test fun idsAreUnique() = assertEquals(IDEAS.size, IDEAS.map { it.id }.toSet().size)

    @Test fun eachKindHasIdeas() = IdeaKind.entries.forEach { kind -> assertTrue(IDEAS.any { it.kind == kind }) }

    @Test fun eachHourHasQuickIdeas() = (0..23).forEach { assertEquals(3, quickIdeas(it).size) }

    @Test fun suggestsLightOnlyAtTheCorrectTime() {
        assertEquals("golden", quickIdeas(17).first().id)
        assertFalse(quickIdeas(22, count = 50).any { it.id == "golden" || it.id == "window" })
    }

    @Test fun ideasForTheCurrentShotComeFirst() =
        assertEquals(Shots.formal.id, quickIdeas(10, Shots.formal).first().shot.id)

    @Test fun anotherIdeaIsDifferent() =
        assertFalse(quickIdeas(10, count = 1, turn = 0) == quickIdeas(10, count = 1, turn = 1))

    @Test fun theReferencePoseMatchesItsOwnTarget() {
        val face = FaceReading(0.5f, 0.4f, 0.3f, yaw = -22f, pitch = 0f, roll = 0f, smile = 0.9f, eyesOpen = 1f)
        val reading = FrameReading(listOf(face), LightReading(120f, 120f))
        val spec = copyShot(face).spec
        assertEquals(Cue.HOLD, nextCue(reading, spec))
        assertEquals(Cue.COME_CLOSER, nextCue(reading.copy(faces = listOf(face.copy(height = 0.15f))), spec))
        assertEquals(Cue.TURN_SLIGHTLY, nextCue(reading.copy(faces = listOf(face.copy(yaw = 0f))), spec))
    }
}
