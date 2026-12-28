package com.geotagcamera.geotagginglocationonphoto.data

import android.content.Context
import android.graphics.Bitmap
import android.location.Location
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.MediaStore
import androidx.exifinterface.media.ExifInterface
import com.geotagcamera.geotagginglocationonphoto.exif.ExifWriter
import com.geotagcamera.geotagginglocationonphoto.exif.JpegSplice
import com.geotagcamera.geotagginglocationonphoto.i18n.tr
import com.geotagcamera.geotagginglocationonphoto.i18n.trn
import com.geotagcamera.geotagginglocationonphoto.location.AddressParts
import com.geotagcamera.geotagginglocationonphoto.location.GeocoderRepository
import com.geotagcamera.geotagginglocationonphoto.location.CompassHeading
import com.geotagcamera.geotagginglocationonphoto.location.LocationFix
import com.geotagcamera.geotagginglocationonphoto.location.map.MapEngine
import com.geotagcamera.geotagginglocationonphoto.security.OriginalBytes
import com.geotagcamera.geotagginglocationonphoto.security.PhotoIntegrity
import com.geotagcamera.geotagginglocationonphoto.stamp.LogoDecoder
import com.geotagcamera.geotagginglocationonphoto.stamp.StampPreferences
import com.geotagcamera.geotagginglocationonphoto.stamp.StampRenderer
import com.geotagcamera.geotagginglocationonphoto.storage.MediaStoreImageSaver
import com.geotagcamera.geotagginglocationonphoto.support.AppLog
import com.geotagcamera.geotagginglocationonphoto.ui.review.ReviewFilename
import com.geotagcamera.geotagginglocationonphoto.util.loadUprightBitmap
import java.io.ByteArrayInputStream
import java.io.File
import java.security.MessageDigest
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/**
 * Makes a stamped copy of a photo another camera app took, from the place and
 * time in its own EXIF (GitHub #43). The original is never touched. The copy is
 * never signed: this app did not see the photo being taken and can't vouch for it.
 */
class ExistingPhotoStamper(private val context: Context) {

    enum class Outcome { ADDED, ADDED_WITHOUT_FOLDER_COPY, ALREADY_THERE, NO_PLACE_OR_TIME, LOCATION_HIDDEN, FAILED }

    private val db = AppDatabase.get(context)
    private val geocoder = GeocoderRepository(context, db.geoCacheDao())
    private val mapEngine = MapEngine(context)

    private class Place(val fix: LocationFix, val address: AddressParts?, val map: Bitmap?)
    private var lastPlace: Place? = null

    private fun metersBetween(a: LocationFix, b: LocationFix): Float =
        FloatArray(1).also { Location.distanceBetween(a.latitude, a.longitude, b.latitude, b.longitude, it) }[0]

    suspend fun stamp(uri: Uri, projectId: Long?): Outcome = withContext(Dispatchers.IO) {
        val work = File.createTempFile("stamp_existing", ".jpg", context.cacheDir)
        try {
            val bytes = OriginalBytes.read(context, uri) ?: return@withContext Outcome.FAILED
            val source = SOURCE_PREFIX + MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
            if (db.photoDao().countByKeyAlias(source) > 0) return@withContext Outcome.ALREADY_THERE
            val exif = ExifInterface(ByteArrayInputStream(bytes))
            val (fix, takenAt) = placeAndTime(exif) ?: return@withContext (
                if (exif.latLong == null && OriginalBytes.permissionCouldHelp(context, uri)) Outcome.LOCATION_HIDDEN else Outcome.NO_PLACE_OR_TIME
            )
            val from = sourceName(folderOf(uri), exif.getAttribute(ExifInterface.TAG_MAKE), exif.getAttribute(ExifInterface.TAG_MODEL))
                ?: tr("another app")
            work.writeBytes(bytes)
            try {
                stampAndSave(work, fix, takenAt, source, from, projectId, sampleSize = 1)
            } catch (e: OutOfMemoryError) {
                System.gc()
                work.writeBytes(bytes)
                stampAndSave(work, fix, takenAt, source, from, projectId, sampleSize = 2)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: OutOfMemoryError) {
            Outcome.FAILED
        } catch (e: Exception) {
            AppLog.e("Import", "stamping an existing photo failed", e)
            Outcome.FAILED
        } finally {
            work.delete()
        }
    }

    private suspend fun stampAndSave(file: File, fix: LocationFix, takenAt: Long, source: String, from: String, projectId: Long?, sampleSize: Int): Outcome {
        val fields = StampPreferences(context).fields.first()
        // Photos of one site share the address and map: a new map can take many seconds on a slow network.
        val near = lastPlace?.takeIf { metersBetween(it.fix, fix) <= SAME_PLACE_M }
        val address = near?.address ?: runCatching { geocoder.reverseGeocode(fix.latitude, fix.longitude) }.getOrNull()
        val map = if (fields.showMap) near?.map ?: runCatching { mapEngine.thumbnail(fix.latitude, fix.longitude) }.getOrNull() else null
        lastPlace = Place(near?.fix ?: fix, address, map)
        currentCoroutineContext().ensureActive()
        val cameraTags = ExifWriter.readCameraTags(file)
        val image = loadUprightBitmap(file, sampleSize) ?: return Outcome.FAILED
        // No weather (it would be today's) and no capture note: neither belongs to this photo.
        val stamped = StampRenderer.stamp(
            context, image, fix, address, takenAt, fields,
            mapTile = map,
            orgLogo = if (fields.showOrgLogo) fields.orgLogoUri?.let { LogoDecoder.decode(it) } else null,
            importedFrom = from
        )
        if (stamped !== image) image.recycle()
        val encoded = java.io.ByteArrayOutputStream()
        val complete = stamped.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, encoded)
        stamped.recycle()
        if (!complete) return Outcome.FAILED
        val jpeg = JpegSplice.withMetadata(encoded.toByteArray(), File(file.path + ".meta")) {
            ExifWriter.write(it, fix, takenAt, userComment = "Imported from $from. Stamp added by GeoTag Camera; not taken or verified by it.", cameraTags = cameraTags)
        }

        // Cancel must not leave a saved copy that the list doesn't know about.
        return withContext(NonCancellable) {
            // The code keeps a burst apart: Android refuses a name after about 32 numbered copies of it.
            val suffix = "imported_" + source.removePrefix(SOURCE_PREFIX).take(6)
            val name = ReviewFilename.generate(address?.place.takeIf { fields.showPlace }, takenAt, projectId?.let { db.projectDao().nameOf(it) }, suffix)
            val saved = MediaStoreImageSaver.save(context, jpeg, name) ?: return@withContext Outcome.FAILED
            db.photoDao().insert(
                PhotoEntity(
                    filePath = saved.toString(),
                    capturedAtEpochMs = takenAt,
                    latitude = fix.latitude,
                    longitude = fix.longitude,
                    altitudeMeters = fix.altitudeMeters,
                    accuracyMeters = fix.accuracyMeters,
                    bearingDegrees = fix.bearingDegrees,
                    address = address?.addressLine,
                    addressFromCache = address?.fromCache ?: false,
                    orgLabel = fields.orgLabel.ifBlank { null },
                    sha256Hash = PhotoIntegrity.hashOnly(jpeg),
                    signatureBase64 = "",
                    signingKeyAlias = source,
                    fieldWorkerSignature = false,
                    projectId = projectId,
                    placeName = address?.place
                )
            )
            val folder = CapturePreferences(context).copyFolder.first()
            if (folder == null || MediaStoreImageSaver.copyToFolder(context, Uri.parse(folder), jpeg, name, saved)) Outcome.ADDED
            else Outcome.ADDED_WITHOUT_FOLDER_COPY
        }
    }

    /**
     * The folder the photo is in. Camera apps save to a folder with their own name
     * (DCIM/OpenCamera), and Android no longer tells apps which other app made a file.
     */
    private fun folderOf(uri: Uri): String? = runCatching {
        if (uri.authority == "com.android.externalstorage.documents") {
            return@runCatching DocumentsContract.getDocumentId(uri).substringAfter(':').substringBeforeLast('/', "").substringAfterLast('/')
        }
        val media = if (uri.authority == MediaStore.AUTHORITY) uri else MediaStore.getMediaUri(context, uri) ?: return@runCatching null
        context.contentResolver.query(media, arrayOf(MediaStore.MediaColumns.BUCKET_DISPLAY_NAME), null, null, null)
            ?.use { if (it.moveToFirst()) it.getString(0) else null }
    }.getOrNull()

    companion object {
        /** Folders that say nothing about which app took the photo. */
        private val PLAIN_FOLDERS = setOf("", "0", "camera", "dcim", "pictures", "download", "downloads", "documents", "images", "photos")

        /** The camera app's folder, else the phone or camera model from the file, else null. */
        internal fun sourceName(folder: String?, make: String?, model: String?): String? {
            folder?.trim()?.takeIf { it.lowercase() !in PLAIN_FOLDERS && !it.matches(Regex("\\d{3}\\w{5}")) }?.let { return it.take(MAX_SOURCE_CHARS) }
            val maker = make?.trim().orEmpty()
            val phone = model?.trim().orEmpty()
            return (if (phone.startsWith(maker, ignoreCase = true)) phone else "$maker $phone").trim().take(MAX_SOURCE_CHARS).ifEmpty { null }
        }

        private const val MAX_SOURCE_CHARS = 40

        /** In the row's key alias: "not signed, made from this file", which also stops a second copy of one photo. */
        const val SOURCE_PREFIX = "external:"
        private const val JPEG_QUALITY = 95
        private const val SAME_PLACE_M = 20f

        fun summary(outcomes: List<Outcome>): String = buildList {
            fun count(vararg o: Outcome) = outcomes.count { it in o }
            add(trn(count(Outcome.ADDED, Outcome.ADDED_WITHOUT_FOLDER_COPY), "{0} photo stamped", "{0} photos stamped"))
            count(Outcome.ALREADY_THERE).let { if (it > 0) add(tr("{0} already in the list", it)) }
            count(Outcome.NO_PLACE_OR_TIME).let { if (it > 0) add(tr("{0} without a location or date in the file", it)) }
            count(Outcome.LOCATION_HIDDEN).let { if (it > 0) add(tr("{0} skipped: allow access to photos so the app can read their location", it)) }
            count(Outcome.FAILED).let { if (it > 0) add(tr("{0} couldn't be stamped", it)) }
            count(Outcome.ADDED_WITHOUT_FOLDER_COPY).let { if (it > 0) add(tr("{0} not copied to your chosen folder", it)) }
        }.joinToString(", ")

        private fun placeAndTime(exif: ExifInterface): Pair<LocationFix, Long>? {
            val place = exif.latLong ?: return null
            if (!isRealPlace(place[0], place[1])) return null
            val takenAt = takenAtEpochMs(
                exif.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL),
                exif.getAttribute(ExifInterface.TAG_OFFSET_TIME_ORIGINAL),
                exif.getAttribute(ExifInterface.TAG_GPS_DATESTAMP),
                exif.getAttribute(ExifInterface.TAG_GPS_TIMESTAMP),
                ZoneId.systemDefault()
            ) ?: return null
            fun number(tag: String) = exif.getAttributeDouble(tag, Double.NaN).takeIf { it.isFinite() }?.toFloat()
            return LocationFix(
                latitude = place[0],
                longitude = place[1],
                altitudeMeters = exif.getAltitude(Double.NaN).takeIf { it.isFinite() },
                accuracyMeters = number(ExifInterface.TAG_GPS_H_POSITIONING_ERROR),
                bearingDegrees = number(ExifInterface.TAG_GPS_IMG_DIRECTION),
                timestampEpochMs = takenAt
            ).let { fix ->
                // The stamped copy says "true north": a camera that wrote magnetic north is corrected.
                if (exif.getAttribute(ExifInterface.TAG_GPS_IMG_DIRECTION_REF) != ExifInterface.GPS_DIRECTION_MAGNETIC) fix
                else fix.copy(bearingDegrees = fix.bearingDegrees?.let { CompassHeading.toTrueNorth(it, fix) })
            } to takenAt
        }

        /** Some cameras write 0, 0 when they had no location. */
        internal fun isRealPlace(lat: Double, lon: Double): Boolean =
            lat in -90.0..90.0 && lon in -180.0..180.0 && !(lat == 0.0 && lon == 0.0)

        /**
         * When the photo was taken: the camera's own date with its time zone, else in the
         * phone's zone, else the GPS clock (UTC). Never the file's last-changed date.
         */
        internal fun takenAtEpochMs(original: String?, offset: String?, gpsDate: String?, gpsTime: String?, phoneZone: ZoneId): Long? {
            fun parse(text: String) = runCatching { LocalDateTime.parse(text.trim(), EXIF_TIME) }.getOrNull()
            original?.let(::parse)?.let { local ->
                val zone = offset?.let { runCatching { ZoneOffset.of(it.trim()) }.getOrNull() } ?: phoneZone
                return local.atZone(zone).toInstant().toEpochMilli()
            }
            if (gpsDate == null || gpsTime == null) return null
            return parse("$gpsDate $gpsTime")?.toInstant(ZoneOffset.UTC)?.toEpochMilli()
        }

        private val EXIF_TIME = DateTimeFormatter.ofPattern("yyyy:MM:dd HH:mm:ss", java.util.Locale.US)
    }
}
