package com.geotagcamera.geotagginglocationonphoto.data

import android.content.Context
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.captureDataStore by preferencesDataStore(
    name = "capture_prefs",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() }
)

/** Light or dark pages. The camera itself is always dark. */
enum class AppTheme { PHONE, DAY, NIGHT }

/** AUTO: at 15% charge, or while Android's own battery saver is on. */
enum class BatterySaver { OFF, AUTO, ON }

/**
 * What the next shot is taken under: the active project, and a note that is
 * burned into every stamp until changed ("Pole 12", "North wall, crack 3").
 * Both are sticky across app restarts because field work spans days.
 */
class CapturePreferences(private val context: Context) {

    private object Keys {
        val ACTIVE_PROJECT = longPreferencesKey("active_project_id")
        val NOTE = stringPreferencesKey("capture_note")
        val FLASH = intPreferencesKey("flash_mode")
        val COPY_FOLDER = stringPreferencesKey("copy_folder_uri")
        val BEST_QUALITY = androidx.datastore.preferences.core.booleanPreferencesKey("capture_best_quality")
        val LOW_LIGHT_BOOST = androidx.datastore.preferences.core.booleanPreferencesKey("low_light_boost")
        val THEME = stringPreferencesKey("app_theme")
        val BATTERY_SAVER = stringPreferencesKey("battery_saver")
        val CLEAN_COPY = androidx.datastore.preferences.core.booleanPreferencesKey("save_without_stamp")
    }

    /** Tree Uri of a folder (an SD card, say) that every saved photo is also copied to, or null. */
    val copyFolder: Flow<String?> = context.captureDataStore.data.map { it[Keys.COPY_FOLDER]?.takeIf { s -> s.isNotBlank() } }

    suspend fun setCopyFolder(uri: String?) {
        context.captureDataStore.edit { if (uri == null) it.remove(Keys.COPY_FOLDER) else it[Keys.COPY_FOLDER] = uri }
    }

    /** Best quality (slower shutter, more processing) instead of the fastest shot. Off by default. */
    val bestQuality: Flow<Boolean> = context.captureDataStore.data.map { it[Keys.BEST_QUALITY] ?: false }

    suspend fun setBestQuality(on: Boolean) {
        context.captureDataStore.edit { it[Keys.BEST_QUALITY] = on }
    }

    /** Brighter preview and photos in the dark, on phones that offer it (Android 15+). Off by default. */
    val lowLightBoost: Flow<Boolean> = context.captureDataStore.data.map { it[Keys.LOW_LIGHT_BOOST] ?: false }

    suspend fun setLowLightBoost(on: Boolean) {
        context.captureDataStore.edit { it[Keys.LOW_LIGHT_BOOST] = on }
    }

    val theme: Flow<AppTheme> = context.captureDataStore.data.map { p -> AppTheme.entries.firstOrNull { it.name == p[Keys.THEME] } ?: AppTheme.PHONE }

    suspend fun setTheme(theme: AppTheme) {
        context.captureDataStore.edit { it[Keys.THEME] = theme.name }
    }

    val batterySaver: Flow<BatterySaver> = context.captureDataStore.data.map { p -> BatterySaver.entries.firstOrNull { it.name == p[Keys.BATTERY_SAVER] } ?: BatterySaver.AUTO }

    suspend fun setBatterySaver(mode: BatterySaver) {
        context.captureDataStore.edit { it[Keys.BATTERY_SAVER] = mode.name }
    }

    /** A second file without the stamp for every photo. Off by default. */
    val cleanCopy: Flow<Boolean> = context.captureDataStore.data.map { it[Keys.CLEAN_COPY] ?: false }

    suspend fun setCleanCopy(on: Boolean) {
        context.captureDataStore.edit { it[Keys.CLEAN_COPY] = on }
    }

    val activeProjectId: Flow<Long?> = context.captureDataStore.data.map { it[Keys.ACTIVE_PROJECT]?.takeIf { id -> id > 0 } }

    val note: Flow<String> = context.captureDataStore.data.map { it[Keys.NOTE] ?: "" }

    /** CameraX ImageCapture.FLASH_MODE_* value; Auto (0) until the user picks one. */
    val flashMode: Flow<Int> = context.captureDataStore.data.map { it[Keys.FLASH] ?: 0 }

    suspend fun setFlashMode(mode: Int) {
        context.captureDataStore.edit { it[Keys.FLASH] = mode }
    }

    suspend fun clearAll() {
        context.captureDataStore.edit { it.clear() }
    }

    suspend fun setActiveProject(id: Long?) {
        context.captureDataStore.edit { if (id == null) it.remove(Keys.ACTIVE_PROJECT) else it[Keys.ACTIVE_PROJECT] = id }
    }

    suspend fun setNote(note: String) {
        context.captureDataStore.edit { it[Keys.NOTE] = note.take(MAX_NOTE_CHARS) }
    }

    companion object {
        /** One stamp line's worth; longer notes would only be ellipsized. */
        const val MAX_NOTE_CHARS = 120
    }
}
