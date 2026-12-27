package com.xperia.keygesture

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(28, 36, 28, 24)
            gravity = Gravity.CENTER_HORIZONTAL
        }
        root.addView(TextView(this).apply {
            text = "Xperia Key & Gesture\n\nXZ1 SOV36 · Android 9\n47.2.C.1.126\n\nVersion 0.2.0"
            textSize = 23f
        })
        root.addView(TextView(this).apply {
            text = "\nBước 1: bật Accessibility Service.\n" +
                "Bước 2: cấp quyền hiển thị trên ứng dụng khác.\n" +
                "Bước 3: bật vùng cử chỉ thử nghiệm.\n\n" +
                "Thanh điều hướng 3 nút Sony vẫn được giữ làm dự phòng."
            textSize = 16f
        })
        root.addView(Button(this).apply {
            text = "1 · Mở cài đặt Trợ năng"
            setOnClickListener { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        })
        root.addView(Button(this).apply {
            text = "2 · Cấp quyền Overlay"
            setOnClickListener {
                if (!Settings.canDrawOverlays(this@MainActivity)) {
                    startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:$packageName")))
                } else Toast.makeText(this@MainActivity, "Đã có quyền Overlay", Toast.LENGTH_SHORT).show()
            }
        })
        root.addView(Button(this).apply {
            text = "3 · Bật vùng cử chỉ thử nghiệm"
            setOnClickListener {
                if (!Settings.canDrawOverlays(this@MainActivity)) {
                    Toast.makeText(this@MainActivity, "Hãy cấp quyền Overlay trước", Toast.LENGTH_LONG).show()
                } else {
                    startService(Intent(this@MainActivity, GestureOverlayService::class.java))
                    Toast.makeText(this@MainActivity, "Đã yêu cầu bật vùng cử chỉ", Toast.LENGTH_SHORT).show()
                }
            }
        })
        root.addView(Button(this).apply {
            text = "Tắt vùng cử chỉ"
            setOnClickListener { stopService(Intent(this@MainActivity, GestureOverlayService::class.java)) }
        })
        setContentView(root)
    }
}
