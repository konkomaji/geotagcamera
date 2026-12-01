package com.geotagcamera.geotagginglocationonphoto.storage

import android.content.ContentValues
import android.content.Context
import android.content.IntentSender
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.MediaStore
import java.io.File

/**
 * Publishes a fully processed (stamped, EXIF-tagged, signed) JPEG into the
 * device's real Photos/Gallery app under Pictures/GeoTagCamera, instead of
 * the app-private sandbox nobody but this app can see.
 *
 * Scoped storage (API 29+) needs no permission — insert + IS_PENDING write.
 * API 26-28 predates scoped storage and RELATIVE_PATH, so it writes the file
 * directly into the public Pictures dir (needs WRITE_EXTERNAL_STORAGE,
 * declared maxSdkVersion=28) and registers it via the legacy DATA column.
 */
object MediaStoreImageSaver {
    private const val RELATIVE_DIR = "GeoTagCamera"

    fun save(context: Context, sourceFile: File, displayName: String): Uri? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            saveScoped(context, sourceFile, displayName)
        } else {
            saveLegacy(context, sourceFile, displayName)
        }

    private fun saveScoped(context: Context, sourceFile: File, displayName: String): Uri? {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, displayName)
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/$RELATIVE_DIR")
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }

        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return null

        val wrote = runCatching {
            resolver.openOutputStream(uri)?.use { out -> sourceFile.inputStream().use { it.copyTo(out) } }
                ?: error("no output stream")
        }.isSuccess

        if (!wrote) {
            resolver.delete(uri, null, null)
            return null
        }

        values.clear()
        values.put(MediaStore.Images.Media.IS_PENDING, 0)
        resolver.update(uri, values, null, null)
        return uri
    }

    @Suppress("DEPRECATION")
    private fun saveLegacy(context: Context, sourceFile: File, displayName: String): Uri? {
        val picturesDir = File(
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES),
            RELATIVE_DIR
        )
        if (!picturesDir.exists() && !picturesDir.mkdirs()) return null

        val destFile = uniqueFile(picturesDir, displayName)
        val copied = runCatching { sourceFile.copyTo(destFile, overwrite = false) }.isSuccess
        if (!copied) return null

        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, destFile.name)
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            put(MediaStore.Images.Media.DATA, destFile.absolutePath)
        }
        return context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
    }

    /**
     * Writes a copy of [sourceFile] into the folder the user picked (a tree Uri
     * from the system folder picker, so it can be an SD card). Returns false
     * if the folder is gone, unwritable or full; the photo is already safe in
     * the gallery, so callers only tell the user. The copy is remembered
     * against [galleryUri] so deleting the photo (retake, gallery delete)
     * removes the copy too.
     */
    fun copyToFolder(context: Context, treeUri: Uri, sourceFile: File, displayName: String, galleryUri: Uri? = null): Boolean = runCatching {
        val resolver = context.contentResolver
        val parent = DocumentsContract.buildDocumentUriUsingTree(treeUri, DocumentsContract.getTreeDocumentId(treeUri))
        val doc = DocumentsContract.createDocument(resolver, parent, "image/jpeg", displayName) ?: return false
        val wrote = runCatching {
            resolver.openOutputStream(doc)?.use { out -> sourceFile.inputStream().use { it.copyTo(out) } } != null
        }.getOrDefault(false)
        if (!wrote) runCatching { DocumentsContract.deleteDocument(resolver, doc) }
        if (wrote && galleryUri != null) copies(context).edit().putString(galleryUri.toString(), doc.toString()).apply()
        wrote
    }.getOrDefault(false)

    private fun copies(context: Context) =
        context.applicationContext.getSharedPreferences("folder_copies", Context.MODE_PRIVATE)

    /** Removes the folder copies of these gallery photos, if any were made. Missing copies are ignored. */
    fun deleteCopies(context: Context, galleryUris: List<Uri>) {
        val prefs = copies(context)
        val edit = prefs.edit()
        for (uri in galleryUris) {
            val doc = prefs.getString(uri.toString(), null) ?: continue
            runCatching { DocumentsContract.deleteDocument(context.contentResolver, Uri.parse(doc)) }
            edit.remove(uri.toString())
        }
        edit.apply()
    }

    /** Forget every recorded copy (the files stay): used when the user stops copying or wipes app data. */
    fun forgetCopies(context: Context) = copies(context).edit().clear().apply()

    /** `name.jpg`, or `name_2.jpg`, `name_3.jpg`… — never an existing file. */
    private fun uniqueFile(dir: File, displayName: String): File {
        val base = displayName.substringBeforeLast('.')
        val ext = displayName.substringAfterLast('.', "jpg")
        var candidate = File(dir, displayName)
        var i = 2
        while (candidate.exists()) candidate = File(dir, "${base}_$i.$ext").also { i++ }
        return candidate
    }

    /**
     * What a delete actually did: [deleted] are gone now, [consent] (Android
     * 11+) is one system prompt covering the Uris this app may no longer
     * delete on its own, [failed] could not be deleted at all.
     */
    data class DeleteOutcome(
        val deleted: List<Uri>,
        val consent: IntentSender?,
        val awaitingConsent: List<Uri>,
        val failed: List<Uri>
    )

    fun delete(context: Context, uris: List<Uri>): DeleteOutcome {
        val resolver = context.contentResolver
        val deleted = mutableListOf<Uri>()
        val blocked = mutableListOf<Uri>()
        val failed = mutableListOf<Uri>()
        for (uri in uris) {
            try {
                // 0 rows means it was already gone: as good as deleted.
                resolver.delete(uri, null, null)
                deleted += uri
            } catch (e: SecurityException) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) blocked += uri else failed += uri
            } catch (e: Exception) {
                failed += uri
            }
        }
        // The folder copy goes with the photo; for ones awaiting consent the
        // caller's consent flow deletes the photo, and the copy is left as is.
        if (deleted.isNotEmpty()) deleteCopies(context, deleted)
        val consent = if (blocked.isNotEmpty() && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            runCatching { MediaStore.createDeleteRequest(resolver, blocked).intentSender }.getOrNull()
        } else null
        return DeleteOutcome(deleted, consent, if (consent != null) blocked else emptyList(), failed + if (consent == null) blocked else emptyList())
    }
}
