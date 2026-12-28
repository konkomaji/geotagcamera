package com.geotagcamera.geotagginglocationonphoto.ui.nav

import com.geotagcamera.geotagginglocationonphoto.ui.common.Ask
import android.os.Build
import android.view.RoundedCorner
import androidx.activity.BackEventCompat
import androidx.compose.animation.AnimatedContentScope
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.navigation.NamedNavArgument
import androidx.navigation.NavGraphBuilder
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.geotagcamera.geotagginglocationonphoto.data.PhotoEntity
import com.geotagcamera.geotagginglocationonphoto.ui.detail.PhotoPager
import com.geotagcamera.geotagginglocationonphoto.ui.gallery.GalleryViewModel
import com.geotagcamera.geotagginglocationonphoto.ui.gallery.PhotoMapScreen
import com.geotagcamera.geotagginglocationonphoto.i18n.LangStore
import com.geotagcamera.geotagginglocationonphoto.i18n.tr
import androidx.lifecycle.Lifecycle
import androidx.compose.runtime.collectAsState
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.animation.slideInHorizontally
import androidx.compose.foundation.background
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.geotagcamera.geotagginglocationonphoto.ui.common.LocalPowerSaving
import com.geotagcamera.geotagginglocationonphoto.ui.theme.Motion
import com.geotagcamera.geotagginglocationonphoto.ui.settings.AppearanceScreen
import com.geotagcamera.geotagginglocationonphoto.ui.settings.BatterySaverScreen
import com.geotagcamera.geotagginglocationonphoto.ui.settings.CameraSavingScreen
import com.geotagcamera.geotagginglocationonphoto.ui.settings.HelpScreen
import com.geotagcamera.geotagginglocationonphoto.ui.settings.ProfileScreen
import com.geotagcamera.geotagginglocationonphoto.ui.settings.SettingsPage
import com.geotagcamera.geotagginglocationonphoto.ui.settings.StampSettingsScreen
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.geotagcamera.geotagginglocationonphoto.ui.capture.CaptureScreen
import com.geotagcamera.geotagginglocationonphoto.ui.detail.PhotoDetailScreen
import com.geotagcamera.geotagginglocationonphoto.ui.gallery.GalleryScreen
import com.geotagcamera.geotagginglocationonphoto.ui.launch.LaunchScreen
import com.geotagcamera.geotagginglocationonphoto.ui.legal.AboutLegalScreen
import com.geotagcamera.geotagginglocationonphoto.ui.onboarding.PermissionPrimerScreen
import com.geotagcamera.geotagginglocationonphoto.ui.settings.SettingsScreen
import com.geotagcamera.geotagginglocationonphoto.ui.theme.SystemBarIcons
import com.geotagcamera.geotagginglocationonphoto.ui.verify.VerifyScreen

/**
 * Route layout, per the plan at docs/progress.md (session 3, Phase 0):
 * launch (start) -> onboarding (first-run only) -> the camera, which is home.
 * The thumbnail opens the gallery, the gear opens Settings, and Back always
 * returns to where the person came from. There is no bottom bar.
 */
private object Routes {
    const val CAPTURE = "capture"
    const val GALLERY = "gallery"
    const val SETTINGS = "settings"
    const val STAMP = "stampSettings"
    const val PROFILE = "profile"
    const val CAMERA_SAVING = "cameraSaving"
    const val BATTERY = "batterySaver"
    const val APPEARANCE = "appearance"
    const val HELP = "help"
    const val LAUNCH = "launch"
    const val ONBOARDING = "onboarding"
    const val PHOTO_DETAIL = "photoDetail/{photoId}"
    const val VERIFY = "verify?uri={uri}"
    const val ABOUT_LEGAL = "aboutLegal"
    const val OFFLINE_MAPS = "offlineMaps"
    const val CHOOSE_AREA = "chooseArea"
    const val LANGUAGE = "language"
    const val PHOTO_MAP = "photoMap"
    const val LEGAL_DOC = "legal/{doc}"
    const val REPORT = "report?crash={crash}"
    const val REPORT_THREAD = "reportThread/{id}"
    fun reportThread(id: String) = "reportThread/$id"

    fun legal(doc: com.geotagcamera.geotagginglocationonphoto.ui.legal.LegalDoc) = "legal/${doc.name}"
    fun report(crash: Boolean = false) = "report?crash=$crash"

    fun photoDetail(photoId: Long) = "photoDetail/$photoId"
    fun verify(uri: String? = null) = if (uri != null) "verify?uri=$uri" else "verify"
}

@Composable
fun GeoTagCameraApp(
    shareUri: String? = null,
    onShareConsumed: () -> Unit = {},
    /** A report conversation to open, from a "developer answered" notification. */
    openThread: String? = null,
    onThreadConsumed: () -> Unit = {},
    /** From an app-icon shortcut or the widget. */
    openPage: com.geotagcamera.geotagginglocationonphoto.widget.QuickPage? = null,
    onPageConsumed: () -> Unit = {},
    darkPages: Boolean = isSystemInDarkTheme()
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    // Launch and the camera are always dark; everything else follows Settings > Appearance.
    val chromeRoute = currentRoute == null || currentRoute in setOf(Routes.LAUNCH, Routes.CAPTURE)
    SystemBarIcons(darkBackground = chromeRoute || darkPages)

    // After a crash, offer (never force) to email the details, once the camera is up.
    val appContext = androidx.compose.ui.platform.LocalContext.current

    // Google Play build: ask about usage statistics once, on the camera after onboarding.
    val analyticsConsent by com.geotagcamera.geotagginglocationonphoto.analytics.Analytics.consent.collectAsState()
    val consentShowing = com.geotagcamera.geotagginglocationonphoto.analytics.Analytics.isAvailable &&
        !analyticsConsent.asked && currentRoute == Routes.CAPTURE
    if (consentShowing) {
        com.geotagcamera.geotagginglocationonphoto.ui.consent.AnalyticsConsentDialog(onDone = {})
    }
    androidx.compose.runtime.LaunchedEffect(currentRoute) {
        com.geotagcamera.geotagginglocationonphoto.analytics.Analytics.screen(currentRoute)
    }

    // Errors from background work anywhere in the app (see util/SafeCoroutines.kt).
    androidx.compose.runtime.LaunchedEffect(Unit) {
        com.geotagcamera.geotagginglocationonphoto.util.AppErrors.events.collect { message ->
            android.widget.Toast.makeText(appContext, message, android.widget.Toast.LENGTH_LONG).show()
        }
    }
    var crashOffer by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
    // Never stacked on the consent dialog: the crash offer waits until consent is answered.
    androidx.compose.runtime.LaunchedEffect(currentRoute == Routes.CAPTURE && !consentShowing) {
        if (currentRoute == Routes.CAPTURE && !consentShowing &&
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                com.geotagcamera.geotagginglocationonphoto.support.CrashCatcher.pending(appContext)
            } != null
        ) crashOffer = true
    }
    if (crashOffer && !consentShowing) {
        Ask(
            tr("The app closed by mistake"),
            tr("Send the details, so it can be fixed? You read the report first. Your photos and locations are not in it."),
            onDismiss = {},
            quiet = tr("No, delete it"), onQuiet = { crashOffer = false; com.geotagcamera.geotagginglocationonphoto.support.CrashCatcher.clear(appContext) },
            main = tr("Read the report"), onMain = { crashOffer = false; navController.navigate(Routes.report(crash = true)) }
        )
    }

    // A shared "verify this photo" image is held here (not threaded through the
    // route's query arg, which can't safely carry a content:// Uri) and read by
    // the verify destination once, then cleared.
    var pendingVerifyUri by rememberSaveable { mutableStateOf<String?>(null) }

    // A second tap while a page is sliding out would close the page below it too, down to an empty screen.
    val back: () -> Unit = {
        if (navController.currentBackStackEntry?.lifecycle?.currentState == Lifecycle.State.RESUMED) navController.popBackStack()
    }
    // The camera is at the bottom of the back stack, once: a second entry would bind the camera twice.
    val toCamera: () -> Unit = { navController.popBackStack(Routes.CAPTURE, inclusive = false) }
    fun fromCamera(route: String) = navController.navigate(route) { launchSingleTop = true }
    val openSettingsPage: (SettingsPage) -> Unit = { page ->
        navController.navigate(
            when (page) {
                SettingsPage.STAMP -> Routes.STAMP
                SettingsPage.PROFILE -> Routes.PROFILE
                SettingsPage.CAMERA -> Routes.CAMERA_SAVING
                SettingsPage.OFFLINE_MAPS -> Routes.OFFLINE_MAPS
                SettingsPage.APPEARANCE -> Routes.APPEARANCE
                SettingsPage.VERIFY -> Routes.verify()
                SettingsPage.HELP -> Routes.HELP
                SettingsPage.ABOUT -> Routes.ABOUT_LEGAL
            }
        )
    }
    val calm = LocalPowerSaving.current
    val shift = with(LocalDensity.current) { PAGE_SHIFT.roundToPx() }
    val cardShift = with(LocalDensity.current) { CARD_SHIFT.roundToPx() }
    // Launch (and first-run onboarding) navigate on with popUpTo(inclusive), which would pop
    // anything pushed on top of them meanwhile. So a notification or a shared image opens only
    // once they have handed over to the app proper (on a warm start that is immediately).
    val handedOver = currentRoute != null && currentRoute != Routes.LAUNCH && currentRoute != Routes.ONBOARDING
    LaunchedEffect(openThread, handedOver) {
        if (!openThread.isNullOrBlank() && handedOver) {
            navController.navigate(Routes.reportThread(openThread))
            onThreadConsumed()
        }
    }
    LaunchedEffect(openPage, handedOver) {
        if (openPage != null && handedOver) {
            toCamera()
            if (openPage == com.geotagcamera.geotagginglocationonphoto.widget.QuickPage.GALLERY) fromCamera(Routes.GALLERY)
            onPageConsumed()
        }
    }
    LaunchedEffect(shareUri, handedOver) {
        if (!shareUri.isNullOrBlank() && handedOver) {
            pendingVerifyUri = shareUri
            navController.navigate(Routes.verify())
            onShareConsumed()
        }
    }

    NavHost(
        navController = navController,
        startDestination = Routes.LAUNCH,
        modifier = Modifier.background(MaterialTheme.colorScheme.background),
        // A page moves as one: in from the right, Back from the left. To and from the
        // dark camera there is no movement, and with the battery saver there is none anywhere.
        enterTransition = { if (isCameraSwitch()) EnterTransition.None else pageIn(if (calm) 0 else shift) },
        exitTransition = { if (isCameraSwitch()) ExitTransition.None else fadeOut(tween(Motion.QUICK)) },
        popEnterTransition = { if (isCameraSwitch()) EnterTransition.None else pageIn(if (calm) 0 else -shift) },
        popExitTransition = { if (isCameraSwitch()) ExitTransition.None else fadeOut(tween(Motion.QUICK)) },
        // The back swipe: the page follows the finger as a card, and the page below is already there.
        predictivePopEnterTransition = { EnterTransition.None },
        predictivePopExitTransition = { edge -> if (calm) fadeOut(tween(Motion.QUICK)) else cardOut(if (edge == BackEventCompat.EDGE_RIGHT) -cardShift else cardShift) }
    ) {
        composable(Routes.LAUNCH) {
            LaunchScreen(
                quick = openPage != null,
                onNavigateToOnboarding = {
                    navController.navigate(Routes.ONBOARDING) {
                        popUpTo(Routes.LAUNCH) { inclusive = true }
                    }
                },
                onNavigateToCapture = {
                    navController.navigate(Routes.CAPTURE) {
                        popUpTo(Routes.LAUNCH) { inclusive = true }
                    }
                }
            )
        }
        composable(Routes.ONBOARDING) {
            PermissionPrimerScreen(
                onContinue = {
                    navController.navigate(Routes.CAPTURE) {
                        popUpTo(Routes.ONBOARDING) { inclusive = true }
                    }
                }
            )
        }
        composable(Routes.CAPTURE) {
            CaptureScreen(
                onOpenGallery = { fromCamera(Routes.GALLERY) },
                onOpenSettings = { fromCamera(Routes.SETTINGS) },
                onOpenBattery = { fromCamera(Routes.BATTERY) }
            )
        }
        page(Routes.GALLERY) {
            GalleryScreen(
                onOpenPhoto = { id -> navController.navigate(Routes.photoDetail(id)) },
                onBack = toCamera,
                onOpenMap = { navController.navigate(Routes.PHOTO_MAP) },
                onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                onVerifyExternal = { uriStr ->
                    pendingVerifyUri = uriStr
                    navController.navigate(Routes.verify())
                }
            )
        }
        page(Routes.SETTINGS) {
            SettingsScreen(onBack = back, onOpen = openSettingsPage)
        }
        page(Routes.STAMP) { StampSettingsScreen(onBack = back) }
        page(Routes.PROFILE) { ProfileScreen(onBack = back) }
        page(Routes.CAMERA_SAVING) { CameraSavingScreen(onBack = back, onOpenBattery = { navController.navigate(Routes.BATTERY) }) }
        page(Routes.BATTERY) { BatterySaverScreen(onBack = back) }
        page(Routes.APPEARANCE) { AppearanceScreen(onBack = back, onOpenLanguage = { navController.navigate(Routes.LANGUAGE) }) }
        page(Routes.HELP) {
            HelpScreen(onBack = back, onReport = { navController.navigate(Routes.report()) }, onOpenThread = { navController.navigate(Routes.reportThread(it)) })
        }
        page(
            route = Routes.PHOTO_DETAIL,
            arguments = listOf(navArgument("photoId") { type = NavType.LongType })
        ) { entry ->
            val photoId = entry.arguments?.getLong("photoId") ?: return@page
            // The gallery below shares its list, so a swipe goes to the next photo of that list.
            val gallery = remember(entry) { runCatching { navController.getBackStackEntry(Routes.GALLERY) }.getOrNull() }
            val shown = gallery?.let { viewModel<GalleryViewModel>(it).shown.collectAsStateWithLifecycle().value }
            // Fixed while the page is open: a photo that stops matching must not shift the pages.
            var photos by remember(entry) { mutableStateOf<List<PhotoEntity>?>(null) }
            if (photos == null) photos = shown?.photos?.takeIf { list -> list.any { it.id == photoId } }
            val list = photos
            val openVerify: (String) -> Unit = { uriStr ->
                pendingVerifyUri = uriStr
                navController.navigate(Routes.verify())
            }
            // Not `back`: that one ignores calls while a system prompt is in front, and this comes only once.
            val onDeleted: () -> Unit = { if (navController.currentBackStackEntry?.id == entry.id) navController.popBackStack() }
            if (list != null) {
                PhotoPager(list, photoId, onBack = back, onDeleted = onDeleted)
            } else if (gallery == null || shown != null) {
                PhotoDetailScreen(photoId = photoId, onBack = back, onDeleted = onDeleted)
            }
        }
        page(Routes.PHOTO_MAP) { entry ->
            val gallery = remember(entry) { navController.getBackStackEntry(Routes.GALLERY) }
            PhotoMapScreen(
                viewModel = viewModel(gallery),
                onBack = back,
                onOpenPhoto = { id -> navController.navigate(Routes.photoDetail(id)) }
            )
        }
        page(
            route = Routes.VERIFY,
            arguments = listOf(navArgument("uri") {
                type = NavType.StringType
                nullable = true
                defaultValue = null
            })
        ) { entry ->
            // A pending (shared or picked) Uri is consumed once, so opening Verify
            // later from Settings doesn't re-check an old file whose grant is gone.
            val uri = remember(entry) {
                entry.arguments?.getString("uri") ?: pendingVerifyUri.also { pendingVerifyUri = null }
            }
            VerifyScreen(uri = uri, onBack = back)
        }
        page(Routes.ABOUT_LEGAL) {
            AboutLegalScreen(
                onBack = back,
                onOpenDoc = { navController.navigate(Routes.legal(it)) }
            )
        }
        page(Routes.LEGAL_DOC) { entry ->
            val doc = com.geotagcamera.geotagginglocationonphoto.ui.legal.LegalDoc.fromName(entry.arguments?.getString("doc"))
                ?: com.geotagcamera.geotagginglocationonphoto.ui.legal.LegalDoc.PRIVACY
            com.geotagcamera.geotagginglocationonphoto.ui.legal.LegalDocScreen(doc, onBack = back, onOpenDoc = { navController.navigate(Routes.legal(it)) })
        }
        page(
            route = Routes.REPORT,
            arguments = listOf(androidx.navigation.navArgument("crash") { type = androidx.navigation.NavType.BoolType; defaultValue = false })
        ) { entry ->
            com.geotagcamera.geotagginglocationonphoto.support.ReportProblemScreen(
                onBack = back,
                fromCrash = entry.arguments?.getBoolean("crash") == true,
                onOpenThread = { id ->
                    navController.navigate(Routes.reportThread(id)) { popUpTo(Routes.REPORT) { inclusive = true } }
                }
            )
        }
        page(
            route = Routes.REPORT_THREAD,
            arguments = listOf(androidx.navigation.navArgument("id") { type = androidx.navigation.NavType.StringType })
        ) { entry ->
            com.geotagcamera.geotagginglocationonphoto.support.ReportThreadScreen(
                id = entry.arguments?.getString("id").orEmpty(),
                onBack = back
            )
        }
        if (LangStore.ENABLED) page(Routes.LANGUAGE) {
            com.geotagcamera.geotagginglocationonphoto.ui.language.LanguageScreen(onBack = back)
        }
        page(Routes.OFFLINE_MAPS) {
            com.geotagcamera.geotagginglocationonphoto.ui.maps.OfflineMapsScreen(onBack = back, onChoose = { navController.navigate(Routes.CHOOSE_AREA) })
        }
        page(Routes.CHOOSE_AREA) { entry ->
            val maps = remember(entry) { navController.getBackStackEntry(Routes.OFFLINE_MAPS) }
            com.geotagcamera.geotagginglocationonphoto.ui.maps.ChooseAreaScreen(onBack = back, viewModel = viewModel(maps))
        }
    }
}

/**
 * A page that can be swiped back. While it leaves, it has the corners of the phone's own screen,
 * so it starts exactly at the glass and never looks like a square box, plus a thin edge that
 * separates it from the page below in the dark theme.
 */
private fun NavGraphBuilder.page(
    route: String,
    arguments: List<NamedNavArgument> = emptyList(),
    content: @Composable AnimatedContentScope.(NavBackStackEntry) -> Unit
) = composable(route, arguments) { entry ->
    val corner = screenCorner()
    val edge = MaterialTheme.colorScheme.outlineVariant
    val leaving = transition.targetState == EnterExitState.PostExit
    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer {
                clip = leaving
                shape = if (leaving) RoundedCornerShape(corner) else RectangleShape
                shadowElevation = if (leaving) 12.dp.toPx() else 0f
            }
            .drawWithContent {
                drawContent()
                if (leaving) drawRoundRect(edge, cornerRadius = CornerRadius(corner), style = Stroke(2.dp.toPx()))
            }
    ) { content(entry) }
}

/** The corner radius of this phone's screen in pixels, or 24 dp when Android does not tell. */
@Composable
private fun screenCorner(): Float {
    val fallback = with(LocalDensity.current) { 24.dp.toPx() }
    val insets = LocalView.current.rootWindowInsets
    val radius = if (Build.VERSION.SDK_INT >= 31) insets?.getRoundedCorner(RoundedCorner.POSITION_TOP_LEFT)?.radius ?: 0 else 0
    return if (radius > 0) radius.toFloat() else fallback
}

private const val CARD_MS = 300
private val CARD_SHIFT = 16.dp

/** Follows the back swipe. It fades only at the very end, so a person who holds still sees both pages clearly. */
private fun cardOut(towards: Int): ExitTransition =
    scaleOut(tween(CARD_MS, easing = Motion.EaseOut), targetScale = 0.88f) +
        slideOutHorizontally(tween(CARD_MS, easing = Motion.EaseOut)) { towards } +
        fadeOut(tween(CARD_MS / 5, delayMillis = CARD_MS * 4 / 5))

/** How far a page travels when it opens. */
private val PAGE_SHIFT = 24.dp

private fun pageIn(from: Int): EnterTransition =
    fadeIn(tween(Motion.STANDARD)) + slideInHorizontally(tween(Motion.STANDARD, easing = Motion.EaseOut)) { from }

/**
 * To or from the camera: instant, like the stock camera opening its gallery. Blending the
 * live viewfinder with another page cost 28-37 ms frames (measured); the camera's saved last
 * frame already covers the moment the camera needs to start.
 */
private fun AnimatedContentTransitionScope<NavBackStackEntry>.isCameraSwitch(): Boolean =
    initialState.destination.route == Routes.CAPTURE || targetState.destination.route == Routes.CAPTURE
