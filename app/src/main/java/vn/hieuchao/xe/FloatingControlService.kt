package vn.hieuchao.xe

import android.app.Service
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout

class FloatingControlService : Service() {
    companion object { const val ACTION_SHOW = "vn.hieuchao.xe.FLOAT_SHOW" }
    private var window: WindowManager? = null
    private var panel: LinearLayout? = null
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (Settings.canDrawOverlays(this)) showPanel()
        return START_NOT_STICKY
    }
    private fun showPanel() {
        if (panel != null) return
        window = getSystemService(WINDOW_SERVICE) as WindowManager
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(8, 6, 8, 6)
            setBackgroundColor(0xDD202833.toInt())
        }
        fun button(label: String, action: String) {
            layout.addView(Button(this).apply {
                text = label
                setOnClickListener { startService(Intent(this@FloatingControlService, JourneyService::class.java).setAction(action)) }
            }, LinearLayout.LayoutParams(-2, -2))
        }
        button("▶", JourneyService.ACTION_START)
        button("■", JourneyService.ACTION_END)
        button("×", "CLOSE")
        layout.getChildAt(2).setOnClickListener { stopSelf() }
        val type = if (Build.VERSION.SDK_INT >= 26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY else @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE
        val params = WindowManager.LayoutParams(WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT, type, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT).apply {
            gravity = Gravity.TOP or Gravity.END
            x = 16; y = 180
        }
        window?.addView(layout, params)
        panel = layout
    }
    override fun onDestroy() {
        panel?.let { try { window?.removeView(it) } catch (_: Exception) {} }
        panel = null
        super.onDestroy()
    }
    override fun onBind(intent: Intent?): IBinder? = null
}
