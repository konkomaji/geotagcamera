package com.geotagcamera.geotagginglocationonphoto.ui.verify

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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.geotagcamera.geotagginglocationonphoto.security.PhotoIntegrity
import com.geotagcamera.geotagginglocationonphoto.ui.common.AppScaffold
import com.geotagcamera.geotagginglocationonphoto.ui.common.ProofCard
import com.geotagcamera.geotagginglocationonphoto.ui.common.rememberPhotoPicker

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
    val deviceKey = remember { PhotoIntegrity.devicePublicKeyBase64OrNull() }

    LaunchedEffect(uri) {
        if (!uri.isNullOrBlank()) viewModel.verify(Uri.parse(uri))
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
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp)
                .padding(bottom = 16.dp)
        ) {
            Box(Modifier.fillMaxWidth().weight(1f)) {
                when (val s = state) {
                    is VerifyUiState.Empty -> EmptyPrompt()
                    is VerifyUiState.Verifying -> Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator() }
                    is VerifyUiState.Done -> Column(
                        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        AsyncImage(
                            model = s.previewUri,
                            contentDescription = tr("Photo being verified"),
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 420.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                        )
                        ProofCard(s.outcome, deviceKey)
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Button(onClick = pickPhoto, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                Icon(Icons.Outlined.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(if (state is VerifyUiState.Done) tr("Check another photo") else tr("Choose a photo"))
            }
        }
    }
}

@Composable
private fun EmptyPrompt() {
    Box(Modifier.fillMaxSize().padding(24.dp), Alignment.Center) {
        Column(Modifier.verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                Icons.Outlined.VerifiedUser, contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(56.dp)
            )
            Spacer(Modifier.height(16.dp))
            Text(tr("Check a photo's proof"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(6.dp))
            Text(
                tr("Pick any photo, including one someone sent you. GeoTag Camera checks whether it still matches the signature it was saved with. Nothing is uploaded."),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}
