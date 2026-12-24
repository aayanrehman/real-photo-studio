package com.aayanrehman.realphotostudio.director

import com.aayanrehman.realphotostudio.shoot.Txt

enum class ThingType { MESS, SCENERY, SEAT, LIGHT, PLAIN, SUBJECT, OTHER }

/** Things that the camera can recognize and that matter for a photo. [labels] are the words of the ML Kit model. */
enum class Thing(val title: Txt, val type: ThingType, val outside: Boolean?, private vararg val labels: String) {
    LAUNDRY(Txt("laundry", "कपड़ों का ढेर"), ThingType.MESS, false, "Laundry"),
    JUNK(Txt("loose things", "बिखरा सामान"), ThingType.MESS, null, "Junk"),
    SHELF(Txt("shelf", "शेल्फ़"), ThingType.MESS, false, "Shelf"),
    CABINET(Txt("cupboard", "अलमारी"), ThingType.MESS, false, "Cabinetry", "Drawer"),
    SCREEN(Txt("screen", "टीवी या स्क्रीन"), ThingType.MESS, false, "Television", "Computer"),
    POSTER(Txt("poster", "पोस्टर"), ThingType.MESS, null, "Poster"),
    KITCHEN(Txt("kitchen things", "रसोई का सामान"), ThingType.MESS, false, "Kitchen", "Countertop", "Cookware and bakeware", "Sink"),
    VEHICLE(Txt("vehicle", "गाड़ी"), ThingType.MESS, true, "Car", "Van", "Bus", "Motorcycle", "Vehicle"),
    CROWD(Txt("crowd", "भीड़"), ThingType.MESS, null, "Crowd"),

    PLANTS(Txt("plants", "पौधे"), ThingType.SCENERY, null, "Plant", "Flowerpot", "Flora", "Flower"),
    GARDEN(Txt("garden", "बगीचा"), ThingType.SCENERY, true, "Garden", "Park", "Field", "Forest", "Jungle"),
    WATER(Txt("water", "पानी"), ThingType.SCENERY, true, "Lake", "River", "Beach", "Waterfall"),
    MOUNTAIN(Txt("mountains", "पहाड़"), ThingType.SCENERY, true, "Mountain", "Cliff"),
    MONUMENT(Txt("old building", "पुरानी इमारत"), ThingType.SCENERY, true, "Palace", "Monument", "Temple", "Castle", "Ruins", "Mosque", "Church", "Cathedral"),
    SKYLINE(Txt("city view", "शहर का नज़ारा"), ThingType.SCENERY, true, "Skyline", "Skyscraper"),
    BRICKS(Txt("brick wall", "ईंट की दीवार"), ThingType.SCENERY, null, "Brick"),
    STAIRS(Txt("stairs", "सीढ़ियाँ"), ThingType.SEAT, null, "Stairs"),
    CHAIR(Txt("chair", "कुर्सी"), ThingType.SEAT, null, "Chair", "Bench"),
    COUCH(Txt("sofa", "सोफ़ा"), ThingType.SEAT, false, "Couch", "Loveseat"),

    LAMP(Txt("lamp", "लैंप"), ThingType.LIGHT, null, "Lampshade"),
    NEON(Txt("bright sign", "चमकता बोर्ड"), ThingType.LIGHT, null, "Neon"),
    CURTAIN(Txt("curtain", "परदा"), ThingType.PLAIN, false, "Curtain"),
    WALL(Txt("wall", "दीवार"), ThingType.PLAIN, null, "Wall"),

    PET(Txt("animal", "जानवर"), ThingType.SUBJECT, null, "Dog", "Cat", "Pet", "Bird", "Horse"),
    MEAL(
        Txt("food", "खाना"), ThingType.SUBJECT, null, "Food", "Cuisine", "Fruit", "Vegetable", "Cake", "Bread", "Pizza", "Lunch", "Supper", "Fast food",
        "Couscous", "Pho", "Bento", "Cookie", "Coffee", "Cappuccino", "Juice",
    ),
    BABY(Txt("baby", "बच्चा"), ThingType.SUBJECT, null, "Baby"),
    PRODUCT(Txt("product", "प्रोडक्ट"), ThingType.SUBJECT, null, "Shoe", "Sneakers", "Handbag", "Bag", "Jewellery", "Bangle", "Toy"),

    ROOM(Txt("room", "कमरा"), ThingType.OTHER, false, "Room", "Bedroom", "Bathroom", "Desk"),
    SKY(Txt("sky", "आसमान"), ThingType.OTHER, true, "Sky", "Sunset"),
    STREET(Txt("street", "सड़क"), ThingType.OTHER, true, "Road", "Asphalt", "Building");

    companion object {
        private val byLabel = entries.flatMap { thing -> thing.labels.map { it to thing } }.toMap()
        fun of(label: String): Thing? = byLabel[label]
    }
}

/** What the app knows about the place, not about the person. */
data class Around(
    /** The hour is a night hour. */
    val late: Boolean = false,
    val things: Set<Thing> = emptySet(),
    /** The front camera shows a mirror picture. "Left" must agree with what the user sees. */
    val mirror: Boolean = false,
    /** The app joins many photos now, because the place is dark. */
    val nightMode: Boolean = false,
    /** How the user holds the phone. Null when the phone has no sensor for it. */
    val tilt: Tilt? = null,
    val subject: Subject = Subject.PERSON,
    /** A selfie with a long arm. The user moves the phone, not the body. */
    val inHand: Boolean = false,
)

private val TakeItNow = Txt("Perfect. Take the photo now", "बहुत बढ़िया। अब फ़ोटो लीजिए")

fun isLate(hour: Int) = hour >= 19 || hour < 6

/** True outdoors, false in a room, null when the app cannot tell. Only the day is brighter than all rooms. */
fun FrameReading.isOutside(): Boolean? = outside(around.things, light.level)

internal fun outside(things: Collection<Thing>, level: Float?): Boolean? {
    val votes = things.mapNotNull { it.outside }
    val yes = votes.count { it }
    return when {
        (level ?: 0f) >= 11f -> true
        yes > votes.size - yes -> true
        votes.isNotEmpty() && yes < votes.size - yes -> false
        else -> null
    }
}

/** A light in the background that takes the eyes away from the person. The day sky is not such a light. */
fun FrameReading.lightToRemove(): BrightSpot? =
    light.spot?.takeIf { it.size >= 0.006f && (around.late || isOutside() != true) }

/**
 * The words for this cue in this place. The first line is the best solution. The next lines are different solutions,
 * for a person who cannot do the first one.
 */
fun Cue.lines(reading: FrameReading, friend: Boolean = false, auto: Boolean = true): List<Txt> {
    subjectLines(reading, friend)?.let { return if (this == Cue.HOLD && !auto) listOf(TakeItNow) else it }
    val around = reading.around
    val outside = reading.isOutside()
    val spot = reading.light.spot?.let { if (around.mirror) 1f - it.x else it.x } ?: 0.5f
    val (where, whereHindi) = when {
        spot < 0.4f -> ", on the left" to "बाईं तरफ़ "
        spot > 0.6f -> ", on the right" to "दाईं तरफ़ "
        else -> "" to ""
    }
    val who = if (friend) "them" else "you"
    val usual = listOf(Txt(text(Language.ENGLISH, friend), text(Language.HINDI, friend)))
    return when (this) {
        Cue.FACE_THE_LIGHT, Cue.REMOVE_LIGHT -> when {
            around.late || Thing.LAMP in around.things || Thing.NEON in around.things -> listOf(
                if (outside == true) Txt("Bright light behind $who$where. Step away from it", "पीछे ${whereHindi}तेज़ लाइट है। उससे हट जाइए")
                else Txt("Bright light behind $who$where. Turn it off", "पीछे ${whereHindi}तेज़ लाइट है। उसे बंद कीजिए"),
                Txt("Or move the phone until that light is not in the picture", "या फ़ोन घुमाइए, ताकि वह लाइट फ़ोटो में न आए"),
                Txt("Or turn around, so that it lights the face", "या घूम जाइए, ताकि रोशनी चेहरे पर आए"),
            )
            outside == true -> listOf(
                Txt("The sky behind $who is too bright. Turn around", "पीछे आसमान बहुत चमकीला है। घूम जाइए"),
                Txt("Or put a wall or trees behind", "या पीछे दीवार या पेड़ रखिए"),
            )
            else -> listOf(
                Txt("Bright window behind $who$where. Close the curtain", "पीछे ${whereHindi}तेज़ रोशनी वाली खिड़की है। परदा बंद कीजिए"),
                Txt("Or turn around and face the window", "या घूमकर खिड़की की तरफ़ मुँह कीजिए"),
            )
        }

        Cue.MORE_LIGHT, Cue.USE_LIGHT -> when {
            around.late && outside == true -> listOf(
                Txt("It is dark here. Stand near a street light and face it", "यहाँ अँधेरा है। स्ट्रीट लाइट के पास, उसकी तरफ़ मुँह कीजिए"),
                Txt("Or use the light of a shop window", "या किसी दुकान की रोशनी के सामने आइए"),
                Txt("Or ask a friend to hold a phone light at the side", "या दोस्त से कहिए कि बगल से फ़ोन की लाइट दिखाए"),
            )
            around.late -> listOf(
                Txt("Turn on a lamp in front of the face", "चेहरे के सामने एक लैंप जलाइए"),
                Txt("Or stand one step behind the ceiling light", "या छत की लाइट से एक कदम पीछे खड़े होइए"),
                Txt("Or use a white screen as a lamp", "या सफ़ेद स्क्रीन को लैंप की तरह रखिए"),
            )
            outside == true -> listOf(
                Txt("Too much shade. Go to its edge", "छाँव बहुत गहरी है। उसके किनारे आइए"),
            )
            Thing.CURTAIN in around.things -> listOf(
                Txt("Open the curtain and face the window", "परदा खोलिए और खिड़की की तरफ़ मुँह कीजिए"),
                Txt("Or turn on the room light", "या कमरे की लाइट जलाइए"),
            )
            else -> usual + Txt("Or turn on the room light", "या कमरे की लाइट जलाइए")
        }

        Cue.LESS_LIGHT -> when {
            around.late || outside == false -> listOf(
                Txt("The light on the face is too strong. Move away from it", "चेहरे पर रोशनी बहुत तेज़ है। उससे दूर हटिए"),
                Txt("Or turn the lamp to a white wall", "या लैंप को सफ़ेद दीवार की तरफ़ कीजिए"),
            )
            else -> listOf(
                Txt("Strong sun on the face. Go into the shade", "चेहरे पर तेज़ धूप है। छाँव में आइए"),
                Txt("Or turn, so that the sun is behind the shoulder", "या मुड़िए, ताकि सूरज कंधे के पीछे हो"),
            )
        }

        Cue.EVEN_LIGHT -> {
            val right = (reading.light.side > 0f) != around.mirror
            listOf(
                if (right) Txt("One side is dark. Turn a little to the right of the screen", "एक तरफ़ अँधेरा है। स्क्रीन के दाईं तरफ़ थोड़ा मुड़िए")
                else Txt("One side is dark. Turn a little to the left of the screen", "एक तरफ़ अँधेरा है। स्क्रीन के बाईं तरफ़ थोड़ा मुड़िए"),
                Txt("Or hold white paper near the dark side", "या अँधेरी तरफ़ सफ़ेद कागज़ रखिए"),
            )
        }

        Cue.PLAIN_BACKGROUND -> {
            val mess = around.things.firstOrNull { it.type == ThingType.MESS }
            when {
                mess != null && mess.outside != true && mess != Thing.CROWD -> listOf(
                    Txt("Keep the ${mess.title.of(Language.ENGLISH)} out of the picture", "${mess.title.of(Language.HINDI)} फ़ोटो में न आए"),
                    Txt("Or stand in front of a plain wall", "या सादी दीवार के सामने खड़े होइए"),
                    Txt("Or hang a plain bed sheet behind", "या पीछे सादी चादर टाँगिए"),
                )
                mess != null -> listOf(
                    Txt("There is a ${mess.title.of(Language.ENGLISH)} behind. Move to one side", "पीछे ${mess.title.of(Language.HINDI)} है। एक तरफ़ हटिए"),
                    Txt("Or go a little closer", "या थोड़ा पास आइए"),
                )
                else -> usual + Txt("Or hang a plain bed sheet behind", "या पीछे सादी चादर टाँगिए")
            }
        }

        Cue.COME_CLOSER -> if (around.inHand) listOf(Txt("Bring the phone a little closer", "फ़ोन थोड़ा पास लाइए")) else usual
        Cue.STEP_BACK -> if (around.inHand) listOf(Txt("Hold the phone farther away", "फ़ोन थोड़ा दूर कीजिए")) else usual
        Cue.HOLD -> if (auto) usual else listOf(TakeItNow)
        else -> usual
    }
}
