package com.geotagcamera.geotagginglocationonphoto.ui.capture

import com.geotagcamera.geotagginglocationonphoto.ui.gallery.NewProject
import com.geotagcamera.geotagginglocationonphoto.ui.common.MainButton
import com.geotagcamera.geotagginglocationonphoto.ui.common.RiseRow
import com.geotagcamera.geotagginglocationonphoto.ui.common.Rise
import com.geotagcamera.geotagginglocationonphoto.i18n.tr
import com.geotagcamera.geotagginglocationonphoto.i18n.trn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FolderOff
import androidx.compose.material.icons.automirrored.outlined.StickyNote2
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.geotagcamera.geotagginglocationonphoto.data.CapturePreferences
import com.geotagcamera.geotagginglocationonphoto.data.ProjectEntity
import com.geotagcamera.geotagginglocationonphoto.data.ProjectWithCount
import com.geotagcamera.geotagginglocationonphoto.ui.theme.ChromeTokens

/**
 * The "what is this shot for" row under the viewfinder: active project and
 * the sticky note. Both are optional; when empty they read as quiet prompts.
 */
@Composable
fun CaptureContextRow(project: ProjectEntity?, note: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .widthIn(max = 420.dp)
            .clip(RoundedCornerShape(50))
            .border(BorderStroke(1.dp, ChromeTokens.GlassBorder), RoundedCornerShape(50))
            .background(ChromeTokens.Glass)
            .clickable(onClickLabel = tr("Change project and note"), onClick = onClick)
            .heightIn(min = 44.dp)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Pill(if (project != null) Icons.Outlined.Folder else Icons.Outlined.FolderOff, project?.name ?: tr("No project"), project != null, Modifier.weight(1f, fill = false))
        Spacer(Modifier.width(12.dp))
        Pill(Icons.AutoMirrored.Outlined.StickyNote2, note.ifBlank { tr("Add note") }, note.isNotBlank(), Modifier.weight(1f, fill = false))
    }
}

@Composable
private fun Pill(icon: ImageVector, text: String, active: Boolean, modifier: Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = if (active) ChromeTokens.Ink else ChromeTokens.InkMuted, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(text, color = if (active) ChromeTokens.Ink else ChromeTokens.InkMuted, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Pick the project, write the note, or start a new project, in one sheet. */
@Composable
fun CaptureContextSheet(
    projects: List<ProjectWithCount>,
    activeProjectId: Long?,
    note: String,
    onSelectProject: (Long?) -> Unit,
    onCreateProject: suspend (String) -> String?,
    onNoteChange: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var noteText by remember { mutableStateOf(note) }

    Rise(tr("Project and note"), { onNoteChange(noteText); onDismiss() }) { close ->
        OutlinedTextField(
            value = noteText,
            onValueChange = { noteText = it.take(CapturePreferences.MAX_NOTE_CHARS) },
            label = { Text(tr("Note on every photo")) },
            placeholder = { Text(tr("For example: Pole 12, north wall")) },
            singleLine = true,
            trailingIcon = {
                if (noteText.isNotEmpty()) IconButton(onClick = { noteText = "" }) { Icon(Icons.Outlined.Close, contentDescription = tr("Clear note")) }
            },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { close {} }),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 8.dp)
        )
        RiseRow(Icons.Outlined.FolderOff, tr("No project"), chosen = activeProjectId == null) { onSelectProject(null) }
        projects.filter { !it.archived }.forEach { p ->
            RiseRow(Icons.Outlined.Folder, p.name, trn(p.photoCount, "{0} photo", "{0} photos"), chosen = p.id == activeProjectId) { onSelectProject(p.id) }
        }
        NewProject(tr("Create"), onCreateProject) {}
        MainButton(tr("Done"), { close {} }, Modifier.padding(horizontal = 16.dp).padding(top = 8.dp))
    }
}
