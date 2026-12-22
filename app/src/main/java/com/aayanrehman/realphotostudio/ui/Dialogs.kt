package com.aayanrehman.realphotostudio.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.aayanrehman.realphotostudio.director.Language
import com.aayanrehman.realphotostudio.pay.Offer
import com.composables.icons.lucide.R as Lucide

/** Explains the badge. It says what the signature proves, and what it does not prove. */
@Composable
fun ProofDialog(language: Language, onShare: () -> Unit, onCheck: () -> Unit, onClose: () -> Unit) = AlertDialog(
    onDismissRequest = onClose,
    icon = { Icon(painterResource(Lucide.drawable.lucide_ic_badge_check), null, Modifier.size(28.dp), MaterialTheme.colorScheme.primary) },
    title = { Text("Captured Real", style = MaterialTheme.typography.titleLarge) },
    text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            val style = MaterialTheme.typography.bodyMedium
            Text(language.pick("This app signed the photo. Anyone can check that nobody changed it later.", "इस ऐप ने फ़ोटो पर साइन किया है। कोई भी जाँच सकता है कि बाद में बदलाव नहीं हुआ।"), style = style)
            Text(language.pick("Light, color and crop changes keep the badge. Stickers, text and strong looks remove it.", "रोशनी, रंग और क्रॉप से बैज रहता है। स्टिकर, टेक्स्ट और तेज़ लुक से हट जाता है।"), style = style)
            Text(language.pick("WhatsApp and Instagram remove the signature from usual photos. Send the original as a file.", "WhatsApp और Instagram आम फ़ोटो से साइन हटा देते हैं। असली फ़ोटो फ़ाइल के रूप में भेजिए।"), style = style)
        }
    },
    confirmButton = { TextButton(onShare) { Text(language.pick("Send as a file", "फ़ाइल भेजें"), style = MaterialTheme.typography.labelLarge) } },
    dismissButton = { TextButton(onCheck) { Text(language.pick("Open the check page", "जाँच पेज खोलें"), style = MaterialTheme.typography.labelLarge) } },
)

@Composable
fun PlansDialog(offers: List<Offer>, language: Language, onBuy: (Offer) -> Unit, onClose: () -> Unit) = AlertDialog(
    onDismissRequest = onClose,
    title = { Text(language.pick("Finish your pack", "अपना पैक पूरा करें"), style = MaterialTheme.typography.titleLarge) },
    text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(language.pick("This photo is part of the pack. Portraits, the camera, video and editing stay free.", "यह फ़ोटो पैक में है। पोर्ट्रेट, कैमरा, वीडियो और एडिट मुफ़्त रहेंगे।"), style = MaterialTheme.typography.bodyMedium)
            offers.forEach { offer ->
                PrimaryButton(offer.name + " · " + offer.price + if (offer.yearly) language.pick(" a year", " हर साल") else "", Modifier.fillMaxWidth()) { onBuy(offer) }
            }
        }
    },
    confirmButton = { TextButton(onClose) { Text(language.pick("Not now", "अभी नहीं"), style = MaterialTheme.typography.labelLarge) } },
)
