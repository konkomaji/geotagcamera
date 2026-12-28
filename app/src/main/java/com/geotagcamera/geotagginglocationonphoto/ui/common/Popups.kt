package com.geotagcamera.geotagginglocationonphoto.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.geotagcamera.geotagginglocationonphoto.i18n.tr
import kotlinx.coroutines.launch

/** A question or a warning, in the middle of the page. [danger] = the main button destroys something. */
@Composable
fun Ask(
    title: String,
    text: String?,
    onDismiss: () -> Unit,
    quiet: String? = null,
    onQuiet: () -> Unit = onDismiss,
    main: String? = null,
    onMain: () -> Unit = {},
    danger: Boolean = false,
    mainEnabled: Boolean = true,
    content: (@Composable ColumnScope.() -> Unit)? = null
) {
    Dialog(onDismiss, DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            Modifier.padding(24.dp).widthIn(max = 480.dp).fillMaxWidth(), RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.background, contentColor = MaterialTheme.colorScheme.onBackground
        ) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(20.dp)) {
                PopupTitle(title, text)
                if (content != null) Column(Modifier.padding(top = 16.dp), content = content)
                PopupButtons(quiet, onQuiet, main, onMain, danger, mainEnabled)
            }
        }
    }
}

/**
 * Choices that rise from the bottom. `close` in [content] slides the sheet away first and
 * then runs what was chosen, so nothing opens on top of a sheet that is still there.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Rise(title: String, onDismiss: () -> Unit, text: String? = null, content: @Composable ColumnScope.(close: (then: () -> Unit) -> Unit) -> Unit) {
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    ModalBottomSheet(
        onDismiss, sheetState = sheet, shape = SheetShape,
        containerColor = MaterialTheme.colorScheme.background, contentColor = MaterialTheme.colorScheme.onBackground, dragHandle = { Grab() }
    ) {
        Column(Modifier.verticalScroll(rememberScrollState()).imePadding().padding(bottom = 16.dp)) {
            Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp)) { PopupTitle(title, text) }
            content { then -> scope.launch { sheet.hide() }.invokeOnCompletion { if (it == null) { onDismiss(); then() } } }
        }
    }
}

internal val SheetShape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)

@Composable
internal fun Grab() {
    Box(Modifier.padding(vertical = 12.dp).size(36.dp, 4.dp).background(MaterialTheme.colorScheme.outlineVariant, CircleShape))
}

@Composable
internal fun PopupTitle(title: String, text: String?) {
    Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
    if (text != null) Text(
        text, Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

/** Two buttons of the same size, or one wide one. */
@Composable
internal fun PopupButtons(quiet: String?, onQuiet: () -> Unit, main: String?, onMain: () -> Unit, danger: Boolean = false, mainEnabled: Boolean = true) {
    if (quiet == null && main == null) return
    Row(Modifier.padding(top = 20.dp).height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        if (quiet != null) MainButton(quiet, onQuiet, Modifier.weight(1f).fillMaxHeight(), quiet = true)
        if (main != null) MainButton(main, onMain, Modifier.weight(1f).fillMaxHeight(), enabled = mainEnabled, danger = danger)
    }
}

/** One choice in a [Rise]. */
@Composable
fun RiseRow(
    icon: ImageVector, title: String, detail: String? = null, chosen: Boolean = false, enabled: Boolean = true,
    trailing: (@Composable () -> Unit)? = null, onClick: () -> Unit
) {
    ListItem(
        leadingContent = { Icon(icon, contentDescription = null) },
        headlineContent = { Text(title) },
        supportingContent = detail?.let { { Text(it) } },
        trailingContent = if (chosen) ({ Icon(Icons.Outlined.Check, contentDescription = tr("Selected"), tint = MaterialTheme.colorScheme.onSurface) }) else trailing,
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.clickable(enabled = enabled, role = Role.Button, onClick = onClick)
    )
}
