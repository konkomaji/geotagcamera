package com.geotagcamera.geotagginglocationonphoto.location

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.Looper
import androidx.core.location.LocationListenerCompat
import androidx.core.location.LocationManagerCompat
import androidx.core.location.LocationRequestCompat
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Location for the stamp, "foss" flavor: Android's own LocationManager, no
 * Google Play services (what F-Droid and other FOSS stores require). Same API
 * as the "play" flavor.
 *
 * Uses GPS together with the platform "fused" provider where the phone has one
 * (Android 12+), otherwise with the network, keeping whichever fix is better.
 * Last-known fixes older than [MAX_LAST_KNOWN_AGE_MS] are never used.
 */
class LocationProvider(context: Context) {
    private val appContext = context.applicationContext
    private val manager = context.applicationContext.getSystemService(LocationManager::class.java)

    /**
     * Android's "fused" provider (12+) plus satellites themselves: some phones' fused provider
     * is slow or answers from the network only. Providers that are switched off count too; they
     * start answering when the user turns location on.
     */
    private fun providers(): List<String> {
        val all = runCatching { manager?.allProviders }.getOrNull().orEmpty()
        val fused = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && LocationManager.FUSED_PROVIDER in all
        return listOf(if (fused) LocationManager.FUSED_PROVIDER else LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER)
            .filter { it in all }
    }

    /** Fixes every couple of seconds until the collector stops. Needs a location permission. */
    @SuppressLint("MissingPermission")
    fun updates(intervalMs: Long = 2_000L): Flow<LocationFix> = callbackFlow<Location> {
        val lm = manager
        if (lm == null) { close(); return@callbackFlow }
        val request = LocationRequestCompat.Builder(intervalMs)
            .setQuality(LocationRequestCompat.QUALITY_HIGH_ACCURACY)
            .setMinUpdateIntervalMillis(intervalMs / 2)
            .build()
        var best: Location? = null
        val listener = LocationListenerCompat { location ->
            if (isBetter(location, best)) {
                best = location
                trySend(location)
            }
        }
        val registered = providers().count { provider ->
            runCatching { LocationManagerCompat.requestLocationUpdates(lm, provider, request, listener, Looper.getMainLooper()) }.isSuccess
        }
        if (registered == 0) close()
        awaitClose { runCatching { LocationManagerCompat.removeUpdates(lm, listener) } }
    }.map { it.toLocationFix(appContext) }

    @SuppressLint("MissingPermission")
    suspend fun getFreshFix(freshFixTimeoutMs: Long = 8_000L): LocationFix? {
        // Switched off: no fix will come, so say so now instead of after the wait.
        if (manager == null || !LocationManagerCompat.isLocationEnabled(manager)) return null
        // All providers at once: with one alone, a satellite-only answer indoors never comes.
        val fresh = withTimeoutOrNull(freshFixTimeoutMs) { updates().firstOrNull { it.ageMs() <= MAX_LAST_KNOWN_AGE_MS } }
        if (fresh != null) return fresh
        return getLastKnownFix()?.takeIf { it.ageMs() <= MAX_LAST_KNOWN_AGE_MS }
    }

    @SuppressLint("MissingPermission")
    private suspend fun getLastKnownFix(): LocationFix? {
        val lm = manager ?: return null
        return providers()
            .mapNotNull { runCatching { lm.getLastKnownLocation(it) }.getOrNull() }
            .maxByOrNull { it.elapsedRealtimeNanos }
            ?.toLocationFix(appContext)
    }

    /** Newer wins unless it is much less accurate than a fix that is still recent. */
    private fun isBetter(candidate: Location, current: Location?): Boolean {
        if (current == null) return true
        val newer = candidate.elapsedRealtimeNanos - current.elapsedRealtimeNanos
        if (newer > 10_000_000_000L) return true // current is more than 10 s older
        if (newer < 0) return false
        val accDelta = (if (candidate.hasAccuracy()) candidate.accuracy else Float.MAX_VALUE) -
            (if (current.hasAccuracy()) current.accuracy else Float.MAX_VALUE)
        return accDelta <= 0f || (accDelta < 50f && candidate.provider == current.provider)
    }


    companion object {
        /** Same limit the capture path applies to streamed fixes: nothing older is ever stamped. */
        const val MAX_LAST_KNOWN_AGE_MS = 30_000L
    }
}
