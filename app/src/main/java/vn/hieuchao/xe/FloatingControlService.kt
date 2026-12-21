package vn.hieuchao.xe

import android.app.Service
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout

class FloatingControlService : Service() {
    companion object { const val ACTION_SHOW = "vn.hieuchao.xe.FLOAT_SHOW" }
    private var window: WindowManager? = null
    private var panel: LinearLayout? = null
    private var params: WindowManager.LayoutParams? = null
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (Build.VERSION.SDK_INT >= 26) {
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(NotificationChannel("hcx_floating", "Điều khiển nổi", NotificationManager.IMPORTANCE_LOW))
            val notification = Notification.Builder(this, "hcx_floating")
                .setContentTitle("HieuChaoXe")
                .setContentText("Nút điều khiển nổi đang hoạt động")
                .setSmallIcon(android.R.drawable.ic_media_play)
                .build()
            startForeground(8, notification)
        }
        if (Settings.canDrawOverlays(this)) showPanel()
        else stopSelf()
        return START_STICKY
    }
    private fun showPanel() {
        if (panel != null) return
        val prefs = getSharedPreferences("hieu_chao_xe", MODE_PRIVATE)
        val scale = prefs.getFloat("float_size", 1f)
        val alpha = prefs.getFloat("float_alpha", 0.88f)
        val bg = prefs.getInt("float_color", 0xDD202833.toInt())
        val icon = prefs.getInt("float_icon", 0)
        window = getSystemService(WINDOW_SERVICE) as WindowManager
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding((8 * scale).toInt(), (5 * scale).toInt(), (8 * scale).toInt(), (5 * scale).toInt())
            setBackgroundColor(bg)
            this.alpha = alpha
        }
        fun button(label: String, action: String) {
            layout.addView(Button(this).apply {
                text = label
                textSize = 13f * scale
                minWidth = 0
                setPadding((7 * scale).toInt(), 0, (7 * scale).toInt(), 0)
                setOnClickListener {
                    if (action == "CLOSE") stopSelf()
                    else {
                        val serviceIntent = Intent(this@FloatingControlService, JourneyService::class.java).setAction(action)
                        if (Build.VERSION.SDK_INT >= 26) startForegroundService(serviceIntent) else startService(serviceIntent)
                    }
                }
            }, LinearLayout.LayoutParams(-2, (42 * scale).toInt()))
        }
        when (icon) {
            1 -> { button("●", JourneyService.ACTION_START); button("■", JourneyService.ACTION_END); button("×", "CLOSE") }
            2 -> { button("🚗 ▶", JourneyService.ACTION_START); button("■", JourneyService.ACTION_END); button("×", "CLOSE") }
            3 -> { button("🎙", JourneyService.ACTION_START); button("■", JourneyService.ACTION_END); button("×", "CLOSE") }
            else -> { button("▶", JourneyService.ACTION_START); button("■", JourneyService.ACTION_END); button("×", "CLOSE") }
        }
        val type = if (Build.VERSION.SDK_INT >= 26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY else @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE
        val lp = WindowManager.LayoutParams(WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT, type, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT).apply {
            gravity = Gravity.TOP or Gravity.START
            x = prefs.getInt("float_x", 24); y = prefs.getInt("float_y", 180)
        }
        var downX = 0f
        var downY = 0f
        var originX = 0
        var originY = 0
        layout.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> { downX = event.rawX; downY = event.rawY; originX = lp.x; originY = lp.y; true }
                MotionEvent.ACTION_MOVE -> {
                    lp.x = originX + (event.rawX - downX).toInt()
                    lp.y = originY + (event.rawY - downY).toInt()
                    try { window?.updateViewLayout(layout, lp) } catch (_: Exception) {}
                    true
                }
                MotionEvent.ACTION_UP -> {
                    prefs.edit().putInt("float_x", lp.x).putInt("float_y", lp.y).apply()
                    true
                }
                else -> false
            }
        }
        try {
            window?.addView(layout, lp)
            panel = layout
            params = lp
        } catch (_: SecurityException) {
            stopSelf()
        } catch (_: WindowManager.BadTokenException) {
            stopSelf()
        } catch (_: RuntimeException) {
            stopSelf()
        }
    }
    override fun onDestroy() {
        panel?.let { try { window?.removeView(it) } catch (_: Exception) {} }
        panel = null
        super.onDestroy()
    }
    override fun onBind(intent: Intent?): IBinder? = null
}
