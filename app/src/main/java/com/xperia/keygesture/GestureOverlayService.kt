package com.xperia.keygesture

import android.app.Service
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RectF
import android.os.IBinder
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Toast
import kotlin.math.abs

class GestureOverlayService : Service() {
    private lateinit var wm: WindowManager
    private val views = mutableListOf<View>()
    private var downX = 0f
    private var downY = 0f
    private var downTime = 0L
    private var zone = Zone.NONE
    private var recentsOpenedDuringSwipe = false

    private enum class Zone { NONE, LEFT, RIGHT, BOTTOM }

    override fun onCreate() {
        super.onCreate()
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        addZone(Zone.LEFT)
        addZone(Zone.RIGHT)
        addZone(Zone.BOTTOM)
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density + 0.5f).toInt()

    private fun addZone(which: Zone) {
        val view = if (which == Zone.BOTTOM) GestureBarView() else View(this).apply {
            setBackgroundColor(Color.TRANSPARENT)
        }
        view.setOnTouchListener { _, event -> handleTouch(which, event) }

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

            // A small, centered touch target around the visible iPhone-style home indicator.
            Zone.BOTTOM -> WindowManager.LayoutParams(
                dp(168), dp(48),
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

    private fun handleTouch(which: Zone, event: MotionEvent): Boolean {
        val threshold = dp(42).toFloat()
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                zone = which
                downX = event.rawX
                downY = event.rawY
                downTime = event.eventTime
                recentsOpenedDuringSwipe = false
                return true
            }

            MotionEvent.ACTION_MOVE -> {
                if (zone == Zone.BOTTOM && !recentsOpenedDuringSwipe) {
                    val dx = event.rawX - downX
                    val dy = event.rawY - downY
                    val elapsed = event.eventTime - downTime
                    // iPhone-like app switcher: swipe up, pause briefly, then show Android Recents.
                    if (dy < -threshold && abs(dy) > abs(dx) && elapsed >= 320L) {
                        recentsOpenedDuringSwipe = GestureAccessibilityService.instance?.recents() == true
                    }
                }
                return true
            }

            MotionEvent.ACTION_UP -> {
                val dx = event.rawX - downX
                val dy = event.rawY - downY
                val elapsed = (event.eventTime - downTime).coerceAtLeast(1L)
                val service = GestureAccessibilityService.instance

                when (zone) {
                    Zone.LEFT -> if (dx > threshold && abs(dx) > abs(dy)) service?.back()
                    Zone.RIGHT -> if (dx < -threshold && abs(dx) > abs(dy)) service?.back()
                    Zone.BOTTOM -> {
                        when {
                            dy < -threshold && abs(dy) > abs(dx) -> {
                                if (!recentsOpenedDuringSwipe) {
                                    if (elapsed >= 450L) service?.recents() else service?.home()
                                }
                            }
                            abs(dx) > threshold && abs(dx) > abs(dy) -> {
                                val direction = if (dx < 0f) -1 else 1
                                val switched = service?.switchRecentApp(direction) == true
                                if (!switched) service?.recents()
                            }
                        }
                    }
                    else -> Unit
                }
                resetGesture()
                return true
            }

            MotionEvent.ACTION_CANCEL -> {
                resetGesture()
                return true
            }
        }
        return true
    }

    private fun resetGesture() {
        zone = Zone.NONE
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

            // Subtle shadow and outline keep the indicator visible on light and dark screens.
            paint.style = Paint.Style.FILL
            paint.color = Color.argb(75, 0, 0, 0)
            canvas.drawRoundRect(
                RectF(rect.left, rect.top + dp(1), rect.right, rect.bottom + dp(1)),
                radius, radius, paint
            )
            paint.color = Color.argb(235, 250, 250, 250)
            canvas.drawRoundRect(rect, radius, radius, paint)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = dp(0.7f).toFloat()
            paint.color = Color.argb(95, 0, 0, 0)
            canvas.drawRoundRect(rect, radius, radius, paint)
            paint.style = Paint.Style.FILL
        }
    }

    private fun dp(value: Float): Int = (value * resources.displayMetrics.density + 0.5f).toInt()

    override fun onDestroy() {
        views.forEach { view ->
            try { wm.removeView(view) } catch (_: Exception) { }
        }
        views.clear()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
