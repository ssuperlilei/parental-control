package com.parentalcontrol.data.api

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.POST

interface EventApiService {

    @POST("api/events/batch")
    suspend fun uploadEvents(@Body body: Map<String, Any>): Response<Unit>
}
