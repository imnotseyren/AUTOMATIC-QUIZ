package com.imnotseyren.automaticquiz

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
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
    private var selected = "—"
    private var status: TextView? = null
    private var answerRow: LinearLayout? = null

    private val monitor = object : Runnable {
        override fun run() {
            val chromeIsForeground = foregroundPackage() == CHROME_PACKAGE
            if (chromeIsForeground) showOverlay() else removeOverlay()
            handler.postDelayed(this, 1200L)
        }
    }

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        createNotificationChannel()
        startForeground(NOTIFICATION_ID, buildNotification())
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        handler.removeCallbacks(monitor)
        handler.post(monitor)
        return START_STICKY
    }

    override fun onDestroy() {
        handler.removeCallbacks(monitor)
        removeOverlay()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun foregroundPackage(): String? {
        val manager = getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val end = System.currentTimeMillis()
        val events = manager.queryEvents(end - 15_000L, end)
        val event = UsageEvents.Event()
        var latestPackage: String? = null
        var latestTime = 0L
        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            if ((event.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND ||
                 (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
                  event.eventType == UsageEvents.Event.ACTIVITY_RESUMED)) &&
                event.timeStamp >= latestTime
            ) {
                latestTime = event.timeStamp
                latestPackage = event.packageName
            }
        }
        return latestPackage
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
            text = "START"
            setOnClickListener {
                active = !active
                text = if (active) "STOP" else "START"
                answerRow?.visibility = if (active) View.VISIBLE else View.GONE
                status?.text = if (active) "Ready for a practice question" else "Assistant paused"
            }
        }
        root.addView(start)

        status = TextView(this).apply {
            text = "Assistant paused"
            textSize = 10f
            setTextColor(0xFFFFFFFF.toInt())
            setPadding(6, 6, 6, 6)
        }
        root.addView(status)

        answerRow = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
        }
        val choices = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }
        listOf("A", "B", "C", "D").forEach { letter ->
            choices.addView(Button(this).apply {
                text = letter
                minWidth = 42
                setOnClickListener {
                    selected = letter
                    status?.text = "Selected $letter"
                }
            }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        }
        answerRow?.addView(choices)
        answerRow?.addView(Button(this).apply {
            text = "NEXT"
            setOnClickListener {
                selected = "—"
                status?.text = "Ready for the next practice question"
            }
        })
        root.addView(answerRow)

        dragHandle.setOnTouchListener(object : View.OnTouchListener {
            private var startX = 0
            private var startY = 0
            private var initialX = 0
            private var initialY = 0
            override fun onTouch(view: View, event: MotionEvent): Boolean {
                val params = overlay?.layoutParams as? WindowManager.LayoutParams ?: return false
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
                        windowManager?.updateViewLayout(overlay, params)
                        return true
                    }
                }
                return true
            }
        })

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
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
        active = false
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
        private const val CHANNEL_ID = "automatic_quiz_overlay"
        private const val NOTIFICATION_ID = 4101
    }
}
