package com.geotagcamera.geotagginglocationonphoto.ui.detail

import coil.request.ImageRequest
import com.geotagcamera.geotagginglocationonphoto.ui.common.thumbnailKey
import com.geotagcamera.geotagginglocationonphoto.i18n.Lang
import com.geotagcamera.geotagginglocationonphoto.i18n.tr
import com.geotagcamera.geotagginglocationonphoto.ui.common.rememberDeviceKey
import com.geotagcamera.geotagginglocationonphoto.util.AppErrors
import android.app.Activity
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Draw
import androidx.compose.material.icons.outlined.Business
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.automirrored.outlined.Notes
import androidx.compose.material.icons.outlined.BrokenImage
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.LocationCity
import androidx.compose.material.icons.outlined.Terrain
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.ClipEntry
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.geotagcamera.geotagginglocationonphoto.data.MAX_LATER_NOTE_CHARS
import com.geotagcamera.geotagginglocationonphoto.export.ExportFiles
import com.geotagcamera.geotagginglocationonphoto.ui.common.AppScaffold
import com.geotagcamera.geotagginglocationonphoto.ui.common.ProofCard
import java.text.DateFormat
import java.util.Date
import java.util.Locale

@Composable
fun PhotoDetailScreen(
    photoId: Long,
    onBack: () -> Unit,
    /** The photo is gone: close the page, also while a system prompt is still in front. */
    onDeleted: () -> Unit,
    onVerify: (String) -> Unit = {},
    onFullScreen: () -> Unit = {},
    viewModel: PhotoDetailViewModel = viewModel()
) {
    val context = LocalContext.current
    val state by viewModel.state.collectAsStateWithLifecycle()
    val consent by viewModel.deleteConsent.collectAsStateWithLifecycle()
    val deleted by viewModel.deleted.collectAsStateWithLifecycle()
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    val message by viewModel.message.collectAsStateWithLifecycle()
    val noteCopy by viewModel.noteCopy.collectAsStateWithLifecycle()
    val makingCopy by viewModel.makingCopy.collectAsStateWithLifecycle()
    var shareMenu by remember { mutableStateOf(false) }
    // The text being edited; null while the note editor is closed.
    var noteDraft by rememberSaveable { mutableStateOf<String?>(null) }
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(message) { message?.let { snackbar.showSnackbar(it); viewModel.messageShown() } }
    val deviceKey = rememberDeviceKey()

    LaunchedEffect(photoId) { viewModel.load(photoId) }
    LaunchedEffect(deleted) { if (deleted) onDeleted() }
    LaunchedEffect(noteCopy) {
        noteCopy?.let {
            viewModel.noteCopyShared()
            runCatching { ExportFiles.share(context, it, "image/jpeg", tr("Share copy with note")) }
                .onFailure { AppErrors.report(tr("Couldn't open sharing. Try again.")) }
        }
    }
    val consentLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        viewModel.onDeleteConsentResult(result.resultCode == Activity.RESULT_OK)
    }
    LaunchedEffect(consent) {
        // Cleared before launching, so a recreated screen doesn't show the prompt a second time.
        consent?.let {
            viewModel.onDeleteConsentLaunched()
            consentLauncher.launch(IntentSenderRequest.Builder(it).build())
        }
    }

    val photo = state.photo
    AppScaffold(
        title = tr("Photo"),
        onBack = onBack,
        snackbarHostState = snackbar,
        actions = {
            if (photo != null && !state.fileMissing) {
                Box {
                    IconButton(
                        enabled = !makingCopy,
                        onClick = { if (photo.laterNote == null) shareImage(context, photo.filePath) else shareMenu = true }
                    ) {
                        if (makingCopy) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                        else Icon(Icons.Outlined.Share, contentDescription = tr("Share"))
                    }
                    DropdownMenu(expanded = shareMenu, onDismissRequest = { shareMenu = false }) {
                        ShareChoice(tr("Share original"), tr("Can be verified. Without the added note.")) {
                            shareMenu = false
                            shareImage(context, photo.filePath)
                        }
                        ShareChoice(tr("Share with note"), tr("A copy with the note below the photo. Can't be verified.")) {
                            shareMenu = false
                            viewModel.makeNoteCopy()
                        }
                    }
                }
                IconButton(onClick = { confirmDelete = true }) {
                    Icon(Icons.Outlined.Delete, contentDescription = tr("Delete"))
                }
            }
        }
    ) { padding ->
        when {
            state.loading -> Box(Modifier.fillMaxSize().padding(padding), Alignment.Center) { CircularProgressIndicator() }
            photo == null -> Box(Modifier.fillMaxSize().padding(padding).padding(32.dp), Alignment.Center) {
                Text(tr("This photo is no longer available."), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            state.fileMissing -> FileMissing(Modifier.fillMaxSize().padding(padding), onRemove = viewModel::removeEntry)
            else -> Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(padding)
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                AsyncImage(
                    model = remember(photo.filePath) {
                        ImageRequest.Builder(context).data(Uri.parse(photo.filePath)).placeholderMemoryCacheKey(thumbnailKey(photo.filePath)).build()
                    },
                    contentDescription = photo.address ?: tr("Photo"),
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 520.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .clickable(onClickLabel = tr("View full screen"), onClick = onFullScreen)
                )

                state.outcome?.let { ProofCard(it, deviceKey) }

                val lat = state.exifLat ?: photo.latitude
                val lng = state.exifLng ?: photo.longitude
                DetailsCard {
                    val taken = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, Lang.locale)
                        .format(Date(photo.capturedAtEpochMs))
                    DetailRow(Icons.Outlined.Schedule, tr("Taken"), taken)
                    DetailRow(
                        Icons.Outlined.MyLocation, tr("Coordinates"),
                        String.format(Locale.US, "%.6f, %.6f", lat, lng) +
                            (photo.accuracyMeters?.let { "  ·  ±${it.toInt()} m" } ?: ""),
                        copyable = true
                    )
                    photo.altitudeMeters?.let {
                        DetailRow(Icons.Outlined.Terrain, tr("Altitude"), String.format(Locale.US, "%.0f m", it))
                    }
                    photo.bearingDegrees?.let {
                        DetailRow(Icons.Outlined.Explore, tr("Bearing"), String.format(Locale.US, "%.0f° %s", it, compassPoint(it)))
                    }
                    photo.placeName?.takeIf { it.isNotBlank() }?.let { DetailRow(Icons.Outlined.LocationCity, tr("Place"), it) }
                    photo.address?.let {
                        DetailRow(Icons.Outlined.Place, tr("Address"), it + if (photo.addressFromCache) "\n" + tr("(from offline cache)") else "")
                    }
                    state.projectName?.let { DetailRow(Icons.Outlined.Folder, tr("Project"), it) }
                    photo.note?.takeIf { it.isNotBlank() }?.let { DetailRow(Icons.AutoMirrored.Outlined.Notes, tr("Note"), it) }
                    DetailRow(
                        Icons.Outlined.EditNote, tr("Added after capture"), photo.laterNote ?: tr("Add a note"),
                        onEdit = { noteDraft = photo.laterNote.orEmpty() }
                    )
                    photo.orgLabel?.let { DetailRow(Icons.Outlined.Business, tr("Organisation"), it) }
                    if (photo.fieldWorkerSignature) DetailRow(Icons.Outlined.Draw, tr("Signature"), tr("Field worker signature attached"))
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = { openInMaps(context, lat, lng) }, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Outlined.Map, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(tr("Open in maps"))
                    }
                    OutlinedButton(onClick = { onVerify(photo.filePath) }, modifier = Modifier.weight(1f)) {
                        Text(tr("Verify again"))
                    }
                }
            }
        }
    }

    noteDraft?.let { draft ->
        AlertDialog(
            onDismissRequest = { noteDraft = null },
            title = { Text(if (photo?.laterNote == null) tr("Add a note") else tr("Edit note")) },
            text = {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { noteDraft = it.take(MAX_LATER_NOTE_CHARS) },
                    label = { Text(tr("Note")) },
                    supportingText = { Text(tr("Kept in the app and added to exports. The photo and its signature don't change.")) },
                    minLines = 2,
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = { TextButton(onClick = { viewModel.setLaterNote(draft); noteDraft = null }) { Text(tr("Save")) } },
            dismissButton = { TextButton(onClick = { noteDraft = null }) { Text(tr("Cancel")) } }
        )
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            icon = { Icon(Icons.Outlined.Delete, contentDescription = null) },
            title = { Text(tr("Delete this photo?")) },
            text = {
                Text(
                    if (photo?.signingKeyAlias == "imported") tr("This photo was imported: it only leaves this list, the file stays.")
                    else tr("It will be removed from this device's gallery as well. This can't be undone.")
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    viewModel.delete()
                }) { Text(tr("Delete"), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(tr("Cancel")) } }
        )
    }
}

/** The index still lists the photo but its file was deleted outside the app. */
@Composable
private fun FileMissing(modifier: Modifier, onRemove: () -> Unit) {
    Box(modifier.padding(32.dp), contentAlignment = Alignment.Center) {
        Column(
            Modifier.verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                Icons.Outlined.BrokenImage, contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(56.dp)
            )
            Text(tr("Photo file missing"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            Text(
                tr("This photo was deleted or moved outside the app, so it can't be shown or verified. Its entry here can be removed."),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            OutlinedButton(onClick = onRemove) { Text(tr("Remove from gallery")) }
        }
    }
}

/** "N", "NE", ... for a bearing in degrees. */
private fun compassPoint(degrees: Float): String {
    val points = arrayOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")
    val normalized = ((degrees % 360f) + 360f) % 360f
    return points[((normalized + 22.5f) / 45f).toInt() % 8]
}

@Composable
private fun ShareChoice(title: String, detail: String, onClick: () -> Unit) {
    DropdownMenuItem(
        text = {
            Column(Modifier.padding(vertical = 6.dp)) {
                Text(title, style = MaterialTheme.typography.bodyLarge)
                Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        onClick = onClick
    )
}

@Composable
private fun DetailsCard(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(vertical = 6.dp)
    ) { content() }
}

@Composable
private fun DetailRow(icon: ImageVector, label: String, value: String, copyable: Boolean = false, onEdit: (() -> Unit)? = null) {
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (copyable) Modifier.clickable(onClickLabel = tr("Copy")) { scope.launch { clipboard.setClipEntry(ClipEntry(android.content.ClipData.newPlainText(label, value))) } } else Modifier)
            .then(if (onEdit != null) Modifier.clickable(onClickLabel = tr("Edit"), onClick = onEdit) else Modifier)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.bodyMedium)
        }
        if (copyable) {
            Icon(
                Icons.Outlined.ContentCopy, contentDescription = tr("Copy"),
                tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp)
            )
        }
        if (onEdit != null) {
            Icon(
                Icons.Outlined.Edit, contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp)
            )
        }
    }
}

private fun openInMaps(context: Context, lat: Double, lng: Double) {
    val geo = String.format(Locale.US, "geo:%.6f,%.6f?q=%.6f,%.6f", lat, lng, lat, lng)
    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(geo))) }
        .onFailure {
            val web = String.format(Locale.US, "https://www.openstreetmap.org/?mlat=%.6f&mlon=%.6f#map=17/%.6f/%.6f", lat, lng, lat, lng)
            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(web))) }
        }
}

private fun shareImage(context: Context, uriString: String) {
    val uri = Uri.parse(uriString)
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "image/jpeg"
        putExtra(Intent.EXTRA_STREAM, uri)
        clipData = ClipData.newRawUri(null, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    runCatching { context.startActivity(Intent.createChooser(intent, tr("Share photo"))) }
        .onFailure { AppErrors.report(tr("Couldn't open sharing. Try again.")) }
}
