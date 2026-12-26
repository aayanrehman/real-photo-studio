package com.aayanrehman.realphotostudio.director

import com.aayanrehman.realphotostudio.shoot.GUIDES
import com.aayanrehman.realphotostudio.shoot.Occasion
import com.aayanrehman.realphotostudio.shoot.MOST_PEOPLE
import com.aayanrehman.realphotostudio.shoot.PoseGuide
import com.aayanrehman.realphotostudio.shoot.PoseStyle
import com.aayanrehman.realphotostudio.shoot.posesFor
import com.aayanrehman.realphotostudio.shoot.Shots
import com.aayanrehman.realphotostudio.shoot.guideOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class CoachTest {
    private val light = LightReading(120f, 130f, 8f)

    /** People who do exactly what the pose asks. */
    private fun PoseGuide.correct(): FrameReading {
        val spec = shot.spec
        val size = (spec.faceHeight.start + spec.faceHeight.endInclusive) / 2
        val face = FaceReading(
            0.5f, (spec.faceCenterY.start + spec.faceCenterY.endInclusive) / 2, size, yaw = (spec.turn.start + spec.turn.endInclusive) / 2,
            pitch = if (spec.looksDown) -20f else 0f, roll = 0f, smile = if (spec.wantsSmile) 0.9f else 0.1f, eyesOpen = if (spec.looksDown) 0.2f else 0.9f, width = size,
        )
        val count = when (spec.subject) { Subject.COUPLE -> 2; Subject.GROUP -> 3; else -> 1 }
        return FrameReading(List(count) { face.copy(centerX = 0.5f + (it - (count - 1) / 2f) * size * 1.05f) }, light)
    }

    /** Runs the live checks at ten pictures each second. */
    private fun Coach.run(reading: FrameReading, from: Long, to: Long) = (from..to step 100).map { update(reading, it) }

    @Test fun eachPoseIsComplete() {
        assertEquals(GUIDES.size, GUIDES.map { it.id }.toSet().size)
        assertEquals("each pose has its own photo", GUIDES.size, GUIDES.map { it.example }.toSet().size)
        for (guide in GUIDES) {
            assertTrue(guide.id, guide.occasions.isNotEmpty())
            for (language in Language.entries) {
                val words = GuideStep.entries.map { guide.words(it).of(language) }
                assertTrue(guide.id, words.all { it.isNotBlank() && it.length <= 64 })
                assertEquals(guide.id, 4, words.toSet().size)
            }
            assertEquals(guide.shot, Shots.byId(guide.id))
        }
    }

    @Test fun eachOccasionHasDifferentPoses() = Occasion.entries.forEach { occasion ->
        val poses = GUIDES.filter { occasion in it.occasions }
        assertTrue("$occasion has no pose", poses.isNotEmpty())
        assertTrue("$occasion needs its own cover", guideOf(occasion.lead)!! in poses)
        if (poses.size > 3) assertTrue("$occasion needs different places", poses.map { it.scene }.toSet().size >= 3)
        // Only the user can say how many people there are.
        if (occasion == Occasion.COUPLE) assertTrue(poses.all { it.subject == Subject.COUPLE })
        if (occasion == Occasion.FRIENDS) assertTrue(poses.all { it.subject == Subject.GROUP })
    }

    /** The user copies the photo, so the app must accept the framing of the photo. The numbers are measured by eye. */
    @Test fun theFramingAcceptsItsOwnPhoto() = mapOf(
        "pose-window" to (0.21f to 0.235f), "pose-crossed" to (0.21f to 0.20f), "pose-chair" to (0.18f to 0.118f), "pose-saree" to (0.21f to 0.10f),
        "pose-walk" to (0.15f to 0.085f), "pose-cuff" to (0.24f to 0.27f), "pose-shoulder" to (0.26f to 0.22f),
        "pose-diya" to (0.29f to 0.28f), "pose-stairs" to (0.245f to 0.105f),
        "pose-lapels" to (0.265f to 0.22f), "pose-cross" to (0.155f to 0.09f), "pose-shades" to (0.33f to 0.27f), "pose-cup" to (0.30f to 0.25f),
        "pose-brick" to (0.185f to 0.135f), "pose-line" to (0.40f to 0.13f), "pose-heads" to (0.31f to 0.15f),
        "pose-high" to (0.33f to 0.32f), "pose-mirror" to (0.28f to 0.15f), "pose-trio" to (0.49f to 0.18f),
        "pose-hands" to (0.315f to 0.084f), "pose-hug" to (0.38f to 0.178f), "pose-table" to (0.46f to 0.118f), "pose-friends" to (0.325f to 0.083f),
        "pose-rail" to (0.27f to 0.175f), "pose-lookback" to (0.28f to 0.185f), "pose-curb" to (0.235f to 0.175f), "pose-coat" to (0.137f to 0.095f),
        "pose-book" to (0.355f to 0.24f), "pose-neon" to (0.295f to 0.21f), "pose-floor" to (0.345f to 0.15f), "pose-laugh" to (0.31f to 0.21f), "pose-door" to (0.28f to 0.21f),
        "pose-back" to (0.34f to 0.19f), "pose-piggy" to (0.39f to 0.21f), "pose-steps2" to (0.27f to 0.09f), "pose-look" to (0.255f to 0.175f), "pose-date" to (0.395f to 0.18f),
        "pose-steps4" to (0.265f to 0.085f), "pose-three" to (0.28f to 0.16f), "pose-wall3" to (0.36f to 0.17f), "pose-cheers" to (0.38f to 0.165f),
    ).also { assertEquals("measure each photo", GUIDES.map { guide -> guide.id }.toSet(), it.keys) }.forEach { (id, place) ->
        val framing = guideOf(id)!!.framing
        assertTrue(id, place.first in framing.faceCenterY && place.second in framing.faceHeight)
    }

    /** A person who follows the instructions must get the photo. A wrong limit would stop them for ever. */
    @Test fun eachPoseEndsWithAPhoto() = GUIDES.forEach { guide ->
        val coach = Coach(guide.shot.spec)
        val states = coach.run(guide.correct(), 0, 30_000)
        assertEquals(guide.id, GuideStep.entries, states.mapNotNull { it.step }.distinct())
        assertEquals(guide.id, 1, states.count { it.capture })
        assertTrue(guide.id, states.indexOfFirst { it.capture } in 200..260)
        assertEquals("each instruction is said one time", 5, states.count { it.speak })
    }

    private val window = guideOf("pose-window")!!

    @Test fun theInstructionComesBeforeACorrection() {
        val coach = Coach(window.shot.spec)
        val far = window.correct().let { it.copy(faces = listOf(it.faces.single().copy(height = 0.06f))) }
        val states = coach.run(far, 0, 8_000)
        assertTrue(states.first().instruct && states.first().step == GuideStep.PLACE)
        assertTrue(states.take(30).all { it.instruct })
        assertEquals(Cue.COME_CLOSER, states.last().cue)
        assertFalse(states.last().instruct)
        assertEquals("the place is wrong, so the body does not matter yet", GuideStep.PLACE, states.last().step)
        // The person comes closer. The next step starts.
        assertEquals(GuideStep.BODY, coach.run(window.correct(), 8_100, 9_000).last().step)
    }

    @Test fun aPersonWhoMovesAwayHearsItAtOnce() {
        val coach = Coach(window.shot.spec)
        coach.run(window.correct(), 0, 5_000)
        val state = coach.run(window.correct().let { it.copy(faces = listOf(it.faces.single().copy(centerX = 0.2f))) }, 5_100, 5_700).last()
        assertEquals(GuideStep.BODY, state.step)
        assertEquals(Cue.CENTER, state.cue)
        assertFalse(state.instruct)
    }

    @Test fun theUserControlsTheSteps() {
        val coach = Coach(window.shot.spec)
        coach.update(window.correct(), 0)
        coach.next()
        assertEquals(GuideStep.BODY, coach.update(window.correct(), 100).step)
        coach.go(GuideStep.FACE)
        assertEquals(GuideStep.FACE, coach.update(window.correct(), 200).step)
        coach.auto = false
        assertFalse(coach.run(window.correct(), 300, 20_000).any { it.capture })
        coach.go(GuideStep.PLACE)
        assertEquals(GuideStep.PLACE, coach.update(window.correct(), 20_100).step)
    }

    /** The arms are advice. The app must not stop a person for ever, because it can be wrong about the arms. */
    @Test fun wrongArmsAreNamedButDoNotStopThePhoto() {
        val guide = guideOf("pose-crossed")!!
        val down = BodyReading(
            leftShoulder = Spot(0.5f, 0.5f), rightShoulder = Spot(0.25f, 0.5f), leftElbow = Spot(0.51f, 0.66f), rightElbow = Spot(0.24f, 0.66f),
            leftWrist = Spot(0.51f, 0.8f), rightWrist = Spot(0.24f, 0.8f),
        )
        val states = Coach(guide.shot.spec).run(guide.correct().copy(body = down), 0, 60_000)
        val named = states.filter { it.cue == Cue.LEFT_ARM || it.cue == Cue.RIGHT_ARM }
        assertTrue(named.isNotEmpty() && named.all { it.step == GuideStep.HANDS })
        assertEquals(1, states.count { it.capture })
    }

    @Test fun lookingDownIsCorrectOnlyInThatPose() {
        val down = guideOf("pose-diya")!!
        assertTrue(allCues(down.correct(), down.shot.spec).isEmpty())
        assertTrue(Cue.CHIN_UP in allCues(down.correct(), guideOf("pose-crossed")!!.shot.spec))
        val up = down.correct().let { it.copy(faces = listOf(it.faces.single().copy(pitch = 4f))) }
        assertEquals(listOf(Cue.CHIN_DOWN), allCues(up, down.shot.spec))
    }

    // A house. The window is in direction 3, stairs in 6, a chair in 9, and a plain wall in 0.
    private fun plan(late: Boolean = false, level: Float = 6f, change: (Int, RoomLook) -> RoomLook = { _, it -> it }) = RoomScan().apply {
        for (index in 0..11) repeat(3) {
            add(index * 30f, change(index, when (index) {
                3 -> RoomLook(level + 3f, 0.2f, 0.2f, things = setOf(Thing.CURTAIN))
                6 -> RoomLook(level, 0f, 0.35f, things = setOf(Thing.STAIRS))
                9 -> RoomLook(level, 0f, 0.3f, things = setOf(Thing.CHAIR, Thing.ROOM))
                0 -> RoomLook(level, 0f, 0.04f, things = setOf(Thing.WALL))
                else -> RoomLook(level, 0f, 0.4f, things = setOf(Thing.ROOM))
            }))
        }
    }.plan(null, late)!!

    private fun List<Suggestion>.of(id: String) = first { it.guide.id == id }

    @Test fun theScanSendsEachPoseToItsPlace() {
        val all = suggest(GUIDES, plan(), late = false)
        assertEquals(GUIDES.size, all.size)
        assertEquals(6, all.of("pose-stairs").direction)
        assertEquals(9, all.of("pose-chair").direction)
        assertEquals(0, all.of("pose-crossed").direction)
        // The window is at the side of the person, not behind them and not in front.
        assertTrue(all.of("pose-window").direction!! in setOf(6, 7, 0, 11))
        assertNull("there is no street in a house", all.of("pose-lapels").direction)
        assertEquals("Go out to a street first", all.of("pose-lapels").reason.of(Language.ENGLISH))
        assertEquals("I saw stairs here", all.of("pose-stairs").reason.of(Language.ENGLISH))
        assertTrue("a pose with no place is after all poses that have one", all.indexOfFirst { it.direction == null } > all.indexOfLast { it.direction != null })
    }

    /** The place or the number of people is different. */
    @Test fun theFirstPosesAreNotAllTheSame() = Occasion.entries.forEach { occasion ->
        val first = suggest(GUIDES.filter { occasion in it.occasions }, plan(), late = false).map { it.guide.scene to it.guide.people }
        if (first.size > 1) assertTrue("$occasion $first", first[0] != first[1])
    }

    @Test fun theAnswerChangesWithThePlaceAndTheTime() {
        val party = GUIDES.filter { Occasion.WEDDING in it.occasions }
        assertEquals(Scene.LIGHTS, suggest(party, plan(late = true, level = 3f), late = true).first().guide.scene)
        assertTrue(suggest(party, plan(), late = false).take(4).none { it.guide.scene == Scene.LIGHTS })
        val travel = GUIDES.filter { Occasion.TRAVEL in it.occasions }
        val park = plan(level = 12f) { index, look -> look.copy(things = if (index in 4..8) setOf(Thing.GARDEN, Thing.SKY) else setOf(Thing.SKY)) }
        val first = suggest(travel, park, late = false).first()
        assertEquals(Scene.GREEN, first.guide.scene)
        assertTrue(first.direction!! in 4..8)
        val street = plan(level = 12f) { index, look -> look.copy(things = if (index in 1..3) setOf(Thing.STREET, Thing.SKY) else setOf(Thing.SKY)) }
        val city = suggest(GUIDES.filter { Occasion.STREET in it.occasions }, street, late = false).first()
        assertEquals(Scene.STREET, city.guide.scene)
        assertTrue(city.direction!! in 1..3)
        // Without a scan the app still has an order, but it does not claim to know the place.
        assertTrue(suggest(travel, null, late = false).all { it.direction == null })
        assertNotNull(suggest(travel, null, late = false).firstOrNull())
    }

    /** The panel must not show a result that the scan does not have. */
    @Test fun theScanShowsOnlyRealResults() {
        val dull = RoomLook(6f, 0f, 0.4f)
        val empty = RoomScan().apply { for (index in 0..11) repeat(3) { add(index * 30f, dull) } }
        assertEquals(RoomFound(), empty.found(GUIDES, false))
        assertEquals(RoomFound(), RoomScan().apply { repeat(9) { add(0f, dull.copy(things = setOf(Thing.CHAIR))) } }.found(GUIDES, false))
        val house = RoomScan().apply {
            for (index in 0..11) repeat(3) { add(index * 30f, when (index) { 3 -> RoomLook(9f, 0.2f, 0.4f); 6 -> dull.copy(things = setOf(Thing.STAIRS)); 9 -> dull.copy(things = setOf(Thing.CHAIR)); 0 -> RoomLook(6f, 0f, 0.05f); else -> dull }) }
        }.found(GUIDES, false)
        assertTrue(house.light && house.background)
        assertEquals(2, house.things)
        assertTrue("${house.poses}", house.poses >= 3)
    }

    /** 500 random places. The advice must always be possible in that place, and the same place must give the same advice. */
    @Test fun theScanNeverSendsAPersonToAWrongPlace() {
        val random = Random(7)
        repeat(500) {
            val late = random.nextBoolean()
            val plan = plan(late, level = random.nextFloat() * 14f) { _, look ->
                look.copy(blown = random.nextFloat() * 0.4f, busy = random.nextFloat() * 0.6f, things = Thing.entries.shuffled(random).take(random.nextInt(4)).toSet())
            }
            for (occasion in Occasion.entries) {
                val poses = GUIDES.filter { occasion in it.occasions }
                val answer = suggest(poses, plan, late)
                assertEquals(poses.toSet(), answer.map { it.guide }.toSet())
                assertEquals(poses.size, answer.size)
                for (one in answer) one.direction?.let { assertTrue("${one.guide.id} at $it", one.guide.scene.fits(plan, it)) }
                assertEquals(answer, suggest(poses, plan, late))
            }
        }
    }

    /** Most of the work is in photos with more than one person. */
    @Test fun eachNumberOfPeopleHasPoses() {
        assertTrue(posesFor(people = 2).size >= 3)
        assertTrue(posesFor(people = MOST_PEOPLE).size >= 4)
        for (people in 1..MOST_PEOPLE) assertTrue("$people", posesFor(people = people).map { it.style }.toSet().size >= 2)
        assertEquals(GUIDES, posesFor())
        for (guide in GUIDES) assertTrue(guide.id, guide in posesFor(guide.occasions.first(), guide.people.coerceAtMost(MOST_PEOPLE), guide.style))
    }

    /** People who walk hand in hand need space. People who hug do not. */
    @Test fun theSpacingFollowsThePose() {
        fun two(guide: PoseGuide, gap: Float): List<Cue> {
            val good = guide.correct()
            val width = 0.1f
            val faces = listOf(-1, 1).map { good.faces.first().copy(centerX = 0.5f + it * width * (1 + gap) / 2, width = width) }
            return allCues(good.copy(faces = faces), guide.shot.spec)
        }
        val walk = guideOf("pose-hands")!!
        val hug = guideOf("pose-hug")!!
        assertEquals(emptyList<Cue>(), two(walk, 1.8f))
        assertEquals(listOf(Cue.CLOSE_GAP), two(walk, 3f))
        assertEquals(listOf(Cue.CLOSE_GAP), two(hug, 0.6f))
        assertEquals(emptyList<Cue>(), two(hug, 0f))
    }

    /** The user holds the phone. "Step back" is wrong, and a raised arm is not a fault. */
    @Test fun aSelfieOpensTheCorrectCameraAndUsesItsOwnWords() {
        val selfies = posesFor(style = PoseStyle.SELFIE)
        assertEquals("a selfie is simple, so there are few", 3, selfies.size)
        assertEquals(listOf("pose-mirror"), selfies.filter { it.framing.front == false }.map { it.id })
        assertTrue(selfies.all { it.framing.front != null })
        val high = guideOf("pose-high")!!
        val tilted = high.correct().copy(body = BodyReading(leftShoulder = Spot(0.6f, 0.4f), rightShoulder = Spot(0.3f, 0.6f)))
        assertTrue(Cue.LEVEL_SHOULDERS in allCues(tilted, high.shot.spec))
        val held = tilted.copy(around = Around(mirror = true, inHand = true))
        assertEquals(emptyList<Cue>(), allCues(held, high.shot.spec))
        assertEquals("Hold the phone farther away", Cue.STEP_BACK.lines(held).single().of(Language.ENGLISH))
    }

    /** People do not stand still. The guide must never stop with an error, take two photos, or go to a step that does not exist. */
    @Test fun aRestlessPersonDoesNotBreakTheGuide() {
        val random = Random(11)
        for (guide in GUIDES) repeat(20) {
            val coach = Coach(guide.shot.spec)
            val good = guide.correct()
            var photos = 0
            for (now in 0L..40_000L step 100) {
                val reading = when (random.nextInt(10)) {
                    0 -> FrameReading(emptyList(), light)
                    1, 2 -> good.copy(faces = good.faces.map { it.copy(centerX = random.nextFloat(), height = random.nextFloat() * 0.7f, yaw = random.nextFloat() * 180f - 90f, pitch = random.nextFloat() * 90f - 45f) })
                    3 -> good.copy(faces = good.faces.map { it.copy(smile = null, eyesOpen = null) })
                    else -> good
                }
                if (random.nextInt(60) == 0) coach.next()
                if (random.nextInt(90) == 0) coach.go(GuideStep.entries.random(random))
                val state = coach.update(reading, now)
                if (state.capture) { photos++; assertEquals("${guide.id}: a photo only at the last step", GuideStep.FACE, state.step) }
            }
            assertTrue("${guide.id} took $photos photos", photos <= 1)
        }
    }

    /** A person who stops for a minute in the wrong place must still get the photo when the place is correct. */
    @Test fun aSlowPersonStillGetsThePhoto() = GUIDES.forEach { guide ->
        val coach = Coach(guide.shot.spec)
        val far = guide.correct().let { it.copy(faces = it.faces.map { face -> face.copy(height = 0.03f) }) }
        assertFalse(guide.id, coach.run(far, 0, 60_000).any { it.capture })
        assertEquals(guide.id, 1, coach.run(guide.correct(), 60_100, 95_000).count { it.capture })
    }
}