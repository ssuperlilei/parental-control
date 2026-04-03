package com.parentalcontrol.di

import com.parentalcontrol.data.AppPreferences
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.Response
import javax.inject.Inject
import javax.inject.Singleton

/**
 * OkHttp interceptor that attaches the device authentication header.
 *
 * Backend [authenticateDevice] middleware expects:
 *   Authorization: Device <deviceToken>
 *
 * The token is the [AppPreferences.deviceSecret] stored after /api/devices/bind.
 *
 * runBlocking is intentional here: OkHttp interceptors are synchronous, and
 * this block only ever executes on OkHttp's own IO threads, never on Main.
 */
@Singleton
class DeviceAuthInterceptor @Inject constructor(
    private val appPreferences: AppPreferences
) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val deviceToken = runBlocking { appPreferences.deviceSecret.first() }

        val request = if (deviceToken.isNotEmpty()) {
            chain.request().newBuilder()
                .header("Authorization", "Device $deviceToken")
                .build()
        } else {
            chain.request()   // bind request — no token yet
        }

        return chain.proceed(request)
    }
}
