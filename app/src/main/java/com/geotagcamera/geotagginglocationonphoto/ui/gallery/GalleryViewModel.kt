package com.geotagcamera.geotagginglocationonphoto.ui.gallery

import com.geotagcamera.geotagginglocationonphoto.util.launchSafely
import com.geotagcamera.geotagginglocationonphoto.util.safeStateIn
import android.app.Application
import android.content.IntentSender
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.geotagcamera.geotagginglocationonphoto.data.AppDatabase
import com.geotagcamera.geotagginglocationonphoto.data.PhotoEntity
import com.geotagcamera.geotagginglocationonphoto.data.ProjectWithCount
import com.geotagcamera.geotagginglocationonphoto.data.VerificationCacheEntity
import com.geotagcamera.geotagginglocationonphoto.security.PhotoVerification
import com.geotagcamera.geotagginglocationonphoto.security.VerificationOutcome
import com.geotagcamera.geotagginglocationonphoto.storage.MediaStoreImageSaver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Which photos the gallery shows. */
sealed interface GalleryFilter {
    data object All : GalleryFilter
    data object Unfiled : GalleryFilter
    data class Project(val id: Long) : GalleryFilter
}

/** A long-running export or report, surfaced as a dialog. */
sealed interface ExportState {
    data object Idle : ExportState
    data class Working(val label: String, val done: Int = 0, val total: Int = 0) : ExportState
    data class Ready(val file: java.io.File, val mimeType: String, val title: String) : ExportState
    data class Failed(val message: String) : ExportState
}

/** Per-tile trust badge. UNSIGNED/UNKNOWN draw nothing — only real signals are surfaced. */
enum class TileStatus { VERIFIED, TAMPERED, UNSIGNED, UNKNOWN }

class GalleryViewModel(
    application: Application,
    private val savedState: SavedStateHandle
) : AndroidViewModel(application) {
    // First: visiblePhotos below reads it during construction. Saved so rotation and process death keep it.
    private val _filter = MutableStateFlow(filterFromSaved(savedState.get<String>(KEY_FILTER)))
    val filter: StateFlow<GalleryFilter> = _filter.asStateFlow()
    private val photoDao = AppDatabase.get(application).photoDao()
    private val projectDao = AppDatabase.get(application).projectDao()

    val projects: StateFlow<List<ProjectWithCount>> = projectDao.observeAll()
        .safeStateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun setFilter(filter: GalleryFilter) {
        _filter.value = filter
        savedState[KEY_FILTER] = filter.toSaved()
    }

    private val _export = MutableStateFlow<ExportState>(ExportState.Idle)
    val export: StateFlow<ExportState> = _export.asStateFlow()
    private var exportJob: kotlinx.coroutines.Job? = null

    fun dismissExport() { exportJob?.cancel(); _export.value = ExportState.Idle }

    /** What the current filter is called, for file names and report titles. */
    fun scopeTitle(): String = when (val f = _filter.value) {
        GalleryFilter.All -> "All photos"
        GalleryFilter.Unfiled -> "Photos without a project"
        is GalleryFilter.Project -> projects.value.firstOrNull { it.id == f.id }?.name ?: "Project"
    }

    fun exportLocations(format: com.geotagcamera.geotagginglocationonphoto.export.ExportFormat, photos: List<PhotoEntity>, title: String) {
        if (photos.isEmpty()) return
        exportJob?.cancel()
        _export.value = ExportState.Working("Exporting ${photos.size} location" + if (photos.size == 1) "" else "s")
        exportJob = viewModelScope.launchSafely(tag = "Gallery") {
            _export.value = runCatching {
                withContext(Dispatchers.IO) {
                    val context = getApplication<Application>()
                    val names = projects.value.associate { it.id to it.name }
                    val text = com.geotagcamera.geotagginglocationonphoto.export.PhotoExport.render(format, photos.sortedBy { it.capturedAtEpochMs }, names, title)
                    val file = com.geotagcamera.geotagginglocationonphoto.export.ExportFiles.newFile(context, title, format.extension)
                    file.writeText(text, Charsets.UTF_8)
                    ExportState.Ready(file, format.mimeType, "$title (${format.label})")
                }
            }.getOrElse { ExportState.Failed("Couldn't write the export. Check free storage and try again.") }
        }
    }

    fun buildReport(photos: List<PhotoEntity>, title: String, organisation: String?) {
        if (photos.isEmpty()) return
        exportJob?.cancel()
        _export.value = ExportState.Working("Building report", 0, photos.size)
        exportJob = viewModelScope.launchSafely(tag = "Gallery") {
            _export.value = runCatching {
                val context = getApplication<Application>()
                val file = com.geotagcamera.geotagginglocationonphoto.export.ExportFiles.newFile(context, title, "pdf")
                com.geotagcamera.geotagginglocationonphoto.export.ProjectReport(context).build(
                    com.geotagcamera.geotagginglocationonphoto.export.ProjectReport.Input(
                        title = title, subtitle = "Site photo report", organisation = organisation, photos = photos
                    ),
                    file
                ) { done, total -> _export.value = ExportState.Working("Building report", done, total) }
                ExportState.Ready(file, "application/pdf", "$title (PDF report)")
            }.getOrElse { e ->
                if (e is kotlinx.coroutines.CancellationException) throw e
                if (e is OutOfMemoryError) ExportState.Failed("Not enough memory for this report. Try fewer photos.")
                else ExportState.Failed("Couldn't build the report. Check free storage and try again.")
            }
        }
    }

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()
    fun messageShown() { _message.value = null }

    /** Adds picked GeoTag photos to the list, into the filtered project if one is shown. */
    fun importPhotos(uris: List<android.net.Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launchSafely(tag = "Gallery") {
            val project = (_filter.value as? GalleryFilter.Project)?.id
            val result = withContext(Dispatchers.IO) {
                runCatching { com.geotagcamera.geotagginglocationonphoto.data.PhotoImporter(getApplication()).import(uris, project) }.getOrNull()
            }
            _message.value = result?.summary() ?: "Couldn't import those photos."
        }
    }

    fun moveToProject(ids: Collection<Long>, projectId: Long?) {
        viewModelScope.launchSafely(tag = "Gallery") { photoDao.moveToProject(ids.toList(), projectId) }
    }

    /** Creates a project and moves [ids] into it. Returns an error message or null. */
    suspend fun createProjectAndMove(name: String, ids: Collection<Long>): String? {
        val clean = name.trim().take(80)
        if (clean.isEmpty()) return "Give the project a name."
        if (projectDao.countWithName(clean) > 0) return "A project with that name already exists."
        val id = projectDao.insert(com.geotagcamera.geotagginglocationonphoto.data.ProjectEntity(name = clean, createdAtEpochMs = System.currentTimeMillis()))
        photoDao.moveToProject(ids.toList(), id)
        return null
    }

    fun renameProject(id: Long, name: String) {
        val clean = name.trim().take(80)
        if (clean.isNotEmpty()) viewModelScope.launchSafely(tag = "Gallery") { projectDao.rename(id, clean) }
    }

    fun setArchived(id: Long, archived: Boolean) { viewModelScope.launchSafely(tag = "Gallery") { projectDao.setArchived(id, archived) } }

    fun deleteProject(id: Long) {
        viewModelScope.launchSafely(tag = "Gallery") {
            projectDao.delete(id)
            if ((_filter.value as? GalleryFilter.Project)?.id == id) setFilter(GalleryFilter.All)
        }
    }

    /** Null until the first database emission, so the screen can tell "loading" from "empty". */
    val photos: StateFlow<List<PhotoEntity>?> = photoDao.observeAll()
        .safeStateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** [photos] narrowed to the current filter. */
    val visiblePhotos: StateFlow<List<PhotoEntity>?> = kotlinx.coroutines.flow.combine(photos, _filter) { list, f ->
        list?.filter { p ->
            when (f) {
                GalleryFilter.All -> true
                GalleryFilter.Unfiled -> p.projectId == null
                is GalleryFilter.Project -> p.projectId == f.id
            }
        }
    }.safeStateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val cacheDao = AppDatabase.get(application).verificationCacheDao()

    private val _tileStatus = MutableStateFlow<Map<Long, TileStatus>>(emptyMap())
    val tileStatus: StateFlow<Map<Long, TileStatus>> = _tileStatus.asStateFlow()

    /** A system "allow deleting these photos" prompt the screen must launch. */
    private val _deleteConsent = MutableStateFlow<IntentSender?>(null)
    val deleteConsent: StateFlow<IntentSender?> = _deleteConsent.asStateFlow()

    /** In the saved state: the consent prompt can outlive this process. */
    private var idsAwaitingConsent: List<Long>
        get() = savedState.get<LongArray>(KEY_AWAITING)?.toList().orEmpty()
        set(value) { savedState[KEY_AWAITING] = value.toLongArray() }

    /** Photos checked against their file this session, by cache hit or a fresh verify. */
    private val checked: MutableSet<Long> = java.util.Collections.newSetFromMap(java.util.concurrent.ConcurrentHashMap())
    private val visibleIds = MutableStateFlow<List<Long>>(emptyList())
    /** Verification results waiting to be published; a null status drops the tile's badge. */
    private val results = Channel<Pair<Long, TileStatus?>>(Channel.UNLIMITED)
    /** Two files read at once: enough to keep up with scrolling without starving thumbnails of I/O. */
    private val verifyPermits = Semaphore(2)

    /** The screen reports which photo tiles are on screen; only those and their neighbours get verified. */
    fun onTilesVisible(ids: List<Long>) { visibleIds.value = ids }

    @OptIn(kotlinx.coroutines.FlowPreview::class)
    private fun startVerification() {
        // Last known statuses first, in one update, so badges show without touching a file.
        viewModelScope.launchSafely(tag = "Gallery") {
            cacheDao.pruneOrphans()
            val cached = cacheDao.getAll().mapNotNull { row ->
                runCatching { TileStatus.valueOf(row.status) }.getOrNull()?.let { row.photoId to it }
            }.toMap()
            _tileStatus.update { cached + it } // anything already verified this session wins
        }
        // One map update per ~250 ms, not per photo: every update recomposes the visible tiles.
        viewModelScope.launchSafely(tag = "Gallery") {
            while (true) {
                val batch = mutableListOf(results.receive())
                delay(PUBLISH_INTERVAL_MS)
                while (true) batch += results.tryReceive().getOrNull() ?: break
                _tileStatus.update { current ->
                    current.toMutableMap().apply {
                        batch.forEach { (id, status) -> if (status == null) remove(id) else put(id, status) }
                    }
                }
            }
        }
        // A fling settles before anything is read; a new screenful drops the old queue.
        viewModelScope.launchSafely(tag = "Gallery") {
            visibleIds.debounce(150).collectLatest { ids -> checkAround(ids) }
        }
    }

    private suspend fun checkAround(ids: List<Long>) {
        val list = visiblePhotos.value ?: return
        val onScreen = ids.toSet()
        val positions = list.indices.filter { list[it].id in onScreen }
        if (positions.isEmpty()) return
        val lo = (positions.first() - LOOK_AROUND).coerceAtLeast(0)
        val hi = (positions.last() + LOOK_AROUND).coerceAtMost(list.lastIndex)
        // On-screen tiles first, then the ones a short scroll away.
        val targets = (positions.map { list[it] } + list.subList(lo, hi + 1))
            .distinctBy { it.id }
            .filter { it.id !in checked }
        if (targets.isEmpty()) return
        coroutineScope {
            targets.forEach { photo -> launch { verifyPermits.withPermit { check(photo) } } }
        }
    }

    /**
     * Verifies one photo unless its file still matches the cached fingerprint.
     * Not cancellable once started: a half-done read would just be repeated.
     */
    private suspend fun check(photo: PhotoEntity) = withContext(NonCancellable + Dispatchers.IO) {
        if (photo.id in checked) return@withContext
        val context = getApplication<Application>()
        val uri = Uri.parse(photo.filePath)
        val probe = PhotoFileProbe.probe(context, uri)
        if (probe == FileProbe.Missing) {
            // Deleted from the system gallery: drop the stale index row.
            checked += photo.id
            photoDao.deleteByIds(listOf(photo.id))
            cacheDao.deleteByIds(listOf(photo.id))
            results.send(photo.id to null)
            return@withContext
        }
        // Without a modification time a same-size edit would look unchanged, so no cache hit then.
        val stamp = (probe as? FileProbe.Present)?.takeIf { it.lastModified >= 0 }
        val cached = stamp?.let { cacheDao.get(photo.id) }
        if (stamp != null && cached != null && cached.fileSize == stamp.size && cached.lastModified == stamp.lastModified) {
            val status = runCatching { TileStatus.valueOf(cached.status) }.getOrNull()
            if (status != null) {
                checked += photo.id
                results.send(photo.id to status)
                return@withContext
            }
        }
        val outcome = PhotoVerification.verifyUri(context, uri)
        val status = when (outcome) {
            is VerificationOutcome.Untampered -> TileStatus.VERIFIED
            is VerificationOutcome.Edited -> TileStatus.TAMPERED
            is VerificationOutcome.MetadataUnavailable -> TileStatus.UNKNOWN
            is VerificationOutcome.NoProof -> TileStatus.UNSIGNED
            is VerificationOutcome.Unreadable -> TileStatus.UNKNOWN
        }
        checked += photo.id
        // An unreadable file may be a transient error; don't remember it.
        if (stamp != null && outcome !is VerificationOutcome.Unreadable) {
            cacheDao.upsert(listOf(VerificationCacheEntity(photo.id, stamp.size, stamp.lastModified, status.name, System.currentTimeMillis())))
        }
        results.send(photo.id to status)
    }

    init { startVerification() }

    /** Deletes the photos from the device gallery and the index. May ask for consent first. */
    fun delete(photos: List<PhotoEntity>) {
        if (photos.isEmpty()) return
        viewModelScope.launchSafely(tag = "Gallery") {
            val byUri = photos.associateBy { it.filePath }
            val outcome = withContext(Dispatchers.IO) {
                MediaStoreImageSaver.delete(getApplication(), photos.map { Uri.parse(it.filePath) })
            }
            // Only rows whose file is really gone; the rest wait for consent or stay.
            val deletedIds = outcome.deleted.mapNotNull { byUri[it.toString()]?.id }
            if (deletedIds.isNotEmpty()) {
                photoDao.deleteByIds(deletedIds)
                cacheDao.deleteByIds(deletedIds)
            }
            _tileStatus.update { it - deletedIds.toSet() }
            if (outcome.failed.isNotEmpty()) {
                val n = outcome.failed.size
                _message.value = if (n == 1) "Couldn't delete 1 photo. It may be in use or on removable storage."
                else "Couldn't delete $n photos. They may be in use or on removable storage."
            }
            if (outcome.consent != null) {
                idsAwaitingConsent = outcome.awaitingConsent.mapNotNull { byUri[it.toString()]?.id }
                _deleteConsent.value = outcome.consent
            }
        }
    }

    /** The screen is launching the prompt: clear it so a recreated screen doesn't launch it again. */
    fun onDeleteConsentLaunched() { _deleteConsent.value = null }

    /** Called with the outcome of the system consent prompt. */
    fun onDeleteConsentResult(granted: Boolean) {
        _deleteConsent.value = null
        val ids = idsAwaitingConsent
        idsAwaitingConsent = emptyList()
        if (granted && ids.isNotEmpty()) viewModelScope.launchSafely(tag = "Gallery") {
            photoDao.deleteByIds(ids)
            cacheDao.deleteByIds(ids)
            _tileStatus.update { it - ids.toSet() }
        }
    }

    private companion object {
        const val KEY_FILTER = "gallery_filter"
        const val KEY_AWAITING = "gallery_ids_awaiting_consent"
        const val PUBLISH_INTERVAL_MS = 250L
        /** Tiles either side of the visible range verified ahead of a scroll (about two screens of a 3-4 column grid). */
        const val LOOK_AROUND = 24

        fun GalleryFilter.toSaved(): String = when (this) {
            GalleryFilter.All -> "all"
            GalleryFilter.Unfiled -> "unfiled"
            is GalleryFilter.Project -> "p:$id"
        }

        fun filterFromSaved(saved: String?): GalleryFilter = when {
            saved == "unfiled" -> GalleryFilter.Unfiled
            saved?.startsWith("p:") == true -> saved.removePrefix("p:").toLongOrNull()?.let { GalleryFilter.Project(it) } ?: GalleryFilter.All
            else -> GalleryFilter.All
        }
    }
}
