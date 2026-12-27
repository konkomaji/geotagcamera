package com.geotagcamera.geotagginglocationonphoto.export

import com.geotagcamera.geotagginglocationonphoto.data.PhotoEntity
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PhotoExportTest {

    private fun photo(id: Long, note: String? = null, place: String? = "Champadanga, West Bengal", project: Long? = 7) = PhotoEntity(
        id = id, filePath = "content://media/$id", capturedAtEpochMs = 1_760_000_000_000L,
        latitude = 22.834455, longitude = 87.970336, altitudeMeters = 20.0, accuracyMeters = 5f, bearingDegrees = 90f,
        address = "7MJ9RXMC+Q4, Champadanga, West Bengal, 712401", addressFromCache = false, orgLabel = "ACME, Survey",
        sha256Hash = "ab".repeat(32), signatureBase64 = "sig", signingKeyAlias = "k", fieldWorkerSignature = true,
        projectId = project, note = note, placeName = place
    )

    private val names = mapOf(7L to "Bridge 14")

    @Test
    fun csv_quotesCommasAndQuotes_andHasBom() {
        val out = PhotoExport.csv(listOf(photo(1, note = "Crack \"A\", north")), names)
        assertTrue(out.startsWith("﻿id,captured_at,latitude"))
        assertTrue(out.contains("\"Crack \"\"A\"\", north\""))
        assertTrue(out.contains(",22.834455,87.970336,"))
        assertTrue(out.contains(",Bridge 14,"))
        assertTrue(out.contains("\"ACME, Survey\""))
    }

    @Test
    fun laterNote_isInEveryFormat_andSeparateFromTheSignedNote() {
        val p = photo(1, note = "Pole 12").copy(laterNote = "Repaired, see ticket 9", laterNoteAtEpochMs = 1_760_000_500_000L)
        val csv = PhotoExport.csv(listOf(p), names).lines()
        assertTrue(csv[0].endsWith(",file,note_added_later,note_added_later_at"))
        assertTrue(csv[1].contains(",Pole 12,"))
        assertTrue(csv[1].endsWith(",\"Repaired, see ticket 9\"," + PhotoExport.iso(1_760_000_500_000L)))
        assertTrue(PhotoExport.kml(listOf(p), names, "t").contains("Note added after capture: Repaired, see ticket 9"))
        val props = JSONObject(PhotoExport.geoJson(listOf(p), names, "t")).getJSONArray("features").getJSONObject(0).getJSONObject("properties")
        assertEquals("Pole 12", props.getString("note"))
        assertEquals("Repaired, see ticket 9", props.getString("note_added_later"))
        assertFalse(PhotoExport.geoJson(listOf(photo(2)), names, "t").contains("note_added_later"))
    }

    @Test
    fun csv_neutralisesFormulaInjection() {
        assertEquals("'=HYPERLINK(1)", PhotoExport.csvCell("=HYPERLINK(1)"))
        assertEquals("-12.5", PhotoExport.csvCell("-12.5"))
    }

    @Test
    fun kml_escapesXml_andUsesLonLatOrder() {
        val out = PhotoExport.kml(listOf(photo(1, note = "<b>&</b>")), names, "Bridge & road")
        assertTrue(out.contains("<name>Bridge &amp; road</name>"))
        assertTrue(out.contains("<name>&lt;b&gt;&amp;&lt;/b&gt;</name>"))
        assertTrue(out.contains("<coordinates>87.970336,22.834455,20.0</coordinates>"))
        assertFalse(out.contains("<b>"))
    }

    @Test
    fun geoJson_isValidFeatureCollection() {
        val json = JSONObject(PhotoExport.geoJson(listOf(photo(1), photo(2, project = null)), names, "Bridge 14"))
        assertEquals("FeatureCollection", json.getString("type"))
        val features = json.getJSONArray("features")
        assertEquals(2, features.length())
        val first = features.getJSONObject(0)
        val coords = first.getJSONObject("geometry").getJSONArray("coordinates")
        assertEquals(87.970336, coords.getDouble(0), 1e-9)
        assertEquals(22.834455, coords.getDouble(1), 1e-9)
        assertEquals("Bridge 14", first.getJSONObject("properties").getString("project"))
        assertFalse(features.getJSONObject(1).getJSONObject("properties").has("project"))
    }

    @Test
    fun `export names say what is inside`() {
        val noon = java.time.LocalDate.of(2026, 3, 1).atTime(12, 0).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
        val day = 24 * 3600_000L
        assertEquals("Bridge_14_A_photo-report_2026-03-01_to_2026-03-03_2-photos", ExportFiles.describe("Bridge 14/A", "photo-report", listOf(noon + 2 * day, noon)))
        assertEquals("All_photos_locations_2026-03-01_1-photo", ExportFiles.describe("All photos", "locations", listOf(noon)))
        val long = ExportFiles.safeName(ExportFiles.describe("\u0995".repeat(200), "photo-report", listOf(noon, noon + day)))
        assertTrue(long, long.endsWith("_2-photos") && long.toByteArray().size < 230)
    }
}
