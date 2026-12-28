package com.geotagcamera.geotagginglocationonphoto.location.map

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class PinnedStyleTest {
    @Test fun onlyTheVectorSourceIsTiedToTheSavedTiles() {
        val style = """{"version":8,"sprite":"https://x/s","sources":{
            "shade":{"type":"raster","tiles":["https://x/{z}/{x}/{y}.png"]},
            "openmaptiles":{"type":"vector","url":"https://x/planet"}},"layers":[{"id":"a"}]}"""
        val saved = "https://x/planet/20261220/{z}/{x}/{y}.pbf"
        val out = JSONObject(OfflineMaps.pinStyle(style, saved, 14.0))
        val vector = out.getJSONObject("sources").getJSONObject("openmaptiles")
        assertFalse(vector.has("url"))
        assertEquals(saved, vector.getJSONArray("tiles").getString(0))
        assertEquals(14, vector.getInt("maxzoom"))
        assertEquals("https://x/{z}/{x}/{y}.png", out.getJSONObject("sources").getJSONObject("shade").getJSONArray("tiles").getString(0))
        assertEquals("https://x/s", out.getString("sprite"))
        assertEquals(1, out.getJSONArray("layers").length())
    }
}
