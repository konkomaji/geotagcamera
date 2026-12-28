package com.geotagcamera.geotagginglocationonphoto.profile

import com.geotagcamera.geotagginglocationonphoto.i18n.trKey
import com.geotagcamera.geotagginglocationonphoto.stamp.StampFields

/**
 * Who the app is set up for. One design system serves both. The profile
 * changes defaults and how much Settings shows, never the look or the proof.
 * Anything Professional has can still be switched on from Field's settings.
 */
enum class UserProfile(val title: String, val summary: String) {
    FIELD(
        title = trKey("Field"),
        summary = trKey("Daily work, classes and travel. Place, address and time on every photo.")
    ),
    PROFESSIONAL(
        title = trKey("Professional"),
        summary = trKey("Surveys and inspections. Adds altitude and direction, and asks for a signature.")
    );

    /** The stamp defaults this profile starts from. Applied once, when the profile is chosen. */
    fun applyDefaults(fields: StampFields): StampFields = when (this) {
        FIELD -> fields.copy(
            showAltitude = false,
            showBearing = true,
            showWeather = false,
            requireSignature = false
        )
        PROFESSIONAL -> fields.copy(
            showAltitude = true,
            showAccuracy = true,
            showBearing = true,
            requireSignature = true,
            showSignatureField = true
        )
    }

    /** Professional sees every setting at once; Field gets the essentials with the rest one tap away. */
    val showsAllSettings: Boolean get() = this == PROFESSIONAL

    companion object {
        fun fromName(name: String?): UserProfile? = entries.firstOrNull { it.name == name }
    }
}
