package com.geotagcamera.geotagginglocationonphoto.ui.settings

import com.geotagcamera.geotagginglocationonphoto.ui.common.Choices
import com.geotagcamera.geotagginglocationonphoto.ui.common.KeyValue
import com.geotagcamera.geotagginglocationonphoto.ui.common.MainButton
import com.geotagcamera.geotagginglocationonphoto.ui.common.rowLine
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.outlined.Refresh
import java.text.DateFormat
import java.util.Date
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BatterySaver
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.LocalCafe
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.geotagcamera.geotagginglocationonphoto.BuildConfig
import com.geotagcamera.geotagginglocationonphoto.analytics.Analytics
import com.geotagcamera.geotagginglocationonphoto.data.AppTheme
import com.geotagcamera.geotagginglocationonphoto.data.BatterySaver
import com.geotagcamera.geotagginglocationonphoto.i18n.Lang
import com.geotagcamera.geotagginglocationonphoto.i18n.LangStore
import com.geotagcamera.geotagginglocationonphoto.i18n.tr
import com.geotagcamera.geotagginglocationonphoto.profile.UserProfile
import com.geotagcamera.geotagginglocationonphoto.support.ReportThreads
import com.geotagcamera.geotagginglocationonphoto.ui.common.AppScaffold
import com.geotagcamera.geotagginglocationonphoto.ui.common.LocalPowerSaving
import com.geotagcamera.geotagginglocationonphoto.ui.common.rememberPhotoPicker
import com.geotagcamera.geotagginglocationonphoto.ui.common.tellNoPicker
import com.geotagcamera.geotagginglocationonphoto.ui.common.tryLaunch
import com.geotagcamera.geotagginglocationonphoto.ui.consent.AnalyticsConsentDialog
import kotlinx.coroutines.launch
import java.io.File

/** A scrolling page of cards. */
@Composable
private fun Page(padding: PaddingValues, content: @Composable ColumnScope.() -> Unit) = Column(
    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(padding).padding(horizontal = 16.dp).padding(bottom = 24.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
    content = content
)

@Composable
private fun rememberMessages(viewModel: SettingsViewModel): SnackbarHostState {
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(viewModel) { viewModel.messages.collect { snackbar.showSnackbar(it) } }
    return snackbar
}

/** Who the app is set up for, and what every photo says about them. */
@Composable
fun ProfileScreen(onBack: () -> Unit, viewModel: SettingsViewModel = viewModel()) {
    val loaded by viewModel.fields.collectAsStateWithLifecycle()
    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val snackbar = rememberMessages(viewModel)
    val scope = rememberCoroutineScope()
    val pickLogo = rememberPhotoPicker { uri -> viewModel.setOrgLogo(uri) }
    // A profile switch applies at once; the snackbar offers Undo instead of a question first.
    val switchTo: (UserProfile) -> Unit = { next ->
        viewModel.setProfile(next)
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            val result = snackbar.showSnackbar(
                message = tr("Set up for {0}: stamp fields and signature updated", tr(next.title)),
                actionLabel = tr("Undo"),
                duration = SnackbarDuration.Long
            )
            if (result == SnackbarResult.ActionPerformed) viewModel.undoProfileSwitch()
        }
    }

    AppScaffold(title = tr("Profile"), onBack = onBack, snackbarHostState = snackbar) { padding ->
        val fields = loaded ?: return@AppScaffold Loading(Modifier.padding(padding))
        Column(Modifier.fillMaxSize().padding(padding)) {
            PinnedPreview(fields)
            Page(PaddingValues(0.dp)) {
                SettingsCard(tr("Set up for")) {
                    Choices(UserProfile.entries, profile, Modifier.padding(horizontal = 16.dp).padding(top = 8.dp), label = { tr(it.title) }, onPick = switchTo)
                    Hint(tr(profile.summary) + " " + tr("Switching applies its recommended stamp fields."), Modifier.padding(horizontal = 12.dp, vertical = 8.dp))
                }
                SettingsCard(tr("On every photo")) {
                    // Local text state: the field never waits on a DataStore round trip,
                    // so fast typing can't drop characters or move the cursor.
                    var name by rememberSaveable { mutableStateOf(fields.orgLabel) }
                    OutlinedTextField(
                        value = name,
                        onValueChange = { value -> name = value; viewModel.update { it.copy(orgLabel = value) } },
                        label = { Text(tr("Name or organisation")) },
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                        singleLine = true
                    )
                    if (name.isNotBlank()) SwitchRow(tr("Show the name"), null, fields.showOrgLabelToggle) { on -> viewModel.update { it.copy(showOrgLabelToggle = on) } }
                    var text by rememberSaveable { mutableStateOf(fields.customText) }
                    OutlinedTextField(
                        value = text,
                        onValueChange = { value -> text = value.take(120); viewModel.update { it.copy(customText = value.take(120)) } },
                        label = { Text(tr("Fixed text (optional)")) },
                        supportingText = { Text(tr("For example a contract number. A note for one photo is set on the camera.")) },
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                        singleLine = true
                    )
                    if (text.isNotBlank()) SwitchRow(tr("Show the text"), null, fields.showCustomText) { on -> viewModel.update { it.copy(showCustomText = on) } }
                    val logo = fields.orgLogoUri
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            Modifier.size(52.dp).clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.surfaceVariant),
                            contentAlignment = Alignment.Center
                        ) {
                            if (logo != null) AsyncImage(
                                model = File(logo), contentDescription = tr("Your logo"), contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize().padding(4.dp)
                            ) else Icon(Icons.Outlined.Image, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        OutlinedButton(onClick = pickLogo) { Text(if (logo != null) tr("Replace logo") else tr("Choose logo")) }
                        if (logo != null) IconButton(onClick = viewModel::clearOrgLogo) {
                            Icon(Icons.Outlined.Delete, contentDescription = tr("Remove logo"))
                        }
                    }
                    if (logo != null) SwitchRow(tr("Show the logo"), null, fields.showOrgLogo) { on -> viewModel.update { it.copy(showOrgLogo = on) } }
                }
                SettingsCard(tr("Small marks")) {
                    SwitchRow(tr("Signed mark"), tr("Shows SIGNED when a signature is attached"), fields.showSignatureField) { on -> viewModel.update { it.copy(showSignatureField = on) } }
                    SwitchRow(tr("App mark"), tr("Small GeoTag Camera mark"), fields.showBrandMark) { on -> viewModel.update { it.copy(showBrandMark = on) } }
                }
            }
        }
    }
}

/** What happens when a photo is taken, and which files are saved. */
@Composable
fun CameraSavingScreen(onBack: () -> Unit, onOpenBattery: () -> Unit, viewModel: SettingsViewModel = viewModel()) {
    val context = LocalContext.current
    val loaded by viewModel.fields.collectAsStateWithLifecycle()
    val autoDismiss by viewModel.autoDismissReview.collectAsStateWithLifecycle()
    val bestQuality by viewModel.bestQuality.collectAsStateWithLifecycle()
    val lowLight by viewModel.lowLightBoost.collectAsStateWithLifecycle()
    val cleanCopy by viewModel.cleanCopy.collectAsStateWithLifecycle()
    val copyFolder by viewModel.copyFolder.collectAsStateWithLifecycle()
    val saver by viewModel.batterySaver.collectAsStateWithLifecycle()
    val pickFolder = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri -> uri?.let { viewModel.setCopyFolder(it) } }

    AppScaffold(title = tr("Camera and saving"), onBack = onBack, snackbarHostState = rememberMessages(viewModel)) { padding ->
        val fields = loaded ?: return@AppScaffold Loading(Modifier.padding(padding))
        Page(padding) {
            SettingsCard { NavRow(Icons.Outlined.BatterySaver, tr("Battery saver"), saverHint(saver), onClick = onOpenBattery) }
            SettingsCard(tr("When you take a photo")) {
                SwitchRow(tr("Ask for a signature"), tr("Before each photo is saved"), fields.requireSignature) { on -> viewModel.update { it.copy(requireSignature = on) } }
                SwitchRow(tr("Return to camera"), tr("At once, while the photo is saved"), autoDismiss, onChange = viewModel::setAutoDismissReview)
                SwitchRow(tr("Best quality"), tr("The shutter takes a moment longer"), bestQuality, onChange = viewModel::setBestQuality)
                SwitchRow(tr("Low-light boost"), tr("On phones that support it, with the flash off"), lowLight, onChange = viewModel::setLowLightBoost)
            }
            SettingsCard(tr("What is saved")) {
                SwitchRow(tr("Also save without the stamp"), tr("A second file. It keeps place and time"), cleanCopy, onChange = viewModel::setCleanCopy)
                NavRow(
                    Icons.Outlined.Folder, tr("Copy to a folder"),
                    copyFolder?.let { folderLabel(it) } ?: tr("Off. For example a folder on your SD card")
                ) { if (!pickFolder.tryLaunch(null)) tellNoPicker(context) }
                if (copyFolder != null) TextButton(onClick = { viewModel.setCopyFolder(null) }, modifier = Modifier.padding(start = 4.dp)) { Text(tr("Stop copying")) }
            }
        }
    }
}

private fun saverHint(saver: BatterySaver) = when (saver) {
    BatterySaver.OFF -> tr("Off")
    BatterySaver.AUTO -> tr("Starts by itself at 15%")
    BatterySaver.ON -> tr("On")
}

/** The three ways to use the battery saver, and an honest list of what it does. */
@Composable
fun BatterySaverScreen(onBack: () -> Unit, viewModel: SettingsViewModel = viewModel()) {
    val saver by viewModel.batterySaver.collectAsStateWithLifecycle()
    AppScaffold(title = tr("Battery saver"), onBack = onBack) { padding ->
        Page(padding) {
            Choices(
                BatterySaver.entries, saver,
                label = {
                    when (it) {
                        BatterySaver.OFF -> tr("Off")
                        BatterySaver.AUTO -> tr("Automatic")
                        BatterySaver.ON -> tr("On")
                    }
                }
            ) { viewModel.setBatterySaver(it) }
            val how = when (saver) {
                BatterySaver.OFF -> tr("The app never saves battery by itself.")
                BatterySaver.AUTO -> tr("Starts at 15%, or with your phone's battery saver.")
                BatterySaver.ON -> tr("Always on, until you turn it off.")
            }
            Text(
                if (LocalPowerSaving.current && saver == BatterySaver.AUTO) how + " " + tr("It is working now.") else how,
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 4.dp)
            )
            SettingsCard(tr("What changes")) {
                KeyValue(tr("Camera"), tr("Rests after 30 seconds without a touch. A tap or the shutter wakes it"))
                KeyValue(tr("Pages"), tr("Dark, also when you chose day"))
                KeyValue(tr("Preview"), tr("A little less smooth"))
                KeyValue(tr("Location"), tr("Read less often between photos"))
                KeyValue(tr("Weather"), tr("Not updated"))
                KeyValue(tr("Movement"), tr("Off"))
            }
            SettingsCard(tr("What never changes")) {
                KeyValue(tr("Photo"), tr("Same size and quality"))
                KeyValue(tr("Place"), tr("Each photo still gets a fresh location"))
                KeyValue(tr("Signature"), tr("Every photo is signed"))
            }
        }
    }
}

@Composable
private fun ChoiceRow(title: String, subtitle: String, selected: Boolean, onClick: () -> Unit) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = { Text(subtitle) },
        trailingContent = { RadioButton(selected = selected, onClick = null) },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.rowLine(16.dp).selectable(selected, role = Role.RadioButton, onClick = onClick)
    )
}

@Composable
fun AppearanceScreen(onBack: () -> Unit, onOpenLanguage: () -> Unit, viewModel: SettingsViewModel = viewModel()) {
    val theme by viewModel.theme.collectAsStateWithLifecycle()
    AppScaffold(title = if (LangStore.ENABLED) tr("Appearance and language") else tr("Appearance"), onBack = onBack) { padding ->
        Page(padding) {
            if (LangStore.ENABLED) SettingsCard {
                // Always also in English, so a wrong choice can be undone.
                NavRow(
                    Icons.Outlined.Translate, if (Lang.code == Lang.ENGLISH) "Language" else tr("Language") + " / Language",
                    Lang.locale.getDisplayLanguage(Lang.locale), onClick = onOpenLanguage
                )
            }
            SettingsCard {
                ChoiceRow(themeLabel(AppTheme.PHONE), tr("Changes with your phone"), theme == AppTheme.PHONE) { viewModel.setTheme(AppTheme.PHONE) }
                ChoiceRow(themeLabel(AppTheme.DAY), tr("Light pages, easy to read in the sun"), theme == AppTheme.DAY) { viewModel.setTheme(AppTheme.DAY) }
                ChoiceRow(themeLabel(AppTheme.NIGHT), tr("Dark pages, easy on the eyes"), theme == AppTheme.NIGHT) { viewModel.setTheme(AppTheme.NIGHT) }
            }
            if (LocalPowerSaving.current) Hint(tr("The pages are dark now, because the battery saver is working."))
            Hint(tr("The camera is always dark, so you can judge the picture."))
        }
    }
}

@Composable
fun HelpScreen(onBack: () -> Unit, onReport: () -> Unit, onOpenThread: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val threads by ReportThreads.threads.collectAsStateWithLifecycle()
    var refreshing by remember { mutableStateOf(false) }
    suspend fun refresh(quiet: Boolean) {
        refreshing = true
        val r = ReportThreads.refresh(context)
        refreshing = false
        if (!quiet) when (r) {
            is ReportThreads.Outcome.Checked -> snackbar.showSnackbar(if (r.newlyAnswered.isEmpty()) tr("No new answers.") else tr("New answer received."))
            is ReportThreads.Outcome.Rejected -> snackbar.showSnackbar(r.message)
            ReportThreads.Outcome.Offline -> snackbar.showSnackbar(tr("No connection. Answers will arrive later."))
        }
    }
    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) { ReportThreads.all(context) }
        refresh(quiet = true)
    }
    AppScaffold(
        title = tr("Help and reports"), onBack = onBack, snackbarHostState = snackbar,
        actions = {
            if (refreshing) CircularProgressIndicator(Modifier.padding(12.dp).size(20.dp), strokeWidth = 2.dp)
            else if (threads.isNotEmpty()) IconButton(onClick = { scope.launch { refresh(quiet = false) } }) { Icon(Icons.Outlined.Refresh, contentDescription = tr("Check for answers")) }
        }
    ) { padding ->
        Page(padding) {
            Text(
                tr("Something wrong, or something missing? Write to the person who makes this app."),
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 4.dp)
            )
            MainButton(tr("Write to the developer"), onReport)
            if (threads.isEmpty()) Hint(tr("Your messages and the answers appear here."))
            else SettingsCard(tr("Your messages")) {
                threads.forEach { t ->
                    ListItem(
                        headlineContent = { Text(t.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = if (t.unread) FontWeight.SemiBold else FontWeight.Normal) },
                        supportingContent = { Text(DateFormat.getDateInstance(DateFormat.MEDIUM, Lang.locale).format(Date(t.lastActivityMs))) },
                        trailingContent = {
                            val state = when {
                                t.gone -> tr("Ended")
                                t.closed -> tr("Closed")
                                t.developerCount > 0 -> tr("Answered")
                                else -> tr("Waiting")
                            }
                            if (t.unread) Badge(state) else Text(state, style = MaterialTheme.typography.bodyMedium)
                        },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        modifier = Modifier.rowLine(16.dp).clickable(role = Role.Button) { onOpenThread(t.id) }
                    )
                }
            }
            if (Analytics.isAvailable) {
                var showConsent by remember { mutableStateOf(false) }
                val consent by Analytics.consent.collectAsStateWithLifecycle()
                SettingsCard {
                    NavRow(
                        Icons.Outlined.Insights, tr("Usage statistics"),
                        when {
                            consent.demographics -> tr("On, with approximate demographics")
                            consent.usage -> tr("On, anonymous usage only")
                            else -> tr("Off")
                        }
                    ) { showConsent = true }
                }
                if (showConsent) AnalyticsConsentDialog(onDone = { showConsent = false })
            }
            if (BuildConfig.DONATE_URL.isNotEmpty()) {
                val uriHandler = LocalUriHandler.current
                SettingsCard {
                    NavRow(Icons.Outlined.LocalCafe, tr("Buy me a coffee"), tr("The app stays free, without ads")) {
                        runCatching { uriHandler.openUri(BuildConfig.DONATE_URL) }
                    }
                }
            }
        }
    }
}

/**
 * A readable name for a picked tree Uri. Its document id is "volume:path":
 * "primary:DCIM/Geo" becomes "Internal storage > DCIM/Geo", and any other volume
 * (an SD card or USB drive id such as "1A2B-3C4D") becomes "SD card > Photos".
 */
private fun folderLabel(uri: String): String = runCatching {
    val id = android.net.Uri.parse(uri).lastPathSegment?.substringAfter("tree/")?.ifBlank { null } ?: return@runCatching null
    if (':' !in id) return@runCatching id
    val volume = id.substringBefore(':')
    val path = id.substringAfter(':').trim('/')
    val root = when {
        volume.equals("primary", ignoreCase = true) -> tr("Internal storage")
        volume.equals("home", ignoreCase = true) -> tr("Documents")
        volume.equals("downloads", ignoreCase = true) || volume.equals("raw", ignoreCase = true) -> tr("Downloads")
        else -> tr("SD card")
    }
    if (path.isEmpty()) root else "$root > $path"
}.getOrNull() ?: tr("Folder selected")
