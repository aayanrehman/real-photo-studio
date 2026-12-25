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
        assertEquals(Cue.MORE_LIGHT, cueFor(goodFace, LightReading(40f, 30f)))
        assertEquals(Cue.MORE_LIGHT, cueFor(goodFace, goodLight.copy(ev = 3f)))
        assertEquals(Cue.FACE_THE_LIGHT, cueFor(goodFace, LightReading(150f, 40f, blownBackground = 0.3f)))
        assertEquals(Cue.LESS_LIGHT, cueFor(goodFace, goodLight.copy(blownFace = 0.3f)))
        assertEquals(Cue.EVEN_LIGHT, cueFor(goodFace, goodLight.copy(side = -0.6f)))
    }

    /** In the same good light, the brightness of the skin must not change the result. */
    @Test fun theLightRuleIsTheSameForAllSkinTones() {
        for (skin in 25..235 step 5) assertEquals("skin brightness $skin", Cue.HOLD, cueFor(goodFace, LightReading(120f, skin.toFloat(), ev = 8f)))
        for (skin in 25..235 step 5) assertEquals("dark room, skin $skin", Cue.MORE_LIGHT, cueFor(goodFace, LightReading(120f, skin.toFloat(), ev = 3f)))
    }

    private val body = BodyReading(
        leftShoulder = Spot(0.5f, 0.6f), rightShoulder = Spot(0.25f, 0.6f), leftElbow = Spot(0.52f, 0.75f), rightElbow = Spot(0.23f, 0.75f),
        leftWrist = Spot(0.52f, 0.9f), rightWrist = Spot(0.23f, 0.9f),
    )
    private fun cueWith(body: BodyReading?, spec: ShotSpec = shot, scene: SceneReading = SceneReading()) =
        nextCue(FrameReading(listOf(goodFace), goodLight, body, scene), spec)

    @Test fun checksTheBody() {
        assertEquals(Cue.HOLD, cueWith(body))
        assertEquals(Cue.LEVEL_SHOULDERS, cueWith(body.copy(leftShoulder = Spot(0.5f, 0.7f))))
        assertEquals(Cue.HANDS_DOWN, cueWith(body.copy(leftWrist = Spot(0.42f, 0.45f))))
        assertEquals(Cue.SHOW_FEET, cueWith(body, shot.copy(fullBody = true)))
        assertEquals(Cue.HOLD, cueWith(body.copy(leftAnkle = Spot(0.4f, 0.95f), rightAnkle = Spot(0.35f, 0.95f)), shot.copy(fullBody = true)))
    }

    @Test fun matchesTheArmsOfACopiedPhoto() {
        val raised = body.copy(leftElbow = Spot(0.6f, 0.5f), leftWrist = Spot(0.6f, 0.35f))
        val target = shot.copy(pose = raised.arms())
        assertEquals(Cue.LEFT_ARM, cueWith(body, target))
        assertEquals(Cue.HOLD, cueWith(raised, target))
        // A mirror picture of the same pose is also correct.
        assertEquals(Cue.HOLD, cueWith(raised, shot.copy(pose = raised.arms().mirrored())))
        assertEquals(Cue.MATCH_LIGHT, nextCue(FrameReading(listOf(goodFace), goodLight.copy(side = 0.3f)), shot.copy(lightSide = -0.4f)))
    }

    @Test fun checksClothesAndBackgroundOnlyWhenThePhotoNeedsIt() {
        val formal = shot.copy(plainBackground = true, plainClothes = true)
        assertEquals(Cue.PLAIN_BACKGROUND, cueWith(null, formal, SceneReading(busy = 0.5f)))
        assertEquals(Cue.PLAIN_CLOTHES, cueWith(null, formal, SceneReading(busy = 0.1f, pattern = 0.6f)))
        assertEquals(Cue.OTHER_COLOR, cueWith(null, formal, SceneReading(busy = 0.1f, pattern = 0.1f, contrast = 3f)))
        assertEquals(Cue.HOLD, cueWith(null, shot, SceneReading(0.9f, 0.9f, 3f)))
    }

    @Test fun adviceNeverBlocksThePhoto() {
        val messy = FrameReading(listOf(goodFace), goodLight, scene = SceneReading(busy = 0.9f))
        val spec = shot.copy(plainBackground = true)
        val skipped = Director(spec)
        assertEquals(Cue.PLAIN_BACKGROUND, skipped.update(messy, 0).let { skipped.update(messy, 400).cue })
        skipped.skip(Cue.PLAIN_BACKGROUND)
        skipped.update(messy, 500)
        assertTrue(skipped.update(messy, 500 + Director.HOLD_MS).capture)

        val patient = Director(spec, patienceMs = 5_000)
        assertTrue((0L..8_000L step 100).any { patient.update(messy, it).capture })
        // A fault, such as no face, always stops the photo.
        val strict = Director(shot, patienceMs = 1_000)
        assertFalse((0L..20_000L step 100).any { strict.update(FrameReading(emptyList(), goodLight), it).capture })
    }

    @Test fun aWindowWinsAgainstADarkRoom() {
        fun score(ev: Float, busy: Float, blown: Float = 0f) =
            placeScore(FrameReading(emptyList(), LightReading(120f, null, ev, blown), scene = SceneReading(busy))).score
        assertTrue(score(8f, 0.05f) > 90)
        assertTrue(score(8f, 0.05f) > score(4f, 0.05f))
        assertTrue(score(8f, 0.05f) > score(8f, 0.5f))
        assertTrue(score(8f, 0.05f) > score(8f, 0.05f, 0.4f))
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
        val spokenAt = (0L..25_000L step 100).filter { director.update(empty, it).speak }
        assertEquals(listOf(400L, 8_400L, 24_400L), spokenAt)
    }
}
