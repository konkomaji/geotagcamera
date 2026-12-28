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
 * Scoped storage (minSdk 29) needs no permission: insert + IS_PENDING write.
 */
object MediaStoreImageSaver {
    private const val RELATIVE_DIR = "GeoTagCamera"

    fun save(context: Context, sourceFile: File, displayName: String): Uri? {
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
            // Publishing can fail too (no free name left): the hidden file must not stay behind.
            values.clear()
            values.put(MediaStore.Images.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
        }.isSuccess

        if (!wrote) {
            resolver.delete(uri, null, null)
            return null
        }
        return uri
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

    /** Saves the photo without the stamp beside [galleryUri] and remembers it, so sharing and deleting find it. */
    fun saveClean(context: Context, sourceFile: File, displayName: String, galleryUri: Uri): Boolean {
        val uri = save(context, sourceFile, displayName) ?: return false
        cleanCopies(context).edit().putString(galleryUri.toString(), uri.toString()).apply()
        return true
    }

    /** The copy without the stamp of this gallery photo, or null. */
    fun cleanCopyOf(context: Context, galleryUri: String): String? = cleanCopies(context).getString(galleryUri, null)

    private fun cleanCopies(context: Context) =
        context.applicationContext.getSharedPreferences("clean_copies", Context.MODE_PRIVATE)

    private fun copies(context: Context) =
        context.applicationContext.getSharedPreferences("folder_copies", Context.MODE_PRIVATE)

    /** Removes the folder copies and the copies without a stamp of these gallery photos, if any were made. Missing copies are ignored. */
    fun deleteCopies(context: Context, galleryUris: List<Uri>) {
        val prefs = copies(context)
        val edit = prefs.edit()
        for (uri in galleryUris) {
            val doc = prefs.getString(uri.toString(), null) ?: continue
            runCatching { DocumentsContract.deleteDocument(context.contentResolver, Uri.parse(doc)) }
            edit.remove(uri.toString())
        }
        edit.apply()
        val clean = cleanCopies(context)
        for (uri in galleryUris) {
            val copy = clean.getString(uri.toString(), null) ?: continue
            runCatching { context.contentResolver.delete(Uri.parse(copy), null, null) }
            clean.edit().remove(uri.toString()).apply()
        }
    }

    /** Used when the user wipes app data; the files stay. */
    fun forgetCleanCopies(context: Context) = cleanCopies(context).edit().clear().apply()

    /** Forget every recorded folder copy (the files stay): used when the user stops copying or wipes app data. */
    fun forgetCopies(context: Context) = copies(context).edit().clear().apply()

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
                // Imported photos belong to another app or folder: only the entry in this app goes, the file stays.
                // For the app's own photos, 0 rows means it was already gone: as good as deleted.
                if (uri.authority == MediaStore.AUTHORITY || uri.scheme == "file") resolver.delete(uri, null, null)
                else runCatching { resolver.releasePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) }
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
