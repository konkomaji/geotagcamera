package com.geotagcamera.geotagginglocationonphoto.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.EmojiSupportMatch
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.geotagcamera.geotagginglocationonphoto.R

/**
 * Colours burned into photos. Fixed on purpose: a stamp must look the same
 * whatever theme, dynamic colour or contrast setting the phone had.
 */
object StampColors {
    val Scrim = Color(0xB3121417) // 70% near-black
    val Border = Color(0x24FFFFFF)
    val TextPrimary = Color.White
    val TextSecondary = Color(0xE6FFFFFF)
    val TextMuted = Color(0x99FFFFFF)
    val CountryChip = Color(0xFFE9EBEC)
    val CountryText = Color(0xFF0A0C0E)
    val MapCreditText = Color(0xC8282828)
    val MapCreditBack = Color(0x96FFFFFF)
    val Pin = Color(0xFFE53935)
    val PinShadow = Color(0x46000000)
    val Cone = Color(0xB31A73E8)
    val ConeEdge = Color(0x331A73E8)
    val ConeLine = Color(0xCC1A73E8)
    val NorthBack = Color(0xD9FFFFFF)
}

private val Tight = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.Both)

/**
 * The stamp's own type scale, in reference dp (the frame's short side is
 * 360). Independent of the user's font-scale setting by design: the stamp
 * is part of the photo, not the UI. Body lines land near 2.4% of the short
 * side, the same proportion professional geotag stamps use.
 */
object StampType {
    val Title = TextStyle(fontFamily = Poppins, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, lineHeight = 14.sp, color = StampColors.TextPrimary, lineHeightStyle = Tight)
    val Body = TextStyle(fontFamily = Poppins, fontWeight = FontWeight.Normal, fontSize = 8.5.sp, lineHeight = 11.sp, color = StampColors.TextSecondary, lineHeightStyle = Tight)
    val Data = TextStyle(fontFamily = RobotoMono, fontWeight = FontWeight.Medium, fontSize = 8.5.sp, lineHeight = 11.sp, color = StampColors.TextPrimary, fontFeatureSettings = "tnum", lineHeightStyle = Tight)
    val Meta = TextStyle(fontFamily = RobotoMono, fontWeight = FontWeight.Medium, fontSize = 7.5.sp, lineHeight = 10.sp, color = StampColors.TextSecondary, fontFeatureSettings = "tnum", lineHeightStyle = Tight)
    val Mark = TextStyle(fontFamily = RobotoMono, fontWeight = FontWeight.Medium, fontSize = 6.5.sp, lineHeight = 10.sp, color = StampColors.TextMuted, letterSpacing = 0.6.sp, lineHeightStyle = Tight)
    /** Capture note / custom text: same size as body, full white so it reads as the user's own words. */
    val Note = TextStyle(fontFamily = Poppins, fontWeight = FontWeight.Medium, fontSize = 8.5.sp, lineHeight = 11.sp, color = StampColors.TextPrimary, lineHeightStyle = Tight)
    val Caption = TextStyle(fontFamily = Poppins, fontWeight = FontWeight.Medium, fontSize = 7.sp, lineHeight = 9.sp, color = StampColors.TextSecondary, lineHeightStyle = Tight)
    val Country = TextStyle(fontFamily = RobotoMono, fontWeight = FontWeight.Bold, fontSize = 7.sp, lineHeight = 10.sp, color = StampColors.CountryText, lineHeightStyle = Tight)
    /** The map credit; [StampPainter] sets its size from the map tile. */
    val MapCredit = TextStyle(fontFamily = Poppins, fontWeight = FontWeight.Normal, lineHeight = 1.1.em, color = StampColors.MapCreditText, lineHeightStyle = Tight)
    /** The N on the map; sized from the map tile like the credit. */
    val North = TextStyle(fontFamily = Poppins, fontWeight = FontWeight.SemiBold, lineHeight = 1.1.em, color = StampColors.CountryText, lineHeightStyle = Tight)
    /** Country flags from the bundled font, so a stamp shows the same flag on every phone. */
    val Flag = TextStyle(
        fontFamily = FontFamily(Font(R.font.noto_color_flags)), fontSize = 11.sp, lineHeight = 14.sp, lineHeightStyle = Tight,
        platformStyle = PlatformTextStyle(emojiSupportMatch = EmojiSupportMatch.None)
    )
}
