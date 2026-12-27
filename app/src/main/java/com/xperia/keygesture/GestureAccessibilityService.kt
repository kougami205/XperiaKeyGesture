package com.xperia.keygesture

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.app.ActivityOptions
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.KeyEvent
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent

class GestureAccessibilityService : AccessibilityService() {
    companion object {
        @Volatile
        var instance: GestureAccessibilityService? = null
            private set

        const val PREFS_NAME = "xperia_key_diagnostics"
        const val PREF_LAST_KEY = "last_key_event"
        const val PREF_LAST_KEY_TIME = "last_key_event_time"
        const val PREF_KEY_COUNT = "camera_key_event_count"
    }

    // Newest first. Only packages with a launcher activity are kept.
    private val recentPackages = mutableListOf<String>()
    private var foregroundPackage: String? = null
    private var homePackage: String? = null

    private val mainHandler = Handler(Looper.getMainLooper())
    private var windowManager: WindowManager? = null
    private var cameraKeyIsDown = false
    private var cameraKeyPassThrough = false
    private var cameraLongPressTriggered = false
    private var cameraWheelView: CameraActionWheelView? = null

    private val cameraLongPressRunnable = Runnable {
        if (cameraKeyIsDown && !cameraLongPressTriggered) {
            cameraLongPressTriggered = true
            recordKeyDiagnostic("KEYCODE_CAMERA: giữ lâu đã nhận; đang mở wheel")
            showCameraWheel()
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager

        // Keep key filtering enabled even if the service is reconnected by Android.
        serviceInfo = serviceInfo.apply {
            flags = flags or AccessibilityServiceInfo.FLAG_REQUEST_FILTER_KEY_EVENTS
        }

        val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        homePackage = packageManager.resolveActivity(homeIntent, 0)
            ?.activityInfo?.packageName
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString() ?: return
        foregroundPackage = pkg

        if (isIgnoredPackage(pkg)) return
        if (packageManager.getLaunchIntentForPackage(pkg) == null) return

        recentPackages.remove(pkg)
        recentPackages.add(0, pkg)
        while (recentPackages.size > 8) {
            recentPackages.removeAt(recentPackages.lastIndex)
        }
    }

    private fun isIgnoredPackage(pkg: String): Boolean {
        if (pkg == packageName || pkg == homePackage) return true
        if (pkg == "com.android.systemui" || pkg == "com.android.settings") return true
        if (pkg == "com.google.android.inputmethod.latin") return true
        if (pkg.contains("inputmethod", ignoreCase = true)) return true
        if (pkg.contains("keyboard", ignoreCase = true)) return true
        if (pkg.contains("permissioncontroller", ignoreCase = true)) return true
        return false
    }

    override fun onInterrupt() {
        mainHandler.removeCallbacks(cameraLongPressRunnable)
        cameraKeyIsDown = false
        hideCameraWheel()
    }

    /**
     * Sony's physical shutter key is normally KEYCODE_CAMERA (27).
     * Some two-stage shutters also emit KEYCODE_FOCUS (80) on half-press.
     * We record the focus event for diagnostics but do not consume it.
     *
     * A short full press launches the camera app. A hold of 650 ms opens the
     * radial action wheel. We consume KEYCODE_CAMERA so Android does not launch
     * its camera shortcut at key-down before the long-press timer can run.
     */
    override fun onKeyEvent(event: KeyEvent): Boolean {
        when (event.keyCode) {
            KeyEvent.KEYCODE_FOCUS -> {
                if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
                    recordKeyDiagnostic("KEYCODE_FOCUS (80): nhận nửa cò / lấy nét")
                }
                return false
            }
            KeyEvent.KEYCODE_CAMERA -> {
                when (event.action) {
                    KeyEvent.ACTION_DOWN -> {
                        // Preserve the camera key's native shutter behavior while the
                        // Sony/system camera app is already in the foreground.
                        if (isCameraApp(foregroundPackage)) {
                            cameraKeyPassThrough = true
                            if (event.repeatCount == 0) {
                                recordKeyDiagnostic("KEYCODE_CAMERA: chuyển cho ứng dụng Camera (chụp ảnh gốc)")
                            }
                            return false
                        }
                        cameraKeyPassThrough = false
                        if (event.repeatCount == 0 && !cameraKeyIsDown) {
                            cameraKeyIsDown = true
                            cameraLongPressTriggered = false
                            mainHandler.removeCallbacks(cameraLongPressRunnable)
                            recordKeyDiagnostic("KEYCODE_CAMERA (27): nhấn xuống")
                            mainHandler.postDelayed(cameraLongPressRunnable, 650L)
                        }
                        return true
                    }
                    KeyEvent.ACTION_UP -> {
                        if (cameraKeyPassThrough) {
                            cameraKeyPassThrough = false
                            return false
                        }
                        mainHandler.removeCallbacks(cameraLongPressRunnable)
                        cameraKeyIsDown = false
                        if (cameraLongPressTriggered) {
                            recordKeyDiagnostic("KEYCODE_CAMERA: nhả sau khi mở wheel")
                            cameraLongPressTriggered = false
                        } else {
                            recordKeyDiagnostic("KEYCODE_CAMERA: nhấn nhanh; mở Camera")
                            launchCamera()
                        }
                        return true
                    }
                }
            }
            else -> {
                // Also report unfamiliar hardware key codes. This helps identify
                // a Sony-specific mapping if the shutter is not exposed as key 27.
                if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
                    recordKeyDiagnostic("Phím Android khác: ${KeyEvent.keyCodeToString(event.keyCode)} (${event.keyCode})")
                }
            }
        }
        return false
    }

    private fun isCameraApp(pkg: String?): Boolean {
        if (pkg == null) return false
        return pkg.contains("camera", ignoreCase = true)
    }

    private fun recordKeyDiagnostic(message: String) {
        val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
        val count = prefs.getInt(PREF_KEY_COUNT, 0) + 1
        prefs.edit()
            .putString(PREF_LAST_KEY, message)
            .putLong(PREF_LAST_KEY_TIME, System.currentTimeMillis())
            .putInt(PREF_KEY_COUNT, count)
            .apply()
    }

    /** Public test hook used by the app's "Try wheel" button. */
    fun showCameraWheelForTest(): Boolean = showCameraWheel()

    private fun showCameraWheel(): Boolean {
        if (cameraWheelView != null) return true
        val wm = windowManager ?: return false
        val view = CameraActionWheelView(
            context = this,
            onAction = { action ->
                hideCameraWheel()
                performWheelAction(action)
            },
            onDismiss = { hideCameraWheel() }
        )
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
        }
        return try {
            wm.addView(view, params)
            cameraWheelView = view
            true
        } catch (_: Exception) {
            cameraWheelView = null
            recordKeyDiagnostic("Không thể hiển thị wheel; kiểm tra trạng thái Trợ năng")
            false
        }
    }

    private fun hideCameraWheel() {
        val view = cameraWheelView ?: return
        try {
            windowManager?.removeView(view)
        } catch (_: Exception) {
            // View may already have been detached by the system.
        }
        cameraWheelView = null
    }

    private fun performWheelAction(action: CameraActionWheelView.Action) {
        when (action) {
            CameraActionWheelView.Action.BACK -> back()
            CameraActionWheelView.Action.HOME -> home()
            CameraActionWheelView.Action.RECENTS -> recents()
            CameraActionWheelView.Action.SCREENSHOT -> performGlobalAction(GLOBAL_ACTION_TAKE_SCREENSHOT)
            CameraActionWheelView.Action.CAMERA -> launchCamera()
            CameraActionWheelView.Action.MUSIC -> launchMusic()
        }
    }

    private fun launchCamera() {
        val stillCamera = Intent("android.media.action.STILL_IMAGE_CAMERA").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            startActivity(stillCamera)
        } catch (_: Exception) {
            val capture = Intent("android.media.action.IMAGE_CAPTURE").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            try { startActivity(capture) } catch (_: Exception) {
                recordKeyDiagnostic("Không tìm thấy ứng dụng Camera để mở")
            }
        }
    }

    private fun launchMusic() {
        val intent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_APP_MUSIC)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try { startActivity(intent) } catch (_: Exception) {
            recordKeyDiagnostic("Không tìm thấy ứng dụng Nhạc")
        }
    }

    fun back(): Boolean = performGlobalAction(GLOBAL_ACTION_BACK)

    fun home(): Boolean = performGlobalAction(GLOBAL_ACTION_HOME)

    fun recents(): Boolean = performGlobalAction(GLOBAL_ACTION_RECENTS)

    /**
     * Switches between apps seen in Accessibility window-state events.
     * direction < 0: swipe left (move toward older app)
     * direction > 0: swipe right (move toward newer app)
     */
    fun switchRecentApp(direction: Int): Boolean {
        if (recentPackages.size < 2) return false

        var currentIndex = foregroundPackage?.let { recentPackages.indexOf(it) } ?: 0
        if (currentIndex < 0) currentIndex = 0

        val targetIndex = if (direction < 0) {
            if (currentIndex < recentPackages.lastIndex) currentIndex + 1 else 0
        } else {
            if (currentIndex > 0) currentIndex - 1 else recentPackages.lastIndex
        }

        val targetPackage = recentPackages.getOrNull(targetIndex) ?: return false
        if (targetPackage == foregroundPackage) return false

        val launchIntent = packageManager.getLaunchIntentForPackage(targetPackage) ?: return false
        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)

        val enterAnimation = if (direction < 0) {
            R.anim.app_slide_in_from_right
        } else {
            R.anim.app_slide_in_from_left
        }
        val exitAnimation = if (direction < 0) {
            R.anim.app_slide_out_to_left
        } else {
            R.anim.app_slide_out_to_right
        }

        return try {
            val options = ActivityOptions.makeCustomAnimation(this, enterAnimation, exitAnimation)
            startActivity(launchIntent, options.toBundle())
            true
        } catch (_: Exception) {
            try {
                startActivity(launchIntent)
                true
            } catch (_: Exception) {
                false
            }
        }
    }

    override fun onDestroy() {
        mainHandler.removeCallbacks(cameraLongPressRunnable)
        hideCameraWheel()
        if (instance === this) instance = null
        super.onDestroy()
    }
}
