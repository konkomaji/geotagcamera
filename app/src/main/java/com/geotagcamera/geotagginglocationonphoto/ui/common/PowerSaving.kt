package com.geotagcamera.geotagginglocationonphoto.ui.common

import androidx.compose.runtime.compositionLocalOf

/**
 * The battery saver works now: fades stay, movement stops, pages are dark.
 * Android's "remove animations" needs no code here: Compose already follows it.
 */
val LocalPowerSaving = compositionLocalOf { false }
