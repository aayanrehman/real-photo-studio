package com.aayanrehman.realphotostudio.camera

import com.aayanrehman.realphotostudio.director.FaceReading
import com.aayanrehman.realphotostudio.shoot.Txt
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.log2
import kotlin.math.pow

/**
 * The light of the photo. It works as a photographer does: measure the face in stops, change only what is out of range, and measure again.
 * This is the same work as docs/iphone/js/light.js. Change both together. The rules and their sources are in docs/HANDOFF.md.
 */
enum class Part(val title: Txt, val low: Double, val high: Double, /** A smaller change is not visible. */ val touch: Double) {
    /** [EV] and [FACE] are in stops. The others are parts of 1. */
    EV(Txt("Exposure", "एक्सपोज़र"), -1.5, 1.5, 0.15),
    FACE(Txt("Face light", "चेहरे की रोशनी"), 0.0, 1.5, 0.15),
    SHADOWS(Txt("Shadows", "छाया"), 0.0, 1.0, 0.1),
    HIGHLIGHTS(Txt("Highlights", "चमकीले हिस्से"), -1.0, 0.0, 0.15),
    WARMTH(Txt("Warmth", "गर्माहट"), -1.0, 1.0, 0.1),
    DEPTH(Txt("Contrast", "कंट्रास्ट"), -0.5, 1.0, 0.1),
    COLOR(Txt("Color", "रंग"), -1.0, 1.0, 0.1),
}

/** One value for each [Part]. */
data class Grade(private val values: List<Double> = List(Part.entries.size) { 0.0 }) {
    constructor(vararg values: Double) : this(values.toList())

    operator fun get(part: Part): Double = values[part.ordinal]
    fun with(part: Part, value: Double) = Grade(values.mapIndexed { i, old -> if (i == part.ordinal) value else old })
    val changed: List<Part> get() = Part.entries.filter { abs(this[it]) > 0.04 }
    val plain: Boolean get() = changed.isEmpty()
    fun farFrom(other: Grade) = Part.entries.any { abs(this[it] - other[it]) > if (it == Part.EV || it == Part.FACE) 0.35 else 0.25 }
    /** From this grade to [other]. [part] is 0 to 1. */
    fun toward(other: Grade, part: Double) = Grade(values.mapIndexed { i, old -> old + (other.values[i] - old) * part })

    companion object {
        val PLAIN = Grade()
    }
}

/** A small picture, upright. Each value is 0xRRGGBB. */
class Pixels(val width: Int, val height: Int, val colors: IntArray)

/** A face in parts of the picture. */
data class FaceSpot(val x: Float, val y: Float, val width: Float, val height: Float)

/** The faces in the part of the picture that the photo keeps. */
fun List<FaceReading>.spotsIn(area: Region): List<FaceSpot> {
    val w = area.right - area.left
    val h = area.bottom - area.top
    return sortedByDescending { it.height }.map { FaceSpot((it.centerX - area.left) / w, (it.centerY - area.top) / h, it.width / w, it.height / h) }
        .filter { it.x in 0f..1f && it.y in 0f..1f }
}

/** The centered part of a picture with the shape [aspect] (width divided by height) that a photo with the shape [wanted] keeps. */
fun centered(aspect: Float, wanted: Float): Region {
    val w = minOf(1f, wanted / aspect)
    val h = minOf(1f, aspect / wanted)
    return Region((1 - w) / 2, (1 - h) / 2, (1 + w) / 2, (1 + h) / 2)
}

private object Rules {
    const val LOW = -1.0
    const val GOAL = -0.5
    /** A dark face in good light has bright points. A face in the shade has none. So dark skin in good light stays as it is. */
    const val SHINE = 0.0
    const val RATIO = 1.8
    const val FLAT = 3.0
    /** The part of the picture that may become pure white because of the app. */
    const val BURN = 0.01
    const val MOST = 1.3
    const val MOST_FACE = 0.8
    const val MOST_FILL = 0.6
}

private const val MIDDLE = 0.18
private val LINE = DoubleArray(256) { (it / 255.0).pow(2.2) }
private fun stops(value: Double) = log2(value.coerceAtLeast(0.0004) / MIDDLE)
private fun smooth(a: Double, b: Double, x: Double): Double = ((x - a) / (b - a)).coerceIn(0.0, 1.0).let { it * it * (3 - 2 * it) }
internal fun luma(r: Double, g: Double, b: Double) = r * 0.299 + g * 0.587 + b * 0.114
/** As in JavaScript, so that both apps give the same numbers. */
private fun round(value: Double) = floor(value + 0.5)
/** The light for a face becomes weaker from the middle of the face. [across] is width divided by height of the picture. */
internal fun nearX(x: Double, face: FaceSpot, across: Double) = ((x - face.x) * across / face.height / 0.85).let { exp(-it * it * 1.1) }
internal fun nearY(y: Double, face: FaceSpot) = ((y - face.y) / face.height / 1.15).let { exp(-it * it * 1.1) }

/** Gives the light to one point. [close] tells how near a face is, 0 to 1. The live picture (ui/LiveLight.kt) and the photo (Develop.kt) do the same work. */
internal class Tone(private val look: Grade) {
    private val ev = look[Part.EV]
    private val face = look[Part.FACE]
    private val warmth = look[Part.WARMTH]
    private val red = 1 + 0.16 * warmth
    private val green = 1 + 0.02 * warmth
    private val blue = 1 - 0.16 * warmth
    private val color = 1 + look[Part.COLOR] * 0.6
    var r = 0.0
    var g = 0.0
    var b = 0.0

    fun at(r0: Double, g0: Double, b0: Double, close: Double) {
        var l = luma(r0, g0, b0)
        val push = ev + face * close * (1 - 0.75 * smooth(0.72, 0.98, l))
        val gain = 2.0.pow(push)
        val top = 2.0.pow(push.coerceAtLeast(0.0))
        val much = (push * 3).coerceIn(0.0, 1.0)
        fun tone(value: Double): Double {
            val x = value.pow(2.2) * gain
            // Bright parts bend, as on film. They do not become a white hole.
            val soft = if (x < 0.62 || much == 0.0) x else 0.62 + 0.38 * (1 - exp(-(x - 0.62) / 0.38)) / (1 - exp(-(top - 0.62) / 0.38))
            return (x + (soft - x) * much).coerceIn(0.0, 1.0).pow(1 / 2.2)
        }
        r = tone(r0); g = tone(g0); b = tone(b0)
        finish()
    }

    /** The second half: shadows, highlights, warmth, contrast and color. */
    fun finish() {
        var l = luma(r, g, b)
        val dark = 1 - l
        val k = (l + look[Part.SHADOWS] * 0.6 * l * dark * dark * dark + look[Part.HIGHLIGHTS] * 0.12 * smooth(0.5, 0.8, l) * (1 - smooth(0.85, 1.0, l))) / l.coerceAtLeast(0.001)
        val depth = look[Part.DEPTH] * 0.5
        fun bend(value: Double): Double = value.coerceIn(0.0, 1.0).let { it + (it * it * (3 - 2 * it) - it) * depth }
        r = bend(r * k * red); g = bend(g * k * green); b = bend(b * k * blue)
        l = luma(r, g, b)
        r = (l + (r - l) * color).coerceIn(0.0, 1.0); g = (l + (g - l) * color).coerceIn(0.0, 1.0); b = (l + (b - l) * color).coerceIn(0.0, 1.0)
    }
}

internal class Dot(val r: Double, val g: Double, val b: Double, val x: Double, val y: Double, val close: Double, val left: Boolean = false, val behind: Boolean = false)

/** The light of one face, in stops from middle gray. */
class FaceLight(val level: Double, val shine: Double, val ratio: Double, val burned: Double)

/** The numbers of a photographer, for one picture with one [Grade]. */
class Measure(val face: FaceLight?, val range: Double, val top: Double, val level: Double, val burned: Double, val bright: Double)

/** What the app knows about the light of one picture. */
class Reading internal constructor(internal val dots: List<Dot>, internal val skins: List<List<Dot>>, val frame: Double, val cast: Double, val strength: Double, val small: SmallPicture) {
    val plain: Measure = measure(Grade.PLAIN)

    fun measure(look: Grade): Measure {
        val tone = if (look.plain) null else Tone(look)
        fun light(it: Dot): Double {
            if (tone == null) return LINE[round(luma(it.r, it.g, it.b) * 255).toInt()]
            tone.at(it.r, it.g, it.b, it.close)
            return LINE[round(luma(tone.r, tone.g, tone.b) * 255).toInt()]
        }
        fun middle(list: List<Double>) = 2.0.pow(list.sumOf { log2(it.coerceAtLeast(0.0004)) } / list.size.coerceAtLeast(1))
        fun List<Double>.at(part: Double) = this[minOf(size - 1, (size * part).toInt())]
        val white = LINE[248]
        val lights = dots.map(::light)
        val all = lights.sorted()
        var back = 0
        var bright = 0
        dots.forEachIndexed { i, it -> if (it.behind) { back++; if (lights[i] >= LINE[244]) bright++ } }
        val faces = skins.map { list ->
            val values = list.map(::light)
            val sorted = values.sorted()
            val l = middle(values.filterIndexed { i, _ -> list[i].left })
            val r = middle(values.filterIndexed { i, _ -> !list[i].left })
            FaceLight(stops(middle(values)), stops(sorted.at(0.93)), abs(ln(l / r) / ln(2.0)), sorted.count { it >= white }.toDouble() / sorted.size)
        }
        // In a group, the face with the least light needs the help.
        val face = faces.reduceOrNull { a, b -> if (need(b) > need(a)) b else a }
        return Measure(face, stops(all.at(0.95)) - stops(all.at(0.05)), stops(all.at(0.98)), stops(middle(all)), all.count { it >= white }.toDouble() / all.size, if (back == 0) 0.0 else bright.toDouble() / back)
    }
}

/** Takes points from a small picture. */
fun readLight(picture: Pixels, faces: List<FaceSpot>): Reading {
    val width = picture.width
    val height = picture.height
    val main = faces.firstOrNull()
    // About 60 x 80 points, for each size of the picture.
    val step = (width / 60).coerceAtLeast(1)
    val across = width.toDouble() / height
    fun near(x: Double, y: Double) = faces.any { abs(x - it.x) < it.width * 0.8 && y > it.y - it.height * 0.85 }
    fun dot(px: Int, py: Int, left: Boolean = false, behind: Boolean = false): Dot {
        val color = picture.colors[py * width + px]
        val x = (px + 0.5) / width
        val y = (py + 0.5) / height
        val close = faces.take(4).maxOfOrNull { nearX(x, it, across) * nearY(y, it) } ?: 0.0
        return Dot((color shr 16 and 255) / 255.0, (color shr 8 and 255) / 255.0, (color and 255) / 255.0, x, y, close, left, behind)
    }
    val dots = ArrayList<Dot>()
    var sum = 0.0
    var red = 0.0
    var blue = 0.0
    var strength = 0.0
    var colored = 0
    for (py in minOf(1, height - 1) until height step step) for (px in minOf(1, width - 1) until width step step) {
        val x = (px + 0.5) / width
        val y = (py + 0.5) / height
        val person = near(x, y)
        // The sky, a window or a lamp. Clothes are not a light, so the search stops at the chin.
        val it = dot(px, py, behind = !person && (main == null || y < main.y + main.height * 0.6))
        val value = luma(it.r, it.g, it.b) * 255
        val high = maxOf(it.r, it.g, it.b)
        val part = if (high > 0) (high - minOf(it.r, it.g, it.b)) / high else 0.0
        dots += it
        sum += value
        if (value > 30 && value < 235) {
            strength += part
            colored++
            if (part < 0.5 && !person) { red += it.r; blue += it.b }
        }
    }
    // Each face gets its own close points: the skin, with no hair and no background.
    val skins = faces.take(4).map { face ->
        val fx = face.width * 0.34
        val y0 = face.y - face.height * 0.22
        val y1 = face.y + face.height * 0.32
        val sx = round(fx * width / 12).toInt().coerceAtLeast(1)
        val sy = round((y1 - y0) * height / 24).toInt().coerceAtLeast(1)
        val list = ArrayList<Dot>()
        var py = round(y0 * height).toInt().coerceAtLeast(0)
        while (py < minOf(height.toDouble(), y1 * height)) {
            var px = round((face.x - fx) * width).toInt().coerceAtLeast(0)
            while (px < minOf(width.toDouble(), (face.x + fx) * width)) {
                list += dot(px, py, left = (px + 0.5) / width < face.x)
                px += sx
            }
            py += sy
        }
        list
    }.filter { it.size > 20 }
    return Reading(dots, skins, sum / dots.size, if (blue > 0) red / blue else 1.0, if (colored > 0) strength / colored else 0.0, shrink(picture, faces))
}

/** How many stops of light a face misses. Zero for a face in range, and for dark skin in good light. */
private fun need(it: FaceLight) = if (it.level < Rules.LOW && it.shine < Rules.SHINE) minOf(Rules.GOAL - it.level, Rules.SHINE + 0.5 - it.shine) else 0.0

/** A dark face gets light until here, so that it looks good and not only correct. */
private fun enough(it: FaceLight) = it.level >= Rules.GOAL - 0.05 || it.shine >= Rules.SHINE + 0.5

/** What a photographer sees first. */
enum class LightKind(val title: Txt) {
    DARK(Txt("Your face is too dark", "चेहरा ज़्यादा अँधेरे में है")),
    BEHIND(Txt("The light is behind you", "रोशनी आपके पीछे है")),
    HARD(Txt("Part of your face is pure white", "चेहरे का हिस्सा एकदम सफ़ेद है")),
    SIDE(Txt("One side of your face is too dark", "चेहरे की एक तरफ़ अँधेरी है")),
    FLAT(Txt("The picture is flat", "तस्वीर फीकी है")),
    GOOD(Txt("The light is good", "रोशनी अच्छी है")),
}

fun kindOf(reading: Reading): LightKind = reading.plain.let { it ->
    val face = it.face
    when {
        face == null -> if (it.level < -2.6 && it.top < 0.3) LightKind.DARK else LightKind.GOOD
        need(face) > 0 -> if (it.bright > 0.07) LightKind.BEHIND else LightKind.DARK
        face.burned > 0.06 -> LightKind.HARD
        face.ratio > Rules.RATIO -> LightKind.SIDE
        // A plain wall is flat by nature. Only a photo of a person needs the contrast.
        it.range < Rules.FLAT -> LightKind.FLAT
        else -> LightKind.GOOD
    }
}

class LightPlan(val kind: LightKind, val look: Grade, val title: Txt)

/** The settings of the trained model, all together. The measured rules then stop each change that goes too far. */
fun TrainedEye.plan(reading: Reading): LightPlan {
    val kind = kindOf(reading)
    val before = reading.plain
    val wish = suggest(reading.small)
    fun step(value: Double) = round(value * 20) / 20
    var look = Grade.PLAIN
    for (part in Part.entries) if (abs(wish[part]) >= part.touch) look = look.with(part, step(wish[part].coerceIn(part.low, part.high)))
    look = look.with(Part.EV, look[Part.EV].coerceIn(-1.0, Rules.MOST)).with(Part.FACE, look[Part.FACE].coerceIn(0.0, Rules.MOST_FACE)).with(Part.SHADOWS, look[Part.SHADOWS].coerceIn(0.0, Rules.MOST_FILL))
    // Neon and an evening keep their color.
    if (reading.strength > 0.34) look = look.with(Part.WARMTH, look[Part.WARMTH].coerceIn(-0.15, 0.15))
    fun less(part: Part, bad: (Measure) -> Boolean) {
        while (look[part] > 0 && bad(reading.measure(look))) look = look.with(part, step(look[part] - 0.1).coerceAtLeast(0.0))
    }
    val face = before.face
    if (face != null && need(face) == 0.0) {
        // This face has good light. So nobody makes it brighter: dark skin stays dark skin.
        val brighter = { now: Measure -> now.face!!.level - face.level > 0.35 }
        less(Part.FACE, brighter)
        less(Part.EV, brighter)
        less(Part.SHADOWS, brighter)
    }
    less(Part.EV) { it.burned - before.burned > Rules.BURN }
    // A face that is still too dark gets the rest of the light.
    if (face != null && need(face) > 0) for ((part, most) in listOf(Part.EV to Rules.MOST, Part.FACE to Rules.MOST_FACE)) while (look[part] < most) {
        val now = reading.measure(look)
        if (enough(now.face!!) || (part == Part.EV && now.burned - before.burned > Rules.BURN)) break
        look = look.with(part, minOf(most, step(look[part] + 0.1)))
    }
    for (part in Part.entries) if (abs(look[part]) < 0.05) look = look.with(part, 0.0)
    return LightPlan(kind, look, titleOf(reading, kind, look))
}

/** Names the largest change, when the light on the face is not the problem. */
private fun titleOf(reading: Reading, kind: LightKind, look: Grade): Txt {
    if (kind == LightKind.DARK && reading.plain.face == null) return Txt("The picture is too dark", "तस्वीर ज़्यादा अँधेरी है")
    if (kind != LightKind.GOOD || look.plain) return kind.title
    val part = look.changed.maxBy { abs(look[it]) / it.touch }
    val up = look[part] > 0
    return when (part) {
        Part.EV -> if (up) Txt("A little dark", "थोड़ा अँधेरा है") else Txt("Too bright", "ज़्यादा चमक है")
        Part.FACE -> Txt("Your face needs light", "चेहरे को रोशनी चाहिए")
        Part.SHADOWS -> Txt("The shadows are too dark", "छाया ज़्यादा गहरी है")
        Part.HIGHLIGHTS -> Txt("The bright parts are too strong", "चमकीले हिस्से ज़्यादा तेज़ हैं")
        Part.WARMTH -> if (up) Txt("The colors are too cold", "रंग ज़्यादा ठंडे हैं") else Txt("The colors are too yellow", "रंग ज़्यादा पीले हैं")
        Part.DEPTH -> if (up) Txt("Not enough contrast", "कंट्रास्ट कम है") else Txt("Too much contrast", "कंट्रास्ट ज़्यादा है")
        Part.COLOR -> if (up) Txt("The colors are weak", "रंग फीके हैं") else Txt("The colors are too strong", "रंग ज़्यादा गहरे हैं")
    }
}

/** One new light for the live picture. A [quiet] change needs no words: the same problem with a different amount. */
class LightChange(val look: Grade, val title: Txt, val quiet: Boolean)

/** Selects the light when the picture is calm, and again when the place changes. */
class LightPlanner(private val eye: TrainedEye) {
    var look = Grade.PLAIN
        private set
    private var setAt: Reading? = null
    private var kind: LightKind? = null
    private var last: Grade? = null
    private var since: Long? = null
    private var rest = 0L

    fun update(reading: Reading, nowMs: Long): LightChange? {
        val before = setAt
        val tint = before != null && (abs(log2(reading.cast / before.cast)) > 0.2 || abs(reading.strength - before.strength) > 0.06)
        val same = before != null && !tint && abs(reading.frame - before.frame) < 12 && kindOf(reading) == kind
        val plan = if (same) null else eye.plan(reading)
        val wanted = plan?.look ?: look
        // A person who moves gives a new plan each time. Wait for a calm one.
        if (last?.let(wanted::farFrom) == true) since = null
        last = wanted
        // The light stays until the place changes. Without this, the picture goes up and down.
        val moved = before == null || tint || abs(reading.frame - before.frame) > 22 || plan != null && plan.kind != kind || (before.plain.face == null) != (reading.plain.face == null)
        if (plan == null || before != null && !(moved && wanted.farFrom(look))) {
            since = null
            return null
        }
        val start = since ?: nowMs.also { since = it }
        if (nowMs - start < if (before == null) STILL_MS else MOVED_MS) return null
        val quiet = before != null && (plan.kind == kind || nowMs < rest)
        if (!quiet) rest = nowMs + REST_MS
        setAt = reading
        kind = plan.kind
        look = wanted
        since = null
        return LightChange(wanted, plan.title, quiet)
    }

    private companion object {
        const val STILL_MS = 700L
        const val MOVED_MS = 300L
        const val REST_MS = 2_700L
    }
}
