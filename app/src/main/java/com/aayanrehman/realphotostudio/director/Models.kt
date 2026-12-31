package com.aayanrehman.realphotostudio.director

import com.aayanrehman.realphotostudio.camera.Pixels
import com.aayanrehman.realphotostudio.camera.Region
import kotlin.math.log2

/** All positions and sizes are fractions (0 to 1) of the upright camera frame. */
data class FaceReading(
    val centerX: Float,
    val centerY: Float,
    val height: Float,
    /** Degrees. Zero means that the face looks at the camera. */
    val yaw: Float,
    val pitch: Float,
    val roll: Float,
    /** 0 to 1, or null when the detector cannot tell. */
    val smile: Float?,
    val eyesOpen: Float?,
    val width: Float = height,
)

/** A small area of pure white light in the background. The position and the size are fractions of the picture. */
data class BrightSpot(val x: Float, val y: Float, val size: Float)

/** Mean brightness values from 0 (black) to 255 (white). */
data class LightReading(
    val frame: Float,
    val face: Float?,
    /** The light of the place, from the camera sensor (exposure value at ISO 100). A dark room is 3. A sunny street is 14. */
    val ev: Float? = null,
    /** The part of the background, and of the face, that is pure white. */
    val blownBackground: Float = 0f,
    val blownFace: Float = 0f,
    /** -1 to 1. The light comes from the left of the picture (-) or from the right (+). */
    val side: Float = 0f,
    /** The largest bright light in the background. */
    val spot: BrightSpot? = null,
    /** How strong the colors are, 0 to 1. Null when the app did not measure it. */
    val color: Float? = null,
) {
    /** The light in this direction. The camera makes dark places brighter, so [frame] alone does not tell it. */
    val level: Float? get() = ev?.let { it + log2(maxOf(frame, 4f) / 118f) }
}

/** What the clothes and the background look like. Null means that the app cannot tell. */
data class SceneReading(
    /** The part of the background with strong edges, 0 to 1. A plain wall is near 0. */
    val busy: Float? = null,
    /** The same measure for the clothes. */
    val pattern: Float? = null,
    /** The color difference between the clothes and the background. */
    val contrast: Float? = null,
)

data class FrameReading(
    val faces: List<FaceReading>,
    val light: LightReading,
    val body: BodyReading? = null,
    val scene: SceneReading = SceneReading(),
    val around: Around = Around(),
    /** The largest object. The app uses it when there is no person. */
    val main: MainThing? = null,
    /** A small color copy of the part that the photo keeps. Only some frames have it. */
    val picture: Pixels? = null,
    /** The part of the frame that the photo keeps. */
    val kept: Region = Region.FULL,
)

/** The target for one photo in the set. */
data class ShotSpec(
    val id: String,
    val faceHeight: ClosedFloatingPointRange<Float>,
    val faceCenterY: ClosedFloatingPointRange<Float>,
    /** Size of the head turn in degrees. Left and right are both correct. */
    val turn: ClosedFloatingPointRange<Float>,
    val wantsSmile: Boolean,
    val plainBackground: Boolean = false,
    val plainClothes: Boolean = false,
    /** The photo must show the feet. */
    val fullBody: Boolean = false,
    /** The arms and the light of a photo that the user copies. */
    val pose: ArmPose? = null,
    val lightSide: Float? = null,
    val subject: Subject = Subject.PERSON,
    /** The tilt of the head in degrees. Below zero, the person looks down. */
    val pitch: ClosedFloatingPointRange<Float> = -12f..12f,
    /** A hand at the chin or in the hair is a part of the pose. */
    val handsNearFace: Boolean = false,
    /** The largest free space between two faces, in face widths. People who walk need more than people who hug. */
    val spacing: Float? = null,
) {
    /** The eyes look almost closed when a person looks down at the hands. */
    val looksDown: Boolean get() = pitch.endInclusive < 0f
}

enum class Language { ENGLISH, HINDI }

enum class Cue(private val english: String, private val hindi: String) {
    FIND_FACE("Step into the frame", "फ़्रेम में आइए"),
    ONE_PERSON("One person only, please", "फ़्रेम में सिर्फ़ एक व्यक्ति रहे"),
    FIND_PEOPLE("Bring everyone into the picture", "सबको फ़्रेम में लाइए"),
    FIND_THING("Point the camera at it", "कैमरा उसकी तरफ़ कीजिए"),
    MORE_LIGHT("Move closer to a window", "खिड़की के पास आइए"),
    LESS_LIGHT("Too bright. Find some shade", "रोशनी ज़्यादा है। छाँव में आइए"),
    FACE_THE_LIGHT("Turn around to face the light", "घूमकर रोशनी की तरफ़ मुँह कीजिए"),
    COME_CLOSER("Come a little closer", "थोड़ा पास आइए"),
    STEP_BACK("Take a small step back", "थोड़ा पीछे जाइए"),
    CENTER("Move to the middle", "बीच में आइए"),
    RAISE_CAMERA("Raise the phone a little", "फ़ोन थोड़ा ऊपर कीजिए"),
    LOWER_CAMERA("Lower the phone a little", "फ़ोन थोड़ा नीचे कीजिए"),
    EVERYONE_IN("Someone is cut off. Move together", "कोई कट रहा है। पास-पास आइए"),
    TWO_ROWS("Make two rows", "दो लाइन बनाइए"),
    CLOSE_GAP("Stand closer together", "पास-पास खड़े होइए"),
    SAME_DISTANCE("Stand at the same distance", "सब बराबर दूरी पर खड़े होइए"),
    EYE_LEVEL("Lower the phone to eye level", "फ़ोन आँखों की ऊँचाई तक लाइए"),
    FOOD_ANGLE("Hold the phone flat over the plate", "फ़ोन प्लेट के ठीक ऊपर रखिए"),
    LEVEL_PHONE("Hold the phone level", "फ़ोन सीधा रखिए"),
    BRIGHT_SKY("The sky is too bright. Show less of it", "आसमान बहुत चमकीला है। उसे कम दिखाइए"),
    SHOW_FEET("Show your feet too. Step back", "पैर भी दिखें। थोड़ा पीछे जाइए"),
    REMOVE_LIGHT("Bright light behind you. Turn it off", "पीछे तेज़ लाइट है। उसे बंद कीजिए"),
    USE_LIGHT("Turn on a light in front of you", "अपने सामने एक लाइट जलाइए"),
    EVEN_LIGHT("Turn a little toward the light", "थोड़ा रोशनी की तरफ़ मुड़िए"),
    MATCH_LIGHT("Turn until the light is on the other side", "घूमिए, ताकि रोशनी दूसरी तरफ़ से आए"),
    PLAIN_BACKGROUND("Busy background. Find a plain wall", "पीछे बहुत सामान है। सादी दीवार ढूँढिए"),
    PLAIN_CLOTHES("Plain clothes look better here", "यहाँ सादे कपड़े बेहतर लगेंगे"),
    OTHER_COLOR("Your clothes match the wall. Try another color", "कपड़े दीवार जैसे हैं। दूसरा रंग पहनिए"),
    LEVEL_SHOULDERS("Relax. Keep your shoulders level", "आराम से। कंधे बराबर रखिए"),
    HANDS_DOWN("Move your hands away from your face", "हाथ चेहरे से दूर रखिए"),
    LEFT_ARM("Left arm: match the small photo", "बायाँ हाथ छोटी फ़ोटो जैसा कीजिए"),
    RIGHT_ARM("Right arm: match the small photo", "दायाँ हाथ छोटी फ़ोटो जैसा कीजिए"),
    LEVEL_HEAD("Keep your head straight", "सिर सीधा रखिए"),
    CHIN_DOWN("Chin down a little", "ठुड्डी थोड़ी नीचे"),
    CHIN_UP("Chin up a little", "ठुड्डी थोड़ी ऊपर"),
    LOOK_AT_CAMERA("Look at the camera", "कैमरे की तरफ़ देखिए"),
    TURN_SLIGHTLY("Turn your face a little to one side", "चेहरा थोड़ा एक तरफ़ घुमाइए"),
    EVERYONE_LOOKS("Everyone, look at the camera", "सब कैमरे की तरफ़ देखिए"),
    OPEN_EYES("Open your eyes", "आँखें खोलिए"),
    SMILE("Now a gentle smile", "अब हल्की मुस्कान"),
    HOLD("Perfect. Hold still", "बहुत बढ़िया। ऐसे ही रहिए");

    /** A question of taste, not a fault. The user can skip it, and it never stops the photo for long. */
    val advice: Boolean
        get() = when (this) {
            TWO_ROWS, CLOSE_GAP, SAME_DISTANCE, EYE_LEVEL, FOOD_ANGLE, BRIGHT_SKY,
            REMOVE_LIGHT, USE_LIGHT, SHOW_FEET, EVEN_LIGHT, MATCH_LIGHT, PLAIN_BACKGROUND, PLAIN_CLOTHES, OTHER_COLOR, LEVEL_SHOULDERS, HANDS_DOWN, LEFT_ARM, RIGHT_ARM -> true
            else -> false
        }

    /** With [friend], the words are for the person who holds the phone. */
    fun text(language: Language, friend: Boolean = false): String {
        val forFriend = if (friend) FriendWords[this] else null
        return if (language == Language.HINDI) forFriend?.second ?: hindi else forFriend?.first ?: english
    }
}

private val FriendWords = mapOf(
    Cue.FIND_FACE to ("Point the camera at one person" to "कैमरा एक व्यक्ति की तरफ़ कीजिए"),
    Cue.MORE_LIGHT to ("Take them closer to a window" to "उन्हें खिड़की के पास ले जाइए"),
    Cue.LESS_LIGHT to ("Too bright. Take them into the shade" to "रोशनी ज़्यादा है। उन्हें छाँव में ले जाइए"),
    Cue.FACE_THE_LIGHT to ("Change places. The light must be behind you" to "जगह बदलिए। रोशनी आपके पीछे हो"),
    Cue.COME_CLOSER to ("Go a little closer" to "थोड़ा पास जाइए"),
    Cue.STEP_BACK to ("Take a small step back" to "थोड़ा पीछे हटिए"),
    Cue.SHOW_FEET to ("Step back. Show their feet too" to "पीछे हटिए। पैर भी दिखें"),
    Cue.CENTER to ("Put them in the middle" to "उन्हें बीच में रखिए"),
    Cue.HOLD to ("Perfect. Hold the phone still" to "बहुत बढ़िया। फ़ोन स्थिर रखिए"),
)

/** The steps of the live checklist, in the order that the director checks them. */
enum class Stage { LIGHT, POSITION, POSE, EXPRESSION }

/** The step that this cue corrects, or null when all steps are correct. */
val Cue.stage: Stage?
    get() = when (this) {
        Cue.FIND_FACE, Cue.ONE_PERSON, Cue.FIND_PEOPLE, Cue.FIND_THING, Cue.BRIGHT_SKY, Cue.MORE_LIGHT, Cue.LESS_LIGHT, Cue.FACE_THE_LIGHT,
        Cue.REMOVE_LIGHT, Cue.USE_LIGHT, Cue.EVEN_LIGHT, Cue.MATCH_LIGHT -> Stage.LIGHT
        Cue.COME_CLOSER, Cue.STEP_BACK, Cue.CENTER, Cue.RAISE_CAMERA, Cue.LOWER_CAMERA, Cue.SHOW_FEET,
        Cue.EVERYONE_IN, Cue.TWO_ROWS, Cue.CLOSE_GAP, Cue.SAME_DISTANCE, Cue.EYE_LEVEL, Cue.FOOD_ANGLE, Cue.LEVEL_PHONE,
        Cue.PLAIN_BACKGROUND, Cue.PLAIN_CLOTHES, Cue.OTHER_COLOR -> Stage.POSITION
        Cue.LEVEL_HEAD, Cue.CHIN_DOWN, Cue.CHIN_UP, Cue.LOOK_AT_CAMERA, Cue.TURN_SLIGHTLY,
        Cue.LEVEL_SHOULDERS, Cue.HANDS_DOWN, Cue.LEFT_ARM, Cue.RIGHT_ARM, Cue.EVERYONE_LOOKS -> Stage.POSE
        Cue.OPEN_EYES, Cue.SMILE -> Stage.EXPRESSION
        Cue.HOLD -> null
    }
