package com.parentalcontrol.data.repository

import android.util.Log
import com.google.gson.Gson
import com.parentalcontrol.data.AppPreferences
import com.parentalcontrol.data.api.ParentalControlApi
import com.parentalcontrol.data.db.dao.PendingBrowseHistoryDao
import com.parentalcontrol.data.db.dao.PendingEventDao
import com.parentalcontrol.data.db.dao.PendingScreenshotDao
import com.parentalcontrol.data.model.BindDeviceRequest
import com.parentalcontrol.data.model.BrowseHistoryItem
import com.parentalcontrol.data.model.DeviceInfo
import com.parentalcontrol.data.model.EventItem
import com.parentalcontrol.data.model.LocationRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import retrofit2.Response
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class UploadRepository @Inject constructor(
    private val api: ParentalControlApi,
    private val pendingEventDao: PendingEventDao,
    private val pendingBrowseHistoryDao: PendingBrowseHistoryDao,
    private val pendingScreenshotDao: PendingScreenshotDao,
    private val appPreferences: AppPreferences,
    private val gson: Gson
) {

    companion object {
        private const val TAG = "UploadRepository"
        private const val ERROR_BODY_SNIPPET_MAX = 280
        private val MEDIA_TYPE_TEXT = "text/plain".toMediaType()
        private val MEDIA_TYPE_JPEG = "image/jpeg".toMediaType()
    }

    private data class JsonMessage(val message: String? = null)

    /** Prefer JSON [message] from error body; fall back to raw snippet for logging/UI. */
    private fun describeFailedResponse(response: Response<*>): String {
        val reason = response.message().takeIf { it.isNotBlank() } ?: "error"
        val errBody = response.errorBody()?.use { it.string() }?.trim().orEmpty()
        val serverMsg = if (errBody.isNotEmpty()) {
            runCatching { gson.fromJson(errBody, JsonMessage::class.java).message }
                .getOrNull()
                ?.takeIf { it.isNotBlank() }
                ?: errBody.take(ERROR_BODY_SNIPPET_MAX)
        } else null
        return buildString {
            append("HTTP ").append(response.code()).append(": ").append(reason)
            if (!serverMsg.isNullOrEmpty()) append(" — ").append(serverMsg)
        }
    }

    // ── Device Binding ────────────────────────────────────────────────────────

    /**
     * Binds this device to a parent account.
     *
     * Requires [AppPreferences.deviceSecret] (the token) and [userId] (parent's
     * account ID obtained from a QR-code/pairing flow) to be set before calling.
     *
     * On success, persists [DeviceInfo.deviceId] to DataStore so subsequent
     * requests include the device identifier.
     */
    suspend fun bindDevice(userId: Int): Result<DeviceInfo> = withContext(Dispatchers.IO) {
        runCatching {
            val deviceToken = appPreferences.deviceSecret.first()
            check(deviceToken.isNotEmpty()) { "deviceToken not set — generate a UUID first" }

            val request = BindDeviceRequest.fromBuild(
                userId = userId,
                deviceToken = deviceToken
            )

            val response = api.bindDevice(request)
            if (!response.isSuccessful) {
                error("bindDevice ${describeFailedResponse(response)}")
            }

            val envelope = response.body()
                ?: error("bindDevice: empty response body")
            if (!envelope.isSuccess) {
                error(
                    envelope.message?.takeIf { it.isNotBlank() }
                        ?: "bindDevice failed (code ${envelope.code})"
                )
            }
            val deviceInfo = envelope.data
                ?: error("bindDevice: no device data in response")

            appPreferences.setDeviceId(deviceInfo.deviceId.toString())
            Log.i(TAG, "Device bound: deviceId=${deviceInfo.deviceId}")
            deviceInfo
        }.onFailure { Log.e(TAG, "bindDevice error: ${it.message}") }
    }

    /**
     * Presence ping so the backend marks the device online even when there are no
     * pending events or screenshots to upload.
     */
    suspend fun sendHeartbeat(): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val token = appPreferences.deviceSecret.first()
            check(token.isNotEmpty()) { "deviceToken not set" }

            val response = api.sendHeartbeat()
            if (!response.isSuccessful || response.body()?.isSuccess != true) {
                error(
                    "sendHeartbeat HTTP ${response.code()}: " +
                        "${response.body()?.message ?: response.message()}"
                )
            }
            Unit
        }.onFailure { Log.w(TAG, "sendHeartbeat error: ${it.message}") }
    }

    // ── Events ────────────────────────────────────────────────────────────────

    /**
     * Uploads up to 100 pending [PendingEvent] rows.
     *
     * Backend expects a **flat JSON array** of events (not wrapped in an object).
     * Fields mapped: packageName, appName, eventType (foreground/background),
     * durationSeconds (from Room; usage segments use APP_SESSION_END),
     * occurredAt (ISO-like string from timestamp).
     *
     * On success: marks rows uploaded and deletes them.
     * On failure: leaves rows for the next retry cycle.
     */
    suspend fun uploadPendingEvents(): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val pending = pendingEventDao.queryPending()
            if (pending.isEmpty()) return@runCatching 0

            val items: List<EventItem> = pending.map { entity ->
                EventItem(
                    packageName = entity.packageName,
                    appName = entity.appName,
                    eventType = EventItem.mapEventType(entity.eventType),
                    durationSeconds = entity.durationSeconds.coerceAtLeast(0),
                    occurredAt = EventItem.formatTimestamp(entity.timestamp)
                )
            }

            val response = api.uploadEvents(items)
            if (!response.isSuccessful || response.body()?.isSuccess != true) {
                error("uploadEvents HTTP ${response.code()}: ${response.body()?.message ?: response.message()}")
            }

            pendingEventDao.markUploaded(pending.map { it.id })
            pendingEventDao.deleteUploaded()
            Log.d(TAG, "Events uploaded: ${pending.size}")
            pending.size
        }.onFailure { Log.w(TAG, "uploadPendingEvents error: ${it.message}") }
    }

    // ── Browse history ─────────────────────────────────────────────────────────

    suspend fun uploadPendingBrowseHistory(): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val pending = pendingBrowseHistoryDao.queryPending()
            if (pending.isEmpty()) return@runCatching 0

            val items = pending.map { row ->
                BrowseHistoryItem.fromLocal(
                    url = row.url,
                    title = row.title,
                    packageName = row.packageName,
                    timestampMs = row.timestamp
                )
            }

            val response = api.uploadBrowseHistory(items)
            if (!response.isSuccessful || response.body()?.isSuccess != true) {
                error(
                    "uploadBrowseHistory HTTP ${response.code()}: " +
                        "${response.body()?.message ?: response.message()}"
                )
            }

            pendingBrowseHistoryDao.markUploaded(pending.map { it.id })
            pendingBrowseHistoryDao.deleteUploaded()
            Log.d(TAG, "Browse history uploaded: ${pending.size}")
            pending.size
        }.onFailure { Log.w(TAG, "uploadPendingBrowseHistory error: ${it.message}") }
    }

    // ── Screenshots ───────────────────────────────────────────────────────────

    /**
     * Uploads each pending screenshot individually.
     * Multipart field name is "screenshot" (matches multer: upload.single('screenshot')).
     * Optional trigger field defaults to "scheduled".
     */
    suspend fun uploadPendingScreenshots(): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val pending = pendingScreenshotDao.queryPending()
            if (pending.isEmpty()) return@runCatching 0

            var uploadedCount = 0

            for (record in pending) {
                val file = File(record.filePath)
                if (!file.exists()) {
                    pendingScreenshotDao.markUploaded(listOf(record.id))
                    continue
                }

                runCatching {
                    val screenshotPart = MultipartBody.Part.createFormData(
                        "screenshot", file.name, file.asRequestBody(MEDIA_TYPE_JPEG)
                    )
                    val triggerPart = "scheduled".toRequestBody(MEDIA_TYPE_TEXT)

                    val response = api.uploadScreenshot(screenshotPart, triggerPart)
                    if (!response.isSuccessful || response.body()?.isSuccess != true) {
                        error("HTTP ${response.code()}: ${response.body()?.message ?: response.message()}")
                    }

                    pendingScreenshotDao.markUploaded(listOf(record.id))
                    file.delete()
                    uploadedCount++
                }.onFailure { Log.w(TAG, "Screenshot ${file.name} upload failed: ${it.message}") }
            }

            pendingScreenshotDao.deleteUploaded()
            Log.d(TAG, "Screenshots uploaded: $uploadedCount / ${pending.size}")
            uploadedCount
        }.onFailure { Log.w(TAG, "uploadPendingScreenshots error: ${it.message}") }
    }

    // ── Location ──────────────────────────────────────────────────────────────

    /**
     * Reports location directly (fire-and-forget — not buffered in Room).
     * Field names match backend: latitude, longitude, accuracy, recordedAt.
     */
    suspend fun uploadLocation(
        lat: Double,
        lng: Double,
        accuracy: Float
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val request = LocationRequest.fromCoordinates(lat, lng, accuracy)

            val response = api.reportLocation(request)
            if (!response.isSuccessful || response.body()?.isSuccess != true) {
                error("reportLocation HTTP ${response.code()}: ${response.body()?.message ?: response.message()}")
            }
            Log.d(TAG, "Location reported: $lat, $lng")
            Unit
        }.onFailure { Log.w(TAG, "uploadLocation error: ${it.message}") }
    }

    // ── Rules / Blocklist ─────────────────────────────────────────────────────

    /**
     * Fetches the latest rule set and extracts domain blocklist into DataStore.
     *
     * Backend returns raw [RuleItem] objects; we filter ruleType == "domain"
     * and persist their [target] values as a JSON array in DataStore ([AppPreferences.blocklist]).
     */
    suspend fun refreshBlockRules(): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val deviceIdStr = appPreferences.deviceId.first()
            check(deviceIdStr.isNotEmpty()) { "deviceId not set" }
            val deviceId = deviceIdStr.toInt()

            val response = api.getRules(deviceId)
            if (!response.isSuccessful) {
                error("getRules HTTP ${response.code()}: ${response.message()}")
            }

            val rules = response.body()?.data
                ?: error("getRules: empty response body")

            val blockedDomains = rules
                .filter { it.ruleType == "domain" && it.isActive }
                .map { it.target.lowercase() }

            appPreferences.setBlocklist(gson.toJson(blockedDomains))
            Log.d(TAG, "Rules refreshed: ${blockedDomains.size} blocked domains from ${rules.size} total rules")
            Unit
        }.onFailure { Log.w(TAG, "refreshBlockRules error: ${it.message}") }
    }
}
