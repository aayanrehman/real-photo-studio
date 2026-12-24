package com.aayanrehman.realphotostudio.director

import com.aayanrehman.realphotostudio.shoot.Txt
import kotlin.math.abs

/** Who or what is in the photo. Each one has its own rules. */
enum class Subject(val title: Txt) {
    PERSON(Txt("One person", "एक व्यक्ति")),
    COUPLE(Txt("Two people", "दो लोग")),
    GROUP(Txt("Group", "ग्रुप")),
    CHILD(Txt("Child", "बच्चा")),
    PET(Txt("Pet", "पालतू")),
    FOOD(Txt("Food", "खाना")),
    THING(Txt("Product", "प्रोडक्ट")),
    PLACE(Txt("View", "नज़ारा"));

    val people: Boolean get() = this == PERSON || this == COUPLE || this == GROUP || this == CHILD
    /** The user can be in the picture and also start the camera. */
    val canBeSelfie: Boolean get() = this == PERSON || this == COUPLE || this == GROUP
    /** The guide can take the photo alone. For a plate or a view, the user selects the moment. */
    val takesItself: Boolean get() = people || this == PET
    /** Children and animals do not wait. */
    val quick: Boolean get() = this == CHILD || this == PET
}

/** The position of the largest object. The center and the size are fractions of the picture. */
data class MainThing(val x: Float, val y: Float, val width: Float, val height: Float)

/** How the user holds the phone, in degrees. */
data class Tilt(
    /** 0: the camera looks at the horizon. 90: it looks straight down. */
    val down: Float,
    /** 0: the horizon is level. */
    val roll: Float,
)

/** The people of the photo, the largest face first. Much smaller faces are strangers in the background. */
fun FrameReading.people(): List<FaceReading> {
    val largest = faces.maxOfOrNull { it.height } ?: return emptyList()
    return faces.filter { it.height >= largest * 0.4f }.sortedByDescending { it.height }
}

/** What the camera sees now, or null when the app cannot tell. */
fun FrameReading.guessSubject(): Subject? {
    val things = around.things
    return when (people().size) {
        0 -> when {
            Thing.PET in things -> Subject.PET
            Thing.MEAL in things -> Subject.FOOD
            Thing.PRODUCT in things && main != null -> Subject.THING
            things.any { it.type == ThingType.SCENERY && it.outside == true } || Thing.SKY in things -> Subject.PLACE
            else -> null
        }
        1 -> if (Thing.BABY in things) Subject.CHILD else Subject.PERSON
        2 -> Subject.COUPLE
        else -> Subject.GROUP
    }
}

internal val FaceReading.left get() = centerX - width / 2
internal val FaceReading.right get() = centerX + width / 2
/** Some poses look to the side, for example two people who look at each other. */
internal fun FaceReading.looksAway(limit: Float = 28f) = abs(yaw) > limit || abs(pitch) > 25f
internal fun FaceReading.eyesClosed() = (eyesOpen ?: 1f) < 0.4f

/** The rules for two or more people. */
internal fun peopleCue(reading: FrameReading, shot: ShotSpec, skip: Set<Cue>): Cue {
    val people = reading.people().let { if (shot.subject == Subject.COUPLE) it.take(2) else it }
    if (people.size < 2) return Cue.FIND_PEOPLE
    lightFault(reading)?.let { return it }

    val left = people.minOf { it.left }
    val right = people.maxOf { it.right }
    val top = people.minOf { it.centerY - it.height / 2 }
    val largest = people.first().height
    when {
        left < 0.01f || right > 0.99f || top < 0.01f -> return Cue.EVERYONE_IN
        largest < shot.faceHeight.start -> return Cue.COME_CLOSER
        largest > shot.faceHeight.endInclusive -> return Cue.STEP_BACK
        abs((left + right) / 2 - 0.5f) > 0.13f -> return Cue.CENTER
    }
    val middle = people.map { it.centerY }.average().toFloat()
    if (middle < shot.faceCenterY.start) return Cue.RAISE_CAMERA
    if (middle > shot.faceCenterY.endInclusive) return Cue.LOWER_CAMERA
    if (people.any { it.looksAway(shot.turn.endInclusive) }) return Cue.EVERYONE_LOOKS

    val row = people.sortedBy { it.centerX }
    val gap = row.zipWithNext { a, b -> b.left - a.right }.max()
    val advice = buildList {
        if (reading.lightToRemove() != null) add(Cue.REMOVE_LIGHT)
        // One long row makes each face small.
        if (people.size >= 6 && people.maxOf { it.centerY } - people.minOf { it.centerY } < largest) add(Cue.TWO_ROWS)
        if (gap > people.first().width * (shot.spacing ?: if (shot.subject == Subject.COUPLE) 0.7f else 1.3f)) add(Cue.CLOSE_GAP)
        // The camera makes the nearest face much larger.
        if (people.last().height < largest * 0.62f) add(Cue.SAME_DISTANCE)
    }
    advice.firstOrNull { it !in skip }?.let { return it }
    return when {
        people.any { it.eyesClosed() } -> Cue.OPEN_EYES
        shot.wantsSmile && people.count { (it.smile ?: 1f) < 0.3f } * 2 > people.size -> Cue.SMILE
        else -> Cue.HOLD
    }
}

/** A child does not pose. The rules are only light, distance and the height of the phone. */
internal fun childCue(reading: FrameReading, shot: ShotSpec, skip: Set<Cue>): Cue {
    val face = reading.people().firstOrNull() ?: return Cue.FIND_FACE
    lightFault(reading)?.let { return it }
    return when {
        face.height < shot.faceHeight.start -> Cue.COME_CLOSER
        face.height > shot.faceHeight.endInclusive -> Cue.STEP_BACK
        abs(face.centerX - 0.5f) > 0.25f -> Cue.CENTER
        Cue.EYE_LEVEL !in skip && ((reading.around.tilt?.down ?: 0f) > 22f || face.pitch > 18f) -> Cue.EYE_LEVEL
        Cue.REMOVE_LIGHT !in skip && reading.lightToRemove() != null -> Cue.REMOVE_LIGHT
        face.eyesClosed() -> Cue.OPEN_EYES
        else -> Cue.HOLD
    }
}

/** The rules for animals, food, products and views. There is no face to measure. */
internal fun thingCue(reading: FrameReading, shot: ShotSpec, skip: Set<Cue>): Cue {
    val main = reading.main
    val tilt = reading.around.tilt
    val subject = shot.subject
    val seen = when (subject) {
        Subject.PET -> Thing.PET in reading.around.things || main != null
        Subject.FOOD -> Thing.MEAL in reading.around.things || main != null
        Subject.THING -> main != null
        else -> true
    }
    if (!seen) return Cue.FIND_THING
    if (isDark(reading)) return Cue.MORE_LIGHT
    if (main != null && subject != Subject.PLACE) {
        val size = maxOf(main.width, main.height)
        when {
            size < 0.42f -> return Cue.COME_CLOSER
            // A plate can touch the edges. A product must be complete.
            size > 0.96f && subject == Subject.THING -> return Cue.STEP_BACK
            abs(main.x - 0.5f) > 0.2f -> return Cue.CENTER
        }
    }
    // Near "straight down", a level horizon has no meaning.
    if (tilt != null && tilt.down < 50f && abs(tilt.roll) > 3f && (subject == Subject.PLACE || subject == Subject.THING)) return Cue.LEVEL_PHONE
    val advice = buildList {
        if (tilt != null) {
            if (subject == Subject.PET && tilt.down > 28f) add(Cue.EYE_LEVEL)
            if (subject == Subject.FOOD && (tilt.down < 22f || tilt.down in 58f..78f)) add(Cue.FOOD_ANGLE)
        }
        if (subject == Subject.THING && (reading.scene.busy ?: 0f) > 0.3f) add(Cue.PLAIN_BACKGROUND)
        if (subject == Subject.PLACE && reading.light.blownBackground > 0.15f) add(Cue.BRIGHT_SKY)
    }
    return advice.firstOrNull { it !in skip } ?: Cue.HOLD
}

private fun one(english: String, hindi: String) = listOf(Txt(english, hindi))

/** The words for a photo that is not of one adult. Null gives the usual words. */
internal fun Cue.subjectLines(reading: FrameReading, friend: Boolean): List<Txt>? {
    val subject = reading.around.subject
    val people = reading.people()
    val mirror = reading.around.mirror
    fun atRight(right: Boolean) = if (right != mirror) "right" to "दाईं" else "left" to "बाईं"
    return when (this) {
        Cue.FIND_PEOPLE -> when {
            people.size == 1 && subject == Subject.COUPLE -> one("I see one person. Bring the second one in", "एक व्यक्ति दिख रहा है। दूसरे को भी लाइए")
            people.size == 1 -> one("I see one person. Bring the others in", "एक व्यक्ति दिख रहा है। बाकी लोगों को भी लाइए")
            else -> null
        }
        Cue.EVERYONE_IN -> {
            val off = people.firstOrNull { it.left < 0.01f || it.right > 0.99f }
            if (off == null) return one("The heads are too near the top. Raise the phone", "सिर ऊपर से कट रहे हैं। फ़ोन ऊपर कीजिए")
            val (side, hindi) = atRight(off.right > 0.99f)
            listOf(
                Txt("Someone is cut off on the $side. Move together", "$hindi तरफ़ कोई कट रहा है। पास-पास आइए"),
                Txt(if (friend) "Or take one step back" else "Or put the phone farther away", if (friend) "या एक कदम पीछे जाइए" else "या फ़ोन थोड़ा दूर रखिए"),
            )
        }
        Cue.CLOSE_GAP -> if (subject == Subject.COUPLE) listOf(
            Txt("Too much space between you. Lean in", "बीच में जगह ज़्यादा है। पास आइए"),
            Txt("Or let one shoulder go behind the other", "या एक का कंधा दूसरे के पीछे रखिए"),
        ) else listOf(
            Txt("There is a gap in the group. Close it", "ग्रुप के बीच में जगह खाली है। उसे भरिए"),
            Txt("Or turn the shoulders a little to the middle", "या कंधे थोड़े बीच की तरफ़ घुमाइए"),
        )
        Cue.SAME_DISTANCE -> {
            val (side, hindi) = atRight(people.last().centerX > people.first().centerX)
            listOf(
                Txt("The person on the $side is too far back. Come forward", "$hindi तरफ़ वाला व्यक्ति पीछे है। आगे आइए"),
                Txt("Or the nearest person takes one step back", "या सबसे आगे वाला एक कदम पीछे जाए"),
            )
        }
        Cue.TWO_ROWS -> listOf(
            Txt("${people.size} people in one row. Make two rows", "एक लाइन में ${people.size} लोग हैं। दो लाइन बनाइए"),
            Txt("Or some people sit in front", "या कुछ लोग आगे बैठ जाएँ"),
        )
        Cue.EVERYONE_LOOKS -> people.count { it.looksAway() }.let {
            listOf(
                if (it <= 1) Txt("One person looks away. All look here", "एक व्यक्ति दूसरी तरफ़ देख रहा है। सब यहाँ देखिए")
                else Txt("$it people look away. All look here", "$it लोग दूसरी तरफ़ देख रहे हैं। सब यहाँ देखिए"),
                Txt("Count to three, then all look at the camera", "तीन तक गिनिए, फिर सब कैमरे की तरफ़ देखिए"),
            )
        }
        Cue.OPEN_EYES -> if (people.size < 2) null else people.count { it.eyesClosed() }.let {
            one(if (it <= 1) "One person has closed eyes" else "$it people have closed eyes", if (it <= 1) "एक की आँखें बंद हैं" else "$it लोगों की आँखें बंद हैं")
        }
        Cue.SMILE -> if (people.size < 2) null else one("Everyone smile. Say something funny", "सब मुस्कुराइए। कुछ मज़ेदार कहिए")
        Cue.EYE_LEVEL -> if (subject == Subject.PET) listOf(
            Txt("You look down at it. Go down to its eyes", "आप ऊपर से देख रहे हैं। उसकी आँखों तक झुकिए"),
            Txt("Or put it on a sofa or a step", "या उसे सोफ़े या सीढ़ी पर बैठाइए"),
        ) else listOf(
            Txt("Go down to the eyes of the child", "बच्चे की आँखों की ऊँचाई तक झुकिए"),
            Txt("Or sit on the floor with the child", "या बच्चे के साथ फ़र्श पर बैठिए"),
        )
        Cue.FOOD_ANGLE -> if ((reading.around.tilt?.down ?: 0f) < 45f) listOf(
            Txt("Too low for a plate. Raise the phone halfway", "प्लेट के लिए फ़ोन नीचे है। थोड़ा ऊपर से लीजिए"),
            Txt("For a glass or a burger, stay low", "गिलास या बर्गर हो, तो नीचे ही रहिए"),
        ) else listOf(
            Txt("Almost from above. Hold the phone flat over the plate", "लगभग ऊपर से है। फ़ोन प्लेट के ठीक ऊपर सीधा रखिए"),
            Txt("Or go lower, to the view from a chair", "या नीचे आइए, जैसे कुर्सी से दिखता है"),
        )
        Cue.COME_CLOSER -> when (subject) {
            Subject.FOOD -> listOf(Txt("Go closer. The food must fill the picture", "पास जाइए। खाना पूरी फ़ोटो में दिखे"), Txt("Or zoom to 2×", "या 2× ज़ूम कीजिए"))
            Subject.THING -> listOf(Txt("Go closer. The product looks small", "पास जाइए। प्रोडक्ट छोटा दिख रहा है"), Txt("Or zoom to 2×. The shape stays correct", "या 2× ज़ूम कीजिए। आकार सही रहेगा"))
            Subject.PET -> listOf(Txt("Go closer, slowly", "धीरे-धीरे पास जाइए"), Txt("Or zoom to 2×, so that it stays calm", "या 2× ज़ूम कीजिए, ताकि वह शांत रहे"))
            Subject.CHILD -> listOf(Txt("Go closer to the child", "बच्चे के पास जाइए"), Txt("Or zoom to 2× and let the child play", "या 2× ज़ूम कीजिए और बच्चे को खेलने दीजिए"))
            Subject.GROUP -> listOf(Txt("The faces are small. Come closer", "चेहरे छोटे हैं। पास आइए"))
            else -> null
        }
        Cue.CENTER -> when (subject) {
            Subject.FOOD, Subject.THING, Subject.PET -> one("Put it in the middle", "उसे बीच में रखिए")
            Subject.COUPLE, Subject.GROUP -> one("The group is on one side. Move to the middle", "सब एक तरफ़ हैं। बीच में आइए")
            else -> null
        }
        Cue.MORE_LIGHT -> when (subject) {
            Subject.FOOD -> listOf(Txt("Move the plate next to a window", "प्लेट खिड़की के पास रखिए"), Txt("Do not use the flash. Turn on a lamp at the side", "फ़्लैश मत चलाइए। बगल में लैंप जलाइए"))
            Subject.THING -> listOf(Txt("Put it on a table next to a window", "उसे खिड़की के पास मेज़ पर रखिए"), Txt("Or put a lamp on each side", "या दोनों तरफ़ एक-एक लैंप रखिए"))
            Subject.PET -> listOf(Txt("Too dark. It will move and blur. Go near a window", "अँधेरा है। हिलने से फ़ोटो धुंधली होगी। खिड़की के पास जाइए"))
            Subject.PLACE -> listOf(Txt("It is dark. Rest the phone on something", "अँधेरा है। फ़ोन किसी चीज़ पर टिकाइए"))
            else -> null
        }
        Cue.PLAIN_BACKGROUND -> if (subject == Subject.THING) listOf(
            Txt("Busy background. Put white paper behind it", "पीछे बहुत सामान है। पीछे सफ़ेद कागज़ रखिए"),
            Txt("Or use a plain bed sheet", "या सादी चादर लगाइए"),
        ) else null
        Cue.LEVEL_PHONE -> {
            val left = (reading.around.tilt?.roll ?: 0f) > 0f
            one(if (left) "The phone leans. Turn it a little to the right" else "The phone leans. Turn it a little to the left", if (left) "फ़ोन टेढ़ा है। थोड़ा दाईं तरफ़ घुमाइए" else "फ़ोन टेढ़ा है। थोड़ा बाईं तरफ़ घुमाइए")
        }
        Cue.BRIGHT_SKY -> listOf(
            Txt("The sky is pure white. Show less of it", "आसमान बिल्कुल सफ़ेद है। उसे कम दिखाइए"),
            Txt("Or come back one hour before sunset", "या सूरज ढलने से एक घंटा पहले आइए"),
        )
        Cue.HOLD -> when {
            subject == Subject.PET -> one("Good. Make a small sound, so that it looks", "बढ़िया। हल्की आवाज़ कीजिए, ताकि वह देखे")
            subject == Subject.GROUP || subject == Subject.COUPLE -> one("Perfect. All hold still", "बहुत बढ़िया। सब ऐसे ही रहिए")
            !subject.people -> one("Perfect. Hold the phone still", "बहुत बढ़िया। फ़ोन स्थिर रखिए")
            else -> null
        }
        else -> null
    }
}
