package com.aayanrehman.realphotostudio.camera

import android.net.Uri
import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage

/** Finds QR codes in Photo mode, about three times each second. [onCode] gets null when the code goes away. */
class QrAnalyzer(private val onCode: (String?) -> Unit) : ImageAnalysis.Analyzer, AutoCloseable {
    private val scanner = BarcodeScanning.getClient(
        BarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_QR_CODE).build(),
    )
    private var last = 0L

    @OptIn(ExperimentalGetImage::class)
    override fun analyze(proxy: ImageProxy) {
        val now = SystemClock.elapsedRealtime()
        val image = proxy.image
        if (image == null || now - last < 330) return proxy.close()
        last = now
        scanner.process(InputImage.fromMediaImage(image, proxy.imageInfo.rotationDegrees))
            .addOnSuccessListener { codes -> onCode(codes.firstNotNullOfOrNull { it.rawValue }) }
            .addOnCompleteListener { proxy.close() }
    }

    override fun close() = scanner.close()
}

enum class CodeKind { LINK, PAYMENT, TEXT }

/** Only web links and UPI payments can open an app. All other codes are plain text, which is safe. */
fun codeKind(value: String): CodeKind = when (Uri.parse(value.trim()).scheme?.lowercase()) {
    "http", "https" -> CodeKind.LINK
    "upi" -> CodeKind.PAYMENT
    else -> CodeKind.TEXT
}

/** What the user must see before a tap: the web site, or the person who gets the money. */
fun codeLabel(value: String): String {
    val uri = Uri.parse(value.trim())
    return when (codeKind(value)) {
        CodeKind.LINK -> uri.host.orEmpty()
        // Anyone can write any name in a code. The address is the real receiver, so always show it first.
        CodeKind.PAYMENT -> listOfNotNull(uri.getQueryParameter("pa"), uri.getQueryParameter("pn")).joinToString(" · ")
        CodeKind.TEXT -> value.trim()
    }
}

/** The camera screen puts its shutter here, so that a volume button takes the photo. */
object VolumeShutter {
    var onPress: (() -> Unit)? = null
}
