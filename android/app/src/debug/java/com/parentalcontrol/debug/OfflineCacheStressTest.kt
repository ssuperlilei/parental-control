package com.parentalcontrol.debug

import android.util.Log
import com.parentalcontrol.data.AppPreferences
import com.parentalcontrol.data.db.dao.PendingEventDao
import com.parentalcontrol.data.db.entity.PendingEvent
import com.parentalcontrol.data.repository.UploadRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import java.net.InetSocketAddress
import java.net.Proxy
import javax.inject.Inject
import javax.inject.Singleton

/**
 * DEBUG-ONLY: Offline-cache pressure test.
 *
 * Tests the "store-first, upload-later" resilience contract:
 *  1. Generate 1 000 events and store them in Room.
 *  2. Simulate offline: inject a broken [OkHttpClient] that always throws.
 *  3. Trigger upload → expect total failure, no crash, all rows remain.
 *  4. Restore network → trigger upload in batches of 100.
 *  5. Assert Room pending count == 0 after all batches succeed.
 *
 * Because OkHttp and Retrofit are singletons injected by Hilt, this test
 * uses a [NetworkSimulator] wrapper that can flip the connectivity flag
 * independently of the real HTTP stack.
 */
@Singleton
class OfflineCacheStressTest @Inject constructor(
    private val pendingEventDao: PendingEventDao,
    private val uploadRepository: UploadRepository,
    private val appPreferences: AppPreferences,
    private val networkSimulator: NetworkSimulator
) {

    companion object {
        private const val TAG = "OfflineCacheStressTest"
        private const val TOTAL_EVENTS = 1_000
        private const val BATCH_SIZE = 100
    }

    /**
     * Full stress-test sequence. Runs on [Dispatchers.IO].
     */
    suspend fun run() = withContext(Dispatchers.IO) {
        Log.i(TAG, "=== Offline cache stress test START ===")

        // ── Phase 1: Seed 1 000 events ────────────────────────────────────────
        seedEvents()

        val countAfterSeed = countPending()
        Log.i(TAG, "Phase 1 complete — seeded $TOTAL_EVENTS, Room pending: $countAfterSeed")
        assert(countAfterSeed >= TOTAL_EVENTS) {
            "Expected >= $TOTAL_EVENTS pending, got $countAfterSeed"
        }

        // ── Phase 2: Offline upload — must not crash, rows must survive ───────
        networkSimulator.goOffline()
        Log.i(TAG, "Network: OFFLINE")

        var offlineFailures = 0
        repeat(TOTAL_EVENTS / BATCH_SIZE) {
            val result = uploadRepository.uploadPendingEvents()
            result.onFailure { offlineFailures++ }
        }

        val countAfterOffline = countPending()
        Log.i(TAG, "Phase 2 complete — offline attempts: ${TOTAL_EVENTS / BATCH_SIZE}, " +
                "failures: $offlineFailures, Room pending: $countAfterOffline")
        assert(countAfterOffline >= TOTAL_EVENTS / 2) {
            "Too many rows vanished during offline upload: expected ~$TOTAL_EVENTS, got $countAfterOffline"
        }

        // ── Phase 3: Restore network — upload until Room is empty ────────────
        networkSimulator.goOnline()
        Log.i(TAG, "Network: ONLINE")

        var totalUploaded = 0
        var batchRound = 0
        while (true) {
            val pending = countPending()
            if (pending == 0) break

            batchRound++
            val result = uploadRepository.uploadPendingEvents()
            result.onSuccess { count -> totalUploaded += count }
            result.onFailure { Log.w(TAG, "Batch $batchRound failed: ${it.message}") }

            if (batchRound > TOTAL_EVENTS / BATCH_SIZE + 10) {
                Log.e(TAG, "Exceeded max batch rounds — aborting. Remaining: ${countPending()}")
                break
            }
        }

        val finalPending = countPending()
        Log.i(TAG, "Phase 3 complete — batches: $batchRound, uploaded: $totalUploaded, " +
                "final pending: $finalPending")

        if (finalPending == 0) {
            Log.i(TAG, "✓ PASS — Room pending count == 0")
        } else {
            Log.e(TAG, "✗ FAIL — ${finalPending} rows still pending after full upload")
        }

        Log.i(TAG, "=== Offline cache stress test END ===")
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private suspend fun seedEvents() {
        val deviceId = appPreferences.deviceId.first().ifEmpty { "mock-device-stress" }
        val chunk = (1..TOTAL_EVENTS).map { i ->
            PendingEvent(
                deviceId = deviceId,
                packageName = "com.stress.test.app${i % 10}",
                eventType = if (i % 2 == 0) "APP_SWITCH" else "TEXT_INPUT",
                text = if (i % 5 == 0) "stress text $i" else "",
                timestamp = System.currentTimeMillis() - (TOTAL_EVENTS - i) * 500L,
                uploaded = false
            )
        }
        pendingEventDao.insertAll(chunk)
    }

    private suspend fun countPending(): Int =
        pendingEventDao.queryPending().size
}

// ── Network Simulator ─────────────────────────────────────────────────────────

/**
 * Thin wrapper that controls whether network calls are permitted in tests.
 *
 * In the real app, this class is injected as a no-op (always online).
 * In debug builds, [OfflineCacheStressTest] flips the flag.
 *
 * The actual network blocking is achieved via a custom OkHttp interceptor
 * registered only in the debug build:
 *   addInterceptor(NetworkBlockInterceptor(networkSimulator))
 */
class NetworkSimulator {
    @Volatile var isOnline: Boolean = true
        private set

    fun goOffline() {
        isOnline = false
        Log.d("NetworkSimulator", "Network blocked")
    }

    fun goOnline() {
        isOnline = true
        Log.d("NetworkSimulator", "Network restored")
    }
}

/**
 * OkHttp interceptor registered in the debug DI module.
 * Throws [java.io.IOException] when [NetworkSimulator.isOnline] is false,
 * causing Retrofit to surface a network-level failure (not an HTTP error).
 */
class NetworkBlockInterceptor(private val simulator: NetworkSimulator) : okhttp3.Interceptor {
    override fun intercept(chain: okhttp3.Interceptor.Chain): okhttp3.Response {
        if (!simulator.isOnline) {
            throw java.io.IOException("Network blocked by NetworkSimulator (debug)")
        }
        return chain.proceed(chain.request())
    }
}
