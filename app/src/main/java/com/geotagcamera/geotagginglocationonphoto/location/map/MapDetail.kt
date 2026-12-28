package com.geotagcamera.geotagginglocationonphoto.location.map

import kotlin.math.abs

/** About one road right across the map; see MapDetailTest. */
internal const val ENOUGH_DETAIL = 0.01f

private const val EDGE_PX = 8

/** Share of the picture where a line or an edge runs: a plain field has none, whatever its colour. */
internal fun mapDetail(pixels: IntArray, width: Int): Float {
    var edges = 0
    var samples = 0
    for (y in EDGE_PX until pixels.size / width step 4) for (x in EDGE_PX until width step 2) {
        val p = pixels[y * width + x]
        samples++
        if (differs(p, pixels[y * width + x - EDGE_PX]) || differs(p, pixels[(y - EDGE_PX) * width + x])) edges++
    }
    return if (samples == 0) 0f else edges.toFloat() / samples
}

private fun differs(a: Int, b: Int): Boolean =
    abs((a shr 16 and 0xFF) - (b shr 16 and 0xFF)) > 24 || abs((a shr 8 and 0xFF) - (b shr 8 and 0xFF)) > 24 || abs((a and 0xFF) - (b and 0xFF)) > 24
