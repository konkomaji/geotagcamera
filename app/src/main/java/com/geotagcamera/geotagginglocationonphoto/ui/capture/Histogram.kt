package com.geotagcamera.geotagginglocationonphoto.ui.capture

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.geotagcamera.geotagginglocationonphoto.i18n.tr
import com.geotagcamera.geotagginglocationonphoto.ui.theme.ChromeTokens
import com.geotagcamera.geotagginglocationonphoto.ui.theme.ProofColors

/** How the brightness of the picture is spread, dark on the left. [bars] run from 0 to 1. */
internal class Histogram(val bars: FloatArray, val lostDark: Float, val lostBright: Float) {
    val tooBright get() = lostBright > 0.08f
    val tooDark get() = !tooBright && lostDark > 0.35f
}

/** [pixels] are ARGB. A part is lost when it is so dark or bright that no detail is left in it. */
internal fun histogram(pixels: IntArray, count: Int = 48): Histogram {
    val sums = IntArray(count)
    var dark = 0
    var bright = 0
    for (p in pixels) {
        val luma = ((p shr 16 and 0xFF) * 299 + (p shr 8 and 0xFF) * 587 + (p and 0xFF) * 114) / 1000
        sums[luma * count / 256]++
        if (luma <= 5) dark++ else if (luma >= 250) bright++
    }
    val top = sums.max().coerceAtLeast(1)
    val all = pixels.size.coerceAtLeast(1).toFloat()
    return Histogram(FloatArray(count) { sums[it] / top.toFloat() }, dark / all, bright / all)
}

/** The histogram of Pro mode, with a warning in words when parts of the picture lose their detail. */
@Composable
internal fun HistogramCard(data: Histogram, modifier: Modifier = Modifier) {
    val warning = when { data.tooBright -> tr("Too bright"); data.tooDark -> tr("Too dark"); else -> null }
    val label = tr("Brightness of the picture")
    Column(
        modifier.clip(RoundedCornerShape(12.dp)).background(ChromeTokens.Base.copy(alpha = 0.72f)).padding(8.dp)
            .semantics(mergeDescendants = true) { contentDescription = label }
    ) {
        Canvas(Modifier.width(96.dp).height(32.dp)) {
            val step = size.width / data.bars.size
            data.bars.forEachIndexed { i, bar ->
                val edge = (data.tooDark && i == 0) || (data.tooBright && i == data.bars.lastIndex)
                val h = (bar * size.height).coerceAtLeast(1.dp.toPx())
                drawRect(if (edge) ProofColors.Pending else ChromeTokens.Ink.copy(alpha = 0.85f), Offset(i * step, size.height - h), Size(step * 0.8f, h))
            }
        }
        if (warning != null) Text(warning, color = ProofColors.Pending, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(top = 4.dp))
    }
}
