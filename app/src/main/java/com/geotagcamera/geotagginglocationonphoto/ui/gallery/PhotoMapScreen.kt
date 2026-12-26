package com.geotagcamera.geotagginglocationonphoto.ui.gallery

import android.graphics.RectF
import android.os.Bundle
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.geotagcamera.geotagginglocationonphoto.data.PhotoEntity
import com.geotagcamera.geotagginglocationonphoto.i18n.tr
import com.geotagcamera.geotagginglocationonphoto.i18n.trn
import com.geotagcamera.geotagginglocationonphoto.location.map.MapEngine
import com.geotagcamera.geotagginglocationonphoto.ui.common.AppScaffold
import com.geotagcamera.geotagginglocationonphoto.ui.common.thumbnailRequest
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonOptions
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.Point
import android.graphics.Color as AndroidColor

/** The photos the gallery is showing (same search, dates and project), as points on the street map. */
@Composable
fun PhotoMapScreen(viewModel: GalleryViewModel, onBack: () -> Unit, onOpenPhoto: (Long) -> Unit) {
    val context = LocalContext.current
    val shown by viewModel.shown.collectAsStateWithLifecycle()
    val photos = shown?.photos
    var tapped by remember { mutableStateOf<List<Long>>(emptyList()) }
    var mapFailed by remember { mutableStateOf(false) }

    AppScaffold(title = tr("Photo map"), onBack = onBack) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when {
                photos == null -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                photos.isEmpty() -> Text(
                    tr("No photos match. Change the search, dates or project."),
                    color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.align(Alignment.Center).padding(32.dp)
                )
                else -> PhotoMap(photos, onTap = { tapped = it }, onFailed = { mapFailed = true }, modifier = Modifier.fillMaxSize())
            }
            if (mapFailed) {
                Card(Modifier.align(Alignment.TopCenter).padding(12.dp)) {
                    Text(tr("The map couldn't load. Check your connection."), Modifier.padding(12.dp), style = MaterialTheme.typography.bodyMedium)
                }
            }
            val here = remember(tapped, photos) { tapped.toSet().let { ids -> photos.orEmpty().filter { it.id in ids } } }
            if (here.isNotEmpty()) {
                Card(Modifier.align(Alignment.BottomCenter).padding(12.dp).fillMaxWidth()) {
                    Column(Modifier.padding(vertical = 12.dp)) {
                        Text(
                            here.first().placeName?.takeIf { here.size == 1 } ?: trn(here.size, "{0} photo here", "{0} photos here"),
                            style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(horizontal = 12.dp)
                        )
                        LazyRow(
                            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(here, key = { it.id }) { photo ->
                                AsyncImage(
                                    model = remember(photo.filePath) { thumbnailRequest(context, photo.filePath) },
                                    contentDescription = photo.address ?: tr("Photo"),
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(96.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable(onClickLabel = tr("Open")) { onOpenPhoto(photo.id) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PhotoMap(photos: List<PhotoEntity>, onTap: (List<Long>) -> Unit, onFailed: () -> Unit, modifier: Modifier) {
    val context = LocalContext.current
    val currentOnTap by rememberUpdatedState(onTap)
    val currentOnFailed by rememberUpdatedState(onFailed)
    val mapView = remember {
        MapEngine.ensureInit(context)
        MapView(context).apply {
            onCreate(Bundle())
            addOnDidFailLoadingMapListener { currentOnFailed() }
        }
    }
    var style by remember { mutableStateOf<Style?>(null) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle, mapView) {
        // Adding the observer replays the events up to the current state.
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> mapView.onStart()
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                Lifecycle.Event.ON_STOP -> mapView.onStop()
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            style = null
            if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) mapView.onPause()
            if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) mapView.onStop()
            mapView.onDestroy()
        }
    }
    LaunchedEffect(mapView) {
        mapView.getMapAsync { map ->
            if (mapView.isDestroyed) return@getMapAsync
            frame(map, photos)
            map.setStyle(Style.Builder().fromUri(MapEngine.STYLE_URL)) { s -> addPhotoLayers(s); style = s }
            map.addOnMapClickListener { at -> onMapTap(map, at, mapView.resources.displayMetrics.density) { currentOnTap(it) }; true }
        }
    }
    LaunchedEffect(style, photos) {
        val points = withContext(Dispatchers.Default) {
            FeatureCollection.fromFeatures(photos.map { p ->
                Feature.fromGeometry(Point.fromLngLat(p.longitude, p.latitude)).apply { addNumberProperty(ID, p.id) }
            })
        }
        style?.getSourceAs<GeoJsonSource>(SOURCE)?.setGeoJson(points)
    }
    AndroidView(factory = { mapView }, modifier = modifier)
}

/** Opens on all photos, or close in when they are all at one spot. */
private fun frame(map: MapLibreMap, photos: List<PhotoEntity>) {
    val points = photos.map { LatLng(it.latitude, it.longitude) }
    val one = points.first()
    if (points.all { it.distanceTo(one) < 50 }) map.moveCamera(CameraUpdateFactory.newLatLngZoom(one, 16.0))
    else map.moveCamera(CameraUpdateFactory.newLatLngBounds(LatLngBounds.Builder().includes(points).build(), 120))
}

private fun addPhotoLayers(style: Style) {
    style.addSource(
        GeoJsonSource(SOURCE, FeatureCollection.fromFeatures(emptyList()), GeoJsonOptions().withCluster(true).withClusterMaxZoom(16).withClusterRadius(48))
    )
    val isCluster = Expression.has("point_count")
    style.addLayer(
        CircleLayer(POINTS, SOURCE).withProperties(
            PropertyFactory.circleColor(PIN),
            PropertyFactory.circleRadius(
                Expression.switchCase(
                    isCluster,
                    Expression.step(Expression.get("point_count"), Expression.literal(16f), Expression.stop(10, 20f), Expression.stop(100, 26f)),
                    Expression.literal(9f)
                )
            ),
            PropertyFactory.circleStrokeColor(AndroidColor.WHITE),
            PropertyFactory.circleStrokeWidth(2f)
        )
    )
    style.addLayer(
        SymbolLayer("photo-counts", SOURCE).withFilter(isCluster).withProperties(
            PropertyFactory.textField(Expression.toString(Expression.get("point_count"))),
            PropertyFactory.textFont(arrayOf("Noto Sans Bold")), // served with the OpenFreeMap style
            PropertyFactory.textSize(13f),
            PropertyFactory.textColor(AndroidColor.WHITE),
            PropertyFactory.textAllowOverlap(true),
            PropertyFactory.textIgnorePlacement(true)
        )
    )
}

/** A group zooms in until it opens up; single points report their photos. */
private fun onMapTap(map: MapLibreMap, at: LatLng, density: Float, onPhotos: (List<Long>) -> Unit) {
    val p = map.projection.toScreenLocation(at)
    val r = 16 * density
    val hits = map.queryRenderedFeatures(RectF(p.x - r, p.y - r, p.x + r, p.y + r), POINTS)
    val cluster = hits.firstOrNull { it.hasProperty("point_count") }
    if (cluster != null) {
        val center = cluster.geometry() as? Point ?: return
        map.animateCamera(CameraUpdateFactory.newLatLngZoom(LatLng(center.latitude(), center.longitude()), map.cameraPosition.zoom + 2.5))
        onPhotos(emptyList())
    } else {
        onPhotos(hits.mapNotNull { it.getNumberProperty(ID)?.toLong() }.distinct())
    }
}

private const val SOURCE = "photos"
private const val POINTS = "photo-points"
private const val ID = "photoId"
private val PIN = AndroidColor.rgb(0xC6, 0x28, 0x28)
