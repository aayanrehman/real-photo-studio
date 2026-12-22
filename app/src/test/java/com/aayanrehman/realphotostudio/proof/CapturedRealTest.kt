package com.aayanrehman.realphotostudio.proof

import android.app.Application
import com.aayanrehman.realphotostudio.shoot.Crop
import com.aayanrehman.realphotostudio.shoot.Edits
import com.aayanrehman.realphotostudio.shoot.Look
import com.aayanrehman.realphotostudio.shoot.TextLayer
import java.io.File
import java.security.KeyPairGenerator
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import java.security.spec.ECGenParameterSpec
import java.util.Base64
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class CapturedRealTest {
    /** Also writes the parts to build/proof, so that the official c2patool can check them. */
    @Test fun certificatesFollowTheRulesOfC2pa() {
        val keys = KeyPairGenerator.getInstance("EC").apply { initialize(ECGenParameterSpec("secp256r1")) }.generateKeyPair()
        val pem = issueCertificates(keys.public, "Real Photo Studio")
        val chain = CertificateFactory.getInstance("X.509").generateCertificates(pem.byteInputStream()).map { it as X509Certificate }
        assertEquals(2, chain.size)
        chain[0].verify(chain[1].publicKey)
        assertEquals(-1, chain[0].basicConstraints)
        assertTrue(chain[0].keyUsage[0])
        assertEquals(listOf("1.3.6.1.5.5.7.3.4"), chain[0].extendedKeyUsage)

        val folder = File("build/proof").apply { mkdirs() }
        File(folder, "chain.pem").writeText(pem)
        val key = Base64.getMimeEncoder(64, byteArrayOf(10)).encodeToString(keys.private.encoded)
        File(folder, "key.pem").writeText("-----BEGIN PRIVATE KEY-----\n$key\n-----END PRIVATE KEY-----\n")
        File(folder, "created.json").writeText(manifest("Real Photo Studio", "0.1", Source.CAPTURE))
        File(folder, "edited.json").writeText(manifest("Real Photo Studio", "0.1", Source.CAPTURE, Edits(brightness = 0.2f, crop = Crop.SQUARE)))
        File(folder, "parent.json").writeText(parentJson())
    }

    @Test fun heavyEditsRemoveTheProof() {
        assertTrue(Edits(brightness = 0.3f, crop = Crop.PASSPORT, quarterTurns = 1).honest)
        assertFalse(Edits(layers = listOf(TextLayer("hi", 0))).honest)
        assertFalse(Edits().with(Look.MONO).honest)
        assertFalse(Edits(warmth = 0.8f).honest)
    }

    /** The reports are from c2patool. The app must not give its badge to a picture that a different program signed. */
    @Test fun onlyPhotosOfThisPhoneGetTheBadge() {
        fun report(name: String) = File("src/test/resources/proof/$name.json").readText()
        val phone = "1269597278053964646902798231146134244"
        assertTrue(isCapturedReal(report("photo"), phone))
        assertTrue("an honest edit", isCapturedReal(report("edit"), phone))
        assertFalse("a different phone", isCapturedReal(report("photo"), "1"))
        assertFalse("changed after the signature", isCapturedReal(report("changed"), phone))
        assertFalse("an AI picture", isCapturedReal(report("ai"), phone))
        assertFalse("an AI picture that an older build signed after an edit", isCapturedReal(report("ai-edit"), phone))
        assertFalse(isCapturedReal("{}", phone))
        assertFalse(isCapturedReal("", phone))
    }

    @Test fun findsTheProofInAFile() {
        val file = File.createTempFile("photo", ".jpg")
        file.writeBytes(ByteArray(5_000))
        assertFalse(hasProof(file))
        file.writeBytes(ByteArray(5_000) + "jumbc2pa".toByteArray() + ByteArray(5_000))
        assertTrue(hasProof(file))
    }
}
