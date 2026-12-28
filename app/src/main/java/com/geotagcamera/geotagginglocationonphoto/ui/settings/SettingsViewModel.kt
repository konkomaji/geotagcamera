package com.geotagcamera.geotagginglocationonphoto.ui.settings

import com.geotagcamera.geotagginglocationonphoto.i18n.tr
import com.geotagcamera.geotagginglocationonphoto.util.launchSafely
import com.geotagcamera.geotagginglocationonphoto.util.safeStateIn
import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.geotagcamera.geotagginglocationonphoto.data.AppTheme
import com.geotagcamera.geotagginglocationonphoto.data.BatterySaver
import com.geotagcamera.geotagginglocationonphoto.stamp.StampFields
import com.geotagcamera.geotagginglocationonphoto.stamp.StampPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import com.geotagcamera.geotagginglocationonphoto.profile.UserProfile
import com.geotagcamera.geotagginglocationonphoto.ui.onboarding.OnboardingPreferences
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow
import com.geotagcamera.geotagginglocationonphoto.storage.MediaStoreImageSaver
import com.geotagcamera.geotagginglocationonphoto.support.AppLog

class SettingsViewModel(application: Application) : AndroidViewModel(application) {
    private val stampPreferences = StampPreferences(application)
    private val onboardingPreferences = OnboardingPreferences(application)

    /** People who onboarded before profiles existed are treated as Field. */
    val profile: StateFlow<UserProfile> = onboardingPreferences.profile
        .map { it ?: UserProfile.FIELD }
        .safeStateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UserProfile.FIELD)

    /** Switching profile also applies its recommended stamp defaults (the screen confirms first). */
    /** What a profile switch replaced, so Undo can put it back. */
    private var beforeSwitch: Pair<UserProfile, StampFields>? = null

    fun setProfile(profile: UserProfile) {
        val previous = this.profile.value
        viewModelScope.launchSafely(tag = "Settings") {
            stampPreferences.edit { current ->
                beforeSwitch = previous to current
                profile.applyDefaults(current)
            }
            onboardingPreferences.setProfile(profile)
        }
    }

    /**
     * Undoes the last profile switch: the profile and only the fields a profile sets.
     * Anything else changed since (organisation name, logo, text) stays.
     */
    fun undoProfileSwitch() {
        val (previous, old) = beforeSwitch ?: return
        beforeSwitch = null
        viewModelScope.launchSafely(tag = "Settings") {
            onboardingPreferences.setProfile(previous)
            stampPreferences.edit {
                it.copy(
                    showAltitude = old.showAltitude,
                    showAccuracy = old.showAccuracy,
                    showBearing = old.showBearing,
                    showWeather = old.showWeather,
                    requireSignature = old.requireSignature,
                    showSignatureField = old.showSignatureField
                )
            }
        }
    }

    val fields: StateFlow<StampFields?> = stampPreferences.fields
        .safeStateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val autoDismissReview: StateFlow<Boolean> = stampPreferences.autoDismissReview
        .safeStateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    /** Applied inside one DataStore transaction against the stored value, never a UI snapshot. */
    fun update(transform: (StampFields) -> StampFields) {
        viewModelScope.launchSafely(tag = "Settings") { stampPreferences.edit(transform) }
    }

    private val capturePreferences = com.geotagcamera.geotagginglocationonphoto.data.CapturePreferences(application)

    /** Folder (for example on an SD card) that every photo is also copied to, or null. */
    val copyFolder: StateFlow<String?> = capturePreferences.copyFolder
        .safeStateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val bestQuality: StateFlow<Boolean> = capturePreferences.bestQuality
        .safeStateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)
    val lowLightBoost: StateFlow<Boolean> = capturePreferences.lowLightBoost
        .safeStateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    val theme: StateFlow<AppTheme> = capturePreferences.theme
        .safeStateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppTheme.PHONE)
    val cleanCopy: StateFlow<Boolean> = capturePreferences.cleanCopy
        .safeStateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    val batterySaver: StateFlow<BatterySaver> = capturePreferences.batterySaver
        .safeStateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), BatterySaver.AUTO)

    fun setBatterySaver(mode: BatterySaver) {
        viewModelScope.launchSafely(tag = "Settings") { capturePreferences.setBatterySaver(mode) }
    }

    fun setTheme(theme: AppTheme) {
        viewModelScope.launchSafely(tag = "Settings") { capturePreferences.setTheme(theme) }
    }

    fun setCleanCopy(on: Boolean) {
        viewModelScope.launchSafely(tag = "Settings") { capturePreferences.setCleanCopy(on) }
    }

    fun setBestQuality(on: Boolean) {
        viewModelScope.launchSafely(tag = "Settings") { capturePreferences.setBestQuality(on) }
    }

    fun setLowLightBoost(on: Boolean) {
        viewModelScope.launchSafely(tag = "Settings") { capturePreferences.setLowLightBoost(on) }
    }

    /** One-shot messages for the Settings snackbar (a failed folder grant, an unreadable logo). */
    private val _messages = Channel<String>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    fun setCopyFolder(uri: Uri?) {
        viewModelScope.launchSafely(tag = "Settings") {
            val context = getApplication<Application>()
            val resolver = context.contentResolver
            val flags = android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            val old = copyFolder.value
            if (uri != null) {
                // Without a persistable grant, copies would silently fail after the next restart:
                // keep the previous setting and say so instead of saving a folder we can't write to.
                val taken = runCatching { resolver.takePersistableUriPermission(uri, flags) }
                    .onFailure { AppLog.w("Settings", "takePersistableUriPermission failed", it) }
                    .isSuccess
                if (!taken) {
                    _messages.send(tr("Couldn't get lasting access to that folder. Pick another folder."))
                    return@launchSafely
                }
            }
            capturePreferences.setCopyFolder(uri?.toString())
            // Release the old folder's grant only once the new choice is saved.
            if (old != null && old != uri?.toString()) {
                runCatching { resolver.releasePersistableUriPermission(Uri.parse(old), flags) }
            }
            if (uri == null) runCatching { MediaStoreImageSaver.forgetCopies(context) }
        }
    }

    fun setAutoDismissReview(enabled: Boolean) {
        viewModelScope.launchSafely(tag = "Settings") { stampPreferences.setAutoDismissReview(enabled) }
    }

    /**
     * Copies the picked image into app storage, downscaled to at most
     * [MAX_LOGO_PX] on its long side, and stores that path rather than the
     * picker's transient content:// Uri. The logo is burned into every stamp,
     * so it must survive restarts without a persistable grant, and a 4000 px
     * source would otherwise cost ~64 MB on every decode.
     *
     * Each pick gets a new file name so the capture screen, which caches the
     * decoded logo by path, can never keep burning in the old one.
     */
    fun setOrgLogo(uri: Uri) {
        viewModelScope.launchSafely(tag = "Settings") {
            val context = getApplication<Application>()
            val path = withContext(Dispatchers.IO) {
                val bitmap = decodeDownsampled(uri) ?: return@withContext null
                val dir = File(context.filesDir, LOGO_DIR).apply { mkdirs() }
                val file = File(dir, "org_logo_${System.currentTimeMillis()}.png")
                val ok = runCatching {
                    FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
                }.getOrDefault(false)
                bitmap.recycle()
                if (ok) file.absolutePath else { file.delete(); null }
            } ?: run {
                _messages.send(tr("Couldn't read that image. Pick a PNG or JPEG logo."))
                return@launchSafely
            }
            stampPreferences.edit { it.copy(orgLogoUri = path, showOrgLogo = true) }
            // Old logos go only after the new one is written and saved.
            withContext(Dispatchers.IO) {
                File(context.filesDir, LOGO_DIR).listFiles()?.filter { it.absolutePath != path }?.forEach { it.delete() }
                File(context.filesDir, "org_logo.png").delete()
            }
        }
    }

    fun clearOrgLogo() {
        viewModelScope.launchSafely(tag = "Settings") {
            withContext(Dispatchers.IO) {
                val context = getApplication<Application>()
                File(context.filesDir, LOGO_DIR).deleteRecursively()
                // Pre-1.2 installs kept a single fixed-name file.
                File(context.filesDir, "org_logo.png").delete()
            }
            stampPreferences.clearOrgLogo()
        }
    }

    private fun decodeDownsampled(uri: Uri): Bitmap? {
        val resolver = getApplication<Application>().contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        runCatching { resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) } }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= MAX_LOGO_PX) sample *= 2
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        val decoded = runCatching {
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
        }.getOrNull() ?: return null
        val longSide = maxOf(decoded.width, decoded.height)
        if (longSide <= MAX_LOGO_PX) return decoded
        val scale = MAX_LOGO_PX.toFloat() / longSide
        val scaled = Bitmap.createScaledBitmap(
            decoded, (decoded.width * scale).toInt().coerceAtLeast(1), (decoded.height * scale).toInt().coerceAtLeast(1), true
        )
        if (scaled !== decoded) decoded.recycle()
        return scaled
    }

    private companion object {
        const val MAX_LOGO_PX = 512
        const val LOGO_DIR = "org_logo"
    }
}
