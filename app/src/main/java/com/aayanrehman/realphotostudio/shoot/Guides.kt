package com.aayanrehman.realphotostudio.shoot

import androidx.annotation.DrawableRes
import com.aayanrehman.realphotostudio.R
import com.aayanrehman.realphotostudio.director.ArmPose
import com.aayanrehman.realphotostudio.director.GuideStep
import com.aayanrehman.realphotostudio.director.Scene
import com.aayanrehman.realphotostudio.director.ShotSpec
import com.aayanrehman.realphotostudio.director.Subject
import kotlin.math.PI

/** Why the user takes the photo. [lead] is the pose on the cover. */
enum class Occasion(val title: Txt, val lead: String, val start: Shot) {
    STREET(Txt("City street", "शहर की सड़क"), "pose-shades", Shots.casual),
    CAFE(Txt("Café", "कैफ़े"), "pose-cup", Shots.casual),
    NIGHT(Txt("Night out", "रात की सैर"), "pose-lapels", Shots.casual),
    TRAVEL(Txt("Travel", "यात्रा"), "pose-stairs", Shots.casual),
    COUPLE(Txt("Couple", "जोड़ी"), "pose-heads", Shots.couple),
    FRIENDS(Txt("Friends", "दोस्त"), "pose-line", Shots.group),
    PROFILE(Txt("Profile photo", "प्रोफ़ाइल फ़ोटो"), "pose-crossed", Shots.portrait),
    WEDDING(Txt("Weddings and festivals", "शादी और त्योहार"), "pose-shoulder", Shots.casual);

    val cover: Int get() = guideOf(lead)!!.example
}

/** How much of the person is in the photo. The limits are for the size and the height of the face. */
enum class Framing(
    val title: Txt, val phone: Txt, val faceHeight: ClosedFloatingPointRange<Float>, val faceCenterY: ClosedFloatingPointRange<Float>, val fullBody: Boolean = false,
    /** True for the front camera. All other framings open the back camera. */
    val front: Boolean = false,
    /** The user holds the phone with a long arm. */
    val inHand: Boolean = false,
) {
    CLOSE(Txt("Face", "चेहरा"), Txt("Phone at eye height, 1 metre away", "फ़ोन आँखों की ऊँचाई पर, 1 मीटर दूर"), 0.24f..0.46f, 0.24f..0.54f),
    HALF(Txt("Half", "आधा"), Txt("Phone at chest height, 2 metres away", "फ़ोन सीने की ऊँचाई पर, 2 मीटर दूर"), 0.12f..0.32f, 0.14f..0.46f),
    SEATED(Txt("Seated", "बैठे हुए"), Txt("Phone at the height of the seat, 3 metres away", "फ़ोन सीट की ऊँचाई पर, 3 मीटर दूर"), 0.085f..0.20f, 0.10f..0.50f),
    FULL(Txt("Full length", "फ़ुल लेंथ"), Txt("Phone at waist height, 4 metres away", "फ़ोन कमर की ऊँचाई पर, 4 मीटर दूर"), 0.07f..0.15f, 0.08f..0.36f, fullBody = true),
    ARM(Txt("Selfie", "सेल्फ़ी"), Txt("Phone in your hand, arm long", "फ़ोन हाथ में, बाँह लंबी"), 0.22f..0.50f, 0.20f..0.56f, front = true, inHand = true),
    ARM_GROUP(Txt("Group selfie", "ग्रुप सेल्फ़ी"), Txt("The person with the longest arm holds the phone", "सबसे लंबे हाथ वाला फ़ोन पकड़े"), 0.14f..0.40f, 0.20f..0.58f, front = true, inHand = true),
    MIRROR(Txt("Mirror", "शीशा"), Txt("Phone in your hand, below your face", "फ़ोन हाथ में, चेहरे से नीचे"), 0.09f..0.28f, 0.12f..0.46f),
}

/** What the people do in the photo. */
enum class PoseStyle(val title: Txt) {
    STANDING(Txt("Standing", "खड़े होकर")),
    WALKING(Txt("Walking", "चलते हुए")),
    SITTING(Txt("Sitting", "बैठकर")),
    CLOSE(Txt("Close together", "पास-पास")),
    SELFIE(Txt("Selfie", "सेल्फ़ी")),
}

/** The camera for a pose. Only a selfie needs the front camera. The back camera takes better photos of all other poses. */
fun opensFront(shotId: String): Boolean = guideOf(shotId)?.framing?.front == true

/** The filter has 1, 2, and "3 or more". */
const val MOST_PEOPLE = 3

fun peopleText(count: Int): Txt = if (count == 1) Txt("1 person", "1 व्यक्ति") else Txt("$count people", "$count लोग")

/** One pose with fixed instructions. The app does not invent them. It only checks them. */
data class PoseGuide(
    val id: String,
    val title: Txt,
    /** The people in the examples are not real. */
    @DrawableRes val example: Int,
    /** The 3D shape of the person in the example, white with dark edges. The user moves into it. */
    @DrawableRes val outline: Int,
    val scene: Scene,
    val framing: Framing,
    val occasions: Set<Occasion>,
    val place: Txt,
    val body: Txt,
    val hands: Txt,
    val face: Txt,
    /** Something to hold or to wear. */
    val prop: Txt? = null,
    val style: PoseStyle = PoseStyle.STANDING,
    /** How many people the example shows. */
    val people: Int = 1,
    /** The largest free space between two faces, in face widths. Null gives the usual value. */
    val spacing: Float? = null,
    val turn: ClosedFloatingPointRange<Float> = 0f..20f,
    val pitch: ClosedFloatingPointRange<Float> = -14f..14f,
    val smile: Boolean = true,
    val arms: ArmPose? = null,
    val handsNearFace: Boolean = false,
) {
    val subject: Subject get() = when (people) { 1 -> Subject.PERSON; 2 -> Subject.COUPLE; else -> Subject.GROUP }

    val shot = Shot(
        ShotSpec(
            id, framing.faceHeight, framing.faceCenterY, turn, wantsSmile = smile, plainBackground = scene == Scene.PLAIN_WALL, fullBody = framing.fullBody && subject == Subject.PERSON,
            pose = arms, subject = subject, pitch = pitch, handsNearFace = handsNearFace, spacing = spacing,
        ),
        title, body, example,
    )

    fun words(step: GuideStep): Txt = when (step) {
        GuideStep.PLACE -> place
        GuideStep.BODY -> body
        GuideStep.HANDS -> hands
        GuideStep.FACE -> face
    }
}

/** The numbers are degrees in the picture: 0 is right, 90 is down, 180 is left. The left arm of the person is on the right. */
private fun arms(leftUpper: Int, leftLower: Int, rightUpper: Int, rightLower: Int): ArmPose {
    fun Int.radians() = (this * PI / 180).toFloat()
    return ArmPose(leftUpper.radians(), leftLower.radians(), rightUpper.radians(), rightLower.radians())
}

private val Crossed = arms(78, 192, 102, -12)
private val Together = arms(76, 142, 104, 38)
private val LookDown = -45f..-4f

private val S = Occasion.STREET
private val N = Occasion.NIGHT
private val M = Occasion.PROFILE
private val W = Occasion.WEDDING
private val C = Occasion.CAFE
private val T = Occasion.TRAVEL
private val P = Occasion.COUPLE
private val R_ = Occasion.FRIENDS

/** The poses in the app. Each pose has its own photo. */
val GUIDES = listOf(
    PoseGuide(
        "pose-lapels", Txt("Hold the jacket", "जैकेट पकड़िए"), R.drawable.s_lapels, R.drawable.o_lapels, Scene.STREET, Framing.HALF, setOf(S, N),
        Txt("Stand on a quiet street. The buildings go far behind you", "शांत सड़क पर खड़े होइए। इमारतें दूर पीछे हों"),
        Txt("Stand straight. Feet apart, shoulders loose", "सीधे खड़े होइए। पैर थोड़े दूर, कंधे ढीले"),
        Txt("Hold the two edges of your open jacket", "खुली जैकेट के दोनों किनारे पकड़िए"),
        Txt("Chin down a little. Look into the lens", "ठुड्डी थोड़ी नीचे। लेंस में देखिए"),
        prop = Txt("A leather or denim jacket", "लेदर या डेनिम जैकेट"), smile = false,
    ),
    PoseGuide(
        "pose-cross", Txt("Coffee run", "कॉफ़ी लेकर चलिए"), R.drawable.s_cross, R.drawable.o_cross, Scene.STREET, Framing.FULL, setOf(S, C),
        Txt("Use a wide sidewalk, away from cars. Start 6 metres away", "चौड़ा फ़ुटपाथ चुनिए, गाड़ियों से दूर। 6 मीटर दूर से शुरू कीजिए"),
        Txt("Walk to the camera. Take slow, long steps", "कैमरे की तरफ़ चलिए। धीमे, लंबे कदम"),
        Txt("Hold a coffee in one hand. The other arm swings", "एक हाथ में कॉफ़ी। दूसरा हाथ हिलने दीजिए"),
        Txt("Look at the camera and smile", "कैमरे में देखकर मुस्कुराइए"),
        prop = Txt("A coffee, and an open blazer or coat", "एक कॉफ़ी, और खुला ब्लेज़र या कोट"),
        style = PoseStyle.WALKING,
    ),
    PoseGuide(
        "pose-shades", Txt("Shades up", "चश्मा ऊपर"), R.drawable.s_shades, R.drawable.o_shades, Scene.STREET, Framing.HALF, setOf(S, T),
        Txt("Find the shady side of a bright street", "धूप वाली सड़क की छाँव वाली तरफ़ जाइए"),
        Txt("Turn one shoulder to the camera", "एक कंधा कैमरे की तरफ़ कीजिए"),
        Txt("Push your sunglasses up into your hair", "धूप का चश्मा ऊपर बालों में लगाइए"),
        Txt("Laugh, and look at the camera", "हँसिए और कैमरे में देखिए"),
        prop = Txt("Sunglasses", "धूप का चश्मा"), turn = 0f..30f, handsNearFace = true,
    ),
    PoseGuide(
        "pose-window", Txt("Beside the window", "खिड़की के पास"), R.drawable.s_window, R.drawable.o_window, Scene.WINDOW, Framing.HALF, setOf(M),
        Txt("Stand one step from the window. Keep it at your side", "खिड़की से एक कदम दूर खड़े होइए। वह आपके बगल में हो"),
        Txt("Turn your body a little to the window", "शरीर थोड़ा खिड़की की तरफ़ घुमाइए"),
        Txt("Hold your hands loosely in front", "हाथ आगे ढीले मिलाइए"),
        Txt("Face the camera. Smile softly", "चेहरा कैमरे की तरफ़। हल्की मुस्कान"),
        arms = Together,
    ),
    PoseGuide(
        "pose-crossed", Txt("Calm and sure", "शांत और आत्मविश्वासी"), R.drawable.s_crossed, R.drawable.o_crossed, Scene.PLAIN_WALL, Framing.HALF, setOf(M),
        Txt("Stand one step in front of a plain wall", "सादी दीवार से एक कदम आगे खड़े होइए"),
        Txt("Stand tall. Pull your shoulders back and down", "सीधे खड़े होइए। कंधे पीछे और नीचे"),
        Txt("Cross your arms loosely. Show both hands", "हाथ ढीले बाँधिए। दोनों हाथ दिखें"),
        Txt("Relax your jaw. Look into the lens", "जबड़ा ढीला रखिए। लेंस में देखिए"),
        smile = false, arms = Crossed,
    ),
    PoseGuide(
        "pose-chair", Txt("Edge of the chair", "कुर्सी के किनारे"), R.drawable.s_chair, R.drawable.o_chair, Scene.SEAT, Framing.SEATED, setOf(M, C, N, W),
        Txt("Put the chair one step from the wall", "कुर्सी दीवार से एक कदम आगे रखिए"),
        Txt("Sit on the front edge. Lean to the camera a little", "आगे के किनारे पर बैठिए। कैमरे की तरफ़ थोड़ा झुकिए"),
        Txt("Rest your forearms on your thighs. Join your hands", "बाँहें जाँघों पर रखिए। हाथ मिलाइए"),
        Txt("Chin forward a little. Smile softly", "ठुड्डी थोड़ी आगे। हल्की मुस्कान"),
        style = PoseStyle.SITTING,
    ),
    PoseGuide(
        "pose-saree", Txt("The full drape", "पूरी साड़ी"), R.drawable.p_saree, R.drawable.o_saree, Scene.OPEN, Framing.FULL, setOf(W),
        Txt("Stand in an open place. Leave 2 metres behind you", "खुली जगह में खड़े होइए। पीछे 2 मीटर जगह रखिए"),
        Txt("Put one foot forward. Weight on the back foot", "एक पैर आगे। वज़न पिछले पैर पर"),
        Txt("Relax both arms. Let the pallu fall at your side", "दोनों हाथ ढीले। पल्लू बगल में गिरने दीजिए"),
        Txt("Look at the camera and smile", "कैमरे में देखकर मुस्कुराइए"),
        prop = Txt("Saree or dupatta", "साड़ी या दुपट्टा"),
    ),
    PoseGuide(
        "pose-walk", Txt("A slow walk", "धीमी चाल"), R.drawable.s_walk, R.drawable.o_walk, Scene.GREEN, Framing.FULL, setOf(T, M),
        Txt("Find a path with trees. Start 6 metres away", "पेड़ों वाला रास्ता चुनिए। 6 मीटर दूर से शुरू कीजिए"),
        Txt("Walk slowly to the camera. Take small steps", "कैमरे की तरफ़ धीरे चलिए। छोटे कदम लीजिए"),
        Txt("Let your arms move freely", "हाथों को अपने आप हिलने दीजिए"),
        Txt("Look at the camera. Think of a good friend", "कैमरे में देखिए। किसी अच्छे दोस्त को याद कीजिए"),
        style = PoseStyle.WALKING,
    ),
    PoseGuide(
        "pose-cuff", Txt("Fix the cuff", "कफ़ ठीक करते हुए"), R.drawable.p_cuff, R.drawable.o_cuff, Scene.ANY, Framing.HALF, setOf(W),
        Txt("Leave 2 metres behind you, so that it is soft", "पीछे 2 मीटर जगह रखिए, ताकि वह धुँधला दिखे"),
        Txt("Turn one shoulder to the camera", "एक कंधा कैमरे की तरफ़ कीजिए"),
        Txt("Hold one cuff with the other hand, chest high", "सीने की ऊँचाई पर एक कफ़ दूसरे हाथ से पकड़िए"),
        Txt("Look to one side, past the camera", "कैमरे के बगल से एक तरफ़ देखिए"),
        prop = Txt("Sherwani, kurta or suit", "शेरवानी, कुर्ता या सूट"), turn = 8f..42f, smile = false,
    ),
    PoseGuide(
        "pose-shoulder", Txt("Over the shoulder", "कंधे के ऊपर से"), R.drawable.p_shoulder, R.drawable.o_shoulder, Scene.ANY, Framing.HALF, setOf(W),
        Txt("Put the decoration 2 metres behind you", "सजावट आपसे 2 मीटर पीछे हो"),
        Txt("Turn your back to the camera, half way", "पीठ आधी कैमरे की तरफ़ कीजिए"),
        Txt("Let your arms hang. Keep them soft", "हाथ नीचे ढीले रखिए"),
        Txt("Look back over your shoulder and smile", "कंधे के ऊपर से पीछे देखिए और मुस्कुराइए"),
        turn = 5f..45f,
    ),
    PoseGuide(
        "pose-diya", Txt("Hold the diya", "हाथ में दीया"), R.drawable.p_diya, R.drawable.o_diya, Scene.LIGHTS, Framing.HALF, setOf(W),
        Txt("Go to a dim place. Put string lights far behind", "कम रोशनी वाली जगह जाइए। झालर दूर पीछे हो"),
        Txt("Turn a little to one side", "थोड़ा एक तरफ़ मुड़िए"),
        Txt("Hold the diya with both hands, chest high", "दोनों हाथों से दीया सीने की ऊँचाई पर पकड़िए"),
        Txt("Look down at the flame. Smile softly", "नीचे लौ को देखिए। हल्की मुस्कान"),
        prop = Txt("A diya on a small plate. Keep it away from your clothes", "छोटी प्लेट में दीया। कपड़ों से दूर रखिए"), pitch = LookDown, turn = 0f..30f, smile = false,
    ),
    PoseGuide(
        "pose-cup", Txt("Both hands on the cup", "दोनों हाथों में कप"), R.drawable.s_cup, R.drawable.o_cup, Scene.TABLE, Framing.HALF, setOf(C),
        Txt("Sit at a table. Keep the window at your side", "मेज़ पर बैठिए। खिड़की आपके बगल में हो"),
        Txt("Lean forward. Put both elbows on the table", "आगे झुकिए। दोनों कोहनियाँ मेज़ पर"),
        Txt("Hold the cup with both hands, below your chin", "दोनों हाथों से कप ठुड्डी के नीचे पकड़िए"),
        Txt("Look over the cup and smile", "कप के ऊपर से देखिए और मुस्कुराइए"),
        prop = Txt("A cup", "एक कप"), handsNearFace = true,
        style = PoseStyle.SITTING,
    ),
    PoseGuide(
        "pose-stairs", Txt("Sit on the stairs", "सीढ़ियों पर बैठकर"), R.drawable.s_stoop, R.drawable.o_stairs, Scene.STAIRS, Framing.SEATED, setOf(S, T, M),
        Txt("Find steps or a stoop. Sit up high. The camera stays below", "सीढ़ियाँ ढूँढिए। ऊपर बैठिए। कैमरा नीचे रहे"),
        Txt("Put one foot one step lower. Turn your knees a little", "एक पैर एक सीढ़ी नीचे। घुटने थोड़े घुमाइए"),
        Txt("Rest one forearm on your knee", "एक बाँह घुटने पर रखिए"),
        Txt("Keep your back straight. Smile softly", "पीठ सीधी रखिए। हल्की मुस्कान"),
        style = PoseStyle.SITTING,
    ),
    PoseGuide(
        "pose-brick", Txt("Against the old wall", "पुरानी दीवार से टिककर"), R.drawable.s_brick, R.drawable.o_brick, Scene.OLD_WALL, Framing.HALF, setOf(S, N, T),
        Txt("Go to the old wall. Stay out of hard sun", "पुरानी दीवार के पास जाइए। तेज़ धूप से बचिए"),
        Txt("Lean one shoulder on it. Bend one knee", "एक कंधा टिकाइए। एक घुटना मोड़िए"),
        Txt("Put your hands in your pockets. Thumbs out", "हाथ जेब में। अँगूठे बाहर"),
        Txt("Look at the camera. A small smile is enough", "कैमरे में देखिए। छोटी मुस्कान काफ़ी है"),
        smile = false,
    ),
    PoseGuide(
        "pose-heads", Txt("Heads together", "सिर पास-पास"), R.drawable.c_couple, R.drawable.o_heads, Scene.ANY, Framing.HALF, setOf(P, N, W),
        Txt("Stand together, with light on both faces", "साथ खड़े होइए। रोशनी दोनों चेहरों पर हो"),
        Txt("Touch shoulders. Turn a little to each other", "कंधे मिलाइए। थोड़ा एक-दूसरे की तरफ़ मुड़िए"),
        Txt("Hold hands, or put one hand on an arm", "हाथ पकड़िए, या एक हाथ बाँह पर रखिए"),
        Txt("Bring your heads close. Both smile", "सिर पास लाइए। दोनों मुस्कुराइए"),
        style = PoseStyle.CLOSE, people = 2, turn = 0f..28f,
    ),
    PoseGuide(
        "pose-line", Txt("Shoulder to shoulder", "कंधे से कंधा"), R.drawable.s_line, R.drawable.o_line, Scene.ANY, Framing.HALF, setOf(R_, N, W),
        Txt("Stand together, with light on all faces", "साथ खड़े होइए। रोशनी सब चेहरों पर हो"),
        Txt("Tall people behind. Turn a little to the middle", "लंबे लोग पीछे। थोड़ा बीच की तरफ़ मुड़िए"),
        Txt("Put your arms around the shoulders", "बाँहें एक-दूसरे के कंधों पर रखिए"),
        Txt("All look at the camera and laugh", "सब कैमरे में देखकर हँसिए"),
        people = 4, turn = 0f..30f,
    ),
    PoseGuide(
        "pose-high", Txt("From above", "ऊपर से"), R.drawable.s_high, R.drawable.o_high, Scene.STREET, Framing.ARM, setOf(S, T),
        Txt("Find soft shade. Let the street run away behind you", "हल्की छाँव चुनिए। सड़क पीछे दूर तक दिखे"),
        Txt("Turn one shoulder to the phone", "एक कंधा फ़ोन की तरफ़ कीजिए"),
        Txt("Raise the phone above your eyes. Keep your arm long", "फ़ोन आँखों से ऊपर उठाइए। बाँह लंबी रखिए"),
        Txt("Chin down a little. Look up into the lens", "ठुड्डी थोड़ी नीचे। ऊपर लेंस में देखिए"),
        pitch = -22f..22f, turn = 0f..28f, smile = false, handsNearFace = true,
        style = PoseStyle.SELFIE,
    ),
    PoseGuide(
        "pose-mirror", Txt("Mirror selfie", "शीशे वाली सेल्फ़ी"), R.drawable.s_mirror, R.drawable.o_mirror, Scene.ANY, Framing.MIRROR, setOf(M, N),
        Txt("Clean the mirror. Keep the light in front of you", "शीशा साफ़ कीजिए। रोशनी आपके सामने हो"),
        Txt("Weight on one leg. Turn your hips a little", "वज़न एक पैर पर। कमर थोड़ी घुमाइए"),
        Txt("Phone below your chin. Other hand in your pocket", "फ़ोन ठुड्डी से नीचे। दूसरा हाथ जेब में"),
        Txt("Look at the screen with a small smile", "हल्की मुस्कान के साथ स्क्रीन को देखिए"),
        prop = Txt("A clean mirror", "एक साफ़ शीशा"), pitch = -26f..14f, turn = 0f..32f, smile = false, handsNearFace = true,
        style = PoseStyle.SELFIE,
    ),
    PoseGuide(
        "pose-trio", Txt("Squeeze in", "सब पास आइए"), R.drawable.s_trio, R.drawable.o_trio, Scene.STREET, Framing.ARM_GROUP, setOf(R_, T),
        Txt("Turn your backs to the street, faces to the light", "पीठ सड़क की तरफ़, चेहरे रोशनी की तरफ़"),
        Txt("Lean in until your shoulders touch", "इतना झुकिए कि कंधे मिल जाएँ"),
        Txt("One arm holds the phone. The others hug", "एक हाथ में फ़ोन। बाक़ी हाथ गले लगाएँ"),
        Txt("Say one silly word together, and laugh", "साथ में कोई मज़ेदार शब्द बोलिए और हँसिए"),
        style = PoseStyle.SELFIE, people = 3, turn = 0f..30f,
    ),
    PoseGuide(
        "pose-hands", Txt("Hand in hand", "हाथ में हाथ"), R.drawable.s_hands, R.drawable.o_hands, Scene.STREET, Framing.FULL, setOf(P, T),
        Txt("Pick a quiet street, no cars. Start 6 metres away", "शांत सड़क चुनिए, गाड़ियाँ न हों। 6 मीटर दूर से शुरू"),
        Txt("Walk slowly, in step. Keep half an arm between you", "साथ-साथ धीरे चलिए। बीच में आधे हाथ की दूरी"),
        Txt("Hold hands loosely. Let the outer arms swing", "हाथ हल्के से पकड़िए। बाहर वाले हाथ हिलने दीजिए"),
        Txt("Talk to each other, then look here and smile", "आपस में बात कीजिए, फिर इधर देखकर मुस्कुराइए"),
        style = PoseStyle.WALKING, people = 2, spacing = 2.4f, turn = 0f..32f,
    ),
    PoseGuide(
        "pose-hug", Txt("Hug from behind", "पीछे से गले"), R.drawable.s_hug, R.drawable.o_hug, Scene.WINDOW, Framing.HALF, setOf(P, W),
        Txt("Stand where soft light reaches both faces", "वहाँ खड़े होइए, जहाँ दोनों चेहरों पर नरम रोशनी हो"),
        Txt("One person stands close behind, a little to one side", "एक व्यक्ति ठीक पीछे, थोड़ा एक तरफ़ खड़ा हो"),
        Txt("Arms around the shoulders. Hands rest, no pressure", "बाँहें कंधों पर। हाथ हल्के रखिए, दबाइए मत"),
        Txt("Put your heads side by side. Breathe out and smile", "सिर बराबर में लाइए। साँस छोड़कर मुस्कुराइए"),
        style = PoseStyle.CLOSE, people = 2, spacing = 0.3f, turn = 0f..30f,
    ),
    PoseGuide(
        "pose-friends", Txt("Own the street", "सड़क आपकी"), R.drawable.s_friends, R.drawable.o_friends, Scene.STREET, Framing.FULL, setOf(R_, S, T),
        Txt("Use a wide sidewalk. Put the phone 5 metres away", "चौड़ा फ़ुटपाथ लीजिए। फ़ोन 5 मीटर दूर रखिए"),
        Txt("Walk in one line, one shoulder of space each", "एक लाइन में चलिए, बीच में एक कंधे की जगह"),
        Txt("Hands free, in pockets, or around a friend", "हाथ खुले, जेब में, या दोस्त के कंधे पर"),
        Txt("Talk and laugh. Do not all look the same way", "बात कीजिए, हँसिए। सब एक ही तरफ़ न देखें"),
        style = PoseStyle.WALKING, people = 4, spacing = 2.4f, turn = 0f..50f,
    ),
    PoseGuide(
        "pose-table", Txt("Around the table", "मेज़ के आसपास"), R.drawable.s_table, R.drawable.o_table, Scene.TABLE, Framing.SEATED, setOf(R_, C),
        Txt("All sit on one side. Keep the window in front", "सब एक ही तरफ़ बैठिए। खिड़की सामने हो"),
        Txt("Lean in, so that the heads are close", "आगे झुकिए, ताकि सिर पास हों"),
        Txt("Hold a cup, or put an arm around a friend", "कप पकड़िए, या दोस्त के कंधे पर बाँह रखिए"),
        Txt("One tells a story. The others laugh at it", "एक कहानी सुनाए। बाक़ी सब हँसें"),
        prop = Txt("Coffee, or food to share", "कॉफ़ी, या साथ खाने की चीज़"), style = PoseStyle.SITTING, people = 4, spacing = 1.3f, turn = 0f..40f,
    ),
)

/** The poses for the choices of the user. Null means "all". */
fun posesFor(occasion: Occasion? = null, people: Int? = null, style: PoseStyle? = null): List<PoseGuide> =
    GUIDES.filter { (occasion == null || occasion in it.occasions) && (people == null || it.people.coerceAtMost(MOST_PEOPLE) == people) && (style == null || it.style == style) }

fun guideOf(id: String?): PoseGuide? = GUIDES.find { it.id == id }
