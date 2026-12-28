package com.geotagcamera.geotagginglocationonphoto.ui.maps

import com.geotagcamera.geotagginglocationonphoto.i18n.tr
import com.geotagcamera.geotagginglocationonphoto.util.launchSafely
import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.geotagcamera.geotagginglocationonphoto.data.AppDatabase
import com.geotagcamera.geotagginglocationonphoto.location.GeocoderRepository
import com.geotagcamera.geotagginglocationonphoto.location.LocationFix
import com.geotagcamera.geotagginglocationonphoto.location.LocationProvider
import com.geotagcamera.geotagginglocationonphoto.location.map.OfflineArea
import com.geotagcamera.geotagginglocationonphoto.location.map.OfflineMaps
import com.geotagcamera.geotagginglocationonphoto.util.Network
import com.geotagcamera.geotagginglocationonphoto.support.AppLog
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class FoundPlace(val name: String, val region: String, val latitude: Double, val longitude: Double)

class OfflineMapsViewModel(application: Application) : AndroidViewModel(application) {

    private val locationProvider = LocationProvider(application)
    private val geocoder = GeocoderRepository(application, AppDatabase.get(application).geoCacheDao())

    val areas: StateFlow<List<OfflineArea>> = OfflineMaps.areas

    /** Where the person is, when the app may know it. The map opens there. */
    private val _here = MutableStateFlow<LocationFix?>(null)
    val here: StateFlow<LocationFix?> = _here.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    val network = Network.state(application)

    init {
        viewModelScope.launchSafely(tag = "OfflineMaps") { runCatching { OfflineMaps.load(application) } }
        // Throws without location permission: then the map opens wide and the person looks for the place.
        viewModelScope.launchSafely(tag = "OfflineMaps") { _here.value = runCatching { locationProvider.getFreshFix() }.getOrNull() }
    }

    /** True while a download is being set up; the button is disabled so a double tap can't start two. */
    private val _starting = MutableStateFlow(false)
    val starting: StateFlow<Boolean> = _starting.asStateFlow()

    /** Saves the framed area. [onStarted] runs when it is really being saved. */
    fun download(latitude: Double, longitude: Double, radiusKm: Int, maxZoom: Double, onStarted: () -> Unit) {
        if (_starting.value) return
        _starting.value = true
        viewModelScope.launchSafely(tag = "OfflineMaps") {
            try {
                val name = runCatching { geocoder.reverseGeocode(latitude, longitude)?.place }.getOrNull()?.takeIf { it.isNotBlank() }
                    ?: "%.4f, %.4f".format(java.util.Locale.US, latitude, longitude)
                val error = runCatching { OfflineMaps.download(getApplication(), name, latitude, longitude, radiusKm, maxZoom) }.getOrElse {
                    AppLog.w("OfflineMaps", "download failed", it)
                    tr("Couldn't start the download. Try again.")
                }
                if (error != null) _message.value = error else onStarted()
            } finally {
                _starting.value = false
            }
        }
    }

    /** Null while nothing was searched yet, empty when nothing was found. */
    private val _found = MutableStateFlow<List<FoundPlace>?>(null)
    val found: StateFlow<List<FoundPlace>?> = _found.asStateFlow()
    private val _searching = MutableStateFlow(false)
    val searching: StateFlow<Boolean> = _searching.asStateFlow()

    fun search(text: String) {
        if (text.isBlank() || _searching.value) return
        _searching.value = true
        viewModelScope.launchSafely(tag = "OfflineMaps") {
            try {
                _found.value = geocoder.search(text.trim()).map { a ->
                    val name = a.featureName?.takeIf { n -> n.any(Char::isLetter) } ?: a.locality ?: text.trim()
                    FoundPlace(name, listOfNotNull(a.locality, a.adminArea, a.countryName).filter { it != name }.distinct().joinToString(", "), a.latitude, a.longitude)
                }
            } finally {
                _searching.value = false
            }
        }
    }

    fun clearSearch() { _found.value = null }

    fun pause(id: Long) = viewModelScope.launchSafely(tag = "OfflineMaps") { runCatching { OfflineMaps.pause(getApplication(), id) } }
    fun resume(id: Long) = viewModelScope.launchSafely(tag = "OfflineMaps") { runCatching { OfflineMaps.resume(getApplication(), id) } }

    fun delete(id: Long) = viewModelScope.launchSafely(tag = "OfflineMaps") {
        val ok = runCatching { OfflineMaps.delete(id) }.getOrDefault(false)
        _message.value = if (ok) tr("Area deleted") else tr("Couldn't delete the area. Try again.")
    }

    fun messageShown() { _message.value = null }
}
