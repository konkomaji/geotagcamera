package com.geotagcamera.geotagginglocationonphoto.support

import com.geotagcamera.geotagginglocationonphoto.GeoTagCameraApp
import com.geotagcamera.geotagginglocationonphoto.i18n.tr
import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.geotagcamera.geotagginglocationonphoto.analytics.Analytics
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Holds what must survive a rotation on the report screen: the prepared
 * attachment files, the send in flight and its result. The send runs in
 * the app's own scope, so neither turning the phone nor leaving cancels it or
 * deletes the files it is reading. Attachment files are removed only when
 * the user removes one, after a successful send, or when the screen is left
 * for good ([onCleared]).
 */
class ReportProblemViewModel(app: Application) : AndroidViewModel(app) {

    data class State(
        val attachments: List<ReportAttachments.Prepared> = emptyList(),
        val sending: Boolean = false,
        val sentId: String? = null,
        val sentHasThread: Boolean = false
    )

    sealed interface Event {
        data class Message(val text: String) : Event
        /** A thread was created; the screen asks for POST_NOTIFICATIONS (API 33+) so the answer can arrive. */
        data object AskNotifications : Event
    }

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state.asStateFlow()

    private val _events = Channel<Event>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    /** When the form was first opened; part of the server's spam score. Survives rotation. */
    val openedAt = System.currentTimeMillis()

    fun addPicked(uris: List<Uri>) {
        viewModelScope.launch {
            for (uri in uris) {
                when (val r = ReportAttachments.prepare(getApplication(), uri)) {
                    is ReportAttachments.Outcome.Ok -> {
                        val video = r.attachment.mime.startsWith("video/")
                        val current = _state.value.attachments
                        val count = current.count { it.mime.startsWith("video/") == video }
                        val limit = if (video) ReportAttachments.MAX_VIDEOS else ReportAttachments.MAX_IMAGES
                        if (count < limit) _state.update { it.copy(attachments = it.attachments + r.attachment) }
                        else {
                            r.attachment.file.delete()
                            _events.send(Event.Message(tr("Up to {0} screenshots and {1} recording.", ReportAttachments.MAX_IMAGES, ReportAttachments.MAX_VIDEOS)))
                        }
                    }
                    is ReportAttachments.Outcome.Refused -> _events.send(Event.Message(r.reason))
                }
            }
        }
    }

    fun remove(a: ReportAttachments.Prepared) {
        a.file.delete()
        _state.update { it.copy(attachments = it.attachments - a) }
    }

    fun send(
        kind: ProblemReport.Kind,
        message: String,
        includeDevice: Boolean,
        crash: String?,
        includeLog: Boolean,
        contact: String,
        /** A crash was pending when the screen opened; it is reported (or declined) once sent. */
        clearCrash: Boolean
    ) {
        if (_state.value.sending || _state.value.sentId != null) return
        _state.update { it.copy(sending = true) }
        val context = getApplication<GeoTagCameraApp>()
        // Outlives the screen: a report the server accepted must still be remembered, or its answer never arrives.
        context.appScope.launch {
            val attachments = _state.value.attachments
            val log = if (includeLog) withContext(Dispatchers.IO) { ProblemReport.captureLog(context) } else null
            val result = ReportSender.send(context, kind, message, includeDevice, crash, log, contact, attachments, System.currentTimeMillis() - openedAt)
            when (result) {
                is ReportSender.Result.Sent -> {
                    val token = result.token
                    if (token != null) ReportThreads.add(context, result.id, token, kind, message)
                    Analytics.event("report_sent", mapOf("kind" to kind.name.lowercase(), "attachments" to attachments.size))
                    if (clearCrash) CrashCatcher.clear(context)
                    // Only this report's own files: another report may be open already.
                    attachments.forEach { it.file.delete() }
                    _state.update { it.copy(sending = false, sentId = result.id, sentHasThread = token != null, attachments = emptyList()) }
                    if (token != null) _events.send(Event.AskNotifications)
                    _events.send(Event.Message(tr("Report sent. Thank you.")))
                }
                is ReportSender.Result.Rejected -> {
                    _state.update { it.copy(sending = false) }
                    _events.send(Event.Message(result.message))
                }
                ReportSender.Result.Offline -> {
                    _state.update { it.copy(sending = false) }
                    _events.send(Event.Message(tr("Couldn't reach the report server. Check your connection, or send it with your email app.")))
                }
            }
        }
    }

    override fun onCleared() {
        // The screen is gone for good (not a rotation): nothing left will send these.
        // One still being sent is cleaned up by send() itself; the next app start clears the rest.
        if (!_state.value.sending) _state.value.attachments.forEach { it.file.delete() }
    }
}
