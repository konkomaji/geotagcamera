package com.geotagcamera.geotagginglocationonphoto.ui.maps

import androidx.compose.foundation.lazy.LazyListScope
import com.geotagcamera.geotagginglocationonphoto.ui.common.Ask
import com.geotagcamera.geotagginglocationonphoto.ui.common.MainButton
import androidx.compose.foundation.layout.height
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.layout.PaddingValues
import com.geotagcamera.geotagginglocationonphoto.i18n.tr
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.geotagcamera.geotagginglocationonphoto.location.map.MapEngine
import com.geotagcamera.geotagginglocationonphoto.location.map.OfflineArea
import com.geotagcamera.geotagginglocationonphoto.ui.common.AppScaffold
import java.util.Locale

/**
 * Saved map areas, so the stamp map works with no signal. Areas you shoot in
 * while online are cached automatically; this page is for planned trips.
 */
@Composable
fun OfflineMapsScreen(onBack: () -> Unit, onChoose: () -> Unit, viewModel: OfflineMapsViewModel = viewModel()) {
    val areas by viewModel.areas.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    var confirmDelete by remember { mutableStateOf<OfflineArea?>(null) }

    LaunchedEffect(message) {
        message?.let { snackbar.showSnackbar(it); viewModel.messageShown() }
    }

    AppScaffold(title = tr("Offline maps"), onBack = onBack, snackbarHostState = snackbar) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            item {
                Column(Modifier.fillMaxWidth().widthIn(max = 640.dp)) {
                    Text(
                        tr("Going where there is no signal? Save the map before you leave."),
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 4.dp)
                    )
                    Spacer(Modifier.height(16.dp))
                    MainButton(tr("Choose an area"), onChoose)
                }
            }
            val (saved, saving) = areas.partition { it.complete }
            group(tr("Saving now"), saving, viewModel) { confirmDelete = it }
            group(tr("Saved"), saved, viewModel) { confirmDelete = it }
            item {
                Text(
                    tr("Maps: {0}. Places you photograph while online are also kept offline automatically, up to about 150 MB. Downloads run while the app is open; if it is closed, an unfinished area continues the next time you open the app.", MapEngine.ATTRIBUTION),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth().widthIn(max = 640.dp).padding(horizontal = 4.dp)
                )
            }
        }
    }

    confirmDelete?.let { area ->
        Ask(
            tr("Delete the {0} map?", area.name), tr("You will need internet for the small map there. Your photos do not change."),
            { confirmDelete = null }, tr("Keep"), main = tr("Delete map"), onMain = { viewModel.delete(area.id); confirmDelete = null }, danger = true
        )
    }
}

private fun LazyListScope.group(title: String, areas: List<OfflineArea>, viewModel: OfflineMapsViewModel, onDelete: (OfflineArea) -> Unit) {
    if (areas.isEmpty()) return
    item {
        Text(
            title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth().widthIn(max = 640.dp).padding(start = 4.dp, top = 4.dp)
        )
    }
    items(areas, key = { it.id }) { area ->
        AreaRow(area, onPause = { viewModel.pause(area.id) }, onResume = { viewModel.resume(area.id) }, onDelete = { onDelete(area) })
    }
}

@Composable
private fun AreaRow(area: OfflineArea, onPause: () -> Unit, onResume: () -> Unit, onDelete: () -> Unit) {
    Card {
        Row(verticalAlignment = Alignment.CenterVertically) {
            val failed = area.error != null && !area.downloading
            Icon(
                if (failed) Icons.Outlined.ErrorOutline else Icons.Outlined.Map, contentDescription = null,
                tint = if (failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(area.name, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                val percent = (area.progress * 100).toInt()
                Text(
                    listOfNotNull(
                        "${area.radiusKm} km", if (area.everyStreet) tr("every street") else tr("main roads and towns"),
                        if (area.complete) null else if (area.downloading) "$percent%" else tr("paused at {0}%", percent), formatBytes(area.completedBytes)
                    ).joinToString(", "),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (area.complete) IconButton(onClick = onDelete) { Icon(Icons.Outlined.Delete, contentDescription = tr("Delete {0}", area.name)) }
        }
        if (!area.complete) {
            LinearProgressIndicator(progress = { area.progress }, modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (area.downloading) MainButton(tr("Pause"), onPause, Modifier.weight(1f), quiet = true)
                else MainButton(tr("Continue"), onResume, Modifier.weight(1f), quiet = true)
                MainButton(tr("Cancel"), onDelete, Modifier.weight(1f), quiet = true)
            }
        }
        area.error?.let {
            Text(it, Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }
    }
}

@Composable
private fun Card(content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 640.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(16.dp),
        content = content
    )
}

internal fun formatBytes(bytes: Long): String = when {
    bytes >= 1_000_000_000 -> "%.1f GB".format(Locale.US, bytes / 1e9)
    bytes >= 1_000_000 -> "%.0f MB".format(Locale.US, bytes / 1e6)
    else -> "%.0f KB".format(Locale.US, (bytes / 1e3).coerceAtLeast(1.0))
}
