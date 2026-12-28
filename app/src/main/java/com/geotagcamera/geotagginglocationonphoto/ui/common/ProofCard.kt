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
    Answer(content.icon, content.accent, content.title, content.body, modifier, content.fingerprint)
}

/** One answer of the check: a mark, a verdict and one or two plain sentences. */
@Composable
fun Answer(icon: ImageVector, accent: Color, title: String, body: String, modifier: Modifier = Modifier, fingerprint: String? = null) {
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceContainer).padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(24.dp))
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, color = accent)
            Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            fingerprint?.let {
                Text(tr("Key {0}", it), style = MaterialTheme.typography.bodySmall, fontFamily = RobotoMono, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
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
    val muted = MaterialTheme.colorScheme.onSurface
    return when (outcome) {
        is VerificationOutcome.Untampered -> {
            val p = outcome.payload
            val ownKey = deviceKey != null && p.publicKeyBase64.trim() == deviceKey.trim()
            if (!ownKey) {
                // Anyone can generate a key and sign any image with it, so a
                // foreign key proves the file is consistent, not who made it.
                return ProofContent(
                    Icons.Outlined.Info, muted, tr("Not changed, signed by another phone"),
                    (signedOn(p)?.let { tr("Signed on {0}.", it) + " " } ?: "") +
                        tr("The file is intact. The signature cannot say who took the photo, unless you know the key below."),
                    KeyFingerprint.of(p.publicKeyBase64)
                )
            }
            val origin = signedOn(p)?.let { tr("Signed on {0}.", it) + " " } ?: ""
            ProofContent(
                Icons.Filled.Verified, ProofColors.verified, tr("Not changed"),
                origin + if (p.claims != null) {
                    tr("The picture, place and time are the same as when this phone signed them.")
                } else {
                    tr("The picture is the same as when this phone signed it. This older signature does not cover the place and time.")
                },
                KeyFingerprint.of(p.publicKeyBase64)
            )
        }
        is VerificationOutcome.Edited -> ProofContent(
            Icons.Filled.ErrorOutline, MaterialTheme.colorScheme.error, tr("Changed"),
            tr("Someone edited, cropped or compressed this photo, or changed its place or time, after it was signed."),
            KeyFingerprint.of(outcome.payload.publicKeyBase64)
        )
        is VerificationOutcome.MetadataUnavailable -> ProofContent(
            Icons.Outlined.Info, muted, tr("Not changed, place not checked"),
            tr("The picture matches its signature. This copy has no place or time to check, because sharing apps often remove them. Ask for the original file."),
            KeyFingerprint.of(outcome.payload.publicKeyBase64)
        )
        is VerificationOutcome.NoProof -> ProofContent(
            Icons.Outlined.Info, muted, tr("No signature found"),
            tr("Another app took this photo, or a messaging app removed the signature. Ask for the original file."),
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
