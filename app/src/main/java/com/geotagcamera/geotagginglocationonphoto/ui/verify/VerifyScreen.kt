package com.geotagcamera.geotagginglocationonphoto.ui.verify

import com.geotagcamera.geotagginglocationonphoto.ui.common.MainButton
import com.geotagcamera.geotagginglocationonphoto.ui.common.KeyValue
import com.geotagcamera.geotagginglocationonphoto.ui.common.Answer
import com.geotagcamera.geotagginglocationonphoto.ui.settings.SettingsCard
import com.geotagcamera.geotagginglocationonphoto.ui.theme.ProofColors
import com.geotagcamera.geotagginglocationonphoto.i18n.Lang
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.outlined.Info
import java.text.DateFormat
import java.util.Date
import java.util.Locale
import com.geotagcamera.geotagginglocationonphoto.security.VerificationOutcome
import com.geotagcamera.geotagginglocationonphoto.security.OriginalBytes
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.rememberLauncherForActivityResult
import android.Manifest
import com.geotagcamera.geotagginglocationonphoto.i18n.tr
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.geotagcamera.geotagginglocationonphoto.ui.common.AppScaffold
import com.geotagcamera.geotagginglocationonphoto.ui.common.ProofCard

/**
 * Verify a photo from any source — a share-target file, a gallery pick — with
 * zero captures ever taken here. Reads the embedded proof and checks it against
 * the public key that travels in the file itself (design section 05).
 */
@Composable
fun VerifyScreen(
    uri: String?,
    onBack: () -> Unit,
    viewModel: VerifyViewModel = viewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val deviceKey = com.geotagcamera.geotagginglocationonphoto.ui.common.rememberDeviceKey()

    LaunchedEffect(uri) {
        // Not again after a rotation: the user may have picked another photo since.
        if (!uri.isNullOrBlank() && viewModel.state.value is VerifyUiState.Empty) viewModel.verify(Uri.parse(uri))
    }

    // Android hides the GPS of photos this app didn't save. Ask for it only when a check needs it, once per visit.
    val context = LocalContext.current
    var askedForLocation by rememberSaveable { mutableStateOf(false) }
    val locationAccess = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) (viewModel.state.value as? VerifyUiState.Done)?.let { viewModel.verify(Uri.parse(it.previewUri)) }
    }
    LaunchedEffect(state) {
        val done = state as? VerifyUiState.Done ?: return@LaunchedEffect
        if (!askedForLocation && done.outcome is VerificationOutcome.MetadataUnavailable &&
            OriginalBytes.permissionCouldHelp(context, Uri.parse(done.previewUri))
        ) {
            askedForLocation = true
            locationAccess.launch(Manifest.permission.ACCESS_MEDIA_LOCATION)
        }
    }

    val pickPhoto = com.geotagcamera.geotagginglocationonphoto.ui.common.rememberVerifyPicker { picked -> viewModel.verify(picked) }

    AppScaffold(title = tr("Verify a photo"), onBack = onBack) { padding ->
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(padding).padding(horizontal = 16.dp).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            when (val s = state) {
                is VerifyUiState.Empty -> {
                    Text(
                        tr("Has this photo been changed? Choose it and find out. The check happens on this phone."),
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 4.dp)
                    )
                    MainButton(tr("Choose a photo"), pickPhoto)
                    Answers()
                }
                is VerifyUiState.Verifying -> Box(Modifier.fillMaxWidth().height(320.dp), Alignment.Center) { CircularProgressIndicator() }
                is VerifyUiState.Done -> {
                    AsyncImage(
                        model = s.previewUri,
                        contentDescription = tr("Photo being verified"),
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp).clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceVariant)
                    )
                    ProofCard(s.outcome, deviceKey)
                    (s.outcome as? VerificationOutcome.Untampered)?.payload?.claims?.let { signed ->
                        SettingsCard {
                            KeyValue(tr("Signed"), DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, Lang.locale).format(Date(signed.epochMs)))
                            KeyValue(tr("Position"), String.format(Locale.US, "%.6f, %.6f", signed.latitude, signed.longitude))
                        }
                    }
                    MainButton(tr("Check another photo"), pickPhoto, quiet = true)
                }
            }
        }
    }
}

/** What the check can say, before the first photo is chosen. */
@Composable
private fun Answers() {
    val ink = MaterialTheme.colorScheme.onSurface
    Text(
        tr("The answers you can get"), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium,
        color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 4.dp)
    )
    Answer(Icons.Filled.Verified, ProofColors.verified, tr("Not changed"), tr("The picture, its place and its time match the signature made by this phone."))
    Answer(Icons.Outlined.Info, ink, tr("Not changed, signed by another phone"), tr("The file is intact. The signature cannot say who took the photo."))
    Answer(Icons.Filled.ErrorOutline, MaterialTheme.colorScheme.error, tr("Changed"), tr("Someone edited, cropped or compressed this photo after it was signed."))
    Answer(Icons.Outlined.Info, ink, tr("No signature found"), tr("Another app took this photo, or a messaging app removed the signature. Ask for the original file."))
}
