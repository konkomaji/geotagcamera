package com.geotagcamera.geotagginglocationonphoto.ui.detail

import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Image
import com.geotagcamera.geotagginglocationonphoto.ui.common.RiseRow
import com.geotagcamera.geotagginglocationonphoto.ui.common.Rise
import com.geotagcamera.geotagginglocationonphoto.ui.common.Ask
import com.geotagcamera.geotagginglocationonphoto.ui.common.KeyValue
import com.geotagcamera.geotagginglocationonphoto.ui.common.MainButton
import com.geotagcamera.geotagginglocationonphoto.ui.common.EmptyPage
import com.geotagcamera.geotagginglocationonphoto.ui.settings.NavRow
import androidx.compose.material.icons.automirrored.outlined.NoteAdd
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import com.geotagcamera.geotagginglocationonphoto.storage.MediaStoreImageSaver
import com.geotagcamera.geotagginglocationonphoto.ui.common.AppScaffold
import com.geotagcamera.geotagginglocationonphoto.ui.common.ProofCard
import com.geotagcamera.geotagginglocationonphoto.ui.settings.SettingsCard
import java.text.DateFormat
import java.util.Date
import kotlin.math.roundToInt
import java.util.Locale

@Composable
fun PhotoDetailScreen(
    photoId: Long,
    onBack: () -> Unit,
    /** The photo is gone: close the page, also while a system prompt is still in front. */
    onDeleted: () -> Unit,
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

    val clipboard = LocalClipboard.current
    val copyScope = rememberCoroutineScope()
    fun copy(text: String) { copyScope.launch { clipboard.setClipEntry(ClipEntry(android.content.ClipData.newPlainText(null, text))) } }

    val photo = state.photo
    val cleanCopy = remember(photo?.filePath) { photo?.let { MediaStoreImageSaver.cleanCopyOf(context, it.filePath) } }
    AppScaffold(
        title = tr("Photo"),
        onBack = onBack,
        snackbarHostState = snackbar,
        actions = {
            if (photo != null && !state.fileMissing) {
                IconButton(
                    enabled = !makingCopy,
                    onClick = { if (photo.laterNote == null && cleanCopy == null) shareImage(context, photo.filePath) else shareMenu = true }
                ) {
                    if (makingCopy) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    else Icon(Icons.Outlined.Share, contentDescription = tr("Share"))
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
            state.fileMissing -> EmptyPage(
                tr("This photo is not on your phone."), tr("It was deleted or moved outside the app, so it cannot be shown or verified."),
                Modifier.padding(padding)
            ) {
                MainButton(tr("Remove from this list"), viewModel::removeEntry)
                MainButton(tr("Keep it in the list"), onBack, quiet = true)
            }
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

                val lat = state.exifLat ?: photo.latitude
                val lng = state.exifLng ?: photo.longitude
                state.outcome?.let { ProofCard(it, deviceKey) }
                SettingsCard(tr("When and where")) {
                    KeyValue(tr("Time"), DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, Lang.locale).format(Date(photo.capturedAtEpochMs)))
                    photo.placeName?.takeIf { it.isNotBlank() }?.let { KeyValue(tr("Place"), it) }
                    photo.address?.let { KeyValue(tr("Address"), it + if (photo.addressFromCache) "\n" + tr("(from offline cache)") else "") }
                    val position = String.format(Locale.US, "%.6f, %.6f", lat, lng)
                    KeyValue(tr("Position"), position, Icons.Outlined.ContentCopy, tr("Copy")) { copy(position) }
                    photo.accuracyMeters?.let { KeyValue(tr("Accuracy"), "±${it.roundToInt()} m") }
                    photo.bearingDegrees?.let { KeyValue(tr("Direction"), com.geotagcamera.geotagginglocationonphoto.location.formatBearing(it)) }
                    photo.altitudeMeters?.let { KeyValue(tr("Altitude"), String.format(Locale.US, "%.0f m", it)) }
                }
                SettingsCard(tr("Job")) {
                    KeyValue(tr("Project"), state.projectName ?: tr("No project"))
                    photo.orgLabel?.let { KeyValue(tr("Name"), it) }
                    photo.note?.takeIf { it.isNotBlank() }?.let { KeyValue(tr("Note"), it) }
                    if (photo.fieldWorkerSignature) KeyValue(tr("Signature"), tr("Signed by hand on the phone"))
                    photo.laterNote?.let { KeyValue(tr("Later note"), it, Icons.Outlined.Edit, tr("Edit")) { noteDraft = it } }
                }
                if (photo.laterNote == null) SettingsCard {
                    NavRow(Icons.AutoMirrored.Outlined.NoteAdd, tr("Add a note"), tr("The photo itself does not change")) { noteDraft = "" }
                }
                SettingsCard(tr("File")) {
                    state.fileName?.let { name -> KeyValue(tr("Name"), name, Icons.Outlined.ContentCopy, tr("Copy")) { copy(name) } }
                    if (cleanCopy != null) KeyValue(tr("Second photo"), tr("Also saved without the stamp"))
                }
                MainButton(tr("Open in maps"), { openInMaps(context, lat, lng) }, icon = Icons.Outlined.Map, quiet = true)
            }
        }
    }

    if (shareMenu && photo != null) Rise(tr("Share"), { shareMenu = false }) { close ->
        RiseRow(Icons.Outlined.Share, tr("Original"), tr("The receiver can verify it")) { close { shareImage(context, photo.filePath) } }
        if (photo.laterNote != null) RiseRow(Icons.Outlined.Description, tr("Copy with your note"), tr("The note goes below the photo. It cannot be verified")) {
            close { viewModel.makeNoteCopy() }
        }
        cleanCopy?.let { copy ->
            RiseRow(Icons.Outlined.Image, tr("Without the stamp"), tr("Place and time stay inside the file. It cannot be verified")) { close { shareImage(context, copy) } }
        }
    }

    noteDraft?.let { draft ->
        Ask(
            if (photo?.laterNote == null) tr("Add a note") else tr("Edit note"),
            tr("Kept beside the photo and in exports. The photo does not change."),
            { noteDraft = null }, tr("Cancel"), main = tr("Save"), onMain = { viewModel.setLaterNote(draft); noteDraft = null }
        ) {
            OutlinedTextField(
                value = draft, onValueChange = { noteDraft = it.take(MAX_LATER_NOTE_CHARS) },
                label = { Text(tr("Note")) }, placeholder = { Text(tr("What should people know?")) },
                minLines = 2, maxLines = 6, modifier = Modifier.fillMaxWidth()
            )
        }
    }

    if (confirmDelete) Ask(
        tr("Delete this photo?"),
        if (photo?.signingKeyAlias == "imported") tr("This photo was imported: it only leaves this list, the file stays.")
        else tr("It also leaves your phone gallery. You cannot undo this."),
        { confirmDelete = false }, tr("Keep"), main = tr("Delete"), onMain = { confirmDelete = false; viewModel.delete() }, danger = true
    )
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
