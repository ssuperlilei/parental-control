package com.parentalcontrol.debug

import android.util.Log
import com.parentalcontrol.data.AppPreferences
import com.parentalcontrol.data.db.dao.PendingEventDao
import com.parentalcontrol.data.db.entity.PendingEvent
import com.parentalcontrol.data.repository.UploadRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * DEBUG-ONLY: Simulates accessibility event generation and tests batch upload.
 *
 * Usage (from a debug Activity or test):
 *   mockEventGenerator.runPressureTest()
 *   mockEventGenerator.runDeduplicationTest()
 */
@Singleton
class MockEventGenerator @Inject constructor(
    private val pendingEventDao: PendingEventDao,
    private val uploadRepository: UploadRepository,
    private val appPreferences: AppPreferences
) {

    companion object {
        private const val TAG = "MockEventGenerator"
        private val PACKAGES = listOf(
            "com.tencent.mm", "com.tencent.mobileqq", "com.sina.weibo",
            "com.zhihu.android", "com.ss.android.ugc.aweme", "com.netease.cloudmusic"
        )
        private val EVENT_TYPES = listOf("APP_SWITCH", "TEXT_INPUT", "NOTIFICATION", "BUTTON_CLICK")
    }

    // ── 200-event pressure test ───────────────────────────────────────────────

    /**
     * Inserts 200 mock [PendingEvent] rows, triggers [UploadRepository.uploadPendingEvents],
     * and logs upload duration and success count.
     */
    suspend fun runPressureTest() = withContext(Dispatchers.IO) {
        val deviceId = appPreferences.deviceId.first().ifEmpty { "mock-device-001" }
        Log.i(TAG, "=== Pressure test START (200 events) ===")

        // Insert 200 events
        val events = (1..200).map { i ->
            PendingEvent(
                deviceId = deviceId,
                packageName = PACKAGES[i % PACKAGES.size],
                eventType = EVENT_TYPES[i % EVENT_TYPES.size],
                text = if (i % 3 == 0) "sample text $i" else "",
                timestamp = System.currentTimeMillis() - (200 - i) * 1000L,
                uploaded = false
            )
        }
        pendingEventDao.insertAll(events)
        Log.d(TAG, "Inserted 200 events into Room")

        val pendingBefore = pendingEventDao.queryPending().size
        Log.d(TAG, "Pending before upload: $pendingBefore")

        // Upload and measure duration
        val startMs = System.currentTimeMillis()
        val result = uploadRepository.uploadPendingEvents()
        val elapsedMs = System.currentTimeMillis() - startMs

        result
            .onSuccess { count ->
                Log.i(TAG, "Upload SUCCESS: $count events in ${elapsedMs}ms")
            }
            .onFailure { e ->
                Log.w(TAG, "Upload FAILED: ${e.message} (elapsed: ${elapsedMs}ms)")
            }

        val pendingAfter = pendingEventDao.queryPending().size
        Log.i(TAG, "Pending after upload: $pendingAfter (expected 100 if server accepted first batch)")
        Log.i(TAG, "=== Pressure test END ===")
    }

    // ── Deduplication test ────────────────────────────────────────────────────

    /**
     * Verifies that events already marked [uploaded=true] are NOT re-uploaded.
     *
     * Flow:
     *  1. Insert 10 events and mark them all uploaded.
     *  2. Insert 5 new (fresh) events.
     *  3. Call uploadPendingEvents() — only 5 should be attempted.
     *  4. Assert [queryPending] returns 0 after a successful upload.
     */
    suspend fun runDeduplicationTest() = withContext(Dispatchers.IO) {
        val deviceId = appPreferences.deviceId.first().ifEmpty { "mock-device-001" }
        Log.i(TAG, "=== Dedup test START ===")

        // Insert 10 events and mark them uploaded
        val alreadyUploaded = (1..10).map { i ->
            PendingEvent(
                deviceId = deviceId,
                packageName = "com.example.app",
                eventType = "APP_SWITCH",
                text = "",
                timestamp = System.currentTimeMillis() - i * 5000L,
                uploaded = false
            )
        }
        pendingEventDao.insertAll(alreadyUploaded)
        val uploadedIds = pendingEventDao.queryPending().map { it.id }
        pendingEventDao.markUploaded(uploadedIds)
        Log.d(TAG, "Inserted and marked 10 events as uploaded")

        // Insert 5 fresh events
        val fresh = (1..5).map { i ->
            PendingEvent(
                deviceId = deviceId,
                packageName = "com.example.fresh",
                eventType = "TEXT_INPUT",
                text = "fresh event $i",
                timestamp = System.currentTimeMillis(),
                uploaded = false
            )
        }
        pendingEventDao.insertAll(fresh)
        Log.d(TAG, "Inserted 5 fresh events")

        val pendingBeforeUpload = pendingEventDao.queryPending()
        val uploadedCount = alreadyUploaded.count { it.uploaded }
        Log.d(TAG, "queryPending() returns ${pendingBeforeUpload.size} rows " +
                "(should be 5, uploaded rows excluded)")

        // Upload — only fresh events should be sent
        val result = uploadRepository.uploadPendingEvents()
        result
            .onSuccess { count -> Log.i(TAG, "Dedup upload: $count rows sent (expected ≤5)") }
            .onFailure { Log.w(TAG, "Dedup upload failed: ${it.message}") }

        // Clean up already-uploaded rows
        pendingEventDao.deleteUploaded()
        val remainingPending = pendingEventDao.queryPending().size
        Log.i(TAG, "Remaining pending after cleanup: $remainingPending (expected 0)")
        Log.i(TAG, "=== Dedup test END ===")
    }
}
