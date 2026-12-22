package com.aayanrehman.realphotostudio.proof

import java.math.BigInteger
import java.security.KeyPairGenerator
import java.security.PublicKey
import java.security.SecureRandom
import java.security.cert.X509Certificate
import java.security.spec.ECGenParameterSpec
import java.util.Base64
import java.util.Date
import org.bouncycastle.asn1.x500.X500Name
import org.bouncycastle.asn1.x509.BasicConstraints
import org.bouncycastle.asn1.x509.ExtendedKeyUsage
import org.bouncycastle.asn1.x509.Extension
import org.bouncycastle.asn1.x509.KeyPurposeId
import org.bouncycastle.asn1.x509.KeyUsage
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter
import org.bouncycastle.cert.jcajce.JcaX509ExtensionUtils
import org.bouncycastle.cert.jcajce.JcaX509v3CertificateBuilder
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder

/**
 * Makes the certificate that C2PA needs for the key of this phone, as PEM text: the phone first, then its issuer.
 *
 * The issuer exists only on this phone, so no other program trusts it. The signature proves that a photo did not
 * change after the signature. It does not yet prove which app made it. For that, a server must issue the
 * certificate after a check of the app, and the C2PA trust list must include that server.
 */
fun issueCertificates(phoneKey: PublicKey, app: String): String {
    // The app uses the issuer key one time and then forgets it.
    val issuerKeys = KeyPairGenerator.getInstance("EC").apply { initialize(ECGenParameterSpec("secp256r1")) }.generateKeyPair()
    val signer = JcaContentSignerBuilder("SHA256withECDSA").build(issuerKeys.private)
    val issuerName = X500Name("CN=$app phone issuer,O=$app")
    val phoneName = X500Name("CN=$app camera,O=$app")
    val start = Date(System.currentTimeMillis() - DAY)
    val end = Date(System.currentTimeMillis() + 3_650 * DAY)
    val tools = JcaX509ExtensionUtils()
    fun number() = BigInteger(120, SecureRandom()).add(BigInteger.ONE)

    val issuer = JcaX509v3CertificateBuilder(issuerName, number(), start, end, issuerName, issuerKeys.public)
        .addExtension(Extension.basicConstraints, true, BasicConstraints(0))
        .addExtension(Extension.keyUsage, true, KeyUsage(KeyUsage.keyCertSign))
        .addExtension(Extension.subjectKeyIdentifier, false, tools.createSubjectKeyIdentifier(issuerKeys.public))
    val phone = JcaX509v3CertificateBuilder(issuerName, number(), start, end, phoneName, phoneKey)
        .addExtension(Extension.basicConstraints, true, BasicConstraints(false))
        .addExtension(Extension.keyUsage, true, KeyUsage(KeyUsage.digitalSignature))
        .addExtension(Extension.extendedKeyUsage, false, ExtendedKeyUsage(KeyPurposeId.id_kp_emailProtection))
        .addExtension(Extension.subjectKeyIdentifier, false, tools.createSubjectKeyIdentifier(phoneKey))
        .addExtension(Extension.authorityKeyIdentifier, false, tools.createAuthorityKeyIdentifier(issuerKeys.public))
    return listOf(phone, issuer).joinToString("") { JcaX509CertificateConverter().getCertificate(it.build(signer)).pem() }
}

private fun X509Certificate.pem() =
    "-----BEGIN CERTIFICATE-----\n${Base64.getMimeEncoder(64, byteArrayOf(10)).encodeToString(encoded)}\n-----END CERTIFICATE-----\n"

private const val DAY = 86_400_000L
