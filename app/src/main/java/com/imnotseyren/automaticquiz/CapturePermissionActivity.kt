package com.imnotseyren.automaticquiz

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat

class CapturePermissionActivity : ComponentActivity() {
    private val capturePermission = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK && result.data != null) {
            val service = Intent(this, ScreenCaptureService::class.java).apply {
                putExtra(ScreenCaptureService.EXTRA_RESULT_CODE, result.resultCode)
                putExtra(ScreenCaptureService.EXTRA_RESULT_DATA, result.data)
            }
            try {
                ContextCompat.startForegroundService(this, service)
            } catch (error: Exception) {
                sendBroadcast(
                    Intent(ChromeOverlayService.ACTION_CAPTURE_VISIBILITY)
                        .setPackage(packageName)
                        .putExtra(ChromeOverlayService.EXTRA_CAPTURE_HIDDEN, false)
                )
                sendBroadcast(
                    Intent(ScreenCaptureService.ACTION_RESULT)
                        .setPackage(packageName)
                        .putExtra(ScreenCaptureService.EXTRA_MESSAGE, "Could not start capture service: " + (error.message ?: "unknown error"))
                )
            }
        } else {
            sendBroadcast(
                Intent(ScreenCaptureService.ACTION_RESULT)
                    .setPackage(packageName)
                    .putExtra(ScreenCaptureService.EXTRA_MESSAGE, "Screen-capture permission was cancelled.")
            )
            sendBroadcast(
                Intent(ChromeOverlayService.ACTION_CAPTURE_VISIBILITY)
                    .setPackage(packageName)
                    .putExtra(ChromeOverlayService.EXTRA_CAPTURE_HIDDEN, false)
            )
        }
        finish()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val manager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        capturePermission.launch(manager.createScreenCaptureIntent())
    }
}
