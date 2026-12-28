package com.geotagcamera.geotagginglocationonphoto.ui.maps

import com.geotagcamera.geotagginglocationonphoto.i18n.tr
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.LocationOff
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SignalCellularAlt
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.geotagcamera.geotagginglocationonphoto.location.map.MapEngine
import com.geotagcamera.geotagginglocationonphoto.location.map.OfflineArea
import com.geotagcamera.geotagginglocationonphoto.location.map.OfflineMaps
import com.geotagcamera.geotagginglocationonphoto.ui.common.AppScaffold
import com.geotagcamera.geotagginglocationonphoto.util.NetworkState
import com.geotagcamera.geotagginglocationonphoto.ui.permissions.hasLocationPermission
import com.geotagcamera.geotagginglocationonphoto.ui.permissions.openAppSettings
import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.ActivityCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.util.Locale

/**
 * Save map areas so the stamp map works with no signal. Areas you shoot in
 * while online are cached automatically; this screen is for planned trips.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OfflineMapsScreen(onBack: () -> Unit, viewModel: OfflineMapsViewModel = viewModel()) {
    val areas by viewModel.areas.collectAsStateWithLifecycle()
    val here by viewModel.here.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val network by viewModel.network.collectAsStateWithLifecycle(NetworkState.UNMETERED)
    val snackbar = remember { SnackbarHostState() }
    var confirmDelete by remember { mutableStateOf<OfflineArea?>(null) }
    var confirmMetered by remember { mutableStateOf<Int?>(null) }
    val starting by viewModel.starting.collectAsStateWithLifecycle()

    // Location access: without it "Save this area" has nothing to centre on. Offer the
    // system dialog, and once Android stops showing it ("Don't ask again"), the app's settings page.
    val context = LocalContext.current
    var hasLocation by remember { mutableStateOf(hasLocationPermission(context)) }
    var permanentlyDenied by rememberSaveable { mutableStateOf(false) }
    val askLocation = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        hasLocation = result.values.any { it }
        if (hasLocation) {
            permanentlyDenied = false
            viewModel.locate()
        } else {
            val activity = context.findActivity()
            permanentlyDenied = activity != null &&
                !ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.ACCESS_FINE_LOCATION) &&
                !ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.ACCESS_COARSE_LOCATION)
        }
    }
    // Coming back from system Settings: pick up a newly granted permission.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val now = hasLocationPermission(context)
                if (now && !hasLocation) { permanentlyDenied = false; viewModel.locate() }
                hasLocation = now
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(message) {
        message?.let { snackbar.showSnackbar(it); viewModel.messageShown() }
    }

    AppScaffold(title = tr("Offline maps"), onBack = onBack, snackbarHostState = snackbar) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            item { ConnectionRow(network) }
            item {
                SaveAreaCard(
                    here = here,
                    network = network,
                    starting = starting,
                    hasLocation = hasLocation,
                    permanentlyDenied = permanentlyDenied,
                    onAskLocation = {
                        askLocation.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
                    },
                    onOpenSettings = { openAppSettings(context) },
                    onRetryLocate = viewModel::locate,
                    onDownload = { radius ->
                        if (network == NetworkState.METERED) confirmMetered = radius else viewModel.download(radius)
                    }
                )
            }
            if (areas.isEmpty()) {
                item { EmptyAreas() }
            } else {
                item {
                    Text(
                        tr("Saved areas"),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.fillMaxWidth().widthIn(max = 640.dp).padding(top = 8.dp, start = 4.dp)
                    )
                }
                items(areas, key = { it.id }) { area ->
                    AreaRow(area, onPause = { viewModel.pause(area.id) }, onResume = { viewModel.resume(area.id) }, onDelete = { confirmDelete = area })
                }
            }
            item {
                Text(
                    tr("Maps: {0}. Places you photograph while online are also kept offline automatically, up to about 150 MB. Downloads run while the app is open; if it is closed, an unfinished area continues the next time you open the app.", MapEngine.ATTRIBUTION),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth().widthIn(max = 640.dp).padding(top = 8.dp, start = 4.dp, end = 4.dp)
                )
            }
        }
    }

    confirmDelete?.let { area ->
        AlertDialog(
            onDismissRequest = { confirmDelete = null },
            icon = { Icon(Icons.Outlined.Delete, contentDescription = null) },
            title = { Text(tr("Delete {0}?", area.name)) },
            text = { Text(tr("The stamp map won't work offline in this area until you download it again. Photos are not affected.")) },
            confirmButton = { TextButton(onClick = { viewModel.delete(area.id); confirmDelete = null }) { Text(tr("Delete map")) } },
            dismissButton = { TextButton(onClick = { confirmDelete = null }) { Text(tr("Keep")) } }
        )
    }

    confirmMetered?.let { radius ->
        val lat = (here as? HereState.Found)?.fix?.latitude ?: 0.0
        val (_, bytes) = OfflineMaps.estimate(lat, radius)
        AlertDialog(
            onDismissRequest = { confirmMetered = null },
            icon = { Icon(Icons.Outlined.SignalCellularAlt, contentDescription = null) },
            title = { Text(tr("Use mobile data?")) },
            text = { Text(tr("You're not on Wi-Fi. This area is about {0}.", formatBytes(bytes))) },
            confirmButton = { TextButton(onClick = { viewModel.download(radius); confirmMetered = null }) { Text(tr("Download")) } },
            dismissButton = { TextButton(onClick = { confirmMetered = null }) { Text(tr("Wait for Wi-Fi")) } }
        )
    }
}

@Composable
private fun ConnectionRow(network: NetworkState) {
    val (icon, text) = when (network) {
        NetworkState.OFFLINE -> Icons.Outlined.CloudOff to tr("Offline. Saved areas and recently visited places still work.")
        NetworkState.METERED -> Icons.Outlined.SignalCellularAlt to tr("On mobile data. Maps load as you shoot.")
        NetworkState.UNMETERED -> Icons.Outlined.Wifi to tr("On Wi-Fi. A good time to save areas.")
    }
    Row(
        modifier = Modifier.fillMaxWidth().widthIn(max = 640.dp).padding(top = 4.dp, start = 4.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SaveAreaCard(
    here: HereState,
    network: NetworkState,
    starting: Boolean,
    hasLocation: Boolean,
    permanentlyDenied: Boolean,
    onAskLocation: () -> Unit,
    onOpenSettings: () -> Unit,
    onRetryLocate: () -> Unit,
    onDownload: (Int) -> Unit
) {
    var radius by rememberSaveable { mutableStateOf(5) }
    Card {
        Text(tr("Save this area"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.size(4.dp))
        when (here) {
            HereState.Locating -> Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                Spacer(Modifier.width(8.dp))
                Text(tr("Finding your location"), style = MaterialTheme.typography.bodyMedium)
            }
            HereState.Unavailable -> {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.LocationOff, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.error)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        when {
                            hasLocation -> tr("Location unavailable. Turn on location, then try again.")
                            permanentlyDenied -> tr("Location access is off for this app. Allow it in Android settings > Permissions > Location.")
                            else -> tr("Allow location access to save the area around you.")
                        },
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
                Spacer(Modifier.size(8.dp))
                when {
                    hasLocation -> OutlinedButton(onClick = onRetryLocate) {
                        Icon(Icons.Outlined.MyLocation, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(tr("Try again"))
                    }
                    permanentlyDenied -> OutlinedButton(onClick = onOpenSettings) {
                        Icon(Icons.Outlined.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(tr("Open settings"))
                    }
                    else -> Button(onClick = onAskLocation) {
                        Icon(Icons.Outlined.MyLocation, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(tr("Allow location"))
                    }
                }
            }
            is HereState.Found -> {
                Text(
                    here.placeName ?: "%.5f, %.5f".format(Locale.US, here.fix.latitude, here.fix.longitude),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.size(12.dp))
                Text(tr("Radius"), style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.size(6.dp))
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    OfflineMaps.RADIUS_OPTIONS_KM.forEachIndexed { i, km ->
                        SegmentedButton(
                            selected = radius == km,
                            onClick = { radius = km },
                            shape = SegmentedButtonDefaults.itemShape(i, OfflineMaps.RADIUS_OPTIONS_KM.size),
                            icon = {},
                            label = { Text("$km km", maxLines = 1) }
                        )
                    }
                }
                val (_, bytes) = remember(radius, here.fix.latitude) { OfflineMaps.estimate(here.fix.latitude, radius) }
                Spacer(Modifier.size(8.dp))
                Text(tr("About {0}", formatBytes(bytes)), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.size(12.dp))
                Button(onClick = { onDownload(radius) }, enabled = network != NetworkState.OFFLINE && !starting, modifier = Modifier.fillMaxWidth()) {
                    if (starting) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                    else Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(if (network == NetworkState.OFFLINE) tr("Connect to download") else if (starting) tr("Starting") else tr("Download"))
                }
            }
        }
    }
}

@Composable
private fun AreaRow(area: OfflineArea, onPause: () -> Unit, onResume: () -> Unit, onDelete: () -> Unit) {
    Card {
        Row(verticalAlignment = Alignment.CenterVertically) {
            val (icon, tint) = when {
                area.complete -> Icons.Outlined.CloudDone to MaterialTheme.colorScheme.primary
                area.error != null && !area.downloading -> Icons.Outlined.ErrorOutline to MaterialTheme.colorScheme.error
                else -> Icons.Outlined.Map to MaterialTheme.colorScheme.onSurfaceVariant
            }
            Icon(icon, contentDescription = null, tint = tint)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(area.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val status = when {
                    area.complete -> tr("Ready offline · {0} km · {1}", area.radiusKm, formatBytes(area.completedBytes))
                    area.downloading -> tr("Downloading {0}% · {1}", (area.progress * 100).toInt(), formatBytes(area.completedBytes))
                    else -> tr("Paused {0}% · {1} km", (area.progress * 100).toInt(), area.radiusKm)
                }
                Text(status, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (!area.complete) {
                if (area.downloading) IconAction(Icons.Outlined.Pause, tr("Pause"), onPause)
                else IconAction(Icons.Outlined.PlayArrow, tr("Resume"), onResume)
            }
            IconAction(Icons.Outlined.Delete, tr("Delete"), onDelete)
        }
        if (!area.complete) {
            Spacer(Modifier.size(10.dp))
            LinearProgressIndicator(progress = { area.progress }, modifier = Modifier.fillMaxWidth())
        }
        area.error?.let {
            Spacer(Modifier.size(6.dp))
            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }
    }
}

@Composable
private fun EmptyAreas() {
    Column(
        modifier = Modifier.fillMaxWidth().widthIn(max = 640.dp).padding(vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(Icons.Outlined.Map, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(40.dp))
        Spacer(Modifier.size(8.dp))
        Text(tr("No saved areas yet"), style = MaterialTheme.typography.titleSmall)
        Text(
            tr("Going somewhere without signal? Save the area first."),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun IconAction(icon: ImageVector, label: String, onClick: () -> Unit) {
    IconButton(onClick = onClick) { Icon(icon, contentDescription = label) }
}

@Composable
private fun Card(content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 640.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(16.dp),
        content = content
    )
}

private fun formatBytes(bytes: Long): String = when {
    bytes >= 1_000_000_000 -> "%.1f GB".format(Locale.US, bytes / 1e9)
    bytes >= 1_000_000 -> "%.0f MB".format(Locale.US, bytes / 1e6)
    else -> "%.0f KB".format(Locale.US, (bytes / 1e3).coerceAtLeast(1.0))
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
