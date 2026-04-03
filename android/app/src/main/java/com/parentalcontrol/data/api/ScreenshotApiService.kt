package com.parentalcontrol.data.api

import okhttp3.MultipartBody
import retrofit2.Response
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.Part

interface ScreenshotApiService {

    @Multipart
    @POST("api/screenshots/upload")
    suspend fun uploadScreenshot(
        @Part file: MultipartBody.Part,
        @Part("deviceId") deviceId: okhttp3.RequestBody,
        @Part("timestamp") timestamp: okhttp3.RequestBody
    ): Response<Unit>
}
