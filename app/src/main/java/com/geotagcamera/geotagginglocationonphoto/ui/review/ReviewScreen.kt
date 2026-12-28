package com.geotagcamera.geotagginglocationonphoto.ui.review

import com.geotagcamera.geotagginglocationonphoto.i18n.tr
import android.content.res.Configuration
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.GppBad
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.geotagcamera.geotagginglocationonphoto.ui.theme.rememberPressScale
import com.geotagcamera.geotagginglocationonphoto.ui.theme.pressScale
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.geotagcamera.geotagginglocationonphoto.ui.capture.CaptureUiState
import com.geotagcamera.geotagginglocationonphoto.ui.theme.ChromeTokens
import com.geotagcamera.geotagginglocationonphoto.ui.theme.ProofColors

private val ChromeBase = ChromeTokens.Base
private val Ink = ChromeTokens.Ink
private val Muted = ChromeTokens.Muted
private val Outline = ChromeTokens.OutlineSoft
private val AccentVerified = ProofColors.Verified

/**
 * Post-capture review takeover. Done is the main button, Share and Retake stand
 * beside it. Retake discards the photo just saved; Done keeps it.
 * The SIGNED chip is always present because signing completes inside the
 * save pipeline, before this screen appears.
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
        TopBar(onDone, review.signed)

        if (isLandscape) {
            Row(modifier = Modifier.fillMaxWidth().weight(1f).padding(bottom = 12.dp)) {
                PhotoPane(review.uri, Modifier.weight(1f).fillMaxHeight())
                Spacer(Modifier.width(20.dp))
                Column(
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    verticalArrangement = Arrangement.Center
                ) { Actions(review, onRetake, onDone, onShare) }
            }
        } else {
            PhotoPane(review.uri, Modifier.fillMaxWidth().weight(1f).padding(vertical = 8.dp))
            Actions(review, onRetake, onDone, onShare)
        }
    }
}

@Composable
private fun TopBar(onBack: () -> Unit, signed: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth().height(56.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = tr("Back to camera"), tint = Ink)
        }
        Row(
            modifier = Modifier
                .clip(CircleShape)
                .background((if (signed) AccentVerified else Ink).copy(alpha = 0.12f))
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Never claim a proof the photo doesn't carry (mock location, key store failure).
            if (signed) {
                Icon(Icons.Filled.Verified, contentDescription = null, tint = AccentVerified, modifier = Modifier.size(16.dp))
                Text(tr("Signed · SHA-256"), color = AccentVerified, fontSize = 12.sp, fontWeight = FontWeight.Medium)
            } else {
                Icon(Icons.Filled.GppBad, contentDescription = null, tint = Ink, modifier = Modifier.size(16.dp))
                Text(tr("Not signed"), color = Ink, fontSize = 12.sp, fontWeight = FontWeight.Medium)
            }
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
    Text(
        tr("{0} · saved to Pictures/GeoTagCamera", ReviewFilename.formatSize(review.sizeBytes)),
        color = Muted,
        fontSize = 12.sp,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 14.dp)
    )
    // In a series of photos "next" is the common action, so Done is the main button.
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        SideAction(Icons.Filled.Refresh, tr("Retake"), onRetake, Modifier.weight(1f))
        SideAction(Icons.Filled.Share, tr("Share"), onShare, Modifier.weight(1f))
        val press = remember { MutableInteractionSource() }
        Button(
            onClick = onDone,
            interactionSource = press,
            modifier = Modifier.pressScale(rememberPressScale(press, 0.975f)).weight(1.4f).heightIn(min = 54.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Ink, contentColor = ChromeTokens.OnInk)
        ) {
            Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(tr("Done"), fontWeight = FontWeight.SemiBold, fontSize = 15.5.sp, maxLines = 1)
        }
    }
    Spacer(Modifier.height(12.dp))
}

@Composable
private fun SideAction(icon: ImageVector, text: String, onClick: () -> Unit, modifier: Modifier) {
    val press = remember { MutableInteractionSource() }
    OutlinedButton(
        onClick = onClick,
        interactionSource = press,
        modifier = Modifier.pressScale(rememberPressScale(press, 0.975f)).then(modifier).heightIn(min = 54.dp),
        contentPadding = PaddingValues(horizontal = 8.dp),
        border = BorderStroke(1.5.dp, Outline)
    ) {
        Icon(icon, contentDescription = null, tint = Ink, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(text, color = Ink, maxLines = 1)
    }
}
