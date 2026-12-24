package com.geotagcamera.geotagginglocationonphoto.support

import com.geotagcamera.geotagginglocationonphoto.i18n.tr
import android.content.Context
import com.geotagcamera.geotagginglocationonphoto.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * The user's own sent reports and the conversation with the developer about
 * each (site/api/thread.php). When a report is sent, the server hands back a
 * secret token; only this phone holds it, so only this phone can read the
 * answers or write back. Kept in app-private storage, never backed up
 * (allowBackup is off), and nothing else about the user is stored.
 */
object ReportThreads {

    const val ENDPOINT = "https://konkomaji.com/geotagcamera/api/thread.php"

    /** Stop checking a thread this long after its last message; the server drops it at 90 days. */
    private const val CHECK_FOR_MS = 60L * 24 * 3600 * 1000
    private const val PREFS = "report_threads"
    private const val KEY = "threads"
    private const val MAX_KEPT = 30

    data class Message(val fromDeveloper: Boolean, val text: String, val atEpochSec: Long)

    data class Thread(
        val id: String,
        val token: String,
        val kind: String,
        val title: String,
        val createdAtMs: Long,
        val closed: Boolean = false,
        /** The server no longer has it (expired, or the token was replaced). */
        val gone: Boolean = false,
        val messages: List<Message> = emptyList(),
        /** Developer messages the user has already seen in the app. */
        val seenDeveloperCount: Int = 0
    ) {
        val developerCount: Int get() = messages.count { it.fromDeveloper }
        val unread: Boolean get() = developerCount > seenDeveloperCount
        val lastActivityMs: Long get() = maxOf(createdAtMs, (messages.maxOfOrNull { it.atEpochSec } ?: 0L) * 1000)
        /** Worth asking the server about: still open there and not stale. */
        fun watched(now: Long): Boolean = !gone && !closed && now - lastActivityMs < CHECK_FOR_MS
    }

    private val _threads = MutableStateFlow<List<Thread>>(emptyList())
    val threads: StateFlow<List<Thread>> = _threads.asStateFlow()
    @Volatile private var loaded = false

    fun all(context: Context): List<Thread> {
        ensureLoaded(context)
        return _threads.value
    }

    fun find(context: Context, id: String): Thread? = all(context).firstOrNull { it.id == id }

    @Synchronized
    private fun ensureLoaded(context: Context) {
        if (loaded) return
        val raw = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null)
        _threads.value = runCatching { decode(JSONArray(raw ?: "[]")) }.getOrDefault(emptyList())
        loaded = true
    }

    @Synchronized
    private fun save(context: Context, list: List<Thread>) {
        val kept = list.sortedByDescending { it.lastActivityMs }.take(MAX_KEPT)
        _threads.value = kept
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY, encode(kept).toString()).apply()
    }

    @Synchronized
    private fun update(context: Context, transform: (List<Thread>) -> List<Thread>) {
        ensureLoaded(context)
        save(context, transform(_threads.value))
    }

    /** Right after a report is accepted. */
    fun add(context: Context, id: String, token: String, kind: ProblemReport.Kind, message: String) {
        val now = System.currentTimeMillis()
        val title = message.trim().lineSequence().firstOrNull().orEmpty().take(90).ifBlank { kind.label }
        val thread = Thread(
            id = id, token = token, kind = kind.label, title = title, createdAtMs = now,
            messages = listOf(Message(false, message.trim(), now / 1000))
        )
        update(context) { list -> listOf(thread) + list.filterNot { it.id == id } }
        ReplyCheckWorker.sync(context)
    }

    fun markSeen(context: Context, id: String) =
        update(context) { list -> list.map { if (it.id == id && it.unread) it.copy(seenDeveloperCount = it.developerCount) else it } }

    fun remove(context: Context, id: String) {
        update(context) { list -> list.filterNot { it.id == id } }
        ReplyCheckWorker.sync(context)
    }

    /** "Delete all app data": forgets every conversation (and its token) and stops checking for answers. */
    fun clearAll(context: Context) {
        update(context) { emptyList() }
        ReplyCheckWorker.sync(context)
    }

    sealed interface Outcome {
        /** Threads that got new developer messages in this check. */
        data class Checked(val newlyAnswered: List<Thread>) : Outcome
        data class Rejected(val message: String) : Outcome
        data object Offline : Outcome
    }

    /** Asks the server about every watched thread in one request. */
    suspend fun refresh(context: Context): Outcome = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val watched = all(context).filter { it.watched(now) }
        if (watched.isEmpty()) return@withContext Outcome.Checked(emptyList())
        val body = JSONObject()
            .put("action", "get")
            .put("threads", JSONArray().apply { watched.take(20).forEach { put(JSONObject().put("id", it.id).put("token", it.token)) } })
        when (val r = post(body)) {
            is Response.Ok -> {
                val fresh = r.json.optJSONArray("threads") ?: JSONArray()
                val byId = (0 until fresh.length()).mapNotNull { fresh.optJSONObject(it) }.associateBy { it.optString("id") }
                val answered = mutableListOf<Thread>()
                update(context) { list ->
                    list.map { t ->
                        val o = byId[t.id] ?: return@map t
                        val next = if (o.optBoolean("gone")) t.copy(gone = true) else t.copy(
                            closed = o.optString("status") == "closed",
                            messages = decodeMessages(o.optJSONArray("messages"))
                        )
                        if (next.developerCount > t.developerCount) answered += next
                        next
                    }
                }
                ReplyCheckWorker.sync(context)
                Outcome.Checked(answered)
            }
            is Response.Refused -> Outcome.Rejected(r.message)
            Response.Offline -> Outcome.Offline
        }
    }

    /** The user writes back in a thread. On success the thread is updated from the server's copy. */
    suspend fun reply(context: Context, id: String, text: String): Outcome = withContext(Dispatchers.IO) {
        val t = find(context, id) ?: return@withContext Outcome.Rejected(tr("This conversation is no longer on this phone."))
        val body = JSONObject().put("action", "reply").put("id", t.id).put("token", t.token).put("message", text.trim())
        when (val r = post(body)) {
            is Response.Ok -> {
                val o = r.json.optJSONObject("thread")
                update(context) { list ->
                    list.map {
                        if (it.id != id) it
                        else if (o == null) it.copy(messages = it.messages + Message(false, text.trim(), System.currentTimeMillis() / 1000))
                        else it.copy(closed = o.optString("status") == "closed", messages = decodeMessages(o.optJSONArray("messages")))
                    }
                }
                ReplyCheckWorker.sync(context)
                Outcome.Checked(emptyList())
            }
            is Response.Refused -> {
                if (r.code == 404) update(context) { list -> list.map { if (it.id == id) it.copy(gone = true) else it } }
                Outcome.Rejected(r.message)
            }
            Response.Offline -> Outcome.Offline
        }
    }

    private sealed interface Response {
        data class Ok(val json: JSONObject) : Response
        data class Refused(val code: Int, val message: String) : Response
        data object Offline : Response
    }

    private fun post(body: JSONObject): Response {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(ENDPOINT).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 15_000
                readTimeout = 20_000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                setRequestProperty("User-Agent", "GeoTagCamera/${BuildConfig.VERSION_NAME}")
                // Same as reports: forces a CORS preflight the server never approves.
                setRequestProperty("X-GeoTag-Client", "1")
            }
            conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val text = (if (code in 200..299) conn.inputStream else conn.errorStream)?.bufferedReader()?.use { it.readText() }.orEmpty()
            val json = runCatching { JSONObject(text) }.getOrNull()
            when {
                code in 200..299 && json?.optBoolean("ok") == true -> Response.Ok(json)
                code in 400..499 || code == 503 -> Response.Refused(code, json?.optString("error")?.takeIf { it.isNotBlank() } ?: tr("The server did not accept this."))
                else -> Response.Offline
            }
        } catch (e: IOException) {
            Response.Offline
        } catch (e: SecurityException) {
            Response.Offline
        } finally {
            conn?.disconnect()
        }
    }

    private fun decodeMessages(a: JSONArray?): List<Message> =
        if (a == null) emptyList() else (0 until a.length()).mapNotNull { a.optJSONObject(it) }.map {
            Message(it.optString("from") == "dev", it.optString("text"), it.optLong("at"))
        }

    private fun decode(a: JSONArray): List<Thread> = (0 until a.length()).mapNotNull { a.optJSONObject(it) }.mapNotNull { o ->
        val id = o.optString("id"); val token = o.optString("token")
        if (id.isBlank() || token.isBlank()) null else Thread(
            id = id, token = token,
            kind = o.optString("kind"), title = o.optString("title"),
            createdAtMs = o.optLong("created"), closed = o.optBoolean("closed"), gone = o.optBoolean("gone"),
            messages = decodeMessages(o.optJSONArray("messages")),
            seenDeveloperCount = o.optInt("seenDev")
        )
    }

    private fun encode(list: List<Thread>): JSONArray = JSONArray().apply {
        list.forEach { t ->
            put(JSONObject()
                .put("id", t.id).put("token", t.token).put("kind", t.kind).put("title", t.title)
                .put("created", t.createdAtMs).put("closed", t.closed).put("gone", t.gone).put("seenDev", t.seenDeveloperCount)
                .put("messages", JSONArray().apply {
                    t.messages.forEach { m -> put(JSONObject().put("from", if (m.fromDeveloper) "dev" else "user").put("text", m.text).put("at", m.atEpochSec)) }
                }))
        }
    }
}
