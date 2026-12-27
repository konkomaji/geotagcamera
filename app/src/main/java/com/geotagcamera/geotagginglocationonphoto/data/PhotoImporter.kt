package com.geotagcamera.geotagginglocationonphoto.data

import com.geotagcamera.geotagginglocationonphoto.i18n.tr
import com.geotagcamera.geotagginglocationonphoto.i18n.trn
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import com.geotagcamera.geotagginglocationonphoto.exif.ProofReader
import com.geotagcamera.geotagginglocationonphoto.security.OriginalBytes
import java.io.ByteArrayInputStream
import java.time.OffsetDateTime

/**
 * Re-adds GeoTag Camera photos to the in-app list: after a reinstall (the
 * 1.4.0 move to the permanent signing key needs one), on a new phone, or for
 * photos a colleague sent. Files without a GeoTag proof come back in
 * [Result.foreign]; [ExistingPhotoStamper] can make stamped copies of those.
 */
class PhotoImporter(private val context: Context) {

    data class Result(val added: Int, val alreadyThere: Int, val noProof: Int, val unreadable: Int, val overLimit: Int = 0, val foreign: List<Uri> = emptyList()) {
        fun summary(): String = buildList {
            add(trn(added, "{0} photo added", "{0} photos added"))
            if (alreadyThere > 0) add(tr("{0} already in the list", alreadyThere))
            if (noProof > 0) add(tr("{0} not from GeoTag Camera", noProof))
            if (unreadable > 0) add(tr("{0} couldn't be read", unreadable))
            if (overLimit > 0) add(tr("{0} not added: Android lets the app keep access to {1} imported files", overLimit, MAX_GRANTS))
        }.joinToString(", ")
    }

    suspend fun import(uris: List<Uri>, projectId: Long?): Result {
        val dao = AppDatabase.get(context).photoDao()
        var added = 0; var dup = 0; var noProof = 0; var bad = 0
        val foreign = mutableListOf<Uri>()
        val resolver = context.contentResolver
        for ((i, uri) in uris.withIndex()) {
            // Past Android's limit it silently drops the oldest access: earlier imports, or the copy folder.
            if (resolver.persistedUriPermissions.size >= MAX_GRANTS) return Result(added, dup, noProof, bad, overLimit = uris.size - i, foreign = foreign)
            val bytes = OriginalBytes.read(context, uri)
            if (bytes == null) { bad++; continue }
            val payload = ProofReader.read(bytes)
            if (payload == null) { foreign += uri; continue }
            if (dao.countBySha(payload.sha256Hex) > 0) { dup++; continue }

            val exif = runCatching { ExifInterface(ByteArrayInputStream(bytes)) }.getOrNull()
            val latLong = exif?.latLong
            val claims = payload.claims
            val lat = claims?.latitude ?: latLong?.getOrNull(0)
            val lon = claims?.longitude ?: latLong?.getOrNull(1)
            if (lat == null || lon == null || lat !in -90.0..90.0 || lon !in -180.0..180.0) { noProof++; continue }
            val time = claims?.epochMs
                ?: runCatching { OffsetDateTime.parse(payload.timestampIso).toInstant().toEpochMilli() }.getOrNull()
                ?: System.currentTimeMillis()

            // Keep read access across restarts. Only for photos that are added: the grants are limited.
            runCatching { resolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            dao.insert(
                PhotoEntity(
                    filePath = uri.toString(),
                    capturedAtEpochMs = time,
                    latitude = lat,
                    longitude = lon,
                    altitudeMeters = exif?.getAltitude(Double.NaN)?.takeIf { !it.isNaN() },
                    accuracyMeters = exif?.getAttributeDouble(ExifInterface.TAG_GPS_H_POSITIONING_ERROR, Double.NaN)?.takeIf { !it.isNaN() }?.toFloat(),
                    bearingDegrees = exif?.getAttributeDouble(ExifInterface.TAG_GPS_IMG_DIRECTION, Double.NaN)?.takeIf { !it.isNaN() }?.toFloat(),
                    address = null,
                    addressFromCache = false,
                    orgLabel = null,
                    sha256Hash = payload.sha256Hex,
                    signatureBase64 = payload.signatureBase64,
                    signingKeyAlias = "imported",
                    fieldWorkerSignature = false,
                    projectId = projectId
                )
            )
            added++
        }
        return Result(added, dup, noProof, bad, foreign = foreign)
    }

    private companion object {
        /** Android keeps 128 file grants per app on version 10 and 512 from 11; a few stay free for the copy folder. */
        val MAX_GRANTS = if (android.os.Build.VERSION.SDK_INT >= 30) 500 else 120
    }
}
