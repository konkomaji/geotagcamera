package com.geotagcamera.geotagginglocationonphoto.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.sp
import com.geotagcamera.geotagginglocationonphoto.R

/**
 * Type from docs/GeoTag Camera Design System.dc.html (section 01, Type):
 * "Poppins for language, Roboto Mono for anything a person might read back
 * into a form: coordinates, hashes, accuracy, bearing. Numbers get tabular
 * figures so a stamp doesn't jitter as digits change."
 *
 * Bundled as static .ttf resources (res/font/), not the Google Fonts
 * downloadable-font provider, so there's no first-run network fetch for
 * something this core, matching the app's offline-first rule everywhere
 * else.
 */
val Poppins = FontFamily(
    Font(R.font.poppins_light, FontWeight.Light),
    Font(R.font.poppins_regular, FontWeight.Normal),
    Font(R.font.poppins_medium, FontWeight.Medium),
    Font(R.font.poppins_semibold, FontWeight.SemiBold),
    Font(R.font.poppins_bold, FontWeight.Bold)
)

val RobotoMono = FontFamily(
    Font(R.font.roboto_mono_regular, FontWeight.Normal),
    Font(R.font.roboto_mono_medium, FontWeight.Medium),
    Font(R.font.roboto_mono_bold, FontWeight.Bold)
)

/** The letters stand in the middle of their line, so the gap above and below a text is equal. */
private val EvenLines = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None)

/**
 * Every line height is a multiple of 4. Take a whole style, never only a size: a size alone
 * keeps the line height of the text around it. Titles and sentences break by Android's own rules.
 */
val GeoTagCameraTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = Poppins,
        fontWeight = FontWeight.Light,
        fontSize = 32.sp,
        lineHeight = 40.sp,
        letterSpacing = (-0.02).em(32),
        lineHeightStyle = EvenLines,
        lineBreak = LineBreak.Heading
    ),
    headlineMedium = TextStyle(
        fontFamily = Poppins,
        fontWeight = FontWeight.SemiBold,
        fontSize = 28.sp,
        lineHeight = 36.sp,
        letterSpacing = (-0.015).em(28),
        lineHeightStyle = EvenLines,
        lineBreak = LineBreak.Heading
    ),
    headlineSmall = TextStyle(
        fontFamily = Poppins,
        fontWeight = FontWeight.Normal,
        fontSize = 24.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.015).em(24),
        lineHeightStyle = EvenLines,
        lineBreak = LineBreak.Heading
    ),
    titleLarge = TextStyle(
        fontFamily = Poppins,
        fontWeight = FontWeight.Medium,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.01).em(22),
        lineHeightStyle = EvenLines,
        lineBreak = LineBreak.Heading
    ),
    titleMedium = TextStyle(
        fontFamily = Poppins,
        fontWeight = FontWeight.Medium,
        fontSize = 17.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.sp,
        lineHeightStyle = EvenLines,
        lineBreak = LineBreak.Heading
    ),
    titleSmall = TextStyle(
        fontFamily = Poppins,
        fontWeight = FontWeight.Medium,
        fontSize = 15.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.sp,
        lineHeightStyle = EvenLines,
        lineBreak = LineBreak.Heading
    ),
    bodyLarge = TextStyle(
        fontFamily = Poppins,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.sp,
        lineHeightStyle = EvenLines,
        lineBreak = LineBreak.Paragraph
    ),
    bodyMedium = TextStyle(
        fontFamily = Poppins,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.sp,
        lineHeightStyle = EvenLines,
        lineBreak = LineBreak.Paragraph
    ),
    bodySmall = TextStyle(
        fontFamily = Poppins,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.sp,
        lineHeightStyle = EvenLines,
        lineBreak = LineBreak.Paragraph
    ),
    labelLarge = TextStyle(
        fontFamily = Poppins,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.sp,
        lineHeightStyle = EvenLines,
        lineBreak = LineBreak.Heading
    ),
    labelMedium = TextStyle(
        fontFamily = Poppins,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.sp,
        lineHeightStyle = EvenLines,
        lineBreak = LineBreak.Heading
    ),
    labelSmall = TextStyle(
        fontFamily = Poppins,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.2.sp,
        lineHeightStyle = EvenLines,
        lineBreak = LineBreak.Heading
    )
)

/** Coordinates, hashes, accuracy, bearing: anything transcribed into a report. Tabular figures.
 * The only place Roboto Mono enters the UI; M3 label slots stay Poppins. */
val MonoDataStyle = TextStyle(
    fontFamily = RobotoMono,
    fontWeight = FontWeight.Medium,
    fontSize = 13.sp,
    lineHeight = 20.sp,
    letterSpacing = 0.sp,
    fontFeatureSettings = "tnum"
)

/** letter-spacing in Compose is an absolute Sp/Em value, not a CSS-style em multiplied by font size;
 * this converts a design-system "em" figure (relative to its own font size) to the Sp Compose needs. */
private fun Double.em(fontSizeSp: Int): androidx.compose.ui.unit.TextUnit = (this * fontSizeSp).sp
