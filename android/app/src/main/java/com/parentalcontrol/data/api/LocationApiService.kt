package com.parentalcontrol.data.api

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.POST

interface LocationApiService {

    @POST("api/locations/batch")
    suspend fun uploadLocations(@Body body: Map<String, Any>): Response<Unit>
}
