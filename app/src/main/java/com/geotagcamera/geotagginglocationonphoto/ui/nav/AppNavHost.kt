package com.geotagcamera.geotagginglocationonphoto.ui.nav

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.geotagcamera.geotagginglocationonphoto.data.PhotoEntity
import com.geotagcamera.geotagginglocationonphoto.ui.detail.PhotoPager
import com.geotagcamera.geotagginglocationonphoto.ui.gallery.GalleryViewModel
import com.geotagcamera.geotagginglocationonphoto.ui.gallery.PhotoMapScreen
import com.geotagcamera.geotagginglocationonphoto.i18n.LangStore
import com.geotagcamera.geotagginglocationonphoto.i18n.tr
import androidx.lifecycle.Lifecycle
import com.geotagcamera.geotagginglocationonphoto.i18n.trKey
import androidx.compose.runtime.collectAsState
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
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
 * launch (start) -> onboarding (first-run only) -> the 3-tab shell (bottom
 * bar shown only for these) -> sibling top-level destinations for photo
 * detail, verify, and about/legal, none of which show the bottom bar.
 */
private sealed class Tab(val route: String, val label: String, val icon: ImageVector, val selectedIcon: ImageVector) {
    data object Capture : Tab("capture", trKey("Capture"), Icons.Outlined.PhotoCamera, Icons.Filled.PhotoCamera)
    data object Gallery : Tab("gallery", trKey("Gallery"), Icons.Outlined.PhotoLibrary, Icons.Filled.PhotoLibrary)
    data object Settings : Tab("settings", trKey("Settings"), Icons.Outlined.Settings, Icons.Filled.Settings)
}

private val tabs = listOf(Tab.Capture, Tab.Gallery, Tab.Settings)
private val tabRoutes = tabs.map { it.route }.toSet()

private object Routes {
    const val LAUNCH = "launch"
    const val ONBOARDING = "onboarding"
    const val PHOTO_DETAIL = "photoDetail/{photoId}"
    const val VERIFY = "verify?uri={uri}"
    const val ABOUT_LEGAL = "aboutLegal"
    const val OFFLINE_MAPS = "offlineMaps"
    const val LANGUAGE = "language"
    const val PHOTO_MAP = "photoMap"
    const val LEGAL_DOC = "legal/{doc}"
    const val REPORT = "report?crash={crash}"
    const val MY_REPORTS = "myReports"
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
    onThreadConsumed: () -> Unit = {}
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    // Capture is the immersive dark camera layer — the light tab bar would clash
    // over it, so it's hidden there; Gallery/Settings still show it (with a
    // Capture tab to return), and Capture reaches them via its own controls.
    val showBottomBar = currentRoute in tabRoutes && currentRoute != Tab.Capture.route

    // Launch, onboarding and the camera are always dark; everything else follows the system theme.
    val chromeRoute = currentRoute == null || currentRoute in setOf(Routes.LAUNCH, Routes.ONBOARDING, Tab.Capture.route)
    SystemBarIcons(darkBackground = chromeRoute || isSystemInDarkTheme())

    // After a crash, offer (never force) to email the details, once the camera is up.
    val appContext = androidx.compose.ui.platform.LocalContext.current

    // Google Play build: ask about usage statistics once, on the camera after onboarding.
    val analyticsConsent by com.geotagcamera.geotagginglocationonphoto.analytics.Analytics.consent.collectAsState()
    val consentShowing = com.geotagcamera.geotagginglocationonphoto.analytics.Analytics.isAvailable &&
        !analyticsConsent.asked && currentRoute == Tab.Capture.route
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
    androidx.compose.runtime.LaunchedEffect(currentRoute == Tab.Capture.route && !consentShowing) {
        if (currentRoute == Tab.Capture.route && !consentShowing &&
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                com.geotagcamera.geotagginglocationonphoto.support.CrashCatcher.pending(appContext)
            } != null
        ) crashOffer = true
    }
    if (crashOffer && !consentShowing) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = {},
            title = { androidx.compose.material3.Text(tr("GeoTag Camera closed or froze unexpectedly")) },
            text = { androidx.compose.material3.Text(tr("Send the crash details to the developer? You'll see the report before anything is sent. Your photos and locations are not included.")) },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = { crashOffer = false; navController.navigate(Routes.report(crash = true)) }) {
                    androidx.compose.material3.Text(tr("Write report"))
                }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { crashOffer = false; com.geotagcamera.geotagginglocationonphoto.support.CrashCatcher.clear(appContext) }) {
                    androidx.compose.material3.Text(tr("No, delete it"))
                }
            }
        )
    }

    // A shared "verify this photo" image is held here (not threaded through the
    // route's query arg, which can't safely carry a content:// Uri) and read by
    // the verify destination once, then cleared.
    var pendingVerifyUri by rememberSaveable { mutableStateOf<String?>(null) }

    // Tabs share one back stack rooted at Capture. Launch is popped on the way
    // in, so it can't be the popUpTo target (navigation would silently push a
    // second Capture on every round trip, each with its own camera binding).
    // A second tap while a page is sliding out would close the page below it too, down to an empty screen.
    val back: () -> Unit = {
        if (navController.currentBackStackEntry?.lifecycle?.currentState == Lifecycle.State.RESUMED) navController.popBackStack()
    }
    fun goToTab(route: String) = navController.navigate(route) {
        popUpTo(Tab.Capture.route) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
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
    LaunchedEffect(shareUri, handedOver) {
        if (!shareUri.isNullOrBlank() && handedOver) {
            pendingVerifyUri = shareUri
            navController.navigate(Routes.verify())
            onShareConsumed()
        }
    }

    // The outer Scaffold only owns the tab bar. Each destination pads itself by
    // the safe-drawing insets (AppScaffold, or Capture's own layout), and the
    // tab bar's height is consumed here so nothing counts the nav bar twice.
    Scaffold(
        contentWindowInsets = WindowInsets(0),
        bottomBar = {
            // Shown or hidden at once: animating its height would re-lay out the page on
            // every frame of the page transition (visible as a jump on Settings).
            if (showBottomBar) {
                NavigationBar {
                    tabs.forEach { tab ->
                        val selected = currentRoute == tab.route
                        NavigationBarItem(
                            selected = selected,
                            onClick = { goToTab(tab.route) },
                            icon = { Icon(if (selected) tab.selectedIcon else tab.icon, contentDescription = null) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.onSurface,
                                selectedTextColor = MaterialTheme.colorScheme.onSurface,
                                indicatorColor = MaterialTheme.colorScheme.secondaryContainer,
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                            ),
                            label = { Text(tr(tab.label), style = MaterialTheme.typography.labelLarge) }
                        )
                    }
                }
            }
        }
    ) { padding ->
        val contentModifier = Modifier.padding(padding).consumeWindowInsets(padding)

        NavHost(
            navController = navController,
            startDestination = Routes.LAUNCH,
            modifier = contentModifier,
            // Tabs cross-fade quickly with no gap (a gap shows the window colour as a flash
            // between the dark camera and the light pages); a page opened on top slides in
            // from the end and slides back out on Back.
            enterTransition = {
                if (isCameraSwitch()) EnterTransition.None else if (isTabSwitch()) fadeIn(tween(TAB_FADE_MS))
                else slideIntoContainer(AnimatedContentTransitionScope.SlideDirection.Start, tween(MOTION_MS)) { it / 5 } + fadeIn(tween(MOTION_MS))
            },
            exitTransition = {
                if (isCameraSwitch()) ExitTransition.None else if (isTabSwitch()) fadeOut(tween(TAB_FADE_MS))
                else slideOutOfContainer(AnimatedContentTransitionScope.SlideDirection.Start, tween(MOTION_MS)) { it / 10 } + fadeOut(tween(MOTION_SHORT_MS))
            },
            popEnterTransition = {
                if (isCameraSwitch()) EnterTransition.None else if (isTabSwitch()) fadeIn(tween(TAB_FADE_MS))
                else slideIntoContainer(AnimatedContentTransitionScope.SlideDirection.End, tween(MOTION_MS)) { it / 10 } + fadeIn(tween(MOTION_MS))
            },
            popExitTransition = {
                if (isCameraSwitch()) ExitTransition.None else if (isTabSwitch()) fadeOut(tween(TAB_FADE_MS))
                else slideOutOfContainer(AnimatedContentTransitionScope.SlideDirection.End, tween(MOTION_MS)) { it / 5 } + fadeOut(tween(MOTION_SHORT_MS))
            }
        ) {
            composable(Routes.LAUNCH) {
                LaunchScreen(
                    onNavigateToOnboarding = {
                        navController.navigate(Routes.ONBOARDING) {
                            popUpTo(Routes.LAUNCH) { inclusive = true }
                        }
                    },
                    onNavigateToCapture = {
                        navController.navigate(Tab.Capture.route) {
                            popUpTo(Routes.LAUNCH) { inclusive = true }
                        }
                    }
                )
            }
            composable(Routes.ONBOARDING) {
                PermissionPrimerScreen(
                    onContinue = {
                        navController.navigate(Tab.Capture.route) {
                            popUpTo(Routes.ONBOARDING) { inclusive = true }
                        }
                    }
                )
            }
            composable(Tab.Capture.route) {
                CaptureScreen(
                    onOpenGallery = { goToTab(Tab.Gallery.route) },
                    onOpenSettings = { goToTab(Tab.Settings.route) }
                )
            }
            composable(Tab.Gallery.route) {
                GalleryScreen(
                    onOpenPhoto = { id -> navController.navigate(Routes.photoDetail(id)) },
                    onOpenCamera = { goToTab(Tab.Capture.route) },
                    onOpenMap = { navController.navigate(Routes.PHOTO_MAP) },
                    onVerifyExternal = { uriStr ->
                        pendingVerifyUri = uriStr
                        navController.navigate(Routes.verify())
                    }
                )
            }
            composable(Tab.Settings.route) {
                SettingsScreen(
                    onOpenVerify = { navController.navigate(Routes.verify()) },
                    onOpenAboutLegal = { navController.navigate(Routes.ABOUT_LEGAL) },
                    onOpenOfflineMaps = { navController.navigate(Routes.OFFLINE_MAPS) },
                    onOpenReport = { navController.navigate(Routes.report()) },
                    onOpenLanguage = { navController.navigate(Routes.LANGUAGE) },
                    onOpenMyReports = { navController.navigate(Routes.MY_REPORTS) }
                )
            }
            composable(
                route = Routes.PHOTO_DETAIL,
                arguments = listOf(navArgument("photoId") { type = NavType.LongType })
            ) { entry ->
                val photoId = entry.arguments?.getLong("photoId") ?: return@composable
                // The gallery below shares its list, so a swipe goes to the next photo of that list.
                val gallery = remember(entry) { runCatching { navController.getBackStackEntry(Tab.Gallery.route) }.getOrNull() }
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
                    PhotoPager(list, photoId, onBack = back, onDeleted = onDeleted, onVerify = openVerify)
                } else if (gallery == null || shown != null) {
                    PhotoDetailScreen(photoId = photoId, onBack = back, onDeleted = onDeleted, onVerify = openVerify)
                }
            }
            composable(Routes.PHOTO_MAP) { entry ->
                val gallery = remember(entry) { navController.getBackStackEntry(Tab.Gallery.route) }
                PhotoMapScreen(
                    viewModel = viewModel(gallery),
                    onBack = back,
                    onOpenPhoto = { id -> navController.navigate(Routes.photoDetail(id)) }
                )
            }
            composable(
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
            composable(Routes.ABOUT_LEGAL) {
                AboutLegalScreen(
                    onBack = back,
                    onOpenDoc = { navController.navigate(Routes.legal(it)) },
                    onReport = { navController.navigate(Routes.report()) }
                )
            }
            composable(Routes.LEGAL_DOC) { entry ->
                val doc = com.geotagcamera.geotagginglocationonphoto.ui.legal.LegalDoc.fromName(entry.arguments?.getString("doc"))
                    ?: com.geotagcamera.geotagginglocationonphoto.ui.legal.LegalDoc.PRIVACY
                com.geotagcamera.geotagginglocationonphoto.ui.legal.LegalDocScreen(doc, onBack = back)
            }
            composable(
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
            composable(Routes.MY_REPORTS) {
                com.geotagcamera.geotagginglocationonphoto.support.MyReportsScreen(
                    onBack = back,
                    onOpen = { id -> navController.navigate(Routes.reportThread(id)) },
                    onNewReport = { navController.navigate(Routes.report()) }
                )
            }
            composable(
                route = Routes.REPORT_THREAD,
                arguments = listOf(androidx.navigation.navArgument("id") { type = androidx.navigation.NavType.StringType })
            ) { entry ->
                com.geotagcamera.geotagginglocationonphoto.support.ReportThreadScreen(
                    id = entry.arguments?.getString("id").orEmpty(),
                    onBack = back
                )
            }
            if (LangStore.ENABLED) composable(Routes.LANGUAGE) {
                com.geotagcamera.geotagginglocationonphoto.ui.language.LanguageScreen(onBack = back)
            }
            composable(Routes.OFFLINE_MAPS) {
                com.geotagcamera.geotagginglocationonphoto.ui.maps.OfflineMapsScreen(onBack = back)
            }
        }
    }
}

/** Page motion, in ms: long enough to read as movement, short enough never to wait on. */
private const val MOTION_MS = 260
private const val MOTION_SHORT_MS = 160

private const val TAB_FADE_MS = 150

/** Both ends are tabs (Capture, Gallery, Settings), including Back from a tab to Capture. */
private fun AnimatedContentTransitionScope<NavBackStackEntry>.isTabSwitch(): Boolean =
    initialState.destination.route in tabRoutes && targetState.destination.route in tabRoutes

/**
 * To or from the camera tab: instant, like the stock camera opening its gallery. Blending the
 * live viewfinder with another page cost 28-37 ms frames (measured); the camera's saved last
 * frame already covers the moment the camera needs to start.
 */
private fun AnimatedContentTransitionScope<NavBackStackEntry>.isCameraSwitch(): Boolean =
    isTabSwitch() && (initialState.destination.route == Tab.Capture.route || targetState.destination.route == Tab.Capture.route)
