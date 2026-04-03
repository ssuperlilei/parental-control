package com.parentalcontrol.data.api

import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Path

data class RulesResponse(
    val blocklist: List<String>
)

interface RulesApiService {

    @GET("api/rules/{deviceId}")
    suspend fun getRules(@Path("deviceId") deviceId: String): Response<RulesResponse>
}
