package com.geotagcamera.geotagginglocationonphoto.ui.gallery

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.input.ImeAction
import com.geotagcamera.geotagginglocationonphoto.i18n.Lang
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import com.geotagcamera.geotagginglocationonphoto.i18n.tr
import com.geotagcamera.geotagginglocationonphoto.i18n.trn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.geotagcamera.geotagginglocationonphoto.util.launchSafely
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FolderOff
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Unarchive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.geotagcamera.geotagginglocationonphoto.data.ProjectWithCount
import com.geotagcamera.geotagginglocationonphoto.export.ExportFormat
import com.geotagcamera.geotagginglocationonphoto.ui.theme.Spacing

/** Finds photos by place, address, note, organisation or project. */
@Composable
fun GallerySearchField(text: String, onText: (String) -> Unit) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (text.isEmpty()) focus.requestFocus() }
    // The field keeps its own text: fed from the flow alone, fast typing can lose letters.
    var typed by rememberSaveable { mutableStateOf(text) }
    OutlinedTextField(
        value = typed,
        onValueChange = { typed = it.take(80); onText(typed) },
        placeholder = { Text(tr("Place, address, note or project")) },
        leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
        trailingIcon = {
            if (typed.isNotEmpty()) IconButton(onClick = { typed = ""; onText("") }) { Icon(Icons.Outlined.Close, contentDescription = tr("Clear search")) }
        },
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.M).focusRequester(focus)
    )
}

/** Chips over the grid: projects first, because they are the most used filter. Order and dates share one button. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GalleryFilterRow(
    projects: List<ProjectWithCount>, filter: GalleryFilter, onFilter: (GalleryFilter) -> Unit,
    dates: DateChoice, onDates: (DateChoice) -> Unit,
    newestFirst: Boolean, onNewestFirst: (Boolean) -> Unit
) {
    var menu by remember { mutableStateOf(false) }
    var pickDates by rememberSaveable { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().padding(horizontal = Spacing.M), verticalAlignment = Alignment.CenterVertically) {
        LazyRow(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(Spacing.S)) {
            item { FilterChip(selected = filter == GalleryFilter.All, onClick = { onFilter(GalleryFilter.All) }, label = { Text(tr("All")) }) }
            items(projects.filter { !it.archived || (filter as? GalleryFilter.Project)?.id == it.id }, key = { it.id }) { p ->
                FilterChip(
                    selected = (filter as? GalleryFilter.Project)?.id == p.id,
                    onClick = { onFilter(GalleryFilter.Project(p.id)) },
                    label = { Text(p.name, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 180.dp)) }
                )
            }
            if (projects.isNotEmpty()) item {
                FilterChip(selected = filter == GalleryFilter.Unfiled, onClick = { onFilter(GalleryFilter.Unfiled) }, label = { Text(tr("No project")) })
            }
        }
        Spacer(Modifier.width(Spacing.S))
        Box {
            FilterChip(
                selected = dates.preset != DatePreset.ANY || !newestFirst,
                onClick = { menu = true },
                label = {
                    Text(
                        if (dates.preset != DatePreset.ANY) dates.span?.let { spanLabel(it) } ?: tr(dates.preset.label)
                        else if (newestFirst) tr("Newest") else tr("Oldest"),
                        maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 150.dp)
                    )
                },
                leadingIcon = { Icon(Icons.Outlined.SwapVert, contentDescription = tr("Order and dates"), modifier = Modifier.size(16.dp)) }
            )
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                listOf(true to tr("Newest first"), false to tr("Oldest first")).forEach { (newest, label) ->
                    MenuChoice(label, newest == newestFirst) { menu = false; onNewestFirst(newest) }
                }
                HorizontalDivider()
                DatePreset.entries.forEach { preset ->
                    MenuChoice(tr(preset.label), preset == dates.preset) {
                        menu = false
                        if (preset == DatePreset.CUSTOM) pickDates = true else onDates(DateChoice(preset))
                    }
                }
            }
        }
    }

    if (pickDates) {
        val picker = rememberDateRangePickerState()
        DatePickerDialog(
            onDismissRequest = { pickDates = false },
            confirmButton = {
                TextButton(
                    enabled = picker.selectedStartDateMillis != null,
                    onClick = {
                        // The picker speaks UTC midnights; a single tapped day is a one-day range.
                        val first = utcDay(picker.selectedStartDateMillis ?: return@TextButton)
                        val last = picker.selectedEndDateMillis?.let(::utcDay) ?: first
                        onDates(DateChoice(DatePreset.CUSTOM, DateSpan(first, last)))
                        pickDates = false
                    }
                ) { Text(tr("Show photos")) }
            },
            dismissButton = { TextButton(onClick = { pickDates = false }) { Text(tr("Cancel")) } }
        ) { DateRangePicker(picker, showModeToggle = false, modifier = Modifier.weight(1f)) }
    }
}

@Composable
private fun MenuChoice(label: String, selected: Boolean, onClick: () -> Unit) {
    DropdownMenuItem(
        text = { Text(label) }, onClick = onClick,
        trailingIcon = if (selected) ({ Icon(Icons.Outlined.Check, contentDescription = tr("Selected"), modifier = Modifier.size(18.dp)) }) else null
    )
}

private fun utcDay(ms: Long): LocalDate = Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate()

private fun spanLabel(span: DateSpan): String {
    val format = DateTimeFormatter.ofPattern("d MMM yyyy", Lang.locale)
    return if (span.first == span.last) span.first.format(format) else span.first.format(format) + " – " + span.last.format(format)
}

/** Pick CSV, KML or GeoJSON, with a hint of what opens each. */
@Composable
fun ExportFormatDialog(count: Int, onPick: (ExportFormat) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(trn(count, "Export {0} location", "Export {0} locations")) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                ExportFormat.entries.forEach { f ->
                    ListItem(
                        headlineContent = { Text(f.label) },
                        supportingContent = { Text(f.hint) },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        modifier = Modifier.clickable { onPick(f) }
                    )
                }
                Text(
                    tr("Includes time, coordinates, place, note, project and each photo's SHA-256. Photos themselves are not included."),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = Spacing.S)
                )
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Cancel")) } }
    )
}

/** Export/report progress, failure, or the ready file. */
@Composable
fun ExportProgressDialog(state: ExportState, onShare: (ExportState.Ready) -> Unit, onDismiss: () -> Unit) {
    when (state) {
        ExportState.Idle -> Unit
        is ExportState.Working -> AlertDialog(
            onDismissRequest = {},
            icon = { if (!state.stamping) Icon(Icons.Outlined.PictureAsPdf, contentDescription = null) },
            title = { Text(state.label) },
            text = {
                Column {
                    if (state.total > 0) {
                        LinearProgressIndicator(progress = { state.done / state.total.toFloat() }, modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.size(Spacing.S))
                        Text(if (state.stamping) tr("{0} of {1} photos", state.done, state.total) else tr("{0} of {1} photos, each re-verified", state.done, state.total), style = MaterialTheme.typography.bodySmall)
                    } else {
                        LinearProgressIndicator(Modifier.fillMaxWidth())
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Cancel")) } }
        )
        is ExportState.Failed -> AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(tr("Export failed")) },
            text = { Text(state.message) },
            confirmButton = { TextButton(onClick = onDismiss) { Text(tr("Close")) } }
        )
        is ExportState.Ready -> AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(tr("Ready")) },
            text = { Text(tr("{0} is ready to share or save.", state.title)) },
            confirmButton = { TextButton(onClick = { onShare(state) }) { Text(tr("Share or save")) } },
            dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Close")) } }
        )
    }
}

/** Move the selected photos into a project (or out of all projects), or a new one. */
@Composable
fun MoveToProjectDialog(
    projects: List<ProjectWithCount>,
    count: Int,
    onMove: (Long?) -> Unit,
    onCreate: suspend (String) -> String?,
    onDismiss: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var creating by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(trn(count, "Move {0} photo", "Move {0} photos")) },
        text = {
            Column {
                LazyColumn(Modifier.heightIn(max = 300.dp)) {
                    items(projects.filter { !it.archived }, key = { it.id }) { p ->
                        ListItem(
                            leadingContent = { Icon(Icons.Outlined.Folder, contentDescription = null) },
                            headlineContent = { Text(p.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                            modifier = Modifier.clickable { onMove(p.id) }
                        )
                    }
                    item {
                        ListItem(
                            leadingContent = { Icon(Icons.Outlined.FolderOff, contentDescription = null) },
                            headlineContent = { Text(tr("No project")) },
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                            modifier = Modifier.clickable { onMove(null) }
                        )
                    }
                }
                HorizontalDivider()
                if (creating) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it.take(80); error = null },
                        label = { Text(tr("New project name")) },
                        isError = error != null,
                        supportingText = { error?.let { Text(it) } },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().padding(top = Spacing.S)
                    )
                } else {
                    TextButton(onClick = { creating = true }) {
                        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(Spacing.S))
                        Text(tr("New project"))
                    }
                }
            }
        },
        confirmButton = {
            if (creating) TextButton(onClick = { scope.launchSafely(tag = "Projects") { error = onCreate(name); if (error == null) onDismiss() } }) { Text(tr("Create and move")) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Cancel")) } }
    )
}

/** Rename, archive or delete projects. Deleting never deletes photos. */
@Composable
fun ManageProjectsDialog(
    projects: List<ProjectWithCount>,
    onRename: (Long, String) -> Unit,
    onArchive: (Long, Boolean) -> Unit,
    onDelete: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    var renaming by remember { mutableStateOf<ProjectWithCount?>(null) }
    var deleting by remember { mutableStateOf<ProjectWithCount?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("Projects")) },
        text = {
            if (projects.isEmpty()) {
                Text(tr("No projects yet. Create one from the camera screen, under the viewfinder."))
            } else {
                LazyColumn(Modifier.heightIn(max = 380.dp)) {
                    items(projects, key = { it.id }) { p ->
                        Row(Modifier.fillMaxWidth().padding(vertical = Spacing.XS), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(p.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    trn(p.photoCount, "{0} photo", "{0} photos") + if (p.archived) " · archived" else "",
                                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = { renaming = p }) { Icon(Icons.Outlined.Edit, contentDescription = tr("Rename {0}", p.name)) }
                            IconButton(onClick = { onArchive(p.id, !p.archived) }) {
                                Icon(if (p.archived) Icons.Outlined.Unarchive else Icons.Outlined.Archive, contentDescription = if (p.archived) tr("Unarchive") else tr("Archive"))
                            }
                            IconButton(onClick = { deleting = p }) { Icon(Icons.Outlined.Delete, contentDescription = tr("Delete {0}", p.name)) }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(tr("Done")) } }
    )

    renaming?.let { p ->
        var text by remember(p.id) { mutableStateOf(p.name) }
        AlertDialog(
            onDismissRequest = { renaming = null },
            title = { Text(tr("Rename project")) },
            text = { OutlinedTextField(value = text, onValueChange = { text = it.take(80) }, singleLine = true) },
            confirmButton = { TextButton(onClick = { onRename(p.id, text); renaming = null }) { Text(tr("Save")) } },
            dismissButton = { TextButton(onClick = { renaming = null }) { Text(tr("Cancel")) } }
        )
    }
    deleting?.let { p ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            icon = { Icon(Icons.Outlined.Delete, contentDescription = null) },
            title = { Text(tr("Delete {0}?", p.name)) },
            text = { Text(trn(p.photoCount, "Only the project is deleted. Its {0} photo stays in your gallery, without a project.", "Only the project is deleted. Its {0} photos stay in your gallery, without a project.")) },
            confirmButton = { TextButton(onClick = { onDelete(p.id); deleting = null }) { Text(tr("Delete project")) } },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text(tr("Keep")) } }
        )
    }
}

