package com.geotagcamera.geotagginglocationonphoto.ui.legal

import com.geotagcamera.geotagginglocationonphoto.util.launchSafely
import android.app.Application
import androidx.lifecycle.AndroidViewModel
import com.geotagcamera.geotagginglocationonphoto.GeoTagCameraApp
import com.geotagcamera.geotagginglocationonphoto.analytics.Analytics
import com.geotagcamera.geotagginglocationonphoto.data.AppDatabase
import com.geotagcamera.geotagginglocationonphoto.data.CapturePreferences
import com.geotagcamera.geotagginglocationonphoto.location.map.OfflineMaps
import com.geotagcamera.geotagginglocationonphoto.stamp.StampPreferences
import com.geotagcamera.geotagginglocationonphoto.storage.MediaStoreImageSaver
import com.geotagcamera.geotagginglocationonphoto.support.AppLog
import com.geotagcamera.geotagginglocationonphoto.support.CrashCatcher
import com.geotagcamera.geotagginglocationonphoto.support.ReportThreads
import com.geotagcamera.geotagginglocationonphoto.ui.onboarding.OnboardingPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class AboutLegalViewModel(application: Application) : AndroidViewModel(application) {
    private val db = AppDatabase.get(application)
    private val stampPreferences = StampPreferences(application)
    private val capturePreferences = CapturePreferences(application)
    private val onboardingPreferences = OnboardingPreferences(application)

    /**
     * Clears the app's own data: the capture index and projects, geocode cache,
     * every cached file (map tiles, half-saved captures), saved offline map
     * areas, org logo, every preference (stamp, capture incl. the copy folder
     * and its access grant, profile/onboarding), report conversations, the app
     * log and the analytics choice. Deliberately does NOT touch the saved
     * photos themselves (nor copies already written to the copy folder): those
     * live in the user's gallery and are theirs to keep or delete. The UI says so.
     *
     * [onDone] gets true when everything went, false when some part failed
     * (the rest is still cleared).
     */
    fun deleteAllData(onDone: (Boolean) -> Unit) {
        // Not this screen's own scope: leaving the page must not stop the delete halfway.
        getApplication<GeoTagCameraApp>().appScope.launchSafely(tag = "AboutLegal", onError = { onDone(false) }) {
            val context = getApplication<Application>()
            var ok = true
            withContext(Dispatchers.IO) {
                // Photos index, geocode cache and projects in one go.
                runCatching { db.clearAllTables() }.onFailure { ok = false; AppLog.w("AboutLegal", "clearAllTables failed", it) }
                runCatching { File(context.filesDir, "org_logo.png").delete() }
                runCatching { File(context.filesDir, "org_logo").deleteRecursively() }
                // Everything in cache: map tiles plus any capture_*.jpg a killed
                // process left behind mid-save (those hold unstamped photos).
                runCatching { context.cacheDir.listFiles()?.forEach { it.deleteRecursively() } }
                // The copy folder's grant would otherwise outlive the setting that used it.
                runCatching {
                    context.contentResolver.persistedUriPermissions.forEach { p ->
                        context.contentResolver.releasePersistableUriPermission(
                            p.uri,
                            (if (p.isReadPermission) android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION else 0) or
                                (if (p.isWritePermission) android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION else 0)
                        )
                    }
                }
                runCatching { MediaStoreImageSaver.forgetCopies(context); MediaStoreImageSaver.forgetCleanCopies(context) }
                runCatching { ReportThreads.clearAll(context) }.onFailure { ok = false }
                runCatching { CrashCatcher.clear(context) }
                runCatching { AppLog.clear() }
            }
            capturePreferences.clearAll()
            stampPreferences.clearAll()
            onboardingPreferences.clearAll()
            runCatching { com.geotagcamera.geotagginglocationonphoto.i18n.LangStore.removeAll(context) }.onFailure { ok = false }
            if (!runCatching { OfflineMaps.deleteAll(context) }.getOrDefault(false)) ok = false
            if (Analytics.isAvailable) {
                // Collection off now; dropping the stored choice makes the next launch ask again.
                Analytics.setConsent(context, usage = false, demographics = false)
                withContext(Dispatchers.IO) { context.getSharedPreferences("analytics_consent", android.content.Context.MODE_PRIVATE).edit().clear().commit() }
            }
            onDone(ok)
        }
    }
}
