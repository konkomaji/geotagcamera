package com.geotagcamera.geotagginglocationonphoto.ui.capture

import androidx.compose.runtime.derivedStateOf
import com.geotagcamera.geotagginglocationonphoto.i18n.tr
import com.geotagcamera.geotagginglocationonphoto.ui.common.thumbnailRequest
import com.geotagcamera.geotagginglocationonphoto.util.AppErrors
import android.Manifest
import android.app.Activity
import android.content.ClipData
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.net.Uri
import android.hardware.display.DisplayManager
import android.util.Rational
import android.util.Size
import android.view.OrientationEventListener
import android.view.Surface
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.AspectRatio
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageCapture
import androidx.camera.core.Preview
import androidx.camera.core.UseCase
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.camera.core.UseCaseGroup
import androidx.camera.core.SessionConfig
import androidx.camera.extensions.ExtensionSessionConfig
import androidx.camera.camera2.interop.applyCamera2InteropAsync
import androidx.camera.core.ViewPort
import androidx.camera.extensions.ExtensionMode
import androidx.camera.extensions.ExtensionsManager
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.material3.ripple
import com.geotagcamera.geotagginglocationonphoto.ui.theme.pressScale
import com.geotagcamera.geotagginglocationonphoto.ui.theme.rememberPressScale
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.FlashAuto
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.GridOff
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material.icons.filled.Timer10
import androidx.compose.material.icons.filled.Timer3
import androidx.compose.material.icons.filled.TimerOff
import androidx.compose.material.icons.filled.LocationOff
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.outlined.BatterySaver
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.NoPhotography
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.geotagcamera.geotagginglocationonphoto.stamp.StampAnchor
import com.geotagcamera.geotagginglocationonphoto.stamp.StampOverlay
import com.geotagcamera.geotagginglocationonphoto.stamp.StampTemplate
import com.geotagcamera.geotagginglocationonphoto.ui.common.anchorForFraction
import com.geotagcamera.geotagginglocationonphoto.ui.permissions.CAPTURE_PERMISSIONS
import com.geotagcamera.geotagginglocationonphoto.ui.permissions.hasCameraPermission
import com.geotagcamera.geotagginglocationonphoto.ui.permissions.hasLocationPermission
import com.geotagcamera.geotagginglocationonphoto.ui.permissions.openAppSettings
import com.geotagcamera.geotagginglocationonphoto.ui.review.ReviewScreen
import com.geotagcamera.geotagginglocationonphoto.ui.theme.GeoTagChromeTheme
import androidx.compose.ui.graphics.drawscope.rotate
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import android.os.SystemClock
import com.geotagcamera.geotagginglocationonphoto.data.BatterySaver
import com.geotagcamera.geotagginglocationonphoto.i18n.trn
import com.geotagcamera.geotagginglocationonphoto.ui.settings.StampControls
import com.geotagcamera.geotagginglocationonphoto.ui.theme.Motion
import com.geotagcamera.geotagginglocationonphoto.util.PowerState
import kotlinx.coroutines.suspendCancellableCoroutine
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ensureActive
import kotlin.math.roundToInt
import com.geotagcamera.geotagginglocationonphoto.ui.theme.ChromeTokens
import com.geotagcamera.geotagginglocationonphoto.ui.theme.ProofColors

// Chrome tokens (design system section 03). Only the shutter is ever a filled control.
private val ChromeBase = ChromeTokens.Base
private val Glass = ChromeTokens.Glass
private val GlassBorder = ChromeTokens.GlassBorder
private val Ink = ChromeTokens.Ink
private val InkMuted = ChromeTokens.InkMuted
private val AccentVerified = ProofColors.Verified
private val AccentPending = ProofColors.Pending
private val AccentTamper = ProofColors.Tamper

/** Caps the saved photo at ~12 MP: plenty for evidence, and a 50 MP decode would not fit in memory. */
private val MAX_CAPTURE_4_3 = Size(4032, 3024)
private val MAX_CAPTURE_16_9 = Size(4032, 2268)

/** Zoom chip + shutter row, with breathing room. The frame shrinks before these do. */
private val MIN_CONTROLS_HEIGHT = 196.dp

/** Space kept above and below the measured controls in portrait. */
private val CONTROLS_BREATHING = 8.dp

/** Portrait top bar (flash, ratio, grid, timer, settings) below the status bar. */
// Same as the stock camera on the test phone: the 4:3 frame starts right under a 52 dp bar.
private val TOP_BAR_HEIGHT = 52.dp

@Composable
fun CaptureScreen(
    onOpenGallery: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    viewModel: CaptureViewModel = viewModel()
) {
    val context = LocalContext.current
    var hasCamera by remember { mutableStateOf(hasCameraPermission(context)) }
    var hasLocation by remember { mutableStateOf(hasLocationPermission(context)) }
    // True once the system stops showing the dialog ("Don't ask again" or two denials).
    var cameraBlocked by remember { mutableStateOf(false) }
    var locationBlocked by remember { mutableStateOf(false) }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        hasCamera = hasCameraPermission(context)
        hasLocation = hasLocationPermission(context)
        val activity = context.findActivity()
        if (activity != null) {
            cameraBlocked = !hasCamera &&
                !ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.CAMERA)
            locationBlocked = !hasLocation &&
                !ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.ACCESS_FINE_LOCATION)
        }
    }

    // Ask once per visit to the camera, not on every return from another tab:
    // repeated prompts turn a single "no" into a permanent block on API 30+.
    var askedForPermissions by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!askedForPermissions && (!hasCamera || !hasLocation)) {
            askedForPermissions = true
            launcher.launch(CAPTURE_PERMISSIONS)
        }
    }
    // Back from system Settings with a permission flipped: pick it up immediately.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        hasCamera = hasCameraPermission(context)
        hasLocation = hasLocationPermission(context)
    }

    GeoTagChromeTheme {
        if (hasCamera) {
            CameraContent(
                viewModel = viewModel,
                hasLocation = hasLocation,
                onRequestLocation = {
                    if (locationBlocked) openAppSettings(context) else launcher.launch(CAPTURE_PERMISSIONS)
                },
                onOpenGallery = onOpenGallery,
                onOpenSettings = onOpenSettings
            )
        } else {
            CameraPermissionScreen(
                blocked = cameraBlocked,
                onRequest = { launcher.launch(CAPTURE_PERMISSIONS) },
                onOpenSettings = { openAppSettings(context) },
                onOpenGallery = onOpenGallery
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CameraContent(
    viewModel: CaptureViewModel,
    hasLocation: Boolean,
    onRequestLocation: () -> Unit,
    onOpenGallery: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val locationChip by viewModel.locationChip.collectAsStateWithLifecycle()
    // Not read here: with the bearing on it changes at every degree, and reading it here redrew the whole camera screen.
    val liveSpecState = viewModel.liveSpec.collectAsStateWithLifecycle()
    val lastCaptureUri by viewModel.lastCaptureUri.collectAsStateWithLifecycle()
    val autoDismiss by viewModel.autoDismissReview.collectAsStateWithLifecycle()
    val activeProject by viewModel.activeProject.collectAsStateWithLifecycle()
    val captureNote by viewModel.captureNote.collectAsStateWithLifecycle()
    val projects by viewModel.projects.collectAsStateWithLifecycle()
    var showContextSheet by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    val configuration = LocalConfiguration.current
    // Phones keep the camera screen portrait, like the stock camera: the layout
    // never jumps, only the icons and the live stamp turn with the phone.
    // Tablets and unfolded foldables keep free rotation and the side-rail layout.
    val compactWindow = configuration.smallestScreenWidthDp < 600
    DisposableEffect(compactWindow) {
        val activity = context.findActivity()
        val before = activity?.requestedOrientation
        if (compactWindow) activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        onDispose { if (before != null) activity.requestedOrientation = before }
    }
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    var lensFacing by remember { mutableStateOf(CameraSelector.DEFAULT_BACK_CAMERA) }
    var hasFrontCamera by remember { mutableStateOf(false) }
    val flashMode by viewModel.flashMode.collectAsStateWithLifecycle()
    val bestQuality by viewModel.bestQuality.collectAsStateWithLifecycle()
    val lowLightBoost by viewModel.lowLightBoost.collectAsStateWithLifecycle()
    val shotProgress by viewModel.shotProgress.collectAsStateWithLifecycle()
    var aspect by remember { mutableStateOf(CaptureAspect.RATIO_4_3) }
    // The grid button cycles off -> grid -> grid + level.
    var gridMode by rememberSaveable { mutableIntStateOf(GRID_ON) }
    val gridOn = gridMode != GRID_OFF
    // Self-timer: 0, 3 or 10 s. A press during the countdown cancels it.
    var timerSeconds by rememberSaveable { mutableIntStateOf(0) }
    var countdown by remember { mutableStateOf<Int?>(null) }
    var countdownJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    // Focus and exposure held at the tapped point until the next tap.
    var focusLocked by remember { mutableStateOf(false) }
    // Pro controls (white balance, manual exposure, manual focus): plain camera only,
    // back to auto when the lens changes.
    var proCaps by remember { mutableStateOf<ProCaps?>(null) }
    // PRO is a mode of the row, not a sheet: the picture stays visible while a value changes.
    var proMode by rememberSaveable { mutableStateOf(false) }
    var proDial by rememberSaveable { mutableIntStateOf(0) }
    val autoValues = remember { AutoValues() }
    // The open button of the top bar, or null.
    var barOpen by remember { mutableStateOf<Int?>(null) }
    var showStampSheet by remember { mutableStateOf(false) }
    val stampFields by viewModel.stampFields.collectAsStateWithLifecycle()
    var modeNudge by remember { mutableIntStateOf(0) }
    // Seconds a night photo still needs the phone to be still, when the camera says so.
    var holdSeconds by remember { mutableStateOf<Int?>(null) }
    // Battery saver: after 30 s without a touch the camera rests; a touch, the shutter or a volume key wakes it.
    val power by viewModel.power.collectAsStateWithLifecycle()
    val saverMode by viewModel.batterySaver.collectAsStateWithLifecycle()
    val calm = power.saving
    var resting by remember { mutableStateOf(false) }
    var waking by remember { mutableStateOf(false) }
    var shootOnWake by remember { mutableStateOf(false) }
    val lastTouch = remember { longArrayOf(SystemClock.elapsedRealtime()) }
    // The calmer preview needs a new binding, so it changes only between photos.
    var calmPreview by remember { mutableStateOf(calm) }
    LaunchedEffect(calm, uiState, countdown == null) {
        if (uiState is CaptureUiState.Idle && countdown == null) calmPreview = calm
    }
    var camera by remember { mutableStateOf<Camera?>(null) }
    var zoomRatio by remember { mutableFloatStateOf(1f) }
    var minZoom by remember { mutableFloatStateOf(1f) }
    var maxZoom by remember { mutableFloatStateOf(1f) }
    var reticle by remember { mutableStateOf<Offset?>(null) }
    var dragAnchor by remember { mutableStateOf<StampAnchor?>(null) }
    // What this phone's camera can actually do, read after binding.
    var hasFlash by remember { mutableStateOf(false) }
    var extensionsManager by remember { mutableStateOf<ExtensionsManager?>(null) }
    var availableModes by remember { mutableStateOf(listOf(ExtensionMode.NONE)) }
    var cameraMode by remember { mutableIntStateOf(ExtensionMode.NONE) }
    val front = lensFacing == CameraSelector.DEFAULT_FRONT_CAMERA
    val proOn = proMode && proCaps != null && cameraMode == ExtensionMode.NONE
    val pro = viewModel.proStates[front] ?: ProState()
    var frameSize by remember { mutableStateOf(IntSize.Zero) }
    // Portrait Full: the screen's own width / height, set by the layout (0 = unknown).
    var fullFrameRatio by remember { mutableFloatStateOf(0f) }
    // False while the portrait frame animates to a new ratio: binding waits for the end,
    // or every animation step inside the ratio tolerance would rebind the camera.
    var frameSettled by remember { mutableStateOf(true) }
    // Exposure compensation, shown for a few seconds after tap-to-focus.
    var exposureIndex by remember { mutableIntStateOf(0) }
    var exposureVisibleAt by remember { mutableLongStateOf(0L) }

    val previewView = remember {
        PreviewView(context).apply {
            // The viewfinder box has exactly the capture's aspect ratio, so
            // FILL_CENTER shows the same framing the saved photo gets (and for
            // 1:1 the same centre crop the pipeline applies).
            scaleType = PreviewView.ScaleType.FILL_CENTER
            // TextureView-backed preview re-attaches without the ~1-2s black flash
            // a SurfaceView shows when returning to this screen from another tab.
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
    }

    val imageCapture = remember(aspect, bestQuality) {
        ImageCapture.Builder()
            .setResolutionSelector(captureResolution(aspect))
            // Settings > Capture "Best photo quality": the camera's full processing
            // instead of the fastest shot.
            .setCaptureMode(
                if (bestQuality == true) ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY
                else ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY
            )
            .build()
    }

    // Keep the saved photo upright however the phone is held, including with
    // system auto-rotate off (the activity doesn't rotate then, so the display
    // rotation alone would be wrong). The same reading turns the on-screen
    // icons so they stay upright, like the stock camera.
    var deviceRotation by remember { mutableIntStateOf(Surface.ROTATION_0) }
    val displayRotation = rememberDisplayRotation()
    // With auto-rotate on, the UI already turns with the phone, so the screen's
    // rotation is the truth for the photo, the frame and the icons alike. Only
    // with auto-rotate off does the motion sensor decide how the photo is saved.
    var autoRotate by remember { mutableStateOf(isAutoRotateOn(context)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { autoRotate = isAutoRotateOn(context) }
    val captureRotation = if (autoRotate && !compactWindow) displayRotation else deviceRotation
    LaunchedEffect(imageCapture, captureRotation) { imageCapture.targetRotation = captureRotation }
    LaunchedEffect(lensFacing, captureRotation) { viewModel.setCameraPose(lensFacing == CameraSelector.DEFAULT_FRONT_CAMERA, captureRotation) }
    DisposableEffect(imageCapture) {
        val listener = object : OrientationEventListener(context) {
            override fun onOrientationChanged(degrees: Int) {
                if (degrees == ORIENTATION_UNKNOWN) return
                deviceRotation = steadyRotation(degrees, deviceRotation)
            }
        }
        if (listener.canDetectOrientation()) listener.enable()
        onDispose { listener.disable() }
    }

    val iconAngle = animateFloatAsState(
        targetValue = uprightAngle(captureRotation, displayRotation),
        animationSpec = tween(250),
        label = "iconAngle"
    )
    // Read in the draw phase only: the animation never recomposes the screen.
    val iconRotation = Modifier.graphicsLayer { rotationZ = iconAngle.value }
    // The live stamp turns too, so it shows exactly where it will sit on the
    // saved (rotated) photo. Cross-faded, not turned: its frame swaps width and height.
    val stampAngle = uprightAngle(captureRotation, displayRotation)

    // Freeze-frame: on a ratio or lens change, the last preview frame stays on
    // screen (centre-cropped into the animating frame) until the rebound camera
    // streams again, so there is never a black flash or a stretched frame.
    // Coming back from another tab starts on the frame the camera showed when it was left.
    var frozenFrame by remember { mutableStateOf(viewModel.takeLastFrame()) }
    DisposableEffect(previewView) {
        onDispose { viewModel.keepLastFrame(previewView.halfSizeFrame()) }
    }
    fun freeze() {
        if (frozenFrame == null) frozenFrame = previewView.halfSizeFrame()
    }
    DisposableEffect(previewView, lifecycleOwner) {
        val observer = androidx.lifecycle.Observer<PreviewView.StreamState> { state ->
            if (state == PreviewView.StreamState.STREAMING) frozenFrame = null
        }
        previewView.previewStreamState.observe(lifecycleOwner, observer)
        onDispose { previewView.previewStreamState.removeObserver(observer) }
    }
    LaunchedEffect(frozenFrame) {
        // Never leave a stale frame up if the camera fails to come back.
        if (frozenFrame != null) { delay(2500); frozenFrame = null }
    }

    val shutterScale = remember { Animatable(1f) }
    val shutterFlash = remember { Animatable(0f) }
    val corners = remember { Animatable(0f) }

    // Location streams only while this screen is at least STARTED.
    LaunchedEffect(lifecycleOwner, hasLocation, resting) {
        if (!resting) lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) { viewModel.trackLocation(hasLocation) }
    }

    LaunchedEffect(flashMode, imageCapture, hasFlash) {
        imageCapture.flashMode = if (hasFlash && flashMode != FLASH_TORCH) flashMode else ImageCapture.FLASH_MODE_OFF
    }

    var provider by remember { mutableStateOf<ProcessCameraProvider?>(null) }
    // Exactly the use cases this screen bound, so rebinding and leaving only
    // ever touch our own (never another Capture entry's).
    val bound = remember { BoundUseCases() }
    var boundKey by remember { mutableStateOf<List<Any>?>(null) }
    var modesLens by remember { mutableStateOf<CameraSelector?>(null) }
    val latestFrame by rememberUpdatedState(frameSize)
    // Rebind on a meaningful frame-shape change only, not on every pixel of layout.
    val frameShape = if (frameSize.height > 0) ((frameSize.width * 100f) / frameSize.height).roundToInt() else 0
    LaunchedEffect(lensFacing, imageCapture, cameraMode, frameShape, displayRotation, frameSettled, resting, calmPreview) {
        if (resting) {
            camera = null
            boundKey = null
            provider?.let { bound.unbindFrom(it) }
            return@LaunchedEffect
        }
        val frame = latestFrame
        if (frame.width <= 0 || frame.height <= 0) return@LaunchedEffect
        // Wait for the saved capture mode, or the camera would bind twice on start.
        if (bestQuality == null) return@LaunchedEffect
        if (!isLandscape && !frameSettled) return@LaunchedEffect
        // Right after an aspect change the frame is still the old shape for one
        // layout pass; wait for it instead of binding twice.
        (viewfinderRatio(aspect, isLandscape) ?: fullFrameRatio.takeIf { !isLandscape && it > 0f })?.let { expected ->
            if (kotlin.math.abs(frame.width.toFloat() / frame.height - expected) > 0.03f) return@LaunchedEffect
        }
        val p = try {
            context.getCameraProvider()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            snackbarHostState.showSnackbar(tr("The camera isn't available right now."))
            return@LaunchedEffect
        }
        provider = p
        hasFrontCamera = runCatching { p.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA) }.getOrDefault(false)

        // The layout can settle a second time in the same shape (the mode row appearing); that needs no new binding.
        val bindKey = listOf(lensFacing, imageCapture, cameraMode, frameShape, displayRotation, calmPreview)
        val alreadyBound = camera != null && bindKey == boundKey

        /** The phone maker's modes: offered only if this camera stack provides them. */
        suspend fun loadModes(): ExtensionsManager? {
            val manager = extensionsManager ?: try {
                context.getExtensionsManager(p).also { extensionsManager = it }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                null
            }
            ensureActive()
            availableModes = listOf(ExtensionMode.NONE) + NATIVE_MODES.filter { mode ->
                manager != null && runCatching { manager.isExtensionAvailable(lensFacing, mode) }.getOrDefault(false)
            }
            modesLens = lensFacing
            return manager
        }
        if (alreadyBound) {
            // The settling may have interrupted the mode check of the first binding.
            if (modesLens != lensFacing) loadModes()
            return@LaunchedEffect
        }
        // Plain photo mode opens the camera first and asks for the modes after, so the picture comes sooner.
        val ext = if (cameraMode == ExtensionMode.NONE) null else loadModes()
        if (cameraMode != ExtensionMode.NONE && cameraMode !in availableModes) {
            cameraMode = ExtensionMode.NONE
            return@LaunchedEffect
        }
        val preview = Preview.Builder()
            .setResolutionSelector(previewResolution(aspect))
            .apply {
                if (cameraMode == ExtensionMode.NONE) {
                    report(autoValues)
                    if (calmPreview) calmFrameRate(p, lensFacing)?.let { setTargetFrameRate(it) }
                }
            }
            .build()
            .also { it.surfaceProvider = previewView.surfaceProvider }
        // The ViewPort is the on-screen frame: CameraX crops the saved photo to
        // exactly this region, for every ratio including 1:1 and Full.
        val viewPort = ViewPort.Builder(Rational(frame.width, frame.height), displayRotation)
            .setScaleType(ViewPort.FILL_CENTER)
            .build()
        // The phone maker's modes bind as an extension session; the plain camera as a use case group.
        val extensionSession = if (cameraMode != ExtensionMode.NONE && ext != null) {
            ExtensionSessionConfig(cameraMode, ext, listOf(preview, imageCapture), viewPort)
        } else null
        // Drop the old camera first: while the session is closing (the phone
        // maker's Night/HDR extensions can take long to close), taps, pinch and
        // exposure must not call into it, or the UI thread waits on it (ANR).
        camera = null
        val result = runCatching {
            bound.unbindFrom(p)
            if (extensionSession != null) {
                p.bindToLifecycle(lifecycleOwner, lensFacing, extensionSession).also { bound.set(extensionSession) }
            } else {
                val group = UseCaseGroup.Builder()
                    .setViewPort(viewPort)
                    .addUseCase(preview)
                    .addUseCase(imageCapture)
                    .build()
                p.bindToLifecycle(lifecycleOwner, lensFacing, group).also { bound.set(preview, imageCapture) }
            }
        }
        result.onSuccess { cam ->
            camera = cam
            boundKey = bindKey
            hasFlash = cam.cameraInfo.hasFlashUnit()
            exposureIndex = cam.cameraInfo.exposureState.exposureCompensationIndex
            val zs = cam.cameraInfo.zoomState.value
            minZoom = zs?.minZoomRatio ?: 1f
            maxZoom = zs?.maxZoomRatio ?: 1f
            zoomRatio = zs?.zoomRatio ?: 1f
            proCaps = readProCaps(runCatching { p.getCameraInfo(lensFacing) }.getOrDefault(cam.cameraInfo))?.takeIf { it.any }
        }.onFailure {
            proCaps = null
            camera = null
            when {
                cameraMode != ExtensionMode.NONE -> cameraMode = ExtensionMode.NONE
                lensFacing != CameraSelector.DEFAULT_BACK_CAMERA -> lensFacing = CameraSelector.DEFAULT_BACK_CAMERA
                else -> snackbarHostState.showSnackbar(tr("Couldn't open the camera. Close other camera apps and try again."))
            }
        }
        if (result.isSuccess && cameraMode == ExtensionMode.NONE) loadModes()
    }
    DisposableEffect(Unit) {
        onDispose { provider?.let { bound.unbindFrom(it) } }
    }

    LaunchedEffect(reticle) {
        if (reticle != null) {
            delay(1200)
            reticle = null
        }
    }

    LaunchedEffect(Unit) {
        viewModel.notices.collect { snackbarHostState.showSnackbar(it) }
    }

    LaunchedEffect(uiState) {
        val state = uiState
        if (state is CaptureUiState.Error) {
            // Shown by the notices collector: acknowledging restarts this effect, which would close a snackbar opened here.
            viewModel.notice(state.message)
            viewModel.acknowledgeMessage()
        }
    }

    // Auto-dismiss the review takeover if the user turned it on (off by default).
    LaunchedEffect(uiState, autoDismiss) {
        if (autoDismiss && uiState is CaptureUiState.Review) {
            // Count only time this screen is in front: the share sheet pauses it,
            // and closing the review under an open share sheet lost the photo's context.
            lifecycleOwner.lifecycle.currentStateFlow.collectLatest { state ->
                if (state.isAtLeast(Lifecycle.State.RESUMED)) {
                    delay(4000)
                    viewModel.dismissReview()
                }
            }
        }
    }

    fun applyZoom(target: Float) {
        val clamped = target.coerceIn(minZoom, maxZoom)
        zoomRatio = clamped
        camera?.let { runCatching { it.cameraControl.setZoomRatio(clamped) } }
    }

    // Gravity sensor for the level and for recording how the phone was held.
    // Held outside composition state reads: only the level's draw phase reads it.
    val gravity = remember { mutableStateOf<FloatArray?>(null) }
    DisposableEffect(Unit) {
        val sm = context.getSystemService(Context.SENSOR_SERVICE) as? android.hardware.SensorManager
        val sensor = sm?.getDefaultSensor(android.hardware.Sensor.TYPE_GRAVITY)
            ?: sm?.getDefaultSensor(android.hardware.Sensor.TYPE_ACCELEROMETER)
        val listener = object : android.hardware.SensorEventListener {
            override fun onSensorChanged(e: android.hardware.SensorEvent) { gravity.value = e.values.copyOf(3) }
            override fun onAccuracyChanged(s: android.hardware.Sensor?, a: Int) {}
        }
        if (sm != null && sensor != null) sm.registerListener(listener, sensor, android.hardware.SensorManager.SENSOR_DELAY_UI)
        onDispose { sm?.unregisterListener(listener) }
    }
    val currentDisplayRotation by rememberUpdatedState(displayRotation)
    /** Gravity in screen axes (x right, y up), so tablets that rotate read correctly too. */
    fun screenGravity(): FloatArray? = gravity.value?.let { g -> toScreenAxes(g, currentDisplayRotation) }

    val takeShot: () -> Unit = {
        if (calm) scope.launch {
            // Battery saver: a fade instead of movement.
            shutterFlash.snapTo(0.35f)
            shutterFlash.animateTo(0f, tween(260))
        } else {
            scope.launch {
                shutterScale.animateTo(0.86f, tween(80))
                shutterScale.animateTo(1f, tween(200, easing = Motion.EaseOut))
            }
            scope.launch {
                corners.snapTo(0f)
                corners.animateTo(1f, tween(460, easing = LinearEasing))
            }
        }
        if (cameraMode != ExtensionMode.NONE) scope.launch {
            val ms = runCatching { imageCapture.realtimeCaptureLatencyEstimate.captureLatencyMillis }.getOrDefault(-1L)
            if (ms in 1_000L..60_000L) for (s in ((ms + 999) / 1000).toInt() downTo 1) {
                holdSeconds = s
                delay(1000)
                if (viewModel.uiState.value !is CaptureUiState.Processing) break
            }
            holdSeconds = null
        }
        val tilt = screenGravity()?.let { Tilt.fromGravity(it[0], it[1], it[2]) }
        viewModel.capture(imageCapture, aspect, mirror = lensFacing == CameraSelector.DEFAULT_FRONT_CAMERA, tilt = tilt)
    }
    val onShutter: () -> Unit = {
        lastTouch[0] = SystemClock.elapsedRealtime()
        barOpen = null
        when {
            resting || waking -> { resting = false; waking = true; shootOnWake = true }
            // Every photo needs its location: say so before the shot, not after it.
            !hasLocation -> {
                viewModel.notice(tr("Allow location first: the stamp needs it for every photo."))
                onRequestLocation()
            }
            countdown != null -> { countdownJob?.cancel(); countdown = null }
            timerSeconds == 0 -> takeShot()
            else -> countdownJob = scope.launch {
                try {
                    for (s in timerSeconds downTo 1) { countdown = s; delay(1000) }
                } finally {
                    countdown = null
                }
                if (viewModel.uiState.value is CaptureUiState.Idle) takeShot()
            }
        }
    }

    // Torch: the flash button's fourth step, a constant light for dark spaces.
    LaunchedEffect(flashMode, camera, hasFlash) {
        camera?.let { cam -> runCatching { cam.cameraControl.enableTorch(hasFlash && flashMode == FLASH_TORCH) } }
    }
    // A rebind starts with focus and exposure free again.
    LaunchedEffect(camera) { focusLocked = false }
    // Re-sent after every bind: a new session starts from the camera's auto settings.
    LaunchedEffect(camera, pro, proOn, proCaps) {
        val cam = camera ?: return@LaunchedEffect
        val caps = proCaps ?: return@LaunchedEffect
        if (cameraMode == ExtensionMode.NONE) applyPro(cam, if (proOn) pro else ProState(), caps)
    }
    val proActive = proOn && !pro.isAuto

    // Low-light boost (Android 15+ cameras that offer it): only with the plain camera
    // and the flash off, since a flash or torch already lights the scene.
    val lowLightWanted = lowLightBoost && cameraMode == ExtensionMode.NONE && (!hasFlash || flashMode == ImageCapture.FLASH_MODE_OFF)
    var lowLightActive by remember { mutableStateOf(false) }
    DisposableEffect(camera, lowLightWanted) {
        val cam = camera
        val supported = cam != null && runCatching { cam.cameraInfo.isLowLightBoostSupported }.getOrDefault(false)
        // Async: the result is read from the state below, never waited for on this thread.
        if (cam != null && supported) runCatching { cam.cameraControl.enableLowLightBoostAsync(lowLightWanted) }
        val state = if (cam != null && supported) cam.cameraInfo.lowLightBoostState else null
        val observer = androidx.lifecycle.Observer<Int> { lowLightActive = it == androidx.camera.core.LowLightBoostState.ACTIVE }
        state?.observe(lifecycleOwner, observer)
        if (state == null) lowLightActive = false
        onDispose { state?.removeObserver(observer) }
    }
    fun toggleFocusLock() {
        val cam = camera ?: return
        if (focusLocked) {
            unlockFocusExposure(cam, cameraMode == ExtensionMode.NONE)
            focusLocked = false
        } else {
            val at = reticle ?: Offset(frameSize.width / 2f, frameSize.height / 2f)
            lockFocusExposure(cam, previewView.meteringPointFactory.createPoint(at.x, at.y), cameraMode == ExtensionMode.NONE)
            reticle = at
            focusLocked = true
        }
    }
    val onAspect: () -> Unit = {
        freeze()
        aspect = nextAspect(aspect)
    }
    val allModes = if (proCaps != null) listOf(MODE_PRO) + availableModes else availableModes
    val shownMode = if (proOn) MODE_PRO else cameraMode
    // Changing mode rebinds the camera (the phone maker's Night/HDR can take a second or two):
    // hold the last frame on screen meanwhile instead of a black gap.
    val onMode: (Int) -> Unit = { mode ->
        barOpen = null
        proMode = mode == MODE_PRO
        val next = if (mode == MODE_PRO) ExtensionMode.NONE else mode
        if (next != cameraMode) {
            freeze()
            cameraMode = next
        }
    }
    val onSwipe: (Int) -> Unit = { by ->
        allModes.getOrNull(allModes.indexOf(shownMode) + by)?.let(onMode)
        modeNudge++
    }
    var lensTurns by remember { mutableIntStateOf(0) }
    val lensAngle by animateFloatAsState(lensTurns * 180f, tween(320, easing = Motion.EaseOut), label = "lensTurn")
    val switchRotation = iconRotation.graphicsLayer { rotationZ = lensAngle }
    val onSwitch: () -> Unit = {
        freeze()
        if (!calm) lensTurns++
        lensFacing = if (lensFacing == CameraSelector.DEFAULT_BACK_CAMERA)
            CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA
    }
    // A resting camera still takes the photo: the shutter wakes it first.
    val shutterEnabled = uiState is CaptureUiState.Idle && (camera != null || resting || waking)
    // Night/HDR: the camera's own processing progress, drawn round the shutter.
    val shutterRing = shotProgress?.takeIf { it >= 0 && cameraMode != ExtensionMode.NONE }?.let { it / 100f }

    // Volume keys take the shot while this screen is in front and ready.
    val currentShutter by rememberUpdatedState(onShutter)
    val canShootFromKey by rememberUpdatedState(shutterEnabled && !showContextSheet && !showStampSheet)

    // Never rests during a countdown, a photo, a question or an open sheet.
    val mayRest = calm && !resting && !waking && uiState is CaptureUiState.Idle && countdown == null && !showContextSheet && !showStampSheet
    LaunchedEffect(mayRest) {
        if (!mayRest) return@LaunchedEffect
        lastTouch[0] = SystemClock.elapsedRealtime()
        while (true) {
            val left = REST_AFTER_MS - (SystemClock.elapsedRealtime() - lastTouch[0])
            if (left <= 0) break
            delay(left)
        }
        resting = true
    }
    LaunchedEffect(calm) { if (!calm && resting) { resting = false; waking = true } }
    LaunchedEffect(waking) {
        // If the camera does not come back, the binding shows why; the shutter must not stay armed.
        if (waking) { delay(6_000); waking = false; shootOnWake = false }
    }
    LaunchedEffect(camera, waking, shootOnWake) {
        if (camera == null || !waking) return@LaunchedEffect
        if (shootOnWake) {
            // A few frames, so exposure and focus have settled.
            withTimeoutOrNull(2_500) { while (previewView.previewStreamState.value != PreviewView.StreamState.STREAMING) delay(50) }
            delay(400)
        }
        val shoot = shootOnWake
        waking = false
        shootOnWake = false
        if (shoot) currentShutter()
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        lastTouch[0] = SystemClock.elapsedRealtime()
        if (resting) { resting = false; waking = true }
    }
    BackHandler(enabled = barOpen != null) { barOpen = null }
    DisposableEffect(lifecycleOwner) {
        val keyHandler = { if (canShootFromKey) { currentShutter(); true } else false }
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> HardwareShutter.handler = keyHandler
                Lifecycle.Event.ON_PAUSE -> if (HardwareShutter.handler === keyHandler) HardwareShutter.handler = null
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            if (HardwareShutter.handler === keyHandler) HardwareShutter.handler = null
        }
    }

    val viewfinder: @Composable (Modifier, PaddingValues) -> Unit = { modifier, insetPadding ->
        Viewfinder(
            previewView = previewView,
            contentPadding = insetPadding,
            // Portrait sizes the frame itself (animated); landscape keeps the ratio modifier.
            ratio = if (isLandscape) viewfinderRatio(aspect, true) else null,
            onFrameSize = { frameSize = it },
            gridOn = gridOn,
            reticle = reticle,
            flashAlpha = { shutterFlash.value },
            liveSpec = { liveSpecState.value?.let { spec -> dragAnchor?.let { spec.copy(anchor = it) } ?: spec } },
            dragging = dragAnchor != null,
            locationChip = locationChip,
            onLocationChipClick = onRequestLocation,
            processing = uiState is CaptureUiState.Processing,
            snackbarHostState = snackbarHostState,
            frozenFrame = frozenFrame,
            stampAngle = stampAngle,
            showLevel = gridMode == GRID_LEVEL,
            gravity = ::screenGravity,
            countdown = countdown,
            focusLocked = focusLocked,
            lowLightActive = lowLightActive,
            shotProgress = shotProgress,
            corners = { corners.value },
            holdSeconds = holdSeconds,
            resting = resting,
            power = power,
            saverMode = saverMode,
            onSaverMode = viewModel::setBatterySaver,
            editSince = exposureVisibleAt,
            onEditStamp = { showStampSheet = true },
            onSwipe = onSwipe,
            holdStill = cameraMode != ExtensionMode.NONE,
            onTap = tap@{ offset ->
                // The tap that wakes the camera, or closes the choices, does nothing else.
                if (waking || barOpen != null) { barOpen = null; return@tap }
                reticle = offset
                exposureVisibleAt = System.currentTimeMillis()
                if (focusLocked) {
                    camera?.let { unlockFocusExposure(it, cameraMode == ExtensionMode.NONE) }
                    focusLocked = false
                }
                camera?.takeIf { !(proActive && pro.manualFocus) }?.let { cam ->
                    val point = previewView.meteringPointFactory.createPoint(offset.x, offset.y)
                    runCatching { cam.cameraControl.startFocusAndMetering(FocusMeteringAction.Builder(point).build()) }
                }
            },
            onPinch = { factor -> applyZoom(zoomRatio * factor) },
            exposure = camera?.cameraInfo?.exposureState?.takeIf { it.isExposureCompensationSupported }?.let { state ->
                ExposureUi(
                    index = exposureIndex,
                    range = state.exposureCompensationRange.lower..state.exposureCompensationRange.upper,
                    visibleSince = exposureVisibleAt,
                    locked = focusLocked,
                    onLock = { toggleFocusLock(); exposureVisibleAt = System.currentTimeMillis() },
                    onChange = { i ->
                        exposureIndex = i
                        exposureVisibleAt = System.currentTimeMillis()
                        camera?.let { runCatching { it.cameraControl.setExposureCompensationIndex(i) } }
                    }
                )
            },
            onStampDrag = { anchor -> dragAnchor = snapForTemplate(anchor, liveSpecState.value?.template) },
            onStampDrop = {
                dragAnchor?.let { viewModel.updatePosition(it) }
                dragAnchor = null
            },
            modifier = modifier
        )
    }

    val barChoices = listOf(
        BarChoice(
            if (hasFlash) flashIcon(flashMode) else flashIcon(ImageCapture.FLASH_MODE_OFF), null,
            if (hasFlash) flashLabel(flashMode) else tr("No flash on this camera"), hasFlash,
            listOf(ImageCapture.FLASH_MODE_OFF to tr("Off"), ImageCapture.FLASH_MODE_AUTO to tr("Auto"), ImageCapture.FLASH_MODE_ON to tr("On"), FLASH_TORCH to tr("Torch"))
                .map { (mode, label) -> BarOption(label, flashMode == mode) { viewModel.setFlashMode(mode) } }
        ),
        BarChoice(
            null, aspectLabel(aspect), tr("Aspect ratio {0}", aspectLabel(aspect)), true,
            CaptureAspect.entries.map { a -> BarOption(aspectLabel(a), a == aspect) { if (a != aspect) { freeze(); aspect = a } } }
        ),
        BarChoice(
            timerIcon(timerSeconds), null, if (timerSeconds == 0) tr("Timer off") else tr("Timer {0} seconds", timerSeconds), true,
            listOf(0, 3, 10).map { t -> BarOption(if (t == 0) tr("Off") else tr("{0} s", t), t == timerSeconds) { timerSeconds = t } }
        ),
        BarChoice(
            gridIcon(gridMode), null, gridLabel(gridMode), true,
            listOf(GRID_OFF to tr("Off"), GRID_ON to tr("Grid"), GRID_LEVEL to tr("Level")).map { (g, label) -> BarOption(label, g == gridMode) { gridMode = g } }
        )
    )
    val proPanel: @Composable () -> Unit = {
        proCaps?.let { caps ->
            val ev = camera?.cameraInfo?.exposureState?.takeIf { it.isExposureCompensationSupported }?.let { state ->
                EvControl(state.exposureCompensationRange.lower..state.exposureCompensationRange.upper, state.exposureCompensationStep.toFloat(), exposureIndex) { i ->
                    exposureIndex = i
                    camera?.let { runCatching { it.cameraControl.setExposureCompensationIndex(i) } }
                }
            }
            val dials = proDials(caps, pro, autoValues, ev) { next ->
                if (next.manualExposure && !pro.manualExposure && hasFlash && flashMode != ImageCapture.FLASH_MODE_OFF && flashMode != FLASH_TORCH) {
                    viewModel.notice(tr("The flash does not fire while ISO and shutter are set by hand."))
                }
                viewModel.proStates[front] = next
            }
            val openDial = proDial.coerceIn(0, dials.lastIndex.coerceAtLeast(0))
            ProValues(dials, openDial, { proDial = it }, Modifier.padding(horizontal = 12.dp))
            dials.getOrNull(openDial)?.let { dial -> androidx.compose.runtime.key(dial.title, front) { ProRuler(dial) } }
        }
    }

    Box(
        Modifier.fillMaxSize().background(ChromeBase).pointerInput(Unit) {
            // Sees every touch first and changes none of them.
            awaitPointerEventScope {
                while (true) {
                    if (awaitPointerEvent(PointerEventPass.Initial).type != PointerEventType.Press) continue
                    lastTouch[0] = SystemClock.elapsedRealtime()
                    if (resting) { resting = false; waking = true }
                }
            }
        }
    ) {
        if (isLandscape) {
            Row(Modifier.fillMaxSize()) {
                SideRail(
                    modifier = Modifier
                        .fillMaxHeight()
                        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Start + WindowInsetsSides.Vertical))
                ) {
                    ControlButtons(
                        iconRotation, hasFlash, flashMode, aspect, gridMode, timerSeconds,
                        onFlash = { viewModel.setFlashMode(nextFlash(flashMode)) },
                        onAspect = onAspect,
                        onGrid = { gridMode = (gridMode + 1) % 3 },
                        onTimer = { timerSeconds = nextTimer(timerSeconds) },
                        onSettings = onOpenSettings
                    )
                    GlassIconButton(Icons.Outlined.Folder, tr("Project and note: {0}", activeProject?.name ?: tr("none")), { showContextSheet = true }, iconRotation)
                }
                Box(
                    Modifier.weight(1f).fillMaxHeight()
                        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Vertical)),
                    contentAlignment = Alignment.Center
                ) {
                    viewfinder(if (viewfinderRatio(aspect, true) == null) Modifier.fillMaxSize() else Modifier, PaddingValues(0.dp))
                    if (proOn) Column(
                        Modifier.align(Alignment.BottomCenter).padding(12.dp).widthIn(max = 480.dp).clip(RoundedCornerShape(16.dp)).background(Glass)
                    ) { proPanel() }
                }
                SideRail(
                    modifier = Modifier
                        .fillMaxHeight()
                        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.End + WindowInsetsSides.Vertical))
                ) {
                    ThumbnailControl(lastCaptureUri, onOpenGallery, iconRotation)
                    ZoomPresets(zoomRatio, minZoom, maxZoom, vertical = true, onZoom = { applyZoom(it) })
                    ModePicker(allModes, shownMode, onSelect = onMode)
                    ShutterControl(shutterEnabled, { shutterScale.value }, onShutter, shutterRing)
                    SwitchControl(visible = hasFrontCamera, onSwitch = onSwitch, contentModifier = switchRotation)
                }
            }
        } else {
            // Portrait, laid out like the stock camera: the frame is always full
            // width. 4:3 sits under the top bar; 1:1 is centred in that 4:3 area;
            // 16:9 and Full reach behind the bars, which then float over the
            // picture on a dark scrim. The controls stay centred in the space
            // under the 4:3 area for every ratio, so they never jump.
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val density = LocalDensity.current
                val insets = WindowInsets.safeDrawing
                val topInset = with(density) { insets.getTop(this).toDp() }
                val navInset = with(density) { insets.getBottom(this).toDp() }
                val screenW = maxWidth
                val screenH = maxHeight
                val topY = topInset + TOP_BAR_HEIGHT
                // The controls' real height depends on the phone (the mode row only
                // shows when the camera has native modes) and on the font size, so
                // it is measured, and the 4:3 area gives way rather than the shutter.
                // Saveable: coming back from another tab starts at the measured height, so the
                // frame does not shrink after the first frame and the camera binds only once.
                var controlsNeedDp by rememberSaveable { mutableFloatStateOf((MIN_CONTROLS_HEIGHT - CONTROLS_BREATHING).value) }
                val controlsNeed = controlsNeedDp.dp
                val controlsRoom = maxOf(MIN_CONTROLS_HEIGHT, controlsNeed + CONTROLS_BREATHING)
                val area43 = portraitArea43(screenW, screenH, topY, navInset, controlsRoom)
                val controlsTop = topY + area43
                val frame = portraitFrame(aspect, screenW, screenH, topY, area43)
                SideEffect { fullFrameRatio = if (screenH > 0.dp) screenW / screenH else 0f }
                // The frame grows or shrinks smoothly, the way the stock camera does it.
                val frameSpec = tween<androidx.compose.ui.unit.Dp>(durationMillis = 280, easing = FastOutSlowInEasing)
                val frameX by animateDpAsState(frame.x, frameSpec, label = "frameX")
                val frameY by animateDpAsState(frame.y, frameSpec, label = "frameY")
                val frameW by animateDpAsState(frame.width, frameSpec, label = "frameW")
                val frameH by animateDpAsState(frame.height, frameSpec, label = "frameH")
                val settled = frameX == frame.x && frameY == frame.y && frameW == frame.width && frameH == frame.height
                SideEffect { frameSettled = settled }
                // Where the bars float over the picture, chips and messages inside
                // the frame move in so they are not hidden.
                val underTopBar = (topY - frame.y).coerceAtLeast(0.dp)
                val underControls = (frame.y + frame.height - controlsTop).coerceAtLeast(0.dp)

                viewfinder(
                    Modifier
                        .offset(frameX, frameY)
                        .size(frameW, frameH),
                    PaddingValues(top = underTopBar, bottom = underControls)
                )

                if (underTopBar > 0.dp) {
                    Box(
                        Modifier.fillMaxWidth().height(topY)
                            .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.55f), Color.Transparent)))
                    )
                }
                CameraTopBar(
                    barChoices, barOpen, onOpen = { barOpen = it }, onSettings = onOpenSettings, iconModifier = iconRotation,
                    modifier = Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                        .height(TOP_BAR_HEIGHT)
                        .padding(horizontal = 8.dp)
                )

                if (underControls > 0.dp) {
                    Box(
                        Modifier.fillMaxWidth()
                            .offset(y = controlsTop)
                            .height(screenH - controlsTop)
                            .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.55f))))
                    )
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .offset(y = controlsTop)
                        .height((screenH - navInset - controlsTop).coerceAtLeast(0.dp))
                        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                        // Measure at natural height (never squeezed), centred in the room left.
                        .wrapContentHeight(unbounded = true)
                        .onSizeChanged { controlsNeedDp = with(density) { it.height.toDp() }.value },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically)
                ) {
                    // Pro mode uses the same two rows, so nothing below them moves.
                    Crossfade(proOn, animationSpec = tween(160), label = "proRows") { on ->
                        Column(
                            Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            if (on) proPanel() else {
                                Box(Modifier.height(CONTROL_ROW), Alignment.Center) {
                                    CaptureContextRow(activeProject, captureNote, onClick = { showContextSheet = true }, modifier = Modifier.padding(horizontal = 16.dp))
                                }
                                Box(Modifier.height(CONTROL_ROW), Alignment.Center) {
                                    ZoomPresets(zoomRatio, minZoom, maxZoom, vertical = false, onZoom = { applyZoom(it) })
                                }
                            }
                        }
                    }
                    ModeRow(allModes, shownMode, ::modeLabel, modeNudge, onSelect = onMode)
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 32.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        ThumbnailControl(lastCaptureUri, onOpenGallery, iconRotation)
                        ShutterControl(shutterEnabled, { shutterScale.value }, onShutter, shutterRing)
                        SwitchControl(visible = hasFrontCamera, onSwitch = onSwitch, contentModifier = switchRotation)
                    }
                }
            }
        }

        if (showStampSheet) {
            // No dark layer: the live stamp above the sheet is the preview.
            ModalBottomSheet(onDismissRequest = { showStampSheet = false }, scrimColor = Color.Transparent) {
                Column(
                    Modifier.heightIn(max = (configuration.screenHeightDp * 0.5f).dp).verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp).padding(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) { StampControls(stampFields, viewModel::updateStamp) }
            }
        }

        if (showContextSheet) {
            CaptureContextSheet(
                projects = projects,
                activeProjectId = activeProject?.id,
                note = captureNote,
                onSelectProject = { viewModel.selectProject(it) },
                onCreateProject = { name -> viewModel.createProject(name) },
                onNoteChange = { viewModel.setCaptureNote(it) },
                onDismiss = { showContextSheet = false }
            )
        }

        if (uiState == CaptureUiState.AwaitingSignature) {
            SignatureCaptureDialog(
                onConfirm = { bitmap -> viewModel.submitSignature(bitmap) },
                onDiscard = { viewModel.cancelSignature() }
            )
        }

        (uiState as? CaptureUiState.AwaitingLocation)?.let { waiting ->
            BackHandler { viewModel.discardHeldShot() }
            androidx.compose.material3.AlertDialog(
                onDismissRequest = {},
                icon = { Icon(if (waiting.timedOut) Icons.Filled.LocationOff else Icons.Filled.MyLocation, contentDescription = null) },
                title = { Text(if (waiting.timedOut) tr("Still no GPS fix") else tr("Finding your location. Your photo is safe.")) },
                text = {
                    Column {
                        Text(
                            if (waiting.timedOut) tr("The photo is kept. Move to open sky and keep waiting, or discard it. If the location comes this late, the photo is saved without a signature.")
                            else tr("Your photo is safe. It will be stamped and saved as soon as your location is found.")
                        )
                        if (!waiting.timedOut) {
                            Spacer(Modifier.height(16.dp))
                            androidx.compose.material3.LinearProgressIndicator(Modifier.fillMaxWidth())
                        }
                    }
                },
                confirmButton = {
                    if (waiting.timedOut) {
                        androidx.compose.material3.TextButton(onClick = { viewModel.keepWaitingForLocation() }) { Text(tr("Keep waiting")) }
                    }
                },
                dismissButton = {
                    androidx.compose.material3.TextButton(onClick = { viewModel.discardHeldShot() }) { Text(tr("Discard photo")) }
                }
            )
        }

        (uiState as? CaptureUiState.Review)?.let { review ->
            BackHandler { viewModel.dismissReview() }
            ReviewScreen(
                review = review,
                onRetake = { viewModel.retake() },
                onDone = { viewModel.dismissReview() },
                onShare = { shareImage(context, review.uri) }
            )
        }
    }
}

/** The only place that reads the live stamp, so a new heading or fix redraws this and nothing else. */
@Composable
private fun LiveStamp(spec: () -> com.geotagcamera.geotagginglocationonphoto.stamp.StampSpec?) {
    spec()?.let { StampOverlay(it, Modifier.fillMaxSize()) }
}

@Composable
private fun Viewfinder(
    previewView: PreviewView,
    /** Part of the frame covered by floating bars (portrait 16:9 and Full). */
    contentPadding: PaddingValues,
    ratio: Float?,
    onFrameSize: (IntSize) -> Unit,
    gridOn: Boolean,
    reticle: Offset?,
    flashAlpha: () -> Float,
    liveSpec: () -> com.geotagcamera.geotagginglocationonphoto.stamp.StampSpec?,
    dragging: Boolean,
    locationChip: LocationChipState,
    onLocationChipClick: () -> Unit,
    processing: Boolean,
    snackbarHostState: SnackbarHostState,
    onTap: (Offset) -> Unit,
    exposure: ExposureUi?,
    onPinch: (Float) -> Unit,
    onStampDrag: (StampAnchor) -> Unit,
    onStampDrop: () -> Unit,
    modifier: Modifier = Modifier,
    frozenFrame: ImageBitmap? = null,
    stampAngle: Float = 0f,
    showLevel: Boolean = false,
    gravity: () -> FloatArray? = { null },
    countdown: Int? = null,
    focusLocked: Boolean = false,
    lowLightActive: Boolean = false,
    shotProgress: Int? = null,
    corners: () -> Float = { 0f },
    holdSeconds: Int? = null,
    resting: Boolean = false,
    power: PowerState = PowerState(),
    saverMode: BatterySaver = BatterySaver.AUTO,
    onSaverMode: (BatterySaver) -> Unit = {},
    /** When the picture was last tapped: the "Edit stamp" button shows for 3 s after it. */
    editSince: Long = 0L,
    onEditStamp: () -> Unit = {},
    /** A sideways swipe on the picture: 1 = next mode, -1 = the one before. */
    onSwipe: (Int) -> Unit = {},
    holdStill: Boolean = false
) {
    val currentAngle by rememberUpdatedState(stampAngle)
    val currentOnPinch by rememberUpdatedState(onPinch)
    val currentOnTap by rememberUpdatedState(onTap)
    val currentOnSwipe by rememberUpdatedState(onSwipe)
    val currentOnDrag by rememberUpdatedState(onStampDrag)
    val currentOnDrop by rememberUpdatedState(onStampDrop)
    // All gestures live on this one box: children draw only, so the stamp
    // overlay can never swallow a tap-to-focus again.
    Box(
        modifier = modifier
            .then(if (ratio != null) Modifier.aspectRatio(ratio) else Modifier)
            .onSizeChanged(onFrameSize)
            .clip(RoundedCornerShape(4.dp))
            .background(Color.Black)
            .pointerInput(Unit) { detectTapGestures { currentOnTap(it) } }
            .pointerInput(Unit) {
                detectDragGesturesAfterLongPress(
                    onDragStart = { off -> currentOnDrag(photoAnchor(off.x / size.width, off.y / size.height, currentAngle)) },
                    onDrag = { change, _ ->
                        currentOnDrag(photoAnchor(change.position.x / size.width, change.position.y / size.height, currentAngle))
                    },
                    onDragEnd = { currentOnDrop() },
                    onDragCancel = { currentOnDrop() }
                )
            }
            .pointerInput(Unit) {
                // Two fingers zoom. One finger sideways, before a long press, changes the mode.
                // Everything else is left alone for the tap and the stamp drag above.
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    var pinched = false
                    var swiping = false
                    var dx = 0f
                    do {
                        val event = awaitPointerEvent()
                        val finger = event.changes.firstOrNull { it.id == down.id }
                        if (!pinched && finger != null) {
                            val moved = finger.position - down.position
                            if (!swiping && finger.uptimeMillis - down.uptimeMillis < viewConfiguration.longPressTimeoutMillis &&
                                kotlin.math.abs(moved.x) > viewConfiguration.touchSlop && kotlin.math.abs(moved.x) > 2 * kotlin.math.abs(moved.y)
                            ) swiping = true
                            if (swiping) { dx = moved.x; finger.consume() }
                        }
                        if (event.changes.count { it.pressed } >= 2) {
                            pinched = true
                            val zoom = event.calculateZoom()
                            if (zoom != 1f) {
                                currentOnPinch(zoom)
                                event.changes.forEach { it.consume() }
                            }
                        }
                    } while (event.changes.any { it.pressed })
                    if (swiping && !pinched && kotlin.math.abs(dx) > 48.dp.toPx()) currentOnSwipe(if (dx < 0) 1 else -1)
                }
            }
    ) {
        AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize())
        // Appears at once, then fades into the new camera's picture. The last frame is kept for the fade.
        var lastFrozen by remember { mutableStateOf(frozenFrame) }
        SideEffect { if (frozenFrame != null) lastFrozen = frozenFrame }
        AnimatedVisibility(frozenFrame != null, enter = EnterTransition.None, exit = fadeOut(tween(180))) {
            (frozenFrame ?: lastFrozen)?.let {
                Image(it, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            }
            DisposableEffect(Unit) { onDispose { lastFrozen = null } }
        }
        if (gridOn || dragging) ThirdsGrid(strong = dragging)
        if (showLevel) LevelIndicator(gravity)
        // In 16:9 and Full the bars float over the frame: the stamp preview stays in the part
        // left clear, or it would sit under the shutter. The saved photo keeps it at the true edge.
        Crossfade(stampAngle, animationSpec = tween(180), label = "stampTurn") { angle ->
            RotatedFrame(angle, Modifier.fillMaxSize().padding(contentPadding)) { LiveStamp(liveSpec) }
        }
        reticle?.let { FocusReticle(it) }
        val permissionOff = locationChip is LocationChipState.PermissionDenied
        AnimatedVisibility(resting, enter = fadeIn(tween(180)), exit = fadeOut(tween(180))) {
            Box(Modifier.fillMaxSize().background(Color(0xFF050607)).padding(contentPadding), Alignment.Center) {
                FrameMessage(tr("The camera is resting"), tr("Tap to wake it. The shutter wakes it and takes the photo."))
            }
        }
        if (permissionOff && !resting) FrameMessage(
            tr("No location, no photo."), tr("Each photo needs its place. Allow location to start."), Modifier.align(Alignment.Center)
        )
        if (!resting) exposure?.let { ExposureSlider(it, Modifier.align(Alignment.CenterEnd).padding(contentPadding).padding(end = 10.dp)) }
        countdown?.let {
            Text(
                it.toString(),
                color = Color.White,
                fontSize = 96.sp,
                fontWeight = FontWeight.Light,
                modifier = Modifier.align(Alignment.Center)
            )
        }

        // The chip always sits where the stamp isn't. Chip and status labels turn with the
        // stamp: the stamp's anchor is in photo space, so in landscape the two would overlap
        // (stamp along one long edge, chip still at the screen's top-left) if only the stamp turned.
        val currentLiveSpec by rememberUpdatedState(liveSpec)
        val chipAlignment by remember {
            derivedStateOf {
                val spec = currentLiveSpec()
                when {
                    spec?.template == StampTemplate.BAR && spec.anchor.isTopRow() -> Alignment.BottomStart
                    spec?.anchor == StampAnchor.TOP_LEFT -> Alignment.TopEnd
                    else -> Alignment.TopStart
                }
            }
        }
        RotatedFrame(stampAngle, Modifier.fillMaxSize().padding(contentPadding)) {
            Box(Modifier.fillMaxSize()) {
                if (power.saving) BatteryChip(
                    Icons.Outlined.BatterySaver, power.percent, onSaverMode, saverMode,
                    Modifier.align(if (chipAlignment == Alignment.TopStart) Alignment.TopEnd else if (chipAlignment == Alignment.TopEnd) Alignment.BottomEnd else Alignment.BottomEnd).padding(12.dp)
                )
                val stampOnTop = chipAlignment == Alignment.BottomStart
                TimedVisibility(editSince, Modifier.align(if (stampOnTop) Alignment.TopCenter else Alignment.BottomCenter).padding(vertical = 132.dp)) {
                    if (!resting && !permissionOff) FrameButton(Icons.Outlined.Edit, tr("Edit stamp"), onEditStamp)
                }
                if (!resting) LocationChip(
                    state = locationChip,
                    onClick = onLocationChipClick,
                    modifier = Modifier.align(chipAlignment).padding(12.dp)
                )
                // Status labels one row under the location chip (12 + 32 chip + 8), or the chip covers them.
                if (focusLocked || lowLightActive) {
                    Column(
                        Modifier.align(Alignment.TopCenter).padding(top = 52.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (focusLocked) StatusLabel("AE/AF LOCK", AccentPending)
                        if (lowLightActive) StatusLabel(tr("LOW LIGHT"), AccentVerified)
                    }
                }
            }
        }

        // Shutter feedback: both are read in the draw phase, so the animation never recomposes the screen.
        ClosingCorners(corners, Modifier.padding(contentPadding))
        Box(Modifier.fillMaxSize().graphicsLayer { alpha = flashAlpha() }.background(Color.White.copy(alpha = 0.6f)))

        AnimatedVisibility(
            visible = processing,
            enter = fadeIn(), exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center)
        ) { SavingIndicator(if (holdStill) shotProgress else null, if (holdStill) holdSeconds else null) }

        SnackbarHost(snackbarHostState, Modifier.align(Alignment.BottomCenter).padding(contentPadding).padding(12.dp))
    }
}

/** Exposure compensation in the camera's own steps (its EV range comes from the hardware). */
private data class ExposureUi(
    val index: Int,
    val range: IntRange,
    val visibleSince: Long,
    val onChange: (Int) -> Unit,
    /** Focus and exposure held (AE/AF lock), toggled by the lock button above the slider. */
    val locked: Boolean = false,
    val onLock: () -> Unit = {}
)

/**
 * A short vertical exposure slider beside the frame. Appears on tap-to-focus,
 * fades out 3 s after the last touch; drag up to brighten, down to darken.
 */
@Composable
private fun ExposureSlider(ui: ExposureUi, modifier: Modifier = Modifier) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(ui.visibleSince) {
        if (ui.visibleSince == 0L) return@LaunchedEffect
        visible = true
        delay(3000)
        visible = false
    }
    val onChange by rememberUpdatedState(ui.onChange)
    val range by rememberUpdatedState(ui.range)
    AnimatedVisibility(visible = visible, enter = fadeIn(), exit = fadeOut(), modifier = modifier) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(
                Modifier.size(36.dp).clip(CircleShape).background(Glass)
                    .clickable(role = Role.Button, onClickLabel = if (ui.locked) tr("Unlock focus and exposure") else tr("Lock focus and exposure"), onClick = ui.onLock),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    if (ui.locked) Icons.Filled.Lock else Icons.Filled.LockOpen,
                    contentDescription = if (ui.locked) tr("Unlock focus and exposure") else tr("Lock focus and exposure"),
                    tint = if (ui.locked) AccentPending else Ink,
                    modifier = Modifier.size(18.dp)
                )
            }
            Icon(Icons.Outlined.WbSunny, contentDescription = tr("Exposure"), tint = AccentPending, modifier = Modifier.size(18.dp))
            Box(
                modifier = Modifier
                    .width(28.dp)
                    .height(160.dp)
                    .clip(CircleShape)
                    .background(Glass)
                    .pointerInput(Unit) {
                        detectVerticalDragGestures { change, _ ->
                            val r = range
                            // The knob's centre travels from 14 dp to 146 dp: map that span, so the knob stays under the finger.
                            val f = 1f - ((change.position.y - 14.dp.toPx()) / 132.dp.toPx()).coerceIn(0f, 1f)
                            onChange((r.first + f * (r.last - r.first)).roundToInt())
                        }
                    }
            ) {
                val span = (ui.range.last - ui.range.first).coerceAtLeast(1)
                val f = (ui.index - ui.range.first).toFloat() / span
                Box(
                    Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = (132.dp * (1f - f)) + 4.dp)
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(AccentPending)
                )
            }
        }
    }
}

@Composable
private fun StatusLabel(text: String, color: Color) {
    Text(
        text,
        color = color,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.clip(CircleShape).background(Glass).padding(horizontal = 10.dp, vertical = 4.dp)
    )
}

/**
 * [shotProgress] (Night/HDR only): null = stamping, [SHOT_EXPOSING] = the camera is still
 * taking the shot, 0-100 = the phone maker's processing.
 */
@Composable
private fun SavingIndicator(shotProgress: Int?, holdSeconds: Int? = null) {
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(Glass)
            .border(BorderStroke(1.dp, GlassBorder), CircleShape)
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (shotProgress != null && shotProgress >= 0) {
            CircularProgressIndicator(
                progress = { shotProgress / 100f },
                modifier = Modifier.size(18.dp), color = AccentVerified, strokeWidth = 2.dp
            )
        } else {
            CircularProgressIndicator(modifier = Modifier.size(18.dp), color = AccentVerified, strokeWidth = 2.dp)
        }
        Text(
            when {
                holdSeconds != null -> trn(holdSeconds, "Hold still, {0} second left", "Hold still, {0} seconds left")
                shotProgress == null -> tr("Stamping and signing")
                shotProgress >= 0 -> tr("Hold still · {0}%", shotProgress)
                else -> tr("Hold still")
            },
            color = Ink, fontSize = 13.sp
        )
    }
}

@Composable
private fun SideRail(modifier: Modifier, content: @Composable () -> Unit) {
    Column(
        modifier = modifier.width(96.dp).padding(vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceEvenly
    ) { content() }
}

@Composable
private fun ControlButtons(
    iconModifier: Modifier,
    showFlash: Boolean,
    flashMode: Int,
    aspect: CaptureAspect,
    gridMode: Int,
    timerSeconds: Int,
    onFlash: () -> Unit,
    onAspect: () -> Unit,
    onGrid: () -> Unit,
    onTimer: () -> Unit,
    onSettings: () -> Unit
) {
    // The slot stays while the front camera (no flash) is in use, so the other buttons do not slide.
    val context = LocalContext.current
    val phoneHasFlash = remember { context.packageManager.hasSystemFeature(android.content.pm.PackageManager.FEATURE_CAMERA_FLASH) }
    if (showFlash || phoneHasFlash) GlassIconButton(
        if (showFlash) flashIcon(flashMode) else flashIcon(ImageCapture.FLASH_MODE_OFF),
        if (showFlash) flashLabel(flashMode) else tr("No flash on this camera"),
        onFlash, iconModifier, enabled = showFlash
    )
    GlassTextButton(aspectLabel(aspect), tr("Aspect ratio {0}", aspectLabel(aspect)), onAspect, iconModifier)
    GlassIconButton(
        gridIcon(gridMode), gridLabel(gridMode),
        onGrid, iconModifier
    )
    GlassIconButton(
        timerIcon(timerSeconds),
        if (timerSeconds == 0) tr("Timer off") else tr("Timer {0} seconds", timerSeconds),
        onTimer, iconModifier
    )
    GlassIconButton(Icons.Outlined.Settings, tr("Settings"), onSettings, iconModifier)
}

@Composable
private fun GlassIconButton(icon: ImageVector, description: String, onClick: () -> Unit, contentModifier: Modifier = Modifier, enabled: Boolean = true) {
    val press = remember { MutableInteractionSource() }
    val pressScale = rememberPressScale(press)
    Box(
        modifier = Modifier
            .pressScale(pressScale)
            .size(44.dp)
            .clip(CircleShape)
            .background(Glass)
            .border(BorderStroke(1.dp, GlassBorder), CircleShape)
            .clickable(press, ripple(), enabled = enabled, role = Role.Button, onClickLabel = description, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = description, tint = if (enabled) Ink else Ink.copy(alpha = 0.38f), modifier = contentModifier.size(22.dp))
    }
}

@Composable
private fun GlassTextButton(text: String, description: String, onClick: () -> Unit, contentModifier: Modifier = Modifier) {
    val press = remember { MutableInteractionSource() }
    val pressScale = rememberPressScale(press)
    Box(
        modifier = Modifier
            .pressScale(pressScale)
            .height(44.dp)
            .width(64.dp)
            .clip(CircleShape)
            .background(Glass)
            .border(BorderStroke(1.dp, GlassBorder), CircleShape)
            .clickable(press, ripple(), role = Role.Button, onClickLabel = description, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = Ink, fontSize = 13.sp, fontWeight = FontWeight.Medium, modifier = contentModifier)
    }
}

/** Less accurate than this, the location chip warns instead of saying "locked". */
private const val ROUGH_LOCATION_M = 100

@Composable
private fun LocationChip(state: LocationChipState, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val (dot, label) = when (state) {
        is LocationChipState.Locating -> AccentPending to tr("Locating…")
        is LocationChipState.Locked -> {
            // Wi-Fi, cell towers or approximate permission: kilometres off is possible, so don't call it locked.
            val rough = (state.accuracyMeters ?: 0) > ROUGH_LOCATION_M
            (if (rough) AccentPending else AccentVerified) to
                ((if (rough) tr("Rough location") else tr("Location locked")) + (state.accuracyMeters?.let { " · ±$it m" } ?: ""))
        }
        is LocationChipState.Unavailable -> AccentTamper to tr("No GPS fix")
        is LocationChipState.PermissionDenied -> AccentTamper to tr("Location is off. Tap to allow")
    }
    val clickable = state is LocationChipState.PermissionDenied
    Row(
        modifier = modifier
            .heightIn(min = 32.dp)
            .clip(CircleShape)
            .background(Glass)
            .border(BorderStroke(1.dp, GlassBorder), CircleShape)
            .then(if (clickable) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            if (state is LocationChipState.PermissionDenied) Icons.Filled.LocationOff else Icons.Filled.MyLocation,
            contentDescription = null,
            tint = dot,
            modifier = Modifier.size(14.dp)
        )
        Text(label, color = Ink, fontSize = 12.sp, lineHeight = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun ThirdsGrid(strong: Boolean) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val line = Color.White.copy(alpha = if (strong) 0.45f else 0.18f)
        val w = size.width; val h = size.height
        val stroke = if (strong) 1.5.dp.toPx() else 1f
        drawLine(line, Offset(0f, h / 3f), Offset(w, h / 3f), stroke)
        drawLine(line, Offset(0f, 2f * h / 3f), Offset(w, 2f * h / 3f), stroke)
        drawLine(line, Offset(w / 3f, 0f), Offset(w / 3f, h), stroke)
        drawLine(line, Offset(2f * w / 3f, 0f), Offset(2f * w / 3f, h), stroke)
    }
}

@Composable
private fun FocusReticle(at: Offset) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val r = 36.dp.toPx()
        drawCircle(AccentPending, radius = r, center = at, style = Stroke(width = 1.5.dp.toPx()))
        drawCircle(AccentPending, radius = 2.5.dp.toPx(), center = at)
    }
}

/**
 * Zoom presets built from what this lens really offers: 0.5× (or whatever the
 * ultra-wide minimum is) only when the phone has one, then 1×, 2×, 5×, 10×
 * up to the lens maximum. The active chip shows the live ratio while pinching.
 */
@Composable
private fun ZoomPresets(ratio: Float, min: Float, max: Float, vertical: Boolean, onZoom: (Float) -> Unit) {
    if (max <= min) {
        Spacer(Modifier.size(32.dp))
        return
    }
    val presets = buildList {
        if (min < 0.95f) add(min)
        listOf(1f, 2f, 5f, 10f).filter { it in min..max }.forEach { add(it) }
    }.distinct().let { if (vertical) it.take(3) else it } // the side rail has room for three
    val active = presets.minByOrNull { kotlin.math.abs(it - ratio) }
    val content: @Composable () -> Unit = {
        presets.forEach { preset ->
            val selected = preset == active
            val label = if (selected) formatZoom(ratio) else formatZoom(preset)
            val press = remember { MutableInteractionSource() }
            val pressScale = rememberPressScale(press)
            // The active preset fades between glass and solid instead of snapping.
            val fill by animateColorAsState(if (selected) Ink.copy(alpha = 0.92f) else Glass, tween(180), label = "zoomFill")
            val textColor by animateColorAsState(if (selected) ChromeBase else Ink, tween(180), label = "zoomText")
            Box(
                modifier = Modifier
                    // 48 dp to touch, 32 dp to look at.
                    .clickable(press, null, role = Role.Button, onClickLabel = tr("Zoom {0}", formatZoom(preset))) { onZoom(preset) }
                    .padding(horizontal = 4.dp, vertical = 8.dp)
                    .pressScale(pressScale)
                    .heightIn(min = 32.dp)
                    .widthIn(min = 44.dp)
                    .clip(CircleShape)
                    .background(fill)
                    .border(BorderStroke(1.dp, GlassBorder), CircleShape)
                    .padding(horizontal = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(label, color = textColor, fontSize = 12.sp, lineHeight = 16.sp, maxLines = 1, fontWeight = FontWeight.Medium)
            }
        }
    }
    if (vertical) Column(horizontalAlignment = Alignment.CenterHorizontally) { content() }
    else Row(verticalAlignment = Alignment.CenterVertically) { content() }
}

private fun formatZoom(z: Float): String =
    if (kotlin.math.abs(z - z.roundToInt()) < 0.05f) "${z.roundToInt()}×" else String.format(Locale.US, "%.1f×", z)

/** The side rail of tablets has room for every mode at once, so it needs no moving row. */
@Composable
private fun ModePicker(modes: List<Int>, selected: Int, onSelect: (Int) -> Unit) {
    if (modes.size < 2) return
    val haptic = LocalHapticFeedback.current
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        modes.forEach { mode ->
            val isSel = mode == selected
            // The chosen mode fades into a soft pill instead of snapping, like the stock camera.
            val textColor by animateColorAsState(if (isSel) AccentPending else InkMuted, tween(180), label = "modeText")
            val pillColor by animateColorAsState(
                if (isSel) Color.White.copy(alpha = 0.12f) else Color.Transparent, tween(180), label = "modePill"
            )
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    // 48 dp touch height: the label itself stays small.
                    .heightIn(min = 48.dp)
                    .clip(CircleShape)
                    .selectable(selected = isSel, role = Role.Tab) {
                        if (!isSel) haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                        onSelect(mode)
                    }
                    .padding(horizontal = 4.dp)
            ) {
                Text(
                    modeLabel(mode),
                    color = textColor,
                    fontSize = 12.sp,
                    fontWeight = if (isSel) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(pillColor)
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }
    }
}

/** The phone maker's own processing modes, in the order the stock camera usually lists them. */
private val NATIVE_MODES = listOf(
    ExtensionMode.AUTO,
    ExtensionMode.NIGHT,
    ExtensionMode.HDR,
    ExtensionMode.BOKEH,
    ExtensionMode.FACE_RETOUCH
)

/** Not an extension of the phone maker: the plain camera with values set by hand. */
private const val MODE_PRO = -1

private fun modeLabel(mode: Int): String = when (mode) {
    MODE_PRO -> "PRO"
    ExtensionMode.AUTO -> tr("AUTO")
    ExtensionMode.NIGHT -> tr("NIGHT")
    ExtensionMode.HDR -> "HDR"
    ExtensionMode.BOKEH -> tr("PORTRAIT")
    ExtensionMode.FACE_RETOUCH -> tr("RETOUCH")
    else -> tr("PHOTO")
}

@Composable
private fun ThumbnailControl(lastCaptureUri: String?, onClick: () -> Unit, rotation: Modifier = Modifier) {
    val context = LocalContext.current
    val press = remember { MutableInteractionSource() }
    val pressScale = rememberPressScale(press)
    Box(
        modifier = rotation
            .pressScale(pressScale)
            .size(52.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(ChromeTokens.Pill)
            .border(BorderStroke(1.5.dp, Color.White.copy(alpha = 0.3f)), RoundedCornerShape(12.dp))
            .clickable(press, ripple(), role = Role.Button, onClickLabel = tr("Open gallery"), onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (lastCaptureUri != null) {
            AsyncImage(
                model = remember(lastCaptureUri) { thumbnailRequest(context, lastCaptureUri) },
                contentDescription = tr("Last photo"),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(Icons.Outlined.PhotoLibrary, contentDescription = tr("Gallery"), tint = InkMuted, modifier = Modifier.size(22.dp))
        }
    }
}

@Composable
private fun ShutterControl(enabled: Boolean, scale: () -> Float, onShutter: () -> Unit, progress: Float? = null) {
    Box(
        modifier = Modifier
            // Fixed touch target: a tight parent must never shrink the shutter.
            .requiredSize(76.dp)
            .semantics { contentDescription = tr("Shutter") }
            .clip(CircleShape)
            .border(BorderStroke(3.5.dp, Color.White), CircleShape)
            .drawWithContent {
                drawContent()
                if (progress != null) {
                    val w = 3.5.dp.toPx()
                    drawArc(
                        AccentVerified, startAngle = -90f, sweepAngle = 360f * progress.coerceIn(0f, 1f), useCenter = false,
                        topLeft = Offset(w / 2, w / 2), size = androidx.compose.ui.geometry.Size(size.width - w, size.height - w),
                        style = androidx.compose.ui.graphics.drawscope.Stroke(w, cap = androidx.compose.ui.graphics.StrokeCap.Round)
                    )
                }
            }
            .clickable(
                enabled = enabled,
                role = Role.Button,
                onClickLabel = tr("Take photo"),
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onShutter
            )
            .padding(7.dp)
            .graphicsLayer {
                val s = scale()
                scaleX = s; scaleY = s
            }
            .clip(CircleShape)
            .background(if (enabled) Color.White else Color.White.copy(alpha = 0.35f))
    )
}

@Composable
private fun SwitchControl(visible: Boolean, onSwitch: () -> Unit, contentModifier: Modifier = Modifier) {
    if (!visible) {
        // Keep the shutter centred when there is no second camera.
        Spacer(Modifier.size(52.dp))
        return
    }
    val press = remember { MutableInteractionSource() }
    val pressScale = rememberPressScale(press)
    Box(
        modifier = Modifier
            .pressScale(pressScale)
            .size(52.dp)
            .clip(CircleShape)
            .background(Glass)
            .border(BorderStroke(1.dp, GlassBorder), CircleShape)
            .clickable(press, ripple(), role = Role.Button, onClickLabel = tr("Switch camera"), onClick = onSwitch),
        contentAlignment = Alignment.Center
    ) {
        Icon(Icons.Filled.Cameraswitch, contentDescription = tr("Switch camera"), tint = Ink, modifier = contentModifier.size(24.dp))
    }
}

@Composable
private fun CameraPermissionScreen(
    blocked: Boolean,
    onRequest: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenGallery: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ChromeBase)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(28.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(Modifier.verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons.Outlined.NoPhotography, contentDescription = null, tint = InkMuted, modifier = Modifier.size(48.dp))
            Spacer(Modifier.height(20.dp))
            Text(tr("Camera access needed"), color = Ink, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            Text(
                if (blocked) tr("Camera access was turned off for GeoTag Camera. Turn it on in Settings to take photos.")
                else tr("GeoTag Camera uses the camera only to take the photo you stamp. Nothing else."),
                color = InkMuted,
                fontSize = 14.sp,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(28.dp))
            Button(
                onClick = if (blocked) onOpenSettings else onRequest,
                modifier = Modifier.fillMaxWidth().height(52.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Ink, contentColor = ChromeBase)
            ) { Text(if (blocked) tr("Open settings") else tr("Allow camera"), fontWeight = FontWeight.Medium) }
            Spacer(Modifier.height(10.dp))
            OutlinedButton(
                onClick = onOpenGallery,
                modifier = Modifier.fillMaxWidth().height(52.dp),
                border = BorderStroke(1.dp, GlassBorder)
            ) { Text(tr("Go to gallery"), color = Ink) }
        }
    }
}

private fun captureResolution(aspect: CaptureAspect): ResolutionSelector {
    // Full is cropped from the 16:9 stream, the closest sensor shape to a phone screen.
    val wide = aspect == CaptureAspect.RATIO_16_9 || aspect == CaptureAspect.FULL
    return ResolutionSelector.Builder()
        .setAspectRatioStrategy(
            if (wide) AspectRatioStrategy.RATIO_16_9_FALLBACK_AUTO_STRATEGY else AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY
        )
        .setResolutionStrategy(
            ResolutionStrategy(
                if (wide) MAX_CAPTURE_16_9 else MAX_CAPTURE_4_3,
                ResolutionStrategy.FALLBACK_RULE_CLOSEST_LOWER_THEN_HIGHER
            )
        )
        .build()
}

private fun previewResolution(aspect: CaptureAspect): ResolutionSelector =
    ResolutionSelector.Builder()
        .setAspectRatioStrategy(
            AspectRatioStrategy(
                if (aspect == CaptureAspect.RATIO_16_9 || aspect == CaptureAspect.FULL) AspectRatio.RATIO_16_9 else AspectRatio.RATIO_4_3,
                AspectRatioStrategy.FALLBACK_RULE_AUTO
            )
        )
        .build()

private fun StampAnchor.isTopRow(): Boolean =
    this == StampAnchor.TOP_LEFT || this == StampAnchor.TOP_CENTER || this == StampAnchor.TOP_RIGHT

/**
 * Where a dragged stamp lands. Bar is a full-width strip, so it only snaps to
 * the top or bottom edge; Minimal can sit in any of the nine cells.
 */
private fun snapForTemplate(anchor: StampAnchor, template: StampTemplate?): StampAnchor = when (template) {
    StampTemplate.BAR -> when (anchor) {
        StampAnchor.TOP_LEFT, StampAnchor.TOP_CENTER, StampAnchor.TOP_RIGHT -> StampAnchor.TOP_CENTER
        else -> StampAnchor.BOTTOM_CENTER
    }
    else -> anchor
}

/**
 * The way the phone is held, from the sensor's [degrees]. A new side is taken only 15° past the
 * halfway line, so a phone held near 45° keeps its side instead of flipping back and forth.
 */
internal fun steadyRotation(degrees: Int, current: Int): Int {
    val centre = when (current) {
        Surface.ROTATION_270 -> 90
        Surface.ROTATION_180 -> 180
        Surface.ROTATION_90 -> 270
        else -> 0
    }
    val away = Math.floorMod(degrees - centre, 360).let { minOf(it, 360 - it) }
    if (away <= 60) return current
    return when (Math.floorMod(degrees, 360)) {
        in 45 until 135 -> Surface.ROTATION_270
        in 135 until 225 -> Surface.ROTATION_180
        in 225 until 315 -> Surface.ROTATION_90
        else -> Surface.ROTATION_0
    }
}

/**
 * How far to turn on-screen icons so they read upright: the difference
 * between how the phone is physically held and how the UI is laid out,
 * normalised to -180..180 so the animation takes the short way round.
 */
private fun uprightAngle(deviceRotation: Int, displayRotation: Int): Float {
    fun deg(r: Int) = when (r) {
        Surface.ROTATION_90 -> 90
        Surface.ROTATION_180 -> 180
        Surface.ROTATION_270 -> 270
        else -> 0
    }
    var a = (deg(deviceRotation) - deg(displayRotation)) % 360
    if (a > 180) a -= 360
    if (a <= -180) a += 360
    return a.toFloat()
}

internal data class FrameRect(val x: Dp, val y: Dp, val width: Dp, val height: Dp)

/**
 * The portrait frame, stock-camera style. [area43] is the 4:3 area's height
 * under the top bar (it may be shorter than width * 4/3 on short screens).
 */
/** Height of the 4:3 area under the top bar: full width when it fits, else what the controls leave. */
internal fun portraitArea43(screenW: Dp, screenH: Dp, topY: Dp, navInset: Dp, controlsRoom: Dp): Dp =
    minOf(screenW * 4f / 3f, screenH - navInset - topY - controlsRoom).coerceAtLeast(0.dp)

internal fun portraitFrame(aspect: CaptureAspect, screenW: Dp, screenH: Dp, topY: Dp, area43: Dp): FrameRect = when (aspect) {
    CaptureAspect.RATIO_4_3 -> {
        val w = minOf(screenW, area43 * 3f / 4f)
        FrameRect((screenW - w) / 2, topY, w, area43)
    }
    CaptureAspect.RATIO_1_1 -> {
        val side = minOf(screenW, area43)
        FrameRect((screenW - side) / 2, topY + (area43 - side) / 2, side, side)
    }
    CaptureAspect.RATIO_16_9 -> {
        var w = screenW
        var h = screenW * 16f / 9f
        if (h > screenH) { h = screenH; w = screenH * 9f / 16f }
        FrameRect((screenW - w) / 2, minOf(topY, screenH - h).coerceAtLeast(0.dp), w, h)
    }
    CaptureAspect.FULL -> FrameRect(0.dp, 0.dp, screenW, screenH)
}

/** Width / height of the on-screen frame for this capture aspect and orientation; null = fill the space. */
private fun viewfinderRatio(aspect: CaptureAspect, landscape: Boolean): Float? {
    val portrait = when (aspect) {
        CaptureAspect.RATIO_4_3 -> 3f / 4f
        CaptureAspect.RATIO_16_9 -> 9f / 16f
        CaptureAspect.RATIO_1_1 -> 1f
        CaptureAspect.FULL -> return null
    }
    return if (landscape) 1f / portrait else portrait
}

/** Not a CameraX flash mode: the app's own "torch" step (a constant light). */
private const val FLASH_TORCH = 100
private const val GRID_OFF = 0
private const val GRID_ON = 1
private const val GRID_LEVEL = 2

/** Battery saver: how long the camera waits for a touch before it rests. */
private const val REST_AFTER_MS = 30_000L

/** The calmest frame rate this camera offers that still looks like live video; null = leave it to the camera. */
private fun calmFrameRate(provider: ProcessCameraProvider, lens: CameraSelector): android.util.Range<Int>? = runCatching {
    provider.getCameraInfo(lens).supportedFrameRateRanges.filter { it.upper in 15..24 }.minWithOrNull(compareBy({ it.upper }, { it.lower }))
}.getOrNull()

/** Shows [content] for 3 s after each new [since]. */
@Composable
private fun TimedVisibility(since: Long, modifier: Modifier, content: @Composable () -> Unit) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(since) {
        if (since == 0L) return@LaunchedEffect
        visible = true
        delay(3_000)
        visible = false
    }
    AnimatedVisibility(visible, modifier, enter = fadeIn(tween(160)), exit = fadeOut(tween(160))) { content() }
}

private fun gridIcon(mode: Int): ImageVector = when (mode) { GRID_OFF -> Icons.Filled.GridOff; GRID_LEVEL -> Icons.Filled.Straighten; else -> Icons.Filled.GridOn }

private fun gridLabel(mode: Int): String = when (mode) { GRID_OFF -> tr("Grid off"); GRID_LEVEL -> tr("Grid and level on"); else -> tr("Grid on") }

private fun timerIcon(seconds: Int): ImageVector = when (seconds) { 3 -> Icons.Filled.Timer3; 10 -> Icons.Filled.Timer10; else -> Icons.Filled.TimerOff }

private fun nextTimer(s: Int): Int = when (s) { 0 -> 3; 3 -> 10; else -> 0 }

/** Device gravity [x, y, z] turned into screen axes for the display's rotation. */
private fun toScreenAxes(g: FloatArray, displayRotation: Int): FloatArray = when (displayRotation) {
    Surface.ROTATION_90 -> floatArrayOf(-g[1], g[0], g[2])
    Surface.ROTATION_180 -> floatArrayOf(-g[0], -g[1], g[2])
    Surface.ROTATION_270 -> floatArrayOf(g[1], -g[0], g[2])
    else -> g
}

@androidx.annotation.OptIn(androidx.camera.camera2.interop.ExperimentalCamera2Interop::class)
private fun lockFocusExposure(cam: Camera, point: androidx.camera.core.MeteringPoint, interop: Boolean) {
    val action = FocusMeteringAction.Builder(
        point,
        FocusMeteringAction.FLAG_AF or FocusMeteringAction.FLAG_AE or FocusMeteringAction.FLAG_AWB
    ).disableAutoCancel().build()
    runCatching { cam.cameraControl.startFocusAndMetering(action) }
    // A true AE/AWB lock where the camera allows it; the phone maker's modes ignore these options.
    if (interop) runCatching {
        cam.cameraControl.applyCamera2InteropAsync {
            setCaptureRequestOption(android.hardware.camera2.CaptureRequest.CONTROL_AE_LOCK, true)
            setCaptureRequestOption(android.hardware.camera2.CaptureRequest.CONTROL_AWB_LOCK, true)
        }
    }
}

@androidx.annotation.OptIn(androidx.camera.camera2.interop.ExperimentalCamera2Interop::class)
private fun unlockFocusExposure(cam: Camera, interop: Boolean) {
    runCatching { cam.cameraControl.cancelFocusAndMetering() }
    // Only our two keys: other Camera2 options set on this camera stay as they are.
    if (interop) runCatching {
        cam.cameraControl.applyCamera2InteropAsync {
            clearCaptureRequestOption(android.hardware.camera2.CaptureRequest.CONTROL_AE_LOCK)
            clearCaptureRequestOption(android.hardware.camera2.CaptureRequest.CONTROL_AWB_LOCK)
        }
    }
}

/**
 * A horizon line that turns with the phone, green within 1 degree of level
 * (upright or sideways). Reads the sensor in the draw phase only, so it
 * never recomposes the camera screen.
 */
@Composable
private fun LevelIndicator(gravity: () -> FloatArray?) {
    androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
        val g = gravity() ?: return@Canvas
        val tilt = Tilt.fromGravity(g[0], g[1], g[2])
        val angle = Tilt.horizonAngle(g[0], g[1])
        val color = if (tilt.level) Color(0xFF4CD07D) else Color.White.copy(alpha = 0.85f)
        val half = size.minDimension * 0.28f
        val c = center
        // Fixed reference ticks either side, then the moving horizon.
        drawLine(Color.White.copy(alpha = 0.5f), c.copy(x = c.x - half - 28f), c.copy(x = c.x - half - 8f), strokeWidth = 3f)
        drawLine(Color.White.copy(alpha = 0.5f), c.copy(x = c.x + half + 8f), c.copy(x = c.x + half + 28f), strokeWidth = 3f)
        rotate(angle, c) {
            drawLine(color, c.copy(x = c.x - half), c.copy(x = c.x + half), strokeWidth = 4f)
        }
    }
}

private fun nextFlash(mode: Int): Int = when (mode) {
    ImageCapture.FLASH_MODE_AUTO -> ImageCapture.FLASH_MODE_ON
    ImageCapture.FLASH_MODE_ON -> FLASH_TORCH
    FLASH_TORCH -> ImageCapture.FLASH_MODE_OFF
    else -> ImageCapture.FLASH_MODE_AUTO
}

private fun flashIcon(mode: Int): ImageVector = when (mode) {
    ImageCapture.FLASH_MODE_ON -> Icons.Filled.FlashOn
    FLASH_TORCH -> Icons.Filled.FlashlightOn
    ImageCapture.FLASH_MODE_OFF -> Icons.Filled.FlashOff
    else -> Icons.Filled.FlashAuto
}

private fun flashLabel(mode: Int): String = when (mode) {
    ImageCapture.FLASH_MODE_ON -> tr("Flash on")
    FLASH_TORCH -> tr("Torch on")
    ImageCapture.FLASH_MODE_OFF -> tr("Flash off")
    else -> tr("Flash auto")
}

private fun nextAspect(a: CaptureAspect): CaptureAspect = when (a) {
    CaptureAspect.RATIO_4_3 -> CaptureAspect.RATIO_16_9
    CaptureAspect.RATIO_16_9 -> CaptureAspect.RATIO_1_1
    CaptureAspect.RATIO_1_1 -> CaptureAspect.FULL
    CaptureAspect.FULL -> CaptureAspect.RATIO_4_3
}

private fun aspectLabel(a: CaptureAspect): String = when (a) {
    CaptureAspect.RATIO_4_3 -> "4:3"
    CaptureAspect.RATIO_16_9 -> "16:9"
    CaptureAspect.RATIO_1_1 -> "1:1"
    CaptureAspect.FULL -> tr("Full")
}

/** What this screen currently has bound (use cases or an extension session), so it can unbind exactly that. */
private class BoundUseCases {
    private var useCases: Array<UseCase> = emptyArray()
    private var session: SessionConfig? = null

    fun set(vararg cases: UseCase) {
        useCases = arrayOf(*cases)
        session = null
    }

    fun set(config: SessionConfig) {
        session = config
        useCases = emptyArray()
    }

    fun unbindFrom(provider: ProcessCameraProvider) {
        session?.let { runCatching { provider.unbind(it) } }
        if (useCases.isNotEmpty()) runCatching { provider.unbind(*useCases) }
        session = null
        useCases = emptyArray()
    }
}

/**
 * The display's rotation as observable state. A 180° flip between the two
 * landscape orientations is not a configuration change, so nothing else would
 * notice it and the photo would be saved upside down.
 */
@Composable
private fun rememberDisplayRotation(): Int {
    val view = LocalView.current
    val context = LocalContext.current
    var rotation by remember { mutableIntStateOf(view.display?.rotation ?: Surface.ROTATION_0) }
    DisposableEffect(view) {
        val dm = context.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
        val listener = object : DisplayManager.DisplayListener {
            override fun onDisplayChanged(displayId: Int) {
                val d = view.display ?: return
                if (d.displayId == displayId) rotation = d.rotation
            }
            override fun onDisplayAdded(displayId: Int) = Unit
            override fun onDisplayRemoved(displayId: Int) = Unit
        }
        dm.registerDisplayListener(listener, android.os.Handler(android.os.Looper.getMainLooper()))
        view.display?.let { rotation = it.rotation }
        onDispose { dm.unregisterDisplayListener(listener) }
    }
    return rotation
}

private suspend fun Context.getCameraProvider(): ProcessCameraProvider = suspendCancellableCoroutine { cont ->
    val future = ProcessCameraProvider.getInstance(this)
    future.addListener({
        if (!cont.isActive) return@addListener
        // A broken camera HAL or service throws here; never let it crash the app.
        try {
            cont.resume(future.get())
        } catch (e: Exception) {
            cont.resumeWithException(e)
        }
    }, ContextCompat.getMainExecutor(this))
}

private suspend fun Context.getExtensionsManager(provider: ProcessCameraProvider): ExtensionsManager =
    suspendCancellableCoroutine { cont ->
        val future = ExtensionsManager.getInstanceAsync(this, provider)
        future.addListener(
            {
                if (cont.isActive) {
                    try {
                        cont.resume(future.get())
                    } catch (e: Exception) {
                        cont.resumeWithException(e)
                    }
                }
            },
            ContextCompat.getMainExecutor(this)
        )
    }

/** System auto-rotate (the quick-settings toggle). */
private fun isAutoRotateOn(context: Context): Boolean = runCatching {
    android.provider.Settings.System.getInt(context.contentResolver, android.provider.Settings.System.ACCELEROMETER_ROTATION) == 1
}.getOrDefault(true)

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/**
 * Lays [content] out in the saved photo's own orientation: for a quarter turn
 * it gets this box's height as its width (and vice versa), then is turned by
 * [angle] around the centre, so a landscape shot's stamp previews along the
 * edge that becomes the photo's bottom.
 */
@Composable
private fun RotatedFrame(angle: Float, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val quarter = (kotlin.math.abs(angle.toInt()) / 90) % 2 == 1
    Layout(content = content, modifier = modifier.graphicsLayer { rotationZ = angle }) { measurables, constraints ->
        val w = constraints.maxWidth
        val h = constraints.maxHeight
        val cw = if (quarter) h else w
        val ch = if (quarter) w else h
        val placeable = measurables.firstOrNull()?.measure(androidx.compose.ui.unit.Constraints.fixed(cw, ch))
        layout(w, h) { placeable?.place((w - cw) / 2, (h - ch) / 2) }
    }
}

/** A point on the screen frame, as a fraction, mapped into the turned photo's own frame. */
private fun photoAnchor(fx: Float, fy: Float, angle: Float): StampAnchor = when (((angle.toInt() % 360) + 360) % 360) {
    90 -> anchorForFraction(fy, 1f - fx)
    180 -> anchorForFraction(1f - fx, 1f - fy)
    270 -> anchorForFraction(1f - fy, fx)
    else -> anchorForFraction(fx, fy)
}

private fun shareImage(context: Context, uriString: String) {
    val uri = Uri.parse(uriString)
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "image/jpeg"
        putExtra(Intent.EXTRA_STREAM, uri)
        clipData = ClipData.newRawUri(null, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    runCatching { context.startActivity(Intent.createChooser(intent, tr("Share photo"))) }
        .onFailure { AppErrors.report(tr("Couldn't open sharing. Try again.")) }
}

/**
 * The current preview frame at half size, for the freeze-frame. The GPU scales it while
 * reading it back, so it costs a quarter of a full copy to read and to draw; behind the
 * moving controls nobody sees the difference.
 */
private fun PreviewView.halfSizeFrame(): ImageBitmap? = runCatching {
    val texture = (0 until childCount).map { getChildAt(it) }.filterIsInstance<android.view.TextureView>().firstOrNull()
    // CameraX lays the texture out in the sensor's shape and corrects it with the view's scale, which
    // getBitmap leaves out: without it the frozen picture is squashed.
    val w = texture?.let { (it.width * kotlin.math.abs(it.scaleX) / 2).roundToInt() } ?: 0
    val h = texture?.let { (it.height * kotlin.math.abs(it.scaleY) / 2).roundToInt() } ?: 0
    val bitmap = if (texture != null && w > 0 && h > 0) texture.getBitmap(w, h) else bitmap
    bitmap?.asImageBitmap()
}.getOrNull()
