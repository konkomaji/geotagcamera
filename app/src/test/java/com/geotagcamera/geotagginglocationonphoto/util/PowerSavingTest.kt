package com.geotagcamera.geotagginglocationonphoto.util

import com.geotagcamera.geotagginglocationonphoto.data.BatterySaver
import org.junit.Assert.assertEquals
import org.junit.Test

class PowerSavingTest {
    private fun auto(percent: Int?, charging: Boolean = false, phone: Boolean = false, saving: Boolean = false) =
        shouldSave(BatterySaver.AUTO, Battery(percent, charging, phone), saving)

    @Test fun automaticStartsAtFifteenAndStopsAboveTwenty() {
        assertEquals(false, auto(16))
        assertEquals(true, auto(15))
        assertEquals(true, auto(20, saving = true))
        assertEquals(false, auto(21, saving = true))
    }

    @Test fun chargingStopsItButThePhonesOwnSaverAlwaysCounts() {
        assertEquals(false, auto(10, charging = true, saving = true))
        assertEquals(true, auto(80, phone = true))
        assertEquals(false, auto(null))
    }

    @Test fun offAndOnIgnoreTheBattery() {
        assertEquals(false, shouldSave(BatterySaver.OFF, Battery(5, false, true), true))
        assertEquals(true, shouldSave(BatterySaver.ON, Battery(100, true, false), false))
    }
}
