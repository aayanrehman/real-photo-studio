package com.aayanrehman.realphotostudio

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.os.Bundle
import android.provider.MediaStore
import android.view.KeyEvent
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
import androidx.compose.runtime.LaunchedEffect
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
import com.aayanrehman.realphotostudio.camera.VolumeShutter
import com.aayanrehman.realphotostudio.camera.readReference
import com.aayanrehman.realphotostudio.shoot.AppSettings
import com.aayanrehman.realphotostudio.shoot.COPY_SHOT_ID
import com.aayanrehman.realphotostudio.shoot.IDEAS
import com.aayanrehman.realphotostudio.shoot.Pack
import com.aayanrehman.realphotostudio.shoot.PhotoItem
import com.aayanrehman.realphotostudio.shoot.PhotoStore
import com.aayanrehman.realphotostudio.shoot.Shot
import com.aayanrehman.realphotostudio.shoot.Shots
import com.aayanrehman.realphotostudio.shoot.applyEdits
import com.aayanrehman.realphotostudio.shoot.copyShot
import com.aayanrehman.realphotostudio.shoot.installedApps
import com.aayanrehman.realphotostudio.shoot.readSettings
import com.aayanrehman.realphotostudio.shoot.share
import com.aayanrehman.realphotostudio.shoot.writeSettings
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
import com.aayanrehman.realphotostudio.ui.SettingsScreen
import com.aayanrehman.realphotostudio.ui.SystemBars
import com.aayanrehman.realphotostudio.ui.Tab
import com.aayanrehman.realphotostudio.ui.TabFrame
import com.aayanrehman.realphotostudio.ui.ViewerScreen
import com.aayanrehman.realphotostudio.ui.pick
import com.aayanrehman.realphotostudio.ui.titleFont
import com.google.mlkit.common.MlKitException
import java.io.File
import java.io.IOException
import java.io.Serializable
import java.util.Calendar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    /** The camera that Android asks for, for example with a double press of the power button. */
    private var asked by mutableStateOf<CameraMode?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) asked = intent.cameraMode()
        setContent { App(asked) { asked = null } }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        asked = intent.cameraMode()
    }

    private fun Intent.cameraMode() = when (action) {
        MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA -> CameraMode.PHOTO
        MediaStore.INTENT_ACTION_VIDEO_CAMERA -> CameraMode.VIDEO
        else -> null
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        val shutter = VolumeShutter.onPress
        if (shutter == null || (keyCode != KeyEvent.KEYCODE_VOLUME_UP && keyCode != KeyEvent.KEYCODE_VOLUME_DOWN)) {
            return super.onKeyDown(keyCode, event)
        }
        if (event.repeatCount == 0) shutter()
        return true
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
private fun App(asked: CameraMode?, onAsked: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val store = remember { PhotoStore(context.applicationContext) }
    val prefs = remember { context.getSharedPreferences("settings", Context.MODE_PRIVATE) }
    val messages = remember { SnackbarHostState() }
    val tabStates = rememberSaveableStateHolder()
    val reference = remember { File(context.cacheDir, "reference.jpg") }

    var settings by remember { mutableStateOf(prefs.readSettings()) }
    val language = settings.language
    val change = { new: AppSettings ->
        settings = new
        prefs.writeSettings(new)
    }
    // The screens, from the bottom to the top. The first one that is set, from the top, is visible.
    var tab by rememberSaveable { mutableStateOf(Tab.HOME) }
    var ideaId by rememberSaveable { mutableStateOf<String?>(null) }
    var job by rememberSaveable { mutableStateOf(if (settings.openCamera) CameraJob(CameraMode.PHOTO) else null) }
    var changing by rememberSaveable { mutableStateOf(false) }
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

    fun export(photo: PhotoItem, tell: Boolean) = scope.launch {
        try {
            withContext(Dispatchers.IO) { store.export(photo) }
            if (tell) say("Saved to your gallery.", "गैलरी में सेव हो गई।")
        } catch (_: IOException) {
            say("The gallery did not accept the file. It is safe in this app.", "गैलरी में सेव नहीं हुई। यह इस ऐप में सुरक्षित है।")
        }
    }

    /** Each new photo and video goes to the phone gallery too, when the user wants that. */
    fun added(photo: PhotoItem): PhotoItem {
        if (settings.autoSave && store.canExport) export(photo, tell = false)
        return photo
    }

    LaunchedEffect(asked) {
        if (asked != null) {
            changing = false
            reviewing = false
            viewing = null
            editing = null
            job = CameraJob(asked)
            onAsked()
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
            changing -> changing = false
            idea != null -> ideaId = null
            else -> tab = Tab.HOME
        }
    }
    BackHandler(enabled = !saving && (edited != null || viewed != null || job != null || changing || idea != null || tab != Tab.HOME)) { back() }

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
                                store.saveEdit(edited, full.applyEdits(edits, titleFont(context)))
                            }
                            store.reload()
                            added(result)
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
                val targets = remember { installedApps(context) }
                ViewerScreen(
                    store.photos, viewed, store.canExport, targets, language,
                    onBack = { viewing = null },
                    onShare = { photo, app -> share(context, photo, app) },
                    onEdit = {
                        viewing = it.file.name
                        editing = it.file.name
                    },
                    onSave = { export(it, tell = true) },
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
                            val photo = added(store.keepDraft(shot.id))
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
                            app = settings,
                            onApp = change,
                            onMode = { job = job?.copy(mode = it) },
                            onShot = { job = current.copy(shotId = it.id) },
                            onClose = { job = null },
                            onLastPhoto = { viewing = store.photos.firstOrNull()?.file?.name },
                            onPhoto = { mode ->
                                if (mode != CameraMode.GUIDED) {
                                    added(store.keepDraft(mode.photoId))
                                } else if (job != null) {
                                    // A photo can finish after the user closes the camera. Ignore it then.
                                    reviewing = true
                                }
                            },
                            onVideo = { added(store.keep(it, CameraMode.VIDEO.photoId)) },
                        )
                    }
                }
            }

            changing -> GalleryTheme { SettingsScreen(settings, store.canExport, change) { changing = false } }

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
                                suggestions = settings.suggestions,
                                onLanguage = { change(settings.copy(language = it)) },
                                onSettings = { changing = true },
                                onCamera = { job = CameraJob(CameraMode.PHOTO) },
                                onVideo = { job = CameraJob(CameraMode.VIDEO) },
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
