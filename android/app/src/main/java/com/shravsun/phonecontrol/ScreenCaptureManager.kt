package com.shravsun.phonecontrol

import android.content.Context
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.Image
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Handler
import android.os.HandlerThread
import android.util.Log
import com.shravsun.phonecontrol.utils.Constants
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.ByteArrayOutputStream
import kotlin.coroutines.resume

class ScreenCaptureManager(
    private val context: Context,
    resultCode: Int,
    projectionData: android.content.Intent
) {
    private val tag = "ScreenCaptureManager"

    private val projectionManager =
        context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
    private val mediaProjection: MediaProjection =
        projectionManager.getMediaProjection(resultCode, projectionData)

    private val displayMetrics = context.resources.displayMetrics
    private val screenWidth = (displayMetrics.widthPixels * Constants.SCREEN_SCALE_FACTOR).toInt()
    private val screenHeight = (displayMetrics.heightPixels * Constants.SCREEN_SCALE_FACTOR).toInt()
    private val screenDensity = displayMetrics.densityDpi

    private val handlerThread = HandlerThread("ScreenCapture").also { it.start() }
    private val handler = Handler(handlerThread.looper)

    private val imageReader: ImageReader = ImageReader.newInstance(
        screenWidth, screenHeight, PixelFormat.RGBA_8888, 2
    )

    private var virtualDisplay: VirtualDisplay? = null
    private var isCapturing = false

    init {
        mediaProjection.registerCallback(object : MediaProjection.Callback() {
            override fun onStop() {
                Log.w(tag, "MediaProjection stopped")
                release()
            }
        }, handler)
    }

    fun startCapture() {
        if (isCapturing) return
        virtualDisplay = mediaProjection.createVirtualDisplay(
            "PhoneControlCapture",
            screenWidth,
            screenHeight,
            screenDensity,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
            imageReader.surface,
            null,
            handler
        )
        isCapturing = true
        Log.i(tag, "Screen capture started at ${screenWidth}x${screenHeight}")
    }

    /** Capture a single frame and return it as a JPEG byte array. Returns null if no frame. */
    fun captureFrame(): ByteArray? {
        if (!isCapturing) startCapture()
        var image: Image? = null
        return try {
            image = imageReader.acquireLatestImage() ?: return null
            val planes = image.planes
            val buffer = planes[0].buffer
            buffer.rewind()   // reset position before pixel copy
            val pixelStride = planes[0].pixelStride
            val rowStride = planes[0].rowStride
            val rowPadding = rowStride - pixelStride * screenWidth

            val bitmap = Bitmap.createBitmap(
                screenWidth + rowPadding / pixelStride,
                screenHeight,
                Bitmap.Config.ARGB_8888
            )
            bitmap.copyPixelsFromBuffer(buffer)

            // Crop to exact dimensions if padding exists
            val cropped = if (rowPadding > 0)
                Bitmap.createBitmap(bitmap, 0, 0, screenWidth, screenHeight)
            else bitmap

            ByteArrayOutputStream().use { out ->
                cropped.compress(Bitmap.CompressFormat.JPEG, Constants.SCREEN_JPEG_QUALITY, out)
                out.toByteArray()
            }.also {
                if (cropped !== bitmap) cropped.recycle()
                bitmap.recycle()
            }
        } catch (e: Exception) {
            Log.e(tag, "Frame capture error", e)
            null
        } finally {
            image?.close()
        }
    }

    fun release() {
        isCapturing = false
        virtualDisplay?.release()
        virtualDisplay = null
        imageReader.close()
        mediaProjection.stop()
        handlerThread.quitSafely()
        Log.i(tag, "ScreenCaptureManager released")
    }
}
