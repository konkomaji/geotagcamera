package com.geotagcamera.geotagginglocationonphoto.support

import androidx.compose.ui.text.style.TextAlign
import com.geotagcamera.geotagginglocationonphoto.ui.common.MainButton
import com.geotagcamera.geotagginglocationonphoto.ui.common.Ask
import com.geotagcamera.geotagginglocationonphoto.i18n.Lang
import com.geotagcamera.geotagginglocationonphoto.i18n.tr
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.geotagcamera.geotagginglocationonphoto.ui.common.AppScaffold
import com.geotagcamera.geotagginglocationonphoto.ui.theme.Spacing
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.DateFormat
import java.util.Date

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
                items(thread.messages) { m -> Bubble(m) }
                item {
                    Text(
                        tr("Only this phone can read this conversation. Reference: {0}", thread.id),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.L, vertical = Spacing.S)
                    )
                }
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
            if (thread.gone) {
                Text(
                    tr("This conversation has ended on the server. Send a new report if you need more help."),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(Spacing.L)
                )
            } else {
                Column(Modifier.fillMaxWidth().padding(start = Spacing.L, end = Spacing.L, bottom = Spacing.L), Arrangement.spacedBy(Spacing.M)) {
                    OutlinedTextField(
                        value = draft,
                        onValueChange = { draft = it.take(4000) },
                        placeholder = { Text(if (thread.closed) tr("Write to reopen") else tr("Write a reply")) },
                        modifier = Modifier.fillMaxWidth(),
                        maxLines = 5
                    )
                    MainButton(
                        if (sending) tr("Sending") else tr("Send reply"),
                        {
                            sending = true
                            scope.launch {
                                when (val r = ReportThreads.reply(context, id, draft)) {
                                    is ReportThreads.Outcome.Checked -> draft = ""
                                    is ReportThreads.Outcome.Rejected -> snackbar.showSnackbar(r.message)
                                    ReportThreads.Outcome.Offline -> snackbar.showSnackbar(tr("No connection. Your reply was not sent."))
                                }
                                sending = false
                            }
                        },
                        enabled = !sending && draft.trim().length >= 2
                    )
                }
            }
        }
    }

    if (confirmDelete) Ask(
        tr("Remove this conversation?"),
        tr("It leaves this phone, and you will not get more answers to it. The developer keeps a copy for a limited time."),
        { confirmDelete = false }, tr("Keep"), main = tr("Remove"), danger = true,
        onMain = {
            confirmDelete = false
            // Application context: the write outlives this screen, which closes right away.
            val app = context.applicationContext
            scope.launch(Dispatchers.IO) { ReportThreads.remove(app, id) }
            onBack()
        }
    )
}

@Composable
private fun Bubble(m: ReportThreads.Message) {
    val dev = m.fromDeveloper
    Row(Modifier.fillMaxWidth().padding(vertical = Spacing.XS), horizontalArrangement = if (dev) Arrangement.Start else Arrangement.End) {
        Surface(
            color = if (dev) MaterialTheme.colorScheme.surfaceContainer else MaterialTheme.colorScheme.surfaceContainerHighest,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.widthIn(max = 320.dp)
        ) {
            Column(Modifier.padding(horizontal = Spacing.M, vertical = Spacing.S)) {
                Text(m.text, style = MaterialTheme.typography.bodyMedium)
                Text(
                    (if (dev) tr("Developer") else tr("You")) + ", " + DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, Lang.locale).format(Date(m.atEpochSec * 1000)),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = Spacing.XS)
                )
            }
        }
    }
}
