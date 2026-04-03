package com.parentalcontrol.data.api

import com.parentalcontrol.data.model.ApiResponse
import com.parentalcontrol.data.model.BindDeviceRequest
import com.parentalcontrol.data.model.BrowseHistoryItem
import com.parentalcontrol.data.model.DeviceInfo
import com.parentalcontrol.data.model.EventItem
import com.parentalcontrol.data.model.LocationRequest
import com.parentalcontrol.data.model.RuleItem
import com.parentalcontrol.data.model.UploadResult
import okhttp3.MultipartBody
import okhttp3.RequestBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.Part
import retrofit2.http.Path

/**
 * Unified Retrofit interface — all paths and field names verified against backend routes.
 *
 * Authentication for device endpoints:
 *   Authorization: Device <deviceToken>
 * injected by [DeviceAuthInterceptor].
 */
interface ParentalControlApi {

    /**
     * POST /api/devices/bind
     * Binds this device to a parent account.
     * No auth header required (token is in the body as [BindDeviceRequest.deviceToken]).
     */
    @POST("api/devices/bind")
    suspend fun bindDevice(
        @Body req: BindDeviceRequest
    ): Response<ApiResponse<DeviceInfo>>

    /**
     * POST /api/devices/heartbeat
     * Marks the device online and updates last_seen_at (via [authenticateDevice]).
     */
    @POST("api/devices/heartbeat")
    suspend fun sendHeartbeat(): Response<ApiResponse<String?>>

    /**
     * POST /api/events/batch
     * Body is a **flat JSON array** of [EventItem] — NOT wrapped in an object.
     * Backend validates Array.isArray(body).
     */
    @POST("api/events/batch")
    suspend fun uploadEvents(
        @Body events: List<EventItem>
    ): Response<ApiResponse<UploadResult>>

    /**
     * POST /api/browse-history/batch — flat array of [BrowseHistoryItem].
     */
    @POST("api/browse-history/batch")
    suspend fun uploadBrowseHistory(
        @Body items: List<BrowseHistoryItem>
    ): Response<ApiResponse<UploadResult>>

    /**
     * POST /api/screenshots/upload
     * Multipart field name is "screenshot" (multer: upload.single('screenshot')).
     * Optional "trigger" text field: "scheduled" | "manual" | "keyword".
     */
    @Multipart
    @POST("api/screenshots/upload")
    suspend fun uploadScreenshot(
        @Part screenshot: MultipartBody.Part,
        @Part("trigger") trigger: RequestBody
    ): Response<ApiResponse<UploadResult>>

    /**
     * POST /api/location/report
     * Fields: latitude, longitude, accuracy, recordedAt.
     * deviceId is implicit in the Authorization header.
     */
    @POST("api/location/report")
    suspend fun reportLocation(
        @Body req: LocationRequest
    ): Response<ApiResponse<Unit>>

    /**
     * GET /api/rules/:deviceId
     * Returns raw [RuleItem] list; caller transforms to domain/app blocklists.
     * Requires JWT auth (parent token), not device auth.
     */
    @GET("api/rules/{deviceId}")
    suspend fun getRules(
        @Path("deviceId") deviceId: Int
    ): Response<ApiResponse<List<RuleItem>>>
}
