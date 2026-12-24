package com.aayanrehman.realphotostudio.director

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.sin

/*
 * The drawing over the live picture. This file decides what to draw, and ui/StencilView.kt draws it.
 *
 * All positions are as the user sees them on the screen: a selfie is a mirror picture.
 * Both X and Y use the height of the picture as the unit, so that a circle stays a circle.
 */

/** The width of the picture, when its height is 1. */
const val FRAME_WIDTH = 0.75f

enum class Tone { GUIDE, GOOD, FIX }

sealed interface Mark {
    /** An oval around a face, or around a hand. */
    data class Ring(val x: Float, val y: Float, val width: Float, val height: Float, val tone: Tone) : Mark
    data class Line(val points: List<Spot>, val tone: Tone) : Mark
    data class Arrow(val from: Spot, val to: Spot) : Mark
    /** Small arrows around an area. They point out when it must become larger. */
    data class Resize(val x: Float, val y: Float, val width: Float, val height: Float, val larger: Boolean) : Mark
    /** Four corners around a thing. */
    data class Corners(val x: Float, val y: Float, val width: Float, val height: Float, val tone: Tone) : Mark
    /** The phone must go up or down. */
    data class MovePhone(val up: Boolean) : Mark
    /** The head must turn. One side, or either side when [right] is null. */
    data class Turn(val x: Float, val y: Float, val radius: Float, val right: Boolean?) : Mark
    /** The side that the light comes from, or must come from. */
    data class Sun(val x: Float, val y: Float) : Mark
    data class Smile(val x: Float, val y: Float, val width: Float) : Mark
    /** The angle of the phone: 0 is level, 90 is straight down. */
    data class Angle(val down: Float, val good: List<ClosedFloatingPointRange<Float>>) : Mark
    /** The line of the horizon, with the lean of the phone in degrees. */
    data class Horizon(val roll: Float, val tone: Tone) : Mark
    /** Lines at one third and two thirds of the height. */
    data object Thirds : Mark
}

data class Stencil(
    val marks: List<Mark> = emptyList(),
    /** The person or the thing is in the correct place. */
    val locked: Boolean = false,
    val ready: Boolean = false,
)

/** What to draw for this photo now. [reading] is null before the first picture. */
fun stencil(shot: ShotSpec, reading: FrameReading?, cue: Cue): Stencil {
    val seen = reading?.asSeen()
    val drawing = when (shot.subject) {
        Subject.PERSON, Subject.CHILD -> onePerson(shot, seen, reading, cue)
        Subject.COUPLE, Subject.GROUP -> manyPeople(shot, seen, cue)
        else -> thing(shot, seen, cue)
    }
    return drawing.copy(ready = cue == Cue.HOLD)
}

/** The picture as it is on the screen. */
private fun FrameReading.asSeen(): FrameReading {
    if (!around.mirror) return this
    fun Spot?.turned(width: Float) = this?.let { Spot(width - it.x, it.y) }
    return copy(
        faces = faces.map { it.copy(centerX = 1f - it.centerX, yaw = -it.yaw, roll = -it.roll) },
        light = light.copy(side = -light.side),
        body = body?.run {
            copy(
                leftShoulder = leftShoulder.turned(aspect), rightShoulder = rightShoulder.turned(aspect),
                leftElbow = leftElbow.turned(aspect), rightElbow = rightElbow.turned(aspect),
                leftWrist = leftWrist.turned(aspect), rightWrist = rightWrist.turned(aspect),
                leftHip = leftHip.turned(aspect), rightHip = rightHip.turned(aspect),
                leftAnkle = leftAnkle.turned(aspect), rightAnkle = rightAnkle.turned(aspect),
                leftEye = leftEye.turned(aspect), rightEye = rightEye.turned(aspect),
            )
        },
        main = main?.let { it.copy(x = 1f - it.x) },
    )
}

private val FaceReading.x get() = centerX * FRAME_WIDTH
private val FaceReading.wide get() = width * FRAME_WIDTH
private fun FaceReading.ring(tone: Tone) = Mark.Ring(x, centerY, maxOf(wide, height * 0.76f) * 1.12f, height * 1.18f, tone)

/** The same limits as the director. */
private fun FaceReading.inPlace(shot: ShotSpec) =
    height in shot.faceHeight && if (shot.subject == Subject.CHILD) abs(centerX - 0.5f) <= 0.25f
    else abs(centerX - 0.5f) <= 0.14f && centerY in shot.faceCenterY

private val ClosedFloatingPointRange<Float>.middle get() = (start + endInclusive) / 2

/** Corners around the place for the body. [head] is the height of the face, and [wide] is in heads. */
private fun frame(x: Float, y: Float, head: Float, tall: Boolean, wide: Float = 3f, tone: Tone = Tone.GUIDE): Mark.Corners {
    val top = (y - head * 0.85f).coerceAtLeast(0.02f)
    // The words are at the bottom of the picture. A frame for the upper body ends above them.
    val bottom = if (tall) (y + head * 8.2f).coerceAtMost(0.97f) else 0.76f
    return Mark.Corners(x, (top + bottom) / 2, (head * wide).coerceIn(0.2f, FRAME_WIDTH * 0.9f), bottom - top, tone)
}

/** The place for the person, as large as the photo needs. */
internal fun goal(shot: ShotSpec): Mark.Corners =
    // The middle of the limits cuts the feet off. This size shows all of the body.
    if (shot.fullBody) frame(FRAME_WIDTH / 2, 0.13f.coerceIn(shot.faceCenterY), 0.088f.coerceIn(shot.faceHeight), tall = true, wide = 3.4f)
    else frame(FRAME_WIDTH / 2, shot.faceCenterY.middle, shot.faceHeight.middle, tall = false)

private fun onePerson(shot: ShotSpec, seen: FrameReading?, raw: FrameReading?, cue: Cue): Stencil {
    val face = seen?.people()?.firstOrNull() ?: return Stencil(listOf(goal(shot)))
    val body = seen.body
    val mirror = raw?.around?.mirror == true
    if (cue == Cue.ONE_PERSON) return Stencil(marks = seen.people().drop(1).map { it.ring(Tone.FIX) })

    val locked = face.inPlace(shot)
    val top = Spot(face.x, face.centerY - face.height * 0.75f)
    val chin = Spot(face.x, face.centerY + face.height * 0.62f)
    val marks = buildList {
        if (!locked) add(goal(shot))
        if (cue == Cue.HOLD) add(frame(face.x, face.centerY, face.height, shot.fullBody, tone = Tone.GOOD))
        when (cue) {
            Cue.COME_CLOSER, Cue.STEP_BACK -> add(Mark.Resize(face.x, face.centerY, face.wide * 1.2f, face.height * 1.3f, cue == Cue.COME_CLOSER))
            Cue.CENTER -> toMiddle(face.x, face.centerY, face.height * 0.5f)?.let(::add)
            Cue.RAISE_CAMERA, Cue.LOWER_CAMERA -> add(Mark.MovePhone(cue == Cue.RAISE_CAMERA))
            Cue.EYE_LEVEL -> add(Mark.MovePhone(up = false))
            Cue.LEVEL_HEAD -> {
                val half = face.height * 0.62f
                val y = face.centerY - face.height * 0.1f
                add(Mark.Line(listOf(Spot(face.x - half, y), Spot(face.x + half, y)), Tone.GUIDE))
                along(body?.leftEye, body?.rightEye, half)?.let { add(Mark.Line(it, Tone.FIX)) }
            }
            Cue.CHIN_DOWN -> add(Mark.Arrow(chin, Spot(chin.x, chin.y + face.height * 0.32f)))
            Cue.CHIN_UP -> add(Mark.Arrow(Spot(chin.x, chin.y + face.height * 0.32f), chin))
            Cue.TURN_SLIGHTLY, Cue.FACE_THE_LIGHT -> add(Mark.Turn(face.x, face.centerY, face.height * 0.72f, null))
            // The lens of a selfie is above the picture. The back camera is not on this side of the phone.
            Cue.LOOK_AT_CAMERA -> if (mirror) add(Mark.Arrow(top, Spot(FRAME_WIDTH / 2, minOf(0.03f, top.y - 0.04f))))
            Cue.EVEN_LIGHT, Cue.MATCH_LIGHT -> {
                val wanted = if (cue == Cue.MATCH_LIGHT) (shot.lightSide ?: 0f) * (if (mirror) -1 else 1) else seen.light.side
                val right = wanted > 0f
                add(Mark.Sun(if (right) FRAME_WIDTH - 0.07f else 0.07f, face.centerY))
            }
            Cue.LEVEL_SHOULDERS -> {
                val a = body?.leftShoulder
                val b = body?.rightShoulder
                if (a != null && b != null) {
                    val y = (a.y + b.y) / 2
                    add(Mark.Line(listOf(Spot(minOf(a.x, b.x), y), Spot(maxOf(a.x, b.x), y)), Tone.GUIDE))
                    add(Mark.Line(listOf(a, b), Tone.FIX))
                }
            }
            Cue.HANDS_DOWN -> listOfNotNull(body?.leftWrist, body?.rightWrist)
                .filter { hypot(it.x - face.x, it.y - face.centerY) < face.height * 0.75f }
                .forEach {
                    val size = face.height * 0.4f
                    add(Mark.Ring(it.x, it.y, size, size, Tone.FIX))
                    add(Mark.Arrow(Spot(it.x, it.y + size * 0.6f), Spot(it.x, it.y + size * 1.5f)))
                }
            Cue.LEFT_ARM -> arm(body?.leftShoulder, body?.leftElbow, body?.leftWrist)?.let(::add)
            Cue.RIGHT_ARM -> arm(body?.rightShoulder, body?.rightElbow, body?.rightWrist)?.let(::add)
            Cue.SHOW_FEET -> add(Mark.Resize(face.x, face.centerY + face.height * 3.4f, face.height * 3f, face.height * 8.6f, larger = false))
            Cue.SMILE -> add(face.smileMark())
            else -> Unit
        }
    }
    return Stencil(marks, locked)
}

private fun FaceReading.smileMark() = Mark.Smile(x, centerY + height * 0.27f, height * 0.36f)

private fun arm(vararg joints: Spot?) = joints.filterNotNull().takeIf { it.size >= 2 }?.let { Mark.Line(it, Tone.FIX) }

/** A line through two points, [half] long on each side. */
private fun along(a: Spot?, b: Spot?, half: Float): List<Spot>? {
    if (a == null || b == null) return null
    val length = hypot(a.x - b.x, a.y - b.y)
    if (length < 0.005f) return null
    val dx = (a.x - b.x) / length * half
    val dy = (a.y - b.y) / length * half
    val x = (a.x + b.x) / 2
    val y = (a.y + b.y) / 2
    return listOf(Spot(x - dx, y - dy), Spot(x + dx, y + dy))
}

private fun toMiddle(x: Float, y: Float, from: Float): Mark? {
    val gap = FRAME_WIDTH / 2 - x
    if (abs(gap) < 0.02f) return null
    val side = if (gap > 0) 1 else -1
    // The arrow starts at the edge of the face. A short way still gets an arrow that is long enough to see.
    val start = x + side * from
    return Mark.Arrow(Spot(start, y), Spot(start + side * abs(gap).coerceAtLeast(0.07f), y))
}

private fun manyPeople(shot: ShotSpec, seen: FrameReading?, cue: Cue): Stencil {
    val people = seen?.people().orEmpty()
    if (people.size < 2 || cue == Cue.TWO_ROWS) return Stencil(listOf(Mark.Corners(FRAME_WIDTH / 2, 0.42f, FRAME_WIDTH * 0.86f, 0.66f, Tone.GUIDE)))

    val left = people.minOf { it.left }
    val right = people.maxOf { it.right }
    val top = people.minOf { it.centerY - it.height / 2 }
    val bottom = people.maxOf { it.centerY + it.height / 2 }
    val x = (left + right) / 2 * FRAME_WIDTH
    val y = (top + bottom) / 2
    val wide = (right - left) * FRAME_WIDTH
    fun wrong(face: FaceReading) = when (cue) {
        Cue.EVERYONE_LOOKS -> face.looksAway(shot.turn.endInclusive)
        Cue.OPEN_EYES -> face.eyesClosed()
        Cue.SAME_DISTANCE -> face == people.last()
        Cue.EVERYONE_IN -> face.left < 0.01f || face.right > 0.99f || face.centerY - face.height / 2 < 0.01f
        else -> false
    }
    val marks = buildList {
        // A ring is only on a person who must change something.
        people.filter(::wrong).forEach { add(it.ring(Tone.FIX)) }
        if (cue == Cue.HOLD) add(Mark.Corners(x, y, (wide * 1.15f).coerceAtMost(FRAME_WIDTH * 0.94f), (bottom - top) * 1.5f, Tone.GOOD))
        when (cue) {
            Cue.COME_CLOSER, Cue.STEP_BACK -> add(Mark.Resize(x, y, wide * 1.12f, (bottom - top) * 1.4f, cue == Cue.COME_CLOSER))
            Cue.CENTER -> toMiddle(x, y, wide / 2 + 0.02f)?.let(::add)
            Cue.RAISE_CAMERA, Cue.LOWER_CAMERA -> add(Mark.MovePhone(cue == Cue.RAISE_CAMERA))
            Cue.EVERYONE_IN -> {
                people.filter { it.left < 0.01f }.forEach { add(Mark.Arrow(Spot(it.right * FRAME_WIDTH + 0.02f, it.centerY), Spot(it.right * FRAME_WIDTH + 0.11f, it.centerY))) }
                people.filter { it.right > 0.99f }.forEach { add(Mark.Arrow(Spot(it.left * FRAME_WIDTH - 0.02f, it.centerY), Spot(it.left * FRAME_WIDTH - 0.11f, it.centerY))) }
                if (none { it is Mark.Arrow }) add(Mark.MovePhone(up = true))
            }
            Cue.CLOSE_GAP -> people.sortedBy { it.centerX }.zipWithNext().maxBy { (a, b) -> b.left - a.right }.let { (a, b) ->
                val from = a.right * FRAME_WIDTH + 0.015f
                val to = b.left * FRAME_WIDTH - 0.015f
                val middle = (from + to) / 2
                add(Mark.Arrow(Spot(from, a.centerY), Spot(middle - 0.01f, a.centerY)))
                add(Mark.Arrow(Spot(to, b.centerY), Spot(middle + 0.01f, b.centerY)))
            }
            Cue.SMILE -> people.filter { (it.smile ?: 1f) < 0.3f }.forEach { add(it.smileMark()) }
            else -> Unit
        }
    }
    return Stencil(marks = marks, locked = true)
}

private fun thing(shot: ShotSpec, seen: FrameReading?, cue: Cue): Stencil {
    val tilt = seen?.around?.tilt
    val main = seen?.main
    val subject = shot.subject
    if (subject == Subject.PLACE) {
        val level = tilt?.takeIf { it.down < 50f }
        return Stencil(marks = listOfNotNull(Mark.Thirds, level?.let { Mark.Horizon(it.roll, if (abs(it.roll) <= 3f) Tone.GOOD else Tone.FIX) }))
    }
    // The same limits as the director.
    val placed = main != null && maxOf(main.width, main.height) >= 0.42f && abs(main.x - 0.5f) <= 0.2f &&
        (subject != Subject.THING || maxOf(main.width, main.height) <= 0.96f)
    val middle = FRAME_WIDTH / 2
    val marks = buildList {
        when {
            // The ring of the plate has the shape that the angle of the phone gives.
            subject == Subject.FOOD && (!placed || cue == Cue.FOOD_ANGLE) -> {
                val flat = tilt?.let { sin(it.down.coerceIn(15f, 90f) * PI.toFloat() / 180f) } ?: 0.7f
                add(Mark.Ring(middle, 0.44f, FRAME_WIDTH * 0.8f, FRAME_WIDTH * 0.8f * flat, Tone.GUIDE))
            }
            placed -> if (cue == Cue.HOLD) add(main!!.corners(Tone.GOOD))
            else -> add(Mark.Corners(middle, 0.42f, FRAME_WIDTH * 0.68f, 0.5f, Tone.GUIDE))
        }
        when (cue) {
            Cue.COME_CLOSER, Cue.STEP_BACK -> if (main != null) add(Mark.Resize(main.x * FRAME_WIDTH, main.y, main.width * FRAME_WIDTH * 0.7f, main.height * 0.7f, cue == Cue.COME_CLOSER))
            Cue.CENTER -> if (main != null) toMiddle(main.x * FRAME_WIDTH, main.y, 0f)?.let(::add)
            Cue.EYE_LEVEL -> add(Mark.MovePhone(up = false))
            Cue.LEVEL_PHONE -> if (tilt != null) add(Mark.Horizon(tilt.roll, Tone.FIX))
            else -> Unit
        }
        if (tilt != null && tilt.down in -10f..100f) {
            if (cue == Cue.FOOD_ANGLE) add(Mark.Angle(tilt.down, listOf(22f..58f, 78f..90f)))
            if (cue == Cue.EYE_LEVEL) add(Mark.Angle(tilt.down, listOf(0f..28f)))
        }
    }
    return Stencil(marks, placed)
}

private fun MainThing.corners(tone: Tone): Mark.Corners {
    // A thing at the edge still gets corners that are in the picture.
    val left = (x - width / 2).coerceIn(0.03f, 0.9f)
    val right = (x + width / 2).coerceIn(0.1f, 0.97f)
    val top = (y - height / 2).coerceIn(0.03f, 0.9f)
    val bottom = (y + height / 2).coerceIn(0.1f, 0.97f)
    return Mark.Corners((left + right) / 2 * FRAME_WIDTH, (top + bottom) / 2, (right - left) * FRAME_WIDTH, bottom - top, tone)
}
