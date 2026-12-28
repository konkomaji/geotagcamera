package com.geotagcamera.geotagginglocationonphoto.ui.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.geotagcamera.geotagginglocationonphoto.ui.theme.Motion
import com.geotagcamera.geotagginglocationonphoto.ui.theme.pressScale
import com.geotagcamera.geotagginglocationonphoto.ui.theme.rememberPressScale

/** The one wide button of a page. [quiet] = the second choice, an outline. [danger] = it destroys something. */
@Composable
fun MainButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null, quiet: Boolean = false, enabled: Boolean = true, danger: Boolean = false) {
    val press = remember { MutableInteractionSource() }
    val shape = modifier.pressScale(rememberPressScale(press, 0.975f)).fillMaxWidth().heightIn(min = 52.dp)
    val content: @Composable () -> Unit = {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, textAlign = TextAlign.Center)
    }
    if (quiet) OutlinedButton(
        onClick, shape, enabled = enabled, interactionSource = press, border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outlineVariant),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
    ) { content() }
    else Button(
        onClick, shape, enabled = enabled, interactionSource = press, contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        colors = if (danger) ButtonDefaults.buttonColors(MaterialTheme.colorScheme.error, MaterialTheme.colorScheme.onError) else ButtonDefaults.buttonColors()
    ) { content() }
}

/** Two to four choices side by side; the mark slides to the chosen one. */
@Composable
fun <T> Choices(options: List<T>, selected: T, modifier: Modifier = Modifier, label: (T) -> String, onPick: (T) -> Unit) {
    val at by animateFloatAsState(
        options.indexOf(selected).coerceAtLeast(0).toFloat(),
        if (LocalPowerSaving.current) snap() else tween(200, easing = Motion.EaseOut), label = "choice"
    )
    val colors = MaterialTheme.colorScheme
    val mark = if (colors.background.luminance() > 0.5f) Color.White else Color(0xFF454B52)
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Row(
        modifier.fillMaxWidth().height(IntrinsicSize.Min).clip(RoundedCornerShape(12.dp)).background(colors.surfaceContainerHighest).padding(4.dp)
            .drawBehind {
                val w = size.width / options.size
                val x = (if (rtl) options.size - 1 - at else at) * w
                drawRoundRect(mark, Offset(x, 0f), Size(w, size.height), CornerRadius(8.dp.toPx()))
            }
            .selectableGroup()
    ) {
        options.forEach { option ->
            val chosen = option == selected
            Box(
                Modifier.weight(1f).fillMaxHeight().heightIn(min = 44.dp).clip(RoundedCornerShape(8.dp))
                    .selectable(chosen, role = Role.RadioButton) { if (!chosen) onPick(option) }.padding(horizontal = 4.dp, vertical = 8.dp),
                Alignment.Center
            ) {
                // Up to two lines: a long word must not be cut off at large font sizes.
                Text(
                    label(option), maxLines = 2, textAlign = TextAlign.Center, style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (chosen) FontWeight.Medium else FontWeight.Normal
                )
            }
        }
    }
}

/** A fact: its name on the left, always in the same column, and its value. */
@Composable
fun KeyValue(name: String, value: String, icon: ImageVector? = null, clickLabel: String? = null, onClick: (() -> Unit)? = null) {
    val scale = LocalDensity.current.fontScale.coerceIn(1f, 1.5f)
    Row(
        Modifier.fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClickLabel = clickLabel, onClick = onClick) else Modifier)
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Text(name, Modifier.width(92.dp * scale), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(12.dp))
        Text(value, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        if (icon != null) {
            Spacer(Modifier.width(12.dp))
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
        }
    }
}

/** A hairline above a row, from [start] on, except above the first row of a card. */
@Composable
fun Modifier.rowLine(start: Dp): Modifier {
    val color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
    var first by remember { mutableStateOf(true) }
    val edge = with(LocalDensity.current) { 8.dp.toPx() }
    return onPlaced { first = it.positionInParent().y < edge }.drawBehind {
        if (!first) {
            val x = start.toPx()
            val (a, b) = if (layoutDirection == LayoutDirection.Rtl) 0f to size.width - x else x to size.width
            drawLine(color, Offset(a, 0f), Offset(b, 0f), 1.dp.toPx())
        }
    }
}

/** An empty page: what is missing in one sentence, what to do in the next, and the button for it. */
@Composable
fun EmptyPage(title: String, text: String, modifier: Modifier = Modifier, picture: (@Composable () -> Unit)? = null, buttons: @Composable ColumnScope.() -> Unit) {
    Box(modifier.fillMaxSize(), Alignment.Center) {
        Column(
            Modifier.widthIn(max = 480.dp).verticalScroll(rememberScrollState()).padding(horizontal = 32.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            picture?.invoke()
            Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onBackground)
            Text(text, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(4.dp))
            buttons()
        }
    }
}
