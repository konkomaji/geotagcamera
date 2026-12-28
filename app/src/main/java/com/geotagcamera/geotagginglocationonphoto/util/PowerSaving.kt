package com.geotagcamera.geotagginglocationonphoto.util

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.PowerManager
import androidx.core.content.ContextCompat
import com.geotagcamera.geotagginglocationonphoto.data.BatterySaver
import com.geotagcamera.geotagginglocationonphoto.data.CapturePreferences
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.runningFold

/** [saving]: the app's battery saver works now. [percent]: the charge, or null if the phone does not say. */
data class PowerState(val saving: Boolean = false, val percent: Int? = null)

/** What the phone reports about its battery. */
internal data class Battery(val percent: Int?, val charging: Boolean, val phoneSaver: Boolean)

private const val START_PERCENT = 15

/** Higher than the start, so the app does not go on and off around one value. */
private const val STOP_PERCENT = 20

/** Automatic follows Android's own battery saver, and also starts by itself on a low battery. */
internal fun shouldSave(mode: BatterySaver, battery: Battery, savingNow: Boolean): Boolean = when (mode) {
    BatterySaver.OFF -> false
    BatterySaver.ON -> true
    BatterySaver.AUTO -> battery.phoneSaver || (!battery.charging && battery.percent != null &&
        battery.percent <= (if (savingNow) STOP_PERCENT else START_PERCENT))
}

fun powerState(context: Context): Flow<PowerState> =
    combine(CapturePreferences(context).batterySaver, batteryChanges(context)) { mode, battery -> mode to battery }
        .runningFold(PowerState()) { last, (mode, battery) -> PowerState(shouldSave(mode, battery, last.saving), battery.percent) }
        .distinctUntilChanged()

/** Android sends both broadcasts only to receivers registered while the app runs, not to the manifest. */
private fun batteryChanges(context: Context): Flow<Battery> = callbackFlow {
    val power = context.getSystemService(PowerManager::class.java)
    var level: Int? = null
    var charging = false
    fun read(intent: Intent?) {
        if (intent?.action == Intent.ACTION_BATTERY_CHANGED) {
            val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 0)
            val raw = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            level = if (scale > 0 && raw >= 0) raw * 100 / scale else null
            charging = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0
        }
        trySend(Battery(level, charging, power?.isPowerSaveMode == true))
    }
    val receiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context, intent: Intent) = read(intent)
    }
    val filter = IntentFilter(Intent.ACTION_BATTERY_CHANGED).apply { addAction(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED) }
    read(ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED))
    awaitClose { context.unregisterReceiver(receiver) }
}
