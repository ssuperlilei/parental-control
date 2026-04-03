package com.parentalcontrol.data.model

import android.os.Build
import java.io.Serializable

/**
 * Request body for POST /api/devices/bind.
 *
 * Backend-required fields (from devices.ts):
 *   userId      – parent's account ID (obtained from QR-code scan or pairing flow)
 *   deviceName  – human-readable label (brand + model)
 *   deviceModel – Build.MODEL
 *   androidVersion – Build.VERSION.RELEASE
 *   deviceToken – unique secret; persisted as [AppPreferences.deviceSecret]
 */
data class BindDeviceRequest(
    val userId: Int,
    val deviceName: String,
    val deviceModel: String,
    val androidVersion: String,
    val deviceToken: String
) : Serializable {

    companion object {
        fun fromBuild(userId: Int, deviceToken: String) = BindDeviceRequest(
            userId = userId,
            deviceName = "${Build.BRAND} ${Build.MODEL}",
            deviceModel = Build.MODEL,
            androidVersion = Build.VERSION.RELEASE,
            deviceToken = deviceToken
        )
    }
}

/**
 * Data returned by /api/devices/bind on success.
 * Backend response: { "data": { "deviceId": <number> } }
 */
data class DeviceInfo(
    val deviceId: Int
) : Serializable
