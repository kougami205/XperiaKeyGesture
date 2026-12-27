package com.xperia.keygesture

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.view.MotionEvent
import android.view.View
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/** Full-screen, touchable radial menu shown by a long press of the physical camera key. */
class CameraActionWheelView(
    context: Context,
    private val onAction: (Action) -> Unit,
    private val onDismiss: () -> Unit
) : View(context) {
    enum class Action { BACK, HOME, RECENTS, SCREENSHOT, CAMERA, MUSIC }

    private data class WheelItem(val action: Action, val label: String, val glyph: String)

    private val items = listOf(
        WheelItem(Action.BACK, "Quay lại", "‹"),
        WheelItem(Action.HOME, "Màn chính", "⌂"),
        WheelItem(Action.RECENTS, "Đa nhiệm", "▤"),
        WheelItem(Action.SCREENSHOT, "Chụp MH", "▣"),
        WheelItem(Action.CAMERA, "Camera", "◎"),
        WheelItem(Action.MUSIC, "Nhạc", "♫")
    )

    private val density = resources.displayMetrics.density
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var activeIndex = -1
    private var touchStartedOnItem = false

    private fun dp(value: Float): Float = value * density

    private fun centerX(): Float = width / 2f
    private fun centerY(): Float = height / 2f
    private fun orbitRadius(): Float = min(width, height) * 0.285f
    private fun itemRadius(): Float = dp(34f)

    private fun itemCenter(index: Int): Pair<Float, Float> {
        val angle = (-90.0 + index * 60.0) * PI / 180.0
        return Pair(
            centerX() + cos(angle).toFloat() * orbitRadius(),
            centerY() + sin(angle).toFloat() * orbitRadius()
        )
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val cx = centerX()
        val cy = centerY()
        val orbit = orbitRadius()
        val buttonRadius = itemRadius()

        paint.style = Paint.Style.FILL
        paint.color = 0x99070B12.toInt()
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)

        paint.color = 0xF01B2432.toInt()
        canvas.drawCircle(cx, cy, orbit + dp(55f), paint)
        paint.color = 0xFF283548.toInt()
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = dp(1.2f)
        canvas.drawCircle(cx, cy, orbit + dp(42f), paint)
        paint.style = Paint.Style.FILL

        // Center label.
        paint.color = 0xFFFFFFFF.toInt()
        paint.textAlign = Paint.Align.CENTER
        paint.textSize = dp(14f)
        paint.isFakeBoldText = true
        canvas.drawText("XPERIA", cx, cy - dp(3f), paint)
        paint.isFakeBoldText = false
        paint.color = 0xFFB9C7D9.toInt()
        paint.textSize = dp(10f)
        canvas.drawText("CHỌN TÁC VỤ", cx, cy + dp(16f), paint)

        items.forEachIndexed { index, item ->
            val (x, y) = itemCenter(index)
            val selected = index == activeIndex
            paint.style = Paint.Style.FILL
            paint.color = if (selected) 0xFF48A9FF.toInt() else 0xFF3B4A60.toInt()
            canvas.drawCircle(x, y, buttonRadius, paint)

            paint.color = 0xFFFFFFFF.toInt()
            paint.textAlign = Paint.Align.CENTER
            paint.textSize = dp(25f)
            paint.isFakeBoldText = true
            canvas.drawText(item.glyph, x, y + dp(8f), paint)
            paint.isFakeBoldText = false

            paint.color = 0xFFF5F7FA.toInt()
            paint.textSize = dp(10.5f)
            canvas.drawText(item.label, x, y + buttonRadius + dp(15f), paint)
        }

        paint.color = 0xFFCBD5E1.toInt()
        paint.textSize = dp(11f)
        paint.textAlign = Paint.Align.CENTER
        canvas.drawText("Chạm một biểu tượng · Chạm ngoài để đóng", cx, cy + orbit + dp(78f), paint)
    }

    private fun hitTest(x: Float, y: Float): Int {
        var bestIndex = -1
        var bestDistance = Float.MAX_VALUE
        val hitRadius = itemRadius() + dp(12f)
        for (index in items.indices) {
            val (ix, iy) = itemCenter(index)
            val dx = x - ix
            val dy = y - iy
            val distance = dx * dx + dy * dy
            if (distance <= hitRadius * hitRadius && distance < bestDistance) {
                bestDistance = distance
                bestIndex = index
            }
        }
        return bestIndex
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                activeIndex = hitTest(event.x, event.y)
                touchStartedOnItem = activeIndex >= 0
                invalidate()
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                activeIndex = hitTest(event.x, event.y)
                invalidate()
                return true
            }
            MotionEvent.ACTION_UP -> {
                val selected = hitTest(event.x, event.y)
                if (selected >= 0) {
                    performClick()
                    onAction(items[selected].action)
                } else {
                    onDismiss()
                }
                return true
            }
            MotionEvent.ACTION_CANCEL -> {
                onDismiss()
                return true
            }
        }
        return true
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }
}
