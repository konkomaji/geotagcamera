package com.geotagcamera.geotagginglocationonphoto.ui.capture

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The portrait viewfinder is laid out from the window size, the system bars and the
 * measured controls only. These cases cover common phone shapes (dp, status bar, nav bar)
 * so the layout rules hold on every phone, not just the test device.
 */
class PortraitFrameTest {

    private data class Phone(val name: String, val w: Dp, val h: Dp, val status: Dp, val nav: Dp)

    private val phones = listOf(
        Phone("small 16:9, 3-button nav", 360.dp, 640.dp, 24.dp, 48.dp),
        Phone("16:9 1080x1920 @420", 411.dp, 731.dp, 24.dp, 48.dp),
        Phone("19.5:9 gesture nav", 393.dp, 851.dp, 48.dp, 24.dp),
        Phone("20:9 Nothing A001", 411.4.dp, 911.2.dp, 48.dp, 24.dp),
        Phone("22:9 tall", 360.dp, 880.dp, 40.dp, 24.dp),
        Phone("tablet-ish portrait", 600.dp, 960.dp, 24.dp, 48.dp),
        Phone("split screen half", 411.dp, 420.dp, 24.dp, 0.dp),
    )

    private val topBar = 52.dp
    private val controlsRoom = 212.dp

    private fun near(a: Dp, b: Dp) = assertEquals(a.value, b.value, 0.5f)

    @Test
    fun framesFollowTheStockCameraRulesOnEveryPhone() {
        for (p in phones) {
            val topY = p.status + topBar
            val area43 = portraitArea43(p.w, p.h, topY, p.nav, controlsRoom)
            val f43 = portraitFrame(CaptureAspect.RATIO_4_3, p.w, p.h, topY, area43)
            val f11 = portraitFrame(CaptureAspect.RATIO_1_1, p.w, p.h, topY, area43)
            val f169 = portraitFrame(CaptureAspect.RATIO_16_9, p.w, p.h, topY, area43)
            val full = portraitFrame(CaptureAspect.FULL, p.w, p.h, topY, area43)

            // The controls always keep their room under the 4:3 area.
            assertTrue(p.name, topY + area43 + controlsRoom <= p.h - p.nav + 0.5.dp || area43 == 0.dp)

            // 4:3 starts right under the top bar, is 3:4, centred, and never wider than the screen.
            near(f43.y, topY)
            assertTrue(p.name, f43.width <= p.w + 0.5.dp)
            if (f43.height > 0.dp) assertEquals(p.name, 0.75f, f43.width / f43.height, 0.01f)
            near(f43.x, (p.w - f43.width) / 2)

            // 1:1 is square and centred inside the 4:3 area.
            near(f11.width, f11.height)
            near(f11.y + f11.height / 2, topY + area43 / 2)
            near(f11.x, (p.w - f11.width) / 2)

            // 16:9 is 9:16, inside the screen, under the top bar when it fits.
            assertEquals(p.name, 9f / 16f, f169.width / f169.height, 0.01f)
            assertTrue(p.name, f169.y >= 0.dp && f169.y + f169.height <= p.h + 0.5.dp)
            assertTrue(p.name, f169.x >= -0.5.dp && f169.x + f169.width <= p.w + 0.5.dp)
            if (topY + p.w * 16f / 9f <= p.h) near(f169.y, topY)

            // Full is the whole window.
            near(full.width, p.w); near(full.height, p.h); near(full.y, 0.dp)
        }
    }

    @Test
    fun matchesTheStockCameraOnTheTestPhone() {
        // Nothing A001, 1080 x 2392 px at 2.625: stock 4:3 frame is y 261-1701 px, 16:9 y 261-2181 px.
        val px = 2.625f
        val topY = 48.dp + topBar
        val area43 = portraitArea43(411.43.dp, 911.24.dp, topY, 24.dp, controlsRoom)
        val f43 = portraitFrame(CaptureAspect.RATIO_4_3, 411.43.dp, 911.24.dp, topY, area43)
        val f169 = portraitFrame(CaptureAspect.RATIO_16_9, 411.43.dp, 911.24.dp, topY, area43)
        assertEquals(261f, f43.y.value * px, 3f)
        assertEquals(1701f, (f43.y + f43.height).value * px, 3f)
        assertEquals(2181f, (f169.y + f169.height).value * px, 3f)
    }
}
