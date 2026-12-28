package com.geotagcamera.geotagginglocationonphoto.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

/**
 * Tokens from docs/GeoTag Camera Design System.dc.html (section 01, Color).
 *
 * Two schemes, matching the doc exactly: Chrome is the camera layer and is
 * always dark, a viewfinder that flips to white in daylight mode would blow
 * out the photo it's framing. Surface (Gallery/Settings/Detail/Verify/About)
 * follows the system light/dark preference like a normal app. Material You
 * dynamic color is deferred (see docs/features.md roadmap); this ships a
 * fixed brand palette instead, entirely through named tokens, so flipping
 * that switch later is a token-source swap, not a rebuild.
 *
 * Every M3 role below maps to how the mockups actually use color, not a
 * default M3 assumption: filled buttons and "on" switches are ink, not an
 * accent hue. Accent (verified/live/pending/tamper) is reserved for status
 * chips and dots, never for general chrome.
 */
private val AccentLive = ProofColors.Live
private val AccentPending = ProofColors.Pending
private val AccentTamper = ProofColors.Tamper

private val ChromeBase = ChromeTokens.Base
private val ChromeRaised = ChromeTokens.Raised
private val ChromePill = ChromeTokens.Pill
private val ChromeInk = ChromeTokens.Ink
private val ChromeMuted = Color(0xFF9AA0A6)
private val ChromeOutline = ChromeTokens.Outline

private val SurfaceBg = Color(0xFFF7F6F4)
private val SurfaceCard = Color(0xFFFFFFFF)
private val SurfaceDim = Color(0xFFEFEDE9)
private val SurfaceInk = Color(0xFF16181A)
private val SurfaceMuted = Color(0xFF6A6F75)
private val SurfaceOutline = Color(0xFFD8D5CF)

private val SurfaceLightColors = lightColorScheme(
    primary = SurfaceInk,
    onPrimary = Color.White,
    primaryContainer = SurfaceCard,
    onPrimaryContainer = SurfaceInk,
    secondary = AccentLive,
    onSecondary = Color.White,
    secondaryContainer = SurfaceDim,
    onSecondaryContainer = SurfaceInk,
    tertiary = AccentPending,
    onTertiary = SurfaceInk,
    background = SurfaceBg,
    onBackground = SurfaceInk,
    surface = SurfaceBg,
    onSurface = SurfaceInk,
    surfaceVariant = SurfaceDim,
    onSurfaceVariant = SurfaceMuted,
    surfaceContainer = SurfaceCard,
    surfaceContainerLow = SurfaceCard,
    surfaceContainerHigh = SurfaceCard,
    surfaceContainerHighest = SurfaceDim,
    outline = SurfaceOutline,
    outlineVariant = SurfaceOutline,
    error = AccentTamper,
    onError = Color.White
)

private val SurfaceDarkColors = darkColorScheme(
    primary = ChromeInk,
    onPrimary = SurfaceInk,
    primaryContainer = ChromePill,
    onPrimaryContainer = ChromeInk,
    secondary = AccentLive,
    onSecondary = SurfaceInk,
    secondaryContainer = ChromeOutline,
    onSecondaryContainer = ChromeInk,
    tertiary = AccentPending,
    onTertiary = SurfaceInk,
    background = ChromeRaised,
    onBackground = ChromeInk,
    surface = ChromeRaised,
    onSurface = ChromeInk,
    surfaceVariant = ChromePill,
    onSurfaceVariant = ChromeMuted,
    // Menus, dialogs and sheets. Left out, Material fills these with its own purple-greys.
    surfaceContainerLowest = ChromeBase,
    surfaceContainerLow = ChromePill,
    surfaceContainer = ChromePill,
    surfaceContainerHigh = ChromePill,
    surfaceContainerHighest = ChromeOutline,
    outline = ChromeOutline,
    outlineVariant = ChromeOutline,
    error = AccentTamper,
    onError = Color.White
)

/** Camera layer: Capture, Launch, Onboarding, Signature pad. Always this scheme, never the system's. */
private val ChromeColors = darkColorScheme(
    primary = ChromeInk,
    onPrimary = ChromeBase,
    primaryContainer = ChromePill,
    onPrimaryContainer = ChromeInk,
    secondary = AccentLive,
    onSecondary = ChromeBase,
    secondaryContainer = ChromeOutline,
    onSecondaryContainer = ChromeInk,
    tertiary = AccentPending,
    onTertiary = ChromeBase,
    background = ChromeBase,
    onBackground = ChromeInk,
    surface = ChromeRaised,
    onSurface = ChromeInk,
    surfaceVariant = ChromePill,
    onSurfaceVariant = ChromeMuted,
    // Menus, dialogs and sheets. Left out, Material fills these with its own purple-greys.
    surfaceContainerLowest = ChromeBase,
    surfaceContainerLow = ChromePill,
    surfaceContainer = ChromePill,
    surfaceContainerHigh = ChromePill,
    surfaceContainerHighest = ChromeOutline,
    outline = ChromeOutline,
    outlineVariant = ChromeOutline,
    error = AccentTamper,
    onError = Color.White
)

/** Top-level theme for Gallery/Settings/Detail/Verify/About. Follows the system. */
@Composable
fun GeoTagCameraTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) SurfaceDarkColors else SurfaceLightColors
    MaterialTheme(colorScheme = colorScheme, typography = GeoTagCameraTypography, shapes = GeoTagShapes, content = content)
}

/** Nested override for the camera layer. Wrap Capture/Launch/Onboarding/Signature content in this. */
@Composable
fun GeoTagChromeTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = ChromeColors, typography = GeoTagCameraTypography, shapes = GeoTagShapes, content = content)
}

/**
 * The app is edge-to-edge (transparent bars, see MainActivity), so only the
 * bar icon colour needs choosing: light icons over the dark camera layer and
 * dark mode, dark icons over the light surface theme. Called once from the
 * nav host with the current destination, so it follows every navigation
 * instead of whichever theme happened to compose last.
 */
@Composable
fun SystemBarIcons(darkBackground: Boolean) {
    val view = LocalView.current
    if (view.isInEditMode) return
    SideEffect {
        val window = (view.context as Activity).window
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = !darkBackground
            isAppearanceLightNavigationBars = !darkBackground
        }
    }
}
