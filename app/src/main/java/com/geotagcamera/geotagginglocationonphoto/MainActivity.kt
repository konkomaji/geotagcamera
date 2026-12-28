package com.geotagcamera.geotagginglocationonphoto

import android.content.ContentResolver
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.geotagcamera.geotagginglocationonphoto.data.AppTheme
import com.geotagcamera.geotagginglocationonphoto.data.CapturePreferences
import com.geotagcamera.geotagginglocationonphoto.ui.common.LocalPowerSaving
import com.geotagcamera.geotagginglocationonphoto.util.PowerState
import com.geotagcamera.geotagginglocationonphoto.util.powerState
import com.geotagcamera.geotagginglocationonphoto.ui.nav.GeoTagCameraApp
import com.geotagcamera.geotagginglocationonphoto.ui.theme.GeoTagCameraTheme
import com.geotagcamera.geotagginglocationonphoto.widget.QuickPage

class MainActivity : ComponentActivity() {

    // Held above the nav graph so a "verify this photo" share can be consumed exactly once.
    private var shareUri by mutableStateOf<String?>(null)
    private var openThread by mutableStateOf<String?>(null)
    private var openPage by mutableStateOf<QuickPage?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        // Every screen draws behind the system bars and pads itself by their
        // insets (required from targetSdk 35 anyway). Transparent bars; each
        // theme picks light or dark bar icons for its own background.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        // With the three buttons Android puts a light shade behind them, so page text never runs into them.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) window.isNavigationBarContrastEnforced = true
        super.onCreate(savedInstanceState)
        // Only on a fresh launch: after rotation the activity is recreated with
        // the same intent, and re-reading it would push Verify a second time.
        if (savedInstanceState == null) {
            shareUri = extractSharedImageUri(intent)
            openThread = extractThread(intent)
            openPage = extractPage(intent)
        } else {
            // Not opened yet when the phone was turned (during the first-run pages).
            shareUri = savedInstanceState.getString("shareUri")
            openThread = savedInstanceState.getString("openThread")
        }
        setContent {
            val theme by remember { CapturePreferences(applicationContext).theme }.collectAsStateWithLifecycle(AppTheme.PHONE)
            val power by remember { powerState(applicationContext) }.collectAsStateWithLifecycle(PowerState())
            // The battery saver makes every page dark, like Android's own one does on many phones.
            val dark = power.saving || theme == AppTheme.NIGHT || (theme == AppTheme.PHONE && isSystemInDarkTheme())
            CompositionLocalProvider(LocalPowerSaving provides power.saving) { GeoTagCameraTheme(darkTheme = dark) {
                GeoTagCameraApp(
                    shareUri = shareUri,
                    onShareConsumed = { shareUri = null },
                    openThread = openThread,
                    onThreadConsumed = { openThread = null },
                    openPage = openPage,
                    onPageConsumed = { openPage = null },
                    darkPages = dark
                )
            } }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString("shareUri", shareUri)
        outState.putString("openThread", openThread)
    }

    /** Volume and camera keys act as the shutter while the camera screen is in front (ui/capture/HardwareShutter.kt). */
    override fun onKeyDown(keyCode: Int, event: android.view.KeyEvent): Boolean {
        if (isShutterKey(keyCode)) {
            val handler = com.geotagcamera.geotagginglocationonphoto.ui.capture.HardwareShutter.handler
            if (handler != null) {
                // Holding the key must not fire a burst; repeats of a key we used are swallowed.
                if (event.repeatCount > 0 && shutterKeyDown == keyCode) return true
                if (event.repeatCount == 0 && handler()) { shutterKeyDown = keyCode; return true }
            }
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onKeyUp(keyCode: Int, event: android.view.KeyEvent): Boolean {
        if (shutterKeyDown == keyCode) {
            shutterKeyDown = null
            return true
        }
        return super.onKeyUp(keyCode, event)
    }

    private var shutterKeyDown: Int? = null

    private fun isShutterKey(keyCode: Int) = keyCode == android.view.KeyEvent.KEYCODE_VOLUME_UP ||
        keyCode == android.view.KeyEvent.KEYCODE_VOLUME_DOWN || keyCode == android.view.KeyEvent.KEYCODE_CAMERA

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        shareUri = extractSharedImageUri(intent)
        extractThread(intent)?.let { openThread = it }
        extractPage(intent)?.let { openPage = it }
    }

    /** Report id from our own notification; checked so another app can't inject a route. */
    private fun extractThread(intent: Intent?): String? =
        intent?.getStringExtra(com.geotagcamera.geotagginglocationonphoto.support.ReplyCheckWorker.EXTRA_THREAD)
            ?.takeIf { it.matches(Regex("""\d{8}-\d{6}-[0-9a-f]{6}""")) }

    /** From the app-icon shortcuts and the widget. Anything else is ignored. */
    private fun extractPage(intent: Intent?): QuickPage? =
        intent?.getStringExtra(EXTRA_PAGE)?.let { name -> QuickPage.entries.firstOrNull { it.name == name } }

    companion object {
        const val EXTRA_PAGE = "page"
    }

    private fun extractSharedImageUri(intent: Intent?): String? {
        if (intent?.action != Intent.ACTION_SEND) return null
        if (intent.type?.startsWith("image/") != true) return null
        val uri: Uri? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(Intent.EXTRA_STREAM)
        }
        // Only content:// from another app. A file:// path or a Uri pointing at
        // this app's own provider would be read with this app's privileges.
        if (uri == null || uri.scheme != ContentResolver.SCHEME_CONTENT) return null
        if (uri.authority?.startsWith(packageName) == true) return null
        return uri.toString()
    }
}
