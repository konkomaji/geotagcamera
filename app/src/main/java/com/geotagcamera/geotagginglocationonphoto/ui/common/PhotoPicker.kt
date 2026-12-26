package com.geotagcamera.geotagginglocationonphoto.ui.common

import android.content.ActivityNotFoundException
import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import com.geotagcamera.geotagginglocationonphoto.i18n.tr
import com.geotagcamera.geotagginglocationonphoto.support.AppLog

/**
 * Opens a system picker. False when the phone has none: some phones ship with
 * the file picker removed or disabled, and Android then throws from launch()
 * (crash reports of 2026-12-25). Every file, folder and photo picker goes
 * through here, never through launch() directly.
 */
fun <I> ActivityResultLauncher<I>.tryLaunch(input: I): Boolean = try {
    launch(input)
    true
} catch (e: ActivityNotFoundException) {
    AppLog.w("Picker", "no app on this phone opens this picker", e)
    false
} catch (e: SecurityException) {
    AppLog.w("Picker", "the phone's picker refused to open", e)
    false
}

fun tellNoPicker(context: Context) {
    Toast.makeText(context, tr("This phone has no file picker. Turn on the Files app in the phone's settings, then try again."), Toast.LENGTH_LONG).show()
}

/**
 * Picks a photo to check. The document picker comes first, not the photo
 * picker: the photo picker always strips GPS, so a signed location could never
 * be checked. Neither needs a storage permission.
 */
@Composable
fun rememberVerifyPicker(onPicked: (Uri) -> Unit): () -> Unit {
    val context = LocalContext.current
    val docs = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let(onPicked) }
    val content = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri -> uri?.let(onPicked) }
    return { if (!docs.tryLaunch(arrayOf("image/*")) && !content.tryLaunch("image/*")) tellNoPicker(context) }
}

/** Picks any image, for example the organisation logo. */
@Composable
fun rememberPhotoPicker(onPicked: (Uri) -> Unit): () -> Unit {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri -> uri?.let(onPicked) }
    return { if (!launcher.tryLaunch("image/*")) tellNoPicker(context) }
}
