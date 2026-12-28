package com.geotagcamera.geotagginglocationonphoto.ui.capture

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProDialsTest {
    private val caps = ProCaps(whiteBalance = emptyList(), isoSteps = listOf(100, 200, 400, 800), shutterSteps = listOf(4_000_000L, 16_666_667L, 33_333_333L), minFocusDiopters = 0f)
    private val auto = AutoValues().apply { iso = 210; shutterNs = 33_000_000L }

    private fun pick(state: ProState, dial: Int, step: Int): ProState {
        var out = state
        proDials(caps, state, auto, null) { out = it }[dial].onPick(step)
        return out
    }

    @Test fun leavingAutoKeepsTheOtherValueWhereAutoHadIt() {
        val start = proDials(caps, ProState(), auto, null) {}[0].start!!()
        assertEquals("the ruler starts at the step nearest to Auto's ISO 210", 2, start)
        val state = pick(ProState(), dial = 0, step = 3)
        assertTrue(state.manualExposure)
        assertEquals(400, state.iso)
        assertEquals(33_000_000L, state.shutterNs)
    }

    @Test fun autoReleasesBothAndASecondChangeKeepsTheFirst() {
        val iso = pick(ProState(), dial = 0, step = 4)
        val both = pick(iso, dial = 1, step = 1)
        assertEquals(800, both.iso)
        assertEquals(4_000_000L, both.shutterNs)
        assertFalse(pick(both, dial = 1, step = 0).manualExposure)
    }

    @Test fun evHasNoEffectWithManualExposure() {
        val ev = EvControl(-6..6, 1 / 3f, 0) {}
        assertTrue(proDials(caps, ProState(), auto, ev) {}[2].enabled)
        assertEquals("0", proDials(caps, ProState(), auto, ev) {}[2].value)
        assertFalse(proDials(caps, ProState(manualExposure = true), auto, ev) {}[2].enabled)
    }
}
