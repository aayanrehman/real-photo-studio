package com.aayanrehman.realphotostudio.director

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
)

/** Mean brightness values from 0 (black) to 255 (white). */
data class LightReading(
    val frame: Float,
    val face: Float?,
)

data class FrameReading(
    val faces: List<FaceReading>,
    val light: LightReading,
)

/** The target for one photo in the set. */
data class ShotSpec(
    val id: String,
    val faceHeight: ClosedFloatingPointRange<Float>,
    val faceCenterY: ClosedFloatingPointRange<Float>,
    /** Size of the head turn in degrees. Left and right are both correct. */
    val turn: ClosedFloatingPointRange<Float>,
    val wantsSmile: Boolean,
)

enum class Language { ENGLISH, HINDI }

enum class Cue(private val english: String, private val hindi: String) {
    FIND_FACE("Step into the frame", "फ़्रेम में आइए"),
    ONE_PERSON("One person only, please", "फ़्रेम में सिर्फ़ एक व्यक्ति रहे"),
    MORE_LIGHT("Move closer to a window", "खिड़की के पास आइए"),
    LESS_LIGHT("Too bright. Find some shade", "रोशनी ज़्यादा है। छाँव में आइए"),
    FACE_THE_LIGHT("Turn around to face the light", "घूमकर रोशनी की तरफ़ मुँह कीजिए"),
    COME_CLOSER("Come a little closer", "थोड़ा पास आइए"),
    STEP_BACK("Take a small step back", "थोड़ा पीछे जाइए"),
    CENTER("Move to the middle", "बीच में आइए"),
    RAISE_CAMERA("Raise the phone a little", "फ़ोन थोड़ा ऊपर कीजिए"),
    LOWER_CAMERA("Lower the phone a little", "फ़ोन थोड़ा नीचे कीजिए"),
    LEVEL_HEAD("Keep your head straight", "सिर सीधा रखिए"),
    CHIN_DOWN("Chin down a little", "ठुड्डी थोड़ी नीचे"),
    CHIN_UP("Chin up a little", "ठुड्डी थोड़ी ऊपर"),
    LOOK_AT_CAMERA("Look at the camera", "कैमरे की तरफ़ देखिए"),
    TURN_SLIGHTLY("Turn your face a little to one side", "चेहरा थोड़ा एक तरफ़ घुमाइए"),
    OPEN_EYES("Open your eyes", "आँखें खोलिए"),
    SMILE("Now a gentle smile", "अब हल्की मुस्कान"),
    HOLD("Perfect. Hold still", "बहुत बढ़िया। ऐसे ही रहिए");

    fun text(language: Language): String =
        if (language == Language.HINDI) hindi else english
}

/** The steps of the live checklist, in the order that the director checks them. */
enum class Stage { LIGHT, POSITION, POSE, EXPRESSION }

/** The step that this cue corrects, or null when all steps are correct. */
val Cue.stage: Stage?
    get() = when (this) {
        Cue.FIND_FACE, Cue.ONE_PERSON, Cue.MORE_LIGHT, Cue.LESS_LIGHT, Cue.FACE_THE_LIGHT -> Stage.LIGHT
        Cue.COME_CLOSER, Cue.STEP_BACK, Cue.CENTER, Cue.RAISE_CAMERA, Cue.LOWER_CAMERA -> Stage.POSITION
        Cue.LEVEL_HEAD, Cue.CHIN_DOWN, Cue.CHIN_UP, Cue.LOOK_AT_CAMERA, Cue.TURN_SLIGHTLY -> Stage.POSE
        Cue.OPEN_EYES, Cue.SMILE -> Stage.EXPRESSION
        Cue.HOLD -> null
    }
