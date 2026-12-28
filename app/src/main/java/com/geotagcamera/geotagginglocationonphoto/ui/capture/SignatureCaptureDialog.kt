package com.geotagcamera.geotagginglocationonphoto.ui.capture

import com.geotagcamera.geotagginglocationonphoto.ui.common.Grab
import com.geotagcamera.geotagginglocationonphoto.ui.common.SheetShape
import com.geotagcamera.geotagginglocationonphoto.ui.common.PopupButtons
import com.geotagcamera.geotagginglocationonphoto.ui.common.PopupTitle
import com.geotagcamera.geotagginglocationonphoto.i18n.tr
import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.geotagcamera.geotagginglocationonphoto.ui.theme.ChromeTokens
import com.geotagcamera.geotagginglocationonphoto.ui.theme.Radii

/**
 * Field-worker sign-off as a bottom sheet over the dimmed-but-visible
 * viewfinder (design system section 03/06), not a modal that hides the frame.
 * The "Stored on this device only" line answers the obvious privacy
 * question inline. The drawing/gesture logic ([SignaturePadState]) is unchanged.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SignatureCaptureDialog(
    onConfirm: (Bitmap) -> Unit,
    onDiscard: () -> Unit
) {
    val padState = remember { SignaturePadState() }
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    // A required signature can't be swiped away: that would save an unsigned
    // photo. Back or a tap outside discards the shot instead.
    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = true,
        confirmValueChange = { target -> target != SheetValue.Hidden }
    )

    ModalBottomSheet(
        onDismissRequest = onDiscard, sheetState = sheetState, shape = SheetShape,
        containerColor = MaterialTheme.colorScheme.background, contentColor = MaterialTheme.colorScheme.onBackground, dragHandle = { Grab() }
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 16.dp)) {
            PopupTitle(tr("Sign for this photo"), tr("Your signature is printed on the photo."))
            Spacer(Modifier.height(16.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(200.dp)
                    .background(ChromeTokens.Raised, RoundedCornerShape(Radii.M))
                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                    .onSizeChanged { canvasSize = it }
                    .pointerInput(Unit) {
                        detectDragGestures(
                            onDragStart = { offset -> padState.startStroke(offset) },
                            onDrag = { change, _ -> padState.appendPoint(change.position) }
                        )
                    }
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    padState.strokes.forEach { points ->
                        for (i in 1 until points.size) {
                            drawLine(
                                color = Color.White,
                                start = points[i - 1],
                                end = points[i],
                                strokeWidth = 6f,
                                cap = StrokeCap.Round
                            )
                        }
                    }
                }
                TextButton(
                    onClick = { padState.clear() },
                    modifier = Modifier.align(Alignment.TopEnd)
                ) { Text(tr("Clear"), color = Color.White) }
            }

            Spacer(Modifier.height(8.dp))
            Text(
                tr("Stored on this device only."),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            PopupButtons(
                tr("Discard photo"), onDiscard,
                tr("Save photo"), { padState.renderToBitmap(canvasSize.width, canvasSize.height)?.let(onConfirm) }, mainEnabled = !padState.isEmpty
            )
        }
    }
}
