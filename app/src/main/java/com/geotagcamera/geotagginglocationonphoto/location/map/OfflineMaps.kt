package com.geotagcamera.geotagginglocationonphoto.location.map

import com.geotagcamera.geotagginglocationonphoto.i18n.tr
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import com.geotagcamera.geotagginglocationonphoto.support.AppLog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray
import org.json.JSONObject
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.offline.OfflineManager
import org.maplibre.android.offline.OfflineRegion
import org.maplibre.android.offline.OfflineRegionError
import org.maplibre.android.offline.OfflineRegionStatus
import org.maplibre.android.offline.OfflineTilePyramidRegionDefinition
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.zip.InflaterInputStream
import kotlin.coroutines.resume
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.log2
import kotlin.math.pow

/** One downloaded (or downloading) map area. */
data class OfflineArea(
    val id: Long,
    val name: String,
    val latitude: Double,
    val longitude: Double,
    val radiusKm: Int,
    /** The closest zoom that was saved. Areas from before 1.4.7 have every street. */
    val maxZoom: Double,
    val createdAtEpochMs: Long,
    val completedBytes: Long = 0,
    val completedCount: Long = 0,
    val requiredCount: Long = 0,
    val complete: Boolean = false,
    val downloading: Boolean = false,
    val error: String? = null
) {
    val everyStreet: Boolean get() = maxZoom >= OfflineMaps.MAX_ZOOM
    val progress: Float get() = if (requiredCount <= 0) 0f else (completedCount.toFloat() / requiredCount).coerceIn(0f, 1f)
}

/**
 * Areas saved for offline use, so the stamp map works with no signal.
 *
 * Wraps MapLibre's offline database: an area is a square (centre, and
 * [OfflineArea.radiusKm] to each side) downloaded as OpenFreeMap vector tiles from zoom [MIN_ZOOM] to [MAX_ZOOM]
 * (the source's own maximum; closer views over-zoom those tiles). MapLibre
 * calls back on the main thread, so every call here hops there first.
 */
object OfflineMaps {

    private const val TAG = "OfflineMaps"
    const val MIN_ZOOM = 6.0
    const val MAX_ZOOM = 14.0
    /** Main roads and towns. */
    private const val ROADS_ZOOM = 12.0

    private val _areas = MutableStateFlow<List<OfflineArea>>(emptyList())
    val areas: StateFlow<List<OfflineArea>> = _areas.asStateFlow()

    private val regions = mutableMapOf<Long, OfflineRegion>()
    private var loaded = false
    private val loading = Mutex()
    /** Map styles tied to the tiles an area really holds, by area id (see [savedStyle]). */
    private val styles = ConcurrentHashMap<Long, String>()

    /** False until this phone has loaded any map: then there are no saved areas either. */
    fun hasDatabase(context: Context): Boolean = database(context).exists()
    private fun database(context: Context) = File(context.filesDir, "mbgl-offline.db")

    /** Areas the user paused: they stay paused after a restart. */
    private fun paused(context: Context) = context.getSharedPreferences("offline_maps", Context.MODE_PRIVATE)

    /** Loads the saved list once and resumes any download that was cut off. */
    suspend fun load(context: Context) = withContext(Dispatchers.Main) { loading.withLock {
        if (loaded) return@withLock
        MapEngine.ensureInit(context)
        val list = suspendCancellableCoroutine<Array<OfflineRegion>?> { cont ->
            OfflineManager.getInstance(context).listOfflineRegions(object : OfflineManager.ListOfflineRegionsCallback {
                override fun onList(offlineRegions: Array<OfflineRegion>?) { if (cont.isActive) cont.resume(offlineRegions ?: emptyArray()) }
                override fun onError(error: String) { if (cont.isActive) cont.resume(null) }
            })
        } ?: return@withLock
        // A caller that gives up halfway must not leave the areas half known until the next start.
        withContext(NonCancellable) {
            loaded = true
            _areas.value = list.mapNotNull { region -> parse(region)?.also { regions[region.id] = region } }
            list.forEach { region -> observe(region); refreshStatus(context, region) }
        }
    } }

    /**
     * Starts downloading a square around the point. Returns an error message, or null on success.
     * An area already saved around the same spot (within 100 m) with the same radius is not
     * created twice, so a double tap on Download can't queue a duplicate.
     */
    suspend fun download(context: Context, name: String, latitude: Double, longitude: Double, radiusKm: Int, maxZoom: Double): String? =
        withContext(Dispatchers.Main) {
            val same = _areas.value.firstOrNull {
                it.radiusKm == radiusKm && it.maxZoom == maxZoom && distanceKm(it.latitude, it.longitude, latitude, longitude) < 0.1
            }
            if (same != null) {
                return@withContext if (same.complete) tr("This area is already saved.") else tr("This area is already downloading.")
            }
            MapEngine.ensureInit(context)
            val bounds = boundsAround(latitude, longitude, radiusKm)
            val definition = OfflineTilePyramidRegionDefinition(
                MapEngine.STYLE_URL, bounds, MIN_ZOOM, maxZoom, context.resources.displayMetrics.density
            )
            val created = System.currentTimeMillis()
            val meta = JSONObject()
                .put("name", name).put("lat", latitude).put("lon", longitude)
                .put("radiusKm", radiusKm).put("maxZoom", maxZoom).put("created", created)
                .toString().toByteArray()
            var failure: String? = null
            val region = suspendCancellableCoroutine<OfflineRegion?> { cont ->
                OfflineManager.getInstance(context).createOfflineRegion(definition, meta, object : OfflineManager.CreateOfflineRegionCallback {
                    override fun onCreate(offlineRegion: OfflineRegion) { if (cont.isActive) cont.resume(offlineRegion) }
                    override fun onError(error: String) { failure = error; if (cont.isActive) cont.resume(null) }
                })
            } ?: run {
                AppLog.w(TAG, "createOfflineRegion failed: ${failure ?: "no reason"}")
                return@withContext friendly(failure)
            }
            regions[region.id] = region
            _areas.update { it + OfflineArea(region.id, name, latitude, longitude, radiusKm, maxZoom, created, downloading = true) }
            observe(region)
            region.setDownloadState(OfflineRegion.STATE_ACTIVE)
            null
        }

    suspend fun pause(context: Context, id: Long) = withContext(Dispatchers.Main) {
        paused(context).edit().putBoolean("paused_$id", true).apply()
        regions[id]?.setDownloadState(OfflineRegion.STATE_INACTIVE)
        patch(id) { it.copy(downloading = false) }
    }

    suspend fun resume(context: Context, id: Long) = withContext(Dispatchers.Main) {
        paused(context).edit().remove("paused_$id").apply()
        regions[id]?.setDownloadState(OfflineRegion.STATE_ACTIVE)
        patch(id) { it.copy(downloading = true, error = null) }
    }

    /** Deletes an area. Tiles shared with another saved area stay. */
    suspend fun delete(id: Long): Boolean = withContext(Dispatchers.Main) {
        val region = regions[id] ?: return@withContext false
        region.setDownloadState(OfflineRegion.STATE_INACTIVE)
        val ok = suspendCancellableCoroutine<Boolean> { cont ->
            region.delete(object : OfflineRegion.OfflineRegionDeleteCallback {
                override fun onDelete() { if (cont.isActive) cont.resume(true) }
                override fun onError(error: String) { if (cont.isActive) cont.resume(false) }
            })
        }
        if (ok) {
            regions.remove(id)
            styles.remove(id)
            _areas.update { list -> list.filterNot { it.id == id } }
        }
        ok
    }

    /**
     * Deletes every saved area ("Delete all app data"). Loads the list first, so
     * areas from earlier sessions go too, then the map tiles kept from normal use:
     * they show where the phone has been. True when all of it was removed.
     */
    suspend fun deleteAll(context: Context): Boolean {
        if (!hasDatabase(context)) return true
        runCatching { load(context) }
        var ok = loaded
        for (id in _areas.value.map { it.id }) if (!delete(id)) ok = false
        paused(context).edit().clear().apply()
        val cleared = withContext(Dispatchers.Main) {
            suspendCancellableCoroutine<Boolean> { cont ->
                OfflineManager.getInstance(context).clearAmbientCache(object : OfflineManager.FileSourceCallback {
                    override fun onSuccess() { if (cont.isActive) cont.resume(true) }
                    override fun onError(message: String) { if (cont.isActive) cont.resume(false) }
                })
            }
        }
        return ok && cleared
    }

    /**
     * The map style for a point inside a fully downloaded area, or null.
     *
     * The map server puts its release date in every tile address. After a new release the normal
     * style asks for the new addresses, and a saved area, stored under the old ones, is never
     * found again. This style names the addresses the area was saved with, so it always matches.
     */
    suspend fun savedStyle(context: Context, latitude: Double, longitude: Double): String? {
        if (!hasDatabase(context)) return null
        load(context)
        // The one with the most streets wins where a small area lies inside a wide one.
        val area = _areas.value.filter { it.complete && boundsAround(it.latitude, it.longitude, it.radiusKm).contains(LatLng(latitude, longitude)) }
            .maxByOrNull { it.maxZoom } ?: return null
        styles[area.id]?.let { return it }
        return withContext(Dispatchers.IO) {
            runCatching { readSavedStyle(database(context), area.id, area.maxZoom) }
                .onFailure { AppLog.w(TAG, "saved area style unreadable: ${it.javaClass.simpleName}") }
                .getOrNull()
        }?.also { styles[area.id] = it }
    }

    /** Reads MapLibre's own database (its schema 6). Read-only, and never "repaired": Android's default handler deletes a damaged file. */
    private fun readSavedStyle(file: File, regionId: Long, maxZoom: Double): String? =
        SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READONLY or SQLiteDatabase.NO_LOCALIZED_COLLATORS) { }.use { db ->
            val template = db.rawQuery(
                "SELECT t.url_template FROM region_tiles r JOIN tiles t ON t.id = r.tile_id " +
                    "WHERE r.region_id = ? AND t.url_template LIKE '%.pbf%' GROUP BY t.url_template ORDER BY COUNT(*) DESC LIMIT 1",
                arrayOf(regionId.toString())
            ).use { if (it.moveToFirst()) it.getString(0) else null } ?: return null
            val style = db.rawQuery("SELECT data, compressed FROM resources WHERE url = ?", arrayOf(MapEngine.STYLE_URL)).use {
                if (!it.moveToFirst() || it.isNull(0)) return null
                val data = it.getBlob(0)
                if (it.getInt(1) != 0) InflaterInputStream(data.inputStream()).use { s -> s.readBytes() } else data
            }
            pinStyle(String(style, Charsets.UTF_8), template, maxZoom)
        }

    /**
     * [style] with its vector map taken from [template] instead of the server's current release.
     * Closer than [maxZoom] the map enlarges what was saved, instead of asking for files that are not there.
     */
    internal fun pinStyle(style: String, template: String, maxZoom: Double): String {
        val root = JSONObject(style)
        val sources = root.getJSONObject("sources")
        for (name in sources.keys().asSequence().toList()) {
            val source = sources.getJSONObject(name)
            if (source.optString("type") != "vector") continue
            source.remove("url")
            source.put("tiles", JSONArray().put(template)).put("minzoom", 0).put("maxzoom", maxZoom.toInt())
        }
        return root.toString()
    }

    /** Up to this radius every street can be saved; above it only main roads and towns, to be fair to the free map server. */
    const val MAX_STREETS_KM = 100
    const val MIN_RADIUS_KM = 2
    const val MAX_RADIUS_KM = 300

    fun maxZoom(radiusKm: Int, everyStreet: Boolean): Double = if (everyStreet && radiusKm <= MAX_STREETS_KM) MAX_ZOOM else ROADS_ZOOM

    /** Average KB per map file at zoom 9 to 14, near a city and across a region. Measured on 847 files, 2026-12-28. */
    private val TILE_KB = listOf(54.0 to 31.0, 34.0 to 13.0, 26.0 to 7.0, 38.0 to 5.0, 22.0 to 3.0, 15.0 to 2.3)

    /** Rough download size in bytes, shown before saving. */
    fun estimate(latitude: Double, radiusKm: Int, maxZoom: Double): Long {
        val region = log10(radiusKm / 30.0).coerceIn(0.0, 1.0)
        var kb = 3_000.0 // style, fonts and icons
        TILE_KB.forEachIndexed { i, (city, wide) ->
            val z = 9 + i
            if (z > maxZoom) return@forEachIndexed
            val across = 2 * radiusKm / (40075.0 * cos(Math.toRadians(latitude)).coerceAtLeast(0.01) / 2.0.pow(z)) + 1
            kb += across * across * (city * (1 - region) + wide * region)
        }
        return (kb * 1000).toLong()
    }

    /** The map zoom at which half the frame ([halfFrameDp]) covers [radiusKm]. MapLibre's world is 512 dp wide at zoom 0. */
    fun zoomFor(radiusKm: Double, latitude: Double, halfFrameDp: Double): Double =
        log2(40_075_017.0 * cos(Math.toRadians(latitude)) * halfFrameDp / (512 * radiusKm * 1000))

    /** The other way round: the radius the frame covers at [zoom]. */
    fun radiusFor(zoom: Double, latitude: Double, halfFrameDp: Double): Double =
        40_075_017.0 * cos(Math.toRadians(latitude)) * halfFrameDp / (512 * 2.0.pow(zoom) * 1000)

    private fun observe(region: OfflineRegion) {
        region.setObserver(object : OfflineRegion.OfflineRegionObserver {
            override fun onStatusChanged(status: OfflineRegionStatus) {
                patch(region.id) { apply(it, status) }
                if (status.isComplete) region.setDownloadState(OfflineRegion.STATE_INACTIVE)
            }
            override fun onError(error: OfflineRegionError) {
                val message = when (error.reason) {
                    OfflineRegionError.REASON_CONNECTION -> tr("No connection. Download resumes when you're back online.")
                    OfflineRegionError.REASON_SERVER -> tr("Map server busy. Retrying.")
                    else -> friendly(error.message)
                }
                // MapLibre's own wording stays in the log for reports; the user sees plain language.
                AppLog.w(TAG, "Offline region ${region.id} error ${error.reason}: ${error.message}")
                patch(region.id) { it.copy(error = message) }
            }
            override fun mapboxTileCountLimitExceeded(limit: Long) {
                region.setDownloadState(OfflineRegion.STATE_INACTIVE)
                patch(region.id) { it.copy(downloading = false, error = tr("Area too large ({0} tiles max). Choose a smaller area.", limit)) }
            }
        })
    }

    private suspend fun refreshStatus(context: Context, region: OfflineRegion) {
        val status = suspendCancellableCoroutine<OfflineRegionStatus?> { cont ->
            region.getStatus(object : OfflineRegion.OfflineRegionStatusCallback {
                override fun onStatus(status: OfflineRegionStatus?) { if (cont.isActive) cont.resume(status) }
                override fun onError(error: String?) { if (cont.isActive) cont.resume(null) }
            })
        } ?: return
        patch(region.id) { apply(it, status) }
        // Resume an interrupted download (app was closed mid-way), but not one the user paused.
        if (!status.isComplete && status.completedResourceCount > 0 && !paused(context).getBoolean("paused_${region.id}", false)) {
            region.setDownloadState(OfflineRegion.STATE_ACTIVE)
            patch(region.id) { it.copy(downloading = true) }
        }
    }

    /** MapLibre's raw error strings mean nothing to a user; the raw text goes to [AppLog]. */
    private fun friendly(raw: String?): String {
        val r = raw.orEmpty().lowercase()
        return when {
            "space" in r || "disk" in r || "full" in r || "sqlite" in r -> tr("Not enough storage space. Free some space and try again.")
            "connect" in r || "network" in r || "timeout" in r || "host" in r -> tr("No connection. Download resumes when you're back online.")
            "limit" in r -> tr("Area too large. Choose a smaller area.")
            else -> tr("The download stopped unexpectedly. Tap Continue to try again.")
        }
    }

    private fun apply(area: OfflineArea, status: OfflineRegionStatus) = area.copy(
        completedBytes = status.completedResourceSize,
        completedCount = status.completedResourceCount,
        requiredCount = status.requiredResourceCount,
        complete = status.isComplete,
        downloading = !status.isComplete && status.downloadState == OfflineRegion.STATE_ACTIVE,
        error = if (status.isComplete) null else area.error
    )

    private fun patch(id: Long, change: (OfflineArea) -> OfflineArea) {
        _areas.update { list -> list.map { if (it.id == id) change(it) else it } }
    }

    private fun parse(region: OfflineRegion): OfflineArea? = runCatching {
        val json = JSONObject(String(region.metadata))
        OfflineArea(
            id = region.id,
            name = json.optString("name", tr("Saved area")),
            latitude = json.getDouble("lat"),
            longitude = json.getDouble("lon"),
            radiusKm = json.optInt("radiusKm", 5),
            maxZoom = json.optDouble("maxZoom", MAX_ZOOM),
            createdAtEpochMs = json.optLong("created", 0L)
        )
    }.getOrNull()

    private fun boundsAround(lat: Double, lon: Double, radiusKm: Int): LatLngBounds {
        val dLat = radiusKm / 111.32
        val dLon = radiusKm / (111.32 * cos(Math.toRadians(lat)).coerceAtLeast(0.01))
        return LatLngBounds.Builder()
            .include(LatLng((lat - dLat).coerceAtLeast(-85.0), lon - dLon))
            .include(LatLng((lat + dLat).coerceAtMost(85.0), lon + dLon))
            .build()
    }

    fun distanceKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val r = 6371.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = kotlin.math.sin(dLat / 2).pow(2) + cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * kotlin.math.sin(dLon / 2).pow(2)
        return 2 * r * kotlin.math.asin(kotlin.math.sqrt(a))
    }

}
