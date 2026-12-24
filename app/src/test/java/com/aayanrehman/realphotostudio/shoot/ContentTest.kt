package com.aayanrehman.realphotostudio.shoot

import com.aayanrehman.realphotostudio.director.Language
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Checks the pictures, the poses and the ideas as a set. */
class ContentTest {
    private val pictures = File("src/main/res/drawable-nodpi").listFiles()!!.toList()

    @Test fun eachPictureIsUsedAndSmall() {
        val code = File("src/main").walk().filter { it.extension == "kt" || it.extension == "xml" }.joinToString("\n") { it.readText() }
        for (picture in pictures) {
            assertTrue("${picture.name} is not used", Regex("drawable[./]${picture.nameWithoutExtension}\\b").containsMatchIn(code))
            assertTrue("${picture.name} is ${picture.length() / 1024} KB", picture.length() < 250 * 1024)
        }
    }

    @Test fun eachPoseHasItsOwnOutline() {
        assertEquals(GUIDES.size, GUIDES.map { it.outline }.toSet().size)
        for (pose in GUIDES) assertTrue(pose.id, pictures.any { it.name == "o_${pose.id.removePrefix("pose-")}.webp" })
    }

    /** The app is for all people. Traditional clothes have a place, but they do not lead. */
    @Test fun traditionalPosesAreAModeratePart() {
        val traditional = GUIDES.filter { it.occasions == setOf(Occasion.WEDDING) }
        assertTrue("${traditional.size} of ${GUIDES.size}", traditional.isNotEmpty() && traditional.size * 3 <= GUIDES.size)
        assertEquals(Occasion.WEDDING, Occasion.entries.last())
        assertTrue(IDEAS.count { it.shot == Shots.traditional } * 4 <= IDEAS.size)
        assertTrue(Pack.entries.take(3).none { Shots.traditional in it.shots })
    }

    @Test fun eachTextHasBothLanguages() {
        val texts = GUIDES.flatMap { listOfNotNull(it.title, it.place, it.body, it.hands, it.face, it.prop) } + IDEAS.flatMap { it.steps + it.title + it.quick } +
            Occasion.entries.map { it.title } + Pack.entries.flatMap { listOf(it.title, it.detail) } + Shots.all.flatMap { listOf(it.title, it.tip) }
        for (text in texts) {
            assertTrue(text.of(Language.ENGLISH), text.of(Language.ENGLISH).none { it in '\u0900'..'\u097F' })
            assertTrue(text.of(Language.HINDI), text.of(Language.HINDI).any { it in '\u0900'..'\u097F' })
        }
    }

    @Test fun thereIsAnIdeaAtEachHour() {
        assertEquals(IDEAS.size, IDEAS.map { it.id }.toSet().size)
        for (hour in 0..23) for (turn in 0..IDEAS.size) for (shot in Shots.all + null) {
            val ideas = quickIdeas(hour, shot, turn = turn)
            assertEquals("hour $hour", 3, ideas.toSet().size)
            assertTrue(ideas.all { hour in it.hours })
        }
    }
}