package com.geotagcamera.geotagginglocationonphoto.ui.capture

import com.geotagcamera.geotagginglocationonphoto.i18n.tr
import com.geotagcamera.geotagginglocationonphoto.util.launchSafely
import com.geotagcamera.geotagginglocationonphoto.exif.JpegSplice
import com.geotagcamera.geotagginglocationonphoto.util.loadFramedBitmap
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.location.LocationManager
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import com.geotagcamera.geotagginglocationonphoto.util.safeStateIn
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flatMapLatest
import com.geotagcamera.geotagginglocationonphoto.data.ProjectWithCount
import com.geotagcamera.geotagginglocationonphoto.data.ProjectEntity
import com.geotagcamera.geotagginglocationonphoto.data.BatterySaver
import com.geotagcamera.geotagginglocationonphoto.data.CapturePreferences
import com.geotagcamera.geotagginglocationonphoto.util.PowerState
import com.geotagcamera.geotagginglocationonphoto.util.powerState
import android.app.Application
import android.graphics.Bitmap
import android.location.Location
import android.net.Uri
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.geotagcamera.geotagginglocationonphoto.data.AppDatabase
import com.geotagcamera.geotagginglocationonphoto.data.PhotoEntity
import com.geotagcamera.geotagginglocationonphoto.exif.ExifWriter
import com.geotagcamera.geotagginglocationonphoto.exif.UserCommentCodec
import com.geotagcamera.geotagginglocationonphoto.exif.XmpWriter
import com.geotagcamera.geotagginglocationonphoto.location.AddressParts
import com.geotagcamera.geotagginglocationonphoto.location.GeocoderRepository
import com.geotagcamera.geotagginglocationonphoto.location.CompassHeading
import com.geotagcamera.geotagginglocationonphoto.location.Heading
import com.geotagcamera.geotagginglocationonphoto.location.LocationFix
import com.geotagcamera.geotagginglocationonphoto.location.LocationProvider
import com.geotagcamera.geotagginglocationonphoto.location.map.MapEngine
import com.geotagcamera.geotagginglocationonphoto.location.WeatherReading
import com.geotagcamera.geotagginglocationonphoto.location.WeatherRepository
import com.geotagcamera.geotagginglocationonphoto.location.ageMs
import com.geotagcamera.geotagginglocationonphoto.security.PhotoIntegrity
import com.geotagcamera.geotagginglocationonphoto.support.AppLog
import com.geotagcamera.geotagginglocationonphoto.security.ProofClaims
import com.geotagcamera.geotagginglocationonphoto.stamp.LogoDecoder
import com.geotagcamera.geotagginglocationonphoto.stamp.StampAnchor
import com.geotagcamera.geotagginglocationonphoto.stamp.StampFields
import com.geotagcamera.geotagginglocationonphoto.stamp.StampPreferences
import com.geotagcamera.geotagginglocationonphoto.stamp.StampRenderer
import com.geotagcamera.geotagginglocationonphoto.stamp.StampSpec
import com.geotagcamera.geotagginglocationonphoto.stamp.buildStampSpec
import com.geotagcamera.geotagginglocationonphoto.storage.MediaStoreImageSaver
import com.geotagcamera.geotagginglocationonphoto.ui.review.ReviewFilename
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File

sealed interface CaptureUiState {
    data object Idle : CaptureUiState
    data object Processing : CaptureUiState
    /** "Require signature" is on: the photo waits for the field worker's signature. */
    data object AwaitingSignature : CaptureUiState
    /** Post-capture review takeover: the saved, signed photo plus its quotable name/size. */
    /** [signed]: false when the photo was saved without a proof (mock location, key store failure). */
    data class Review(val photoId: Long, val uri: String, val filename: String, val sizeBytes: Long, val signed: Boolean = true) : CaptureUiState
    data class Error(val message: String) : CaptureUiState
    /**
     * Shot taken but no GPS fix yet. The photo is held (not lost) and saved
     * the moment a fix arrives within [CaptureViewModel.LATE_FIX_WINDOW_MS] of
     * the shutter. [timedOut]: the window passed; the user can wait again or discard.
     */
    data class AwaitingLocation(val timedOut: Boolean) : CaptureUiState
}

/** Drives the viewfinder's location chip. */
sealed interface LocationChipState {
    data object Locating : LocationChipState
    data class Locked(val accuracyMeters: Int?) : LocationChipState
    data object Unavailable : LocationChipState
    /** No location permission: photos can't be geotagged until it's granted. */
    data object PermissionDenied : LocationChipState
}

/**
 * Photo shape. The viewfinder is laid out at this ratio and CameraX crops the
 * saved photo to exactly that frame (a ViewPort), so the photo always matches
 * what was on screen. FULL uses all the room the screen has.
 */
enum class CaptureAspect { RATIO_4_3, RATIO_16_9, RATIO_1_1, FULL }

/**
 * The slow-to-resolve parts of the stamp (address, map tile, weather) for one
 * position. Re-resolved only when the user moves far enough, so the live
 * overlay stays cheap; the map tile here is the exact bitmap threaded into the
 * burn-in, so the saved photo can't show a tile the user never saw.
 */
data class LiveStampData(
    val fix: LocationFix,
    val geocode: AddressParts?,
    val mapTile: Bitmap?,
    val weather: WeatherReading?,
    val resolvedAtEpochMs: Long,
    /** The map was asked for here and answered, with a tile or without: a photo need not wait for it. */
    val mapTried: Boolean = false
)

/**
 * Owns the shutter-to-saved-row pipeline and the live viewfinder state.
 *
 * Location streams while the viewfinder is visible ([trackLocation]), so each
 * photo is stamped with a fix at most [MAX_FIX_AGE_MS] old. The capture time
 * is taken at the shutter press, not after the signature sheet closes.
 */
class CaptureViewModel(application: Application) : AndroidViewModel(application) {
    /**
     * The last viewfinder frame when the camera screen was left (for Gallery or Settings).
     * Shown at once on return while the camera binds again, instead of a black frame.
     * Taken once, then cleared, so an old frame never comes back a second time.
     */
    private var lastFrame: androidx.compose.ui.graphics.ImageBitmap? = null
    fun keepLastFrame(frame: androidx.compose.ui.graphics.ImageBitmap?) { lastFrame = frame }
    fun takeLastFrame(): androidx.compose.ui.graphics.ImageBitmap? = lastFrame.also { lastFrame = null }

    private val locationProvider = LocationProvider(application)
    private val compass = CompassHeading(application)
    private val geocoderRepository = GeocoderRepository(application, AppDatabase.get(application).geoCacheDao())
    private val mapEngine = MapEngine(application)
    private val weatherRepository = WeatherRepository()
    private val stampPreferences = StampPreferences(application)
    private val photoDao = AppDatabase.get(application).photoDao()
    private val projectDao = AppDatabase.get(application).projectDao()
    private val capturePreferences = CapturePreferences(application)

    /** The sticky note burned into every stamp until the user changes it. */
    val captureNote: StateFlow<String> = capturePreferences.note
        .safeStateIn(viewModelScope, SharingStarted.Eagerly, "")

    /** All projects (archived last), for the picker. */
    val projects: StateFlow<List<ProjectWithCount>> = projectDao.observeAll()
        .safeStateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** The project new photos go into; null = none. A deleted project quietly becomes none. */
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val activeProject: StateFlow<ProjectEntity?> = capturePreferences.activeProjectId
        .flatMapLatest { id -> if (id == null) flowOf(null) else projectDao.observeById(id) }
        .safeStateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** Survives leaving the camera and app restarts; it used to reset to Auto on every return. */
    val flashMode: StateFlow<Int> = capturePreferences.flashMode
        .safeStateIn(viewModelScope, SharingStarted.Eagerly, androidx.camera.core.ImageCapture.FLASH_MODE_AUTO)

    /** Null until read, so the camera binds once with the right capture mode. */
    val bestQuality: StateFlow<Boolean?> = capturePreferences.bestQuality
        .safeStateIn(viewModelScope, SharingStarted.Eagerly, null)
    val lowLightBoost: StateFlow<Boolean> = capturePreferences.lowLightBoost
        .safeStateIn(viewModelScope, SharingStarted.Eagerly, false)

    /**
     * Where the shot is inside the camera: null = not in the camera, [SHOT_EXPOSING] =
     * the sensor is capturing, 0-100 = the phone maker's Night/HDR processing, when the
     * camera reports it.
     */
    private val _shotProgress = MutableStateFlow<Int?>(null)
    val shotProgress: StateFlow<Int?> = _shotProgress

    fun setFlashMode(mode: Int) {
        viewModelScope.launchSafely(tag = "Capture") { capturePreferences.setFlashMode(mode) }
    }

    fun setCaptureNote(note: String) {
        viewModelScope.launchSafely(tag = "Capture") { capturePreferences.setNote(note) }
    }

    fun selectProject(id: Long?) {
        viewModelScope.launchSafely(tag = "Capture") { capturePreferences.setActiveProject(id) }
    }

    /** Creates a project and makes it active. Returns an error message, or null. */
    suspend fun createProject(name: String): String? {
        val clean = name.trim().take(80)
        if (clean.isEmpty()) return tr("Give the project a name.")
        if (projectDao.countWithName(clean) > 0) return tr("A project with that name already exists.")
        val id = projectDao.insert(ProjectEntity(name = clean, createdAtEpochMs = System.currentTimeMillis()))
        capturePreferences.setActiveProject(id)
        return null
    }

    val stampFields: StateFlow<StampFields> = stampPreferences.fields
        .safeStateIn(viewModelScope, SharingStarted.Eagerly, StampFields())

    /** One-off messages that don't change the screen state (shown as snackbars). */
    private val _notices = kotlinx.coroutines.flow.MutableSharedFlow<String>(extraBufferCapacity = 4)
    val notices: kotlinx.coroutines.flow.SharedFlow<String> = _notices
    fun notice(text: String) { _notices.tryEmit(text) }

    /** Pro values, kept for each camera (front or not) until the app closes. */
    val proStates = androidx.compose.runtime.mutableStateMapOf<Boolean, ProState>()

    val batterySaver: StateFlow<BatterySaver> = capturePreferences.batterySaver
        .safeStateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), BatterySaver.AUTO)

    /** The app's battery saver and the charge, for the camera's own chip. */
    val power: StateFlow<PowerState> = powerState(application)
        .safeStateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PowerState())

    fun setBatterySaver(mode: BatterySaver) {
        viewModelScope.launchSafely(tag = "Capture") { capturePreferences.setBatterySaver(mode) }
    }

    private val _uiState = MutableStateFlow<CaptureUiState>(CaptureUiState.Idle)
    val uiState: StateFlow<CaptureUiState> = _uiState.asStateFlow()

    /** Photos being saved behind the camera. The shutter waits at [MAX_SAVING], so storage and time stay bounded. */
    private val _saving = MutableStateFlow(0)
    val saving: StateFlow<Int> = _saving.asStateFlow()
    private val saveLock = Mutex()

    private val _locationChip = MutableStateFlow<LocationChipState>(LocationChipState.Locating)
    val locationChip: StateFlow<LocationChipState> = _locationChip.asStateFlow()

    private val _latestFix = MutableStateFlow<LocationFix?>(null)
    /** Compass heading of the camera in use while the viewfinder is open; null without a compass. */
    private val _heading = MutableStateFlow<Heading?>(null)
    /** Front camera or not, and how the photo is held (Surface.ROTATION_*). */
    private val cameraPose = MutableStateFlow(false to android.view.Surface.ROTATION_0)
    fun setCameraPose(front: Boolean, rotation: Int) { cameraPose.value = front to rotation }
    private var weakCompassTold = false
    /** The heading for the live stamp: null while the stamp does not show it, so it is not redrawn at every degree. */
    private val shownHeading = combine(stampFields.map { it.showBearing }.distinctUntilChanged(), _heading) { on, h -> h.takeIf { on } }
        .distinctUntilChanged()
    private val _liveData = MutableStateFlow<LiveStampData?>(null)

    /** Newest photo in the index: survives restarts and follows deletes made anywhere. */
    val lastCaptureUri: StateFlow<String?> = photoDao.observeLatestPath()
        .safeStateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /**
     * Org logo bitmap, decoded from the path Settings stored. Settings writes
     * every new logo under a new file name, so a path change is a logo change.
     */
    val orgLogo: StateFlow<Bitmap?> = stampFields
        .map { it.orgLogoUri }
        .distinctUntilChanged()
        .map { path ->
            path?.let { withContext(Dispatchers.IO) { LogoDecoder.decode(it) } }
        }
        .safeStateIn(viewModelScope, SharingStarted.Eagerly, null)

    val autoDismissReview: StateFlow<Boolean> = stampPreferences.autoDismissReview
        .safeStateIn(viewModelScope, SharingStarted.Eagerly, false)

    /** Ticks at each minute, or at each second when the stamp shows seconds, so the overlay's clock never freezes. */
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    private val clock: Flow<Long> = stampFields.map { it.showTimestamp && it.showSeconds }.distinctUntilChanged().flatMapLatest { seconds ->
        val step = if (seconds) 1_000L else 60_000L
        flow {
            while (true) {
                val now = System.currentTimeMillis()
                emit(now)
                delay(step - now % step)
            }
        }
    }

    /**
     * The live overlay spec: the same [StampSpec] type the burn-in draws.
     * Coordinates come from the newest streamed fix; address, tile and
     * weather from the last resolve near it.
     */
    val liveSpec: StateFlow<StampSpec?> =
        combine(combine(stampFields, captureNote) { f, n -> f to n }, _liveData, combine(_latestFix, shownHeading) { f, h -> f to h }, orgLogo, clock) { (fields, note), data, (latest, heading), logo, now ->
            // An old position is not shown as the current one; the shutter would not use it either.
            val fix = (latest ?: data?.fix)?.takeIf { it.ageMs() <= MAX_FIX_AGE_MS }?.withHeading(heading) ?: return@combine null
            val near = data?.takeIf { distanceMeters(it.fix, fix) <= REUSE_RESOLVE_WITHIN_M }
            runCatching { buildStampSpec(
                fix = fix,
                addressParts = near?.geocode,
                capturedAtEpochMs = now,
                fields = fields,
                mapTile = if (fields.showMap) near?.mapTile else null,
                orgLogo = if (fields.showOrgLogo) logo else null,
                hasSignature = false,
                weatherChipText = near?.weather?.chipText,
                note = note
            ) }.getOrNull()
        }.flowOn(Dispatchers.Default).safeStateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private var resolveJob: Job? = null
    private var resolvingFor: LocationFix? = null
    private var pending: PendingCapture? = null

    /** [note] and [projectId] are read at the shutter press, like the capture time. */
    private data class PendingCapture(
        val file: File,
        val capturedAtEpochMs: Long,
        /** The front camera's picture is flipped, like its preview. */
        val mirror: Boolean,
        /** The part of the camera's picture that was on screen, and how far to turn it. Set when the picture arrives. */
        val crop: android.graphics.Rect = android.graphics.Rect(),
        val rotationDegrees: Int = 0,
        val note: String? = null,
        val projectId: Long? = null,
        /** Compass heading at the shutter press, like the capture time. */
        val heading: Heading? = null,
        /** Where the phone was at the shutter press; null when no recent fix existed then. */
        val fix: LocationFix? = null,
        val shutterElapsedNanos: Long = android.os.SystemClock.elapsedRealtimeNanos(),
        /** How the phone was held at the shutter press (level indicator), recorded in XMP. */
        val tilt: Tilt? = null
    )

    init {
        // Turning the map or weather on in Settings should show up on the next
        // look at the viewfinder, not after the user walks 30 m.
        viewModelScope.launchSafely(tag = "Capture") {
            stampFields.map { it.showMap to it.showWeather }
                .distinctUntilChanged()
                .drop(1)
                .collect { _latestFix.value?.let { fix -> resolve(fix, force = true) } }
        }
    }

    /**
     * Streams location for as long as the caller's coroutine is active. Call it
     * from the screen inside `repeatOnLifecycle(STARTED)` so GPS stops the
     * moment the viewfinder isn't visible.
     */
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    suspend fun trackLocation(hasPermission: Boolean) {
        if (!hasPermission) {
            _locationChip.value = LocationChipState.PermissionDenied
            return
        }
        fun hasRecentFix() = _latestFix.value?.let { it.ageMs() <= MAX_FIX_AGE_MS } == true
        // A fix from the last visit doesn't count: the chip only says "locked"
        // for a fix the shutter would actually use.
        if (!hasRecentFix()) _locationChip.value = LocationChipState.Locating
        coroutineScope {
            // No usable fix after a while: say so instead of "Locating…" forever.
            val noFixTimeout = launch {
                delay(NO_FIX_TIMEOUT_MS)
                // Satellites alone need longer than this from a cold start.
                if (locationServicesOn()) delay(COLD_START_EXTRA_MS)
                if (!hasRecentFix()) _locationChip.value = LocationChipState.Unavailable
            }
            // "Locked" must never outlive the fix it describes (GPS lost, location switched off).
            launch {
                while (true) {
                    delay(5_000)
                    if (_locationChip.value is LocationChipState.Locked && !hasRecentFix()) {
                        _locationChip.value = if (locationServicesOn()) LocationChipState.Locating else LocationChipState.Unavailable
                    }
                }
            }
            // Always on with the viewfinder: a direction that was not recorded can never be added later.
            launch {
                try {
                    cameraPose.collectLatest { (front, rotation) ->
                        compass.headings(front, rotation) { _latestFix.value?.let(CompassHeading::fieldStrength) }.collect {
                            _heading.value = it
                            if (it.weak && !weakCompassTold && stampFields.value.showBearing) {
                                weakCompassTold = true
                                notice(tr("Compass is weak. Move away from metal, or move the phone in a figure 8."))
                            }
                        }
                    }
                } finally {
                    _heading.value = null
                }
            }
            // Asked again when location is switched on: some phones never wake a request made while it was off,
            // and a photo waiting for its place would wait for ever.
            combine(power.map { it.saving }, locationSwitch(), ::Pair).distinctUntilChanged().flatMapLatest { (saving, on) ->
                if (on && !hasRecentFix()) _locationChip.value = LocationChipState.Locating
                locationProvider.updates(if (saving) SAVING_INTERVAL_MS else 2_000L)
            }.collect { fix ->
                noFixTimeout.cancel()
                _latestFix.value = fix
                _locationChip.value = LocationChipState.Locked(fix.accuracyMeters?.roundToInt())
                resolve(fix, force = false)
            }
        }
    }

    /** The stamp's bearing: the camera's compass heading, corrected to true north at [this] fix. */
    private fun LocationFix.withHeading(heading: Heading?): LocationFix =
        copy(bearingDegrees = heading?.let { CompassHeading.toTrueNorth(it.degrees, this) }, bearingApproximate = heading?.weak == true)

    private fun locationServicesOn(): Boolean = runCatching {
        val lm = getApplication<Application>().getSystemService(android.location.LocationManager::class.java)
        androidx.core.location.LocationManagerCompat.isLocationEnabled(lm)
    }.getOrDefault(true)

    /** Whether the phone's location is switched on, now and at every change. */
    private fun locationSwitch(): Flow<Boolean> = callbackFlow {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) { trySend(locationServicesOn()) }
        }
        val app = getApplication<Application>()
        ContextCompat.registerReceiver(app, receiver, IntentFilter(LocationManager.MODE_CHANGED_ACTION), ContextCompat.RECEIVER_NOT_EXPORTED)
        trySend(locationServicesOn())
        awaitClose { app.unregisterReceiver(receiver) }
    }

    /** Re-resolves address/tile/weather when the user has moved or the data is old. */
    private fun resolve(fix: LocationFix, force: Boolean) {
        val current = _liveData.value
        val age = System.currentTimeMillis() - (current?.resolvedAtEpochMs ?: 0L)
        val complete = current?.geocode != null && (!stampFields.value.showMap || current.mapTile != null)
        // A failed address or map (offline, slow network, no geocoder on the phone) is retried
        // after a short wait. Not on every fix: that rendered the map without a pause.
        val fresh = current != null && distanceMeters(current.fix, fix) <= RERESOLVE_AFTER_M &&
            age <= (if (complete) RERESOLVE_AFTER_MS else RETRY_AFTER_MS)
        if (!force && (fresh || resolveJob?.isActive == true)) return

        resolveJob?.cancel()
        resolvingFor = fix
        resolveJob = viewModelScope.launchSafely(tag = "Capture") {
            val fields = stampFields.value
            val geocode = runCatching { geocoderRepository.reverseGeocode(fix.latitude, fix.longitude) }.getOrNull()
            // Publish the address first; tile and weather follow when they land.
            val sameSpot = current?.takeIf { distanceMeters(it.fix, fix) <= REUSE_RESOLVE_WITHIN_M }
            _liveData.value = LiveStampData(fix, geocode, sameSpot?.mapTile, sameSpot?.weather, System.currentTimeMillis(), mapTried = sameSpot?.mapTried == true)

            val (tile, weather) = coroutineScope {
                val t = async {
                    if (fields.showMap) runCatching { mapEngine.thumbnail(fix.latitude, fix.longitude) }.getOrNull()
                    else null
                }
                val w = async {
                    val reusable = sameSpot?.weather?.takeIf {
                        System.currentTimeMillis() - it.fetchedAtEpochMs <= WEATHER_REUSE_MS
                    }
                    if (!fields.showWeather || power.value.saving) null
                    else reusable ?: runCatching { weatherRepository.current(fix.latitude, fix.longitude) }.getOrNull()
                }
                t.await() to w.await()
            }
            _liveData.value = LiveStampData(fix, geocode, tile, weather, System.currentTimeMillis(), mapTried = fields.showMap)
        }
    }

    fun updateStamp(change: (StampFields) -> StampFields) {
        viewModelScope.launchSafely(tag = "Capture") { stampPreferences.edit(change) }
    }

    fun updatePosition(anchor: StampAnchor) {
        if (stampFields.value.position == anchor) return
        viewModelScope.launchSafely(tag = "Capture") { stampPreferences.edit { it.copy(position = anchor) } }
    }

    /**
     * [mirror]: front camera. Its preview is mirrored like a mirror, so the
     * saved photo is flipped to match what the user framed (stamp text is
     * drawn afterwards, on the upright image, so it is never mirrored).
     */
    fun capture(imageCapture: ImageCapture, aspect: CaptureAspect, mirror: Boolean = false, tilt: Tilt? = null) {
        if (_uiState.value != CaptureUiState.Idle) return
        val context = getApplication<Application>()
        // The moment the shutter was pressed is the capture time, for the
        // stamp, the EXIF and the signed proof alike.
        val capturedAt = System.currentTimeMillis()
        // A full phone fails late and silently in the camera HAL; say so up front.
        if (lowOnStorage(context)) {
            _uiState.value = CaptureUiState.Error(STORAGE_FULL)
            return
        }
        val file = File(context.cacheDir, "capture_$capturedAt.jpg")
        val capture = PendingCapture(
            file, capturedAt, mirror = mirror,
            note = captureNote.value.trim().ifEmpty { null },
            projectId = activeProject.value?.id,
            heading = _heading.value,
            fix = _latestFix.value?.takeIf { it.ageMs() <= MAX_FIX_AGE_MS },
            tilt = tilt
        )

        _uiState.value = CaptureUiState.Processing
        try {
            imageCapture.takePicture(
                ContextCompat.getMainExecutor(context),
                object : ImageCapture.OnImageCapturedCallback() {
                    override fun onCaptureStarted() {
                        _shotProgress.value = SHOT_EXPOSING
                    }

                    override fun onCaptureProcessProgressed(progress: Int) {
                        _shotProgress.value = progress.coerceIn(0, 100)
                    }

                    // The camera's own JPEG, straight from memory: CameraX's file output would
                    // decode, crop and compress it once more before the stamp does.
                    override fun onCaptureSuccess(image: androidx.camera.core.ImageProxy) {
                        _shotProgress.value = null
                        val jpeg: ByteArray
                        val shot: PendingCapture
                        try {
                            val square = aspect == CaptureAspect.RATIO_1_1
                            shot = capture.copy(crop = if (square) centerSquare(image.cropRect) else image.cropRect, rotationDegrees = image.imageInfo.rotationDegrees)
                            jpeg = image.planes[0].buffer.run { rewind(); ByteArray(remaining()).also { get(it) } }
                        } finally {
                            image.close()
                        }
                        viewModelScope.launchSafely(tag = "Capture") { withContext(NonCancellable) {
                            val written = withContext(Dispatchers.IO) { runCatching { file.writeBytes(jpeg) }.isSuccess }
                            if (written) onShotTaken(shot) else {
                                file.delete()
                                _uiState.value = CaptureUiState.Error(if (lowOnStorage(context)) STORAGE_FULL else tr("Couldn't write the photo. Try again."))
                            }
                        } }
                    }

                    override fun onError(exception: ImageCaptureException) {
                        _shotProgress.value = null
                        file.delete()
                        _uiState.value = CaptureUiState.Error(
                            when (exception.imageCaptureError) {
                                ImageCapture.ERROR_CAMERA_CLOSED -> tr("The camera was interrupted by another app. Try again.")
                                ImageCapture.ERROR_FILE_IO -> if (lowOnStorage(context)) STORAGE_FULL else tr("Couldn't write the photo. Try again.")
                                ImageCapture.ERROR_CAPTURE_FAILED -> tr("The camera couldn't take the shot. Hold still and try again.")
                                else -> tr("Capture failed. Try again.")
                            }
                        )
                    }
                }
            )
        } catch (e: IllegalStateException) {
            _shotProgress.value = null
            // Camera not bound yet (e.g. a tap during a lens switch).
            _uiState.value = CaptureUiState.Error(tr("Camera isn't ready yet."))
        }
    }

    private fun onShotTaken(shot: PendingCapture) {
        when {
            stampFields.value.requireSignature -> {
                pending = shot
                _uiState.value = CaptureUiState.AwaitingSignature
            }
            // No review wanted and the place is known: free the shutter now and save behind it.
            autoDismissReview.value && shot.fix != null -> {
                _saving.value++
                _uiState.value = CaptureUiState.Idle
                processCapturedPhoto(shot, signature = null, background = true)
            }
            else -> processCapturedPhoto(shot, signature = null)
        }
    }

    fun submitSignature(signature: Bitmap) {
        val capture = pending ?: return
        pending = null
        _uiState.value = CaptureUiState.Processing
        processCapturedPhoto(capture, signature)
    }

    /** User backed out of a required signature: the shot is discarded, nothing saved. */
    fun cancelSignature() {
        pending?.file?.delete()
        pending = null
        _uiState.value = CaptureUiState.Idle
    }

    fun acknowledgeMessage() {
        _uiState.value = CaptureUiState.Idle
    }

    /** Leave the review takeover back to the live viewfinder, keeping the photo. */
    fun dismissReview() {
        _uiState.value = CaptureUiState.Idle
    }

    /**
     * Retake: the photo just saved is discarded (gallery file and index row),
     * then the viewfinder comes back. A photo this app saved moments ago is
     * always still owned by it, so no consent prompt is needed.
     */
    fun retake() {
        val review = _uiState.value as? CaptureUiState.Review ?: return
        _uiState.value = CaptureUiState.Idle
        viewModelScope.launchSafely(Dispatchers.IO, tag = "Capture") {
            val outcome = MediaStoreImageSaver.delete(getApplication(), listOf(Uri.parse(review.uri)))
            // Keep the index row if the file couldn't be removed, so it isn't orphaned.
            if (outcome.deleted.isNotEmpty()) photoDao.delete(review.photoId)
        }
    }

    private var heldSignature: Bitmap? = null
    private var waitJob: kotlinx.coroutines.Job? = null

    /** Holds the shot and saves it as soon as a usable fix streams in. */
    private fun holdForLocation(capture: PendingCapture, signature: Bitmap?) {
        pending = capture
        heldSignature = signature
        _uiState.value = CaptureUiState.AwaitingLocation(timedOut = false)
        waitJob?.cancel()
        waitJob = viewModelScope.launchSafely(tag = "Capture") {
            val remaining = (capture.capturedAtEpochMs + LATE_FIX_WINDOW_MS - System.currentTimeMillis()).coerceAtLeast(10_000L)
            // Streamed fixes, plus an active one-shot request in case streaming stalled.
            launch { runCatching { locationProvider.getFreshFix() }.getOrNull()?.let { _latestFix.value = it } }
            val fix = withTimeoutOrNull(remaining) { _latestFix.first { it != null && it.ageMs() <= MAX_FIX_AGE_MS } }
            if (fix != null) {
                pending = null
                val sig = heldSignature.also { heldSignature = null }
                _uiState.value = CaptureUiState.Processing
                processCapturedPhoto(capture, sig, fix)
            } else {
                _uiState.value = CaptureUiState.AwaitingLocation(timedOut = true)
            }
        }
    }

    /** "Keep waiting" after the window passed: accepts the next fix, whenever it comes.
     * A fix long after the shutter may be another place, so that photo is saved unsigned. */
    fun keepWaitingForLocation() {
        val capture = pending ?: return
        waitJob?.cancel()
        _uiState.value = CaptureUiState.AwaitingLocation(timedOut = false)
        waitJob = viewModelScope.launchSafely(tag = "Capture") {
            launch { runCatching { locationProvider.getFreshFix() }.getOrNull()?.let { _latestFix.value = it } }
            val fix = withTimeoutOrNull(LATE_FIX_WINDOW_MS) {
                _latestFix.first { it != null && it.ageMs() <= MAX_FIX_AGE_MS }
            }
            if (fix != null) {
                pending = null
                val sig = heldSignature.also { heldSignature = null }
                _uiState.value = CaptureUiState.Processing
                processCapturedPhoto(capture, sig, fix)
            } else {
                _uiState.value = CaptureUiState.AwaitingLocation(timedOut = true)
            }
        }
    }

    /** Give up on a held shot: the file is deleted, nothing is saved. */
    fun discardHeldShot() {
        waitJob?.cancel()
        pending?.file?.delete()
        pending = null
        heldSignature?.recycle()
        heldSignature = null
        _uiState.value = CaptureUiState.Idle
    }

    private fun processCapturedPhoto(capture: PendingCapture, signature: Bitmap?, knownFix: LocationFix? = null, background: Boolean = false) {
        val context = getApplication<Application>()
        val file = capture.file
        val capturedAtEpochMs = capture.capturedAtEpochMs
        // A photo saved behind the camera must not close a question or a review of a newer one.
        fun fail(message: String) { if (background) _notices.tryEmit(message) else _uiState.value = CaptureUiState.Error(message) }
        // Leaving the app must not throw away a photo that is being saved.
        viewModelScope.launchSafely(tag = "Capture") { withContext(NonCancellable) {
            var held = false
            try {
                val fix = (knownFix ?: pickFix(capture))?.withHeading(capture.heading)
                if (fix == null) {
                    if (_locationChip.value == LocationChipState.PermissionDenied) {
                        _uiState.value = CaptureUiState.Error(tr("Location is off. Allow location to geotag photos."))
                    } else {
                        // Never lose the shot to a slow GPS: hold it and save when a fix lands.
                        held = true
                        holdForLocation(capture, signature)
                    }
                    return@withContext
                }
                // The first photo at a place waits a moment for its map and address.
                val showMap = stampPreferences.fields.first().showMap
                if (showMap && nearData(fix)?.let { it.mapTile != null || it.mapTried } != true) {
                    // A lookup still running for another place is of no use here.
                    resolve(fix, force = resolvingFor?.let { distanceMeters(it, fix) > REUSE_RESOLVE_WITHIN_M } == true)
                    withTimeoutOrNull(MAP_WAIT_MS) { resolveJob?.join() }
                }
                // Reuse what the viewfinder showed only if it was resolved for
                // this spot; otherwise geocode the actual capture position.
                val near = nearData(fix)
                val geocode = near?.geocode
                    ?: runCatching { geocoderRepository.reverseGeocode(fix.latitude, fix.longitude) }.getOrNull()
                val fields = stampPreferences.fields.first()

                // One at a time: each needs two full-size pictures in memory.
                val saved = saveLock.withLock { withContext(Dispatchers.IO) {
                    try {
                        saveStampedPhoto(file, capture, fix, geocode, near, fields, signature, capturedAtEpochMs)
                    } catch (e: OutOfMemoryError) {
                        // Never lose the shot to memory: try again at half size.
                        AppLog.w("Capture", "out of memory stamping, retrying at half size")
                        System.gc()
                        saveStampedPhoto(file, capture, fix, geocode, near, fields, signature, capturedAtEpochMs, sampleSize = 2)
                            ?.also { _notices.tryEmit(tr("Saved at reduced resolution: the phone was low on memory.")) }
                    }
                } }
                if (saved == null) {
                    fail(tr("Couldn't save the photo to your gallery."))
                    return@withContext
                }
                if (!background) _uiState.value = if (autoDismissReview.value) CaptureUiState.Idle else saved
            } catch (e: CancellationException) {
                throw e
            } catch (e: OutOfMemoryError) {
                fail(tr("Not enough memory to process this photo. Close other apps and try again."))
            } catch (e: java.io.IOException) {
                fail(if (lowOnStorage(context)) STORAGE_FULL else tr("Couldn't save the photo. Try again."))
            } catch (e: Exception) {
                AppLog.e("Capture", "processing failed", e)
                fail(tr("Couldn't process the photo. Try again."))
            } finally {
                if (background) _saving.value--
                if (!held) {
                    signature?.recycle()
                    withContext(Dispatchers.IO) { file.delete() }
                }
            }
        } }
    }

    /** What the viewfinder resolved, if it was resolved for this spot. */
    private fun nearData(fix: LocationFix): LiveStampData? =
        _liveData.value?.takeIf { distanceMeters(it.fix, fix) <= REUSE_RESOLVE_WITHIN_M }

    /**
     * Where the phone was at the shutter press. Without one: the newest streamed fix if it is
     * recent, else a fresh one-shot request.
     */
    private suspend fun pickFix(capture: PendingCapture): LocationFix? {
        capture.fix?.let { return it }
        if (_locationChip.value == LocationChipState.PermissionDenied) return null
        val latest = _latestFix.value
        if (latest != null && latest.ageMs() <= MAX_FIX_AGE_MS) return latest
        return locationProvider.getFreshFix()
    }

    private suspend fun saveStampedPhoto(
        file: File,
        capture: PendingCapture,
        fix: LocationFix,
        geocode: AddressParts?,
        near: LiveStampData?,
        fields: StampFields,
        signature: Bitmap?,
        capturedAtEpochMs: Long,
        sampleSize: Int = 1
    ): CaptureUiState.Review? {
        val context = getApplication<Application>()
        // The camera's own details (lens, ISO, shutter, ...), added to the finished photo below.
        val cameraTags = ExifWriter.readCameraTags(file)
        var image = loadFramedBitmap(file, capture.crop, capture.rotationDegrees, capture.mirror, sampleSize) ?: return null

        // The copy without the stamp is encoded before the stamp is drawn into the same bitmap.
        val meta = File(file.path + ".meta")
        val clean = if (!capturePreferences.cleanCopy.first()) null else runCatching {
            JpegSplice.withMetadata(encode(image), meta) { ExifWriter.write(it, fix, capturedAtEpochMs, null, cameraTags) }
        }.onFailure { AppLog.e("Capture", "copy without the stamp failed", it) }
        // Both draws go into the same bitmap when it is mutable: no extra
        // full-resolution copies (the old pipeline held two at once).
        image = StampRenderer.stamp(
            context = context,
            source = image,
            fix = fix,
            addressParts = geocode,
            capturedAtEpochMs = capturedAtEpochMs,
            fields = fields,
            mapTile = if (fields.showMap) near?.mapTile else null,
            orgLogo = if (fields.showOrgLogo) orgLogo.value else null,
            hasSignature = signature != null,
            weatherChipText = if (fields.showWeather) near?.weather?.chipText else null,
            signature = signature,
            note = capture.note
        ).also { if (it !== image) image.recycle() }

        val encoded = encode(image)
        image.recycle()
        val saved = signAndSave(encoded, meta, capture, fix, geocode, fields, signature != null, cameraTags)
        if (clean != null && saved != null) {
            val name = saved.filename.removeSuffix(".jpg") + "_no-stamp.jpg"
            val kept = clean.getOrNull()?.let { MediaStoreImageSaver.saveClean(context, it, name, Uri.parse(saved.uri)) } == true
            if (!kept) _notices.tryEmit(tr("Saved, but the copy without the stamp failed."))
        }
        return saved
    }

    private fun encode(image: Bitmap): ByteArray {
        val out = java.io.ByteArrayOutputStream(image.width * image.height / 2)
        if (!image.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)) throw java.io.IOException("the photo was not encoded")
        return out.toByteArray()
    }

    private suspend fun signAndSave(
        encoded: ByteArray,
        meta: File,
        capture: PendingCapture,
        fix: LocationFix,
        geocode: AddressParts?,
        fields: StampFields,
        workerSigned: Boolean,
        cameraTags: Map<String, String>
    ): CaptureUiState.Review? {
        val context = getApplication<Application>()
        val capturedAtEpochMs = capture.capturedAtEpochMs
        val lateMs = fix.elapsedRealtimeNanos?.let { (it - capture.shutterElapsedNanos) / 1_000_000L }
            ?: (fix.timestampEpochMs - capturedAtEpochMs)
        val tooLate = lateMs > MAX_SIGNED_LATE_MS

        // Sign the canonical image first — the hash is blind to metadata (see
        // JpegCanonical), so embedding the proof below can't invalidate it —
        // then carry the proof in EXIF UserComment and mirror it in XMP so any
        // device can verify this photo, not just the one that shot it.
        // A Keystore that can't sign must never cost the user the photo: it is
        // saved unsigned, with a notice, and simply shows "no proof" in Verify.
        val integrity = if (fix.isMock) {
            // A signature would vouch for a location a mock-location app made up.
            _notices.tryEmit(tr("Saved without a signature: the location comes from a mock-location app."))
            null
        } else if (tooLate) {
            // The proof says "here, at this time"; a fix from minutes later can be another place.
            _notices.tryEmit(tr("Saved without a signature: the location was found long after the photo was taken."))
            null
        } else try {
            PhotoIntegrity.sign(encoded, ProofClaims(fix.latitude, fix.longitude, capturedAtEpochMs))
        } catch (e: java.io.IOException) {
            throw e
        } catch (e: Exception) {
            AppLog.e("Capture", "signing failed, saving unsigned", e)
            null
        }
        val proof = integrity?.let { UserCommentCodec.encode(it, capturedAtEpochMs) }
        val jpeg = JpegSplice.withMetadata(encoded, meta) { head ->
            ExifWriter.write(head, fix, capturedAtEpochMs, proof, cameraTags)
            XmpWriter.write(head, proof, capture.tilt?.let { XmpWriter.Level(it.rollDegrees, it.pitchDegrees) })
        }
        if (proof == null && !fix.isMock && !tooLate) _notices.tryEmit(tr("Saved without a signature: this phone's secure key store isn't working. The photo can't be verified later."))

        val filename = ReviewFilename.generate(geocode?.place.takeIf { fields.showPlace }, capturedAtEpochMs, capture.projectId?.let { projectDao.nameOf(it) })
        val sizeBytes = jpeg.size.toLong()
        val uri = MediaStoreImageSaver.save(context, jpeg, filename) ?: return null
        capturePreferences.copyFolder.first()?.let { folder ->
            val copied = MediaStoreImageSaver.copyToFolder(context, Uri.parse(folder), jpeg, filename, uri)
            if (!copied) _notices.tryEmit(tr("Saved, but the copy to your chosen folder failed. Check the folder in Settings > Camera and saving."))
        }
        val id = photoDao.insert(
            PhotoEntity(
                filePath = uri.toString(),
                capturedAtEpochMs = capturedAtEpochMs,
                latitude = fix.latitude,
                longitude = fix.longitude,
                altitudeMeters = fix.altitudeMeters,
                accuracyMeters = fix.accuracyMeters,
                bearingDegrees = fix.bearingDegrees,
                address = geocode?.addressLine,
                addressFromCache = geocode?.fromCache ?: false,
                orgLabel = fields.orgLabel.ifBlank { null },
                sha256Hash = integrity?.sha256Hex ?: PhotoIntegrity.hashOnly(encoded),
                signatureBase64 = integrity?.signatureBase64.orEmpty(),
                signingKeyAlias = integrity?.keyAlias.orEmpty(),
                fieldWorkerSignature = workerSigned,
                projectId = capture.projectId,
                note = capture.note,
                placeName = geocode?.place
            )
        )
        com.geotagcamera.geotagginglocationonphoto.analytics.Analytics.event(
            "photo_captured",
            mapOf(
                "template" to fields.template.name, "map" to fields.showMap, "weather" to fields.showWeather,
                "bearing" to fields.showBearing, "signed" to (integrity != null), "worker_signature" to workerSigned,
                "in_project" to (capture.projectId != null)
            )
        )
        return CaptureUiState.Review(id, uri.toString(), filename, sizeBytes, signed = integrity != null)
    }

    override fun onCleared() {
        waitJob?.cancel()
        heldSignature?.recycle()
        pending?.file?.delete()
        super.onCleared()
    }

    private companion object {
        /** A streamed fix older than this at shutter time is not trusted; a fresh one is requested. */
        const val MAX_FIX_AGE_MS = 30_000L
        /** Battery saver. Well below [MAX_FIX_AGE_MS], so the shutter still finds a fresh fix. */
        const val SAVING_INTERVAL_MS = 10_000L
        const val NO_FIX_TIMEOUT_MS = 15_000L
        /** A fix this soon after the shutter still describes where the photo was taken. */
        const val LATE_FIX_WINDOW_MS = 60_000L
        /** The window above, plus the short extra wait it always grants. */
        const val MAX_SIGNED_LATE_MS = 75_000L
        const val COLD_START_EXTRA_MS = 30_000L
        /** How long a photo waits for the map of a place that has none yet. */
        const val MAP_WAIT_MS = 6_000L
        const val RERESOLVE_AFTER_M = 30f
        const val RERESOLVE_AFTER_MS = 5 * 60_000L
        const val RETRY_AFTER_MS = 20_000L
        val STORAGE_FULL get() = tr("Phone storage is almost full. Free up some space to keep shooting.")
        /** Room for the full-size working copy, the stamped JPEG and the gallery copy. */
        private const val MIN_FREE_BYTES = 60L * 1024 * 1024

        fun lowOnStorage(context: android.content.Context): Boolean = runCatching {
            val stat = android.os.StatFs(context.cacheDir.absolutePath)
            stat.availableBytes < MIN_FREE_BYTES
        }.getOrDefault(false)
        /** Address/tile resolved within this distance of the capture point still describe it. */
        const val REUSE_RESOLVE_WITHIN_M = 50f
        const val WEATHER_REUSE_MS = 10 * 60_000L
        const val JPEG_QUALITY = 95

        fun distanceMeters(a: LocationFix, b: LocationFix): Float {
            val out = FloatArray(1)
            Location.distanceBetween(a.latitude, a.longitude, b.latitude, b.longitude, out)
            return out[0]
        }

        /** The middle square of the frame, exact to the pixel (the camera's own 1:1 crop can be a pixel off). */
        fun centerSquare(crop: android.graphics.Rect): android.graphics.Rect {
            val side = minOf(crop.width(), crop.height())
            val left = crop.left + (crop.width() - side) / 2
            val top = crop.top + (crop.height() - side) / 2
            return android.graphics.Rect(left, top, left + side, top + side)
        }
    }
}

/** Photos that may wait to be saved behind the camera at once. */
const val MAX_SAVING = 5

/** [CaptureViewModel.shotProgress]: the sensor is capturing, no processing progress yet. */
const val SHOT_EXPOSING = -1
