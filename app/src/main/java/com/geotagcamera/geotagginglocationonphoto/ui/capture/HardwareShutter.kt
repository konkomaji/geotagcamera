package com.geotagcamera.geotagginglocationonphoto.ui.capture

/**
 * Volume keys (and a hardware camera key) as a shutter, like the stock camera:
 * useful with gloves or on a tripod. The capture screen registers a handler
 * only while it is in front; MainActivity routes the keys here. When the
 * camera can't shoot (review open, a dialog up), the keys keep changing the volume.
 */
object HardwareShutter {
    /** Returns true if it took (or started) a shot, i.e. the key was used. */
    @Volatile
    var handler: (() -> Boolean)? = null
}
