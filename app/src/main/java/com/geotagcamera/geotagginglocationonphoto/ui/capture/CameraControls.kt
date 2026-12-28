package com.geotagcamera.geotagginglocationonphoto.ui.capture

import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Info
import com.geotagcamera.geotagginglocationonphoto.ui.common.MainButton
import com.geotagcamera.geotagginglocationonphoto.ui.common.Choices
import com.geotagcamera.geotagginglocationonphoto.ui.common.RiseRow
import com.geotagcamera.geotagginglocationonphoto.ui.common.Rise
import android.content.Context
import android.view.accessibility.AccessibilityManager
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Icon
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.geotagcamera.geotagginglocationonphoto.data.BatterySaver
import com.geotagcamera.geotagginglocationonphoto.i18n.tr
import com.geotagcamera.geotagginglocationonphoto.ui.theme.ChromeTokens
import com.geotagcamera.geotagginglocationonphoto.ui.theme.Motion
import com.geotagcamera.geotagginglocationonphoto.ui.theme.ProofColors
import com.geotagcamera.geotagginglocationonphoto.ui.theme.pressScale
import com.geotagcamera.geotagginglocationonphoto.ui.theme.rememberPressScale
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToInt

private val Ink = ChromeTokens.Ink
private val Amber = ProofColors.Pending

/** Every row of controls is this high, so nothing jumps when one replaces another. */
internal val CONTROL_ROW = 48.dp

// ---- Top bar ----

/** One button of the top bar and its choices. */
internal class BarChoice(
    val icon: ImageVector?,
    val text: String?,
    val description: String,
    val enabled: Boolean,
    val options: List<BarOption>
)

internal class BarOption(val label: String, val selected: Boolean, val onPick: () -> Unit)

/**
 * A tap opens the choices in the same bar, a second tap picks one, so nobody passes
 * through a wrong flash or ratio. [open] is the index of the open button, or null.
 */
@Composable
internal fun CameraTopBar(
    choices: List<BarChoice>,
    open: Int?,
    onOpen: (Int?) -> Unit,
    onSettings: () -> Unit,
    iconModifier: Modifier,
    modifier: Modifier = Modifier
) {
    Crossfade(open, modifier, animationSpec = tween(140), label = "topBar") { shown ->
        Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            val choice = shown?.let(choices::getOrNull)
            if (choice == null) {
                choices.forEachIndexed { i, c -> BarButton(c.icon, c.text, c.description, c.enabled, iconModifier) { onOpen(i) } }
                Spacer(Modifier.weight(1f))
                BarButton(Icons.Outlined.Settings, null, tr("Settings"), true, iconModifier, onSettings)
            } else {
                Row(
                    Modifier.fillMaxWidth().selectableGroup(),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    choice.options.forEach { option ->
                        Box(
                            Modifier.weight(1f).height(CONTROL_ROW).clip(CircleShape)
                                .selectable(option.selected, role = Role.RadioButton) { option.onPick(); onOpen(null) },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                option.label, color = if (option.selected) Amber else Ink, style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (option.selected) FontWeight.SemiBold else FontWeight.Medium,
                                maxLines = 1, overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BarButton(icon: ImageVector?, text: String?, description: String, enabled: Boolean, contentModifier: Modifier, onClick: () -> Unit) {
    val press = remember { MutableInteractionSource() }
    val scale = rememberPressScale(press, pressed = 0.9f)
    Box(
        Modifier.size(CONTROL_ROW).clip(CircleShape)
            .clickable(press, ripple(), enabled = enabled, role = Role.Button, onClickLabel = description, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        val tint = if (enabled) Ink else Ink.copy(alpha = 0.38f)
        if (icon != null) Icon(icon, contentDescription = description, tint = tint, modifier = contentModifier.pressScale(scale).size(24.dp))
        else Text(
            text.orEmpty(), color = tint, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, maxLines = 1,
            modifier = contentModifier.pressScale(scale).semantics { contentDescription = description }
        )
    }
}

// ---- Mode row ----

/**
 * The camera modes. At rest only the chosen word shows, with a dot for each mode. The other
 * words appear while the row is touched and leave [OPEN_MS] later. They also show once when
 * the camera opens, so new people learn that they exist. [nudge] changes when a swipe on the
 * picture changed the mode.
 */
@Composable
internal fun ModeRow(modes: List<Int>, selected: Int, label: (Int) -> String, nudge: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    if (modes.size < 2) {
        // A camera without modes keeps the row's space, or the shutter would jump on a camera switch.
        Spacer(modifier.height(CONTROL_ROW))
        return
    }
    val haptic = LocalHapticFeedback.current
    val context = LocalContext.current
    // With TalkBack every mode stays reachable: a hidden word can't be found by touch.
    val alwaysOpen = remember { (context.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager)?.isTouchExplorationEnabled == true }
    var touches by remember { mutableIntStateOf(0) }
    var dragging by remember { mutableStateOf(false) }
    var open by remember { mutableStateOf(true) }
    LaunchedEffect(touches, nudge, dragging, modes.size) {
        open = true
        if (!dragging) { delay(OPEN_MS); open = false }
    }
    val shown = open || alwaysOpen
    val index = modes.indexOf(selected).coerceAtLeast(0)
    val position by animateFloatAsState(index.toFloat(), tween(Motion.STANDARD, easing = Motion.EaseOut), label = "mode")
    var drag by remember { mutableFloatStateOf(0f) }
    val pick by rememberUpdatedState { i: Int ->
        modes.getOrNull(i)?.takeIf { it != selected }?.let { haptic.performHapticFeedback(HapticFeedbackType.SegmentTick); onSelect(it) }
    }
    val currentIndex by rememberUpdatedState(index)
    val others by animateFloatAsState(if (shown) 1f else 0f, tween(180, easing = Motion.EaseOut), label = "modeWords")

    Box(
        modifier.fillMaxWidth().height(CONTROL_ROW).clipToBounds().pointerInput(Unit) {
            detectHorizontalDragGestures(
                onDragStart = { dragging = true },
                onDragEnd = {
                    dragging = false
                    if (abs(drag) > 36.dp.toPx()) pick(currentIndex + if (drag < 0) 1 else -1)
                    drag = 0f
                },
                onDragCancel = { dragging = false; drag = 0f }
            ) { change, dx -> change.consume(); drag += dx }
        }
    ) {
        Layout(
            modifier = Modifier.fillMaxSize().selectableGroup(),
            content = {
                modes.forEachIndexed { i, mode ->
                    val on = i == index
                    val color by animateColorAsState(if (on) Amber else Ink, tween(180), label = "modeColor")
                    Box(
                        Modifier.graphicsLayer { alpha = if (on) 1f else others * 0.72f }
                            .height(CONTROL_ROW).clip(CircleShape)
                            .selectable(on, role = Role.Tab) { if (shown) pick(i); touches++ }
                            .padding(horizontal = 14.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(label(mode), color = color, style = MaterialTheme.typography.bodyMedium, letterSpacing = 0.6.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
                    }
                }
            }
        ) { measurables, constraints ->
            val items = measurables.map { it.measure(Constraints(maxHeight = constraints.maxHeight)) }
            val starts = items.runningFold(0) { x, item -> x + item.width }
            layout(constraints.maxWidth, constraints.maxHeight) {
                fun centre(i: Int) = starts[i] + items[i].width / 2f
                val from = floor(position).toInt().coerceIn(0, items.lastIndex)
                val to = (from + 1).coerceAtMost(items.lastIndex)
                val centre = centre(from) + (centre(to) - centre(from)) * (position - from)
                val left = constraints.maxWidth / 2f - centre + drag * 0.5f
                items.forEachIndexed { i, item -> item.place((left + starts[i]).roundToInt(), 0) }
            }
        }
        Row(
            Modifier.align(Alignment.BottomCenter).padding(bottom = 3.dp).graphicsLayer { alpha = 1f - others },
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            modes.indices.forEach { Box(Modifier.size(4.dp).clip(CircleShape).background(if (it == index) Amber else Ink.copy(alpha = 0.33f))) }
        }
    }
}

private const val OPEN_MS = 1_400L

// ---- Pro ----

/** One value the person can set by hand: its steps as text, the chosen step, and whether it left Auto. */
internal class ProDial(
    val title: String,
    val steps: List<String>,
    val index: Int,
    /** The step this value returns to: "Auto", or 0 for exposure. */
    val home: Int,
    /** What the button shows; Auto can add what the camera uses now. */
    val value: String = steps.getOrElse(index) { "" },
    val stepWidth: Dp = 46.dp,
    val enabled: Boolean = true,
    /** Where the ruler goes when it leaves Auto: the step Auto uses now, so the picture does not jump. */
    val start: (() -> Int)? = null,
    val onPick: (Int) -> Unit
) {
    val manual get() = index != home
}

/** The Pro values, in the place of the project row. Tapping the open one again returns it to Auto. */
@Composable
internal fun ProValues(dials: List<ProDial>, open: Int, onOpen: (Int) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().height(CONTROL_ROW).selectableGroup(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        dials.forEachIndexed { i, dial ->
            val on = i == open
            val fill by animateColorAsState(if (on) ChromeTokens.Pill else Color.Transparent, tween(160), label = "proFill")
            Column(
                Modifier.weight(1f).height(CONTROL_ROW).clip(RoundedCornerShape(10.dp)).background(fill)
                    .selectable(on, enabled = dial.enabled, role = Role.Tab) { if (on && dial.manual) dial.onPick(dial.home) else onOpen(i) }
                    .alpha(if (dial.enabled) 1f else 0.38f),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
            ) {
                Text(dial.title, color = ChromeTokens.InkMuted, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    dial.value, color = if (dial.manual) Amber else Ink, style = MaterialTheme.typography.bodyMedium,
                    fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * A ruler under a fixed mark. One tick is one real step of this camera, and each tick
 * vibrates lightly. It follows the finger 1:1 and settles on the nearest step.
 */
@Composable
internal fun ProRuler(dial: ProDial, modifier: Modifier = Modifier) {
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val measurer = rememberTextMeasurer(cacheSize = 32)
    val current by rememberUpdatedState(dial)
    val position = remember(dial.title) { Animatable(dial.index.toFloat()) }
    var dragging by remember { mutableStateOf(false) }
    // True after this drag has left Auto: the jump to the start step happens once.
    val leftHome = remember { booleanArrayOf(false) }
    LaunchedEffect(dial.index, dragging) {
        if (!dragging) position.animateTo(dial.index.toFloat(), tween(180, easing = Motion.EaseOut))
    }
    Canvas(
        modifier.fillMaxWidth().height(CONTROL_ROW)
            .semantics {
                contentDescription = dial.title
                stateDescription = dial.steps.getOrElse(dial.index) { "" }
                progressBarRangeInfo = ProgressBarRangeInfo(dial.index.toFloat(), 0f..dial.steps.lastIndex.toFloat(), (dial.steps.size - 2).coerceAtLeast(0))
                setProgress { target -> dial.onPick(target.roundToInt().coerceIn(dial.steps.indices)); true }
            }
            .pointerInput(dial.title) {
                detectHorizontalDragGestures(
                    onDragStart = { dragging = true; leftHome[0] = current.manual },
                    onDragEnd = { dragging = false },
                    onDragCancel = { dragging = false }
                ) { change, dx ->
                    change.consume()
                    val last = current.steps.lastIndex.toFloat()
                    var next = (position.value - dx / current.stepWidth.toPx()).coerceIn(0f, last)
                    val start = current.start
                    if (start != null && !leftHome[0] && next.roundToInt() != current.home) {
                        leftHome[0] = true
                        next = start().toFloat()
                    }
                    scope.launch { position.snapTo(next) }
                    val step = next.roundToInt()
                    if (step != current.index) {
                        haptic.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
                        current.onPick(step)
                    }
                }
            }
    ) {
        val width = dial.stepWidth.toPx()
        val mid = size.width / 2f
        val reach = (mid / width).toInt() + 1
        val at = position.value
        val near = at.roundToInt()
        for (i in (near - reach).coerceAtLeast(0)..(near + reach).coerceAtMost(dial.steps.lastIndex)) {
            val x = mid + (i - at) * width
            // The ends fade out, so it is clear that the ruler continues.
            val fade = ((1f - abs(x - mid) / mid) / 0.44f).coerceIn(0f, 1f)
            drawLine(Ink.copy(alpha = 0.5f * fade), Offset(x, 8.dp.toPx()), Offset(x, 18.dp.toPx()), 1.dp.toPx())
            val text = measurer.measure(dial.steps[i], TextStyle(fontSize = 11.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Medium), maxLines = 1)
            drawText(text, (if (i == near) Amber else ChromeTokens.InkMuted).let { it.copy(alpha = it.alpha * fade) }, Offset(x - text.size.width / 2f, 24.dp.toPx()))
        }
        drawLine(Amber, Offset(mid, 4.dp.toPx()), Offset(mid, 20.dp.toPx()), 2.dp.toPx(), StrokeCap.Round)
    }
}

// ---- Signs on the picture ----

/** The four corners of the viewfinder. They close once on each photo. [progress] runs from 0 to 1. */
@Composable
internal fun ClosingCorners(progress: () -> Float, modifier: Modifier = Modifier) {
    Canvas(modifier.fillMaxSize()) {
        val p = progress()
        if (p <= 0f || p >= 1f) return@Canvas
        val alpha = when { p < 0.3f -> p / 0.3f; p < 0.6f -> 1f; else -> (1f - p) / 0.4f }
        // From a little outside, past the resting place, and back to it.
        val gap = 14.dp.toPx() + 10.dp.toPx() * when { p < 0.3f -> p / 0.3f * 2f - 1f; p < 0.6f -> 1f - (p - 0.3f) / 0.3f; else -> 0f }
        val arm = 34.dp.toPx()
        val bend = 18.dp.toPx()
        val line = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round)
        for (quarter in 0..3) rotate(quarter * 90f) {
            // The canvas is not square: the second and fourth corner swap width and height.
            val dx = if (quarter % 2 == 0) 0f else (size.width - size.height) / 2f
            val o = Offset(gap + dx, gap - dx)
            drawArc(Color.White.copy(alpha = alpha), 180f, 90f, false, o, Size(bend * 2, bend * 2), style = line)
            drawLine(Color.White.copy(alpha = alpha), o + Offset(bend, 0f), o + Offset(arm, 0f), line.width, StrokeCap.Round)
            drawLine(Color.White.copy(alpha = alpha), o + Offset(0f, bend), o + Offset(0f, arm), line.width, StrokeCap.Round)
        }
    }
}

/** A short message in the middle of the picture: what is the matter, then what to do. */
@Composable
internal fun FrameMessage(title: String, detail: String, modifier: Modifier = Modifier) {
    Column(modifier.padding(horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            title, color = Ink, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center,
            modifier = Modifier.clip(RoundedCornerShape(22.dp)).background(SOLID_GLASS).padding(horizontal = 18.dp, vertical = 8.dp)
        )
        Text(
            detail, color = Ink, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center,
            modifier = Modifier.clip(RoundedCornerShape(16.dp)).background(SOLID_GLASS).padding(horizontal = 14.dp, vertical = 5.dp)
        )
    }
}

/** A small button on the picture. */
@Composable
internal fun FrameButton(icon: ImageVector, text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val press = remember { MutableInteractionSource() }
    val scale = rememberPressScale(press, pressed = 0.97f)
    Row(
        modifier.pressScale(scale).heightIn(min = 44.dp).clip(CircleShape).background(SOLID_GLASS)
            .clickable(press, ripple(), role = Role.Button, onClick = onClick).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(icon, contentDescription = null, tint = Ink, modifier = Modifier.size(18.dp))
        Text(text, color = Ink, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
    }
}

/** Shows that the battery saver works, with the charge. A tap changes the mode. */
@Composable
internal fun BatteryChip(icon: ImageVector, percent: Int?, onPick: (BatterySaver) -> Unit, onDetails: () -> Unit, mode: BatterySaver, modifier: Modifier = Modifier) {
    var menu by remember { mutableStateOf(false) }
    Box(modifier) {
        Row(
            Modifier.heightIn(min = 32.dp).widthIn(min = 48.dp).clip(CircleShape).background(ChromeTokens.Glass)
                .clickable(role = Role.Button, onClickLabel = tr("Change the battery saver")) { menu = true }.padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(icon, contentDescription = tr("Battery saver"), tint = Ink, modifier = Modifier.size(15.dp))
            if (percent != null) Text("$percent%", color = Ink, style = MaterialTheme.typography.bodySmall)
        }
        if (menu) Rise(
            tr("Battery saver"), { menu = false },
            tr("The camera rests after 30 seconds without a touch. Your photos stay the same: full quality, fresh location, signed.")
        ) { close ->
            Choices(
                BatterySaver.entries, mode, Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                label = {
                    when (it) {
                        BatterySaver.OFF -> tr("Off")
                        BatterySaver.AUTO -> tr("Automatic")
                        BatterySaver.ON -> tr("On")
                    }
                },
                onPick = onPick
            )
            RiseRow(Icons.Outlined.Info, tr("See what changes"), trailing = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null) }) { close(onDetails) }
            MainButton(tr("Done"), { close {} }, Modifier.padding(horizontal = 16.dp).padding(top = 8.dp))
        }
    }
}

private val SOLID_GLASS = Color(0xE6141619)
