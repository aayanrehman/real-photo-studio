package com.aayanrehman.realphotostudio.shoot

import android.graphics.Bitmap
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.aayanrehman.realphotostudio.director.ArmPose
import com.aayanrehman.realphotostudio.director.BodyReading
import com.aayanrehman.realphotostudio.director.FaceReading
import com.aayanrehman.realphotostudio.director.ShotSpec
import com.aayanrehman.realphotostudio.director.Subject
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import kotlin.math.abs
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/** The id of a pose of the user starts with this. The photo files use it too. */
const val MY_POSE = "mine-"

/** A pose that the user added from a picture. [solid] is false when the outline has no 3D shape yet. */
data class MyPose(val name: String, val people: Int, val spec: ShotSpec, val picture: File, val outline: File, val solid: Boolean = true) {
    val id: String get() = spec.id
    val shot = Shot(spec, Txt(name, name), Txt("Match the small picture.", "छोटी तस्वीर जैसा कीजिए।"), null)
}

/** What the guide checks for a new pose. [faces] has the largest face first. */
fun poseSpec(id: String, faces: List<FaceReading>, body: BodyReading?): ShotSpec {
    val face = faces.first()
    if (faces.size == 1) {
        val pitch = face.pitch.coerceIn(-30f, 30f)
        return copyShot(face, body).spec.copy(id = id, pitch = pitch - 12f..pitch + 12f, handsNearFace = body?.handNear(face) == true)
    }
    val row = faces.sortedBy { it.centerX }
    val gap = row.zipWithNext { a, b -> (b.centerX - b.width / 2 - a.centerX - a.width / 2) / maxOf(a.width, b.width) }.max()
    val middle = faces.map { it.centerY }.average().toFloat()
    val usualGap = if (faces.size == 2) 0.7f else 1.3f
    return ShotSpec(
        id, face.height * 0.7f..(face.height * 1.35f).coerceAtMost(0.7f), (middle - 0.12f).coerceAtLeast(0f)..(middle + 0.12f).coerceAtMost(1f),
        0f..(faces.maxOf { abs(it.yaw) } + 12f).coerceAtLeast(28f), wantsSmile = faces.count { (it.smile ?: 0f) > 0.6f } * 2 > faces.size,
        subject = if (faces.size == 2) Subject.COUPLE else Subject.GROUP, spacing = (gap * 1.4f).takeIf { it > usualGap },
    )
}

/** The poses of the user. Each pose has three files in private app storage. They stay on this phone. */
class PoseBook(private val folder: File) {
    /** The newest pose is first. */
    var poses by mutableStateOf(emptyList<MyPose>())
        private set

    init {
        folder.mkdirs()
        reload()
    }

    private fun reload() {
        poses = folder.listFiles { file -> file.extension == "json" }.orEmpty().sortedByDescending { it.nameWithoutExtension.removePrefix(MY_POSE).toLongOrNull() ?: 0 }.mapNotNull(::read)
    }

    fun find(id: String?): MyPose? = poses.find { it.id == id }

    /** Call this off the main thread. The small file comes last, so a pose is complete or it does not exist. */
    fun add(name: String, faces: List<FaceReading>, body: BodyReading?, picture: Bitmap, outline: Bitmap, solid: Boolean = true): String {
        var time = System.currentTimeMillis()
        while (file(MY_POSE + time, "json").exists()) time++
        val id = MY_POSE + time
        save(picture, file(id, "jpg"), Bitmap.CompressFormat.JPEG)
        save(outline, file(id, "png"), Bitmap.CompressFormat.PNG)
        write(id, name, faces.size, poseSpec(id, faces, body), solid)
        reload()
        return id
    }

    private fun save(bitmap: Bitmap, to: File, format: Bitmap.CompressFormat) = to.outputStream().use {
        if (!bitmap.compress(format, 90, it)) throw IOException("Cannot write the pose")
    }

    fun rename(pose: MyPose, name: String) {
        write(pose.id, name, pose.people, pose.spec, pose.solid)
        reload()
    }

    /** Gives an old pose its 3D shape. Call this off the main thread. */
    fun redraw(id: String, outline: Bitmap) {
        // The user can rename or delete the pose during the work.
        val pose = find(id) ?: return
        val new = File(folder, "$id.new")
        save(outline, new, Bitmap.CompressFormat.PNG)
        Files.move(new.toPath(), pose.outline.toPath(), StandardCopyOption.REPLACE_EXISTING)
        write(id, pose.name, pose.people, pose.spec, true)
        reload()
    }

    fun delete(pose: MyPose) {
        listOf("json", "png", "jpg").forEach { file(pose.id, it).delete() }
        reload()
    }

    private fun file(id: String, type: String) = File(folder, "$id.$type")

    private fun write(id: String, name: String, people: Int, spec: ShotSpec, solid: Boolean) {
        fun ClosedFloatingPointRange<Float>.list() = JSONArray(listOf(start.toDouble(), endInclusive.toDouble()))
        val text = JSONObject()
            .put("name", name).put("solid", solid).put("people", people).put("height", spec.faceHeight.list()).put("y", spec.faceCenterY.list())
            .put("turn", spec.turn.list()).put("pitch", spec.pitch.list()).put("smile", spec.wantsSmile).put("full", spec.fullBody).put("hands", spec.handsNearFace)
            .putOpt("spacing", spec.spacing?.toDouble())
            .putOpt("arms", spec.pose?.run { JSONArray(listOf(leftUpper, leftLower, rightUpper, rightLower).map { it?.toDouble() ?: JSONObject.NULL }) })
        // A new name must not damage the pose when the phone stops now.
        val new = File(folder, "$id.new")
        new.writeText(text.toString())
        Files.move(new.toPath(), file(id, "json").toPath(), StandardCopyOption.REPLACE_EXISTING)
    }

    private fun read(file: File): MyPose? = try {
        val id = file.nameWithoutExtension
        val data = JSONObject(file.readText())
        fun range(key: String) = data.getJSONArray(key).let { it.getDouble(0).toFloat()..it.getDouble(1).toFloat() }
        val people = data.getInt("people")
        val arms = data.optJSONArray("arms")?.let { list ->
            fun arm(index: Int) = if (list.isNull(index)) null else list.getDouble(index).toFloat()
            ArmPose(arm(0), arm(1), arm(2), arm(3))
        }
        val spec = ShotSpec(
            id, range("height"), range("y"), range("turn"), data.getBoolean("smile"), fullBody = data.getBoolean("full"), pose = arms, pitch = range("pitch"),
            handsNearFace = data.getBoolean("hands"), subject = when (people) { 1 -> Subject.PERSON; 2 -> Subject.COUPLE; else -> Subject.GROUP },
            spacing = if (data.has("spacing")) data.getDouble("spacing").toFloat() else null,
        )
        MyPose(data.getString("name"), people, spec, file(id, "jpg"), file(id, "png"), data.optBoolean("solid")).takeIf { it.picture.exists() && it.outline.exists() }
    } catch (_: JSONException) {
        null // One bad file must not hide the other poses.
    } catch (_: IOException) {
        null
    }
}
