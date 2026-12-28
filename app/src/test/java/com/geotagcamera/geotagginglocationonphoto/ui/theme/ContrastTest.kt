package com.geotagcamera.geotagginglocationonphoto.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertTrue
import org.junit.Test

/** WCAG AA, which Android's accessibility scanner uses too: 4.5 for text, 3 for the parts of a control. */
class ContrastTest {
    private fun contrast(a: Color, b: Color): Float {
        val (dark, light) = listOf(a.luminance(), b.luminance()).sorted()
        return (light + 0.05f) / (dark + 0.05f)
    }

    private fun check(mode: String, c: ColorScheme, verified: Color) {
        fun atLeast(min: Float, name: String, front: Color, back: Color) =
            assertTrue("$mode $name: ${contrast(front, back)}", contrast(front, back) >= min)
        for ((page, back) in listOf("page" to c.background, "card" to c.surfaceContainer)) {
            atLeast(4.5f, "text on $page", c.onSurface, back)
            atLeast(4.5f, "second line on $page", c.onSurfaceVariant, back)
            atLeast(4.5f, "error on $page", c.error, back)
            atLeast(4.5f, "verified on $page", verified, back)
            atLeast(3f, "control edge on $page", c.outline, back)
        }
        atLeast(3f, "knob of a switch that is off", c.outline, c.surfaceContainerHighest)
        atLeast(3f, "knob of a switch that is on", c.onPrimary, c.primary)
        atLeast(4.5f, "main button", c.onPrimary, c.primary)
        atLeast(4.5f, "message", c.inverseOnSurface, c.inverseSurface)
        atLeast(4.5f, "button of a message", c.inversePrimary, c.inverseSurface)
        atLeast(4.5f, "text on error", c.onError, c.error)
    }

    @Test fun day() = check("day", SurfaceLightColors, ProofColors.VerifiedOnLight)
    @Test fun night() = check("night", SurfaceDarkColors, ProofColors.Verified)
    @Test fun camera() = check("camera", ChromeColors, ProofColors.Verified)
}
