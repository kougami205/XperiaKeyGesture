package com.xperia.keygesture

import android.app.Service
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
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

    private enum class Zone { NONE, LEFT, RIGHT, BOTTOM }

    override fun onCreate() {
        super.onCreate()
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        addZone(Zone.LEFT)
        addZone(Zone.RIGHT)
        addZone(Zone.BOTTOM)
    }

    private fun addZone(which: Zone) {
        val view = View(this).apply {
            // Transparent touch region; keep very narrow to minimize interference.
            setBackgroundColor(Color.TRANSPARENT)
            setOnTouchListener { _, e -> handleTouch(which, e) }
        }
        val type = WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        val params = when (which) {
            Zone.LEFT -> WindowManager.LayoutParams(18, WindowManager.LayoutParams.MATCH_PARENT,
                type, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT).apply { gravity = Gravity.LEFT or Gravity.TOP }
            Zone.RIGHT -> WindowManager.LayoutParams(18, WindowManager.LayoutParams.MATCH_PARENT,
                type, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT).apply { gravity = Gravity.RIGHT or Gravity.TOP }
            Zone.BOTTOM -> WindowManager.LayoutParams(WindowManager.LayoutParams.MATCH_PARENT, 24,
                type, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT).apply { gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL }
            else -> return
        }
        try {
            wm.addView(view, params)
            views.add(view)
        } catch (_: Exception) {
            Toast.makeText(this, "Không thể tạo vùng cử chỉ", Toast.LENGTH_SHORT).show()
        }
    }

    private fun handleTouch(which: Zone, e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                zone = which
                downX = e.rawX
                downY = e.rawY
                downTime = e.eventTime
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                val dx = e.rawX - downX
                val dy = e.rawY - downY
                val elapsed = (e.eventTime - downTime).coerceAtLeast(1L)
                val svc = GestureAccessibilityService.instance
                val threshold = 55f
                when (zone) {
                    Zone.LEFT -> if (dx > threshold && abs(dx) > abs(dy)) svc?.back()
                    Zone.RIGHT -> if (dx < -threshold && abs(dx) > abs(dy)) svc?.back()
                    Zone.BOTTOM -> {
                        if (dy < -threshold && abs(dy) > abs(dx)) {
                            if (elapsed > 450L) svc?.recents() else svc?.home()
                        } else if (abs(dx) > threshold && abs(dx) > abs(dy)) {
                            // Android has no public direct "switch to previous app" global action.
                            svc?.recents()
                        }
                    }
                    else -> Unit
                }
                zone = Zone.NONE
                return true
            }
        }
        return true
    }

    override fun onDestroy() {
        views.forEach { try { wm.removeView(it) } catch (_: Exception) {} }
        views.clear()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
