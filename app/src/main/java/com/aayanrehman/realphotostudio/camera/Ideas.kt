package com.aayanrehman.realphotostudio.camera

import com.aayanrehman.realphotostudio.shoot.Txt
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.log2
import kotlin.math.pow

/** One full set of settings that a photographer would try in this place. */
data class LightIdea(val key: String, val name: Txt, val look: Grade)

/** [title] says what kind of light this place has. */
data class LightIdeas(val title: Txt, val list: List<LightIdea>)

/**
 * [light], [low] and [range] are in stops: the face (or the picture), the dark parts, and the distance from dark to bright.
 * [cast] and [strength] are factors for the warmth and the strength of the colors.
 */
private enum class Way(val title: Txt, val light: Double = 0.0, val low: Double = 0.0, val range: Double = 0.0, val cast: Double = 1.0, val strength: Double = 1.0) {
    BRIGHT(Txt("Bright and soft", "चमकीला और मुलायम"), light = 0.35, low = 0.5, range = -0.3),
    GOLDEN(Txt("Warm glow", "गर्म चमक"), light = 0.12, range = 0.15, cast = 1.12, strength = 1.12),
    MOODY(Txt("Deep and moody", "गहरा मूड"), light = -0.4, range = 0.6, strength = 0.92),
    VIVID(Txt("Rich color", "गहरे रंग"), range = 0.3, strength = 1.2),
    CLEAN(Txt("Cool and clean", "ठंडा और साफ़"), light = 0.2, range = 0.2, cast = 0.93, strength = 0.94),
}

/** The kinds of light. The first idea fits the place best. */
private enum class Place(val title: Txt, vararg val ways: Way) {
    EVENING(Txt("Evening light", "शाम की रोशनी"), Way.MOODY, Way.VIVID, Way.GOLDEN),
    WARM(Txt("Warm light", "गर्म रोशनी"), Way.GOLDEN, Way.BRIGHT, Way.MOODY),
    STRONG(Txt("Strong light and shadow", "तेज़ रोशनी और छाया"), Way.MOODY, Way.BRIGHT, Way.VIVID),
    COLORFUL(Txt("A colorful place", "रंगीन जगह"), Way.VIVID, Way.BRIGHT, Way.MOODY),
    GRAY(Txt("Soft, gray light", "हल्की, धूसर रोशनी"), Way.GOLDEN, Way.CLEAN, Way.MOODY),
    SUNNY(Txt("A bright place", "चमकीली जगह"), Way.BRIGHT, Way.CLEAN, Way.GOLDEN),
    EVEN(Txt("Soft, even light", "मुलायम, बराबर रोशनी"), Way.BRIGHT, Way.GOLDEN, Way.MOODY),
}

private const val BURN = 0.01
/** More light gives a photo with noise. */
private const val MOST = 1.3
private fun line(value: Double) = value.coerceAtLeast(0.0004).pow(2.2)
private fun stops(value: Double) = log2(value.coerceAtLeast(0.0004) / 0.18)

private class Feel(val light: Double, val level: Double, val low: Double, val range: Double, val cast: Double, val strength: Double, val white: Double)

/** A smaller group of points is enough, and fast. */
private class Sample(reading: Reading) {
    private val dots = reading.dots.filterIndexed { i, _ -> i % 6 == 0 }
    private val skin = reading.skins.firstOrNull().orEmpty().filterIndexed { i, _ -> i % 2 == 0 }
    val hasFace = skin.isNotEmpty()

    /** What the eye sees in the picture with this [look]. */
    fun feel(look: Grade): Feel {
        val tone = Tone(look)
        fun at(it: Dot) {
            if (look.plain) { tone.r = it.r; tone.g = it.g; tone.b = it.b } else tone.at(it.r, it.g, it.b, it.close)
        }
        val lights = DoubleArray(dots.size)
        var red = 0.0
        var blue = 0.0
        var strength = 0.0
        var colored = 0
        var white = 0
        var sum = 0.0
        dots.forEachIndexed { i, it ->
            at(it)
            val l = luma(tone.r, tone.g, tone.b)
            val high = maxOf(tone.r, tone.g, tone.b)
            lights[i] = l
            sum += stops(line(l))
            if (l > 0.97) white++
            // The same points before and after. Else a change of the light looks like a change of the color.
            val old = luma(it.r, it.g, it.b)
            if (old > 0.12 && old < 0.92) {
                strength += if (high > 0) (high - minOf(tone.r, tone.g, tone.b)) / high else 0.0
                colored++
                red += tone.r
                blue += tone.b
            }
        }
        lights.sort()
        val low = stops(line(lights[(dots.size * 0.1).toInt()]))
        val high = stops(line(lights[(dots.size * 0.92).toInt()]))
        val level = sum / dots.size
        val face = skin.sumOf { at(it); stops(line(luma(tone.r, tone.g, tone.b))) }
        return Feel(if (hasFace) face / skin.size else level, level, low, high - low, if (blue > 0) red / blue else 1.0, if (colored > 0) strength / colored else 0.0, white.toDouble() / dots.size)
    }
}

/** The kind of light in this place, from the measured numbers. */
private fun placeOf(reading: Reading, now: Feel): Place = when {
    now.level < -2.3 -> Place.EVENING
    now.cast > 1.32 -> Place.WARM
    reading.plain.face?.let { it.ratio > 1.1 } ?: (now.range > 5) -> Place.STRONG
    now.strength > 0.36 -> Place.COLORFUL
    now.strength < 0.17 -> Place.GRAY
    now.level > -0.7 -> Place.SUNNY
    else -> Place.EVEN
}

/**
 * What a photographer would try in this place, on top of the light [base] that the app already set.
 * An idea has a goal that the app can measure. The app looks for the smallest settings that reach it, so the numbers are different in each place.
 * This is the same work as docs/iphone/js/ideas.js. Change both together.
 */
fun ideasFor(reading: Reading, base: Grade = Grade.PLAIN): LightIdeas {
    val some = Sample(reading)
    val now = some.feel(base)
    val place = placeOf(reading, now)
    val list = place.ways.map { way ->
        var look = base
        /** Moves one setting in small steps until [done]. It goes back one step when the picture gets [bad]. */
        fun move(part: Part, step: Double, most: Int, bad: (Feel) -> Boolean = { false }, done: (Feel) -> Boolean) {
            var i = 0
            while (i++ < most && !done(some.feel(look))) {
                val next = floor((look[part] + step) * 20 + 0.5) / 20
                if (next < part.low || next > (if (part == Part.EV) MOST else part.high) || bad(some.feel(look.with(part, next)))) return
                look = look.with(part, next)
            }
        }
        val burned = { seen: Feel -> seen.white - now.white > BURN }
        if (way.low > 0) move(Part.SHADOWS, 0.05, 10) { it.low - now.low >= way.low }
        // A picture with a strong contrast gets only a little more.
        if (way.range > 0) move(Part.DEPTH, 0.05, if (now.range < 5.5) 10 else 4) { it.range - now.range >= way.range }
        if (way.range < 0) move(Part.DEPTH, -0.05, 5) { it.range - now.range <= way.range }
        // Contrast changes the light too, so the exposure comes after it. The face never becomes too dark or white.
        if (way.light > 0) move(Part.EV, 0.05, 12, { burned(it) || (some.hasFace && it.light > 1.3) }) { it.light - now.light >= way.light }
        // The sky can stop the exposure. Then only the face gets the rest, as with a reflector.
        if (way.light > 0 && some.hasFace) move(Part.FACE, 0.05, 8, { it.light > 1.3 }) { it.light - now.light >= way.light }
        if (way.light < 0) move(Part.EV, -0.05, 12, { some.hasFace && it.light < minOf(-1.0, now.light - 0.15) }) { it.light - now.light <= way.light }
        if (way.light == 0.0) {
            val up = some.feel(look).light < now.light
            move(Part.EV, if (up) 0.05 else -0.05, 8, burned) { if (up) it.light >= now.light else it.light <= now.light }
        }
        // Light that is very warm already gets no more of it.
        if (way.cast > 1) {
            val goal = minOf(now.cast * way.cast, maxOf(now.cast * 1.04, 1.36))
            move(Part.WARMTH, 0.05, 8) { it.cast >= goal }
        }
        if (way.cast < 1) move(Part.WARMTH, -0.05, 6) { it.cast <= now.cast * way.cast }
        // Strong colors get only a little more.
        if (way.strength > 1) {
            val goal = now.strength * if (now.strength > 0.4) 1.06 else way.strength
            move(Part.COLOR, 0.05, 9) { it.strength >= goal }
        }
        if (way.strength < 1) move(Part.COLOR, -0.05, 6) { it.strength <= now.strength * way.strength }
        LightIdea(way.name.lowercase(), way.title, look)
    }
    return LightIdeas(place.title, list.filter { idea -> Part.entries.any { abs(idea.look[it] - base[it]) > 0.14 } })
}
