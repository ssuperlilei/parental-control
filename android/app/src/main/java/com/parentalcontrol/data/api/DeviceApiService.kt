package com.parentalcontrol.data.api

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.POST

interface DeviceApiService {

    @POST("api/devices/register")
    suspend fun registerDevice(@Body body: Map<String, String>): Response<Map<String, String>>
}
