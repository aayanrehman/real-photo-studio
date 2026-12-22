package com.aayanrehman.realphotostudio.shoot

import androidx.annotation.DrawableRes
import com.aayanrehman.realphotostudio.R
import com.aayanrehman.realphotostudio.director.BodyReading
import com.aayanrehman.realphotostudio.director.FaceReading
import com.aayanrehman.realphotostudio.director.Language
import com.aayanrehman.realphotostudio.director.ShotSpec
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
        Txt("Portrait", "पोर्ट्रेट"), Txt("Plain top. Face a window.", "सादे कपड़े। खिड़की की तरफ़ मुँह।"), R.drawable.a_portrait,
    )
    val formal = Shot(
        ShotSpec("formal", 0.18f..0.34f, 0.20f..0.45f, 0f..14f, wantsSmile = false, plainBackground = true, plainClothes = true),
        Txt("Formal", "फ़ॉर्मल"), Txt("Blazer or shirt. Plain wall.", "ब्लेज़र या शर्ट। सादी दीवार।"), R.drawable.b_formal,
    )
    val candid = Shot(
        ShotSpec("candid", 0.16f..0.34f, 0.20f..0.48f, 10f..35f, wantsSmile = true),
        Txt("Candid", "कैंडिड"), Txt("Look a little to one side.", "थोड़ा एक तरफ़ देखिए।"), R.drawable.a_candid,
    )
    val full = Shot(
        ShotSpec("full", 0.08f..0.15f, 0.10f..0.35f, 0f..20f, wantsSmile = false, fullBody = true),
        Txt("Full length", "फ़ुल लेंथ"), Txt("Prop up the phone. Step back.", "फ़ोन टिकाइए। पीछे जाइए।"), R.drawable.a_full,
    )
    val casual = Shot(
        ShotSpec("casual", 0.16f..0.34f, 0.20f..0.48f, 0f..20f, wantsSmile = true),
        Txt("Casual", "कैज़ुअल"), Txt("A place that you like.", "अपनी पसंद की जगह।"), R.drawable.a_casual,
    )
    val traditional = Shot(
        ShotSpec("traditional", 0.08f..0.18f, 0.10f..0.35f, 0f..18f, wantsSmile = true, fullBody = true),
        Txt("Traditional", "पारंपरिक"), Txt("Kurta or saree. Open space.", "कुर्ता या साड़ी। खुली जगह।"), R.drawable.b_full,
    )
    val headshot = Shot(
        ShotSpec("headshot", 0.30f..0.48f, 0.30f..0.50f, 0f..10f, wantsSmile = true, plainBackground = true),
        Txt("Headshot", "हेडशॉट"), Txt("Shoulders in. Soft smile.", "कंधे दिखें। हल्की मुस्कान।"), R.drawable.b_portrait,
    )
    val passport = Shot(
        ShotSpec("passport", 0.44f..0.60f, 0.38f..0.55f, 0f..5f, wantsSmile = false, plainBackground = true),
        Txt("Passport", "पासपोर्ट"), Txt("White wall. Look straight.", "सफ़ेद दीवार। सीधे देखिए।"), null,
    )

    val all = listOf(portrait, formal, candid, full, casual, traditional, headshot, passport)
    fun byId(id: String?) = all.find { it.id == id }
}

/** A set of photos for one purpose. */
enum class Pack(val title: Txt, val detail: Txt, @DrawableRes val cover: Int, val shots: List<Shot>) {
    MATRIMONY(
        Txt("Matrimony", "शादी प्रोफ़ाइल"), Txt("The five photos that families look for", "वे पाँच तस्वीरें जो परिवार देखते हैं"),
        R.drawable.a_full, listOf(Shots.portrait, Shots.traditional, Shots.formal, Shots.casual, Shots.full),
    ),
    WORK(
        Txt("LinkedIn and résumé", "लिंक्डइन और रिज़्यूमे"), Txt("Clear, confident, professional", "साफ़, आत्मविश्वासी, प्रोफ़ेशनल"),
        R.drawable.b_formal, listOf(Shots.headshot, Shots.formal),
    ),
    DATING(
        Txt("Dating profile", "डेटिंग प्रोफ़ाइल"), Txt("Relaxed photos that look like you", "सहज तस्वीरें, बिल्कुल आप जैसी"),
        R.drawable.a_candid, listOf(Shots.portrait, Shots.candid, Shots.casual, Shots.full),
    ),
    EVERYDAY(
        Txt("Everyday", "रोज़मर्रा"), Txt("Good photos for any day", "किसी भी दिन के लिए अच्छी तस्वीरें"),
        R.drawable.a_casual, listOf(Shots.casual, Shots.candid, Shots.portrait),
    ),
    PASSPORT(
        Txt("Passport and ID", "पासपोर्ट और आईडी"), Txt("Straight face, plain background", "सीधा चेहरा, सादा बैकग्राउंड"),
        R.drawable.b_portrait, listOf(Shots.passport),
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
