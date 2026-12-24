package com.geotagcamera.geotagginglocationonphoto.ui.permissions

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.core.content.ContextCompat

/**
 * Everything the capture flow asks for in one system dialog.
 * No storage permission: photos are published via MediaStore (minSdk 29).
 * ACCESS_MEDIA_LOCATION is asked for only when Verify or Import needs it.
 */
val CAPTURE_PERMISSIONS: Array<String>
    get() = buildList {
        add(Manifest.permission.CAMERA)
        add(Manifest.permission.ACCESS_FINE_LOCATION)
        add(Manifest.permission.ACCESS_COARSE_LOCATION)
    }.toTypedArray()

private fun Context.granted(permission: String) =
    ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED

/** The viewfinder only needs the camera. */
fun hasCameraPermission(context: Context): Boolean =
    context.granted(Manifest.permission.CAMERA)

/** Precise or approximate both count: an approximate fix still geotags, just less exactly. */
fun hasLocationPermission(context: Context): Boolean =
    context.granted(Manifest.permission.ACCESS_FINE_LOCATION) ||
        context.granted(Manifest.permission.ACCESS_COARSE_LOCATION)

fun hasCapturePermissions(context: Context): Boolean = hasCameraPermission(context) && hasLocationPermission(context)

/** Opens this app's page in system Settings, the only way back after "Don't ask again". */
fun openAppSettings(context: Context) {
    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(intent) }
}
