package com.geotagcamera.geotagginglocationonphoto.ui.theme

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import com.geotagcamera.geotagginglocationonphoto.ui.common.LocalPowerSaving

/**
 * Press feedback: the control sinks a little while the finger is down (quick) and
 * comes back on release (slower), without a bounce.
 *
 * Use one [MutableInteractionSource] for both this and the control's `clickable`, and put
 * [pressScale] first in the modifier chain so the whole control (border included) scales.
 */
@Composable
fun rememberPressScale(source: MutableInteractionSource, pressed: Float = 0.95f): State<Float> {
    val isPressed by source.collectIsPressedAsState()
    return animateFloatAsState(
        targetValue = if (isPressed && !LocalPowerSaving.current) pressed else 1f,
        animationSpec = if (isPressed) tween(80) else tween(200, easing = Motion.EaseOut),
        label = "pressScale"
    )
}

/** Scales in the draw phase only: a press never re-lays out the screen. */
fun Modifier.pressScale(scale: State<Float>): Modifier = graphicsLayer {
    scaleX = scale.value
    scaleY = scale.value
}
