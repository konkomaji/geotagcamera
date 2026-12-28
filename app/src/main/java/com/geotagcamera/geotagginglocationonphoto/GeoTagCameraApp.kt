package com.geotagcamera.geotagginglocationonphoto

import android.app.Application
import com.geotagcamera.geotagginglocationonphoto.i18n.LangStore
import com.geotagcamera.geotagginglocationonphoto.location.map.OfflineMaps
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class GeoTagCameraApp : Application() {

    /** Lives as long as the process; for work that must outlast any one screen. */
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onCreate() {
        super.onCreate()
        com.geotagcamera.geotagginglocationonphoto.support.AppLog.init(this)
        // Before anything that shows text: screens, notification channels, crash offers.
        LangStore.init(this)
        if (LangStore.needsRefresh(this)) {
            appScope.launch { runCatching { LangStore.refresh(this@GeoTagCameraApp) } }
        }
        // Google Play build only, and only after consent; a no-op in the foss build.
        com.geotagcamera.geotagginglocationonphoto.analytics.Analytics.init(this)
        com.geotagcamera.geotagginglocationonphoto.support.CrashCatcher.install(this)
        // Native crashes and freezes from the last run (Android 11+), kept for the crash offer.
        appScope.launch(Dispatchers.IO) { runCatching { com.geotagcamera.geotagginglocationonphoto.support.CrashCatcher.collectSystemExits(this@GeoTagCameraApp) } }
        // A shot is held in cache only until it is saved; one left by a killed process
        // still has GPS in it and is never coming back, so remove it.
        appScope.launch(Dispatchers.IO) {
            runCatching {
                com.geotagcamera.geotagginglocationonphoto.support.ReportAttachments.clear(this@GeoTagCameraApp)
                val cutoff = System.currentTimeMillis() - 60 * 60 * 1000L
                cacheDir.listFiles { f -> f.name.startsWith("capture_") && f.lastModified() < cutoff }?.forEach { it.delete() }
            }
        }
        appScope.launch(Dispatchers.IO) { runCatching { com.geotagcamera.geotagginglocationonphoto.widget.setQuickShortcuts(this@GeoTagCameraApp) } }
        // Answers to the user's own reports: keep the background check scheduled while a
        // conversation is open, and look once now that the app is open.
        appScope.launch(Dispatchers.IO) {
            runCatching {
                com.geotagcamera.geotagginglocationonphoto.support.ReplyCheckWorker.createChannel(this@GeoTagCameraApp)
                com.geotagcamera.geotagginglocationonphoto.support.ReplyCheckWorker.sync(this@GeoTagCameraApp)
                com.geotagcamera.geotagginglocationonphoto.support.ReplyCheckWorker.checkSoon(this@GeoTagCameraApp)
            }
        }
        // Picks up offline map downloads that were cut off when the app last closed. Delayed: it
        // loads the native map library on the main thread, which must not hold up the first screen.
        appScope.launch {
            delay(MAP_START_DELAY_MS)
            if (OfflineMaps.hasDatabase(this@GeoTagCameraApp)) runCatching { OfflineMaps.load(this@GeoTagCameraApp) }
        }
    }

    private companion object {
        const val MAP_START_DELAY_MS = 5_000L
    }
}
