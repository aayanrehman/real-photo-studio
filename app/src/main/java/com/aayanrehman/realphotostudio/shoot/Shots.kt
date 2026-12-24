package com.aayanrehman.realphotostudio.shoot

import androidx.annotation.DrawableRes
import com.aayanrehman.realphotostudio.R
import com.aayanrehman.realphotostudio.director.BodyReading
import com.aayanrehman.realphotostudio.director.FaceReading
import com.aayanrehman.realphotostudio.director.Language
import com.aayanrehman.realphotostudio.director.ShotSpec
import com.aayanrehman.realphotostudio.director.Subject
import kotlin.math.abs

/** Text in the two languages of the app. */
data class Txt(private val english: String, private val hindi: String) {
    fun of(language: Language) = if (language == Language.HINDI) hindi else english
}

/** One photo that the director can guide. */
data class Shot(
    val spec: ShotSpec,
    val title: Txt,
    val tip: Txt,
    /** An example picture. The people in the examples are not real. */
    @DrawableRes val example: Int?,
) {
    val id: String get() = spec.id
}

object Shots {
    val portrait = Shot(
        ShotSpec("portrait", 0.28f..0.48f, 0.28f..0.52f, 0f..12f, wantsSmile = true),
        Txt("Portrait", "पोर्ट्रेट"), Txt("Plain top. Face a window.", "सादे कपड़े। खिड़की की तरफ़ मुँह।"), R.drawable.s_portrait,
    )
    val formal = Shot(
        ShotSpec("formal", 0.18f..0.34f, 0.20f..0.45f, 0f..14f, wantsSmile = false, plainBackground = true, plainClothes = true),
        Txt("Formal", "फ़ॉर्मल"), Txt("Blazer or shirt. Plain wall.", "ब्लेज़र या शर्ट। सादी दीवार।"), R.drawable.s_crossed,
    )
    val candid = Shot(
        ShotSpec("candid", 0.16f..0.34f, 0.20f..0.48f, 10f..35f, wantsSmile = true),
        Txt("Candid", "कैंडिड"), Txt("Look a little to one side.", "थोड़ा एक तरफ़ देखिए।"), R.drawable.s_shades,
    )
    val full = Shot(
        ShotSpec("full", 0.08f..0.15f, 0.10f..0.35f, 0f..20f, wantsSmile = false, fullBody = true),
        Txt("Full length", "फ़ुल लेंथ"), Txt("Prop up the phone. Step back.", "फ़ोन टिकाइए। पीछे जाइए।"), R.drawable.s_cross,
    )
    val casual = Shot(
        ShotSpec("casual", 0.16f..0.34f, 0.20f..0.48f, 0f..20f, wantsSmile = true),
        Txt("Casual", "कैज़ुअल"), Txt("A place that you like.", "अपनी पसंद की जगह।"), R.drawable.s_cup,
    )
    val traditional = Shot(
        ShotSpec("traditional", 0.08f..0.18f, 0.10f..0.35f, 0f..18f, wantsSmile = true, fullBody = true),
        Txt("Traditional", "पारंपरिक"), Txt("Your best traditional clothes. Open space.", "अपने सबसे अच्छे पारंपरिक कपड़े। खुली जगह।"), R.drawable.b_full,
    )
    val headshot = Shot(
        ShotSpec("headshot", 0.30f..0.48f, 0.30f..0.50f, 0f..10f, wantsSmile = true, plainBackground = true),
        Txt("Headshot", "हेडशॉट"), Txt("Shoulders in. Soft smile.", "कंधे दिखें। हल्की मुस्कान।"), R.drawable.s_head,
    )
    val passport = Shot(
        ShotSpec("passport", 0.44f..0.60f, 0.38f..0.55f, 0f..5f, wantsSmile = false, plainBackground = true),
        Txt("Passport", "पासपोर्ट"), Txt("White wall. Look straight.", "सफ़ेद दीवार। सीधे देखिए।"), null,
    )

    val couple = Shot(
        ShotSpec("couple", 0.13f..0.34f, 0.18f..0.48f, 0f..28f, wantsSmile = true, subject = Subject.COUPLE),
        Txt("Couple", "जोड़ी"), Txt("Heads close. Shoulders touch.", "सिर पास। कंधे मिले हुए।"), R.drawable.c_couple,
    )
    val group = Shot(
        ShotSpec("group", 0.07f..0.26f, 0.18f..0.55f, 0f..28f, wantsSmile = true, subject = Subject.GROUP),
        Txt("Group", "ग्रुप"), Txt("Tall people behind. All look here.", "लंबे लोग पीछे। सब यहाँ देखें।"), R.drawable.s_line,
    )
    val child = Shot(
        ShotSpec("child", 0.12f..0.50f, 0.15f..0.65f, 0f..90f, wantsSmile = false, subject = Subject.CHILD),
        Txt("Child", "बच्चा"), Txt("Go down to eye level. Let them play.", "आँखों की ऊँचाई तक झुकिए। खेलने दीजिए।"), null,
    )
    val pet = Shot(
        ShotSpec("pet", 0.1f..0.9f, 0f..1f, 0f..90f, wantsSmile = false, subject = Subject.PET),
        Txt("Pet", "पालतू"), Txt("Eye level. A small sound helps.", "आँखों की ऊँचाई। हल्की आवाज़ कीजिए।"), R.drawable.c_pet,
    )
    val food = Shot(
        ShotSpec("food", 0.1f..0.9f, 0f..1f, 0f..90f, wantsSmile = false, subject = Subject.FOOD),
        Txt("Food", "खाना"), Txt("Window light from the side. No flash.", "बगल से खिड़की की रोशनी। फ़्लैश नहीं।"), R.drawable.c_food,
    )
    val product = Shot(
        ShotSpec("product", 0.1f..0.9f, 0f..1f, 0f..90f, wantsSmile = false, plainBackground = true, subject = Subject.THING),
        Txt("Product", "प्रोडक्ट"), Txt("White paper behind. Fill the picture.", "पीछे सफ़ेद कागज़। पूरी फ़ोटो में दिखे।"), null,
    )
    val view = Shot(
        ShotSpec("view", 0.1f..0.9f, 0f..1f, 0f..90f, wantsSmile = false, subject = Subject.PLACE),
        Txt("View", "नज़ारा"), Txt("Level horizon. Less white sky.", "क्षितिज सीधा। सफ़ेद आसमान कम।"), null,
    )

    val all = listOf(portrait, couple, group, child, pet, food, product, view, formal, candid, full, casual, traditional, headshot, passport)

    /** The usual shot for each subject. */
    fun of(subject: Subject): Shot = when (subject) {
        Subject.PERSON -> portrait
        Subject.COUPLE -> couple
        Subject.GROUP -> group
        Subject.CHILD -> child
        Subject.PET -> pet
        Subject.FOOD -> food
        Subject.THING -> product
        Subject.PLACE -> view
    }
    fun byId(id: String?) = all.find { it.id == id } ?: guideOf(id)?.shot
}

/** A set of photos for one purpose. */
enum class Pack(val title: Txt, val detail: Txt, @DrawableRes val cover: Int, val shots: List<Shot>) {
    EVERYDAY(
        Txt("Everyday", "रोज़मर्रा"), Txt("Good photos for any day", "किसी भी दिन के लिए अच्छी तस्वीरें"),
        R.drawable.s_hero, listOf(Shots.casual, Shots.candid, Shots.portrait),
    ),
    DATING(
        Txt("Dating profile", "डेटिंग प्रोफ़ाइल"), Txt("Relaxed photos that look like you", "सहज तस्वीरें, बिल्कुल आप जैसी"),
        R.drawable.s_shades, listOf(Shots.portrait, Shots.candid, Shots.casual, Shots.full),
    ),
    WORK(
        Txt("LinkedIn and résumé", "लिंक्डइन और रिज़्यूमे"), Txt("Clear, confident, professional", "साफ़, आत्मविश्वासी, प्रोफ़ेशनल"),
        R.drawable.s_crossed, listOf(Shots.headshot, Shots.formal),
    ),
    FAMILY(
        Txt("Family and friends", "परिवार और दोस्त"), Txt("Couple, group and children", "जोड़ी, ग्रुप और बच्चे"),
        R.drawable.s_line, listOf(Shots.group, Shots.couple, Shots.child),
    ),
    MATRIMONY(
        Txt("Matrimony", "शादी प्रोफ़ाइल"), Txt("The five photos that families look for", "वे पाँच तस्वीरें जो परिवार देखते हैं"),
        R.drawable.p_saree, listOf(Shots.portrait, Shots.traditional, Shots.formal, Shots.casual, Shots.full),
    ),
    SHOP(
        Txt("Sell online", "ऑनलाइन बेचें"), Txt("Clean photos of products and food", "प्रोडक्ट और खाने की साफ़ तस्वीरें"),
        R.drawable.c_food, listOf(Shots.product, Shots.food),
    ),
    PASSPORT(
        Txt("Passport and ID", "पासपोर्ट और आईडी"), Txt("Straight face, plain background", "सीधा चेहरा, सादा बैकग्राउंड"),
        R.drawable.s_head, listOf(Shots.passport),
    ),
}

const val COPY_SHOT_ID = "copy"

/** Makes a target from a reference photo. The director then guides the user to match the face, the arms and the light. */
fun copyShot(face: FaceReading, body: BodyReading? = null, lightSide: Float? = null): Shot {
    val height = face.height.coerceIn(0.08f, 0.65f)
    val turn = abs(face.yaw)
    return Shot(
        ShotSpec(
            COPY_SHOT_ID,
            height * 0.82f..height * 1.18f,
            (face.centerY - 0.08f).coerceAtLeast(0f)..(face.centerY + 0.08f).coerceAtMost(1f),
            (turn - 9f).coerceAtLeast(0f)..turn + 9f,
            wantsSmile = (face.smile ?: 0f) > 0.6f,
            fullBody = body?.showsFeet == true,
            pose = body?.arms(),
            lightSide = lightSide,
        ),
        Txt("Copy a photo", "फ़ोटो जैसा पोज़"), Txt("Match the small picture.", "छोटी तस्वीर जैसा कीजिए।"), null,
    )
}
