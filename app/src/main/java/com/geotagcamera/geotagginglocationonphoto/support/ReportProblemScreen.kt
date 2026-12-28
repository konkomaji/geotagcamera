package com.geotagcamera.geotagginglocationonphoto.support

import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.clickable
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ListItem
import com.geotagcamera.geotagginglocationonphoto.ui.settings.SwitchRow
import com.geotagcamera.geotagginglocationonphoto.ui.settings.SettingsCard
import com.geotagcamera.geotagginglocationonphoto.ui.common.MainButton
import com.geotagcamera.geotagginglocationonphoto.ui.common.Choices
import com.geotagcamera.geotagginglocationonphoto.ui.common.Ask
import com.geotagcamera.geotagginglocationonphoto.i18n.tr
import com.geotagcamera.geotagginglocationonphoto.ui.theme.MonoDataStyle
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material3.IconButton
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.geotagcamera.geotagginglocationonphoto.ui.common.AppScaffold
import com.geotagcamera.geotagginglocationonphoto.ui.common.tellNoPicker
import com.geotagcamera.geotagginglocationonphoto.ui.common.tryLaunch
import com.geotagcamera.geotagginglocationonphoto.ui.theme.Spacing
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Write a report and hand it to the phone's email app, addressed to the
 * developer. Shows exactly what will be included; nothing is sent from here.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportProblemScreen(
    onBack: () -> Unit,
    fromCrash: Boolean = false,
    onOpenThread: (String) -> Unit = {},
    viewModel: ReportProblemViewModel = viewModel()
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val crash = remember { if (fromCrash) CrashCatcher.pending(context) else null }

    var kind by rememberSaveable { mutableStateOf(ProblemReport.Kind.PROBLEM) }
    var message by rememberSaveable { mutableStateOf(if (crash != null) tr("The app closed unexpectedly. What I was doing:") + " " else "") }
    var includeDevice by rememberSaveable { mutableStateOf(true) }
    var includeLog by rememberSaveable { mutableStateOf(false) }
    var includeCrash by rememberSaveable { mutableStateOf(crash != null) }
    var noEmailApp by rememberSaveable { mutableStateOf(false) }
    // Attachments, the send in flight and its result live in the ViewModel so a
    // rotation neither cancels the upload nor deletes the files it is reading.
    val state by viewModel.state.collectAsStateWithLifecycle()
    val attachments = state.attachments
    val sending = state.sending
    val sentId = state.sentId
    val sentHasThread = state.sentHasThread
    // Asked only after a report is sent: the answer arrives as a notification.
    val askNotifications = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
    ) { }
    LaunchedEffect(viewModel) {
        viewModel.events.collect { e ->
            when (e) {
                is ReportProblemViewModel.Event.Message -> launch { snackbar.showSnackbar(e.text) }
                ReportProblemViewModel.Event.AskNotifications ->
                    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU &&
                        androidx.core.content.ContextCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED
                    ) askNotifications.launch(android.Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }
    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(ReportAttachments.MAX_IMAGES + ReportAttachments.MAX_VIDEOS)
    ) { uris -> viewModel.addPicked(uris) }

    AppScaffold(title = tr("Write to the developer"), onBack = onBack, snackbarHostState = snackbar) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                // The scaffold padding already holds the keyboard inset; do not add it twice.
                .consumeWindowInsets(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(start = Spacing.L, end = Spacing.L, bottom = Spacing.XL),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(Modifier.fillMaxWidth().widthIn(max = 640.dp), Arrangement.spacedBy(Spacing.L)) {
                Choices(ProblemReport.Kind.entries, kind, label = { tr(it.label) }, onPick = { kind = it })
                OutlinedTextField(
                    value = message,
                    onValueChange = { message = it.take(4000) },
                    label = { Text(if (kind == ProblemReport.Kind.PROBLEM) tr("What happened? What did you expect?") else tr("Your message")) },
                    minLines = 5,
                    modifier = Modifier.fillMaxWidth()
                )
                SettingsCard {
                    attachments.forEach { a ->
                        ListItem(
                            leadingContent = { Icon(if (a.mime.startsWith("video/")) Icons.Outlined.Videocam else Icons.Outlined.Image, contentDescription = null) },
                            headlineContent = { Text(a.label) },
                            trailingContent = { IconButton(onClick = { viewModel.remove(a) }) { Icon(Icons.Outlined.Close, contentDescription = tr("Remove {0}", a.label)) } },
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent)
                        )
                    }
                    if (attachments.size < ReportAttachments.MAX_IMAGES + ReportAttachments.MAX_VIDEOS) ListItem(
                        leadingContent = { Icon(Icons.Outlined.Image, contentDescription = null) },
                        headlineContent = { Text(tr("Add a screenshot or recording")) },
                        supportingContent = {
                            Text(tr("Hidden location data is removed from screenshots. A video from the camera may show where it was filmed. Up to {0} pictures and one video of {1} MB", ReportAttachments.MAX_IMAGES, ReportAttachments.MAX_VIDEO_BYTES / 1024 / 1024))
                        },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        modifier = Modifier.clickable(enabled = !sending && sentId == null, role = Role.Button) {
                            if (!picker.tryLaunch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))) tellNoPicker(context)
                        }
                    )
                }
                SettingsCard(tr("Send with it")) {
                    SwitchRow(tr("Phone model and app version"), if (includeDevice) ProblemReport.deviceInfo(context).trim().replace("\n", ", ") else null, includeDevice) { includeDevice = it }
                    SwitchRow(tr("App log"), tr("Recent messages from this app only"), includeLog) { includeLog = it }
                    if (crash != null) {
                        SwitchRow(tr("Crash details"), tr("From the last time the app closed by mistake"), includeCrash) { includeCrash = it }
                        if (includeCrash) Text(
                            crash, style = MonoDataStyle, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).heightIn(max = 160.dp).verticalScroll(rememberScrollState())
                        )
                    }
                }
                Text(
                    tr("Your photos and places are never included. Nothing is sent before you press Send. It goes to the developer through konkomaji.com."),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 4.dp)
                )
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.M)) {
                    val ready = message.trim().length >= 5
                    MainButton(
                        if (sending) tr("Sending") else tr("Send"),
                        { viewModel.send(kind, message, includeDevice, if (includeCrash) crash else null, includeLog, "", clearCrash = crash != null) },
                        enabled = !sending && sentId == null && ready
                    )
                    MainButton(
                        tr("Use my email app"),
                        {
                            scope.launch {
                                val log = if (includeLog) withContext(Dispatchers.IO) { ProblemReport.captureLog(context) } else null
                                val sent = ProblemReport.send(
                                    context,
                                    ProblemReport.subject(kind, message.ifBlank { kind.label }),
                                    ProblemReport.body(context, message, includeDevice, if (includeCrash) crash else null),
                                    log
                                )
                                if (sent) {
                                    if (crash != null) CrashCatcher.clear(context)
                                } else {
                                    noEmailApp = true
                                    snackbar.showSnackbar(tr("No email app found. You can copy the message instead."))
                                }
                            }
                        },
                        quiet = true, enabled = ready
                    )
                    if (noEmailApp) MainButton(
                        tr("Copy the message"),
                        {
                            ProblemReport.copyToClipboard(
                                context,
                                ProblemReport.subject(kind, message.ifBlank { kind.label }),
                                ProblemReport.body(context, message, includeDevice, if (includeCrash) crash else null)
                            )
                            if (crash != null) CrashCatcher.clear(context)
                            scope.launch { snackbar.showSnackbar(tr("Report copied. Paste it into an email to {0}.", ProblemReport.EMAIL)) }
                        },
                        icon = Icons.Outlined.ContentCopy, quiet = true, enabled = ready
                    )
                }
            }
        }
    }

    if (sentId != null) {
        val done = { if (sentHasThread) onOpenThread(sentId) else onBack() }
        Ask(
            tr("Your message is on its way"),
            if (sentHasThread) tr("You get a notification when the developer answers. You can reply in Help and reports.") else tr("Thank you. Reference: {0}", sentId),
            onDismiss = done, main = tr("Done"), onMain = done
        )
    }
}
