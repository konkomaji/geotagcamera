package com.geotagcamera.geotagginglocationonphoto.support

import com.geotagcamera.geotagginglocationonphoto.i18n.tr
import com.geotagcamera.geotagginglocationonphoto.ui.theme.MonoDataStyle
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.AttachFile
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
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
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
    var contact by rememberSaveable { mutableStateOf("") }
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

    AppScaffold(title = tr("Report a problem"), onBack = onBack, snackbarHostState = snackbar) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                // The scaffold padding already holds the keyboard inset; do not add it twice.
                .consumeWindowInsets(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.L, vertical = Spacing.S),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(Modifier.fillMaxWidth().widthIn(max = 640.dp)) {
                Text(
                    tr("Goes straight to the developer, through the app's website (konkomaji.com). You choose what is included, and nothing is sent until you press Send."),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.size(Spacing.L))
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    ProblemReport.Kind.entries.forEachIndexed { i, k ->
                        SegmentedButton(
                            selected = kind == k,
                            onClick = { kind = k },
                            shape = SegmentedButtonDefaults.itemShape(i, ProblemReport.Kind.entries.size),
                            icon = {},
                            label = { Text(tr(k.label), maxLines = 1) }
                        )
                    }
                }
                Spacer(Modifier.size(Spacing.M))
                OutlinedTextField(
                    value = message,
                    onValueChange = { message = it.take(4000) },
                    label = { Text(if (kind == ProblemReport.Kind.PROBLEM) tr("What happened, and what did you expect?") else tr("Your message")) },
                    minLines = 5,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 140.dp)
                )
                Spacer(Modifier.size(Spacing.S))
                OutlinedTextField(
                    value = contact,
                    onValueChange = { contact = it.take(200) },
                    label = { Text(tr("Your email, if you'd like a reply (optional)")) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.size(Spacing.S))
                Check(tr("Include device details"), ProblemReport.deviceInfo(context).replace("\n", " · "), includeDevice) { includeDevice = it }
                Check(tr("Attach app log"), tr("Recent messages from this app only. Map tile addresses are removed."), includeLog) { includeLog = it }
                if (crash != null) Check(tr("Include crash details"), tr("From the last time the app closed unexpectedly."), includeCrash) { includeCrash = it }
                if (crash != null && includeCrash) Text(
                    crash.orEmpty(),
                    style = MonoDataStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth().heightIn(max = 160.dp).verticalScroll(rememberScrollState())
                )
                Spacer(Modifier.size(Spacing.S))
                attachments.forEach { a ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            if (a.mime.startsWith("video/")) Icons.Outlined.Videocam else Icons.Outlined.Image,
                            contentDescription = null, modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.size(Spacing.M))
                        Text(a.label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        IconButton(onClick = { viewModel.remove(a) }) {
                            Icon(Icons.Outlined.Close, contentDescription = tr("Remove {0}", a.label))
                        }
                    }
                }
                OutlinedButton(
                    onClick = {
                        if (!picker.tryLaunch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))) tellNoPicker(context)
                    },
                    enabled = sentId == null && attachments.size < ReportAttachments.MAX_IMAGES + ReportAttachments.MAX_VIDEOS,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Outlined.AttachFile, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(Spacing.S))
                    Text(tr("Add screenshot or screen recording"))
                }
                Text(
                    tr("Screenshots are resized and their hidden data (including GPS) removed before sending. Up to {0} screenshots and one recording of up to {1} MB. Screen recordings are fine; a video from the camera may contain where it was filmed. Attachments go with Send report only.", ReportAttachments.MAX_IMAGES, ReportAttachments.MAX_VIDEO_BYTES / 1024 / 1024),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = Spacing.XS)
                )
                Text(
                    tr("Never included: your photos, locations or capture list."),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = Spacing.S)
                )
                if (sentId != null) {
                    Text(
                        if (sentHasThread) tr("Sent. Thank you, the developer reads every report. You'll get a notification when they answer, and can reply under Settings > Help and reports. Reference: {0}", sentId)
                        else tr("Sent. Thank you, the developer reads every report. Reference: {0}", sentId),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(vertical = Spacing.S)
                    )
                    if (sentHasThread) {
                        androidx.compose.material3.TextButton(onClick = { onOpenThread(sentId) }) { Text(tr("Open conversation")) }
                    }
                }
                Button(
                    onClick = {
                        viewModel.send(kind, message, includeDevice, if (includeCrash) crash else null, includeLog, contact, clearCrash = crash != null)
                    },
                    enabled = !sending && sentId == null && message.trim().length >= 5,
                    modifier = Modifier.fillMaxWidth().padding(top = Spacing.S)
                ) {
                    if (sending) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                    Spacer(Modifier.size(Spacing.S))
                    Text(if (sending) tr("Sending") else tr("Send report"))
                }
                OutlinedButton(
                    onClick = {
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
                                snackbar.showSnackbar(tr("No email app found. Copy the report, or use GitHub instead."))
                            }
                        }
                    },
                    enabled = message.trim().length >= 5,
                    modifier = Modifier.fillMaxWidth().padding(top = Spacing.S)
                ) {
                    Text(tr("Send with my email app instead"))
                }
                if (noEmailApp) {
                    OutlinedButton(
                        onClick = {
                            ProblemReport.copyToClipboard(
                                context,
                                ProblemReport.subject(kind, message.ifBlank { kind.label }),
                                ProblemReport.body(context, message, includeDevice, if (includeCrash) crash else null)
                            )
                            if (crash != null) CrashCatcher.clear(context)
                            scope.launch { snackbar.showSnackbar(tr("Report copied. Paste it into an email to {0}.", ProblemReport.EMAIL)) }
                        },
                        enabled = message.trim().length >= 5,
                        modifier = Modifier.fillMaxWidth().padding(top = Spacing.S)
                    ) {
                        Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.size(Spacing.S))
                        Text(tr("Copy report"))
                    }
                }
                OutlinedButton(
                    onClick = { ProblemReport.openIssues(context, ProblemReport.issueUrl(kind, message, includeDevice, context)) },
                    modifier = Modifier.fillMaxWidth().padding(top = Spacing.S)
                ) {
                    Text(tr("Report on GitHub instead"))
                }
                Text(
                    tr("GitHub issues are public. Crash details and logs are never added there."),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = Spacing.XS)
                )
            }
        }
    }
}

@Composable
private fun Check(title: String, detail: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .toggleable(value = checked, onValueChange = onChange, role = Role.Checkbox)
            .padding(vertical = Spacing.XS),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(checked = checked, onCheckedChange = null)
        Spacer(Modifier.size(Spacing.M))
        Column {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
