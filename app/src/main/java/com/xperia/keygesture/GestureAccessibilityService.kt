package com.xperia.keygesture

import android.accessibilityservice.AccessibilityService
import android.app.ActivityOptions
import android.content.Intent
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent

class GestureAccessibilityService : AccessibilityService() {
    companion object {
        @Volatile
        var instance: GestureAccessibilityService? = null
            private set
    }

    // Newest first. Only packages with a launcher activity are kept.
    private val recentPackages = mutableListOf<String>()
    private var foregroundPackage: String? = null
    private var homePackage: String? = null

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this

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

    override fun onInterrupt() = Unit

    override fun onKeyEvent(event: KeyEvent): Boolean {
        // The physical Sony shutter key is not intercepted in this version.
        return false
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
}
