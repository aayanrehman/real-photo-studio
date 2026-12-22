package com.aayanrehman.realphotostudio

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.aayanrehman.realphotostudio.director.Language
import com.aayanrehman.realphotostudio.shoot.PhotoStore
import com.aayanrehman.realphotostudio.shoot.SHOTS
import com.aayanrehman.realphotostudio.ui.CameraScreen
import com.aayanrehman.realphotostudio.ui.CameraTheme
import com.aayanrehman.realphotostudio.ui.GalleryTheme
import com.aayanrehman.realphotostudio.ui.HomeScreen
import com.aayanrehman.realphotostudio.ui.ReviewScreen
import com.aayanrehman.realphotostudio.ui.SystemBars

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { App() }
    }
}

@Composable
private fun App() {
    val context = LocalContext.current
    val store = remember { PhotoStore(context.applicationContext) }
    val prefs = remember { context.getSharedPreferences("settings", Context.MODE_PRIVATE) }
    var language by remember {
        mutableStateOf(if (prefs.getString("language", null) == "HINDI") Language.HINDI else Language.ENGLISH)
    }
    var shotId by rememberSaveable { mutableStateOf<String?>(null) }
    var reviewing by rememberSaveable { mutableStateOf(false) }
    val shot = SHOTS.find { it.id == shotId }

    BackHandler(enabled = shot != null) {
        shot?.let { store.discardDraft(it.id) }
        if (reviewing) reviewing = false else shotId = null
    }

    SystemBars(lightBackground = shot == null)
    when {
        shot == null -> GalleryTheme {
            HomeScreen(
                store = store,
                language = language,
                onLanguage = {
                    language = it
                    prefs.edit().putString("language", it.name).apply()
                },
                onShot = { shotId = it.id },
            )
        }

        reviewing -> CameraTheme {
            ReviewScreen(
                photo = store.draft(shot.id),
                shot = shot,
                language = language,
                onRetake = {
                    store.discardDraft(shot.id)
                    reviewing = false
                },
                onKeep = {
                    store.keep(shot.id)
                    reviewing = false
                    shotId = SHOTS.firstOrNull { store.kept(it.id) == null }?.id
                },
            )
        }

        else -> CameraTheme {
            CameraScreen(
                shot = shot,
                output = store.draft(shot.id),
                language = language,
                onClose = { shotId = null },
                // A photo can finish after the user closes the camera. Ignore it then.
                onPhoto = { if (shotId == shot.id) reviewing = true },
            )
        }
    }
}
