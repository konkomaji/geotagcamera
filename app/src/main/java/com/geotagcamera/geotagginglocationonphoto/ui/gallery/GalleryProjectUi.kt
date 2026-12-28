package com.geotagcamera.geotagginglocationonphoto.ui.gallery

import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Tune
import com.geotagcamera.geotagginglocationonphoto.ui.common.PopupButtons
import com.geotagcamera.geotagginglocationonphoto.ui.common.MainButton
import com.geotagcamera.geotagginglocationonphoto.ui.common.Choices
import com.geotagcamera.geotagginglocationonphoto.ui.common.RiseRow
import com.geotagcamera.geotagginglocationonphoto.ui.common.Rise
import com.geotagcamera.geotagginglocationonphoto.ui.common.Ask
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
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
import com.geotagcamera.geotagginglocationonphoto.util.launchSafely
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FolderOff
import androidx.compose.material.icons.outlined.Unarchive
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
        modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.L).focusRequester(focus)
    )
}

/** The chosen chip is filled with ink, so it is clear at a glance. */
@Composable
private fun chipColors() = MaterialTheme.colorScheme.let {
    FilterChipDefaults.filterChipColors(
        selectedContainerColor = it.onBackground, selectedLabelColor = it.background, selectedLeadingIconColor = it.background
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
    val plain = dates.preset == DatePreset.ANY && newestFirst
    Row(Modifier.fillMaxWidth().padding(horizontal = Spacing.L), verticalAlignment = Alignment.CenterVertically) {
        FilterChip(
            colors = chipColors(), selected = !plain,
            onClick = { menu = true },
            label = {
                if (dates.preset == DatePreset.ANY) Icon(Icons.Outlined.Tune, contentDescription = tr("Date and order"), modifier = Modifier.size(18.dp))
                else Text(
                    dates.span?.let { spanLabel(it) } ?: tr(dates.preset.label),
                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 150.dp)
                )
            },
            leadingIcon = if (dates.preset == DatePreset.ANY) null else ({ Icon(Icons.Outlined.Tune, contentDescription = tr("Date and order"), modifier = Modifier.size(18.dp)) })
        )
        Spacer(Modifier.width(Spacing.S))
        LazyRow(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(Spacing.S)) {
            item { FilterChip(colors = chipColors(), selected = filter == GalleryFilter.All, onClick = { onFilter(GalleryFilter.All) }, label = { Text(tr("All")) }) }
            items(projects.filter { !it.archived || (filter as? GalleryFilter.Project)?.id == it.id }, key = { it.id }) { p ->
                FilterChip(
                    colors = chipColors(), selected = (filter as? GalleryFilter.Project)?.id == p.id,
                    onClick = { onFilter(GalleryFilter.Project(p.id)) },
                    label = { Text(p.name, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 180.dp)) }
                )
            }
            if (projects.isNotEmpty()) item {
                FilterChip(colors = chipColors(), selected = filter == GalleryFilter.Unfiled, onClick = { onFilter(GalleryFilter.Unfiled) }, label = { Text(tr("No project")) })
            }
        }
    }

    if (menu) Rise(tr("Date and order"), { menu = false }) { close ->
        Choices(
            listOf(true, false), newestFirst, Modifier.padding(horizontal = 16.dp).padding(bottom = 8.dp),
            label = { if (it) tr("Newest first") else tr("Oldest first") }, onPick = onNewestFirst
        )
        DatePreset.entries.forEach { preset ->
            RiseRow(Icons.Outlined.CalendarToday, tr(preset.label), if (preset == DatePreset.CUSTOM) dates.span?.let { spanLabel(it) } else null, chosen = preset == dates.preset) {
                if (preset == DatePreset.CUSTOM) close { pickDates = true } else onDates(DateChoice(preset))
            }
        }
        MainButton(tr("Show photos"), { close {} }, Modifier.padding(horizontal = 16.dp).padding(top = 8.dp))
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

private fun utcDay(ms: Long): LocalDate = Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate()

private fun spanLabel(span: DateSpan): String {
    val format = DateTimeFormatter.ofPattern("d MMM yyyy", Lang.locale)
    return if (span.first == span.last) span.first.format(format) else span.first.format(format) + " – " + span.last.format(format)
}

/** Pick CSV, KML or GeoJSON, with a hint of what opens each. */
@Composable
fun ExportFormatDialog(count: Int, onPick: (ExportFormat) -> Unit, onDismiss: () -> Unit) {
    Rise(
        trn(count, "Export {0} location", "Export {0} locations"), onDismiss,
        tr("Time, position, place, note, project and SHA-256 of each photo. The photos are not included.")
    ) { close ->
        ExportFormat.entries.forEach { f ->
            RiseRow(if (f == ExportFormat.CSV) Icons.Outlined.Description else Icons.Outlined.Map, f.label, tr(f.hint)) { close { onPick(f) } }
        }
    }
}

/** Export/report progress, failure, or the ready file. */
@Composable
fun ExportProgressDialog(state: ExportState, onShare: (ExportState.Ready) -> Unit, onDismiss: () -> Unit) {
    when (state) {
        ExportState.Idle -> Unit
        is ExportState.Working -> Ask(
            state.label,
            when {
                state.total <= 0 -> null
                state.stamping -> tr("{0} of {1} photos", state.done, state.total)
                else -> tr("Checking photo {0} of {1}.", state.done, state.total)
            },
            onDismiss = {}, quiet = tr("Cancel"), onQuiet = onDismiss
        ) {
            if (state.total > 0) LinearProgressIndicator(progress = { state.done / state.total.toFloat() }, modifier = Modifier.fillMaxWidth())
            else LinearProgressIndicator(Modifier.fillMaxWidth())
        }
        is ExportState.Failed -> Ask(tr("The file was not made"), state.message, onDismiss, main = tr("Close"), onMain = onDismiss)
        is ExportState.Ready -> Rise(tr("Your file is ready"), onDismiss, state.title) { close ->
            Column(Modifier.padding(horizontal = 16.dp)) {
                PopupButtons(tr("Close"), { close {} }, tr("Share or save"), { onShare(state) })
            }
        }
    }
}

/** The last row of a list of projects: it opens into a field for the name. */
@Composable
internal fun NewProject(button: String, onCreate: suspend (String) -> String?, onDone: () -> Unit) {
    val scope = rememberCoroutineScope()
    var open by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    if (!open) RiseRow(Icons.Outlined.Add, tr("New project")) { open = true }
    else Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        val focus = remember { FocusRequester() }
        LaunchedEffect(Unit) { focus.requestFocus() }
        OutlinedTextField(
            value = name, onValueChange = { name = it.take(80); error = null }, label = { Text(tr("New project name")) },
            isError = error != null, supportingText = error?.let { { Text(it) } }, singleLine = true, modifier = Modifier.fillMaxWidth().focusRequester(focus)
        )
        PopupButtons(
            tr("Cancel"), { open = false; name = ""; error = null },
            button, { scope.launchSafely(tag = "Projects") { error = onCreate(name); if (error == null) { open = false; name = ""; onDone() } } }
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
    Rise(trn(count, "Move {0} photo", "Move {0} photos"), onDismiss) { close ->
        projects.filter { !it.archived }.forEach { p -> RiseRow(Icons.Outlined.Folder, p.name) { close { onMove(p.id) } } }
        RiseRow(Icons.Outlined.FolderOff, tr("No project")) { close { onMove(null) } }
        NewProject(tr("Create and move"), onCreate, onDismiss)
    }
}

/** Rename, archive or delete projects. Deleting never deletes photos. */
@Composable
fun ManageProjectsDialog(
    projects: List<ProjectWithCount>,
    onRename: (Long, String) -> Unit,
    onArchive: (Long, Boolean) -> Unit,
    onDelete: (Long) -> Unit,
    onCreate: suspend (String) -> String?,
    onDismiss: () -> Unit
) {
    var chosen by remember { mutableStateOf<ProjectWithCount?>(null) }
    var renaming by remember { mutableStateOf<ProjectWithCount?>(null) }
    var deleting by remember { mutableStateOf<ProjectWithCount?>(null) }
    Rise(tr("Projects"), onDismiss) {
        projects.forEach { p ->
            val photos = trn(p.photoCount, "{0} photo", "{0} photos")
            RiseRow(
                Icons.Outlined.Folder, p.name, if (p.archived) tr("{0}, archived", photos) else photos,
                trailing = { Icon(Icons.Outlined.MoreVert, contentDescription = null) }
            ) { chosen = p }
        }
        NewProject(tr("Create"), onCreate) {}
    }

    chosen?.let { p ->
        Rise(p.name, { chosen = null }) { close ->
            RiseRow(Icons.Outlined.Edit, tr("Rename")) { close { renaming = p } }
            RiseRow(if (p.archived) Icons.Outlined.Unarchive else Icons.Outlined.Archive, if (p.archived) tr("Unarchive") else tr("Archive")) { close { onArchive(p.id, !p.archived) } }
            RiseRow(Icons.Outlined.Delete, tr("Delete project")) { close { deleting = p } }
        }
    }
    renaming?.let { p ->
        var text by remember(p.id) { mutableStateOf(p.name) }
        Ask(
            tr("Rename project"), null, { renaming = null }, tr("Cancel"),
            main = tr("Save"), onMain = { onRename(p.id, text); renaming = null }, mainEnabled = text.isNotBlank()
        ) { OutlinedTextField(value = text, onValueChange = { text = it.take(80) }, label = { Text(tr("Name")) }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
    }
    deleting?.let { p ->
        Ask(
            tr("Delete {0}?", p.name),
            trn(p.photoCount, "Its {0} photo stays in the gallery, without a project.", "Its {0} photos stay in the gallery, without a project."),
            { deleting = null }, tr("Keep"), main = tr("Delete project"), onMain = { onDelete(p.id); deleting = null }, danger = true
        )
    }
}
