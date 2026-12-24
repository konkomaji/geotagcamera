package com.geotagcamera.geotagginglocationonphoto.support

import com.geotagcamera.geotagginglocationonphoto.i18n.Lang
import com.geotagcamera.geotagginglocationonphoto.i18n.tr
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.geotagcamera.geotagginglocationonphoto.ui.common.AppScaffold
import com.geotagcamera.geotagginglocationonphoto.ui.theme.Spacing
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.DateFormat
import java.util.Date

/** Every report sent from this phone, newest activity first, with a dot on unread answers. */
@Composable
fun MyReportsScreen(onBack: () -> Unit, onOpen: (String) -> Unit, onNewReport: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val threads by ReportThreads.threads.collectAsState()
    var refreshing by remember { mutableStateOf(false) }
    // The store is SharedPreferences + JSON: read it off the main thread, render from the StateFlow.
    var loaded by remember { mutableStateOf(false) }

    suspend fun refresh(quiet: Boolean) {
        refreshing = true
        val r = ReportThreads.refresh(context)
        refreshing = false
        if (!quiet) when (r) {
            is ReportThreads.Outcome.Checked -> snackbar.showSnackbar(if (r.newlyAnswered.isEmpty()) tr("No new answers.") else tr("New answer received."))
            is ReportThreads.Outcome.Rejected -> snackbar.showSnackbar(r.message)
            ReportThreads.Outcome.Offline -> snackbar.showSnackbar(tr("No connection. Answers will arrive later."))
        }
    }
    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) { ReportThreads.all(context) }
        loaded = true
        refresh(quiet = true)
    }

    AppScaffold(
        title = tr("My reports"),
        onBack = onBack,
        snackbarHostState = snackbar,
        actions = {
            if (refreshing) CircularProgressIndicator(Modifier.padding(Spacing.M).size(20.dp), strokeWidth = 2.dp)
            else IconButton(onClick = { scope.launch { refresh(quiet = false) } }) { Icon(Icons.Outlined.Refresh, contentDescription = tr("Check for answers")) }
        }
    ) { padding ->
        if (!loaded && threads.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(padding), Alignment.Center) { CircularProgressIndicator() }
            return@AppScaffold
        }
        if (threads.isEmpty()) {
            Column(Modifier.fillMaxSize().padding(padding).padding(Spacing.XL), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                Text(tr("No reports yet"), style = MaterialTheme.typography.titleMedium)
                Text(
                    tr("Reports you send with \"Send report\" appear here. When the developer answers, you get a notification and can reply."),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = Spacing.S)
                )
                TextButton(onClick = onNewReport, modifier = Modifier.padding(top = Spacing.M)) { Text(tr("Write a report")) }
            }
            return@AppScaffold
        }
        LazyColumn(Modifier.fillMaxSize().padding(padding)) {
            items(threads, key = { it.id }) { t ->
                ListItem(
                    headlineContent = {
                        Text(t.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = if (t.unread) FontWeight.SemiBold else FontWeight.Normal)
                    },
                    supportingContent = {
                        val state = when {
                            t.gone -> tr("Ended")
                            t.closed -> tr("Closed")
                            t.developerCount > 0 -> tr("Answered")
                            else -> tr("Waiting for an answer")
                        }
                        Text("${tr(t.kind)} · $state · ${DateFormat.getDateInstance(DateFormat.MEDIUM, Lang.locale).format(Date(t.lastActivityMs))}")
                    },
                    trailingContent = {
                        if (t.unread) Box(Modifier.size(10.dp).background(MaterialTheme.colorScheme.primary, CircleShape).padding(0.dp))
                    },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    modifier = Modifier.clickable { onOpen(t.id) }
                )
                HorizontalDivider(Modifier.padding(start = Spacing.L))
            }
        }
    }
}

/** One conversation: the report, the developer's answers, and a box to write back. */
@Composable
fun ReportThreadScreen(id: String, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val threads by ReportThreads.threads.collectAsState()
    val thread = threads.firstOrNull { it.id == id }
    var loaded by remember { mutableStateOf(false) }
    var draft by rememberSaveable { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    LaunchedEffect(id) {
        withContext(Dispatchers.IO) { ReportThreads.all(context) }
        loaded = true
        ReportThreads.refresh(context)
    }
    LaunchedEffect(thread?.developerCount) {
        if (thread?.unread == true) withContext(Dispatchers.IO) { ReportThreads.markSeen(context, id) }
    }
    LaunchedEffect(thread?.messages?.size) { thread?.messages?.size?.takeIf { it > 0 }?.let { listState.animateScrollToItem(it - 1) } }

    AppScaffold(
        title = thread?.title ?: tr("Report"),
        onBack = onBack,
        snackbarHostState = snackbar,
        actions = {
            if (thread != null) IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Outlined.Delete, contentDescription = tr("Remove from this phone")) }
        }
    ) { padding ->
        if (thread == null) {
            Box(Modifier.fillMaxSize().padding(padding), Alignment.Center) {
                if (loaded) Text(tr("This report is no longer on this phone.")) else CircularProgressIndicator()
            }
            return@AppScaffold
        }
        Column(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding).imePadding()) {
            LazyColumn(state = listState, modifier = Modifier.weight(1f).fillMaxWidth(), contentPadding = androidx.compose.foundation.layout.PaddingValues(Spacing.L)) {
                item {
                    Text(
                        tr("Reference {0}. Only this phone can read this conversation.", thread.id),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = Spacing.S)
                    )
                }
                items(thread.messages) { m -> Bubble(m) }
                if (thread.developerCount == 0 && !thread.gone) {
                    item {
                        Text(
                            tr("Sent. You'll get a notification when the developer answers."),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = Spacing.S)
                        )
                    }
                }
            }
            HorizontalDivider()
            if (thread.gone) {
                Text(
                    tr("This conversation has ended on the server. Send a new report if you need more help."),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(Spacing.L)
                )
            } else {
                Row(Modifier.fillMaxWidth().padding(Spacing.S), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = draft,
                        onValueChange = { draft = it.take(4000) },
                        placeholder = { Text(if (thread.closed) tr("Write to reopen") else tr("Write a reply")) },
                        modifier = Modifier.weight(1f),
                        maxLines = 5
                    )
                    IconButton(
                        enabled = !sending && draft.trim().length >= 2,
                        onClick = {
                            sending = true
                            scope.launch {
                                when (val r = ReportThreads.reply(context, id, draft)) {
                                    is ReportThreads.Outcome.Checked -> draft = ""
                                    is ReportThreads.Outcome.Rejected -> snackbar.showSnackbar(r.message)
                                    ReportThreads.Outcome.Offline -> snackbar.showSnackbar(tr("No connection. Your reply was not sent."))
                                }
                                sending = false
                            }
                        }
                    ) {
                        if (sending) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                        else Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = tr("Send reply"))
                    }
                }
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(tr("Remove this conversation?")) },
            text = { Text(tr("It is removed from this phone and you will not get further answers to it. The developer keeps their copy until it expires.")) },
            confirmButton = { TextButton(onClick = {
                confirmDelete = false
                // Application context: the write outlives this screen, which closes right away.
                val app = context.applicationContext
                scope.launch(Dispatchers.IO) { ReportThreads.remove(app, id) }
                onBack()
            }) { Text(tr("Remove")) } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(tr("Cancel")) } }
        )
    }
}

@Composable
private fun Bubble(m: ReportThreads.Message) {
    val dev = m.fromDeveloper
    Row(Modifier.fillMaxWidth().padding(vertical = Spacing.XS), horizontalArrangement = if (dev) Arrangement.Start else Arrangement.End) {
        Surface(
            color = if (dev) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.widthIn(max = 320.dp)
        ) {
            Column(Modifier.padding(horizontal = Spacing.M, vertical = Spacing.S)) {
                Text(
                    (if (dev) tr("Developer") else tr("You")) + " · " + DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, Lang.locale).format(Date(m.atEpochSec * 1000)),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(m.text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = Spacing.XXS))
            }
        }
    }
}
