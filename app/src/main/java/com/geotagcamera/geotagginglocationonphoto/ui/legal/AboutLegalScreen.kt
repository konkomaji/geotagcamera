package com.geotagcamera.geotagginglocationonphoto.ui.legal

import com.geotagcamera.geotagginglocationonphoto.ui.common.Ask
import com.geotagcamera.geotagginglocationonphoto.ui.settings.SettingsCard
import com.geotagcamera.geotagginglocationonphoto.ui.settings.NavRow
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.ui.semantics.Role
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.automirrored.outlined.Article
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Delete
import com.geotagcamera.geotagginglocationonphoto.i18n.tr
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material3.Icon
import com.geotagcamera.geotagginglocationonphoto.BuildConfig
import com.geotagcamera.geotagginglocationonphoto.ui.common.AppScaffold
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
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
    viewModel: AboutLegalViewModel = viewModel()
) {
    val context = LocalContext.current
    fun open(url: String) { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) } }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    val snackbar = remember { androidx.compose.material3.SnackbarHostState() }
    val scope = androidx.compose.runtime.rememberCoroutineScope()

    AppScaffold(title = tr("About"), onBack = onBack, snackbarHostState = snackbar) { padding ->
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(padding).padding(horizontal = 16.dp).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Column(Modifier.padding(horizontal = 4.dp, vertical = 8.dp)) {
                Text(tr("GeoTag Camera {0}", BuildConfig.VERSION_NAME), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(4.dp))
                Text(tr("Free and open source. No ads. No account."), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            SettingsCard {
                NavRow(Icons.Outlined.VerifiedUser, tr(LegalDoc.SIGNATURE.title), tr("And what it does not prove")) { onOpenDoc(LegalDoc.SIGNATURE) }
                NavRow(Icons.Outlined.Lock, tr(LegalDoc.PRIVACY.title), tr("What stays here, what goes online")) { onOpenDoc(LegalDoc.PRIVACY) }
                NavRow(Icons.AutoMirrored.Outlined.Article, tr(LegalDoc.TERMS.title), tr("The rules for using the app")) { onOpenDoc(LegalDoc.TERMS) }
                NavRow(Icons.Outlined.Code, tr(LegalDoc.NOTICES.title), tr("The app, maps, weather and fonts")) { onOpenDoc(LegalDoc.NOTICES) }
            }
            SettingsCard {
                NavRow(Icons.AutoMirrored.Outlined.OpenInNew, tr("Website"), "konkomaji.com/geotagcamera") { open(WEBSITE_URL) }
                NavRow(Icons.AutoMirrored.Outlined.OpenInNew, tr("Source code"), "github.com/konkomaji/geotagcamera") { open(SOURCE_URL) }
            }
            SettingsCard {
                ListItem(
                    leadingContent = { Icon(Icons.Outlined.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                    headlineContent = { Text(if (deleting) tr("Deleting") else tr("Delete app data"), color = MaterialTheme.colorScheme.error) },
                    supportingContent = { Text(tr("Your photos stay in the phone gallery")) },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    modifier = Modifier.clickable(enabled = !deleting, role = Role.Button) { showDeleteDialog = true }
                )
            }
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
    Ask(
        tr("Delete all app data?"),
        tr("Projects, notes, settings, your logo, saved maps and messages are removed. Your photos stay in the phone gallery."),
        onDismiss, tr("Keep"), main = tr("Delete data"), onMain = onConfirm, danger = true, mainEnabled = armed
    ) {
        OutlinedTextField(
            value = typed, onValueChange = { typed = it }, singleLine = true,
            label = { Text(tr("Type DELETE to confirm")) }, modifier = Modifier.fillMaxWidth()
        )
    }
}
