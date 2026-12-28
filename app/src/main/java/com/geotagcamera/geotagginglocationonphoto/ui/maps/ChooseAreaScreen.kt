package com.geotagcamera.geotagginglocationonphoto.ui.maps

import com.geotagcamera.geotagginglocationonphoto.ui.common.Ask
import com.geotagcamera.geotagginglocationonphoto.ui.common.MainButton
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.geotagcamera.geotagginglocationonphoto.i18n.tr
import com.geotagcamera.geotagginglocationonphoto.location.map.MapEngine
import com.geotagcamera.geotagginglocationonphoto.location.map.OfflineMaps
import com.geotagcamera.geotagginglocationonphoto.ui.common.AppScaffold
import com.geotagcamera.geotagginglocationonphoto.ui.settings.SwitchRow
import com.geotagcamera.geotagginglocationonphoto.util.NetworkState
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.Style
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt

/** Move the map under a fixed frame, pinch or use the slider, read the size, save. */
@Composable
fun ChooseAreaScreen(onBack: () -> Unit, viewModel: OfflineMapsViewModel) {
    val here by viewModel.here.collectAsStateWithLifecycle()
    val network by viewModel.network.collectAsStateWithLifecycle(NetworkState.UNMETERED)
    val starting by viewModel.starting.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(message) { message?.let { snackbar.showSnackbar(it); viewModel.messageShown() } }

    // Kept across rotation. Until the person or a fix moves it, the map shows a wide view.
    var latitude by rememberSaveable { mutableDoubleStateOf(20.0) }
    var longitude by rememberSaveable { mutableDoubleStateOf(78.0) }
    var radius by rememberSaveable { mutableDoubleStateOf(OfflineMaps.MAX_RADIUS_KM.toDouble()) }
    var placed by rememberSaveable { mutableStateOf(false) }
    var everyStreet by rememberSaveable { mutableStateOf(true) }
    var searchOpen by rememberSaveable { mutableStateOf(false) }
    var mapFailed by remember { mutableStateOf(false) }
    var confirmMetered by remember { mutableStateOf(false) }
    var map by remember { mutableStateOf<MapLibreMap?>(null) }

    val km = radius.roundToInt().coerceIn(OfflineMaps.MIN_RADIUS_KM, OfflineMaps.MAX_RADIUS_KM)
    val wide = km > OfflineMaps.MAX_STREETS_KM
    val maxZoom = OfflineMaps.maxZoom(km, everyStreet)
    val size = formatBytes(OfflineMaps.estimate(latitude, km, maxZoom).let { b -> ((b / 5e6).roundToInt().coerceAtLeast(1)) * 5_000_000L })
    val save = { viewModel.download(latitude, longitude, km, maxZoom, onStarted = onBack) }

    var halfDp by remember { mutableDoubleStateOf(150.0) }
    fun show(lat: Double, lon: Double, r: Double) {
        map?.moveCamera(CameraUpdateFactory.newLatLngZoom(LatLng(lat, lon), OfflineMaps.zoomFor(r, lat, halfDp)))
    }

    BackHandler(enabled = searchOpen) { searchOpen = false }
    AppScaffold(
        title = tr("Choose area"), onBack = { if (searchOpen) searchOpen = false else onBack() }, snackbarHostState = snackbar,
        actions = { IconButton(onClick = { viewModel.clearSearch(); searchOpen = !searchOpen }) { Icon(Icons.Outlined.Search, contentDescription = tr("Find a place")) } }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                val halfFrame = (minOf(maxWidth, maxHeight) / 2 - 28.dp).coerceAtLeast(40.dp)
                val half = halfFrame.value.toDouble()
                SideEffect { halfDp = half }
                val mapView = rememberMapView(onFailed = { mapFailed = true }, onGone = { map = null })
                // The keyboard or a rotation makes the frame smaller: the area must stay, so the zoom changes.
                val wanted = remember(half) { radius }
                LaunchedEffect(mapView, half) {
                    mapView.getMapAsync { m ->
                        if (mapView.isDestroyed) return@getMapAsync
                        val first = map == null
                        map = m
                        m.uiSettings.apply { isRotateGesturesEnabled = false; isTiltGesturesEnabled = false; isLogoEnabled = false; isAttributionEnabled = false; isCompassEnabled = false }
                        halfDp = half
                        m.setMinZoomPreference(0.0)
                        m.setMaxZoomPreference(22.0)
                        show(latitude, longitude, wanted)
                        if (first) m.setStyle(Style.Builder().fromUri(MapEngine.STYLE_URL)) { mapFailed = false }
                    }
                }
                // One listener for the size of the frame it was made for.
                DisposableEffect(map, half) {
                    val m = map
                    val moved = MapLibreMap.OnCameraMoveListener {
                        val at = m?.cameraPosition ?: return@OnCameraMoveListener
                        val target = at.target ?: return@OnCameraMoveListener
                        latitude = target.latitude
                        longitude = target.longitude
                        radius = OfflineMaps.radiusFor(at.zoom, target.latitude, half)
                    }
                    // The frame may show 2 to 300 km; the zoom for that depends on the latitude.
                    val idle = MapLibreMap.OnCameraIdleListener {
                        m?.setMinZoomPreference(OfflineMaps.zoomFor(OfflineMaps.MAX_RADIUS_KM.toDouble(), latitude, half))
                        m?.setMaxZoomPreference(OfflineMaps.zoomFor(OfflineMaps.MIN_RADIUS_KM.toDouble(), latitude, half))
                    }
                    val byHand = MapLibreMap.OnCameraMoveStartedListener { reason ->
                        if (reason == MapLibreMap.OnCameraMoveStartedListener.REASON_API_GESTURE) placed = true
                    }
                    m?.addOnCameraMoveListener(moved); m?.addOnCameraIdleListener(idle); m?.addOnCameraMoveStartedListener(byHand)
                    onDispose { m?.removeOnCameraMoveListener(moved); m?.removeOnCameraIdleListener(idle); m?.removeOnCameraMoveStartedListener(byHand) }
                }
                LaunchedEffect(map, here) {
                    val fix = here
                    if (map != null && fix != null && !placed) { placed = true; show(fix.latitude, fix.longitude, 15.0) }
                }
                AndroidView(factory = { mapView }, modifier = Modifier.fillMaxSize())
                AreaFrame(halfFrame, Modifier.fillMaxSize())
                MapPill(tr("{0} km in every direction", km), Modifier.align(Alignment.TopCenter).padding(top = 8.dp))
                MapPill(MapEngine.ATTRIBUTION, Modifier.align(Alignment.BottomStart).padding(start = 8.dp, bottom = 8.dp, end = 64.dp))
                here?.let { fix ->
                    IconButton(
                        onClick = { placed = true; show(fix.latitude, fix.longitude, radius) },
                        modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surface)
                    ) { Icon(Icons.Outlined.MyLocation, contentDescription = tr("Go to my location")) }
                }
                if (mapFailed) MapPill(tr("The map couldn't load. Check your connection."), Modifier.align(Alignment.Center))
                if (searchOpen) PlaceSearch(viewModel) { place ->
                    searchOpen = false
                    placed = true
                    show(place.latitude, place.longitude, radius.coerceAtMost(30.0))
                }
            }
            Column(
                Modifier.align(Alignment.CenterHorizontally).widthIn(max = 640.dp).heightIn(max = 320.dp)
                    .verticalScroll(rememberScrollState()).padding(vertical = 12.dp)
            ) {
                val side = Modifier.padding(horizontal = 16.dp)
                Text(tr("About {0}", size), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = side)
                Text(
                    when {
                        wide -> tr("Larger than 100 km: main roads and towns.")
                        everyStreet -> tr("Every street and lane.")
                        else -> tr("Main roads and towns.")
                    },
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = side
                )
                val areaSize = tr("Area size")
                val sizeText = tr("{0} km in every direction", km)
                Slider(
                    value = sliderOf(radius), onValueChange = { placed = true; show(latitude, longitude, radiusOf(it)) },
                    modifier = side.semantics { contentDescription = areaSize; stateDescription = sizeText }
                )
                SwitchRow(tr("Every street"), tr("Off: main roads and towns, much smaller"), everyStreet && !wide, enabled = !wide) { everyStreet = it }
                MainButton(
                    if (network == NetworkState.OFFLINE) tr("Connect to download") else if (starting) tr("Starting") else tr("Save this area"),
                    { if (network == NetworkState.METERED) confirmMetered = true else save() },
                    side.padding(top = 8.dp), enabled = network != NetworkState.OFFLINE && !starting && placed
                )
            }
        }
    }

    if (confirmMetered) Ask(
        tr("Use mobile data?"), tr("You are not on Wi-Fi. This map is about {0}.", size), { confirmMetered = false },
        tr("Wait for Wi-Fi"), main = tr("Download"), onMain = { confirmMetered = false; save() }
    )
}

/** The slider steps evenly in proportion: from 2 to 20 km is as far as from 20 to 200 km. */
private val SPAN = OfflineMaps.MAX_RADIUS_KM / OfflineMaps.MIN_RADIUS_KM.toDouble()
private fun radiusOf(slider: Float): Double = OfflineMaps.MIN_RADIUS_KM * SPAN.pow(slider.toDouble())
private fun sliderOf(radiusKm: Double): Float = (ln(radiusKm / OfflineMaps.MIN_RADIUS_KM) / ln(SPAN)).toFloat().coerceIn(0f, 1f)

/** The camera's viewfinder corners, with everything outside them dimmed. */
@Composable
private fun AreaFrame(half: androidx.compose.ui.unit.Dp, modifier: Modifier) {
    Box(modifier.drawBehind {
        val h = half.toPx()
        val l = center.x - h; val t = center.y - h; val r = center.x + h; val b = center.y + h
        val dim = Color(0x59_16181A)
        drawRect(dim, Offset.Zero, Size(size.width, t))
        drawRect(dim, Offset(0f, b), Size(size.width, size.height - b))
        drawRect(dim, Offset(0f, t), Size(l, b - t))
        drawRect(dim, Offset(r, t), Size(size.width - r, b - t))
        val c = 16.dp.toPx(); val arm = 34.dp.toPx()
        val path = Path()
        for ((x, dx) in listOf(l to 1f, r to -1f)) for ((y, dy) in listOf(t to 1f, b to -1f)) {
            path.moveTo(x, y + dy * arm)
            path.lineTo(x, y + dy * c)
            path.quadraticTo(x, y, x + dx * c, y)
            path.lineTo(x + dx * arm, y)
        }
        drawPath(path, Color(0xFF16181A), style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
    })
}

@Composable
private fun MapPill(text: String, modifier: Modifier) {
    Text(
        text, style = MaterialTheme.typography.labelMedium, color = Color.White,
        modifier = modifier.clip(CircleShape).background(Color(0xE6_16181A)).padding(horizontal = 12.dp, vertical = 4.dp)
    )
}

@Composable
private fun PlaceSearch(viewModel: OfflineMapsViewModel, onPick: (FoundPlace) -> Unit) {
    val found by viewModel.found.collectAsStateWithLifecycle()
    val searching by viewModel.searching.collectAsStateWithLifecycle()
    var text by rememberSaveable { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    val keyboard = LocalFocusManager.current
    LaunchedEffect(Unit) { focus.requestFocus() }
    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        OutlinedTextField(
            value = text, onValueChange = { text = it.take(80) }, singleLine = true,
            label = { Text(tr("Town, village or address")) },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { keyboard.clearFocus(); viewModel.search(text) }),
            modifier = Modifier.fillMaxWidth().focusRequester(focus)
        )
        if (searching) LinearProgressIndicator(Modifier.fillMaxWidth())
        found?.forEach { place ->
            ListItem(
                headlineContent = { Text(place.name) }, supportingContent = { Text(place.region) },
                modifier = Modifier.clickable { onPick(place) }
            )
        }
        if (found?.isEmpty() == true && !searching) Text(tr("Nothing found. Check the spelling and your connection."), style = MaterialTheme.typography.bodyMedium)
        Text(tr("The search uses the internet. The saved map does not."), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
