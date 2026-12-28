package com.geotagcamera.geotagginglocationonphoto.ui.language

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.geotagcamera.geotagginglocationonphoto.i18n.Lang
import com.geotagcamera.geotagginglocationonphoto.i18n.tr
import com.geotagcamera.geotagginglocationonphoto.ui.common.AppScaffold

/** Settings > Language: every language the website offers, named in its own script. */
@Composable
fun LanguageScreen(onBack: () -> Unit, viewModel: LanguageViewModel = viewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(message) { message?.let { snackbar.showSnackbar(it); viewModel.messageShown() } }
    // Offline, a language that isn't on this phone can't be chosen, so it isn't offered.
    val rows = if (state.offline) state.rows.filter { it.installed } else state.rows

    AppScaffold(title = tr("Language"), onBack = onBack, snackbarHostState = snackbar) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding)) {
            item {
                if (state.loading) LinearProgressIndicator(Modifier.fillMaxWidth())
                Note(tr("Tap a language to download and use it. It then works offline."))
                LanguageItem(
                    name = "English", detail = tr("Built in"), selected = Lang.code == Lang.ENGLISH,
                    busy = state.busyCode == Lang.ENGLISH, onClick = viewModel::chooseEnglish
                )
            }
            items(rows, key = { it.info.code }) { row ->
                HorizontalDivider(Modifier.padding(start = 56.dp))
                LanguageItem(
                    name = row.info.name,
                    detail = when {
                        row.hasUpdate -> tr("{0} · update available", row.info.englishName)
                        row.installed -> tr("{0} · on this phone", row.info.englishName)
                        else -> row.info.englishName + " · " + tr("{0} KB", (row.info.bytes / 1024).coerceAtLeast(1))
                    },
                    selected = Lang.code == row.info.code,
                    busy = state.busyCode == row.info.code,
                    onClick = { viewModel.choose(row) },
                    onDownload = if (!row.installed || row.hasUpdate) ({ viewModel.choose(row) }) else null,
                    onRemove = if (row.installed) ({ viewModel.remove(row) }) else null
                )
            }
            item {
                if (state.offline) {
                    Note(tr("Couldn't load the language list. Check your connection."))
                    TextButton(onClick = viewModel::load, modifier = Modifier.padding(horizontal = 8.dp)) { Text(tr("Try again")) }
                }
                Note(tr("The stamp and PDF reports use this language too. Legal pages stay in English. Found a wrong word? Tell us in Settings > Help and reports."))
            }
        }
    }
}

@Composable
private fun Note(text: String) {
    Text(
        text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
    )
}

@Composable
private fun LanguageItem(
    name: String, detail: String, selected: Boolean, busy: Boolean, onClick: () -> Unit,
    onDownload: (() -> Unit)? = null, onRemove: (() -> Unit)? = null
) {
    ListItem(
        leadingContent = { RadioButton(selected = selected, onClick = null) },
        headlineContent = { Text(name) },
        supportingContent = { Text(detail) },
        trailingContent = {
            when {
                busy -> CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
                onDownload != null -> IconButton(onClick = onDownload) { Icon(Icons.Outlined.Download, contentDescription = tr("Download {0}", name)) }
                onRemove != null -> IconButton(onClick = onRemove) { Icon(Icons.Outlined.Delete, contentDescription = tr("Remove {0}", name)) }
            }
        },
        modifier = Modifier.selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
    )
}
