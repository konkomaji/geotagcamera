package com.geotagcamera.geotagginglocationonphoto.ui.common

import com.geotagcamera.geotagginglocationonphoto.i18n.Lang
import com.geotagcamera.geotagginglocationonphoto.i18n.tr
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.geotagcamera.geotagginglocationonphoto.exif.SignedPayload
import com.geotagcamera.geotagginglocationonphoto.security.KeyFingerprint
import com.geotagcamera.geotagginglocationonphoto.security.PhotoIntegrity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.geotagcamera.geotagginglocationonphoto.security.VerificationOutcome
import com.geotagcamera.geotagginglocationonphoto.ui.theme.RobotoMono
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import com.geotagcamera.geotagginglocationonphoto.ui.theme.ProofColors


/**
 * The verification result, worded so it never overclaims (design section 05):
 * a valid signature proves the image pixels, stamp included, are unchanged
 * since a given key signed them, and (v2 proofs) that the EXIF latitude,
 * longitude and time still match what was signed. It says which key, and
 * whether that key is this device's own. It does not prove who held the phone.
 */
@Composable
fun ProofCard(outcome: VerificationOutcome, deviceKeyBase64: String?, modifier: Modifier = Modifier) {
    val content = describe(outcome, deviceKeyBase64)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(content.accent.copy(alpha = 0.10f))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(content.icon, contentDescription = null, tint = content.accent, modifier = Modifier.size(24.dp))
            Text(
                content.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = content.accent
            )
        }
        Text(content.body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
        content.fingerprint?.let {
            Text(
                tr("Key {0}", it),
                style = MaterialTheme.typography.bodySmall,
                fontFamily = RobotoMono,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** This phone's public key, read off the main thread: the key store can be slow to answer. Null until then. */
@Composable
fun rememberDeviceKey(): String? =
    produceState<String?>(null) { value = withContext(Dispatchers.IO) { PhotoIntegrity.devicePublicKeyBase64OrNull() } }.value

private data class ProofContent(
    val icon: ImageVector,
    val accent: Color,
    val title: String,
    val body: String,
    val fingerprint: String?
)

@Composable
private fun describe(outcome: VerificationOutcome, deviceKey: String?): ProofContent {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    return when (outcome) {
        is VerificationOutcome.Untampered -> {
            val p = outcome.payload
            val ownKey = deviceKey != null && p.publicKeyBase64.trim() == deviceKey.trim()
            if (!ownKey) {
                // Anyone can generate a key and sign any image with it, so a
                // foreign key proves the file is consistent, not who made it.
                return ProofContent(
                    Icons.Outlined.Info, muted, tr("Matches its signature"),
                    (signedOn(p)?.let { tr("Signed with the key below on {0}, and unchanged since.", it) } ?: tr("Signed with the key below, and unchanged since.")) + " " +
                        tr("Anyone can create a signing key, so this proves who took the photo only if you know this key belongs to them: compare the fingerprint with the one shown in their app under Verify."),
                    KeyFingerprint.of(p.publicKeyBase64)
                )
            }
            val origin = signedOn(p)?.let { tr("Signed on this device on {0}.", it) } ?: tr("Signed on this device.")
            ProofContent(
                Icons.Filled.Verified, ProofColors.verified, tr("Unaltered since signing"),
                "$origin " + if (p.claims != null) {
                    tr("The image, including its stamp, and its GPS location and time match the signature exactly.")
                } else {
                    tr("The image, including its stamp, matches the signature exactly. This older proof does not cover the GPS location and time in the file's metadata.")
                },
                KeyFingerprint.of(p.publicKeyBase64)
            )
        }
        is VerificationOutcome.Edited -> ProofContent(
            Icons.Filled.ErrorOutline, MaterialTheme.colorScheme.error, tr("Edited after signing"),
            tr("This photo carries a GeoTag proof, but its pixels or its GPS location and time no longer match it. It was edited, cropped, re-compressed or had its metadata changed after it was signed."),
            KeyFingerprint.of(outcome.payload.publicKeyBase64)
        )
        is VerificationOutcome.MetadataUnavailable -> ProofContent(
            Icons.Outlined.Info, muted, tr("Image intact, location not checked"),
            tr("The image matches its proof, but this copy has no readable GPS location or time to check against it. Sharing apps often strip that metadata. Verify the original file to check the location."),
            KeyFingerprint.of(outcome.payload.publicKeyBase64)
        )
        is VerificationOutcome.NoProof -> ProofContent(
            Icons.Outlined.Info, muted, tr("No proof found"),
            tr("This photo has no GeoTag proof. That isn't a failure: it just wasn't signed by this app, or a messaging app stripped its metadata."),
            null
        )
        is VerificationOutcome.Unreadable -> ProofContent(
            Icons.AutoMirrored.Outlined.HelpOutline, muted, tr("Couldn't read this file"),
            tr("The file couldn't be opened or isn't a JPEG."),
            null
        )
    }
}

/** The signed time only. The proof's "t" text is not covered by the signature, so it is never shown (v1 proofs have no signed time). */
private fun signedOn(payload: SignedPayload): String? = payload.claims?.let {
    Instant.ofEpochMilli(it.epochMs).atZone(ZoneId.systemDefault())
        .format(DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT).withLocale(Lang.locale))
}
