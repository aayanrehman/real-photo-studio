package com.aayanrehman.realphotostudio.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.aayanrehman.realphotostudio.shoot.AppSettings
import com.composables.icons.lucide.R as Lucide

@Composable
fun SettingsScreen(settings: AppSettings, canExport: Boolean, onSettings: (AppSettings) -> Unit, onBack: () -> Unit) {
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
        Setting(
            Lucide.drawable.lucide_ic_lightbulb,
            language.pick("Suggestions", "सुझाव"),
            language.pick("Show ideas and the Guided mode. Turn this off for a usual camera.", "आइडिया और गाइड मोड दिखाएँ। सामान्य कैमरे के लिए बंद करें।"),
            settings.suggestions,
        ) { onSettings(settings.copy(suggestions = it)) }
        if (settings.suggestions) {
            Setting(
                Lucide.drawable.lucide_ic_volume_2,
                language.pick("Voice", "आवाज़"),
                language.pick("The guide speaks to you.", "गाइड आपसे बोलकर कहेगा।"),
                settings.voice,
            ) { onSettings(settings.copy(voice = it)) }
        }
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
