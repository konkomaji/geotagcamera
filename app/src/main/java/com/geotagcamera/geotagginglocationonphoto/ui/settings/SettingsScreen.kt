package com.geotagcamera.geotagginglocationonphoto.ui.settings

import com.geotagcamera.geotagginglocationonphoto.ui.common.rowLine
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.geotagcamera.geotagginglocationonphoto.data.AppTheme
import com.geotagcamera.geotagginglocationonphoto.i18n.Lang
import com.geotagcamera.geotagginglocationonphoto.i18n.LangStore
import com.geotagcamera.geotagginglocationonphoto.i18n.tr
import com.geotagcamera.geotagginglocationonphoto.i18n.trn
import com.geotagcamera.geotagginglocationonphoto.stamp.StampTemplate
import com.geotagcamera.geotagginglocationonphoto.support.ReportThreads
import com.geotagcamera.geotagginglocationonphoto.ui.common.AppScaffold
import com.geotagcamera.geotagginglocationonphoto.ui.common.LocalPowerSaving

/** The pages behind the rows of Settings. */
enum class SettingsPage { STAMP, PROFILE, CAMERA, OFFLINE_MAPS, APPEARANCE, VERIFY, HELP, ABOUT }

/** One short page: each row names one subject and says how it is set now. The stamp comes first, as a picture. */
@Composable
fun SettingsScreen(onBack: () -> Unit, onOpen: (SettingsPage) -> Unit, viewModel: SettingsViewModel = viewModel()) {
    val loaded by viewModel.fields.collectAsStateWithLifecycle()
    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val theme by viewModel.theme.collectAsStateWithLifecycle()
    val cleanCopy by viewModel.cleanCopy.collectAsStateWithLifecycle()
    val threads by ReportThreads.threads.collectAsStateWithLifecycle()
    val answers = threads.count { it.unread }

    AppScaffold(title = tr("Settings"), onBack = onBack) { padding ->
        val fields = loaded ?: return@AppScaffold Loading(Modifier.padding(padding))
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(padding)
                .padding(horizontal = 16.dp).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceContainer)
                    .clickable(role = Role.Button, onClickLabel = tr("Edit stamp")) { onOpen(SettingsPage.STAMP) }
            ) {
                StampPreview(fields, 150.dp)
                ListItem(
                    headlineContent = { Text(tr("Stamp"), fontWeight = FontWeight.SemiBold) },
                    supportingContent = {
                        Text(
                            (if (fields.template == StampTemplate.BAR) tr("Bar") else tr("Minimal")) + ", " +
                                trn(fields.shownCount(), "{0} field", "{0} fields")
                        )
                    },
                    trailingContent = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null) },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent)
                )
            }
            SettingsCard {
                NavRow(
                    Icons.Outlined.Person, tr("Profile"),
                    tr(profile.title) + ". " + fields.orgLabel.ifBlank { tr("Add your name") }
                ) { onOpen(SettingsPage.PROFILE) }
                NavRow(
                    Icons.Outlined.PhotoCamera, tr("Camera and saving"),
                    if (cleanCopy) tr("Also saves a copy without the stamp") else tr("Battery, quality, signature, copies")
                ) { onOpen(SettingsPage.CAMERA) }
                NavRow(Icons.Outlined.Map, tr("Offline maps"), tr("The stamp map without a signal")) { onOpen(SettingsPage.OFFLINE_MAPS) }
                NavRow(
                    Icons.Outlined.WbSunny, if (LangStore.ENABLED) tr("Appearance and language") else tr("Appearance"),
                    if (LocalPowerSaving.current) tr("Dark now, for the battery saver") else themeLabel(theme) + if (LangStore.ENABLED) ", " + Lang.locale.getDisplayLanguage(Lang.locale) else ""
                ) { onOpen(SettingsPage.APPEARANCE) }
            }
            SettingsCard {
                NavRow(Icons.Outlined.VerifiedUser, tr("Verify a photo"), tr("See if a photo was changed")) { onOpen(SettingsPage.VERIFY) }
                NavRow(
                    Icons.AutoMirrored.Outlined.HelpOutline, tr("Help and reports"), tr("Write to the developer, read answers"),
                    badge = if (answers > 0) trn(answers, "{0} answer", "{0} answers") else null
                ) { onOpen(SettingsPage.HELP) }
                NavRow(Icons.Outlined.Info, tr("About"), tr("Version, privacy, licences")) { onOpen(SettingsPage.ABOUT) }
            }
        }
    }
}

internal fun themeLabel(theme: AppTheme): String = when (theme) {
    AppTheme.PHONE -> tr("Same as phone")
    AppTheme.DAY -> tr("Day")
    AppTheme.NIGHT -> tr("Night")
}

@Composable
internal fun SettingsCard(title: String? = null, content: @Composable ColumnScope.() -> Unit) {
    Column {
        if (title != null) Text(
            title,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)
        )
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceContainer)
                .padding(vertical = 4.dp),
            content = content
        )
    }
}

/** The whole row switches, not only the small switch. */
@Composable
internal fun SwitchRow(title: String, subtitle: String?, checked: Boolean, enabled: Boolean = true, onChange: (Boolean) -> Unit) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = subtitle?.let { { Text(it) } },
        trailingContent = { Switch(checked = checked, enabled = enabled, onCheckedChange = null) },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.rowLine(16.dp).toggleable(checked, enabled = enabled, role = Role.Switch, onValueChange = onChange)
    )
}

@Composable
internal fun NavRow(icon: ImageVector, title: String, subtitle: String, badge: String? = null, onClick: () -> Unit) {
    ListItem(
        leadingContent = { Icon(icon, contentDescription = null) },
        headlineContent = { Text(title) },
        supportingContent = { Text(subtitle) },
        trailingContent = {
            if (badge != null) Badge(badge) else Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
        },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.rowLine(56.dp).clickable(role = Role.Button, onClick = onClick)
    )
}

@Composable
internal fun Badge(text: String) = Text(
    text,
    style = MaterialTheme.typography.labelMedium,
    color = MaterialTheme.colorScheme.onPrimary,
    modifier = Modifier.clip(CircleShape).background(MaterialTheme.colorScheme.primary).padding(horizontal = 12.dp, vertical = 4.dp)
)
