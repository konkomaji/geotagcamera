package com.geotagcamera.geotagginglocationonphoto.i18n

import android.content.Context
import com.geotagcamera.geotagginglocationonphoto.BuildConfig
import com.geotagcamera.geotagginglocationonphoto.support.AppLog
import com.geotagcamera.geotagginglocationonphoto.support.AppVersion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.KeyFactory
import java.security.MessageDigest
import java.security.Signature
import java.security.spec.X509EncodedKeySpec
import java.util.Base64

/** A language the website offers. [version] goes up whenever its file changes. */
data class LanguageInfo(val code: String, val name: String, val englishName: String, val version: Int, val bytes: Int, val sha256: String)

/**
 * Language files: listed and downloaded from the website, kept in
 * filesDir/lang, so the APK carries English only. The list is signed and holds
 * each file's SHA-256, so a changed or damaged file is refused. A new language
 * on the website shows up here without an app update.
 */
object LangStore {
    /** Off until 1.4.7: English only, no Language page, nothing fetched. The engine and tr() stay in use. */
    const val ENABLED = false

    private const val BASE = "https://konkomaji.com/geotagcamera/lang/"
    /** Public half of the key site/tools/lang.py signs the list with. */
    private const val PUBLIC_KEY =
        "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAEbntbch+O6PB2OY9wNXgHqvOz1YspyI6HzP3uCayUvGOZlcPgB5dnBgSrLd31lXAIFRVIuzGiVQ0ZltYfz6fLBA=="
    private const val MAX_BYTES = 512 * 1024
    private val CODE = Regex("[a-z]{2,3}(-[A-Za-z0-9]{2,8})*")

    private fun prefs(context: Context) = context.getSharedPreferences("language", Context.MODE_PRIVATE)
    private fun dir(context: Context) = File(context.filesDir, "lang")
    private fun file(context: Context, code: String) = File(dir(context), "$code.json")

    /** Read before the first screen draws, so nothing flashes in English. No network. */
    fun init(context: Context) {
        if (!ENABLED) return
        val code = prefs(context).getString("code", null) ?: return
        runCatching { Lang.pack = Pack.parse(code, file(context, code).readText()) }
            .onFailure { AppLog.w("Lang", "language file unreadable, using English", it) }
    }

    /** True when the app was updated since the language file was fetched: the new version may have new text. */
    fun needsRefresh(context: Context): Boolean =
        ENABLED && prefs(context).let { it.contains("code") && it.getLong("app", 0) != AppVersion.code(context) }

    suspend fun refresh(context: Context) {
        val code = prefs(context).getString("code", null) ?: return
        fetchList(context).firstOrNull { it.code == code }?.let { if (it.version != installedVersion(context, code)) download(context, it) }
        // Switched away meanwhile: leave the newer choice alone.
        if (prefs(context).getString("code", null) == code) use(context, code)
    }

    /** Version of the saved file, or null when the language isn't on this phone. */
    fun installedVersion(context: Context, code: String): Int? =
        if (file(context, code).exists()) prefs(context).getInt("v_$code", 0) else null

    /** The last list that was fetched, so saved languages keep their names offline. */
    suspend fun savedList(context: Context): List<LanguageInfo> = withContext(Dispatchers.IO) {
        runCatching { parseList(File(dir(context), "index.json").readText()) }.getOrDefault(emptyList())
    }

    suspend fun fetchList(context: Context): List<LanguageInfo> = withContext(Dispatchers.IO) {
        val json = get("index.json")
        val signature = get("index.json.sig")
        if (!isSigned(json, signature)) throw IOException("language list signature doesn't match")
        val list = parseList(String(json, Charsets.UTF_8))
        dir(context).mkdirs()
        File(dir(context), "index.json").writeBytes(json)
        list
    }

    suspend fun download(context: Context, language: LanguageInfo) = withContext(Dispatchers.IO) {
        val bytes = get("${language.code}.json?v=${language.version}")
        if (sha256(bytes) != language.sha256) throw IOException("language file doesn't match the list")
        Pack.parse(language.code, String(bytes, Charsets.UTF_8))
        dir(context).mkdirs()
        val part = File(dir(context), "${language.code}.part")
        part.writeBytes(bytes)
        if (!part.renameTo(file(context, language.code))) throw IOException("language file not saved")
        prefs(context).edit().putInt("v_${language.code}", language.version).apply()
    }

    /** Switches the whole app, at once, to a saved language or to English. */
    suspend fun use(context: Context, code: String) {
        val pack = if (code == Lang.ENGLISH) null else withContext(Dispatchers.IO) { Pack.parse(code, file(context, code).readText()) }
        prefs(context).edit().apply {
            if (pack == null) remove("code") else putString("code", code)
            putLong("app", AppVersion.code(context))
        }.apply()
        withContext(Dispatchers.Main) { Lang.pack = pack }
    }

    suspend fun remove(context: Context, code: String) {
        if (Lang.code == code) use(context, Lang.ENGLISH)
        withContext(Dispatchers.IO) { file(context, code).delete() }
        prefs(context).edit().remove("v_$code").apply()
    }

    suspend fun removeAll(context: Context) {
        use(context, Lang.ENGLISH)
        withContext(Dispatchers.IO) { dir(context).deleteRecursively() }
        prefs(context).edit().clear().apply()
    }

    internal fun parseList(json: String): List<LanguageInfo> {
        val array = JSONObject(json).getJSONArray("languages")
        return (0 until array.length()).map { array.getJSONObject(it) }.map {
            LanguageInfo(it.getString("code"), it.getString("name"), it.getString("english"), it.getInt("version"), it.getInt("bytes"), it.getString("sha256"))
        }.filter { it.code.matches(CODE) } // the code becomes a file name
    }

    internal fun isSigned(data: ByteArray, signatureBase64: ByteArray): Boolean = runCatching {
        val key = KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(Base64.getDecoder().decode(PUBLIC_KEY)))
        Signature.getInstance("SHA256withECDSA").run {
            initVerify(key)
            update(data)
            verify(Base64.getDecoder().decode(String(signatureBase64, Charsets.US_ASCII).trim()))
        }
    }.getOrDefault(false)

    internal fun sha256(data: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(data).joinToString("") { "%02x".format(it) }

    private fun get(path: String): ByteArray {
        val conn = (URL(BASE + path).openConnection() as HttpURLConnection).apply {
            connectTimeout = 10_000
            readTimeout = 15_000
            setRequestProperty("User-Agent", "GeoTagCamera/${BuildConfig.VERSION_NAME}")
        }
        try {
            if (conn.responseCode != HttpURLConnection.HTTP_OK) throw IOException("HTTP ${conn.responseCode}")
            val bytes = conn.inputStream.use { input ->
                val out = java.io.ByteArrayOutputStream()
                val buffer = ByteArray(16 * 1024)
                while (true) {
                    val n = input.read(buffer)
                    if (n < 0) break
                    if (out.size() + n > MAX_BYTES) throw IOException("language file too large")
                    out.write(buffer, 0, n)
                }
                out.toByteArray()
            }
            return bytes
        } finally {
            conn.disconnect()
        }
    }
}
