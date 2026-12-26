package com.geotagcamera.geotagginglocationonphoto.ui.detail

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Size
import com.geotagcamera.geotagginglocationonphoto.data.PhotoEntity
import com.geotagcamera.geotagginglocationonphoto.i18n.tr
import com.geotagcamera.geotagginglocationonphoto.ui.common.thumbnailKey

/**
 * The photo pages of the list the user came from: swipe sideways for the next
 * or previous photo, tap a photo to see it full screen.
 */
@Composable
fun PhotoPager(photos: List<PhotoEntity>, startId: Long, onBack: () -> Unit, onDeleted: () -> Unit, onVerify: (String) -> Unit) {
    val pager = rememberPagerState(initialPage = photos.indexOfFirst { it.id == startId }.coerceAtLeast(0)) { photos.size }
    var fullScreen by rememberSaveable { mutableStateOf(false) }
    HorizontalPager(pager, key = { photos[it].id }) { page ->
        val id = photos[page].id
        PhotoDetailScreen(
            photoId = id, onBack = onBack, onDeleted = onDeleted, onVerify = onVerify, onFullScreen = { fullScreen = true },
            viewModel = viewModel(key = "photo_$id")
        )
    }
    if (fullScreen) FullScreenPhotos(photos, pager) { fullScreen = false }
}

@Composable
private fun FullScreenPhotos(photos: List<PhotoEntity>, pages: PagerState, onClose: () -> Unit) {
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        val pager = rememberPagerState(initialPage = pages.currentPage) { photos.size }
        var zoomed by remember { mutableStateOf(false) }
        // The page underneath follows, so closing shows the details of the photo last seen.
        LaunchedEffect(pager.settledPage) { pages.scrollToPage(pager.settledPage) }
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            HorizontalPager(pager, key = { photos[it].id }, userScrollEnabled = !zoomed) { page ->
                ZoomablePhoto(photos[page], active = page == pager.settledPage, onZoomed = { zoomed = it })
            }
            IconButton(onClick = onClose, modifier = Modifier.align(Alignment.TopStart).safeDrawingPadding().padding(4.dp)) {
                Icon(Icons.Filled.Close, contentDescription = tr("Close"), tint = Color.White)
            }
            Text(
                "${pager.currentPage + 1} / ${photos.size}", color = Color.White,
                modifier = Modifier.align(Alignment.TopEnd).safeDrawingPadding().padding(16.dp)
            )
        }
    }
}

/** Pinch or double-tap to zoom, drag to look around. One finger at normal size is left to the pager. */
@Composable
private fun ZoomablePhoto(photo: PhotoEntity, active: Boolean, onZoomed: (Boolean) -> Unit) {
    val context = LocalContext.current
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var size by remember { mutableStateOf(IntSize.Zero) }
    val isZoomed = scale > 1f
    LaunchedEffect(active) { if (!active) { scale = 1f; offset = Offset.Zero } }
    LaunchedEffect(active, isZoomed) { if (active) onZoomed(isZoomed) }

    /** Zooms to [target] keeping the point under [at] where it is. */
    fun zoomTo(target: Float, at: Offset, pan: Offset = Offset.Zero) {
        val next = target.coerceIn(1f, MAX_ZOOM)
        val fromCenter = at - Offset(size.width / 2f, size.height / 2f)
        val moved = fromCenter - (fromCenter - offset) * (next / scale) + pan
        val limitX = size.width * (next - 1f) / 2f
        val limitY = size.height * (next - 1f) / 2f
        scale = next
        offset = Offset(moved.x.coerceIn(-limitX, limitX), moved.y.coerceIn(-limitY, limitY))
    }

    Box(
        Modifier
            .fillMaxSize()
            .clipToBounds()
            .onSizeChanged { size = it }
            .pointerInput(Unit) { detectTapGestures(onDoubleTap = { zoomTo(if (scale > 1f) 1f else DOUBLE_TAP_ZOOM, it) }) }
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    do {
                        val event = awaitPointerEvent()
                        val fingers = event.changes.count { it.pressed }
                        if (fingers >= 2 || (fingers == 1 && scale > 1f)) {
                            val at = event.calculateCentroid(useCurrent = false)
                            if (at != Offset.Unspecified) zoomTo(scale * event.calculateZoom(), at, event.calculatePan())
                            event.changes.forEach { if (it.position != it.previousPosition) it.consume() }
                        }
                    } while (event.changes.any { it.pressed })
                }
            }
            .graphicsLayer {
                scaleX = scale; scaleY = scale
                translationX = offset.x; translationY = offset.y
            }
    ) {
        val uri = Uri.parse(photo.filePath)
        AsyncImage(
            model = remember(photo.filePath) {
                ImageRequest.Builder(context).data(uri).placeholderMemoryCacheKey(thumbnailKey(photo.filePath)).build()
            },
            contentDescription = photo.address ?: tr("Photo"),
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize()
        )
        // Every pixel, only once the user zooms in. Drawn over the screen-size copy, which stays if this fails.
        if (active && isZoomed) {
            AsyncImage(
                model = remember(photo.filePath) { ImageRequest.Builder(context).data(uri).size(Size.ORIGINAL).build() },
                contentDescription = null, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize()
            )
        }
    }
}

private const val MAX_ZOOM = 8f
private const val DOUBLE_TAP_ZOOM = 2.5f
