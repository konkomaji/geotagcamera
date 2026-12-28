package com.geotagcamera.geotagginglocationonphoto.ui.onboarding

import com.geotagcamera.geotagginglocationonphoto.ui.common.MainButton
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.LocationOn
import com.geotagcamera.geotagginglocationonphoto.i18n.tr
import com.geotagcamera.geotagginglocationonphoto.util.launchSafely
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.runtime.remember
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import com.geotagcamera.geotagginglocationonphoto.ui.common.LocalPowerSaving
import com.geotagcamera.geotagginglocationonphoto.ui.settings.SampleStamp
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.geotagcamera.geotagginglocationonphoto.profile.UserProfile
import com.geotagcamera.geotagginglocationonphoto.stamp.StampFields
import com.geotagcamera.geotagginglocationonphoto.stamp.StampPreferences
import com.geotagcamera.geotagginglocationonphoto.ui.permissions.CAPTURE_PERMISSIONS
import com.geotagcamera.geotagginglocationonphoto.ui.theme.Motion
import com.geotagcamera.geotagginglocationonphoto.ui.theme.Spacing
import kotlinx.coroutines.launch

/**
 * First run, three steps. 1: what the app does, in one drawing. 2: who is this
 * for (Field or Professional), which sets sensible defaults. 3: what each
 * permission is for, in plain words, before the OS dialog. Whatever the user
 * grants, onboarding completes and Capture handles denial itself, so this
 * never traps anyone.
 */
@Composable
fun PermissionPrimerScreen(onContinue: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var step by rememberSaveable { mutableStateOf(0) }
    var profile by rememberSaveable { mutableStateOf(UserProfile.FIELD) }

    // A settings write that fails must not trap the user in onboarding:
    // log it, keep the defaults, and go on to the camera.
    fun finish() = scope.launchSafely(tag = "Onboarding", onError = { onContinue() }) {
        val prefs = OnboardingPreferences(context)
        prefs.setProfile(profile)
        StampPreferences(context).edit { profile.applyDefaults(it) }
        prefs.setCompleted()
        onContinue()
    }

    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { finish() }

    BackHandler(enabled = step > 0) { step-- }

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        AnimatedContent(
            targetState = step,
            transitionSpec = { fadeIn(tween(Motion.STANDARD)) togetherWith fadeOut(tween(Motion.QUICK)) },
            label = "onboardingStep"
        ) { current ->
            if (current == 0) WelcomeStep(onNext = { step = 1 })
            else BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing), Alignment.TopCenter) {
                // At least as high as the page, so the button stands at the bottom, near the thumb.
                Column(
                    Modifier.verticalScroll(rememberScrollState()).widthIn(max = 560.dp).fillMaxWidth().heightIn(min = maxHeight)
                        .padding(start = Spacing.XL, end = Spacing.XL, top = Spacing.XXL, bottom = Spacing.L),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    if (current == 1) ProfileStep(profile, onSelect = { profile = it }, onNext = { step = 2 })
                    else PermissionStep(onContinue = { launcher.launch(CAPTURE_PERMISSIONS) })
                }
            }
        }
    }
}

@Composable
private fun WelcomeStep(onNext: () -> Unit) {
    val paper = MaterialTheme.colorScheme.background
    var shot by rememberSaveable { mutableStateOf(false) }
    val printed by animateFloatAsState(if (shot) 1f else 0f, tween(320, easing = Motion.EaseOut), label = "stampPrints")
    BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
        val art: @Composable (Modifier) -> Unit = { m ->
            Box(m.aspectRatio(360f / 470f)) {
                WelcomeArt(Ink, paper, LocalPowerSaving.current, onShot = { shot = true }, modifier = Modifier.fillMaxSize().drawWithContent {
                    drawContent()
                    // The land runs out into the page.
                    drawRect(Brush.verticalGradient(0.78f to paper.copy(alpha = 0f), 0.98f to paper))
                })
                // Exactly the drawing's viewfinder, so the stamp lies in it as on a real photo.
                SampleStamp(
                    remember { StampFields() },
                    Modifier.fillMaxWidth(312 / 360f).fillMaxHeight(344 / 470f).align(BiasAlignment(0f, -0.08f)).padding(8.dp)
                        .graphicsLayer { alpha = printed; translationY = (1 - printed) * 8.dp.toPx() }
                )
            }
        }
        val words: @Composable () -> Unit = {
            Column(Modifier.widthIn(max = 560.dp).padding(horizontal = Spacing.XL, vertical = Spacing.L)) {
                Text(tr("Photos that say where and when."), color = Ink, style = MaterialTheme.typography.headlineMedium)
                Spacer(Modifier.height(8.dp))
                Text(tr("Place, address and time, printed on every photo. Works with no signal."), color = Muted, style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.height(Spacing.L))
                MainButton(tr("Start"), onNext)
                Spacer(Modifier.height(Spacing.S))
                Text(tr("Free and open source. No ads. No account."), color = Muted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.align(Alignment.CenterHorizontally))
            }
        }
        if (maxWidth > maxHeight) Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f).fillMaxHeight(), Alignment.Center) { art(Modifier.fillMaxHeight()) }
            Box(Modifier.weight(1f).verticalScroll(rememberScrollState()), Alignment.Center) { words() }
        } else Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            // The words get the room they need, also with large letters; the drawing takes the rest.
            Box(Modifier.weight(1f).fillMaxWidth(), Alignment.TopCenter) { art(Modifier.fillMaxSize()) }
            words()
        }
    }
}

@Composable
private fun ProfileStep(selected: UserProfile, onSelect: (UserProfile) -> Unit, onNext: () -> Unit) {
    Column(Modifier.padding(bottom = Spacing.XL)) {
        Heading(tr("What are your photos for?"), tr("This sets up the stamp. You can change it later in Settings."))
        Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(Spacing.M)) {
            UserProfile.entries.forEach { profile -> ProfileOption(profile, profile == selected) { onSelect(profile) } }
        }
    }
    MainButton(tr("Continue"), onNext)
}

@Composable
private fun Heading(title: String, text: String?) {
    Text(title, color = Ink, style = MaterialTheme.typography.headlineMedium)
    if (text != null) {
        Spacer(Modifier.height(Spacing.M))
        Text(text, color = Muted, style = MaterialTheme.typography.bodyLarge)
    }
    Spacer(Modifier.height(Spacing.XL))
}

@Composable
private fun ProfileOption(profile: UserProfile, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .border(BorderStroke(1.5.dp, if (selected) Ink else MaterialTheme.colorScheme.outlineVariant), shape)
            .selectable(selected = selected, onClick = onClick, role = Role.RadioButton)
            .padding(Spacing.L),
        horizontalArrangement = Arrangement.spacedBy(Spacing.L)
    ) {
        Column(Modifier.weight(1f)) {
            Text(tr(profile.title), color = Ink, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(Spacing.XS))
            Text(tr(profile.summary), color = Muted, style = MaterialTheme.typography.bodyMedium)
        }
        RadioButton(selected = selected, onClick = null)
    }
}

@Composable
private fun PermissionStep(onContinue: () -> Unit) {
    Column(Modifier.padding(bottom = Spacing.XL)) {
        Heading(tr("Two permissions. One reason each."), null)
        PermissionRow(Icons.Outlined.PhotoCamera, tr("Camera"), tr("To take your photos."))
        HorizontalDivider()
        PermissionRow(Icons.Outlined.LocationOn, tr("Location"), tr("To print the place on them. Only while the app is open."))
        HorizontalDivider()
        Spacer(Modifier.height(Spacing.L))
        Text(
            tr("Your photos stay on this phone until you share them. The app goes online only for the map, the address and the extras you choose.") +
                // The Play build has consent-gated usage statistics; never hide that there.
                if (com.geotagcamera.geotagginglocationonphoto.analytics.Analytics.isAvailable) " " + tr("Usage statistics are off until you agree.") else "",
            color = Muted, style = MaterialTheme.typography.bodyMedium
        )
    }
    MainButton(tr("Allow camera and location"), onContinue)
}

@Composable
private fun PermissionRow(icon: ImageVector, title: String, body: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = Spacing.L), horizontalArrangement = Arrangement.spacedBy(Spacing.L)) {
        Icon(icon, contentDescription = null, tint = Ink, modifier = Modifier.size(24.dp))
        Column {
            Text(title, color = Ink, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
            Text(body, color = Muted, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

private val Ink: Color @Composable get() = MaterialTheme.colorScheme.onBackground
private val Muted: Color @Composable get() = MaterialTheme.colorScheme.onSurfaceVariant
