package com.aayanrehman.realphotostudio.director

import com.aayanrehman.realphotostudio.shoot.PoseGuide
import com.aayanrehman.realphotostudio.shoot.Txt

/** The kind of place that a pose needs. [things] are what the camera can see there. */
enum class Scene(val title: Txt, private val found: Txt, private val missing: Txt, val outside: Boolean?, vararg val things: Thing) {
    WINDOW(Txt("Window light", "खिड़की की रोशनी"), Txt("Good light from the side", "बगल से अच्छी रोशनी"), Txt("Find a window first", "पहले एक खिड़की ढूँढिए"), false),
    PLAIN_WALL(Txt("Plain wall", "सादी दीवार"), Txt("The background is plain", "पीछे सादी जगह है"), Txt("Find a plain wall first", "पहले सादी दीवार ढूँढिए"), null),
    SEAT(Txt("Chair", "कुर्सी"), Txt("I saw a seat here", "यहाँ बैठने की जगह दिखी"), Txt("Bring a chair", "एक कुर्सी लाइए"), null, Thing.CHAIR, Thing.COUCH),
    TABLE(Txt("Table", "मेज़"), Txt("I saw seats or food here", "यहाँ सीट या खाना दिखा"), Txt("Find a table first", "पहले एक मेज़ ढूँढिए"), null, Thing.CHAIR, Thing.COUCH, Thing.MEAL),
    STAIRS(Txt("Stairs", "सीढ़ियाँ"), Txt("I saw stairs here", "यहाँ सीढ़ियाँ दिखीं"), Txt("Find stairs first", "पहले सीढ़ियाँ ढूँढिए"), null, Thing.STAIRS),
    GREEN(Txt("Garden", "बगीचा"), Txt("I saw plants here", "यहाँ पौधे दिखे"), Txt("Find plants or trees first", "पहले पौधे या पेड़ ढूँढिए"), true, Thing.GARDEN, Thing.PLANTS),
    OLD_WALL(Txt("Old wall", "पुरानी दीवार"), Txt("I saw a good old wall here", "यहाँ अच्छी पुरानी दीवार दिखी"), Txt("Find a brick or stone wall first", "पहले ईंट या पत्थर की दीवार ढूँढिए"), null, Thing.BRICKS, Thing.MONUMENT),
    OPEN(Txt("Open space", "खुली जगह"), Txt("There is open space here", "यहाँ खुली जगह है"), Txt("Go to an open place first", "पहले खुली जगह जाइए"), true),
    LIGHTS(Txt("Evening lights", "शाम की रोशनी"), Txt("The light is low. That is good for this", "रोशनी कम है। इसके लिए यही अच्छा है"), Txt("Do this one in the evening", "इसे शाम को कीजिए"), null, Thing.LAMP, Thing.NEON),
    STREET(Txt("Street", "सड़क"), Txt("This is a good street view", "यहाँ सड़क अच्छी दिखती है"), Txt("Go out to a street first", "पहले बाहर सड़क पर जाइए"), true, Thing.STREET, Thing.SKYLINE, Thing.BRICKS),
    ANY(Txt("Any place", "कोई भी जगह"), Txt("The best light is here", "सबसे अच्छी रोशनी यहाँ है"), Txt("Works in any place", "कहीं भी हो सकता है"), null);

    fun reason(seen: Boolean) = if (seen) found else missing

    /** True when this pose is possible with the camera in direction [index]. */
    fun fits(plan: RoomPlan, index: Int): Boolean {
        val look = plan.looks[index] ?: return false
        val mess = look.things.any { it.type == ThingType.MESS }
        return when (this) {
            // The window is at the side of the person: a quarter turn from the camera.
            WINDOW -> !plan.late && !plan.outside && plan.light != null && Math.floorMod(plan.light - index, plan.looks.size) in setOf(3, 4, 8, 9)
            PLAIN_WALL -> !mess && look.blown < 0.1f && (look.busy < 0.15f || (Thing.WALL in look.things && look.busy < 0.3f))
            OPEN -> plan.outside && !mess
            LIGHTS -> plan.late || look.level < DARK_ROOM
            ANY -> index == plan.best
            // Bricks in a room are not a street.
            STREET -> plan.outside && things.any { it in look.things }
            else -> things.any { it in look.things }
        }
    }
}

/** A pose for this place. */
data class Suggestion(
    val guide: PoseGuide,
    /** The direction for the camera. Null: the app did not see the correct place. */
    val direction: Int?,
    val reason: Txt,
)

/**
 * Puts the poses in order for this place. A pose whose place the camera saw comes first, with the direction to it.
 * The rules are fixed, so the same place always gives the same answer.
 */
fun suggest(guides: List<PoseGuide>, plan: RoomPlan?, late: Boolean): List<Suggestion> {
    val rated = guides.map { guide ->
        val scene = guide.scene
        val direction = plan?.looks?.indices?.filter { scene.fits(plan, it) }?.maxByOrNull { plan.scores[it] ?: 0 }
        var points = when {
            plan == null -> 0f
            direction == null -> 0f
            scene == Scene.ANY -> 45f
            // Stairs or a view are special. Use them when they are here.
            scene.things.isNotEmpty() -> 90f
            else -> 70f
        }
        // A pose that has its place here is always before a pose that does not.
        if (direction != null) points += 100f + (plan.scores[direction] ?: 0) * 0.3f
        if (plan != null && direction == null && scene.outside != null && scene.outside != plan.outside) points -= 20f
        if (late && (scene == Scene.WINDOW || scene == Scene.GREEN)) points -= 40f
        if (scene == Scene.LIGHTS) points += if (late) 25f else -30f
        Suggestion(guide, direction, scene.reason(direction != null)) to points
    }.toMutableList()
    // Different places come one after the other, so that the first poses are not all the same.
    val used = mutableMapOf<Scene, Int>()
    return List(rated.size) {
        val next = rated.maxBy { (it, points) -> points - (used[it.guide.scene] ?: 0).coerceAtMost(3) * 30f }
        rated -= next
        used.merge(next.first.guide.scene, 1, Int::plus)
        next.first
    }
}

/** What the scan knows already. The panel shows it while the user turns, so each value must be a real result. */
data class RoomFound(
    /** One direction has clearly more light. */
    val light: Boolean = false,
    /** One direction has a plain background. */
    val background: Boolean = false,
    val things: Int = 0,
    /** The poses that have their own place here. */
    val poses: Int = 0,
)

fun RoomScan.found(guides: List<PoseGuide>, late: Boolean): RoomFound {
    val plan = (if (enough) plan(null, late) else null) ?: return RoomFound()
    val directions = plan.looks.indices
    return RoomFound(
        light = plan.light != null,
        background = directions.any { Scene.PLAIN_WALL.fits(plan, it) },
        things = plan.looks.filterNotNull().flatMap { it.things }.toSet().size,
        // A pose that is possible in any place is not a result of the scan.
        poses = guides.count { guide -> guide.scene != Scene.ANY && directions.any { guide.scene.fits(plan, it) } },
    )
}
