package com.geotagcamera.geotagginglocationonphoto.ui.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.geotagcamera.geotagginglocationonphoto.i18n.tr
import com.geotagcamera.geotagginglocationonphoto.location.AddressParts
import com.geotagcamera.geotagginglocationonphoto.location.CompassHeading
import com.geotagcamera.geotagginglocationonphoto.location.LocationFix
import com.geotagcamera.geotagginglocationonphoto.stamp.LogoDecoder
import com.geotagcamera.geotagginglocationonphoto.stamp.StampDateFormat
import com.geotagcamera.geotagginglocationonphoto.stamp.StampFields
import com.geotagcamera.geotagginglocationonphoto.stamp.StampOverlay
import com.geotagcamera.geotagginglocationonphoto.stamp.StampTemplate
import com.geotagcamera.geotagginglocationonphoto.stamp.buildStampSpec
import com.geotagcamera.geotagginglocationonphoto.ui.common.AppScaffold
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Settings > Stamp. The preview stays in view: every switch shows its effect at once. */
@Composable
fun StampSettingsScreen(onBack: () -> Unit, viewModel: SettingsViewModel = viewModel()) {
    val loaded by viewModel.fields.collectAsStateWithLifecycle()
    AppScaffold(title = tr("Stamp"), onBack = onBack) { padding ->
        val fields = loaded ?: return@AppScaffold Loading(Modifier.padding(padding))
        Column(Modifier.fillMaxSize().padding(padding)) {
            PinnedPreview(fields)
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) { StampControls(fields, viewModel::update) }
        }
    }
}

/** Everything that changes the stamp. Used by the Stamp page and by the sheet on the camera. */
@Composable
fun StampControls(fields: StampFields, onUpdate: ((StampFields) -> StampFields) -> Unit) {
    val context = LocalContext.current
    val hasCompass = remember { CompassHeading(context).available }

    Column {
        Choices(
            StampTemplate.entries, fields.template,
            label = { if (it == StampTemplate.BAR) tr("Bar") else tr("Minimal") },
            onPick = { template -> onUpdate { it.copy(template = template) } }
        )
        Hint(
            if (fields.template == StampTemplate.BAR) tr("Every field, in a strip across the photo.")
            else tr("A small label with coordinates and time only.")
        )
    }
    SettingsCard(tr("Place")) {
        SwitchRow(tr("Place name"), tr("Town, district and state"), fields.showPlace) { on -> onUpdate { it.copy(showPlace = on) } }
        AnimatedVisibility(fields.showPlace) {
            SwitchRow(tr("Country flag"), null, fields.showCountry) { on -> onUpdate { it.copy(showCountry = on) } }
        }
        SwitchRow(tr("Address"), tr("Street address and Plus Code"), fields.showAddress) { on -> onUpdate { it.copy(showAddress = on) } }
        SwitchRow(tr("Coordinates"), tr("Latitude and longitude"), fields.showCoordinates) { on -> onUpdate { it.copy(showCoordinates = on) } }
        SwitchRow(tr("Map"), tr("Zooms out by itself where there are no roads"), fields.showMap) { on -> onUpdate { it.copy(showMap = on) } }
    }
    SettingsCard(tr("Time")) {
        SwitchRow(tr("Date and time"), null, fields.showTimestamp) { on -> onUpdate { it.copy(showTimestamp = on) } }
        AnimatedVisibility(fields.showTimestamp) {
            Column {
                Choices(
                    StampDateFormat.entries, fields.dateFormat, Modifier.padding(horizontal = 16.dp),
                    label = { tr(it.label) },
                    onPick = { order -> onUpdate { it.copy(dateFormat = order) } }
                )
                if (fields.dateFormat == StampDateFormat.PHONE) {
                    Hint(tr("Follows the phone language. Pick DD/MM if the day should come first."), Modifier.padding(horizontal = 12.dp))
                }
                SwitchRow(tr("Seconds"), tr("The clock on the camera ticks"), fields.showSeconds) { on -> onUpdate { it.copy(showSeconds = on) } }
                SwitchRow(tr("Time zone"), null, fields.showGmtOffset) { on -> onUpdate { it.copy(showGmtOffset = on) } }
            }
        }
    }
    SettingsCard(tr("Readings")) {
        SwitchRow(
            tr("Direction"),
            if (hasCompass) tr("Where the camera points, with a cone on the map") else tr("This phone has no compass"),
            fields.showBearing
        ) { on -> onUpdate { it.copy(showBearing = on) } }
        SwitchRow(tr("GPS accuracy"), null, fields.showAccuracy) { on -> onUpdate { it.copy(showAccuracy = on) } }
        SwitchRow(tr("Altitude"), tr("Height above sea level"), fields.showAltitude) { on -> onUpdate { it.copy(showAltitude = on) } }
        SwitchRow(tr("Weather"), tr("Uses the internet"), fields.showWeather) { on -> onUpdate { it.copy(showWeather = on) } }
    }
}

/** How many of the optional stamp fields are on, for the one-line summary in Settings. */
internal fun StampFields.shownCount(): Int = listOf(
    showPlace, showAddress, showCoordinates, showMap, showTimestamp, showBearing, showAccuracy, showAltitude, showWeather
).count { it }

@Composable
internal fun Loading(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator() }
}

@Composable
internal fun Hint(text: String, modifier: Modifier = Modifier) {
    Text(
        text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.padding(horizontal = 4.dp, vertical = 8.dp)
    )
}

/** Two to four choices side by side. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun <T> Choices(options: List<T>, selected: T, modifier: Modifier = Modifier, label: (T) -> String, onPick: (T) -> Unit) {
    SingleChoiceSegmentedButtonRow(modifier.fillMaxWidth()) {
        options.forEachIndexed { i, option ->
            SegmentedButton(
                selected = option == selected,
                onClick = { if (option != selected) onPick(option) },
                shape = SegmentedButtonDefaults.itemShape(i, options.size),
                // No check icon and up to two lines: a long word must not be cut off at large font sizes.
                icon = {},
                label = { Text(label(option), maxLines = 2, textAlign = TextAlign.Center) }
            )
        }
    }
}

@Composable
internal fun PinnedPreview(fields: StampFields) {
    StampPreview(fields, 190.dp, Modifier.padding(horizontal = 16.dp).padding(bottom = 12.dp).clip(RoundedCornerShape(16.dp)))
}

/** A fixed, recognisable sample so the preview shows every enabled field. */
private val SAMPLE_FIX = LocationFix(
    latitude = 22.572645, longitude = 88.363892, altitudeMeters = 11.0,
    accuracyMeters = 4f, bearingDegrees = 135f, timestampEpochMs = 0L
)

/** The current stamp settings drawn on a sample frame, exactly as the camera would burn them in. */
@Composable
internal fun StampPreview(fields: StampFields, height: Dp, modifier: Modifier = Modifier) {
    val logo by produceState<android.graphics.Bitmap?>(null, fields.orgLogoUri) {
        value = fields.orgLogoUri?.let { path -> withContext(Dispatchers.IO) { LogoDecoder.decode(path) } }
    }
    val spec = remember(fields, logo) {
        buildStampSpec(
            fix = SAMPLE_FIX,
            addressParts = AddressParts(
                place = tr("Kolkata, West Bengal"),
                addressLine = tr("BBD Bagh, Kolkata, West Bengal, 700001"),
                countryCode = "IN", fromCache = false
            ),
            capturedAtEpochMs = System.currentTimeMillis(),
            fields = fields,
            mapTile = SampleMap.tile,
            orgLogo = logo,
            hasSignature = fields.requireSignature,
            weatherChipText = "31°C " + tr("CLEAR")
        )
    }
    Box(
        modifier.fillMaxWidth().height(height).background(
            Brush.verticalGradient(listOf(Color(0xFF8FB3C9), Color(0xFFC9D6CF), Color(0xFF6F7F62), Color(0xFF4A5544)))
        )
    ) { StampOverlay(spec, Modifier.fillMaxSize()) }
}
