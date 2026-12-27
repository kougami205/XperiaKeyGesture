package com.xperia.keygesture

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.text.format.DateFormat
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.util.Date

class MainActivity : Activity() {
    private lateinit var cameraStatus: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(28, 28, 28, 28)
            gravity = Gravity.CENTER_HORIZONTAL
        }

        content.addView(TextView(this).apply {
            text = "Xperia Key & Gesture\nXZ1 SOV36 · Android 9\nVersion 0.3.2"
            textSize = 23f
        })

        content.addView(TextView(this).apply {
            text = "\nNÚT CHỤP ẢNH VẬT LÝ\n" +
                "• Nhấn nhanh nút chụp: mở Camera.\n" +
                "• Nhấn giữ khoảng 0,65 giây: mở bánh xe tác vụ.\n" +
                "• Chạm Back, Home, Đa nhiệm, Chụp MH, Camera hoặc Nhạc để thực hiện.\n\n" +
                "Bật dịch vụ Trợ năng để nhận phím camera. Bản này thử KEYCODE_CAMERA (27); " +
                "một số firmware Sony có thể không chuyển sự kiện phím cho ứng dụng."
            textSize = 16f
        })

        content.addView(Button(this).apply {
            text = "1 · Mở cài đặt Trợ năng"
            setOnClickListener { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        })

        content.addView(Button(this).apply {
            text = "2 · Cấp quyền Overlay cho thanh cử chỉ"
            setOnClickListener {
                if (!Settings.canDrawOverlays(this@MainActivity)) {
                    startActivity(Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:$packageName")
                    ))
                } else {
                    Toast.makeText(this@MainActivity, "Đã có quyền Overlay", Toast.LENGTH_SHORT).show()
                }
            }
        })

        content.addView(Button(this).apply {
            text = "3 · Bật thanh cử chỉ kiểu iPhone"
            setOnClickListener {
                if (!Settings.canDrawOverlays(this@MainActivity)) {
                    Toast.makeText(this@MainActivity, "Hãy cấp quyền Overlay trước", Toast.LENGTH_LONG).show()
                } else {
                    startService(Intent(this@MainActivity, GestureOverlayService::class.java))
                    Toast.makeText(this@MainActivity, "Đã bật thanh cử chỉ", Toast.LENGTH_SHORT).show()
                }
            }
        })

        content.addView(Button(this).apply {
            text = "Tắt thanh cử chỉ"
            setOnClickListener {
                stopService(Intent(this@MainActivity, GestureOverlayService::class.java))
                Toast.makeText(this@MainActivity, "Đã tắt thanh cử chỉ", Toast.LENGTH_SHORT).show()
            }
        })

        content.addView(Button(this).apply {
            text = "THỬ BÁNH XE TÁC VỤ"
            setOnClickListener {
                val opened = GestureAccessibilityService.instance?.showCameraWheelForTest() == true
                Toast.makeText(
                    this@MainActivity,
                    if (opened) "Wheel đã mở" else "Hãy bật dịch vụ Xperia Key & Gesture trong Trợ năng trước",
                    Toast.LENGTH_LONG
                ).show()
            }
        })

        content.addView(Button(this).apply {
            text = "Làm mới trạng thái nút camera"
            setOnClickListener { refreshCameraStatus() }
        })

        cameraStatus = TextView(this).apply {
            textSize = 14f
            setPadding(0, 18, 0, 12)
        }
        content.addView(cameraStatus)

        val scroll = ScrollView(this).apply { addView(content) }
        setContentView(scroll)
        refreshCameraStatus()
    }

    override fun onResume() {
        super.onResume()
        if (::cameraStatus.isInitialized) refreshCameraStatus()
    }

    private fun refreshCameraStatus() {
        val prefs = getSharedPreferences(GestureAccessibilityService.PREFS_NAME, MODE_PRIVATE)
        val last = prefs.getString(GestureAccessibilityService.PREF_LAST_KEY, null)
        val time = prefs.getLong(GestureAccessibilityService.PREF_LAST_KEY_TIME, 0L)
        val count = prefs.getInt(GestureAccessibilityService.PREF_KEY_COUNT, 0)
        cameraStatus.text = if (last == null) {
            "KIỂM TRA NÚT CAMERA\nChưa ghi nhận sự kiện phím nào. Hãy bật Trợ năng, nhấn nhanh hoặc giữ nút chụp ảnh, rồi quay lại đây và làm mới trạng thái."
        } else {
            val timeText = DateFormat.getTimeFormat(this).format(Date(time))
            "KIỂM TRA NÚT CAMERA\nSự kiện gần nhất: $last\nThời gian: $timeText\nTổng sự kiện đã nhận: $count\n\nNếu trạng thái hiện "Phím Android khác", hãy gửi mã phím đó để mình ánh xạ cho Sony. Nếu không có sự kiện mới, firmware có thể đang giữ phím ở tầng hệ thống."
        }
    }
}
