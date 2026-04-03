package com.parentalcontrol.data.model

import java.io.Serializable
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Request body for POST /api/location/report.
 *
 * Backend-required fields (from location.ts):
 *   latitude   – decimal degrees
 *   longitude  – decimal degrees
 *   accuracy   – metres (optional but sent)
 *   recordedAt – "YYYY-MM-DD HH:mm:ss" (optional, server fills current time if absent)
 *
 * Note: deviceId is authenticated via the Authorization header, NOT in the body.
 */
data class LocationRequest(
    val latitude: Double,
    val longitude: Double,
    val accuracy: Float,
    val recordedAt: String
) : Serializable {

    companion object {
        private val DATE_FORMAT = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)

        fun fromCoordinates(lat: Double, lng: Double, accuracy: Float) = LocationRequest(
            latitude = lat,
            longitude = lng,
            accuracy = accuracy,
            recordedAt = DATE_FORMAT.format(Date())
        )
    }
}
