package com.geotagcamera.geotagginglocationonphoto.ui.detail

import com.geotagcamera.geotagginglocationonphoto.util.launchSafely
import android.app.Application
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.geotagcamera.geotagginglocationonphoto.data.AppDatabase
import com.geotagcamera.geotagginglocationonphoto.data.PhotoEntity
import com.geotagcamera.geotagginglocationonphoto.security.PhotoVerification
import com.geotagcamera.geotagginglocationonphoto.security.VerificationOutcome
import com.geotagcamera.geotagginglocationonphoto.storage.MediaStoreImageSaver
import com.geotagcamera.geotagginglocationonphoto.ui.gallery.FileProbe
import com.geotagcamera.geotagginglocationonphoto.ui.gallery.PhotoFileProbe
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream

/**
 * State for one photo's detail. Metadata is read from the file's **live EXIF**
 * at view time, not from PhotoEntity's cached columns — so if a photo was
 * edited after capture, Detail shows the current bytes (and the verification
 * outcome flips to Edited). That's the concrete reason Detail needs no DB
 * schema change: the file, plus its embedded proof, is the source of truth.
 */
data class PhotoDetailState(
    val loading: Boolean = true,
    val photo: PhotoEntity? = null,
    val outcome: VerificationOutcome? = null,
    val exifDateTime: String? = null,
    val exifLat: Double? = null,
    val exifLng: Double? = null,
    /** The index row exists but its file was deleted outside the app. */
    val fileMissing: Boolean = false,
    val projectName: String? = null
)

class PhotoDetailViewModel(
    application: Application,
    private val savedState: SavedStateHandle
) : AndroidViewModel(application) {
    private val db = AppDatabase.get(application)
    private val photoDao = db.photoDao()
    private val _state = MutableStateFlow(PhotoDetailState())
    val state: StateFlow<PhotoDetailState> = _state.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    /** A one-off error for a snackbar. */
    val message: StateFlow<String?> = _message.asStateFlow()
    fun messageShown() { _message.value = null }

    fun load(id: Long) {
        viewModelScope.launchSafely(tag = "PhotoDetail") {
            val photo = photoDao.getById(id)
            if (photo == null) {
                _state.value = PhotoDetailState(loading = false)
                return@launchSafely
            }
            val projectName = photo.projectId?.let { db.projectDao().getById(it)?.name }
            val context = getApplication<Application>()
            val uri = Uri.parse(photo.filePath)
            if (withContext(Dispatchers.IO) { PhotoFileProbe.probe(context, uri) } == FileProbe.Missing) {
                _state.value = PhotoDetailState(loading = false, photo = photo, fileMissing = true, projectName = projectName)
                return@launchSafely
            }
            val read = withContext(Dispatchers.IO) {
                val bytes = runCatching {
                    com.geotagcamera.geotagginglocationonphoto.security.OriginalBytes.read(context, uri)
                }.getOrNull() ?: return@withContext null

                val exif = runCatching { ExifInterface(ByteArrayInputStream(bytes)) }.getOrNull()
                val latLng = exif?.latLong
                val dateTime = exif?.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL)
                    ?: exif?.getAttribute(ExifInterface.TAG_DATETIME)
                DetailRead(
                    outcome = PhotoVerification.verify(bytes),
                    dateTime = dateTime,
                    lat = latLng?.getOrNull(0),
                    lng = latLng?.getOrNull(1)
                )
            }
            _state.value = PhotoDetailState(
                loading = false,
                photo = photo,
                outcome = read?.outcome ?: VerificationOutcome.Unreadable,
                exifDateTime = read?.dateTime,
                exifLat = read?.lat,
                exifLng = read?.lng,
                projectName = projectName
            )
        }
    }

    private val _deleteConsent = MutableStateFlow<android.content.IntentSender?>(null)
    /** A system "allow deleting this photo" prompt the screen must launch. */
    val deleteConsent: StateFlow<android.content.IntentSender?> = _deleteConsent.asStateFlow()

    private val _deleted = MutableStateFlow(false)
    /** True once the photo is gone; the screen navigates back. */
    val deleted: StateFlow<Boolean> = _deleted.asStateFlow()

    /** The photo behind an open consent prompt. Saved: the prompt can outlive this process. */
    private var idAwaitingConsent: Long?
        get() = savedState.get<Long>(KEY_AWAITING)
        set(value) { savedState[KEY_AWAITING] = value }

    fun delete() {
        val photo = _state.value.photo ?: return
        if (_state.value.fileMissing) return removeEntry()
        viewModelScope.launchSafely(tag = "PhotoDetail") {
            val outcome = withContext(Dispatchers.IO) {
                MediaStoreImageSaver.delete(getApplication(), listOf(Uri.parse(photo.filePath)))
            }
            when {
                outcome.deleted.isNotEmpty() -> {
                    photoDao.delete(photo.id)
                    _deleted.value = true
                }
                outcome.consent != null -> {
                    idAwaitingConsent = photo.id
                    _deleteConsent.value = outcome.consent
                }
                // Couldn't delete the file: keep the row so the photo isn't orphaned, and say so.
                else -> _message.value = "Couldn't delete this photo. It may be in use or on removable storage."
            }
        }
    }

    /** Drops the index entry of a photo whose file is already gone. */
    fun removeEntry() {
        val photo = _state.value.photo ?: return
        viewModelScope.launchSafely(tag = "PhotoDetail") {
            photoDao.delete(photo.id)
            _deleted.value = true
        }
    }

    /** The screen is launching the prompt: clear it so a recreated screen doesn't launch it again. */
    fun onDeleteConsentLaunched() { _deleteConsent.value = null }

    fun onDeleteConsentResult(granted: Boolean) {
        _deleteConsent.value = null
        val id = idAwaitingConsent ?: _state.value.photo?.id ?: return
        idAwaitingConsent = null
        if (granted) viewModelScope.launchSafely(tag = "PhotoDetail") {
            photoDao.delete(id)
            _deleted.value = true
        }
    }

    private data class DetailRead(
        val outcome: VerificationOutcome,
        val dateTime: String?,
        val lat: Double?,
        val lng: Double?
    )

    private companion object {
        const val KEY_AWAITING = "detail_id_awaiting_consent"
    }
}
