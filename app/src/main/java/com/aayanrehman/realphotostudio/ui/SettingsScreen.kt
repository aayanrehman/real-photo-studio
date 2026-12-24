package com.aayanrehman.realphotostudio.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.aayanrehman.realphotostudio.director.Language
import com.aayanrehman.realphotostudio.shoot.AppSettings
import com.aayanrehman.realphotostudio.shoot.SkyAlert
import com.aayanrehman.realphotostudio.shoot.TipMode
import com.composables.icons.lucide.R as Lucide

@Composable
fun SettingsScreen(
    settings: AppSettings,
    canExport: Boolean,
    onSettings: (AppSettings) -> Unit,
    onAlert: (SkyAlert, Boolean) -> Unit = { _, _ -> },
    onPlaceTag: (Boolean) -> Unit = {},
    /** True when the app kept a report of a crash. */
    crash: Boolean = false,
    onCrash: () -> Unit = {},
    onBack: () -> Unit,
) {
    val language = settings.language
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).safeDrawingPadding().verticalScroll(rememberScrollState())) {
        ToolButton(Lucide.drawable.lucide_ic_arrow_left, language.pick("Back", "वापस"), Modifier.padding(8.dp), onClick = onBack)
        Row(
            Modifier.fillMaxWidth().padding(start = ScreenEdge, end = 16.dp, bottom = 16.dp),
            Arrangement.SpaceBetween,
            Alignment.CenterVertically,
        ) {
            Text(language.pick("Settings", "सेटिंग्स"), style = MaterialTheme.typography.displaySmall, color = MaterialTheme.colorScheme.onBackground)
            LanguageSwitch(language) { onSettings(settings.copy(language = it)) }
        }
        TipChoice(settings.tips, language) { onSettings(settings.copy(tips = it)) }
        if (settings.suggestions) {
            Setting(
                Lucide.drawable.lucide_ic_aperture,
                language.pick("Automatic photo", "अपने आप फ़ोटो"),
                if (settings.autoPhoto) language.pick("The guide takes the photo when all is correct.", "सब सही होने पर गाइड खुद फ़ोटो लेगा।")
                else language.pick("Only you take the photo, with the button.", "फ़ोटो सिर्फ़ आप बटन से लेंगे।"),
                settings.autoPhoto,
            ) { onSettings(settings.copy(autoPhoto = it)) }
            Setting(
                Lucide.drawable.lucide_ic_person_standing,
                language.pick("Marks on the picture", "तस्वीर पर निशान"),
                language.pick("A frame for your place, and one mark for the next change.", "आपकी जगह का फ़्रेम, और अगले बदलाव का एक निशान।"),
                settings.stencil,
            ) { onSettings(settings.copy(stencil = it)) }
            Setting(
                Lucide.drawable.lucide_ic_volume_2,
                language.pick("Voice", "आवाज़"),
                language.pick("The guide speaks to you. The voice changes with each pose.", "गाइड आपसे बोलकर कहेगा। हर पोज़ पर आवाज़ बदलेगी।"),
                settings.voice,
            ) { onSettings(settings.copy(voice = it)) }
        }
        Setting(
            Lucide.drawable.lucide_ic_badge_check,
            "Captured Real",
            language.pick("Sign each photo. Anyone can check that nobody changed it.", "हर फ़ोटो पर साइन करें। कोई भी जाँच सकता है कि बदलाव नहीं हुआ।"),
            settings.proof,
        ) { onSettings(settings.copy(proof = it)) }
        Setting(
            Lucide.drawable.lucide_ic_flip_horizontal_2,
            language.pick("Keep selfies as you see them", "सेल्फ़ी जैसी दिखे, वैसी रहे"),
            language.pick("The photo does not flip after you take it.", "फ़ोटो लेने के बाद उलटती नहीं।"),
            settings.mirrorSelfie,
        ) { onSettings(settings.copy(mirrorSelfie = it)) }
        Setting(
            Lucide.drawable.lucide_ic_bell,
            language.pick("Shutter sound", "शटर की आवाज़"),
            language.pick("A click with each photo.", "हर फ़ोटो पर क्लिक की आवाज़।"),
            settings.sound,
        ) { onSettings(settings.copy(sound = it)) }
        Setting(
            Lucide.drawable.lucide_ic_ruler,
            language.pick("Level line", "सीधी रेखा"),
            language.pick("Shows if the phone is level.", "बताती है कि फ़ोन सीधा है या नहीं।"),
            settings.level,
        ) { onSettings(settings.copy(level = it)) }
        Setting(
            Lucide.drawable.lucide_ic_images,
            language.pick("Hold for many photos", "दबाए रखें, कई फ़ोटो लें"),
            if (settings.holdBurst) language.pick("A long press takes up to 30 photos.", "देर तक दबाने पर 30 तक फ़ोटो।") else language.pick("Now a long press records a video.", "अभी देर तक दबाने पर वीडियो बनता है।"),
            settings.holdBurst,
        ) { onSettings(settings.copy(holdBurst = it)) }
        Setting(
            Lucide.drawable.lucide_ic_file_down,
            language.pick("Smaller files", "छोटी फ़ाइलें"),
            language.pick("Each photo uses less storage, with a little less detail.", "हर फ़ोटो कम जगह लेगी, बारीकी थोड़ी कम होगी।"),
            settings.smallFiles,
        ) { onSettings(settings.copy(smallFiles = it)) }
        Setting(
            Lucide.drawable.lucide_ic_map_pin,
            language.pick("Save the area in the photo", "फ़ोटो में जगह सेव करें"),
            language.pick("People who get the file can see it.", "जिसे फ़ाइल मिलेगी, वह इसे देख सकता है।"),
            settings.placeTag,
        ) { onPlaceTag(it) }
        Setting(
            Lucide.drawable.lucide_ic_moon_star,
            language.pick("Full moon alert", "पूरे चाँद की सूचना"),
            language.pick("A message at 7 in the evening.", "शाम 7 बजे एक संदेश।"),
            settings.moonAlert,
        ) { onAlert(SkyAlert.FULL_MOON, it) }
        Setting(
            Lucide.drawable.lucide_ic_sunset,
            language.pick("Golden hour alert", "सुनहरी रोशनी की सूचना"),
            language.pick("On weekends, one hour before sunset. Needs your area.", "शनिवार-रविवार, सूरज ढलने से एक घंटा पहले। आपका इलाका चाहिए।"),
            settings.goldenAlert,
        ) { onAlert(SkyAlert.GOLDEN_HOUR, it) }
        if (canExport) {
            Setting(
                Lucide.drawable.lucide_ic_download,
                language.pick("Save to the phone gallery", "फ़ोन की गैलरी में सेव करें"),
                language.pick("Copy each new photo and video there.", "हर नई फ़ोटो और वीडियो वहाँ भी रखें।"),
                settings.autoSave,
            ) { onSettings(settings.copy(autoSave = it)) }
        }
        Setting(
            Lucide.drawable.lucide_ic_camera,
            language.pick("Open the camera first", "पहले कैमरा खोलें"),
            language.pick("The app starts ready to take a photo.", "ऐप सीधे कैमरे से शुरू होगा।"),
            settings.openCamera,
        ) { onSettings(settings.copy(openCamera = it)) }
        if (crash) {
            SecondaryButton(
                language.pick("Send the crash report", "क्रैश रिपोर्ट भेजें"),
                Modifier.fillMaxWidth().padding(horizontal = ScreenEdge, vertical = 16.dp), Lucide.drawable.lucide_ic_bug, onClick = onCrash,
            )
        }
    }
}

@Composable
private fun TipChoice(tips: TipMode, language: Language, onTips: (TipMode) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = ScreenEdge, vertical = 12.dp), Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(painterResource(Lucide.drawable.lucide_ic_lightbulb), null, Modifier.size(24.dp), MaterialTheme.colorScheme.onBackground)
            Column(Modifier.weight(1f)) {
                Text(language.pick("Suggestions", "सुझाव"), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
                Text(
                    when (tips) {
                        TipMode.OFF -> language.pick("A usual camera. No ideas and no guide.", "सामान्य कैमरा। कोई आइडिया या गाइड नहीं।")
                        TipMode.ASK -> language.pick("The app gives the reason. You say yes or no.", "ऐप वजह बताता है। हाँ या ना आप कहते हैं।")
                        TipMode.AUTO -> language.pick("The app changes the camera. One tap undoes it.", "ऐप कैमरा खुद बदलता है। एक टैप से वापस।")
                    },
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Row(Modifier.fillMaxWidth().clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant).padding(4.dp)) {
            TipMode.entries.forEach { mode ->
                val selected = mode == tips
                Box(
                    Modifier.weight(1f).height(48.dp).clip(CircleShape)
                        .background(if (selected) MaterialTheme.colorScheme.primary else Color.Transparent)
                        .selectable(selected, role = Role.RadioButton) { onTips(mode) },
                    Alignment.Center,
                ) {
                    Text(
                        when (mode) {
                            TipMode.OFF -> language.pick("Off", "बंद")
                            TipMode.ASK -> language.pick("Ask me", "पूछकर")
                            TipMode.AUTO -> language.pick("Auto", "अपने आप")
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
    }
}

@Composable
private fun Setting(@DrawableRes icon: Int, title: String, detail: String, on: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().toggleable(on, role = Role.Switch, onValueChange = onChange)
            .heightIn(min = 76.dp).padding(horizontal = ScreenEdge, vertical = 12.dp),
        Arrangement.spacedBy(16.dp),
        Alignment.CenterVertically,
    ) {
        Icon(painterResource(icon), null, Modifier.size(24.dp), MaterialTheme.colorScheme.onBackground)
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
            Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(
            on, onCheckedChange = null,
            colors = SwitchDefaults.colors(
                uncheckedTrackColor = MaterialTheme.colorScheme.surfaceVariant,
                uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
                uncheckedBorderColor = MaterialTheme.colorScheme.onSurfaceVariant,
            ),
        )
    }
}
