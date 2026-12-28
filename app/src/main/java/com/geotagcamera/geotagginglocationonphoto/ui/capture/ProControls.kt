package com.geotagcamera.geotagginglocationonphoto.ui.capture

import com.geotagcamera.geotagginglocationonphoto.i18n.tr
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraMetadata
import android.hardware.camera2.CaptureRequest
import androidx.camera.camera2.interop.Camera2CameraInfo
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.camera2.interop.applyCamera2InteropAsync
import androidx.camera.core.Camera
import androidx.camera.core.CameraInfo
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import java.util.Locale
import kotlin.math.roundToInt

/** What this camera lets the user set by hand; null fields are not offered. */
@Immutable
data class ProCaps(
    val whiteBalance: List<Int>,
    /** ISO steps inside the sensor's range, for manual exposure. */
    val isoSteps: List<Int>,
    /** Shutter times in ns inside the sensor's range, fastest first. */
    val shutterSteps: List<Long>,
    /** Closest focus in diopters (1 / metres); 0 = fixed focus, no manual focus. */
    val minFocusDiopters: Float
) {
    val manualExposure get() = isoSteps.size > 1 && shutterSteps.size > 1
    val manualFocus get() = minFocusDiopters > 0f
    val any get() = whiteBalance.size > 1 || manualExposure || manualFocus
}

/** The user's manual settings; the default is the camera's full auto. */
@Immutable
data class ProState(
    val whiteBalance: Int = CameraMetadata.CONTROL_AWB_MODE_AUTO,
    val manualExposure: Boolean = false,
    val iso: Int = 400,
    val shutterNs: Long = 16_666_667L,
    val manualFocus: Boolean = false,
    /** 0 = infinity, up to [ProCaps.minFocusDiopters] = closest. */
    val focusDiopters: Float = 0f
) {
    val isAuto get() = whiteBalance == CameraMetadata.CONTROL_AWB_MODE_AUTO && !manualExposure && !manualFocus
}

private val ISO_STEPS = listOf(50, 64, 80, 100, 125, 160, 200, 250, 320, 400, 500, 640, 800, 1000, 1250, 1600, 2000, 2500, 3200, 4000, 5000, 6400, 8000, 12800)

// 1/8000 s to 1 s. Longer exposures make the preview unusable; Night mode is the tool for those.
private val SHUTTER_STEPS_NS = listOf(8000, 4000, 2000, 1000, 500, 250, 125, 60, 30, 15, 8, 4, 2).map { 1_000_000_000L / it } + 1_000_000_000L

private val WB_ORDER = listOf(
    CameraMetadata.CONTROL_AWB_MODE_AUTO,
    CameraMetadata.CONTROL_AWB_MODE_DAYLIGHT,
    CameraMetadata.CONTROL_AWB_MODE_CLOUDY_DAYLIGHT,
    CameraMetadata.CONTROL_AWB_MODE_SHADE,
    CameraMetadata.CONTROL_AWB_MODE_INCANDESCENT,
    CameraMetadata.CONTROL_AWB_MODE_FLUORESCENT
)

fun whiteBalanceLabel(mode: Int): String = when (mode) {
    CameraMetadata.CONTROL_AWB_MODE_DAYLIGHT -> tr("Daylight")
    CameraMetadata.CONTROL_AWB_MODE_CLOUDY_DAYLIGHT -> tr("Cloudy")
    CameraMetadata.CONTROL_AWB_MODE_SHADE -> tr("Shade")
    CameraMetadata.CONTROL_AWB_MODE_INCANDESCENT -> tr("Tungsten")
    CameraMetadata.CONTROL_AWB_MODE_FLUORESCENT -> tr("Fluorescent")
    else -> tr("Auto")
}

fun shutterLabel(ns: Long): String =
    if (ns >= 500_000_000L) String.format(Locale.US, "%.1f s", ns / 1e9).replace(".0 s", " s")
    else "1/${(1e9 / ns).roundToInt()} s"

fun focusLabel(diopters: Float): String =
    if (diopters <= 0.01f) tr("Infinity") else String.format(Locale.US, "%.2f m", 1f / diopters)

/** Reads what the bound camera supports; null when Camera2 details can't be read. */
@androidx.annotation.OptIn(ExperimentalCamera2Interop::class)
fun readProCaps(info: CameraInfo): ProCaps? = runCatching {
    val c2 = Camera2CameraInfo.from(info)
    val caps = c2.getCameraCharacteristic(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES)?.toList().orEmpty()
    val manualSensor = CameraMetadata.REQUEST_AVAILABLE_CAPABILITIES_MANUAL_SENSOR in caps
    val awb = c2.getCameraCharacteristic(CameraCharacteristics.CONTROL_AWB_AVAILABLE_MODES)?.toList().orEmpty()
    val isoRange = if (manualSensor) c2.getCameraCharacteristic(CameraCharacteristics.SENSOR_INFO_SENSITIVITY_RANGE) else null
    val expRange = if (manualSensor) c2.getCameraCharacteristic(CameraCharacteristics.SENSOR_INFO_EXPOSURE_TIME_RANGE) else null
    val minFocus = if (manualSensor) c2.getCameraCharacteristic(CameraCharacteristics.LENS_INFO_MINIMUM_FOCUS_DISTANCE) ?: 0f else 0f
    ProCaps(
        whiteBalance = WB_ORDER.filter { it in awb },
        isoSteps = isoRange?.let { r -> ISO_STEPS.filter { it in r.lower..r.upper } }.orEmpty(),
        shutterSteps = expRange?.let { r -> SHUTTER_STEPS_NS.filter { it in r.lower..r.upper } }.orEmpty(),
        minFocusDiopters = minFocus
    )
}.getOrNull()

/**
 * Sends the manual settings to the camera. Each key is set or cleared on its own,
 * so the AE/AWB lock keys set by the focus lock stay as they are.
 */
@androidx.annotation.OptIn(ExperimentalCamera2Interop::class)
fun applyPro(cam: Camera, state: ProState, caps: ProCaps) {
    runCatching {
        cam.cameraControl.applyCamera2InteropAsync {
            if (state.whiteBalance != CameraMetadata.CONTROL_AWB_MODE_AUTO && state.whiteBalance in caps.whiteBalance) {
                setCaptureRequestOption(CaptureRequest.CONTROL_AWB_MODE, state.whiteBalance)
            } else {
                clearCaptureRequestOption(CaptureRequest.CONTROL_AWB_MODE)
            }
            if (state.manualExposure && caps.manualExposure) {
                setCaptureRequestOption(CaptureRequest.CONTROL_AE_MODE, CameraMetadata.CONTROL_AE_MODE_OFF)
                // Nearest supported step, so a value from another camera is never sent as is.
                setCaptureRequestOption(CaptureRequest.SENSOR_SENSITIVITY, caps.isoSteps.minBy { kotlin.math.abs(it - state.iso) })
                setCaptureRequestOption(CaptureRequest.SENSOR_EXPOSURE_TIME, caps.shutterSteps.minBy { kotlin.math.abs(it - state.shutterNs) })
            } else {
                clearCaptureRequestOption(CaptureRequest.CONTROL_AE_MODE)
                clearCaptureRequestOption(CaptureRequest.SENSOR_SENSITIVITY)
                clearCaptureRequestOption(CaptureRequest.SENSOR_EXPOSURE_TIME)
            }
            if (state.manualFocus && caps.manualFocus) {
                setCaptureRequestOption(CaptureRequest.CONTROL_AF_MODE, CameraMetadata.CONTROL_AF_MODE_OFF)
                setCaptureRequestOption(CaptureRequest.LENS_FOCUS_DISTANCE, state.focusDiopters.coerceIn(0f, caps.minFocusDiopters))
            } else {
                clearCaptureRequestOption(CaptureRequest.CONTROL_AF_MODE)
                clearCaptureRequestOption(CaptureRequest.LENS_FOCUS_DISTANCE)
            }
        }
    }
}

/** Bottom sheet with the manual controls; the preview stays visible behind it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProControlsSheet(caps: ProCaps, state: ProState, onChange: (ProState) -> Unit, onDismiss: () -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        scrimColor = Color.Transparent
    ) {
        Column(
            Modifier.padding(horizontal = 20.dp).navigationBarsPadding().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(tr("Pro controls"), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                if (!state.isAuto) TextButton(onClick = { onChange(ProState()) }) { Text(tr("Reset to auto")) }
            }

            if (caps.whiteBalance.size > 1) {
                Text(tr("White balance"), style = MaterialTheme.typography.labelLarge)
                // Opens scrolled to the chosen mode, so a mode at the end of the row is never cut off.
                val selectedIndex = caps.whiteBalance.indexOf(state.whiteBalance).coerceAtLeast(0)
                LazyRow(
                    state = rememberLazyListState(initialFirstVisibleItemIndex = (selectedIndex - 1).coerceAtLeast(0)),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(caps.whiteBalance) { mode ->
                        FilterChip(
                            selected = state.whiteBalance == mode,
                            onClick = { onChange(state.copy(whiteBalance = mode)) },
                            label = { Text(whiteBalanceLabel(mode), maxLines = 1) }
                        )
                    }
                }
            }

            if (caps.manualExposure) {
                SwitchLine(tr("Manual exposure"), tr("Flash does not fire"), state.manualExposure) { onChange(state.copy(manualExposure = it)) }
                if (state.manualExposure) {
                    StepSlider("ISO", caps.isoSteps, state.iso, { it.toString() }) { onChange(state.copy(iso = it)) }
                    StepSlider(tr("Shutter"), caps.shutterSteps, state.shutterNs, ::shutterLabel) { onChange(state.copy(shutterNs = it)) }
                }
            }

            if (caps.manualFocus) {
                SwitchLine(tr("Manual focus"), tr("Tap to focus is off"), state.manualFocus) { onChange(state.copy(manualFocus = it)) }
                if (state.manualFocus) {
                    Text(tr("Focus  {0}", focusLabel(state.focusDiopters)), style = MaterialTheme.typography.bodyMedium)
                    Slider(
                        value = state.focusDiopters,
                        onValueChange = { onChange(state.copy(focusDiopters = it)) },
                        valueRange = 0f..caps.minFocusDiopters
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun SwitchLine(title: String, note: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.labelLarge)
            Text(note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        // The default off colors almost vanish on the dark sheet: give the off thumb and border real contrast.
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
                uncheckedBorderColor = MaterialTheme.colorScheme.onSurfaceVariant
            )
        )
    }
}

/** The step the camera really uses for [value]: the same nearest-step rule as [applyPro]. */
internal fun <T : Number> nearestStep(steps: List<T>, value: T): Int =
    steps.indices.minBy { kotlin.math.abs(steps[it].toDouble() - value.toDouble()) }

@Composable
private fun <T : Number> StepSlider(label: String, steps: List<T>, value: T, format: (T) -> String, onChange: (T) -> Unit) {
    val index = nearestStep(steps, value)
    Text("$label  ${format(steps[index])}", style = MaterialTheme.typography.bodyMedium)
    Slider(
        value = index.toFloat(),
        onValueChange = { onChange(steps[it.roundToInt().coerceIn(0, steps.lastIndex)]) },
        valueRange = 0f..steps.lastIndex.toFloat(),
        steps = (steps.size - 2).coerceAtLeast(0)
    )
}
