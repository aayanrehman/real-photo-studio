package com.aayanrehman.realphotostudio.shoot

import androidx.annotation.DrawableRes
import com.aayanrehman.realphotostudio.R

enum class IdeaKind(val title: Txt) {
    POSE(Txt("Poses", "पोज़")),
    OUTFIT(Txt("Outfits", "कपड़े")),
    LIGHT(Txt("Light", "रोशनी")),
    PLACE(Txt("Places", "जगह")),
    EXPRESSION(Txt("Expression", "भाव")),
}

/** A suggestion. "Try it" opens the camera with [shot]. */
data class Idea(
    val id: String,
    val kind: IdeaKind,
    val title: Txt,
    /** One short instruction, for the quick suggestion in the camera. */
    val quick: Txt,
    val steps: List<Txt>,
    val shot: Shot,
    @DrawableRes val example: Int? = null,
    /** Hours of the day (0 to 23) when this idea works best. */
    val hours: IntRange = 0..23,
)

val IDEAS = listOf(
    Idea(
        "turn", IdeaKind.POSE, Txt("Turn your shoulders", "कंधे थोड़े घुमाइए"),
        Txt("Turn your shoulders, keep your face to the camera", "कंधे घुमाइए, चेहरा कैमरे की तरफ़"),
        listOf(
            Txt("Stand at a small angle to the camera.", "कैमरे से थोड़ा तिरछा खड़े होइए।"),
            Txt("Turn only your face back to the camera.", "सिर्फ़ चेहरा कैमरे की तरफ़ लाइए।"),
            Txt("Put your weight on the back foot.", "वज़न पिछले पैर पर रखिए।"),
        ),
        Shots.formal, R.drawable.b_formal,
    ),
    Idea(
        "laugh-away", IdeaKind.POSE, Txt("Laugh and look away", "हँसते हुए दूर देखिए"),
        Txt("Look past the camera and laugh", "कैमरे से दूर देखकर हँसिए"),
        listOf(
            Txt("Look at a point beside the camera.", "कैमरे के बगल में किसी जगह देखिए।"),
            Txt("Think of a funny moment.", "कोई मज़ेदार बात सोचिए।"),
            Txt("Let the app take the photo while you laugh.", "हँसते समय ऐप को फ़ोटो लेने दीजिए।"),
        ),
        Shots.candid, R.drawable.a_candid,
    ),
    Idea(
        "hands-busy", IdeaKind.POSE, Txt("Give your hands a job", "हाथों को काम दीजिए"),
        Txt("Hold a cup or a book", "कप या किताब पकड़िए"),
        listOf(
            Txt("Hold a cup, a book or your bag.", "कप, किताब या बैग पकड़िए।"),
            Txt("Keep your elbows away from your body.", "कोहनियाँ शरीर से थोड़ी दूर रखिए।"),
            Txt("Relax your fingers.", "उँगलियाँ ढीली रखिए।"),
        ),
        Shots.casual, R.drawable.a_casual,
    ),
    Idea(
        "stand-tall", IdeaKind.POSE, Txt("Stand tall for full length", "फ़ुल लेंथ में सीधे खड़े होइए"),
        Txt("One foot a little forward", "एक पैर थोड़ा आगे"),
        listOf(
            Txt("Put the phone at waist height.", "फ़ोन कमर की ऊँचाई पर रखिए।"),
            Txt("Put one foot a little forward.", "एक पैर थोड़ा आगे रखिए।"),
            Txt("Pull your shoulders back and down.", "कंधे पीछे और नीचे रखिए।"),
        ),
        Shots.full, R.drawable.a_full,
    ),
    Idea(
        "chin", IdeaKind.POSE, Txt("Chin forward and down", "ठुड्डी आगे और नीचे"),
        Txt("Push your chin forward, then down a little", "ठुड्डी आगे, फिर थोड़ी नीचे"),
        listOf(
            Txt("Push your chin forward a little.", "ठुड्डी थोड़ी आगे कीजिए।"),
            Txt("Then lower it a little.", "फिर थोड़ी नीचे कीजिए।"),
            Txt("This gives a clear jaw line.", "इससे चेहरे की बनावट साफ़ दिखती है।"),
        ),
        Shots.headshot, R.drawable.b_portrait,
    ),
    Idea(
        "plain-color", IdeaKind.OUTFIT, Txt("Wear one plain color", "एक सादा रंग पहनिए"),
        Txt("Plain colors work better than checks", "चेक से बेहतर सादा रंग"),
        listOf(
            Txt("Choose teal, maroon, navy or olive.", "फ़िरोज़ी, मैरून, नेवी या ऑलिव चुनिए।"),
            Txt("Do not wear small checks or stripes.", "छोटे चेक या धारियाँ मत पहनिए।"),
            Txt("Choose a color that is different from the wall.", "दीवार से अलग रंग चुनिए।"),
        ),
        Shots.portrait, R.drawable.a_portrait,
    ),
    Idea(
        "saree", IdeaKind.OUTFIT, Txt("Saree, full length", "साड़ी, फ़ुल लेंथ"),
        Txt("Show the full drape and border", "पूरी साड़ी और बॉर्डर दिखाइए"),
        listOf(
            Txt("Iron the saree and pin the pleats.", "साड़ी प्रेस कीजिए और प्लीट्स पिन कीजिए।"),
            Txt("Let the pallu fall straight.", "पल्लू सीधा गिरने दीजिए।"),
            Txt("Wear one main piece of jewelry.", "एक ही मुख्य गहना पहनिए।"),
        ),
        Shots.traditional, R.drawable.a_full,
    ),
    Idea(
        "kurta", IdeaKind.OUTFIT, Txt("Kurta with a jacket", "कुर्ता और जैकेट"),
        Txt("Light kurta, jacket with a pattern", "हल्का कुर्ता, डिज़ाइन वाली जैकेट"),
        listOf(
            Txt("Wear a light, plain kurta.", "हल्के रंग का सादा कुर्ता पहनिए।"),
            Txt("Add a Nehru jacket in a second color.", "दूसरे रंग की नेहरू जैकेट पहनिए।"),
            Txt("Clean your shoes. They are in the photo.", "जूते साफ़ कीजिए। वे फ़ोटो में दिखेंगे।"),
        ),
        Shots.traditional, R.drawable.b_full,
    ),
    Idea(
        "blazer", IdeaKind.OUTFIT, Txt("Blazer that fits", "सही फ़िटिंग का ब्लेज़र"),
        Txt("Button the blazer and pull it straight", "बटन लगाइए और ब्लेज़र सीधा कीजिए"),
        listOf(
            Txt("Wear navy, gray or charcoal.", "नेवी, ग्रे या चारकोल पहनिए।"),
            Txt("Close the top button.", "ऊपर का बटन लगाइए।"),
            Txt("Pull the back down before the photo.", "फ़ोटो से पहले पीछे से नीचे खींचिए।"),
        ),
        Shots.formal, R.drawable.a_formal,
    ),
    Idea(
        "window", IdeaKind.LIGHT, Txt("Soft window light", "खिड़की की नरम रोशनी"),
        Txt("Face a window. Switch the lamps off", "खिड़की की तरफ़ मुँह। लाइट बंद"),
        listOf(
            Txt("Stand one step from a window.", "खिड़की से एक क़दम दूर खड़े होइए।"),
            Txt("Turn your face to the light.", "चेहरा रोशनी की तरफ़ कीजिए।"),
            Txt("Switch off the lamps in the room.", "कमरे की लाइटें बंद कीजिए।"),
        ),
        Shots.portrait, R.drawable.a_portrait, hours = 8..16,
    ),
    Idea(
        "golden", IdeaKind.LIGHT, Txt("Golden evening light", "शाम की सुनहरी रोशनी"),
        Txt("Go outside now. The light is warm", "अभी बाहर जाइए। रोशनी सुनहरी है"),
        listOf(
            Txt("Go out in the last hour before sunset.", "सूर्यास्त से एक घंटा पहले बाहर जाइए।"),
            Txt("Keep the sun to one side of you.", "सूरज को अपने एक तरफ़ रखिए।"),
            Txt("Be quick. The light changes in minutes.", "जल्दी कीजिए। रोशनी जल्दी बदलती है।"),
        ),
        Shots.candid, hours = 16..18,
    ),
    Idea(
        "shade", IdeaKind.LIGHT, Txt("Open shade at noon", "दोपहर में छाँव"),
        Txt("Stay out of the direct sun", "सीधी धूप से बचिए"),
        listOf(
            Txt("Stand under a roof or a tree.", "छत या पेड़ के नीचे खड़े होइए।"),
            Txt("Face the bright open side.", "रोशन खुली तरफ़ मुँह कीजिए।"),
            Txt("Look for shadows under your eyes. Move until they go.", "आँखों के नीचे छाया हो तो जगह बदलिए।"),
        ),
        Shots.casual, hours = 11..15,
    ),
    Idea(
        "lamp", IdeaKind.LIGHT, Txt("Good light at night", "रात में अच्छी रोशनी"),
        Txt("Bounce a lamp off a white wall", "लैंप की रोशनी सफ़ेद दीवार पर डालिए"),
        listOf(
            Txt("Point a lamp at a white wall.", "लैंप को सफ़ेद दीवार की तरफ़ कीजिए।"),
            Txt("Face that wall.", "उस दीवार की तरफ़ मुँह कीजिए।"),
            Txt("Switch off the ceiling light.", "छत की लाइट बंद कीजिए।"),
        ),
        Shots.portrait, hours = 18..23,
    ),
    Idea(
        "plain-wall", IdeaKind.PLACE, Txt("Plain wall at home", "घर की सादी दीवार"),
        Txt("Stand two steps from the wall", "दीवार से दो क़दम आगे"),
        listOf(
            Txt("Find a wall with no pictures or switches.", "बिना तस्वीर या स्विच वाली दीवार चुनिए।"),
            Txt("Stand two steps in front of it.", "उससे दो क़दम आगे खड़े होइए।"),
            Txt("This removes your shadow from the wall.", "इससे दीवार पर छाया नहीं पड़ती।"),
        ),
        Shots.formal, R.drawable.a_formal,
    ),
    Idea(
        "balcony", IdeaKind.PLACE, Txt("Balcony with plants", "पौधों वाली बालकनी"),
        Txt("Keep the plants behind you", "पौधे अपने पीछे रखिए"),
        listOf(
            Txt("Put plants behind you, not beside your face.", "पौधे पीछे रखिए, चेहरे के बगल में नहीं।"),
            Txt("Remove clothes and buckets from the frame.", "कपड़े और बाल्टी हटाइए।"),
            Txt("Face the open sky.", "खुले आसमान की तरफ़ मुँह कीजिए।"),
        ),
        Shots.candid, R.drawable.a_candid, hours = 7..18,
    ),
    Idea(
        "arches", IdeaKind.PLACE, Txt("Arches and corridors", "मेहराब और गलियारे"),
        Txt("Stand in the middle of the arch", "मेहराब के बीच में खड़े होइए"),
        listOf(
            Txt("Stand in the center of the corridor.", "गलियारे के बीच में खड़े होइए।"),
            Txt("Keep the phone level.", "फ़ोन सीधा रखिए।"),
            Txt("Leave space above your head.", "सिर के ऊपर जगह छोड़िए।"),
        ),
        Shots.traditional, R.drawable.b_full, hours = 7..18,
    ),
    Idea(
        "cafe", IdeaKind.PLACE, Txt("Window seat in a cafe", "कैफ़े में खिड़की वाली सीट"),
        Txt("Sit next to the window", "खिड़की के पास बैठिए"),
        listOf(
            Txt("Choose a seat next to a window.", "खिड़की के पास की सीट चुनिए।"),
            Txt("Clear the table in front of you.", "सामने की मेज़ साफ़ कीजिए।"),
            Txt("Lean forward a little.", "थोड़ा आगे झुकिए।"),
        ),
        Shots.casual, R.drawable.a_casual, hours = 9..17,
    ),
    Idea(
        "real-smile", IdeaKind.EXPRESSION, Txt("A real smile", "असली मुस्कान"),
        Txt("Breathe out, then smile with your eyes", "साँस छोड़िए, फिर आँखों से मुस्कुराइए"),
        listOf(
            Txt("Close your eyes and breathe out.", "आँखें बंद करके साँस छोड़िए।"),
            Txt("Open them and think of a person you love.", "खोलिए और किसी अपने को याद कीजिए।"),
            Txt("Let the smile start in your eyes.", "मुस्कान आँखों से शुरू होने दीजिए।"),
        ),
        Shots.portrait, R.drawable.a_portrait,
    ),
    Idea(
        "calm", IdeaKind.EXPRESSION, Txt("Calm and confident", "शांत और आत्मविश्वासी"),
        Txt("Relax your mouth and forehead", "होंठ और माथा ढीला रखिए"),
        listOf(
            Txt("Relax your forehead and jaw.", "माथा और जबड़ा ढीला रखिए।"),
            Txt("Close your mouth softly.", "होंठ धीरे से बंद कीजिए।"),
            Txt("Look into the lens, not at the screen.", "स्क्रीन नहीं, लेंस में देखिए।"),
        ),
        Shots.headshot, R.drawable.b_formal,
    ),
)

/**
 * Picks ideas for this moment. Ideas for a part of the day come first, because they do not work later.
 * [turn] moves through the list, so that "another idea" always shows a new one.
 */
fun quickIdeas(hour: Int, shot: Shot? = null, count: Int = 3, turn: Int = 0): List<Idea> {
    val ranked = IDEAS
        .filter { hour in it.hours }
        .sortedWith(compareBy({ shot != null && it.shot.id != shot.id }, { it.hours == 0..23 }))
    return List(minOf(count, ranked.size)) { ranked[(turn + it) % ranked.size] }
}
