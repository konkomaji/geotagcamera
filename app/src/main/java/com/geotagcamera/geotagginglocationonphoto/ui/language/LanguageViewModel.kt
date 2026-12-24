package com.geotagcamera.geotagginglocationonphoto.ui.language

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.geotagcamera.geotagginglocationonphoto.i18n.Lang
import com.geotagcamera.geotagginglocationonphoto.i18n.LangStore
import com.geotagcamera.geotagginglocationonphoto.i18n.LanguageInfo
import com.geotagcamera.geotagginglocationonphoto.i18n.tr
import com.geotagcamera.geotagginglocationonphoto.i18n.trKey
import com.geotagcamera.geotagginglocationonphoto.util.launchSafely
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class LanguageRow(val info: LanguageInfo, val installed: Boolean, val hasUpdate: Boolean)

data class LanguageUiState(
    val rows: List<LanguageRow> = emptyList(),
    val loading: Boolean = true,
    /** The list couldn't be fetched; only saved languages are shown. */
    val offline: Boolean = false,
    val busyCode: String? = null
)

class LanguageViewModel(application: Application) : AndroidViewModel(application) {
    private val _state = MutableStateFlow(LanguageUiState())
    val state: StateFlow<LanguageUiState> = _state.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()
    fun messageShown() { _message.value = null }

    init { load() }

    fun load() {
        _state.update { it.copy(loading = true) }
        viewModelScope.launchSafely(tag = "Language", onError = { _state.update { it.copy(loading = false, offline = true) } }) {
            show(LangStore.savedList(getApplication()))
            show(LangStore.fetchList(getApplication()))
            _state.update { it.copy(loading = false, offline = false) }
        }
    }

    private fun show(list: List<LanguageInfo>) {
        _state.update { s ->
            s.copy(rows = list.map { info ->
                val version = LangStore.installedVersion(getApplication(), info.code)
                LanguageRow(info, installed = version != null, hasUpdate = version != null && version < info.version)
            })
        }
    }

    /** Downloads the language if needed (or if it has an update), then switches to it. */
    fun choose(row: LanguageRow) = work(row.info.code, trKey("Couldn't download this language. Check your connection and try again.")) {
        if (!row.installed || row.hasUpdate) {
            try {
                LangStore.download(getApplication(), row.info)
            } catch (e: java.io.IOException) {
                // An update that can't be fetched must not block a language that is already here.
                if (!row.installed) throw e
            }
        }
        LangStore.use(getApplication(), row.info.code)
    }

    fun chooseEnglish() = work(Lang.ENGLISH, trKey("Something went wrong. Try again.")) { LangStore.use(getApplication(), Lang.ENGLISH) }

    fun remove(row: LanguageRow) = work(row.info.code, trKey("Something went wrong. Try again.")) { LangStore.remove(getApplication(), row.info.code) }

    private fun work(code: String, failure: String, block: suspend () -> Unit) {
        if (_state.value.busyCode != null) return
        _state.update { it.copy(busyCode = code) }
        viewModelScope.launchSafely(tag = "Language", onError = { _message.value = tr(failure) }) {
            try {
                block()
            } finally {
                show(_state.value.rows.map { it.info })
                _state.update { it.copy(busyCode = null) }
            }
        }
    }
}
