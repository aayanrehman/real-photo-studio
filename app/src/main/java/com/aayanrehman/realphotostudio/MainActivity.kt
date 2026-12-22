package com.aayanrehman.realphotostudio

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.aayanrehman.realphotostudio.camera.readReference
import com.aayanrehman.realphotostudio.director.Language
import com.aayanrehman.realphotostudio.shoot.COPY_SHOT_ID
import com.aayanrehman.realphotostudio.shoot.IDEAS
import com.aayanrehman.realphotostudio.shoot.Pack
import com.aayanrehman.realphotostudio.shoot.PhotoItem
import com.aayanrehman.realphotostudio.shoot.PhotoStore
import com.aayanrehman.realphotostudio.shoot.Shot
import com.aayanrehman.realphotostudio.shoot.Shots
import com.aayanrehman.realphotostudio.shoot.applyEdits
import com.aayanrehman.realphotostudio.shoot.copyShot
import com.aayanrehman.realphotostudio.ui.BarSpace
import com.aayanrehman.realphotostudio.ui.CameraMode
import com.aayanrehman.realphotostudio.ui.CameraScreen
import com.aayanrehman.realphotostudio.ui.CameraTheme
import com.aayanrehman.realphotostudio.ui.EditScreen
import com.aayanrehman.realphotostudio.ui.GalleryTheme
import com.aayanrehman.realphotostudio.ui.HomeScreen
import com.aayanrehman.realphotostudio.ui.IdeaScreen
import com.aayanrehman.realphotostudio.ui.IdeasScreen
import com.aayanrehman.realphotostudio.ui.PhotosScreen
import com.aayanrehman.realphotostudio.ui.ReviewScreen
import com.aayanrehman.realphotostudio.ui.SystemBars
import com.aayanrehman.realphotostudio.ui.Tab
import com.aayanrehman.realphotostudio.ui.TabFrame
import com.aayanrehman.realphotostudio.ui.ViewerScreen
import com.aayanrehman.realphotostudio.ui.pick
import com.google.mlkit.common.MlKitException
import java.io.File
import java.io.IOException
import java.io.Serializable
import java.util.Calendar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { App() }
    }
}

/** What the camera screen must do. It is serializable, so Android can restore it. */
private data class CameraJob(
    val mode: CameraMode,
    val shotId: String = Shots.portrait.id,
    val pack: Pack? = null,
    val ideaId: String? = null,
) : Serializable

@Composable
private fun App() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val store = remember { PhotoStore(context.applicationContext) }
    val prefs = remember { context.getSharedPreferences("settings", Context.MODE_PRIVATE) }
    val messages = remember { SnackbarHostState() }
    val tabStates = rememberSaveableStateHolder()
    val reference = remember { File(context.cacheDir, "reference.jpg") }

    var language by remember {
        mutableStateOf(if (prefs.getString("language", null) == "HINDI") Language.HINDI else Language.ENGLISH)
    }
    // The screens, from the bottom to the top. The first one that is set, from the top, is visible.
    var tab by rememberSaveable { mutableStateOf(Tab.HOME) }
    var ideaId by rememberSaveable { mutableStateOf<String?>(null) }
    var job by rememberSaveable { mutableStateOf<CameraJob?>(null) }
    var reviewing by rememberSaveable { mutableStateOf(false) }
    var viewing by rememberSaveable { mutableStateOf<String?>(null) }
    var editing by rememberSaveable { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    var copied by remember { mutableStateOf<Shot?>(null) }

    fun say(english: String, hindi: String) {
        val text = language.pick(english, hindi)
        scope.launch {
            messages.currentSnackbarData?.dismiss()
            messages.showSnackbar(text)
        }
    }

    fun startPack(pack: Pack) {
        val next = pack.shots.firstOrNull { store.latest(it.id) == null } ?: pack.shots.first()
        job = CameraJob(CameraMode.GUIDED, next.id, pack)
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                val face = try {
                    readReference(context, uri, reference)
                } catch (_: IOException) {
                    return@launch say("The picture did not open.", "तस्वीर नहीं खुली।")
                } catch (_: SecurityException) {
                    return@launch say("The picture did not open.", "तस्वीर नहीं खुली।")
                } catch (_: MlKitException) {
                    return@launch say("The app could not read the picture.", "ऐप तस्वीर नहीं पढ़ पाया।")
                }
                if (face == null) {
                    say("No clear face in this picture. Choose a different one.", "इस तस्वीर में साफ़ चेहरा नहीं है। दूसरी चुनिए।")
                } else {
                    copied = copyShot(face)
                    job = CameraJob(CameraMode.GUIDED, COPY_SHOT_ID)
                }
            }
        }
    }

    val idea = IDEAS.find { it.id == ideaId }
    val viewed = store.photos.find { it.file.name == viewing }
    val edited = store.photos.find { it.file.name == editing }

    fun back() {
        when {
            edited != null -> editing = null
            viewed != null -> viewing = null
            reviewing -> reviewing = false
            job != null -> job = null
            idea != null -> ideaId = null
            else -> tab = Tab.HOME
        }
    }
    BackHandler(enabled = !saving && (edited != null || viewed != null || job != null || idea != null || tab != Tab.HOME)) { back() }

    val dark = edited != null || viewed != null || job != null
    SystemBars(lightBackground = !dark)
    Box(Modifier.fillMaxSize()) {
        val current = job
        when {
            edited != null -> CameraTheme {
                val preview by produceState<Bitmap?>(null, edited) { value = loadBitmap(edited.file, 1_280) }
                EditScreen(preview, saving, language, onCancel = { if (!saving) editing = null }, onSave = { edits ->
                    saving = true
                    scope.launch {
                        try {
                            val result = withContext(Dispatchers.Default) {
                                val full = loadBitmap(edited.file, 4_096) ?: throw IOException("Cannot read the photo")
                                store.saveEdit(edited, full.applyEdits(edits))
                            }
                            store.reload()
                            editing = null
                            viewing = result.file.name
                            say("Saved as a new photo.", "नई फ़ोटो के रूप में सेव हो गई।")
                        } catch (_: IOException) {
                            say("The edit did not save. Try again.", "एडिट सेव नहीं हुआ। फिर कोशिश कीजिए।")
                        } finally {
                            saving = false
                        }
                    }
                })
            }

            viewed != null -> CameraTheme {
                ViewerScreen(
                    store.photos, viewed, store.canExport, language,
                    onBack = { viewing = null },
                    onShare = { context.startActivity(store.shareIntent(it)) },
                    onEdit = {
                        viewing = it.file.name
                        editing = it.file.name
                    },
                    onSave = { photo ->
                        scope.launch {
                            try {
                                withContext(Dispatchers.IO) { store.export(photo) }
                                say("Saved to your gallery.", "गैलरी में सेव हो गई।")
                            } catch (_: IOException) {
                                say("The photo did not save. Try again.", "सेव नहीं हुई। फिर कोशिश कीजिए।")
                            }
                        }
                    },
                    onDelete = { photo ->
                        // Show the next photo after a delete, or close when there are no more.
                        val index = store.photos.indexOf(photo)
                        store.delete(photo)
                        viewing = store.photos.getOrNull(index.coerceAtMost(store.photos.lastIndex))?.file?.name
                    },
                )
            }

            current != null -> {
                val shot = (if (current.shotId == COPY_SHOT_ID) copied else Shots.byId(current.shotId)) ?: Shots.portrait
                CameraTheme {
                    if (reviewing) {
                        ReviewScreen(store.draft, shot, current.pack, language, onRetake = { reviewing = false }, onKeep = {
                            val photo = store.keepDraft(shot.id)
                            reviewing = false
                            val next = current.pack?.shots?.firstOrNull { store.latest(it.id) == null }
                            if (next != null) {
                                job = current.copy(shotId = next.id)
                            } else {
                                job = null
                                ideaId = null
                                tab = Tab.PHOTOS
                                viewing = photo.file.name
                            }
                        })
                    } else {
                        CameraScreen(
                            mode = current.mode,
                            shot = shot,
                            shots = current.pack?.shots ?: (listOfNotNull(copied) + Shots.all),
                            firstIdea = IDEAS.find { it.id == current.ideaId },
                            reference = reference,
                            lastPhoto = store.photos.firstOrNull()?.file,
                            output = store.draft,
                            language = language,
                            onMode = { job = current.copy(mode = it) },
                            onShot = { job = current.copy(shotId = it.id) },
                            onClose = { job = null },
                            onLastPhoto = { viewing = store.photos.firstOrNull()?.file?.name },
                            onPhoto = { mode ->
                                if (mode != CameraMode.GUIDED) {
                                    store.keepDraft(mode.photoId)
                                } else if (job != null) {
                                    // A photo can finish after the user closes the camera. Ignore it then.
                                    reviewing = true
                                }
                            },
                        )
                    }
                }
            }

            idea != null -> GalleryTheme {
                IdeaScreen(idea, language, onBack = { ideaId = null }, onTry = {
                    job = CameraJob(CameraMode.GUIDED, idea.shot.id, ideaId = idea.id)
                })
            }

            else -> GalleryTheme {
                TabFrame(tab, language, onTab = { tab = it }, onCamera = { job = CameraJob(CameraMode.PHOTO) }) {
                    tabStates.SaveableStateProvider(tab) {
                        val open = { photo: PhotoItem -> viewing = photo.file.name }
                        when (tab) {
                            Tab.HOME -> HomeScreen(
                                photos = store.photos,
                                hour = remember { Calendar.getInstance().get(Calendar.HOUR_OF_DAY) },
                                language = language,
                                onLanguage = {
                                    language = it
                                    prefs.edit().putString("language", it.name).apply()
                                },
                                onPack = ::startPack,
                                onIdea = { ideaId = it.id },
                                onAllIdeas = { tab = Tab.IDEAS },
                                onCopy = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                                onMoon = { job = CameraJob(CameraMode.MOON) },
                                onPro = { job = CameraJob(CameraMode.PRO) },
                                onPhoto = open,
                                onAllPhotos = { tab = Tab.PHOTOS },
                            )

                            Tab.IDEAS -> IdeasScreen(language) { ideaId = it.id }
                            Tab.PHOTOS -> PhotosScreen(store.photos, language, open) { job = CameraJob(CameraMode.PHOTO) }
                        }
                    }
                }
            }
        }
        GalleryTheme { SnackbarHost(messages, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = BarSpace)) }
    }
}

/** Loads a photo that the app can edit. [longSide] limits the size, to keep the memory use safe. */
private suspend fun loadBitmap(file: File, longSide: Int): Bitmap? = withContext(Dispatchers.IO) {
    try {
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(file)) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val scale = longSide.toFloat() / maxOf(info.size.width, info.size.height)
            if (scale < 1f) decoder.setTargetSize((info.size.width * scale).toInt(), (info.size.height * scale).toInt())
        }
    } catch (_: IOException) {
        null
    }
}
