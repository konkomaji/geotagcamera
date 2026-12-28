package com.geotagcamera.geotagginglocationonphoto.ui.review

import com.geotagcamera.geotagginglocationonphoto.ui.common.MainButton
import com.geotagcamera.geotagginglocationonphoto.ui.theme.GeoTagChromeTheme
import com.geotagcamera.geotagginglocationonphoto.i18n.tr
import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.GppBad
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.geotagcamera.geotagginglocationonphoto.ui.capture.CaptureUiState
import com.geotagcamera.geotagginglocationonphoto.ui.theme.ChromeTokens
import com.geotagcamera.geotagginglocationonphoto.ui.theme.ProofColors

private val ChromeBase = ChromeTokens.Base
private val Ink = ChromeTokens.Ink
private val Muted = ChromeTokens.Muted
private val AccentVerified = ProofColors.Verified

/**
 * Post-capture review takeover. Done is the main button, Share and Retake stand
 * below it. Retake discards the photo just saved; Done keeps it.
 *
 * Landscape (design section 10): photo and actions sit side by side.
 */
@Composable
fun ReviewScreen(
    review: CaptureUiState.Review,
    onRetake: () -> Unit,
    onDone: () -> Unit,
    onShare: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ChromeBase)
            // Swallow touches so nothing reaches the viewfinder underneath.
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 16.dp)
    ) {
        if (isLandscape) {
            Row(modifier = Modifier.fillMaxWidth().weight(1f).padding(vertical = 12.dp)) {
                PhotoPane(review.uri, Modifier.weight(1f).fillMaxHeight())
                Spacer(Modifier.width(24.dp))
                Column(
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    verticalArrangement = Arrangement.Center
                ) { Actions(review, onRetake, onDone, onShare) }
            }
        } else {
            PhotoPane(review.uri, Modifier.fillMaxWidth().weight(1f).padding(vertical = 12.dp))
            Actions(review, onRetake, onDone, onShare)
        }
    }
}

@Composable
private fun PhotoPane(uri: String, modifier: Modifier) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        AsyncImage(
            model = uri,
            contentDescription = tr("Captured photo"),
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(12.dp))
        )
    }
}

@Composable
private fun ColumnScope.Actions(
    review: CaptureUiState.Review,
    onRetake: () -> Unit,
    onDone: () -> Unit,
    onShare: () -> Unit
) {
    // Never claim a proof the photo doesn't carry (mock location, key store failure).
    Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 8.dp, bottom = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Icon(
            if (review.signed) Icons.Filled.Verified else Icons.Filled.GppBad, contentDescription = null,
            tint = if (review.signed) AccentVerified else Ink, modifier = Modifier.size(24.dp)
        )
        Column {
            Text(if (review.signed) tr("Saved and signed") else tr("Saved, not signed"), color = Ink, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
            Text(tr("In your gallery, {0}", ReviewFilename.formatSize(review.sizeBytes)), color = Muted, style = MaterialTheme.typography.bodyMedium)
        }
    }
    // In a series of photos "next" is the common action, so Done is the main button.
    GeoTagChromeTheme {
        MainButton(tr("Done"), onDone)
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            MainButton(tr("Retake"), onRetake, Modifier.weight(1f), quiet = true)
            MainButton(tr("Share"), onShare, Modifier.weight(1f), quiet = true)
        }
    }
    Spacer(Modifier.height(16.dp))
}
