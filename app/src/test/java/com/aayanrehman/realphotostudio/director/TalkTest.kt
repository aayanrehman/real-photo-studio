package com.aayanrehman.realphotostudio.director

import com.aayanrehman.realphotostudio.shoot.Shots
import com.aayanrehman.realphotostudio.shoot.Txt
import com.aayanrehman.realphotostudio.shoot.guideOf
import com.aayanrehman.realphotostudio.ui.exposureText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale
import kotlin.random.Random

class TalkTest {
    private val light = LightReading(120f, 130f, 8f)
    private val shot = Shots.portrait.spec
    private val good = FaceReading(0.5f, 0.4f, 0.36f, 0f, 0f, 0f, smile = 0.9f, eyesOpen = 0.9f, width = 0.36f)
    private fun see(vararg faces: FaceReading, around: Around = Around()) = FrameReading(faces.toList(), light, around = around)
    private fun say(cue: Cue, turn: Int = 0) = DirectorState(cue, 0f, speak = true, capture = false, turn = turn)
    private fun Txt.en() = of(Language.ENGLISH)

    /** The owner heard the same short sentence again and again. This must not happen again. */
    @Test fun theSameWordsNeverComeTwoTimesInARow() {
        val talk = Talk(Bag(Random(3)))
        for (cue in listOf(Cue.STEP_BACK, Cue.COME_CLOSER, Cue.SMILE, Cue.HOLD, Cue.CHIN_DOWN, Cue.LOOK_AT_CAMERA, Cue.CENTER, Cue.RAISE_CAMERA, Cue.OPEN_EYES)) {
            val said = (0..40).map { talk.line(say(cue, it), see(good)).en() }
            assertTrue("$cue $said", said.zipWithNext().none { (a, b) -> a == b })
            assertTrue("$cue has ${said.toSet().size}", said.toSet().size >= if (cue == Cue.SMILE || cue == Cue.HOLD) 6 else 3)
        }
    }

    /** The screen draws many times each second. The words must stay still. */
    @Test fun theWordsOnTheScreenStayUntilTheNextAdvice() {
        val talk = Talk(Bag(Random(5)))
        val state = say(Cue.SMILE)
        assertEquals(1, (0..50).map { talk.line(state, see(good)).en() }.toSet().size)
        assertTrue(talk.spoken(state, see(good), shot, null).en().endsWith(talk.line(state, see(good)).en()))
    }

    @Test fun praiseIsOnlyForAFaultThatIsGone() {
        val praise = Talk.PRAISE.values.flatten().map { it.en() }.filter { it.isNotEmpty() }
        fun heard(next: FaceReading) = (0..30).map {
            val talk = Talk(Bag(Random(it)))
            talk.spoken(say(Cue.STEP_BACK), see(good.copy(height = 0.8f)), shot, null)
            talk.spoken(say(Cue.SMILE), see(next), shot, null).en()
        }.count { words -> praise.any { words.startsWith(it) } }
        assertTrue(heard(good.copy(smile = 0f)) > 10)
        assertEquals(0, heard(good.copy(height = 0.8f, smile = 0f)))
    }

    @Test fun theStepsKeepTheirInstruction() {
        val guide = guideOf("pose-high")!!
        val talk = Talk(Bag(Random(1)))
        for (step in GuideStep.entries) {
            val said = (0..8).map { talk.spoken(DirectorState(Cue.HOLD, 0f, speak = true, capture = false, step = step, instruct = true), see(good), guide.shot.spec, guide).en() }
            assertTrue(said.all { it.endsWith(guide.words(step).en()) })
            assertTrue(said.toSet().size >= 3)
        }
    }

    @Test fun eachLineIsShortAndInBothLanguages() {
        for (line in Talk.all + Talk.START.values.flatten() + Talk.PRAISE.values.flatten()) {
            if (line.en().isEmpty()) continue
            val hindi = line.of(Language.HINDI)
            assertTrue(line.en(), line.en().length <= 56 && line.en().none { it in '\u0900'..'\u097F' })
            assertTrue(hindi, hindi.length <= 60 && hindi.any { it in '\u0900'..'\u097F' })
        }
    }

    @Test fun aFriendAPlateAndASelfieGetTheirOwnWords() {
        val talk = Talk(Bag(Random(2)))
        val self = (0..30).map { talk.line(say(Cue.STEP_BACK, it), see(good)).en() }.toSet()
        val held = (0..30).map { talk.line(say(Cue.STEP_BACK, it), see(good, around = Around(inHand = true))).en() }.toSet()
        val friend = (0..30).map { talk.line(say(Cue.SMILE, it), see(good), friend = true).en() }.toSet()
        assertTrue(held.none { it in self } && held.none { "back" in it })
        assertTrue(friend.any { "them" in it })
        val food = see(around = Around(subject = Subject.FOOD))
        assertEquals(1, (0..9).map { talk.line(say(Cue.HOLD, it), food).en() }.toSet().size)
    }

    @Test fun theRecordingsFitTheWords() {
        val known = setOf("Good.", "Good. Now your body.", "Turn a little", "Stand here")
        assertEquals(listOf("Good. Now your body.", "Turn a little"), pieces("Good. Now your body. Turn a little", known))
        assertEquals(listOf("Good.", "Stand here"), pieces("Good.  Stand here", known))
        // One word without a recording: the voice of the phone reads all of it.
        assertEquals(null, pieces("Good. Stand there", known))
    }

    @Test fun theVoiceBreathesBetweenSentences() {
        assertEquals(listOf("Good.", "Now turn a little.", "Hold it"), phrases("Good. Now turn a little. Hold it"))
        assertEquals(listOf("बढ़िया।", "अब मुड़िए"), phrases("बढ़िया। अब मुड़िए"))
        assertEquals(listOf("2.5 metres away"), phrases("2.5 metres away"))
    }

    @Test fun eachPoseGetsAnotherGoodVoice() {
        val us = Locale.US
        val all = listOf(
            VoiceFacts("a", us, 400, true), VoiceFacts("b", us, 400, true), VoiceFacts("c", Locale.UK, 400, true),
            VoiceFacts("net", us, 500, false), VoiceFacts("poor", us, 200, true), VoiceFacts("hi", Locale.forLanguageTag("hi-IN"), 400, true), VoiceFacts("missing", us, 400, true, installed = false),
        )
        val good = goodVoices(all, us)
        assertEquals(listOf("a", "b", "c"), good.map { it.name })
        assertEquals("b", nextVoice(good, "a")!!.name)
        assertEquals("a", nextVoice(good, "c")!!.name)
        assertEquals("a", nextVoice(good, null)!!.name)
        assertEquals(listOf("hi"), goodVoices(all, Locale.forLanguageTag("hi-IN")).map { it.name })
        assertNull(nextVoice(emptyList(), "a"))
    }

    @Test fun theBrightnessHasAClearValue() {
        assertEquals("Normal", exposureText(0, 1f / 3f, Language.ENGLISH))
        assertEquals("+1.3", exposureText(4, 1f / 3f, Language.ENGLISH))
        assertEquals("-1.0", exposureText(-2, 0.5f, Language.ENGLISH))
    }
}