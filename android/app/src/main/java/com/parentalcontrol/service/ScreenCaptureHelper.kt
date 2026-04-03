package com.parentalcontrol.service

import android.content.Context
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.StatFs
import android.util.Log
import android.view.WindowManager
import android.view.WindowMetrics
import com.parentalcontrol.data.db.dao.PendingScreenshotDao
import com.parentalcontrol.data.db.entity.PendingScreenshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.io.FileOutputStream
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

@Singleton
class ScreenCaptureHelper @Inject constructor(
    private val pendingScreenshotDao: PendingScreenshotDao
) {

    companion object {
        private const val TAG = "ScreenCaptureHelper"
        private const val JPEG_QUALITY = 60
        private const val MAX_EDGE_PX = 1080
        private const val ACQUIRE_TIMEOUT_MS = 3_000L
        private const val VIRTUAL_DISPLAY_NAME = "ParentalCapture"
        private const val SCREENSHOT_DIR = "screenshots"

        // FIX-4: Refuse to capture if available storage drops below this threshold
        private const val MIN_FREE_STORAGE_BYTES = 50L * 1024 * 1024   // 50 MB
    }

    suspend fun captureScreen(
        projection: MediaProjection,
        context: Context,
        deviceId: String
    ): File? = withContext(Dispatchers.IO) {

        // FIX-4: Storage guard
        if (!hasEnoughStorage(context)) {
            Log.w(TAG, "captureScreen aborted — storage < ${MIN_FREE_STORAGE_BYTES / (1024 * 1024)} MB")
            return@withContext null
        }

        // FIX-1: Use WindowMetrics on API 30+; fall back to getRealMetrics for API 26-29
        val (screenWidth, screenHeight, density) = getDisplayDimensions(context)

        var imageReader: ImageReader? = null
        var virtualDisplay: VirtualDisplay? = null

        return@withContext try {
            imageReader = ImageReader.newInstance(screenWidth, screenHeight, PixelFormat.RGBA_8888, 2)
            virtualDisplay = projection.createVirtualDisplay(
                VIRTUAL_DISPLAY_NAME,
                screenWidth, screenHeight, density,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                imageReader.surface, null, null
            )

            // FIX-2: Event-driven acquisition instead of busy-poll
            val bitmap = acquireImageAsBitmap(imageReader, screenWidth, screenHeight)
                ?: return@withContext null

            val scaled = scaleBitmap(bitmap, screenWidth, screenHeight)
            bitmap.recycle()

            val file = saveJpeg(scaled, context)
            scaled.recycle()

            if (file != null) {
                pendingScreenshotDao.insert(
                    PendingScreenshot(
                        deviceId = deviceId,
                        filePath = file.absolutePath,
                        timestamp = System.currentTimeMillis()
                    )
                )
                Log.d(TAG, "Screenshot saved: ${file.name}")
            }
            file
        } catch (e: Exception) {
            Log.e(TAG, "captureScreen failed: ${e.message}")
            null
        } finally {
            // Always release hardware resources — runs even on coroutine cancellation
            virtualDisplay?.release()
            imageReader?.close()
        }
    }

    // ── FIX-2: Event-driven image acquisition ─────────────────────────────────
    //
    // Previous implementation busy-polled every 100 ms for up to 3 s.
    // Now we register a one-shot OnImageAvailableListener on a dedicated
    // HandlerThread so the CPU sleeps until the frame arrives.

    private suspend fun acquireImageAsBitmap(
        imageReader: ImageReader,
        width: Int,
        height: Int
    ): Bitmap? = withTimeoutOrNull(ACQUIRE_TIMEOUT_MS) {
        suspendCancellableCoroutine { cont ->
            val handlerThread = HandlerThread("ScreenCapture-Reader").apply { start() }
            val handler = Handler(handlerThread.looper)

            imageReader.setOnImageAvailableListener({ reader ->
                // Remove listener immediately — we only want the first frame
                reader.setOnImageAvailableListener(null, null)

                val image = reader.acquireLatestImage()
                val bitmap = if (image != null) {
                    try {
                        val planes = image.planes
                        val buffer = planes[0].buffer
                        val pixelStride = planes[0].pixelStride
                        val rowStride = planes[0].rowStride
                        val rowPadding = rowStride - pixelStride * width

                        val raw = Bitmap.createBitmap(
                            width + rowPadding / pixelStride, height, Bitmap.Config.ARGB_8888
                        )
                        raw.copyPixelsFromBuffer(buffer)
                        val cropped = Bitmap.createBitmap(raw, 0, 0, width, height)
                        raw.recycle()
                        cropped
                    } catch (e: Exception) {
                        Log.w(TAG, "Image decode error: ${e.message}")
                        null
                    } finally {
                        image.close()
                    }
                } else null

                handlerThread.quitSafely()
                if (cont.isActive) cont.resume(bitmap)
            }, handler)

            cont.invokeOnCancellation {
                imageReader.setOnImageAvailableListener(null, null)
                handlerThread.quitSafely()
            }
        }
    }

    // ── FIX-1: Display dimensions ────────────────────────────────────────────

    private data class DisplayDimensions(val width: Int, val height: Int, val dpi: Int)

    @Suppress("DEPRECATION")
    private fun getDisplayDimensions(context: Context): DisplayDimensions {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val wm = context.getSystemService(WindowManager::class.java)
            val metrics: WindowMetrics = wm.currentWindowMetrics
            val bounds = metrics.bounds
            val dpi = context.resources.displayMetrics.densityDpi
            DisplayDimensions(bounds.width(), bounds.height(), dpi)
        } else {
            val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
            val metrics = android.util.DisplayMetrics()
            wm.defaultDisplay.getRealMetrics(metrics)
            DisplayDimensions(metrics.widthPixels, metrics.heightPixels, metrics.densityDpi)
        }
    }

    // ── FIX-4: Storage guard ─────────────────────────────────────────────────

    private fun hasEnoughStorage(context: Context): Boolean {
        return try {
            val stat = StatFs(context.filesDir.absolutePath)
            val freeBytes = stat.availableBlocksLong * stat.blockSizeLong
            freeBytes >= MIN_FREE_STORAGE_BYTES
        } catch (e: Exception) {
            Log.w(TAG, "Storage check failed: ${e.message}")
            true  // conservative: allow capture if check fails
        }
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private fun scaleBitmap(source: Bitmap, width: Int, height: Int): Bitmap {
        val maxEdge = maxOf(width, height)
        if (maxEdge <= MAX_EDGE_PX) return source
        val scale = MAX_EDGE_PX.toFloat() / maxEdge
        return Bitmap.createScaledBitmap(
            source, (width * scale).toInt(), (height * scale).toInt(), true
        )
    }

    private fun saveJpeg(bitmap: Bitmap, context: Context): File? {
        return try {
            val dir = File(context.filesDir, SCREENSHOT_DIR).also { it.mkdirs() }
            val file = File(dir, "${System.currentTimeMillis()}.jpg")
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)
            }
            file
        } catch (e: Exception) {
            Log.e(TAG, "saveJpeg failed: ${e.message}")
            null
        }
    }
}
