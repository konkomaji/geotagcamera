package com.geotagcamera.geotagginglocationonphoto.ui.settings

import com.geotagcamera.geotagginglocationonphoto.i18n.Lang
import com.geotagcamera.geotagginglocationonphoto.i18n.LangStore
import com.geotagcamera.geotagginglocationonphoto.i18n.tr
import com.geotagcamera.geotagginglocationonphoto.i18n.trKey
import com.geotagcamera.geotagginglocationonphoto.i18n.trn
import androidx.compose.foundation.lazy.LazyColumn

import androidx.compose.material3.IconButton
import androidx.compose.runtime.collectAsState
import androidx.compose.material.icons.outlined.Insights
import com.geotagcamera.geotagginglocationonphoto.BuildConfig
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.material.icons.outlined.LocalCafe
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.geotagcamera.geotagginglocationonphoto.location.AddressParts
import com.geotagcamera.geotagginglocationonphoto.location.CompassHeading
import com.geotagcamera.geotagginglocationonphoto.location.LocationFix
import com.geotagcamera.geotagginglocationonphoto.stamp.LogoDecoder
import com.geotagcamera.geotagginglocationonphoto.stamp.StampDateFormat
import com.geotagcamera.geotagginglocationonphoto.stamp.StampFields
import com.geotagcamera.geotagginglocationonphoto.stamp.StampOverlay
import com.geotagcamera.geotagginglocationonphoto.stamp.StampTemplate
import com.geotagcamera.geotagginglocationonphoto.stamp.buildStampSpec
import com.geotagcamera.geotagginglocationonphoto.stamp.stampDateTimePattern
import com.geotagcamera.geotagginglocationonphoto.ui.common.AppScaffold
import com.geotagcamera.geotagginglocationonphoto.ui.common.rememberPhotoPicker
import com.geotagcamera.geotagginglocationonphoto.ui.common.tellNoPicker
import com.geotagcamera.geotagginglocationonphoto.ui.common.tryLaunch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import com.geotagcamera.geotagginglocationonphoto.profile.UserProfile

private data class StampToggle(
    val label: String,
    val description: String,
    val isChecked: (StampFields) -> Boolean,
    val apply: (StampFields, Boolean) -> StampFields
)

// The most-changed fields; the rest sit behind "More fields".
private val SURFACED = listOf(
    StampToggle(trKey("Place name"), trKey("Town, district and state, as the top line"), { it.showPlace }, { f, v -> f.copy(showPlace = v) }),
    StampToggle(trKey("Address"), trKey("Reverse-geocoded address and Plus Code"), { it.showAddress }, { f, v -> f.copy(showAddress = v) }),
    StampToggle(trKey("Coordinates"), trKey("Latitude and longitude"), { it.showCoordinates }, { f, v -> f.copy(showCoordinates = v) }),
    StampToggle(trKey("Date & time"), trKey("When the photo was taken"), { it.showTimestamp }, { f, v -> f.copy(showTimestamp = v) }),
    StampToggle(trKey("Map thumbnail"), trKey("Small street map (uses network)"), { it.showMap }, { f, v -> f.copy(showMap = v) })
)

private val BEARING = trKey("Bearing")

private val MORE = listOf(
    StampToggle(trKey("Country flag"), trKey("Beside the place name"), { it.showCountry }, { f, v -> f.copy(showCountry = v) }),
    StampToggle(trKey("GMT offset"), trKey("Time-zone offset after the time"), { it.showGmtOffset }, { f, v -> f.copy(showGmtOffset = v) }),
    StampToggle(trKey("Altitude"), trKey("Height above sea level"), { it.showAltitude }, { f, v -> f.copy(showAltitude = v) }),
    StampToggle(trKey("Accuracy"), trKey("GPS accuracy radius"), { it.showAccuracy }, { f, v -> f.copy(showAccuracy = v) }),
    StampToggle(BEARING, trKey("Where the camera points, with a cone on the map"), { it.showBearing }, { f, v -> f.copy(showBearing = v) }),
    StampToggle(trKey("Weather"), trKey("Temperature and conditions (uses network)"), { it.showWeather }, { f, v -> f.copy(showWeather = v) }),
    StampToggle(trKey("Organisation name"), trKey("Your organisation's name in the footer"), { it.showOrgLabelToggle }, { f, v -> f.copy(showOrgLabelToggle = v) }),
    StampToggle(trKey("Organisation logo"), trKey("Your logo in the footer"), { it.showOrgLogo }, { f, v -> f.copy(showOrgLogo = v) }),
    StampToggle(trKey("Signed mark"), trKey("Shows SIGNED when a signature is attached"), { it.showSignatureField }, { f, v -> f.copy(showSignatureField = v) }),
    StampToggle(trKey("App mark"), trKey("Small GeoTag Camera mark"), { it.showBrandMark }, { f, v -> f.copy(showBrandMark = v) }),
    StampToggle(trKey("Custom text"), trKey("Your fixed line from Organisation"), { it.showCustomText }, { f, v -> f.copy(showCustomText = v) })
)

/** A fixed, recognisable sample so the preview shows every enabled field. */
private val SAMPLE_FIX = LocationFix(
    latitude = 22.572645, longitude = 88.363892, altitudeMeters = 11.0,
    accuracyMeters = 4f, bearingDegrees = 135f, timestampEpochMs = 0L
)
private val SAMPLE_ADDRESS = AddressParts(
    place = tr("Kolkata, West Bengal"),
    addressLine = tr("BBD Bagh, Kolkata, West Bengal, 700001"),
    countryCode = "IN", fromCache = false
)

@Composable
fun SettingsScreen(
    onOpenVerify: () -> Unit = {},
    onOpenAboutLegal: () -> Unit = {},
    onOpenOfflineMaps: () -> Unit = {},
    onOpenReport: () -> Unit = {},
    onOpenLanguage: () -> Unit = {},
    onOpenMyReports: () -> Unit = {},
    viewModel: SettingsViewModel = viewModel()
) {
    val loaded by viewModel.fields.collectAsStateWithLifecycle()
    val autoDismiss by viewModel.autoDismissReview.collectAsStateWithLifecycle()
    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val snackbar = remember { androidx.compose.material3.SnackbarHostState() }
    androidx.compose.runtime.LaunchedEffect(viewModel) {
        viewModel.messages.collect { snackbar.showSnackbar(it) }
    }

    AppScaffold(title = tr("Settings"), snackbarHostState = snackbar) { padding ->
        val fields = loaded
        if (fields == null) {
            Box(Modifier.fillMaxSize().padding(padding), Alignment.Center) { CircularProgressIndicator() }
            return@AppScaffold
        }
        SettingsContent(
            fields = fields,
            autoDismiss = autoDismiss,
            profile = profile,
            contentPadding = padding,
            snackbar = snackbar,
            viewModel = viewModel,
            onOpenVerify = onOpenVerify,
            onOpenAboutLegal = onOpenAboutLegal,
            onOpenOfflineMaps = onOpenOfflineMaps,
            onOpenReport = onOpenReport,
            onOpenLanguage = onOpenLanguage,
            onOpenMyReports = onOpenMyReports
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsContent(
    fields: StampFields,
    autoDismiss: Boolean,
    profile: UserProfile,
    contentPadding: PaddingValues,
    snackbar: androidx.compose.material3.SnackbarHostState,
    viewModel: SettingsViewModel,
    onOpenVerify: () -> Unit,
    onOpenAboutLegal: () -> Unit,
    onOpenOfflineMaps: () -> Unit,
    onOpenReport: () -> Unit,
    onOpenLanguage: () -> Unit,
    onOpenMyReports: () -> Unit
) {
    var showAll by rememberSaveable(profile) { mutableStateOf(profile.showsAllSettings) }
    val pickLogo = rememberPhotoPicker { uri -> viewModel.setOrgLogo(uri) }
    // A profile switch applies at once; the snackbar offers Undo instead of a confirm dialog first.
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val switchProfile: (UserProfile) -> Unit = { next ->
        viewModel.setProfile(next)
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            val result = snackbar.showSnackbar(
                message = tr("Set up for {0}: stamp fields and signature updated", tr(next.title)),
                actionLabel = tr("Undo"),
                duration = androidx.compose.material3.SnackbarDuration.Long
            )
            if (result == androidx.compose.material3.SnackbarResult.ActionPerformed) viewModel.undoProfileSwitch()
        }
    }

    // Lazy: only the cards on screen are built, so opening Settings costs one short frame
    // instead of building every card at once (measured 57 ms on a mid-range phone).
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(contentPadding),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
        StampPreview(fields)
        }

        item {
        SettingsCard(tr("Set up for")) {
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                UserProfile.entries.forEachIndexed { i, p ->
                    SegmentedButton(
                        selected = p == profile,
                        onClick = { if (p != profile) switchProfile(p) },
                        shape = SegmentedButtonDefaults.itemShape(i, UserProfile.entries.size),
                        // No check icon and up to two lines: "Professional" must not be cut off at large font sizes.
                        icon = {},
                        label = {
                            Text(
                                tr(p.title),
                                maxLines = 2,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                            )
                        }
                    )
                }
            }
            Text(
                tr(profile.summary) + " " + tr("Switching applies its recommended stamp fields."),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
            )
        }
        }

        item {
        SettingsCard(tr("Stamp style")) {
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                StampTemplate.entries.forEachIndexed { i, template ->
                    SegmentedButton(
                        selected = template == fields.template,
                        onClick = { viewModel.update { it.copy(template = template) } },
                        shape = SegmentedButtonDefaults.itemShape(i, StampTemplate.entries.size),
                        label = { Text(template.label) }
                    )
                }
            }
            Text(
                when (fields.template) {
                    StampTemplate.BAR -> tr("Every enabled field in a strip across the top or bottom of the photo.")
                    StampTemplate.MINIMAL -> tr("A small label with coordinates and time only.")
                } + " " + tr("To move it, hold the stamp on the camera screen and drag."),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
            )
        }
        }

        item {
        SettingsCard(tr("Stamp date")) {
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                StampDateFormat.entries.forEachIndexed { i, order ->
                    SegmentedButton(
                        selected = order == fields.dateFormat,
                        onClick = { viewModel.update { it.copy(dateFormat = order) } },
                        shape = SegmentedButtonDefaults.itemShape(i, StampDateFormat.entries.size),
                        icon = {},
                        label = { Text(tr(order.label), maxLines = 1) }
                    )
                }
            }
            val sample = remember(fields.dateFormat) {
                val locale = Lang.locale
                java.text.SimpleDateFormat(stampDateTimePattern(locale, fields.dateFormat), locale)
                    .format(java.util.Date())
            }
            Text(
                tr("Today: {0}", sample) + (if (fields.dateFormat == StampDateFormat.PHONE) "\n" + tr("Follows the phone language. Pick DD/MM if the day should come first.") else ""),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
            )
        }
        }

        item {
        SettingsCard(tr("Stamp fields")) {
            SURFACED.forEach { ToggleRow(it, fields, viewModel) }
            AnimatedVisibility(visible = showAll) {
                Column { MORE.forEach { ToggleRow(it, fields, viewModel) } }
            }
            TextButton(
                onClick = { showAll = !showAll },
                modifier = Modifier.padding(horizontal = 8.dp)
            ) {
                Icon(if (showAll) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text(if (showAll) tr("Fewer fields") else tr("More fields ({0})", MORE.size))
            }
        }
        }

        item {
        SettingsCard(tr("Organisation")) {
            Column(Modifier.padding(horizontal = 16.dp).padding(bottom = 16.dp)) {
                // Local text state: the field never waits on a DataStore round trip,
                // so fast typing can't drop characters or move the cursor.
                var orgText by rememberSaveable { mutableStateOf(fields.orgLabel) }
                OutlinedTextField(
                    value = orgText,
                    onValueChange = { value ->
                        orgText = value
                        viewModel.update { it.copy(orgLabel = value) }
                    },
                    label = { Text(tr("College, company or project name")) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                Spacer(Modifier.height(12.dp))
                var customText by rememberSaveable { mutableStateOf(fields.customText) }
                OutlinedTextField(
                    value = customText,
                    onValueChange = { value ->
                        customText = value.take(120)
                        viewModel.update { it.copy(customText = customText) }
                    },
                    label = { Text(tr("Text on every photo (optional)")) },
                    supportingText = { Text(tr("For example a contract number or inspector name. Per-shot notes are set on the camera screen.")) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    val logoPath = fields.orgLogoUri
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                        contentAlignment = Alignment.Center
                    ) {
                        if (logoPath != null) {
                            AsyncImage(
                                model = File(logoPath),
                                contentDescription = tr("Organisation logo"),
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize().padding(4.dp)
                            )
                        } else {
                            Icon(Icons.Outlined.Image, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    OutlinedButton(onClick = pickLogo) { Text(if (logoPath != null) tr("Replace logo") else tr("Choose logo")) }
                    if (logoPath != null) {
                        IconButton(onClick = { viewModel.clearOrgLogo() }) {
                            Icon(Icons.Outlined.Delete, contentDescription = tr("Remove logo"))
                        }
                    }
                }
            }
        }
        }

        item {
        SettingsCard(tr("Capture")) {
            // Field keeps this one tucked away unless it's already on.
            if (profile.showsAllSettings || fields.requireSignature || showAll) {
                SwitchRow(
                    title = tr("Require signature"),
                    subtitle = tr("Ask for a signature before each photo is saved"),
                    checked = fields.requireSignature,
                    onChange = { checked -> viewModel.update { it.copy(requireSignature = checked) } }
                )
            }
            SwitchRow(
                title = tr("Auto-close review"),
                subtitle = tr("Go back to the camera 4 seconds after each photo"),
                checked = autoDismiss,
                onChange = { checked -> viewModel.setAutoDismissReview(checked) }
            )
            val bestQuality by viewModel.bestQuality.collectAsStateWithLifecycle()
            SwitchRow(
                title = tr("Best photo quality"),
                subtitle = tr("More detail and less noise; the shutter takes a moment longer"),
                checked = bestQuality,
                onChange = { viewModel.setBestQuality(it) }
            )
            val lowLightBoost by viewModel.lowLightBoost.collectAsStateWithLifecycle()
            SwitchRow(
                title = tr("Low-light boost"),
                subtitle = tr("Brighter view and photos in the dark, on phones that support it. Works with the flash set to off"),
                checked = lowLightBoost,
                onChange = { viewModel.setLowLightBoost(it) }
            )
            val copyFolder by viewModel.copyFolder.collectAsStateWithLifecycle()
            val context = androidx.compose.ui.platform.LocalContext.current
            val pickFolder = androidx.activity.compose.rememberLauncherForActivityResult(
                androidx.activity.result.contract.ActivityResultContracts.OpenDocumentTree()
            ) { uri -> uri?.let { viewModel.setCopyFolder(it) } }
            HorizontalDivider(Modifier.padding(start = 16.dp))
            NavRow(
                Icons.Outlined.Folder,
                tr("Also copy photos to a folder"),
                copyFolder?.let { folderLabel(it) } ?: tr("Off. Pick a folder, for example on your SD card"),
                onClick = { if (!pickFolder.tryLaunch(null)) tellNoPicker(context) }
            )
            if (copyFolder != null) {
                TextButton(onClick = { viewModel.setCopyFolder(null) }, modifier = Modifier.padding(start = 8.dp)) {
                    Text(tr("Stop copying"))
                }
            }
        }
        }

        item {
        SettingsCard(tr("More")) {
            if (LangStore.ENABLED) {
                NavRow(Icons.Outlined.Translate, if (Lang.code == Lang.ENGLISH) "Language" else tr("Language") + " / Language", tr("Download a language and switch the app to it"), onOpenLanguage)
                HorizontalDivider(Modifier.padding(start = 56.dp))
            }
            NavRow(Icons.Outlined.Map, tr("Offline maps"), tr("Save areas so the stamp map works without signal"), onOpenOfflineMaps)
            HorizontalDivider(Modifier.padding(start = 56.dp))
            NavRow(Icons.Outlined.VerifiedUser, tr("Verify a photo"), tr("Check any image's proof, even one you didn't take"), onOpenVerify)
            HorizontalDivider(Modifier.padding(start = 56.dp))
            NavRow(Icons.Outlined.Info, tr("About & legal"), tr("Privacy, terms, licences, delete app data"), onOpenAboutLegal)
            HorizontalDivider(Modifier.padding(start = 56.dp))
            NavRow(Icons.Outlined.BugReport, tr("Report a problem"), tr("Write to the developer, with device details if you like"), onOpenReport)
            HorizontalDivider(Modifier.padding(start = 56.dp))
            val myThreads by com.geotagcamera.geotagginglocationonphoto.support.ReportThreads.threads.collectAsStateWithLifecycle()
            val unread = myThreads.count { it.unread }
            NavRow(
                Icons.Outlined.Forum,
                tr("My reports"),
                when {
                    unread > 0 -> trn(unread, "{0} new answer from the developer", "{0} new answers from the developer")
                    myThreads.isEmpty() -> tr("Answers to reports you send appear here")
                    else -> trn(myThreads.size, "{0} sent, read answers and reply", "{0} sent, read answers and reply")
                },
                onOpenMyReports
            )
            if (com.geotagcamera.geotagginglocationonphoto.analytics.Analytics.isAvailable) {
                var showConsent by remember { mutableStateOf(false) }
                val consent by com.geotagcamera.geotagginglocationonphoto.analytics.Analytics.consent.collectAsState()
                HorizontalDivider(Modifier.padding(start = 56.dp))
                NavRow(
                    Icons.Outlined.Insights, tr("Usage statistics"),
                    when {
                        consent.demographics -> tr("On, with approximate demographics")
                        consent.usage -> tr("On, anonymous usage only")
                        else -> tr("Off")
                    }
                ) { showConsent = true }
                if (showConsent) com.geotagcamera.geotagginglocationonphoto.ui.consent.AnalyticsConsentDialog(onDone = { showConsent = false })
            }
            if (BuildConfig.DONATE_URL.isNotEmpty()) {
                val uriHandler = LocalUriHandler.current
                HorizontalDivider(Modifier.padding(start = 56.dp))
                NavRow(Icons.Outlined.LocalCafe, tr("Buy me a coffee"), tr("Free, no ads, no tracking. Support keeps it that way"), {
                    runCatching { uriHandler.openUri(BuildConfig.DONATE_URL) }
                })
            }
        }
        }
    }
}

/** The current stamp settings drawn on a sample frame, exactly as the camera would burn them in. */
@Composable
private fun StampPreview(fields: StampFields) {
    val logo by produceState<android.graphics.Bitmap?>(null, fields.orgLogoUri) {
        value = fields.orgLogoUri?.let { path -> withContext(Dispatchers.IO) { LogoDecoder.decode(path) } }
    }
    val spec = remember(fields, logo) {
        buildStampSpec(
            fix = SAMPLE_FIX,
            addressParts = SAMPLE_ADDRESS,
            capturedAtEpochMs = System.currentTimeMillis(),
            fields = fields,
            mapTile = SampleMap.tile,
            orgLogo = logo,
            hasSignature = fields.requireSignature,
            weatherChipText = "31°C " + tr("CLEAR")
        )
    }
    Column {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp)
                .aspectRatio(4f / 3f)
                .clip(RoundedCornerShape(16.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFF8FB3C9), Color(0xFFC9D6CF), Color(0xFF6F7F62), Color(0xFF4A5544))
                    )
                )
        ) {
            StampOverlay(spec, Modifier.fillMaxSize())
        }
        Text(
            tr("Preview with a sample location and map"),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 6.dp, start = 4.dp)
        )
    }
}

@Composable
private fun SettingsCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(vertical = 8.dp)
    ) {
        Text(
            title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
        )
        content()
    }
}

@Composable
private fun ToggleRow(toggle: StampToggle, fields: StampFields, viewModel: SettingsViewModel) {
    val context = LocalContext.current
    val hasCompass = remember { CompassHeading(context).available }
    SwitchRow(
        title = tr(toggle.label),
        subtitle = if (toggle.label == BEARING && !hasCompass) tr("This phone has no compass") else tr(toggle.description),
        checked = toggle.isChecked(fields),
        onChange = { checked -> viewModel.update { toggle.apply(it, checked) } }
    )
}

@Composable
private fun SwitchRow(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = { Text(subtitle) },
        trailingContent = { Switch(checked = checked, onCheckedChange = null) },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        // The whole row toggles, not just the small switch.
        modifier = Modifier.clickable { onChange(!checked) }
    )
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

@Composable
private fun NavRow(icon: ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    ListItem(
        leadingContent = { Icon(icon, contentDescription = null) },
        headlineContent = { Text(title) },
        supportingContent = { Text(subtitle) },
        trailingContent = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null) },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.clickable(onClick = onClick)
    )
}

private val StampTemplate.label: String
    get() = when (this) {
        StampTemplate.BAR -> tr("Bar")
        StampTemplate.MINIMAL -> tr("Minimal")
    }
