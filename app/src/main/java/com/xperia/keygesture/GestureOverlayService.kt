package com.xperia.keygesture

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RectF
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Toast
import kotlin.math.abs

/**
 * Draws an iPhone-style home indicator and receives navigation gestures.
 * Camera-key handling is intentionally left out of this build.
 */
class GestureOverlayService : Service() {
    private lateinit var wm: WindowManager
    private val views = mutableListOf<View>()
    private val handler = Handler(Looper.getMainLooper())

    private var downX = 0f
    private var downY = 0f
    private var downTime = 0L
    private var zone = Zone.NONE
    private var bottomSwipeUpDetected = false
    private var recentsOpenedDuringSwipe = false

    private enum class Zone { NONE, LEFT, RIGHT, BOTTOM }

    private val holdToRecents = Runnable {
        if (zone == Zone.BOTTOM && bottomSwipeUpDetected && !recentsOpenedDuringSwipe) {
            recentsOpenedDuringSwipe = GestureAccessibilityService.instance?.recents() == true
        }
    }

    override fun onCreate() {
        super.onCreate()
        startAsForegroundService()
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        addZone(Zone.LEFT)
        addZone(Zone.RIGHT)
        addZone(Zone.BOTTOM)
    }

    private fun startAsForegroundService() {
        val channelId = "xperia_gesture_controls"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "Xperia gesture controls",
                NotificationManager.IMPORTANCE_LOW
            ).apply { description = "Keeps the gesture navigation bar available" }
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }

        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            this, 0, openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = Notification.Builder(this, channelId)
            .setSmallIcon(android.R.drawable.ic_menu_view)
            .setContentTitle("Xperia Key & Gesture")
            .setContentText("Thanh cử chỉ đang hoạt động")
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .build()
        startForeground(1001, notification)
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density + 0.5f).toInt()
    private fun dp(value: Float): Int = (value * resources.displayMetrics.density + 0.5f).toInt()

    private fun addZone(which: Zone) {
        val view = if (which == Zone.BOTTOM) GestureBarView() else View(this).apply {
            setBackgroundColor(Color.TRANSPARENT)
        }
        view.setOnTouchListener { _, event -> handleTouch(which, event, view) }

        val type = WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        val commonFlags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN

        val params = when (which) {
            Zone.LEFT -> WindowManager.LayoutParams(
                dp(18), WindowManager.LayoutParams.MATCH_PARENT,
                type, commonFlags, PixelFormat.TRANSLUCENT
            ).apply { gravity = Gravity.LEFT or Gravity.TOP }

            Zone.RIGHT -> WindowManager.LayoutParams(
                dp(18), WindowManager.LayoutParams.MATCH_PARENT,
                type, commonFlags, PixelFormat.TRANSLUCENT
            ).apply { gravity = Gravity.RIGHT or Gravity.TOP }

            // Wide touch target around the visible home-indicator pill.
            Zone.BOTTOM -> WindowManager.LayoutParams(
                dp(184), dp(56),
                type, commonFlags, PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
                y = dp(2)
            }

            else -> return
        }

        try {
            wm.addView(view, params)
            views.add(view)
        } catch (_: Exception) {
            Toast.makeText(this, "Không thể tạo vùng cử chỉ", Toast.LENGTH_SHORT).show()
        }
    }

    private fun handleTouch(which: Zone, event: MotionEvent, view: View): Boolean {
        val threshold = dp(38).toFloat()
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                handler.removeCallbacks(holdToRecents)
                zone = which
                downX = event.rawX
                downY = event.rawY
                downTime = event.eventTime
                bottomSwipeUpDetected = false
                recentsOpenedDuringSwipe = false
                view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                return true
            }

            MotionEvent.ACTION_MOVE -> {
                if (zone == Zone.BOTTOM && !bottomSwipeUpDetected) {
                    val dx = event.rawX - downX
                    val dy = event.rawY - downY
                    // Detect an upward swipe first, then require a short hold to open Recents.
                    if (dy <= -threshold && abs(dy) > abs(dx)) {
                        bottomSwipeUpDetected = true
                        handler.postDelayed(holdToRecents, 300L)
                    }
                }
                return true
            }

            MotionEvent.ACTION_UP -> {
                handler.removeCallbacks(holdToRecents)
                val dx = event.rawX - downX
                val dy = event.rawY - downY
                val service = GestureAccessibilityService.instance

                when (zone) {
                    Zone.LEFT -> {
                        if (dx > threshold && abs(dx) > abs(dy)) service?.back()
                    }
                    Zone.RIGHT -> {
                        if (dx < -threshold && abs(dx) > abs(dy)) service?.back()
                    }
                    Zone.BOTTOM -> {
                        when {
                            bottomSwipeUpDetected -> {
                                // Quick swipe up is Home. A held swipe has already opened Recents.
                                if (!recentsOpenedDuringSwipe) service?.home()
                            }
                            abs(dx) > threshold && abs(dx) > abs(dy) -> {
                                val direction = if (dx < 0f) -1 else 1
                                val switched = service?.switchRecentApp(direction) == true
                                if (!switched) service?.recents()
                            }
                            abs(dx) < threshold && abs(dy) < threshold -> {
                                // A tap on the pill acts like the iPhone Home gesture button.
                                service?.home()
                            }
                        }
                    }
                    else -> Unit
                }
                resetGesture()
                return true
            }

            MotionEvent.ACTION_CANCEL -> {
                handler.removeCallbacks(holdToRecents)
                resetGesture()
                return true
            }
        }
        return true
    }

    private fun resetGesture() {
        zone = Zone.NONE
        bottomSwipeUpDetected = false
        recentsOpenedDuringSwipe = false
    }

    private inner class GestureBarView : View(this@GestureOverlayService) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val barWidth = dp(104).toFloat()
            val barHeight = dp(5).toFloat()
            val left = (width - barWidth) / 2f
            val top = (height - barHeight) / 2f
            val rect = RectF(left, top, left + barWidth, top + barHeight)
            val radius = barHeight / 2f

            paint.style = Paint.Style.FILL
            paint.color = Color.argb(85, 0, 0, 0)
            canvas.drawRoundRect(
                RectF(rect.left, rect.top + dp(1), rect.right, rect.bottom + dp(1)),
                radius, radius, paint
            )
            paint.color = Color.argb(242, 250, 250, 250)
            canvas.drawRoundRect(rect, radius, radius, paint)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = dp(0.7f).toFloat()
            paint.color = Color.argb(100, 0, 0, 0)
            canvas.drawRoundRect(rect, radius, radius, paint)
            paint.style = Paint.Style.FILL
        }
    }

    override fun onDestroy() {
        handler.removeCallbacks(holdToRecents)
        views.forEach { view ->
            try { wm.removeView(view) } catch (_: Exception) { }
        }
        views.clear()
        stopForeground(STOP_FOREGROUND_REMOVE)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
