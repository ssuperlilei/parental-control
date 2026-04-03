package com.parentalcontrol.service

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.os.Looper
import android.util.Log
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

/**
 * Wraps [FusedLocationProviderClient] and applies a geofence filter:
 * the callback is only invoked when the device moves at least [MIN_DISTANCE_METERS]
 * OR [MIN_INTERVAL_MS] time has elapsed since the last report.
 *
 * This keeps uploads cheap — the callback fires at most once per minute even in
 * dense-polling mode, and only when there is meaningful movement.
 */
class LocationHelper @Inject constructor(
    @ApplicationContext private val context: Context
) {

    companion object {
        private const val TAG = "LocationHelper"
        private const val INTERVAL_MS = 60_000L
        private const val FASTEST_INTERVAL_MS = 30_000L
        private const val MIN_DISTANCE_METERS = 100f
        private const val MIN_INTERVAL_MS = 5 * 60 * 1000L  // 5 minutes
    }

    private val fusedClient: FusedLocationProviderClient =
        LocationServices.getFusedLocationProviderClient(context)

    private var locationCallback: LocationCallback? = null

    // Geofence state — last successfully reported position and time
    private var lastReportedLat: Double = Double.NaN
    private var lastReportedLng: Double = Double.NaN
    private var lastReportedTime: Long = 0L

    /**
     * Starts continuous location updates. [onLocation] is called only when the
     * position change meets the geofence threshold.
     *
     * Caller is responsible for holding ACCESS_FINE_LOCATION permission.
     */
    @SuppressLint("MissingPermission")
    fun startLocationUpdates(onLocation: (lat: Double, lng: Double, accuracy: Float) -> Unit) {
        stopLocationUpdates()   // prevent duplicate callbacks

        val request = LocationRequest.Builder(
            Priority.PRIORITY_BALANCED_POWER_ACCURACY,
            INTERVAL_MS
        )
            .setMinUpdateIntervalMillis(FASTEST_INTERVAL_MS)
            .build()

        locationCallback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                val loc = result.lastLocation ?: return
                if (shouldReport(loc)) {
                    Log.d(TAG, "Location update: ${loc.latitude}, ${loc.longitude}")
                    lastReportedLat = loc.latitude
                    lastReportedLng = loc.longitude
                    lastReportedTime = System.currentTimeMillis()
                    onLocation(loc.latitude, loc.longitude, loc.accuracy)
                }
            }
        }

        fusedClient.requestLocationUpdates(
            request,
            locationCallback!!,
            Looper.getMainLooper()
        ).addOnFailureListener { e ->
            Log.w(TAG, "requestLocationUpdates failed: ${e.message}")
        }

        Log.i(TAG, "Location updates started")
    }

    fun stopLocationUpdates() {
        locationCallback?.let {
            fusedClient.removeLocationUpdates(it)
            locationCallback = null
            Log.i(TAG, "Location updates stopped")
        }
    }

    // ── Geofence Gate ─────────────────────────────────────────────────────────

    private fun shouldReport(loc: Location): Boolean {
        val now = System.currentTimeMillis()

        // Always report after MIN_INTERVAL_MS regardless of distance
        if (now - lastReportedTime >= MIN_INTERVAL_MS) return true

        // Report if we have a previous fix and have moved far enough
        if (!lastReportedLat.isNaN() && !lastReportedLng.isNaN()) {
            val results = FloatArray(1)
            Location.distanceBetween(
                lastReportedLat, lastReportedLng,
                loc.latitude, loc.longitude,
                results
            )
            if (results[0] >= MIN_DISTANCE_METERS) return true
        }

        return false
    }
}
