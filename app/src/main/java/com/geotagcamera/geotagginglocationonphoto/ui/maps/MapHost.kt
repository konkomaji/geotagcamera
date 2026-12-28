package com.geotagcamera.geotagginglocationonphoto.ui.maps

import android.os.Bundle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.geotagcamera.geotagginglocationonphoto.location.map.MapEngine
import org.maplibre.android.maps.MapLibreMapOptions
import org.maplibre.android.maps.MapView

/** A map that follows the page's lifecycle. [onGone] runs just before the map is destroyed. */
@Composable
internal fun rememberMapView(onFailed: () -> Unit, onGone: () -> Unit = {}): MapView {
    val context = LocalContext.current
    val currentOnFailed by rememberUpdatedState(onFailed)
    val mapView = remember {
        MapEngine.ensureInit(context)
        // Texture mode: a surface would keep square corners and lag behind while the page is swiped back.
        MapView(context, MapLibreMapOptions.createFromAttributes(context).textureMode(true)).apply {
            onCreate(Bundle())
            addOnDidFailLoadingMapListener { currentOnFailed() }
        }
    }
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
            onGone()
            if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) mapView.onPause()
            if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) mapView.onStop()
            mapView.onDestroy()
        }
    }
    return mapView
}
