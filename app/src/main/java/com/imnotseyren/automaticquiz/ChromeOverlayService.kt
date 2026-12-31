package com.imnotseyren.automaticquiz

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.BroadcastReceiver
import android.content.Intent
import android.content.IntentFilter
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

class ChromeOverlayService : Service() {
    private val handler = Handler(Looper.getMainLooper())
    private var windowManager: WindowManager? = null
    private var overlay: LinearLayout? = null
    private var active = false
    private var captureInProgress = false
    private var lastStatusMessage = "Assistant paused"
    private var status: TextView? = null
    private var answerRow: LinearLayout? = null

    private val monitor = object : Runnable {
        override fun run() {
            if (!captureInProgress) {
                if (isChromeForeground()) showOverlay() else removeOverlay()
            }
            handler.postDelayed(this, 1200L)
        }
    }

    private val captureReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == ACTION_CAPTURE_VISIBILITY) {
                val hideForScreenshot = intent.getBooleanExtra(EXTRA_CAPTURE_HIDDEN, false)
                if (hideForScreenshot) {
                    captureInProgress = true
                    overlay?.visibility = View.GONE
                } else {
                    // The frame is captured, but OCR/Gemini are still running. Keep the
                    // request busy until ACTION_RESULT arrives to prevent overlapping sessions.
                    lastStatusMessage = "Reading the captured question…"
                    status?.text = lastStatusMessage
                    if (isChromeForeground()) {
                        if (overlay == null) showOverlay() else overlay?.visibility = View.VISIBLE
                    }
                }
                return
            }
            val message = intent?.getStringExtra(ScreenCaptureService.EXTRA_MESSAGE) ?: return
            lastStatusMessage = message
            status?.text = message
            captureInProgress = false
            if (isChromeForeground()) {
                if (overlay == null) showOverlay() else overlay?.visibility = View.VISIBLE
            } else {
                removeOverlay()
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        val filter = IntentFilter(ScreenCaptureService.ACTION_RESULT).apply {
            addAction(ACTION_CAPTURE_VISIBILITY)
        }
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(captureReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("DEPRECATION")
            registerReceiver(captureReceiver, filter)
        }
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        try {
            createNotificationChannel()
            startForeground(NOTIFICATION_ID, buildNotification())
        } catch (error: Exception) {
            Toast.makeText(
                this,
                "Could not start the floating controls: " + (error.message ?: error.javaClass.simpleName),
                Toast.LENGTH_LONG
            ).show()
            stopSelf()
            return
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        handler.removeCallbacks(monitor)
        handler.post(monitor)
        return START_STICKY
    }

    override fun onDestroy() {
        handler.removeCallbacks(monitor)
        removeOverlay()
        try { unregisterReceiver(captureReceiver) } catch (_: Exception) { }
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun requestCapturePermission() {
        if (captureInProgress) {
            lastStatusMessage = "The current question is still processing. Please wait."
            status?.text = lastStatusMessage
            return
        }
        captureInProgress = true
        sendBroadcast(
            Intent(ACTION_CAPTURE_VISIBILITY)
                .setPackage(packageName)
                .putExtra(EXTRA_CAPTURE_HIDDEN, true)
        )
        try {
            startActivity(
                Intent(this, CapturePermissionActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        } catch (_: Exception) {
            captureInProgress = false
            lastStatusMessage = "Could not open screen-capture permission. Open the app and try again."
            sendBroadcast(
                Intent(ScreenCaptureService.ACTION_RESULT)
                    .setPackage(packageName)
                    .putExtra(
                        ScreenCaptureService.EXTRA_MESSAGE,
                        lastStatusMessage
                    )
            )
        }
    }

    private fun isChromeForeground(): Boolean {
        return try {
            foregroundPackage() == CHROME_PACKAGE
        } catch (error: Exception) {
            lastStatusMessage = "Usage access is unavailable. Re-enable it in app settings."
            status?.text = lastStatusMessage
            false
        }
    }

    private fun foregroundPackage(): String? {
        val manager = getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val end = System.currentTimeMillis()
        val events = manager.queryEvents(end - 24L * 60L * 60L * 1000L, end)
        val event = UsageEvents.Event()
        var foreground: String? = null

        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            val resumed = event.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND ||
                (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
                    event.eventType == UsageEvents.Event.ACTIVITY_RESUMED)
            val backgrounded = event.eventType == UsageEvents.Event.MOVE_TO_BACKGROUND ||
                (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
                    (event.eventType == UsageEvents.Event.ACTIVITY_PAUSED ||
                     event.eventType == UsageEvents.Event.ACTIVITY_STOPPED))

            if (resumed) {
                foreground = event.packageName
            } else if (backgrounded && foreground == event.packageName) {
                foreground = null
            }
        }
        return foreground
    }

    private fun showOverlay() {
        if (overlay != null) return
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(10, 10, 10, 10)
            background = rounded(0xEE211A2E.toInt(), 22)
        }

        val dragHandle = TextView(this).apply {
            text = "⋮  AUTOMATIC QUIZ"
            textSize = 11f
            setTextColor(0xFFFFFFFF.toInt())
            setPadding(8, 4, 8, 8)
        }
        root.addView(dragHandle)

        val start = Button(this).apply {
            text = if (active) "STOP" else "START"
            setOnClickListener {
                if (captureInProgress) {
                    lastStatusMessage = "The current question is still processing. Please wait."
                    status?.text = lastStatusMessage
                    return@setOnClickListener
                }
                active = !active
                text = if (active) "STOP" else "START"
                answerRow?.visibility = if (active) View.VISIBLE else View.GONE
                if (active) {
                    status?.text = "Waiting for screen-capture approval…"
                    requestCapturePermission()
                } else {
                    lastStatusMessage = "Assistant paused"
                    status?.text = lastStatusMessage
                    stopService(Intent(this@ChromeOverlayService, ScreenCaptureService::class.java))
                }
            }
        }
        root.addView(start)

        val statusView = TextView(this).apply {
            text = lastStatusMessage
            textSize = 11f
            maxLines = 8
            setTextColor(0xFFFFFFFF.toInt())
            setPadding(6, 6, 6, 6)
        }
        status = statusView
        root.addView(statusView)

        val controls = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = if (active) View.VISIBLE else View.GONE
        }
        answerRow = controls
        val choices = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        listOf("A", "B", "C", "D").forEach { letter ->
            choices.addView(Button(this).apply {
                text = letter
                minWidth = 42
                setOnClickListener { status?.text = "Selected $letter" }
            }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        }
        controls.addView(choices)
        controls.addView(Button(this).apply {
            text = "NEXT"
            setOnClickListener {
                if (captureInProgress) {
                    lastStatusMessage = "The current question is still processing. Please wait."
                    status?.text = lastStatusMessage
                } else if (active) {
                    lastStatusMessage = "Requesting permission for the next capture…"
                    status?.text = lastStatusMessage
                    requestCapturePermission()
                } else {
                    lastStatusMessage = "Tap START before capturing a question."
                    status?.text = lastStatusMessage
                }
            }
        })
        root.addView(controls)

        dragHandle.setOnTouchListener(object : View.OnTouchListener {
            private var startX = 0
            private var startY = 0
            private var initialX = 0
            private var initialY = 0
            override fun onTouch(view: View, event: MotionEvent): Boolean {
                val currentOverlay = overlay ?: return false
                val params = currentOverlay.layoutParams as? WindowManager.LayoutParams ?: return false
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        startX = event.rawX.toInt()
                        startY = event.rawY.toInt()
                        initialX = params.x
                        initialY = params.y
                        return true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        params.x = initialX - (event.rawX.toInt() - startX)
                        params.y = initialY + (event.rawY.toInt() - startY)
                        windowManager?.updateViewLayout(currentOverlay, params)
                        return true
                    }
                }
                return true
            }
        })

        val params = WindowManager.LayoutParams(
            (260 * resources.displayMetrics.density).toInt(),
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.END or Gravity.CENTER_VERTICAL
            x = 12
            y = 0
        }
        try {
            windowManager?.addView(root, params)
            overlay = root
        } catch (_: Exception) {
            Toast.makeText(this, "Overlay permission is required.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun removeOverlay() {
        overlay?.let { view ->
            try { windowManager?.removeView(view) } catch (_: Exception) { }
        }
        overlay = null
        answerRow = null
        status = null
        // Preserve state while Android's screen-capture consent activity is foregrounded.
    }

    private fun rounded(color: Int, radius: Int) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = radius.toFloat()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID, "Chrome practice overlay", NotificationManager.IMPORTANCE_LOW
            )
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val openApp = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL_ID)
                .setContentTitle("Automatic Quiz is running")
                .setContentText("The overlay appears only while Chrome is in the foreground.")
                .setSmallIcon(android.R.drawable.ic_menu_view)
                .setContentIntent(openApp)
                .setOngoing(true)
                .build()
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
                .setContentTitle("Automatic Quiz is running")
                .setContentText("Chrome-only overlay")
                .setSmallIcon(android.R.drawable.ic_menu_view)
                .setContentIntent(openApp)
                .setOngoing(true)
                .build()
        }
    }

    companion object {
        const val CHROME_PACKAGE = "com.android.chrome"
        const val ACTION_CAPTURE_VISIBILITY = "com.imnotseyren.automaticquiz.CAPTURE_VISIBILITY"
        const val EXTRA_CAPTURE_HIDDEN = "capture_hidden"
        private const val CHANNEL_ID = "automatic_quiz_overlay"
        private const val NOTIFICATION_ID = 4101
    }
}
