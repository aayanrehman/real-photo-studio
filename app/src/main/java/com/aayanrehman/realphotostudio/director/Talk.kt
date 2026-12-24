package com.aayanrehman.realphotostudio.director

import com.aayanrehman.realphotostudio.shoot.PoseGuide
import com.aayanrehman.realphotostudio.shoot.Txt
import kotlin.random.Random

/** Gives each line one time before a line comes again. The same line never comes two times in a row. */
class Bag(private val random: Random = Random.Default) {
    private val left = mutableMapOf<Any, MutableList<Txt>>()
    private val last = mutableMapOf<Any, Txt>()

    fun pick(key: Any, lines: List<Txt>): Txt {
        val rest = left.getOrPut(key) { mutableListOf() }
        if (rest.isEmpty()) {
            rest += lines.shuffled(random)
            if (rest.size > 1 && rest.last() == last[key]) rest.add(0, rest.removeAt(rest.lastIndex))
        }
        return rest.removeAt(rest.lastIndex).also { last[key] = it }
    }

    companion object {
        /** One bag for the app, so that the next photo does not start with the same words. */
        val shared = Bag()
    }
}

/**
 * Selects the words of the guide. The rules find the fault. This class only says it like a photographer: with different
 * words each time, often with the reason, and with praise when the user really corrected something.
 */
class Talk(private val bag: Bag = Bag.shared) {
    private var key: Any? = null
    private var line = Txt("", "")
    private var before: Cue? = null

    /** The correction for the screen. It stays the same until the cue changes or the app says it again. */
    fun line(state: DirectorState, reading: FrameReading, friend: Boolean = false, auto: Boolean = true): Txt {
        val lines = state.cue.lines(reading, friend, auto)
        val single = lines.singleOrNull() ?: return lines[state.turn % lines.size]
        val now = listOf(state.cue, state.turn, single, friend)
        if (now != key) {
            key = now
            val more = more(state.cue, reading, friend, auto)
            line = if (more.isEmpty()) single else bag.pick(listOf(state.cue, friend, reading.around.inHand, reading.around.subject), more + single)
        }
        return line
    }

    /** The same correction for the voice. The praise is only for a fault that is really gone. */
    fun spoken(state: DirectorState, reading: FrameReading, shot: ShotSpec, guide: PoseGuide?, friend: Boolean = false, auto: Boolean = true): Txt {
        if (state.instruct && guide != null && state.step != null) {
            before = null
            return bag.pick(state.step, START.getValue(state.step)) + guide.words(state.step)
        }
        val words = line(state, reading, friend, auto)
        val old = before
        before = state.cue
        // "Hold" is praise already.
        if (old == null || old == state.cue || state.cue == Cue.HOLD || old in allCues(reading, shot)) return words
        val praise = PRAISE[old.stage] ?: return words
        return bag.pick(old.stage!!, praise) + words
    }

    private fun more(cue: Cue, reading: FrameReading, friend: Boolean, auto: Boolean): List<Txt> {
        val subject = reading.around.subject
        return when {
            !subject.people || subject == Subject.CHILD -> emptyList()
            cue == Cue.HOLD && !auto -> TAKE_IT
            friend -> FRIEND[cue].orEmpty()
            cue == Cue.SMILE && reading.people().size > 1 -> TOGETHER
            reading.around.inHand && cue in IN_HAND -> IN_HAND.getValue(cue)
            else -> ALONE[cue].orEmpty()
        }
    }

    private operator fun Txt.plus(next: Txt) = Txt("${of(Language.ENGLISH)} ${next.of(Language.ENGLISH)}".trim(), "${of(Language.HINDI)} ${next.of(Language.HINDI)}".trim())

    companion object {
        /** Sometimes the coach says only the correction. */
        private val Nothing = Txt("", "")

        internal val START = mapOf(
            GuideStep.PLACE to listOf(
                Txt("Let's find your spot.", "पहले आपकी जगह चुनते हैं।"), Txt("First, the place.", "सबसे पहले जगह।"),
                Txt("Okay, let's build this photo.", "चलिए, यह फ़ोटो बनाते हैं।"), Nothing,
            ),
            GuideStep.BODY to listOf(
                Txt("Good. Now your body.", "अच्छा। अब शरीर।"), Txt("Nice start. Next part.", "अच्छी शुरुआत। अब आगे।"),
                Txt("That works. Now this.", "यह ठीक है। अब यह कीजिए।"), Nothing,
            ),
            GuideStep.HANDS to listOf(
                Txt("Now the hands. They change everything.", "अब हाथ। इनसे बहुत फ़र्क़ पड़ता है।"), Txt("Hands next.", "अब हाथों की बारी।"),
                Txt("Give your hands a job.", "हाथों को कुछ काम दीजिए।"), Nothing,
            ),
            GuideStep.FACE to listOf(
                Txt("Last part, your face.", "आख़िरी हिस्सा, आपका चेहरा।"), Txt("Almost there.", "बस होने वाला है।"),
                Txt("Now breathe out. This is the photo.", "अब साँस छोड़िए। यही फ़ोटो है।"), Nothing,
            ),
        )

        internal val PRAISE = mapOf(
            Stage.LIGHT to listOf(Txt("Good, the light works now.", "अच्छा, अब रोशनी ठीक है।"), Txt("Better light already.", "रोशनी पहले से बेहतर है।"), Txt("Yes, much better.", "हाँ, अब बहुत बेहतर।"), Nothing),
            Stage.POSITION to listOf(Txt("Good spot.", "जगह सही है।"), Txt("Right there.", "बस वहीं।"), Txt("That distance is good.", "यह दूरी सही है।"), Nothing),
            Stage.POSE to listOf(Txt("Nice, that looks natural.", "वाह, यह सहज दिखता है।"), Txt("That's it.", "हाँ, ऐसे ही।"), Txt("Good angle.", "यह ऐंगल अच्छा है।"), Nothing),
            Stage.EXPRESSION to listOf(Txt("There you are.", "हाँ, यह हुई बात।"), Txt("Lovely.", "बहुत प्यारा।"), Nothing),
        )

        private val TAKE_IT = listOf(
            Txt("This is it. Press the button", "यही पल है। बटन दबाइए"), Txt("Looks great. Take it", "बहुत अच्छा दिख रहा है। फ़ोटो लीजिए"),
            Txt("All good. Shoot when you like", "सब ठीक है। जब चाहें फ़ोटो लीजिए"),
        )

        private val ALONE = mapOf(
            Cue.FIND_FACE to listOf(
                Txt("I can't see you yet. Step in", "अभी आप नहीं दिख रहे। सामने आइए"), Txt("Ready when you are. Come into the picture", "मैं तैयार हूँ। फ़ोटो में आइए"),
                Txt("Your spot is free. Come in front of the camera", "आपकी जगह खाली है। कैमरे के सामने आइए"),
            ),
            Cue.ONE_PERSON to listOf(Txt("This one is a solo. Just you", "यह फ़ोटो अकेले की है। सिर्फ़ आप"), Txt("I see someone else. Ask them to step out", "कोई और भी दिख रहा है। उन्हें हटने को कहिए")),
            Cue.COME_CLOSER to listOf(
                Txt("Come in. I want to see your eyes", "पास आइए। आपकी आँखें दिखनी चाहिए"), Txt("One step to me. You look small in the frame", "एक कदम आगे। आप फ़्रेम में छोटे दिख रहे हैं"),
                Txt("Closer. The photo is about you, not the wall", "और पास। फ़ोटो आपकी है, दीवार की नहीं"), Txt("A bit nearer. Fill the frame", "थोड़ा और पास। फ़्रेम को भरिए"),
            ),
            Cue.STEP_BACK to listOf(
                Txt("Too close. Ease back a little", "बहुत पास हैं। थोड़ा पीछे हटिए"), Txt("Half a step back. Let the place show too", "आधा कदम पीछे। जगह भी दिखने दीजिए"),
                Txt("Give yourself some air. Move back a touch", "थोड़ी जगह छोड़िए। ज़रा पीछे जाइए"), Txt("I'm losing your shoulders. Go back a bit", "कंधे कट रहे हैं। थोड़ा पीछे जाइए"),
            ),
            Cue.CENTER to listOf(
                Txt("You drift to one side. Slide back to the middle", "आप एक तरफ़ जा रहे हैं। बीच में आइए"), Txt("Shift over a little. The middle is yours", "थोड़ा खिसकिए। बीच की जगह आपकी है"),
                Txt("Line up with the middle of the screen", "स्क्रीन के बीच में आ जाइए"),
            ),
            Cue.RAISE_CAMERA to listOf(
                Txt("Your head is near the top. Phone up a little", "सिर ऊपर के पास है। फ़ोन थोड़ा ऊपर"), Txt("Lift the phone a touch. Give your hair some space", "फ़ोन ज़रा उठाइए। बालों के ऊपर जगह छोड़िए"),
            ),
            Cue.LOWER_CAMERA to listOf(
                Txt("Too much empty space above. Phone down a little", "ऊपर बहुत जगह खाली है। फ़ोन थोड़ा नीचे"), Txt("Phone down a touch. Less space, more you", "फ़ोन ज़रा नीचे। ऊपर कम जगह, आप ज़्यादा"),
            ),
            Cue.LEVEL_SHOULDERS to listOf(
                Txt("Roll your shoulders back, then let them drop", "कंधे पीछे घुमाइए, फिर ढीले छोड़िए"), Txt("Shake it out. Then let go", "हाथ झटकिए। फिर ढीले छोड़िए"),
                Txt("One shoulder is up. Let it fall", "एक कंधा ऊपर है। उसे ढीला छोड़िए"),
            ),
            Cue.HANDS_DOWN to listOf(
                Txt("Your hand hides your face. Let it drop", "हाथ से चेहरा छिप रहा है। उसे नीचे कीजिए"), Txt("Hands off the face. We want to see you", "चेहरे से हाथ हटाइए। हमें आप दिखने चाहिए"),
            ),
            Cue.LEFT_ARM to listOf(Txt("Almost. Check your left arm in the small photo", "लगभग हो गया। बायाँ हाथ छोटी फ़ोटो में देखिए"), Txt("Left arm, small change. Copy the photo", "बायाँ हाथ, छोटा बदलाव। फ़ोटो जैसा कीजिए")),
            Cue.RIGHT_ARM to listOf(Txt("Almost. Check your right arm in the small photo", "लगभग हो गया। दायाँ हाथ छोटी फ़ोटो में देखिए"), Txt("Right arm, small change. Copy the photo", "दायाँ हाथ, छोटा बदलाव। फ़ोटो जैसा कीजिए")),
            Cue.LEVEL_HEAD to listOf(
                Txt("Your head tips to one side. Bring it back up", "सिर एक तरफ़ झुका है। सीधा कीजिए"), Txt("Grow tall, like a string pulls you up", "लंबे खड़े होइए, जैसे कोई डोर ऊपर खींच रही हो"),
            ),
            Cue.CHIN_DOWN to listOf(
                Txt("I see too much chin. Bring it down a touch", "ठुड्डी ऊपर है। ज़रा नीचे लाइए"), Txt("Forehead a little to the camera. Softer now", "माथा थोड़ा कैमरे की तरफ़। अब नरम"),
                Txt("Chin down, eyes up. That look is strong", "ठुड्डी नीचे, आँखें ऊपर। यह अंदाज़ दमदार है"),
            ),
            Cue.CHIN_UP to listOf(
                Txt("Lift your chin. Let the light reach your eyes", "ठुड्डी उठाइए। रोशनी आँखों तक आने दीजिए"), Txt("Eyes up from the floor. Chin with them", "नज़र ज़मीन से ऊपर। ठुड्डी भी साथ"),
            ),
            Cue.LOOK_AT_CAMERA to listOf(
                Txt("Eyes on the lens, not on the screen", "नज़र लेंस पर, स्क्रीन पर नहीं"), Txt("Look into the lens like it is a friend", "लेंस में ऐसे देखिए, जैसे कोई दोस्त हो"),
                Txt("Come back to me. Turn your face here", "इधर देखिए। चेहरा मेरी तरफ़ कीजिए"),
            ),
            Cue.TURN_SLIGHTLY to listOf(
                Txt("Straight on is flat. Turn your nose a little", "एकदम सामने सपाट लगता है। नाक थोड़ी घुमाइए"), Txt("Give me a small angle with your face", "चेहरे से हल्का सा ऐंगल दीजिए"),
            ),
            Cue.OPEN_EYES to listOf(
                Txt("I caught a blink. Eyes open", "पलक झपक गई। आँखें खोलिए"), Txt("Close your eyes, breathe in, now open them", "आँखें बंद, साँस लीजिए, अब खोलिए"),
            ),
            Cue.SMILE to listOf(
                Txt("Think of the last thing that made you laugh", "सोचिए, पिछली बार किस बात पर हँसे थे"), Txt("Breathe out, then let the smile come", "साँस छोड़िए, फिर मुस्कान आने दीजिए"),
                Txt("Smile with your eyes first", "पहले आँखों से मुस्कुराइए"), Txt("Picture a person you like at the door", "सोचिए, कोई अपना दरवाज़े पर खड़ा है"),
                Txt("Fake a big laugh. The real one comes after", "ज़ोर से झूठा हँसिए। असली हँसी उसके बाद आएगी"), Txt("Less posing, more you. Soften your face", "पोज़ कम, आप ज़्यादा। चेहरा ढीला छोड़िए"),
            ),
            Cue.HOLD to listOf(
                Txt("There it is. Stay right there", "यही है। बस वहीं रहिए"), Txt("Yes, this one. Don't move", "हाँ, यही वाला। हिलिए मत"),
                Txt("Love it. Keep it just like that", "बहुत अच्छे। बिल्कुल ऐसे ही रहिए"), Txt("Freeze. This looks great", "रुकिए। बहुत अच्छा दिख रहा है"),
                Txt("You have it. Hold that look", "हो गया। यही अंदाज़ रखिए"),
            ),
        )

        /** The phone is in the hand of the user, so "step back" has no meaning. */
        private val IN_HAND = mapOf(
            Cue.COME_CLOSER to listOf(Txt("Bend your elbow a little", "कोहनी थोड़ी मोड़िए"), Txt("Phone nearer. I want to see your eyes", "फ़ोन पास लाइए। आँखें दिखनी चाहिए")),
            Cue.STEP_BACK to listOf(Txt("Stretch your arm a bit more", "हाथ थोड़ा और बढ़ाइए"), Txt("Too close. Give your face some space", "बहुत पास है। चेहरे के आसपास जगह छोड़िए")),
            Cue.CENTER to listOf(Txt("Turn the phone until you are in the middle", "फ़ोन घुमाइए, ताकि आप बीच में आएँ")),
        )

        private val TOGETHER = listOf(
            Txt("Look at each other first, then at the camera", "पहले एक-दूसरे को देखिए, फिर कैमरे को"), Txt("On three, everyone shout your favorite food", "तीन पर सब अपना पसंदीदा खाना ज़ोर से बोलिए"),
            Txt("The first one to laugh pays for coffee", "जो पहले हँसेगा, कॉफ़ी वही पिलाएगा"),
        )

        private val FRIEND = mapOf(
            Cue.COME_CLOSER to listOf(Txt("Walk in. Their eyes should be easy to see", "पास जाइए। आँखें साफ़ दिखनी चाहिए"), Txt("They look small. Two steps closer", "वे छोटे दिख रहे हैं। दो कदम पास जाइए")),
            Cue.STEP_BACK to listOf(Txt("Too close. Give them some space", "बहुत पास हैं। थोड़ी जगह छोड़िए"), Txt("Go back a little. Show the place too", "थोड़ा पीछे जाइए। जगह भी दिखाइए")),
            Cue.CENTER to listOf(Txt("They drift to one side. Follow them", "वे एक तरफ़ जा रहे हैं। फ़ोन साथ घुमाइए")),
            Cue.SMILE to listOf(Txt("Make them laugh. Tell a bad joke", "उन्हें हँसाइए। कोई बेकार चुटकुला सुनाइए"), Txt("Ask about their best trip ever", "उनसे सबसे अच्छी यात्रा के बारे में पूछिए")),
            Cue.HOLD to listOf(Txt("That's the one. Keep the phone steady", "यही वाला। फ़ोन स्थिर रखिए"), Txt("Beautiful. Don't move the phone", "बहुत सुंदर। फ़ोन मत हिलाइए")),
        )

        internal val all: List<Txt> get() = TAKE_IT + TOGETHER + (ALONE.values + IN_HAND.values + FRIEND.values).flatten()
        internal fun poolSize(cue: Cue) = ALONE[cue].orEmpty().size
    }
}
