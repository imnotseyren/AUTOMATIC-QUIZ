package com.imnotseyren.automaticquiz

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.Image
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

class ScreenCaptureService : Service() {
    private var projection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var imageReader: ImageReader? = null
    private var worker: HandlerThread? = null
    @Volatile private var captureTimedOut = false
    @Volatile private var frameReceived = false
    private val captureStateLock = Any()
    private val mainHandler = Handler(mainLooper)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    private val captureTimeout = Runnable {
        val shouldTimeout = synchronized(captureStateLock) {
            if (frameReceived || captureTimedOut) {
                false
            } else {
                captureTimedOut = true
                true
            }
        }
        if (shouldTimeout) {
            sendStatus("Screen capture timed out. Keep Chrome visible and try START again.")
            releaseCaptureResources()
            stopSelf()
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // Guard every startup step: newer Android versions can reject a foreground-service
        // type or permission before MediaProjection is created.
        try {
            createNotificationChannel()
            val notification = Notification.Builder(this, CHANNEL)
                .setContentTitle("Automatic Quiz is capturing")
                .setContentText("Capturing one screen for on-device text recognition.")
                .setSmallIcon(android.R.drawable.ic_menu_camera)
                .setOngoing(true)
                .build()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION)
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }

            val resultCode = intent?.getIntExtra(EXTRA_RESULT_CODE, 0) ?: 0
            @Suppress("DEPRECATION")
            val resultData = if (Build.VERSION.SDK_INT >= 33) {
                intent?.getParcelableExtra(EXTRA_RESULT_DATA, Intent::class.java)
            } else {
                intent?.getParcelableExtra(EXTRA_RESULT_DATA)
            }
            if (resultCode == 0 || resultData == null) {
                sendStatus("Screen-capture permission data was missing. Tap START and approve again.")
                stopSelf(startId)
                return START_NOT_STICKY
            }

            val manager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            projection = manager.getMediaProjection(resultCode, resultData)
            projection?.registerCallback(object : MediaProjection.Callback() {
                override fun onStop() {
                    if (!frameReceived && !captureTimedOut) {
                        sendStatus("Screen capture was stopped before a frame was received. Try START again.")
                        releaseCaptureResources()
                        stopSelf()
                    }
                }
            }, mainHandler)
            startOneShotCapture()
        } catch (error: Exception) {
            val detail = error.message?.take(220) ?: error.javaClass.simpleName
            sendStatus("Screen capture startup failed (" + error.javaClass.simpleName + "): " + detail)
            releaseCaptureResources()
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf(startId)
        }
        return START_NOT_STICKY
    }
    private fun startOneShotCapture() {
        val metrics = resources.displayMetrics
        val width = metrics.widthPixels.coerceAtLeast(1)
        val height = metrics.heightPixels.coerceAtLeast(1)
        val density = metrics.densityDpi
        worker = HandlerThread("quiz-screen-capture").also { it.start() }
        val workerHandler = Handler(worker!!.looper)
        imageReader = ImageReader.newInstance(width, height, PixelFormat.RGBA_8888, 2)
        imageReader?.setOnImageAvailableListener({ reader ->
            val image = reader.acquireLatestImage() ?: return@setOnImageAvailableListener
            val acceptFrame = synchronized(captureStateLock) {
                if (captureTimedOut || frameReceived) {
                    false
                } else {
                    // Mark the first frame before converting it so the timeout cannot
                    // race bitmap conversion and report a false timeout.
                    frameReceived = true
                    true
                }
            }
            if (!acceptFrame) {
                image.close()
                return@setOnImageAvailableListener
            }
            val bitmap = try {
                imageToBitmap(image)
            } catch (error: Exception) {
                image.close()
                sendStatus("Could not read captured screen: " + (error.message ?: "unknown error"))
                releaseCaptureResources()
                stopSelf()
                return@setOnImageAvailableListener
            }
            image.close()
            // The screenshot is now safely in memory; restore the panel while OCR/AI runs.
            sendBroadcast(
                Intent(ChromeOverlayService.ACTION_CAPTURE_VISIBILITY)
                    .setPackage(packageName)
                    .putExtra(ChromeOverlayService.EXTRA_CAPTURE_HIDDEN, false)
            )
            mainHandler.removeCallbacks(captureTimeout)
            releaseProjectionOnly()
            reader.setOnImageAvailableListener(null, null)
            reader.close()
            imageReader = null
            worker?.quitSafely()
            worker = null
            recognize(bitmap)
        }, workerHandler)

        virtualDisplay = projection?.createVirtualDisplay(
            "AutomaticQuizCapture", width, height, density,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
            imageReader?.surface, null, workerHandler
        ) ?: throw IOException("Android did not create a virtual display.")
        mainHandler.postDelayed(captureTimeout, CAPTURE_TIMEOUT_MS)
    }

    private fun imageToBitmap(image: Image): Bitmap {
        val plane = image.planes[0]
        val buffer = plane.buffer
        val pixelStride = plane.pixelStride
        val rowStride = plane.rowStride
        val rowPadding = rowStride - pixelStride * image.width
        val paddedWidth = image.width + rowPadding / pixelStride
        val padded = Bitmap.createBitmap(paddedWidth, image.height, Bitmap.Config.ARGB_8888)
        padded.copyPixelsFromBuffer(buffer)
        // createBitmap may return the original bitmap when the crop covers the
        // entire image. Recycling padded unconditionally would then recycle the
        // very bitmap passed to ML Kit.
        if (paddedWidth == image.width) return padded
        val cropped = Bitmap.createBitmap(padded, 0, 0, image.width, image.height)
        padded.recycle()
        return cropped
    }

    private fun recognize(bitmap: Bitmap) {
        val recognizer = try {
            TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        } catch (error: Exception) {
            bitmap.recycle()
            sendStatus("Could not initialize text recognition: " + (error.message ?: error.javaClass.simpleName))
            stopSelf()
            return
        }
        try {
            recognizer.process(InputImage.fromBitmap(bitmap, 0))
                .addOnSuccessListener { result ->
                    bitmap.recycle()
                    recognizer.close()
                    val text = result.text.trim()
                    if (text.isBlank()) {
                        sendStatus("No readable text found. Try again with the question fully visible.")
                        stopSelf()
                    } else {
                        solveRecognizedText(text)
                    }
                }
                .addOnFailureListener { error ->
                    bitmap.recycle()
                    recognizer.close()
                    sendStatus("Text recognition failed: " + (error.message ?: error.javaClass.simpleName))
                    stopSelf()
                }
        } catch (error: Exception) {
            bitmap.recycle()
            recognizer.close()
            sendStatus("Could not process captured text: " + (error.message ?: error.javaClass.simpleName))
            stopSelf()
        }
    }
    private fun solveRecognizedText(ocrText: String) {
        val parsed = QuestionTextParser.parse(ocrText)
        if (parsed.second.size < 2) {
            sendStatus("Text captured, but I couldn't identify at least two A–D choices. Keep the whole question and choices visible.")
            stopSelf()
            return
        }
        val baseUrl = GeminiBackendClient.savedBaseUrl(this)
        if (baseUrl.isBlank()) {
            sendStatus("OCR succeeded. Add your deployed Gemini backend URL in app settings.")
            stopSelf()
            return
        }
        scope.launch {
            try {
                val answer = withContext(Dispatchers.IO) {
                    GeminiBackendClient.solve(baseUrl, parsed.first, parsed.second)
                }
                sendAnswer(answer)
            } catch (error: Exception) {
                sendStatus("AI request failed: " + (error.message ?: "unknown error"))
            } finally {
                stopSelf()
            }
        }
    }

    private fun sendStatus(message: String) {
        sendBroadcast(Intent(ACTION_RESULT).setPackage(packageName).putExtra(EXTRA_MESSAGE, message))
    }

    private fun sendAnswer(answer: PracticeAnswer) {
        val message = "Suggested answer: ${answer.answer} • ${answer.confidence} confidence\n${answer.explanation}"
        sendBroadcast(Intent(ACTION_RESULT).setPackage(packageName).putExtra(EXTRA_MESSAGE, message))
    }

    private fun releaseProjectionOnly() {
        virtualDisplay?.release()
        virtualDisplay = null
        projection?.stop()
        projection = null
    }

    private fun releaseCaptureResources() {
        mainHandler.removeCallbacks(captureTimeout)
        virtualDisplay?.release()
        virtualDisplay = null
        try { imageReader?.setOnImageAvailableListener(null, null) } catch (_: Exception) { }
        imageReader?.close()
        imageReader = null
        projection?.stop()
        projection = null
        worker?.quitSafely()
        worker = null
    }

    override fun onDestroy() {
        releaseCaptureResources()
        scope.cancel()
        stopForeground(STOP_FOREGROUND_REMOVE)
        super.onDestroy()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(CHANNEL, "Screen capture", NotificationManager.IMPORTANCE_LOW)
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    companion object {
        const val ACTION_RESULT = "com.imnotseyren.automaticquiz.CAPTURE_RESULT"
        const val EXTRA_MESSAGE = "message"
        const val EXTRA_RESULT_CODE = "result_code"
        const val EXTRA_RESULT_DATA = "result_data"
        private const val CHANNEL = "automatic_quiz_capture"
        private const val NOTIFICATION_ID = 4102
        private const val CAPTURE_TIMEOUT_MS = 8_000L
    }
}
