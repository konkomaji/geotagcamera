package com.geotagcamera.geotagginglocationonphoto.stamp

import com.geotagcamera.geotagginglocationonphoto.location.AddressParts
import com.geotagcamera.geotagginglocationonphoto.location.LocationFix
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BuildStampSpecTest {
    private val fix = LocationFix(22.5726, 88.3639, 11.4, 4.6f, 135f, 0L)
    private val address = AddressParts("Kolkata, West Bengal", "BBD Bagh, Kolkata, 700001", "IN", fromCache = false)
    private val t = 1_790_000_000_000L
    private val plusCodeShape = Regex("^[23456789CFGHJMPQRVWX]{8}\\+[23456789CFGHJMPQRVWX]{2}$")

    private fun spec(fields: StampFields, weather: String? = null, signed: Boolean = false) =
        buildStampSpec(fix, address, t, fields, mapTile = null, orgLogo = null, hasSignature = signed, weatherChipText = weather)

    @Test
    fun `defaults show place, address with plus code, coordinates and time`() {
        val s = spec(StampFields())
        assertEquals("Kolkata, West Bengal", s.placeName)
        val (code, rest) = s.addressLine!!.split(", ", limit = 2)
        assertTrue(code, plusCodeShape.matches(code))
        assertEquals("BBD Bagh, Kolkata, 700001", rest)
        assertEquals("Lat 22.572600°  Long 88.363900°", s.coordinatesText)
        assertTrue(s.dateTimeText != null && s.gmtOffsetText != null)
        assertEquals("IND", s.countryCode)
        assertEquals("\uD83C\uDDEE\uD83C\uDDF3", s.countryFlag)
    }

    @Test
    fun `a flag needs a real country code`() {
        assertEquals("\uD83C\uDDEB\uD83C\uDDF7", flagEmoji("fr"))
        assertNull(flagEmoji(null))
        assertNull(flagEmoji("F"))
        assertNull(flagEmoji("ZZ"))
    }

    @Test
    fun `turning fields off removes them`() {
        val s = spec(
            StampFields(
                showAddress = false, showCoordinates = false, showTimestamp = false,
                showCountry = false, showAccuracy = false, showBrandMark = false
            )
        )
        assertNull(s.addressLine)
        assertNull(s.coordinatesText)
        assertNull(s.dateTimeText)
        assertNull(s.gmtOffsetText)
        assertNull(s.countryCode)
        assertTrue(s.chips.isEmpty())
    }

    @Test
    fun `place can be hidden while coordinates stay`() {
        val s = spec(StampFields(showPlace = false, showAddress = false))
        assertNull(s.placeName)
        assertNull(s.countryCode)
        assertNull(s.addressLine)
        assertEquals("Lat\u00A022.572600°  Long\u00A088.363900°", s.coordinatesText)
    }

    @Test
    fun `gmt offset needs the timestamp on`() {
        assertNull(spec(StampFields(showTimestamp = false, showGmtOffset = true)).gmtOffsetText)
    }

    @Test
    fun `chips follow their toggles and round sensibly`() {
        val s = spec(
            StampFields(showAltitude = true, showAccuracy = true, showBearing = true, showWeather = true),
            weather = "31°C CLEAR"
        )
        assertEquals(listOf("ALT 11 m", "±5 m", "135° SE", "31°C CLEAR"), s.chips.map { it.text })
        assertTrue(spec(StampFields(showWeather = false), weather = "31°C CLEAR").chips.none { "CLEAR" in it.text })
    }

    @Test
    fun `direction cone follows the bearing toggle`() {
        assertEquals(135f, spec(StampFields(showBearing = true)).bearingDegrees)
        assertNull(spec(StampFields(showBearing = false)).bearingDegrees)
    }

    @Test
    fun `org label only when toggled on and non-blank`() {
        assertNull(spec(StampFields(orgLabel = "   ")).orgLabel)
        assertNull(spec(StampFields(orgLabel = "ACME", showOrgLabelToggle = false)).orgLabel)
        assertEquals("ACME", spec(StampFields(orgLabel = "ACME")).orgLabel)
    }

    @Test
    fun `signed mark needs both a signature and the toggle`() {
        assertTrue(spec(StampFields(), signed = true).showSignedMark)
        assertFalse(spec(StampFields(), signed = false).showSignedMark)
        assertFalse(spec(StampFields(showSignatureField = false), signed = true).showSignedMark)
    }

    @Test
    fun `map is on by default`() {
        assertTrue(StampFields().showMap)
    }

    @Test
    fun `no address falls back to the plus code alone`() {
        val s = buildStampSpec(fix, null, t, StampFields(), null, null, false)
        assertNull(s.placeName)
        assertTrue(s.addressLine!!, plusCodeShape.matches(s.addressLine!!))
    }

    @Test
    fun `an imported photo says so whatever the settings, without the app's own mark`() {
        val s = buildStampSpec(fix, address, t, StampFields(showBrandMark = true), null, null, hasSignature = false, importedFrom = "OpenCamera")
        assertEquals("Imported from OpenCamera · not verified", s.importedLine)
        assertFalse(s.showBrandMark)
        assertFalse(s.showSignedMark)
        assertNull(spec(StampFields()).importedLine)
    }
}
