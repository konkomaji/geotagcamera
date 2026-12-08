package com.geotagcamera.geotagginglocationonphoto.ui.theme

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer

/**
 * Press feedback for the camera's own round controls: the control sinks a little while
 * the finger is down and springs back on release, like the shutter.
 *
 * Use one [MutableInteractionSource] for both this and the control's `clickable`, and put
 * [pressScale] first in the modifier chain so the whole control (border included) scales.
 */
@Composable
fun rememberPressScale(source: MutableInteractionSource, pressed: Float = 0.9f): State<Float> {
    val isPressed by source.collectIsPressedAsState()
    return animateFloatAsState(
        targetValue = if (isPressed) pressed else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMediumLow),
        label = "pressScale"
    )
}

/** Scales in the draw phase only: a press never re-lays out the screen. */
fun Modifier.pressScale(scale: State<Float>): Modifier = graphicsLayer {
    scaleX = scale.value
    scaleY = scale.value
}
