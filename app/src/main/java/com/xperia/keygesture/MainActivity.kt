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
            setPadding(28, 32, 28, 24)
            gravity = Gravity.CENTER_HORIZONTAL
        }

        root.addView(TextView(this).apply {
            text = "Xperia Key & Gesture\n\nXZ1 SOV36 · Android 9\nVersion 0.3.0"
            textSize = 23f
        })

        root.addView(TextView(this).apply {
            text = "\nCử chỉ thanh ngang kiểu iPhone:\n" +
                "• Vuốt nhanh lên: Home.\n" +
                "• Vuốt lên và giữ: mở Đa nhiệm.\n" +
                "• Vuốt ngang trên thanh: chuyển ứng dụng gần đây với hiệu ứng trượt.\n" +
                "• Vuốt từ cạnh trái/phải vào: Back.\n\n" +
                "Bật Trợ năng và quyền Overlay trước khi bật thanh ngang."
            textSize = 16f
        })

        root.addView(Button(this).apply {
            text = "1 · Mở cài đặt Trợ năng"
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
        })

        root.addView(Button(this).apply {
            text = "2 · Cấp quyền Overlay"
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

        root.addView(Button(this).apply {
            text = "3 · Bật thanh ngang và cử chỉ"
            setOnClickListener {
                if (!Settings.canDrawOverlays(this@MainActivity)) {
                    Toast.makeText(this@MainActivity, "Hãy cấp quyền Overlay trước", Toast.LENGTH_LONG).show()
                } else {
                    startService(Intent(this@MainActivity, GestureOverlayService::class.java))
                    Toast.makeText(this@MainActivity, "Đã bật thanh ngang", Toast.LENGTH_SHORT).show()
                }
            }
        })

        root.addView(Button(this).apply {
            text = "Tắt thanh ngang và cử chỉ"
            setOnClickListener {
                stopService(Intent(this@MainActivity, GestureOverlayService::class.java))
            }
        })

        setContentView(root)
    }
}
