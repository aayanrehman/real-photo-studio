package com.aayanrehman.realphotostudio.director

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DirectorTest {
    private val shot = ShotSpec("test", 0.25f..0.45f, 0.3f..0.5f, 0f..12f, wantsSmile = true)
    private val goodFace = FaceReading(0.5f, 0.4f, 0.35f, 0f, 0f, 0f, smile = 0.8f, eyesOpen = 0.9f)
    private val goodLight = LightReading(frame = 120f, face = 130f)
    private val good = FrameReading(listOf(goodFace), goodLight)

    private fun cueFor(face: FaceReading, light: LightReading = goodLight, spec: ShotSpec = shot) =
        nextCue(FrameReading(listOf(face), light), spec)

    @Test fun goodFrameHolds() = assertEquals(Cue.HOLD, nextCue(good, shot))

    @Test fun countsPeople() {
        assertEquals(Cue.FIND_FACE, nextCue(good.copy(faces = emptyList()), shot))
        assertEquals(Cue.ONE_PERSON, nextCue(good.copy(faces = listOf(goodFace, goodFace)), shot))
    }

    @Test fun checksLight() {
        assertEquals(Cue.MORE_LIGHT, cueFor(goodFace, LightReading(50f, 40f)))
        assertEquals(Cue.FACE_THE_LIGHT, cueFor(goodFace, LightReading(150f, 40f)))
        assertEquals(Cue.LESS_LIGHT, cueFor(goodFace, LightReading(200f, 240f)))
    }

    @Test fun checksPosition() {
        assertEquals(Cue.COME_CLOSER, cueFor(goodFace.copy(height = 0.1f)))
        assertEquals(Cue.STEP_BACK, cueFor(goodFace.copy(height = 0.6f)))
        assertEquals(Cue.CENTER, cueFor(goodFace.copy(centerX = 0.2f)))
        assertEquals(Cue.RAISE_CAMERA, cueFor(goodFace.copy(centerY = 0.2f)))
        assertEquals(Cue.LOWER_CAMERA, cueFor(goodFace.copy(centerY = 0.7f)))
    }

    @Test fun checksPose() {
        assertEquals(Cue.LEVEL_HEAD, cueFor(goodFace.copy(roll = 15f)))
        assertEquals(Cue.CHIN_DOWN, cueFor(goodFace.copy(pitch = 20f)))
        assertEquals(Cue.CHIN_UP, cueFor(goodFace.copy(pitch = -20f)))
        assertEquals(Cue.LOOK_AT_CAMERA, cueFor(goodFace.copy(yaw = -25f)))
        assertEquals(Cue.TURN_SLIGHTLY, cueFor(goodFace, spec = shot.copy(turn = 10f..30f)))
        assertEquals(Cue.HOLD, cueFor(goodFace.copy(yaw = -20f), spec = shot.copy(turn = 10f..30f)))
    }

    @Test fun checksExpression() {
        assertEquals(Cue.OPEN_EYES, cueFor(goodFace.copy(eyesOpen = 0.1f)))
        assertEquals(Cue.SMILE, cueFor(goodFace.copy(smile = 0.1f)))
        assertEquals(Cue.HOLD, cueFor(goodFace.copy(smile = 0.1f), spec = shot.copy(wantsSmile = false)))
        assertEquals(Cue.HOLD, cueFor(goodFace.copy(smile = null, eyesOpen = null)))
    }

    @Test fun capturesOneTimeAfterTheHold() {
        val director = Director(shot)
        assertFalse(director.update(good, 0).capture)
        assertFalse(director.update(good, Director.HOLD_MS - 1).capture)
        assertTrue(director.update(good, Director.HOLD_MS).capture)
        assertFalse(director.update(good, Director.HOLD_MS + 100).capture)
    }

    @Test fun aBadFrameStartsTheHoldAgain() {
        val director = Director(shot)
        director.update(good, 0)
        director.update(FrameReading(emptyList(), goodLight), 1_000)
        assertEquals(0f, director.update(good, 1_100).holdProgress)
        assertFalse(director.update(good, 1_300).capture)
        assertTrue(director.update(good, 1_100 + Director.HOLD_MS).capture)
    }

    @Test fun aShortChangeDoesNotChangeTheShownCue() {
        val director = Director(shot)
        director.update(good, 0)
        assertEquals(Cue.HOLD, director.update(good, 400).cue)
        assertEquals(Cue.HOLD, director.update(FrameReading(emptyList(), goodLight), 450).cue)
        assertEquals(Cue.FIND_FACE, director.update(FrameReading(emptyList(), goodLight), 900).cue)
    }

    @Test fun repeatsACueOnlyAfterAPause() {
        val director = Director(shot)
        val empty = FrameReading(emptyList(), goodLight)
        val spokenAt = (0L..13_000L step 100).filter { director.update(empty, it).speak }
        assertEquals(listOf(400L, 6_400L, 12_400L), spokenAt)
    }
}
