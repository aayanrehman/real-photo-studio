package com.aayanrehman.realphotostudio.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.aayanrehman.realphotostudio.director.Language
import com.aayanrehman.realphotostudio.shoot.Shot
import java.io.File

@Composable
fun ReviewScreen(photo: File, shot: Shot, language: Language, onRetake: () -> Unit, onKeep: () -> Unit) {
    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).safeDrawingPadding(),
    ) {
        Text(
            shot.title(language),
            Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Photo(photo, shot.title(language), 2, ContentScale.Fit, Modifier.weight(1f).fillMaxWidth())
        Row(Modifier.fillMaxWidth().padding(20.dp), Arrangement.spacedBy(12.dp)) {
            SecondaryButton(language.pick("Retake", "फिर से लें"), Modifier.weight(1f), onClick = onRetake)
            PrimaryButton(language.pick("Keep", "रखें"), Modifier.weight(1f), onClick = onKeep)
        }
    }
}
