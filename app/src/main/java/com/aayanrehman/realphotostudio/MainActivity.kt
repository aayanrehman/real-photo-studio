package com.aayanrehman.realphotostudio

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import androidx.core.content.IntentCompat
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.aayanrehman.realphotostudio.alerts.OPEN_MOON
import com.aayanrehman.realphotostudio.alerts.planAlerts
import com.aayanrehman.realphotostudio.alerts.saveArea
import com.aayanrehman.realphotostudio.camera.VolumeShutter
import com.aayanrehman.realphotostudio.pay.Plans
import com.aayanrehman.realphotostudio.pay.isLocked
import com.aayanrehman.realphotostudio.proof.CapturedReal
import com.aayanrehman.realphotostudio.proof.Source
import com.aayanrehman.realphotostudio.proof.VERIFY_PAGE
import com.aayanrehman.realphotostudio.proof.honest
import com.aayanrehman.realphotostudio.shoot.AppSettings
import com.aayanrehman.realphotostudio.camera.NewPose
import com.aayanrehman.realphotostudio.camera.readPose
import com.aayanrehman.realphotostudio.shoot.PoseBook
import com.aayanrehman.realphotostudio.ui.AddPoseDialog
import com.aayanrehman.realphotostudio.ui.MyPoseScreen
import com.aayanrehman.realphotostudio.ui.NewPoseScreen
import com.aayanrehman.realphotostudio.ui.ReadingPose
import com.aayanrehman.realphotostudio.shoot.Edits
import com.aayanrehman.realphotostudio.shoot.IDEAS
import com.aayanrehman.realphotostudio.shoot.Occasion
import com.aayanrehman.realphotostudio.shoot.Pack
import com.aayanrehman.realphotostudio.shoot.guideOf
import com.aayanrehman.realphotostudio.ui.PoseScreen
import com.aayanrehman.realphotostudio.ui.PosesScreen
import com.aayanrehman.realphotostudio.shoot.PhotoItem
import com.aayanrehman.realphotostudio.shoot.PhotoStore
import com.aayanrehman.realphotostudio.shoot.Shot
import com.aayanrehman.realphotostudio.shoot.Shots
import com.aayanrehman.realphotostudio.shoot.SkyAlert
import com.aayanrehman.realphotostudio.shoot.TipMemory
import com.aayanrehman.realphotostudio.shoot.applyEdits
import com.aayanrehman.realphotostudio.shoot.installedApps
import com.aayanrehman.realphotostudio.shoot.readSettings
import com.aayanrehman.realphotostudio.shoot.sealedCopy
import com.aayanrehman.realphotostudio.shoot.share
import com.aayanrehman.realphotostudio.shoot.shareAsFile
import com.aayanrehman.realphotostudio.shoot.writeSettings
import com.aayanrehman.realphotostudio.ui.BarSpace
import com.aayanrehman.realphotostudio.ui.CameraMode
import com.aayanrehman.realphotostudio.ui.CameraScreen
import com.aayanrehman.realphotostudio.ui.CameraTheme
import com.aayanrehman.realphotostudio.ui.DOCUMENT_ID
import com.aayanrehman.realphotostudio.ui.EditScreen
import com.aayanrehman.realphotostudio.ui.EditTool
import com.aayanrehman.realphotostudio.ui.loadScene
import com.aayanrehman.realphotostudio.camera.findMask
import com.aayanrehman.realphotostudio.shoot.Style
import com.aayanrehman.realphotostudio.shoot.sharePdf
import androidx.activity.result.IntentSenderRequest
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarResult
import com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions
import com.google.mlkit.vision.documentscanner.GmsDocumentScanning
import com.google.mlkit.vision.documentscanner.GmsDocumentScanningResult
import com.aayanrehman.realphotostudio.ui.GalleryTheme
import com.aayanrehman.realphotostudio.ui.HomeScreen
import com.aayanrehman.realphotostudio.ui.IdeaScreen
import com.aayanrehman.realphotostudio.ui.IdeasScreen
import com.aayanrehman.realphotostudio.ui.PhotosScreen
import com.aayanrehman.realphotostudio.ui.PlansDialog
import com.aayanrehman.realphotostudio.ui.ReviewScreen
import com.aayanrehman.realphotostudio.ui.SettingsScreen
import com.aayanrehman.realphotostudio.ui.SystemBars
import com.aayanrehman.realphotostudio.ui.Tab
import com.aayanrehman.realphotostudio.ui.TabFrame
import com.aayanrehman.realphotostudio.ui.Taken
import com.aayanrehman.realphotostudio.ui.ViewerScreen
import com.aayanrehman.realphotostudio.ui.pick
import com.aayanrehman.realphotostudio.ui.titleFont
import com.google.mlkit.common.MlKitException
import java.io.File
import java.io.IOException
import java.io.Serializable
import java.util.Calendar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    /** The camera that Android asks for, for example with a double press of the power button. */
    private var asked by mutableStateOf<CameraMode?>(null)
    /** A picture from a different app. The user wants its pose. */
    private var shared by mutableStateOf<Uri?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        CrashLog.install(this)
        enableEdgeToEdge()
        if (savedInstanceState == null) {
            asked = intent.cameraMode()
            shared = intent.sharedPicture()
        }
        setContent { App(asked, { asked = null }, shared) { shared = null } }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        asked = intent.cameraMode()
        shared = intent.sharedPicture()
    }

    /** Only a picture that the other app gives. A path to a file could point to the private files of this app. */
    private fun Intent.sharedPicture(): Uri? {
        if (action != Intent.ACTION_SEND || type?.startsWith("image/") != true) return null
        return IntentCompat.getParcelableExtra(this, Intent.EXTRA_STREAM, Uri::class.java)?.takeIf { it.scheme == "content" && it.authority?.startsWith(packageName) != true }
    }

    private fun Intent.cameraMode() = when (action) {
        MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA -> CameraMode.PHOTO
        MediaStore.INTENT_ACTION_VIDEO_CAMERA -> CameraMode.VIDEO
        OPEN_MOON -> CameraMode.MOON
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
    val occasion: Occasion? = null,
    /** Look at the place first. The scan then recommends poses. */
    val scan: Boolean = false,
    /** The next photo is a picture of a pose. It goes to the poses, not to the photos. */
    val forPose: Boolean = false,
) : Serializable

@Composable
private fun App(asked: CameraMode?, onAsked: () -> Unit, shared: Uri?, onShared: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val store = remember { PhotoStore(context.applicationContext) }
    val prefs = remember { context.getSharedPreferences("settings", Context.MODE_PRIVATE) }
    val messages = remember { SnackbarHostState() }
    val tabStates = rememberSaveableStateHolder()
    val book = remember { PoseBook(File(context.filesDir, "poses")) }

    var settings by remember { mutableStateOf(prefs.readSettings()) }
    val language = settings.language
    val memory = remember { TipMemory(prefs) }
    val change = { new: AppSettings ->
        // A new choice of the mode starts with all tips again.
        if (new.tips != settings.tips) memory.clear()
        settings = new
        prefs.writeSettings(new)
    }
    val activity = LocalActivity.current
    val plans = remember { Plans(context) }
    DisposableEffect(plans) { onDispose { plans.close() } }
    var paying by remember { mutableStateOf(false) }
    val signer = remember { CapturedReal(context.applicationContext) }
    /** Counts the signed photos, so that the badge appears at once. */
    var signed by remember { mutableIntStateOf(0) }
    var crash by remember { mutableStateOf(CrashLog.exists(context)) }
    LaunchedEffect(Unit) { planAlerts(context, settings) }
    // The screens, from the bottom to the top. The first one that is set, from the top, is visible.
    var tab by rememberSaveable { mutableStateOf(Tab.HOME) }
    var ideaId by rememberSaveable { mutableStateOf<String?>(null) }
    /** The pose library is open for this occasion. */
    var occasion by rememberSaveable { mutableStateOf<Occasion?>(null) }
    var poseId by rememberSaveable { mutableStateOf<String?>(null) }
    var job by rememberSaveable { mutableStateOf(if (settings.openCamera) CameraJob(CameraMode.PHOTO) else null) }
    var changing by rememberSaveable { mutableStateOf(false) }
    /** The new photos of a guided shot. The user selects one. */
    var taken by rememberSaveable { mutableStateOf<Taken?>(null) }
    var viewing by rememberSaveable { mutableStateOf<String?>(null) }
    var editing by rememberSaveable { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    var addingPose by rememberSaveable { mutableStateOf(false) }
    var readingPose by remember { mutableStateOf(false) }
    /** The one-time download of the depth model, 0 to 1. */
    var download by remember { mutableStateOf<Float?>(null) }
    var newPose by remember { mutableStateOf<NewPose?>(null) }
    var myPoseId by rememberSaveable { mutableStateOf<String?>(null) }
    var editTool by remember { mutableStateOf(EditTool.LOOK) }

    fun say(english: String, hindi: String) {
        val text = language.pick(english, hindi)
        scope.launch {
            messages.currentSnackbarData?.dismiss()
            messages.showSnackbar(text)
        }
    }

    suspend fun export(photo: PhotoItem, tell: Boolean) {
        try {
            withContext(Dispatchers.IO) { store.export(photo) }
            if (tell) say("Saved to your gallery.", "गैलरी में सेव हो गई।")
        } catch (_: IOException) {
            say("The gallery did not accept the file. It is safe in this app.", "गैलरी में सेव नहीं हुई। यह इस ऐप में सुरक्षित है।")
        }
    }

    /** Signs a new photo first. Then it goes to the phone gallery too, when the user wants that. */
    fun added(photo: PhotoItem, source: Source? = Source.CAPTURE, original: PhotoItem? = null, edits: Edits? = null): PhotoItem {
        scope.launch {
            if (settings.proof && source != null && !photo.isVideo) {
                if (withContext(Dispatchers.IO) { signer.sign(photo.file, source, original?.file, edits) }) signed++
            }
            if (settings.autoSave && store.canExport) export(photo, tell = false)
        }
        return photo
    }

    val alertQuestion = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { answers ->
        val golden = Manifest.permission.ACCESS_COARSE_LOCATION in answers
        when {
            answers.values.any { !it } -> say("Android did not allow this alert. You can allow it in the phone settings.", "Android ने इसकी अनुमति नहीं दी। फ़ोन की सेटिंग्स में चालू कीजिए।")
            !golden -> settings.copy(moonAlert = true).let { change(it); planAlerts(context, it) }
            else -> saveArea(context) { found ->
                if (found) settings.copy(goldenAlert = true).let { change(it); planAlerts(context, it) }
                else say("Turn the location of the phone on. Then try again.", "फ़ोन की लोकेशन चालू कीजिए। फिर कोशिश कीजिए।")
            }
        }
    }

    fun setAlert(alert: SkyAlert, on: Boolean) {
        val golden = alert == SkyAlert.GOLDEN_HOUR
        if (!on) {
            val new = if (golden) settings.copy(goldenAlert = false) else settings.copy(moonAlert = false)
            change(new)
            return planAlerts(context, new)
        }
        val questions = listOfNotNull(
            Manifest.permission.POST_NOTIFICATIONS.takeIf { Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU },
            Manifest.permission.ACCESS_COARSE_LOCATION.takeIf { golden },
        )
        // Android answers at once when the user allowed it before. An empty list also gives an answer.
        alertQuestion.launch(questions.toTypedArray())
    }

    LaunchedEffect(asked) {
        if (asked != null) {
            changing = false
            taken = null
            viewing = null
            editing = null
            job = CameraJob(asked)
            onAsked()
        }
    }

    fun locked(shot: Shot) = isLocked(shot, plans.offers, plans.owned)

    /** Opens the guide, or the offers when the user must pay for this photo. */
    fun guide(shot: Shot, pack: Pack? = null, ideaId: String? = null) {
        if (locked(shot)) paying = true else job = CameraJob(CameraMode.GUIDED, shot.id, pack, ideaId)
    }

    fun startPack(pack: Pack) {
        val first = pack.shots.first()
        val next = pack.shots.firstOrNull { store.latest(it.id) == null } ?: first
        // A photo from a different pack does not use the free photo of this pack.
        guide(if (locked(next) && !prefs.getBoolean(startedKey(pack), false)) first else next, pack)
    }

    // Poses from an older version, or from a time without the internet, get their 3D shape now.
    LaunchedEffect(Unit) {
        delay(4_000)
        for (pose in book.poses.filter { !it.solid }) {
            try {
                val better = readPose(context, pose.picture)?.takeIf { it.solid } ?: continue
                withContext(Dispatchers.IO) { book.redraw(pose.id, better.outline) }
            } catch (_: IOException) {
                // The old outline stays.
            } catch (_: MlKitException) {
                // The old outline stays.
            }
        }
    }

    /** Reads a pose from a picture. [copy] writes the picture to a file of this app first. */
    fun addPose(copy: (File) -> Unit) {
        if (readingPose) return
        readingPose = true
        scope.launch {
            val source = File(context.cacheDir, "pose-source")
            try {
                withContext(Dispatchers.IO) { copy(source) }
                val found = readPose(context, source) { download = it.takeIf { part -> part < 1f } }
                if (found == null) say("No clear person in this picture. Choose a different one.", "इस तस्वीर में कोई व्यक्ति साफ़ नहीं है। दूसरी चुनिए।") else newPose = found
            } catch (_: IOException) {
                say("The picture did not open.", "तस्वीर नहीं खुली।")
            } catch (_: SecurityException) {
                say("The picture did not open.", "तस्वीर नहीं खुली।")
            } catch (_: MlKitException) {
                say("The app could not read the picture.", "ऐप तस्वीर नहीं पढ़ पाया।")
            } finally {
                source.delete()
                readingPose = false
                download = null
            }
        }
    }

    fun addPose(uri: Uri) = addPose { file ->
        val input = context.contentResolver.openInputStream(uri) ?: throw IOException("Cannot open the picture")
        input.use { from -> file.outputStream().use { from.copyTo(it) } }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> if (uri != null) addPose(uri) }

    LaunchedEffect(shared) {
        if (shared != null) {
            changing = false
            taken = null
            viewing = null
            editing = null
            job = null
            addPose(shared)
            onShared()
        }
    }

    val anyPicture = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            try {
                val photo = withContext(Dispatchers.IO) { store.bringIn(uri, "edit") }
                store.reload()
                editTool = EditTool.BACKGROUND
                viewing = photo.file.name
                editing = photo.file.name
            } catch (_: IOException) {
                say("The picture did not open.", "तस्वीर नहीं खुली।")
            } catch (_: SecurityException) {
                say("The picture did not open.", "तस्वीर नहीं खुली।")
            }
        }
    }

    // Google Play has the scanner. It finds the edges of the paper and makes it straight.
    val paper = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { answer ->
        val found = GmsDocumentScanningResult.fromActivityResultIntent(answer.data) ?: return@rememberLauncherForActivityResult
        scope.launch {
            try {
                val pages = found.pages.orEmpty().map { page -> withContext(Dispatchers.IO) { store.bringIn(page.imageUri, DOCUMENT_ID) } }
                store.reload()
                if (settings.autoSave && store.canExport) pages.forEach { export(it, tell = false) }
                if (pages.isNotEmpty()) tab = Tab.PHOTOS
                val pdf = found.pdf?.uri ?: return@launch
                val text = language.pick("The pages are in your photos.", "पेज आपकी तस्वीरों में हैं।")
                if (messages.showSnackbar(text, language.pick("Send as PDF", "PDF भेजें"), duration = SnackbarDuration.Long) == SnackbarResult.ActionPerformed) sharePdf(context, pdf)
            } catch (_: IOException) {
                say("The pages did not save. Try again.", "पेज सेव नहीं हुए। फिर कोशिश कीजिए।")
            }
        }
    }

    fun scanPaper() {
        val options = GmsDocumentScannerOptions.Builder()
            .setScannerMode(GmsDocumentScannerOptions.SCANNER_MODE_FULL)
            .setGalleryImportAllowed(true)
            .setResultFormats(GmsDocumentScannerOptions.RESULT_FORMAT_JPEG, GmsDocumentScannerOptions.RESULT_FORMAT_PDF)
            .build()
        GmsDocumentScanning.getClient(options).getStartScanIntent(activity ?: return)
            .addOnSuccessListener { paper.launch(IntentSenderRequest.Builder(it).build()) }
            .addOnFailureListener { say("This phone cannot open the scanner. It needs Google Play.", "यह फ़ोन स्कैनर नहीं खोल सकता। Google Play चाहिए।") }
    }

    val placeQuestion = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { yes ->
        if (yes) change(settings.copy(placeTag = true))
        else say("Android did not allow the location. You can allow it in the phone settings.", "Android ने लोकेशन की अनुमति नहीं दी। फ़ोन की सेटिंग्स में चालू कीजिए।")
    }
    fun setPlaceTag(on: Boolean) = if (on) placeQuestion.launch(Manifest.permission.ACCESS_COARSE_LOCATION) else change(settings.copy(placeTag = false))

    val idea = IDEAS.find { it.id == ideaId }
    val posed = guideOf(poseId)
    val made = newPose
    val myPose = book.find(myPoseId)
    val viewed = store.photos.find { it.file.name == viewing }
    val edited = store.photos.find { it.file.name == editing }

    fun back() {
        when {
            edited != null -> editing = null
            viewed != null -> viewing = null
            taken != null -> taken = null
            job != null -> job = null
            changing -> changing = false
            made != null -> newPose = null
            myPose != null -> myPoseId = null
            posed != null -> poseId = null
            occasion != null -> occasion = null
            idea != null -> ideaId = null
            else -> tab = Tab.HOME
        }
    }
    BackHandler(enabled = !saving && (edited != null || viewed != null || job != null || changing || made != null || myPose != null || posed != null || occasion != null || idea != null || tab != Tab.HOME)) { back() }

    val dark = edited != null || viewed != null || job != null
    SystemBars(lightBackground = !dark)
    Box(Modifier.fillMaxSize()) {
        val current = job
        when {
            edited != null -> CameraTheme {
                val preview by produceState<Bitmap?>(null, edited) { value = loadBitmap(edited.file, 1_280) }
                val real by produceState(false, edited, signed) { value = withContext(Dispatchers.IO) { signer.owns(edited.file) } }
                EditScreen(preview, saving, language, real = real, firstTool = editTool, onMask = { photo ->
                    try {
                        findMask(context, photo)
                    } catch (_: MlKitException) {
                        null
                    }
                }, onCancel = { if (!saving) editing = null }, onSave = { edits ->
                    saving = true
                    scope.launch {
                        try {
                            val result = withContext(Dispatchers.Default) {
                                // These changes need much memory, so the photo is a little smaller.
                                val side = if (edits.style != Style.NONE || edits.sharpness > 0f) 2_048 else if (edits.backdrop != null) 3_072 else 4_096
                                val full = loadBitmap(edited.file, side) ?: throw IOException("Cannot read the photo")
                                val mask = if (edits.backdrop != null) findMask(context, full) ?: throw IOException("No subject") else null
                                store.saveEdit(edited, full.applyEdits(edits, titleFont(context), mask) { loadScene(context, it, side) })
                            }
                            store.reload()
                            // Only an honest edit of a signed photo keeps the proof.
                            added(result, Source.CAPTURE.takeIf { real && edits.honest }, edited, edits)
                            editing = null
                            viewing = result.file.name
                            say("Saved as a new photo.", "नई फ़ोटो के रूप में सेव हो गई।")
                        } catch (_: MlKitException) {
                            say("The background did not change. Try again.", "बैकग्राउंड नहीं बदला। फिर कोशिश कीजिए।")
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
                    onShare = { photo, app ->
                        scope.launch {
                            val copy = if (!settings.seal || photo.isVideo) null else withContext(Dispatchers.IO) {
                                // Only a photo with the signature of this camera gets the seal.
                                try { if (signer.owns(photo.file)) sealedCopy(context, photo, titleFont(context)) else null } catch (_: IOException) { null }
                            }
                            share(context, copy ?: photo, app)
                        }
                    },
                    seal = settings.seal,
                    onSeal = { change(settings.copy(seal = it)) },
                    onEdit = {
                        viewing = it.file.name
                        editTool = EditTool.LOOK
                        editing = it.file.name
                    },
                    onSave = { scope.launch { export(it, tell = true) } },
                    signed = signed,
                    isReal = signer::owns,
                    onShareProof = { shareAsFile(context, it) },
                    onCheckProof = {
                        try {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(VERIFY_PAGE)))
                        } catch (_: ActivityNotFoundException) {
                            say("This phone has no browser.", "इस फ़ोन में ब्राउज़र नहीं है।")
                        }
                    },
                    onPose = { photo ->
                        viewing = null
                        job = null
                        addPose { it.outputStream().use { to -> photo.file.inputStream().use { from -> from.copyTo(to) } } }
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
                val mine = book.find(current.shotId)
                val shot = mine?.shot ?: Shots.byId(current.shotId) ?: Shots.portrait
                CameraTheme {
                    // Android can empty the folder for drafts when the app is closed.
                    val choices = taken?.takeIf { new -> new.files.all { it.exists() } }
                    if (choices != null) {
                        ReviewScreen(choices.files, choices.best, shot, current.pack, language, onRetake = { taken = null }, done = store.photos.mapTo(HashSet()) { it.shotId }, real = if (settings.proof) prefs.getInt(REAL_COUNT, 0) + 1 else 0, onKeep = { file ->
                            if (settings.proof) prefs.edit().putInt(REAL_COUNT, prefs.getInt(REAL_COUNT, 0) + 1).apply()
                            val photo = added(store.keep(file, shot.id), if (choices.joined && file == choices.files.first()) Source.JOINED else Source.CAPTURE)
                            taken = null
                            current.pack?.let { prefs.edit().putBoolean(startedKey(it), true).apply() }
                            val next = current.pack?.shots?.firstOrNull { store.latest(it.id) == null }
                            if (next != null && locked(next)) {
                                job = null
                                paying = true
                            } else if (next != null) {
                                job = current.copy(shotId = next.id)
                            } else {
                                job = null
                                ideaId = null
                                poseId = null
                                // After a pose, the user goes back to the poses for the next one.
                                if (occasion == null) tab = Tab.PHOTOS
                                viewing = photo.file.name
                            }
                        })
                    } else {
                        CameraScreen(
                            mode = current.mode,
                            shot = shot,
                            shots = current.pack?.shots ?: (listOfNotNull(mine?.shot) + Shots.all),
                            firstIdea = IDEAS.find { it.id == current.ideaId },
                            reference = mine?.picture,
                            outline = mine?.outline,
                            lastPhoto = store.photos.firstOrNull()?.file,
                            drafts = store.drafts,
                            app = settings,
                            memory = memory,
                            fixedShot = current.pack != null || mine != null || guideOf(current.shotId) != null,
                            canPose = current.pack == null,
                            occasion = current.occasion,
                            startWithPlace = current.scan || current.pack != null && current.pack != Pack.SHOP && current.pack.shots.none { store.latest(it.id) != null },
                            onApp = change,
                            onMode = { job = job?.copy(mode = it) },
                            onShot = {
                                // The camera closes, so that it does not take a photo behind the offers.
                                if (locked(it)) {
                                    job = null
                                    paying = true
                                } else {
                                    job = current.copy(mode = CameraMode.GUIDED, shotId = it.id)
                                }
                            },
                            onClose = { job = null },
                            onLastPhoto = { viewing = store.photos.firstOrNull()?.file?.name },
                            onPhoto = { new ->
                                if (current.forPose && new.mode == CameraMode.PHOTO) {
                                    job = null
                                    addPose { it.outputStream().use { to -> new.files.first().inputStream().use { from -> from.copyTo(to) } } }
                                } else if (new.mode != CameraMode.GUIDED) {
                                    val source = if (new.mode == CameraMode.MOON || new.joined) Source.JOINED else Source.CAPTURE
                                    added(store.keep(new.files.first(), new.mode.photoId, new.raw), source.takeIf { !new.filtered })
                                } else if (job != null) {
                                    // A photo can finish after the user closes the camera. Ignore it then.
                                    taken = new
                                }
                            },
                            onVideo = { added(store.keep(it, CameraMode.VIDEO.photoId)) },
                        )
                    }
                }
            }

            changing -> GalleryTheme { 
                SettingsScreen(
                    settings, store.canExport, change, ::setAlert, ::setPlaceTag, crash,
                    onCrash = {
                        CrashLog.send(context)
                        crash = CrashLog.exists(context)
                    },
                ) { changing = false }
            }

            made != null -> GalleryTheme {
                val usual = language.pick("My pose ${book.poses.size + 1}", "मेरा पोज़ ${book.poses.size + 1}")
                NewPoseScreen(made.outline, made.faces.size, usual, language, onBack = { newPose = null }) { name, start ->
                    newPose = null
                    scope.launch {
                        try {
                            val id = withContext(Dispatchers.IO) { book.add(name, made.faces, made.body, made.picture, made.outline, made.solid) }
                            if (start) job = CameraJob(CameraMode.GUIDED, id) else say("The pose is saved.", "पोज़ सेव हो गया।")
                        } catch (_: IOException) {
                            say("The pose did not save. Try again.", "पोज़ सेव नहीं हुआ। फिर कोशिश कीजिए।")
                        }
                    }
                }
            }

            myPose != null -> GalleryTheme {
                MyPoseScreen(
                    myPose, language, onBack = { myPoseId = null }, onTry = { job = CameraJob(CameraMode.GUIDED, myPose.id) },
                    onRename = {
                        try {
                            book.rename(myPose, it)
                        } catch (_: IOException) {
                            say("The name did not save. Try again.", "नाम सेव नहीं हुआ। फिर कोशिश कीजिए।")
                        }
                    },
                ) {
                    myPoseId = null
                    book.delete(myPose)
                }
            }

            posed != null -> GalleryTheme {
                PoseScreen(posed, language, onBack = { poseId = null }, onTry = { job = CameraJob(CameraMode.GUIDED, posed.id, occasion = occasion) })
            }

            occasion != null -> GalleryTheme {
                val reason = occasion ?: Occasion.STREET
                PosesScreen(
                    reason, remember { Calendar.getInstance().get(Calendar.HOUR_OF_DAY) }, language, onOccasion = { occasion = it }, onGuide = { poseId = it.id },
                    onScan = { job = CameraJob(CameraMode.GUIDED, reason.start.id, occasion = reason, scan = true) }, onBack = { occasion = null }, done = store.photos.mapTo(HashSet()) { it.shotId },
                    mine = book.poses, onAddPose = { addingPose = true }, onMine = { myPoseId = it.id },
                )
            }

            idea != null -> GalleryTheme {
                IdeaScreen(idea, language, onBack = { ideaId = null }, onTry = { guide(idea.shot, ideaId = idea.id) })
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
                                onAddPose = { addingPose = true },
                                poses = book.poses,
                                onMyPose = { myPoseId = it.id },
                                onMoon = { job = CameraJob(CameraMode.MOON) },
                                onPro = { job = CameraJob(CameraMode.PRO) },
                                onPhoto = open,
                                onAllPhotos = { tab = Tab.PHOTOS },
                                onSubject = { guide(Shots.of(it)) },
                                onEditAny = { anyPicture.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                                onScan = ::scanPaper,
                                onOccasion = { occasion = it },
                                onPose = { poseId = it.id },
                            )

                            Tab.IDEAS -> IdeasScreen(language) { ideaId = it.id }
                            Tab.PHOTOS -> PhotosScreen(store.photos, language, open) { job = CameraJob(CameraMode.PHOTO) }
                        }
                    }
                }
            }
        }
        if (readingPose) GalleryTheme { ReadingPose(language, download) }
        if (addingPose) GalleryTheme {
            AddPoseDialog(
                language,
                onCamera = {
                    addingPose = false
                    job = CameraJob(CameraMode.PHOTO, forPose = true)
                    say("Take a photo of the pose.", "पोज़ की फ़ोटो लीजिए।")
                },
                onLibrary = {
                    addingPose = false
                    picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
            ) { addingPose = false }
        }
        if (paying) GalleryTheme {
            PlansDialog(plans.offers, language, onBuy = { offer -> activity?.let { plans.buy(it, offer) }; paying = false }) { paying = false }
        }
        GalleryTheme { SnackbarHost(messages, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = BarSpace)) }
    }
}

/** Remembers that the user kept a photo of this pack. */
private fun startedKey(pack: Pack) = "started-${pack.name}"

/** Loads a photo that the app can edit. [longSide] limits the size, to keep the memory use safe. */
/** The number of real photos that the user kept. */
private const val REAL_COUNT = "realPhotos"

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
