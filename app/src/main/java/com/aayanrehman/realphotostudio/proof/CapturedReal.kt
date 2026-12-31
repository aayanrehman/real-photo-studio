package com.aayanrehman.realphotostudio.proof

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import androidx.exifinterface.media.ExifInterface
import com.aayanrehman.realphotostudio.camera.LIGHT_NOTE
import com.aayanrehman.realphotostudio.shoot.Crop
import com.aayanrehman.realphotostudio.shoot.Edits
import java.io.File
import java.io.IOException
import java.security.GeneralSecurityException
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import java.security.spec.ECGenParameterSpec
import kotlin.math.abs
import org.contentauth.c2pa.Builder
import org.contentauth.c2pa.BuilderIntent
import org.contentauth.c2pa.C2PAError
import org.contentauth.c2pa.FileStream
import org.contentauth.c2pa.KeyStoreSigner
import org.contentauth.c2pa.Reader
import org.contentauth.c2pa.SigningAlgorithm
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/** The public page that checks a photo. */
const val VERIFY_PAGE = "https://aayanrehman.github.io/real-photo-studio/verify/"

/** How the camera made the photo. The words are from the C2PA standard. */
enum class Source(val id: String) {
    CAPTURE("digitalCapture"),
    /** The phone joined many photos into one, as for the moon. */
    JOINED("computationalCapture"),
}

/** Small changes of light, color and crop keep the proof. Text, stickers, styles, a new background and strong looks remove it. */
val Edits.honest: Boolean
    get() = layers.isEmpty() && !slow && !mirror && vignette == 0f && abs(brightness) <= 0.4f && abs(contrast) <= 0.4f && abs(warmth) <= 0.3f && abs(color) <= 0.3f

/** What the signature says about the photo. With [edits], the photo comes from an older signed photo. */
fun manifest(app: String, version: String, source: Source, edits: Edits? = null, /** The app set the light and the color of the photo. */ lit: Boolean = false): String {
    val actions = JSONArray()
    fun add(name: String) = JSONObject().put("action", name).also(actions::put)
    if (edits == null) {
        add("c2pa.created").put("digitalSourceType", "http://cv.iptc.org/newscodes/digitalsourcetype/${source.id}")
        // A person who checks the photo can see that the app changed the light.
        if (lit) add("c2pa.color_adjustments")
    } else {
        if (edits.brightness != 0f || edits.contrast != 0f || edits.warmth != 0f || edits.color != 0f) add("c2pa.color_adjustments")
        if (edits.crop != Crop.ORIGINAL) add("c2pa.cropped")
        if (edits.quarterTurns != 0 || edits.straighten != 0f) add("c2pa.orientation")
    }
    return JSONObject()
        .put("claim_generator_info", JSONArray().put(JSONObject().put("name", app).put("version", version)))
        .put("title", "Photo")
        .put("assertions", JSONArray().put(JSONObject().put("label", "c2pa.actions.v2").put("data", JSONObject().put("actions", actions))))
        .toString()
}

fun parentJson(): String = JSONObject().put("title", "Original photo").put("relationship", "parentOf").toString()

/**
 * Reads the [report] of the C2PA library. True only when the phone with the certificate [serial] signed the photo,
 * nobody changed it later, and all its versions came from a camera. AI tools also sign their pictures, so a
 * signature alone is not enough.
 */
fun isCapturedReal(report: String, serial: String): Boolean = try {
    val store = JSONObject(report)
    val manifests = store.getJSONObject("manifests")
    val signer = manifests.getJSONObject(store.getString("active_manifest")).getJSONObject("signature_info").optString("cert_serial_number")
    // No program trusts the certificate of this phone yet. All other problems are real.
    val clean = store.optString("validation_state") != "Invalid" &&
        store.optJSONArray("validation_status").objects().all { it.optString("code") == "signingCredential.untrusted" }
    val sources = manifests.keys().asSequence().map(manifests::getJSONObject)
        .flatMap { it.optJSONArray("assertions").objects() }
        .filter { it.optString("label").startsWith("c2pa.actions") }
        .flatMap { it.optJSONObject("data")?.optJSONArray("actions").objects() }
        .map { it.optString("digitalSourceType").substringAfterLast('/') }
        .filter { it.isNotEmpty() }.toList()
    clean && signer == serial && sources.isNotEmpty() && sources.all { found -> Source.entries.any { it.id == found } }
} catch (_: JSONException) {
    false
}

private fun JSONArray?.objects(): List<JSONObject> = if (this == null) emptyList() else (0 until length()).mapNotNull(::optJSONObject)

/** A quick look: true when the file holds C2PA data from any program. [CapturedReal.owns] does the real check. */
fun hasProof(photo: File): Boolean {
    val mark = "c2pa".toByteArray()
    val bytes = photo.inputStream().use { input ->
        val buffer = ByteArray(256 * 1024)
        var size = 0
        while (size < buffer.size) {
            val count = input.read(buffer, size, buffer.size - size)
            if (count < 0) break
            size += count
        }
        buffer.copyOf(size)
    }
    return (0..bytes.size - mark.size).any { at -> mark.indices.all { bytes[at + it] == mark[it] } }
}

/** Signs photos with a key that stays in the secure hardware of this phone. */
class CapturedReal(private val context: Context) {
    private val certificates = File(context.filesDir, "certificate.pem")

    /**
     * Signs [photo] in its place. Returns false when the phone cannot sign: the photo then stays without proof.
     * [original] is the signed photo before an edit. Call this off the main thread.
     */
    fun sign(photo: File, source: Source = Source.CAPTURE, original: File? = null, edits: Edits? = null): Boolean {
        val signed = File(photo.parentFile, "${photo.name}.signed")
        return try {
            val app = context.applicationInfo.loadLabel(context.packageManager).toString()
            val version = context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()
            val lit = ExifInterface(photo).getAttribute(ExifInterface.TAG_USER_COMMENT)?.startsWith(LIGHT_NOTE) == true
            KeyStoreSigner.createSigner(SigningAlgorithm.ES256, chain(), KEY).use { signer ->
                Builder.fromJson(manifest(app, version, source, edits, lit)).use { builder ->
                    // The library adds the "opened" step and the link to the original.
                    if (original != null) builder.setIntent(BuilderIntent.Edit)
                    if (original != null) FileStream(original, FileStream.Mode.READ).use { builder.addIngredient(parentJson(), TYPE, it) }
                    FileStream(photo, FileStream.Mode.READ).use { from ->
                        FileStream(signed, FileStream.Mode.READ_WRITE).use { to -> builder.sign(TYPE, from, to, signer) }
                    }
                }
            }
            // The user can delete the photo during this work. Do not bring it back.
            signed.length() > 0 && photo.exists() && signed.renameTo(photo)
        } catch (_: C2PAError) {
            false
        } catch (_: GeneralSecurityException) {
            false
        } catch (_: IOException) {
            false
        } catch (_: LinkageError) {
            false // The library does not support this type of phone.
        } finally {
            signed.delete()
        }
    }

    /** True when this app took and signed [photo], and nobody changed it. Call this off the main thread. */
    fun owns(photo: File): Boolean = try {
        if (!certificates.exists() || !hasProof(photo)) {
            false
        } else {
            val phone = certificates.inputStream().use { CertificateFactory.getInstance("X.509").generateCertificate(it) } as X509Certificate
            val report = FileStream(photo, FileStream.Mode.READ).use { file -> Reader.fromStream(TYPE, file).use { it.json() } }
            isCapturedReal(report, phone.serialNumber.toString())
        }
    } catch (_: C2PAError) {
        false
    } catch (_: GeneralSecurityException) {
        false
    } catch (_: IOException) {
        false
    } catch (_: LinkageError) {
        false
    }

    @Synchronized
    private fun chain(): String {
        val keys = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        if (keys.containsAlias(KEY) && certificates.exists()) return certificates.readText()
        val made = KeyPairGenerator.getInstance(KeyProperties.KEY_ALGORITHM_EC, "AndroidKeyStore").apply {
            initialize(
                KeyGenParameterSpec.Builder(KEY, KeyProperties.PURPOSE_SIGN)
                    .setAlgorithmParameterSpec(ECGenParameterSpec("secp256r1"))
                    .setDigests(KeyProperties.DIGEST_SHA256)
                    .build(),
            )
        }.generateKeyPair()
        return issueCertificates(made.public, context.applicationInfo.loadLabel(context.packageManager).toString()).also(certificates::writeText)
    }

    private companion object {
        const val KEY = "captured-real"
        const val TYPE = "image/jpeg"
    }
}
