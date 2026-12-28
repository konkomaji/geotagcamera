package com.geotagcamera.geotagginglocationonphoto.ui.legal

import com.geotagcamera.geotagginglocationonphoto.i18n.tr
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material3.Icon
import androidx.compose.ui.Alignment
import com.geotagcamera.geotagginglocationonphoto.BuildConfig
import com.geotagcamera.geotagginglocationonphoto.ui.common.AppScaffold
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.launch

private const val SOURCE_URL = "https://github.com/konkomaji/geotagcamera"
private const val WEBSITE_URL = "https://konkomaji.com/geotagcamera/"

/**
 * About & legal (design section 05, screen 10). Copy is written to match the
 * eventual Play data-safety declaration word for word so the two can't drift,
 * and to never overclaim: a signature proves the image is unedited and which
 * key signed it, never who was holding the phone.
 */
@Composable
fun AboutLegalScreen(
    onBack: () -> Unit,
    onOpenDoc: (LegalDoc) -> Unit = {},
    onReport: () -> Unit = {},
    viewModel: AboutLegalViewModel = viewModel()
) {
    val context = LocalContext.current
    var showDeleteDialog by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    val snackbar = remember { androidx.compose.material3.SnackbarHostState() }
    val scope = androidx.compose.runtime.rememberCoroutineScope()

    AppScaffold(title = tr("About & legal"), onBack = onBack, snackbarHostState = snackbar) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(padding)
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
        ) {
            Text(
                tr("GeoTag Camera {0}", BuildConfig.VERSION_NAME),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold
            )
            if (com.geotagcamera.geotagginglocationonphoto.analytics.Analytics.isAvailable) {
                Body(tr("Free and open source. No ads, no accounts."))
                Section(tr("Usage statistics (Google Play version)")) {
                    Body(tr("Only if you agree: anonymous usage statistics through Google Analytics, and optionally approximate demographics. Off until you choose; change it in Settings > Help and reports. Never your photos, locations, addresses or anything you type. The GitHub and F-Droid versions have no analytics at all."))
                }
            } else {
                Body(tr("Free and open source. No ads, no accounts, no tracking."))
                Section(tr("No data collected")) {
                    Body(tr("No accounts, no analytics, no ad SDK, no automatic crash reporting. The stamp map downloads map tiles for where you are (and areas you choose to save); weather is off by default. Problem reports are sent only when you press Send."))
                }
            }

            Section(tr("What the signature proves")) {
                Body(tr("Each photo is hashed and signed with a key kept in this device's secure keystore. Verifying proves the image, including its stamp, is unchanged since that key signed it, and shows which key it was. The signature also covers the capture latitude, longitude and time. It does not prove who was holding the phone, and other metadata (altitude, direction, camera details) is not covered."))
            }

            Section(tr("Location & photos")) {
                Body(tr("Location is used while the app is open: by the camera, to stamp where a photo was taken, and by Offline maps, to save the area around you. Never in the background. Street addresses come from your phone's built-in geocoding service, which on most phones asks Google Play services. Photos are saved to your own gallery under Pictures/GeoTagCamera."))
            }

            Section(tr("Optional network features")) {
                Body(tr("Stamp map: OpenStreetMap vector tiles from OpenFreeMap, drawn on the phone and kept for offline use. Requests name the map tile around your position. Turn the map off in Settings to stop them; Photo map, Offline maps and the overview map in PDF reports still load tiles when you use them. Weather (off by default): Open-Meteo, sent your position rounded to about 1 km. Neither ever blocks a photo when you're offline."))
            }

            Section(tr("Licenses")) {
                Body(
                    "GeoTag Camera: GNU GPL v3.\n" +
                        "Poppins, Roboto Mono and Noto Color Emoji (country flags) fonts: SIL Open Font License 1.1.\n" +
                        "AndroidX, CameraX, Kotlin, Coil: Apache License 2.0.\n" +
                        "MapLibre Native: BSD 2-Clause.\n" +
                        "Map data © OpenStreetMap contributors (ODbL). Tiles: OpenFreeMap, © OpenMapTiles.\n" +
                        "Weather data by Open-Meteo.com (CC BY 4.0)."
                )
            }

            Section(tr("Documents")) {
                LegalDoc.entries.forEach { doc -> DocRow(tr(doc.title)) { onOpenDoc(doc) } }
            }

            Section(tr("Help")) {
                DocRow(tr("Report a problem")) { onReport() }
                Body(tr("Goes to the developer through the app's website. Nothing is sent until you press Send. Email: {0}.", com.geotagcamera.geotagginglocationonphoto.support.ProblemReport.EMAIL))
            }

            Section(tr("Links")) {
                LinkRow(tr("Website"), WEBSITE_URL, context)
                LinkRow(tr("Source code"), SOURCE_URL, context)
                LinkRow(tr("Privacy policy, online"), "$SOURCE_URL/blob/main/PRIVACY.md", context)
                if (BuildConfig.DONATE_URL.isNotEmpty()) LinkRow(tr("Buy me a coffee"), BuildConfig.DONATE_URL, context)
            }

            Spacer(Modifier.height(28.dp))
            OutlinedButton(
                onClick = { showDeleteDialog = true },
                enabled = !deleting,
                modifier = Modifier.fillMaxWidth().height(50.dp)
            ) { Text(if (deleting) tr("Deleting") else tr("Delete all app data"), color = MaterialTheme.colorScheme.error) }
            Spacer(Modifier.height(6.dp))
            Body(tr("Clears this app's photo index, projects, caches, offline maps, logo, settings and report conversations. Your saved photos stay in your gallery."))
        }
    }

    if (showDeleteDialog) {
        DeleteConfirmDialog(
            onConfirm = {
                showDeleteDialog = false
                deleting = true
                viewModel.deleteAllData { ok ->
                    deleting = false
                    scope.launch {
                        snackbar.showSnackbar(
                            if (ok) tr("App data deleted. Your photos are still in your gallery.")
                            else tr("Some app data couldn't be deleted. Try again.")
                        )
                    }
                }
            },
            onDismiss = { showDeleteDialog = false }
        )
    }
}

@Composable
private fun DeleteConfirmDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    var typed by remember { mutableStateOf("") }
    val armed = typed.trim().equals("DELETE", ignoreCase = false)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("Delete all app data?")) },
        text = {
            Column {
                Text(tr("This clears the capture index, projects, caches, saved offline map areas, org logo, all settings and your report conversations. Photos already in your gallery are untouched. Type DELETE to confirm."))
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = typed,
                    onValueChange = { typed = it },
                    singleLine = true,
                    label = { Text(tr("Type DELETE")) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirm, enabled = armed) {
                Text(tr("Delete"), color = if (armed) MaterialTheme.colorScheme.error else Color.Gray)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Cancel")) } }
    )
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Column(modifier = Modifier.fillMaxWidth().padding(top = 20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        content()
    }
}

@Composable
private fun LinkRow(label: String, url: String, context: android.content.Context) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClickLabel = tr("Open {0}", label)) {
                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
            }
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
    }
}

/** A row that opens an in-app page (chevron, not the external-link icon). */
@Composable
private fun DocRow(label: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClickLabel = tr("Open {0}", label), onClick = onClick)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun Body(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
