package com.aayanrehman.realphotostudio.director

import com.aayanrehman.realphotostudio.shoot.Txt
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

/** What the camera sees in one direction. */
data class RoomLook(
    /** The light, in exposure values. One step more is two times the light. */
    val level: Float,
    /** The part that is pure white, 0 to 1. */
    val blown: Float,
    /** The part with strong edges, 0 to 1. */
    val busy: Float,
    /** The mean color: brightness, blue and red, each 0 to 255. */
    val y: Float = 128f,
    val u: Float = 128f,
    val v: Float = 128f,
    val things: Set<Thing> = emptySet(),
)

/** The most important thing in this direction, for the user who turns. */
fun RoomLook.describe(late: Boolean): Txt {
    val thing = things.minByOrNull { it.type }
    return when {
        blown > 0.05f -> if (late) Txt("A strong light", "तेज़ लाइट") else Txt("Strong light, maybe a window", "तेज़ रोशनी, शायद खिड़की")
        thing != null -> Txt("I see: ${thing.title.of(Language.ENGLISH)}", "दिख रहा है: ${thing.title.of(Language.HINDI)}")
        level < DARK_ROOM -> Txt("A dark side", "अँधेरी तरफ़")
        busy < 0.1f -> Txt("A plain area. Good for a background", "सादी जगह। बैकग्राउंड के लिए अच्छी")
        else -> Txt("Many small things here", "यहाँ बहुत सी छोटी चीज़ें हैं")
    }
}

enum class PlanKind { LIGHT, BACKGROUND, CLOTHES, POSE, CAMERA }

/** One thing to do in this place, with the reason or the method. */
data class PlanItem(val kind: PlanKind, val title: Txt, val detail: Txt)

/** The result of a scan. A direction is a number of [RoomScan.SECTORS], clockwise. */
data class RoomPlan(
    /** The camera must point here. The person stands in front of it. */
    val best: Int,
    /** 0 to 100 for each direction. Null when the user did not show it. */
    val scores: List<Int?>,
    /** The strongest light, or null when the light is the same everywhere. */
    val light: Int?,
    val items: List<PlanItem>,
    /** What the camera saw in each direction. */
    val looks: List<RoomLook?> = emptyList(),
    val outside: Boolean = false,
    val late: Boolean = false,
) {
    val score: Int get() = scores[best] ?: 0
}

/**
 * Collects what the camera sees while the user turns around one time. The phone knows its direction, so the app
 * can compare the light behind the camera, which falls on the face, with the light and the things behind the person.
 */
class RoomScan {
    private class Sector {
        var count = 0
        val sums = FloatArray(6)
        val levels = mutableListOf<Float>()
        val things = mutableMapOf<Thing, Int>()
        private fun medianLevel(): Float {
            if (levels.isEmpty()) return sums[0] / count
            val sorted = levels.sorted()
            val mid = sorted.size / 2
            return if (sorted.size % 2 == 1) sorted[mid] else (sorted[mid - 1] + sorted[mid]) / 2f
        }
        fun mean(confirmedThings: Set<Thing>) = RoomLook(
            // Median ignores single exposure spikes while the camera settles after a turn.
            medianLevel(),
            sums[1] / count, sums[2] / count, sums[3] / count, sums[4] / count, sums[5] / count,
            confirmedThings,
        )
    }

    private val sectors = List(SECTORS) { Sector() }
    private var prevSector = -1
    private var prevLevel: Float? = null
    private var skipped = 0

    /** Things confirmed in sector [index]: seen there at least once and >= 2 times across it and its two neighbours. */
    private fun confirmedThings(index: Int): Set<Thing> {
        val here = sectors[index].things
        val left = sectors[Math.floorMod(index - 1, SECTORS)].things
        val right = sectors[Math.floorMod(index + 1, SECTORS)].things
        return here.keys.filter { (here[it] ?: 0) + (left[it] ?: 0) + (right[it] ?: 0) >= MIN_THING_SEEN }.toSet()
    }

    val seen: List<Boolean> get() = sectors.map { it.count >= LOOKS }
    val complete: Boolean get() = seen.count { it } >= SECTORS - 1
    /** A smaller part of the place is also useful. */
    val enough: Boolean get() = seen.count { it } >= 4

    fun add(degrees: Float, look: RoomLook) {
        val index = sectorOf(degrees)
        val last = prevLevel
        // Skip one sudden exposure spike while the camera settles after a turn.
        if (index == prevSector && last != null && abs(look.level - last) > 2.0f && skipped < 1) {
            skipped++
            prevLevel = look.level
            return
        }
        skipped = 0
        prevSector = index
        prevLevel = look.level
        val sector = sectors[index]
        sector.count++
        sector.levels += look.level
        floatArrayOf(look.level, look.blown, look.busy, look.y, look.u, look.v).forEachIndexed { i, value -> sector.sums[i] += value }
        look.things.forEach { sector.things.merge(it, 1, Int::plus) }
    }

    fun plan(shot: ShotSpec?, late: Boolean): RoomPlan? {
        val looks = sectors.indices.map { i -> if (sectors[i].count >= LOOKS) sectors[i].mean(confirmedThings(i)) else null }
        if (looks.all { it == null }) return null
        val plain = shot?.plainBackground == true
        val scores = looks.indices.map { index -> looks[index]?.let { score(it, behindCamera(looks, index), plain) } }
        // Two good neighbors are a plus: the user cannot stop at an exact angle.
        fun near(index: Int) = scores[Math.floorMod(index, SECTORS)] ?: 0
        val best = scores.indices.filter { scores[it] != null }.maxBy { near(it) * 4 + near(it - 1) + near(it + 1) }
        val known = looks.filterNotNull()
        val usual = known.map { it.level }.sorted()[known.size / 2]
        val brightest = looks.indices.maxBy { looks[it]?.level ?: -99f }
        val light = brightest.takeIf { looks[it]!!.level - usual > 1f }
        val outside = outside(known.flatMap { it.things }, usual) == true
        val view = PlanView(looks, best, scores, light, outside, late, plain, usual, looks[best]!!, behindCamera(looks, best))
        return RoomPlan(best, scores, light, listOfNotNull(view.lightItem(), view.backgroundItem(), view.clothesItem(), view.poseItem(), view.cameraItem()), looks, outside, late)
    }

    companion object {
        const val SECTORS = 12
        const val STEP = 360f / SECTORS
        private const val LOOKS = 3
        private const val MIN_THING_SEEN = 2

        fun sectorOf(degrees: Float) = Math.floorMod((degrees / STEP).roundToInt(), SECTORS)
    }
}

/** The light that falls on the face: the mean of the three directions behind the camera. */
private fun behindCamera(looks: List<RoomLook?>, index: Int): Float? {
    val half = looks.size / 2
    return listOf(half - 1, half, half + 1).mapNotNull { looks[(index + it) % looks.size]?.level }.takeIf { it.isNotEmpty() }?.average()?.toFloat()
}

/** 0 to 100. The face needs more light than the background, and the background must not take the attention. */
private fun score(look: RoomLook, front: Float?, plain: Boolean): Int {
    // The level is not known behind the camera when the user did not turn fully. Then use a middle value.
    val gain = front?.let { ((it - look.level + 1.5f) / 3f).coerceIn(0f, 1f) } ?: 0.4f
    val bright = (((front ?: look.level) - 3f) / 4f).coerceIn(0f, 1f)
    val safe = 1f - (look.blown / 0.2f).coerceIn(0f, 1f)
    val nice = !plain && look.things.any { it.type == ThingType.SCENERY }
    val mess = look.things.count { it.type == ThingType.MESS }.coerceAtMost(2) * 0.2f
    val clean = (1f - ((look.busy - if (nice) 0.25f else 0.05f) / 0.45f).coerceIn(0f, 1f) - mess).coerceAtLeast(0f)
    return (gain * 30 + bright * 15 + safe * 25 + clean * 30).roundToInt()
}

/** Everything that the text needs to know about the place. */
private class PlanView(
    val looks: List<RoomLook?>, val best: Int, val scores: List<Int?>, val light: Int?, val outside: Boolean, val late: Boolean,
    val plain: Boolean, val usual: Float, val back: RoomLook, front: Float?,
) {
    val onFace = front ?: usual

    private fun has(vararg things: Thing) = looks.any { look -> look != null && things.any { it in look.things } }

    fun lightItem(): PlanItem {
        val source = when {
            outside && late -> Txt("street light", "स्ट्रीट लाइट")
            outside -> Txt("sun", "सूरज")
            late -> Txt("lamp", "लैंप")
            else -> Txt("window", "खिड़की")
        }
        val en = source.of(Language.ENGLISH)
        val hi = source.of(Language.HINDI)
        // The clockwise way from the picture to the light: 0 is behind the person, 6 is behind the camera.
        val way = light?.let { Math.floorMod(it - best, looks.size) }
        val item = { a: String, b: String, c: String, d: String -> PlanItem(PlanKind.LIGHT, Txt(a, b), Txt(c, d)) }
        return when {
            outside && !late && usual > 14f -> item("Strong sun. Use the shade", "तेज़ धूप है। छाँव में जाइए", "The edge of a shadow gives soft light on the face.", "छाँव के किनारे चेहरे पर नरम रोशनी आती है।")
            way != null && (way <= 1 || way >= 11) -> when {
                outside -> item("The $en is behind the person", "$hi व्यक्ति के पीछे है", "Turn, so that it is behind the camera.", "घूमिए, ताकि वह कैमरे के पीछे हो।")
                late -> item("Turn off the lamp behind", "पीछे का लैंप बंद कीजिए", "It makes the face dark. Put a lamp behind the camera.", "उससे चेहरा काला दिखता है। लैंप कैमरे के पीछे रखिए।")
                else -> item("Close the curtain behind", "पीछे का परदा बंद कीजिए", "The window makes the face dark.", "खिड़की से चेहरा काला दिखता है।")
            }
            onFace < DARK_ROOM -> if (outside) {
                item("It is dark. Find a street light", "अँधेरा है। स्ट्रीट लाइट ढूँढिए", "Put it behind the camera. Night mode turns on alone.", "उसे कैमरे के पीछे रखिए। नाइट मोड अपने आप चालू होगा।")
            } else {
                item("Turn on one more light", "एक और लाइट जलाइए", "Put it behind the camera, at the height of the face.", "उसे कैमरे के पीछे, चेहरे की ऊँचाई पर रखिए।")
            }
            way == null -> item("The light is even", "रोशनी हर तरफ़ बराबर है", "There are no hard shadows on the face.", "चेहरे पर गहरी परछाईं नहीं पड़ेगी।")
            way in 4..8 -> item("The $en lights the face", "$hi से चेहरे पर रोशनी आएगी", if (outside) "Keep it behind the camera." else "Stand 1 to 2 metres from it.", if (outside) "उसे कैमरे के पीछे रखिए।" else "उससे 1-2 मीटर दूर खड़े होइए।")
            else -> {
                val right = way < 6
                item(
                    if (right) "The $en is on the right" else "The $en is on the left", if (right) "$hi दाईं तरफ़ है" else "$hi बाईं तरफ़ है",
                    "Turn the face a little to it. White paper on the other side helps.", "चेहरा थोड़ा उसकी तरफ़ कीजिए। दूसरी तरफ़ सफ़ेद कागज़ मदद करता है।",
                )
            }
        }
    }

    fun backgroundItem(): PlanItem {
        val mess = back.things.filter { it.type == ThingType.MESS }
        val nice = back.things.firstOrNull { it.type == ThingType.SCENERY }
        val item = { a: String, b: String, c: String, d: String -> PlanItem(PlanKind.BACKGROUND, Txt(a, b), Txt(c, d)) }
        return when {
            mess.isNotEmpty() -> {
                val names = { language: Language -> mess.take(2).joinToString(if (language == Language.HINDI) " और " else " and ") { it.title.of(language) } }
                val en = names(Language.ENGLISH)
                val hi = names(Language.HINDI)
                if (mess.any { it.outside == true || it == Thing.CROWD }) {
                    item("Hide the $en", "$hi छिपाइए", "Stand in front of it, or wait a moment.", "उसके आगे खड़े होइए, या थोड़ा रुकिए।")
                } else {
                    item("Move the $en away", "$hi हटाइए", "Or cover it with a plain sheet.", "या उसे सादी चादर से ढकिए।")
                }
            }
            nice != null && !plain -> {
                val en = nice.title.of(Language.ENGLISH)
                val hi = nice.title.of(Language.HINDI)
                item("Use the $en behind you", "पीछे $hi रखिए", "Stand 2 metres in front. It then looks soft.", "2 मीटर आगे खड़े होइए। वह हल्का धुँधला दिखेगा।")
            }
            back.busy > 0.3f -> item("The background is busy", "पीछे बहुत कुछ है", "Stand 2 metres in front of it, or hang a plain sheet.", "उससे 2 मीटर आगे खड़े होइए, या सादी चादर टाँगिए।")
            else -> item("A clean background", "साफ़ बैकग्राउंड", "Stand one step away from it, so that there is no shadow.", "उससे एक कदम आगे रहिए, ताकि परछाईं न पड़े।")
        }
    }

    /** The clothes must be different from the background. */
    fun clothesItem(): PlanItem {
        val blue = back.u - 128f
        val red = back.v - 128f
        val item = { a: String, b: String, c: String, d: String -> PlanItem(PlanKind.CLOTHES, Txt(a, b), Txt(c, d)) }
        return when {
            // The color of a photo is not exact, so use only clear colors.
            hypot(blue, red) > 12f && blue < 0f && red < 0f -> item("Wear maroon, mustard or white", "मैरून, सरसों या सफ़ेद पहनिए", "The background is green. Green clothes disappear in it.", "पीछे हरा है। हरे कपड़े उसमें छिप जाते हैं।")
            hypot(blue, red) > 12f && blue > abs(red) -> item("Wear mustard, coral or white", "सरसों, कोरल या सफ़ेद पहनिए", "The background is blue.", "पीछे नीला है।")
            hypot(blue, red) > 12f && red > 0f -> item("Wear blue, green or white", "नीला, हरा या सफ़ेद पहनिए", "The background has a warm color.", "पीछे गर्म रंग है।")
            back.y > 150f -> item("Wear a deep color", "गहरा रंग पहनिए", "The background is light. Navy, maroon or dark green stand out.", "पीछे हल्का रंग है। नेवी, मैरून या गहरा हरा उभरकर दिखेगा।")
            back.y < 80f -> item("Wear a light color", "हल्का रंग पहनिए", "The background is dark. Dark clothes disappear in it.", "पीछे गहरा रंग है। गहरे कपड़े उसमें छिप जाते हैं।")
            else -> item("Wear one plain color", "एक सादा रंग पहनिए", "The background is neutral. A strong color works well.", "पीछे सामान्य रंग है। तेज़ रंग अच्छा लगेगा।")
        }
    }

    fun poseItem(): PlanItem? {
        if (plain) return null
        val item = { a: String, b: String, c: String, d: String -> PlanItem(PlanKind.POSE, Txt(a, b), Txt(c, d)) }
        return when {
            has(Thing.STAIRS) -> item("Sit on the stairs", "सीढ़ियों पर बैठिए", "Take the photo from two steps below.", "दो सीढ़ी नीचे से फ़ोटो लीजिए।")
            has(Thing.CHAIR, Thing.COUCH) -> item("Sit on the edge of the seat", "सीट के किनारे पर बैठिए", "Lean a little to the camera. Keep the back straight.", "कैमरे की तरफ़ थोड़ा झुकिए। पीठ सीधी रखिए।")
            has(Thing.PLANTS) -> item("Hold a leaf near the camera", "एक पत्ता कैमरे के पास रखिए", "A soft green shape at the edge gives depth.", "किनारे पर धुँधला हरा रंग गहराई देता है।")
            has(Thing.BRICKS) -> item("Lean on the brick wall", "ईंट की दीवार से टिकिए", "One shoulder on the wall. One foot in front.", "एक कंधा दीवार पर। एक पैर आगे।")
            outside -> item("Walk to the camera", "कैमरे की तरफ़ चलिए", "Slow steps look natural.", "धीमे कदम स्वाभाविक लगते हैं।")
            else -> null
        }
    }

    fun cameraItem(): PlanItem? {
        val item = { a: String, b: String, c: String, d: String -> PlanItem(PlanKind.CAMERA, Txt(a, b), Txt(c, d)) }
        return when {
            onFace < DARK_ROOM -> item("Rest the phone on something", "फ़ोन किसी चीज़ पर टिकाइए", "Night mode joins 6 photos. A still phone makes them sharp.", "नाइट मोड 6 फ़ोटो जोड़ता है। स्थिर फ़ोन से साफ़ फ़ोटो आती है।")
            else -> null
        }
    }
}
