package com.geotagcamera.geotagginglocationonphoto.ui.capture

import com.geotagcamera.geotagginglocationonphoto.i18n.tr
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraMetadata
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CaptureRequest
import android.hardware.camera2.CaptureResult
import android.hardware.camera2.TotalCaptureResult
import androidx.camera.camera2.interop.Camera2CameraInfo
import androidx.camera.camera2.interop.Camera2Interop
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.camera2.interop.applyCamera2InteropAsync
import androidx.camera.core.Camera
import androidx.camera.core.CameraInfo
import androidx.camera.core.Preview
import androidx.compose.runtime.Immutable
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
    else "1/${(1e9 / ns).roundToInt()}"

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

/** What the camera's automatic control uses now. Written on the camera thread for each preview frame. */
class AutoValues {
    @Volatile var iso: Int? = null
    @Volatile var shutterNs: Long? = null
    @Volatile var focusDiopters: Float? = null
}

/** Reports the values of each preview frame to [auto]. Plain camera only. */
@androidx.annotation.OptIn(ExperimentalCamera2Interop::class)
fun Preview.Builder.report(auto: AutoValues): Preview.Builder = apply {
    Camera2Interop.Extender(this).setSessionCaptureCallback(object : CameraCaptureSession.CaptureCallback() {
        override fun onCaptureCompleted(session: CameraCaptureSession, request: CaptureRequest, result: TotalCaptureResult) {
            auto.iso = result.get(CaptureResult.SENSOR_SENSITIVITY)
            auto.shutterNs = result.get(CaptureResult.SENSOR_EXPOSURE_TIME)
            auto.focusDiopters = result.get(CaptureResult.LENS_FOCUS_DISTANCE)
        }
    })
}

private const val FOCUS_STEPS = 20

/** Exposure compensation in the camera's own steps. */
class EvControl(val range: IntRange, val stepEv: Float, val index: Int, val onChange: (Int) -> Unit)

/** The values of Pro mode. ISO and shutter leave Auto together, because Android needs both. */
internal fun proDials(caps: ProCaps, state: ProState, auto: AutoValues, ev: EvControl?, onChange: (ProState) -> Unit): List<ProDial> = buildList {
    val autoLabel = tr("Auto")
    // The picture must not jump when a person takes control: both values start from what Auto used.
    fun manual() = if (state.manualExposure) state else state.copy(
        manualExposure = true, iso = auto.iso ?: state.iso, shutterNs = auto.shutterNs ?: state.shutterNs
    )
    if (caps.manualExposure) {
        add(ProDial(
            "ISO", listOf(autoLabel) + caps.isoSteps.map { it.toString() },
            if (state.manualExposure) nearestStep(caps.isoSteps, state.iso) + 1 else 0, home = 0,
            start = { nearestStep(caps.isoSteps, auto.iso ?: state.iso) + 1 }
        ) { i -> onChange(if (i == 0) state.copy(manualExposure = false) else manual().copy(iso = caps.isoSteps[i - 1])) })
        add(ProDial(
            tr("Shutter"), listOf(autoLabel) + caps.shutterSteps.map(::shutterLabel),
            if (state.manualExposure) nearestStep(caps.shutterSteps, state.shutterNs) + 1 else 0, home = 0,
            stepWidth = 54.dp,
            start = { nearestStep(caps.shutterSteps, auto.shutterNs ?: state.shutterNs) + 1 }
        ) { i -> onChange(if (i == 0) state.copy(manualExposure = false) else manual().copy(shutterNs = caps.shutterSteps[i - 1])) })
    }
    if (ev != null) add(ProDial(
        "EV", ev.range.map { evLabel(it * ev.stepEv) }, ev.index - ev.range.first, home = -ev.range.first,
        enabled = !state.manualExposure
    ) { i -> ev.onChange(ev.range.first + i) })
    if (caps.manualFocus) {
        val steps = (0..FOCUS_STEPS).map { caps.minFocusDiopters * it / FOCUS_STEPS }
        add(ProDial(
            tr("Focus"), listOf(autoLabel) + steps.map(::focusLabel),
            if (state.manualFocus) nearestStep(steps, state.focusDiopters) + 1 else 0, home = 0, stepWidth = 62.dp,
            start = { nearestStep(steps, auto.focusDiopters ?: 0f) + 1 }
        ) { i -> onChange(if (i == 0) state.copy(manualFocus = false) else state.copy(manualFocus = true, focusDiopters = steps[i - 1])) })
    }
    if (caps.whiteBalance.size > 1) add(ProDial(
        tr("White"), caps.whiteBalance.map(::whiteBalanceLabel), caps.whiteBalance.indexOf(state.whiteBalance).coerceAtLeast(0),
        home = 0, stepWidth = 86.dp
    ) { i -> onChange(state.copy(whiteBalance = caps.whiteBalance[i])) })
}

private fun evLabel(ev: Float): String = if (kotlin.math.abs(ev) < 0.05f) "0" else String.format(Locale.US, "%+.1f", ev)

/** The step the camera really uses for [value]: the same nearest-step rule as [applyPro]. */
internal fun <T : Number> nearestStep(steps: List<T>, value: T): Int =
    steps.indices.minBy { kotlin.math.abs(steps[it].toDouble() - value.toDouble()) }
