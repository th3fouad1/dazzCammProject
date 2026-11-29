package com.vintagelab.camera.ui

import android.Manifest
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vintagelab.camera.editor.EditorPhase
import com.vintagelab.camera.editor.EditorScreen
import com.vintagelab.camera.editor.EditorViewModel
import com.vintagelab.camera.gallery.GalleryScreen
import com.vintagelab.camera.gallery.GalleryViewModel
import com.vintagelab.camera.video.RecordingPhase

/** Routes (DESIGN section 3.2). */
enum class Screen { Camera, Licenses, Gallery, Editor, Pro }

@Composable
fun AppRoot(vm: CameraViewModel, editor: EditorViewModel, gallery: GalleryViewModel, onScreen: (Screen) -> Unit = {}) {
    val state by vm.state.collectAsStateWithLifecycle()
    val editorState by editor.state.collectAsStateWithLifecycle()
    val galleryState by gallery.state.collectAsStateWithLifecycle()
    var screen by rememberSaveable { mutableStateOf(Screen.Camera) }
    var editorReturn by rememberSaveable { mutableStateOf(Screen.Camera) }
    var galleryFocus by remember { mutableStateOf<Uri?>(null) }
    var handledAudioRequest by rememberSaveable { mutableStateOf(0L) }
    val owner = LocalLifecycleOwner.current
    val activity = androidx.activity.compose.LocalActivity.current
    val monetize = com.vintagelab.camera.monetize.rememberMonetize()
    val entitlements by monetize.entitlements.state.collectAsStateWithLifecycle()
    val privacyRequired by monetize.ads.privacyOptionsRequired.collectAsStateWithLifecycle()
    val adConfig by monetize.remote.config.collectAsStateWithLifecycle()
    val remoteApp by monetize.remote.app.collectAsStateWithLifecycle()
    val context = androidx.compose.ui.platform.LocalContext.current
    var proReturn by rememberSaveable { mutableStateOf(Screen.Camera) }
    onScreen(screen)

    fun openPro() {
        proReturn = if (screen == Screen.Pro) proReturn else screen
        if (!adConfig.allFree) screen = Screen.Pro
    }

    fun showGallery(focus: Uri?) {
        galleryFocus = focus
        gallery.refresh()
        screen = Screen.Gallery
    }

    fun busy() = state.recording.phase.let { it == RecordingPhase.Starting || it == RecordingPhase.Recording || it == RecordingPhase.Stopping } ||
        state.boostProgress != null || state.captureState != CaptureState.Idle || state.developing > 0

    // Remote Config `all_free`: nothing Pro is shown anywhere; a Pro screen already open goes back.
    LaunchedEffect(adConfig.allFree, screen) { if (adConfig.allFree && screen == Screen.Pro) screen = proReturn }

    /** SPEC 4.2: opening the gallery is a navigation action that may show a paced interstitial first (never mid-capture). */
    fun openGallery(focus: Uri?) {
        if (busy()) showGallery(focus) else monetize.ads.onNavigation(activity) { showGallery(focus) }
    }

    // The picker is registered here (not inside a menu): it must outlive the menu that launched it.
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            editorReturn = if (screen == Screen.Gallery) Screen.Gallery else Screen.Camera
            editor.openImport(uri)
            screen = Screen.Editor
        }
    }
    val audioPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        vm.onIntent(CameraIntent.RecordAudioPermissionResult(granted))
    }
    LaunchedEffect(state.audioPermissionRequestSeq) {
        val seq = state.audioPermissionRequestSeq
        if (seq > handledAudioRequest) {
            handledAudioRequest = seq
            audioPermission.launch(Manifest.permission.RECORD_AUDIO)
        }
    }
    val launchPicker = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }

    // After process death the editor has no photo: go back to the camera.
    LaunchedEffect(screen, editorState.phase) {
        if (screen == Screen.Editor && editorState.phase == EditorPhase.Idle) screen = Screen.Camera
    }
    // Back on the camera: the newest photo may have changed (saved by the editor, deleted in the gallery).
    LaunchedEffect(screen) { if (screen == Screen.Camera) vm.refreshLastShot() }
    // A photo developed by the editor opens in the viewer.
    LaunchedEffect(editor) {
        editor.savedPhotos.collect { uri ->
            // The editor stays on screen under the ad: closing it first would flash the camera (and bind it) behind the ad.
            monetize.ads.onNavigation(activity) {
                editor.close()
                showGallery(uri)
            }
        }
    }

    com.vintagelab.camera.config.ConfigGates(remoteApp) {
        when (screen) {
            Screen.Licenses -> LicensesScreen(onBack = { screen = Screen.Camera })
            Screen.Pro -> com.vintagelab.camera.monetize.ProScreen(lookCount = vm.lookCount(), onBack = { screen = proReturn })
            Screen.Gallery -> GalleryScreen(
                gallery, galleryState, galleryFocus,
                onBack = { screen = Screen.Camera },
                onImport = launchPicker,
                onRedevelop = { id ->
                    editorReturn = Screen.Gallery
                    editor.openNegative(id)
                    screen = Screen.Editor
                },
                onPhotoDeleted = {},
            )
            Screen.Editor -> EditorScreen(editor, editorState, onBack = {
                editor.close()
                screen = editorReturn
            }, onPro = ::openPro)
            Screen.Camera -> {
                val nav = CameraNav(
                    onLicenses = { screen = Screen.Licenses },
                    onGallery = ::openGallery,
                    onImport = launchPicker,
                    onPro = ::openPro,
                    pro = entitlements.pro,
                    showProBanner = adConfig.showProBanner && !adConfig.allFree,
                    proVisible = !adConfig.allFree,
                    // Leaving the camera picker to shoot is a navigation action: a paced interstitial may show first.
                    onStartShooting = { if (!busy()) monetize.ads.onNavigation(activity) {} },
                    onPrivacy = if (privacyRequired && activity != null) ({ monetize.ads.showPrivacyOptions(activity) }) else null,
                onPrivacyPolicy = remoteApp.legal.privacyPolicyUrl.takeIf { it.startsWith("https://") }
                    ?.let { url -> { com.vintagelab.camera.config.openUrl(context, url) } },
                onContact = remoteApp.legal.contactEmail.takeIf { '@' in it }?.let { mail -> { com.vintagelab.camera.config.openUrl(context, "mailto:$mail") } },
                )
                PermissionGate(state, vm::onIntent, nav) {
                    CameraScreen(
                        state = state,
                        onIntent = vm::onIntent,
                        previewHost = vm.previewHost,
                        onAttach = { vm.attach(owner) },
                        onDetach = { vm.detach(owner) },
                        onScreenFlash = vm::setScreenFlash,
                        nav = nav,
                    )
                }
            }
        }
    }
}
