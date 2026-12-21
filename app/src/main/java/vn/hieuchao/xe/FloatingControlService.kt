package vn.hieuchao.xe

import android.app.Service
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Switch
import android.widget.Toast
import org.json.JSONArray

class FloatingControlService : Service() {
    companion object { const val ACTION_SHOW = "vn.hieuchao.xe.FLOAT_SHOW" }
    private var window: WindowManager? = null
    private var panel: LinearLayout? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (Build.VERSION.SDK_INT >= 26) {
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(NotificationChannel("hcx_floating", "Điều khiển nổi", NotificationManager.IMPORTANCE_LOW))
            startForeground(8, Notification.Builder(this, "hcx_floating")
                .setContentTitle("HieuChaoXe").setContentText("Bảng điều khiển nổi đang hoạt động")
                .setSmallIcon(android.R.drawable.ic_media_play).build())
        }
        if (Settings.canDrawOverlays(this)) showPanel() else stopSelf()
        return START_STICKY
    }

    private fun showPanel() {
        if (panel != null) return
        val prefs = getSharedPreferences("hieu_chao_xe", MODE_PRIVATE)
        val scale = prefs.getFloat("float_size", 1.25f).coerceIn(0.85f, 1.8f)
        val alpha = prefs.getFloat("float_alpha", 0.96f).coerceIn(0.4f, 1f)
        val bg = prefs.getInt("float_color", 0xF01D2938.toInt())
        window = getSystemService(WINDOW_SERVICE) as WindowManager

        fun rounded(color: Int, radius: Float): GradientDrawable = GradientDrawable().apply {
            setColor(color); cornerRadius = radius * scale
            setStroke((1.2f * scale).toInt().coerceAtLeast(1), 0x6688BBFF)
        }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding((8 * scale).toInt(), (7 * scale).toInt(), (8 * scale).toInt(), (7 * scale).toInt())
            background = rounded(bg, 16f)
            this.alpha = alpha
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val title = TextView(this).apply {
            text = "HIEU CHÀO XE"
            setTextColor(Color.WHITE); textSize = 12f * scale
            setPadding((5 * scale).toInt(), 0, (8 * scale).toInt(), 0)
        }
        header.addView(title, LinearLayout.LayoutParams(0, (36 * scale).toInt(), 1f))
        val autoSwitch = Switch(this).apply {
            text = "TỰ ĐỘNG"
            textSize = 11f * scale
            setTextColor(Color.WHITE)
            isChecked = prefs.getBoolean("auto", false)
            setOnCheckedChangeListener { _, checked ->
                prefs.edit().putBoolean("auto", checked).apply()
                sendJourney(if (checked) JourneyService.ACTION_ENABLE_AUTO else JourneyService.ACTION_DISABLE_AUTO)
            }
        }
        header.addView(autoSwitch)
        val close = TextView(this).apply {
            text = "✕"; textSize = 19f * scale; gravity = Gravity.CENTER
            setTextColor(Color.WHITE); setPadding((9 * scale).toInt(), 0, (5 * scale).toInt(), 0)
            setOnClickListener { stopSelf() }
        }
        header.addView(close)
        root.addView(header)

        val announcements = mutableListOf<Pair<String, String>>()
        val raw = prefs.getString("announcements", null)
        if (raw != null) try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                if (obj.optBoolean("enabled", true)) announcements.add(obj.optString("title") to obj.optString("phrase"))
            }
        } catch (_: Exception) {}
        if (announcements.isEmpty()) {
            announcements.addAll(listOf(
                "Chào khách" to "Xin chào! Rất vui được phục vụ anh chị.",
                "Thắt dây" to "Anh chị vui lòng thắt dây an toàn trong suốt hành trình để bảo vệ bản thân và chấp hành đúng quy định giao thông ạ!",
                "Bắt đầu" to "Chúng ta bắt đầu di chuyển ạ!",
                "Kiểm tra cửa" to "Mời anh chị kiểm tra cửa xe đã đóng an toàn.",
                "Giữ trật tự" to "Mong anh chị giữ không gian thoải mái trên xe.",
                "Xe đang chạy" to "Xe đang di chuyển, vui lòng không mở cửa.",
                "Sắp đến nơi" to "Chúng ta sắp tới nơi rồi ạ!",
                "Hành lý" to "Anh chị nhớ kiểm tra hành lý trước khi xuống xe.",
                "Xuống xe" to "Khi xuống xe, anh chị vui lòng xuống phía cửa bên phải và chú ý quan sát các phương tiện xung quanh để đảm bảo an toàn ạ!",
                "Cảm ơn" to "Cảm ơn anh chị đã lựa chọn chuyến xe.",
                "Tạm biệt" to "Chúc anh chị một ngày tốt lành!"
            ))
        }

        val rows = listOf(LinearLayout(this), LinearLayout(this))
        rows.forEach { row ->
            row.orientation = LinearLayout.HORIZONTAL
            row.gravity = Gravity.CENTER_VERTICAL
            root.addView(row, LinearLayout.LayoutParams(-1, (54 * scale).toInt()).apply {
                topMargin = (3 * scale).toInt()
            })
        }
        fun addCommand(row: LinearLayout, label: String, phrase: String) {
            val chip = TextView(this).apply {
                text = label
                textSize = 12.5f * scale
                setTextColor(Color.WHITE)
                gravity = Gravity.CENTER
                maxLines = 2
                setPadding((10 * scale).toInt(), (5 * scale).toInt(), (10 * scale).toInt(), (5 * scale).toInt())
                background = rounded(0xFF344B68.toInt(), 12f)
                setOnClickListener {
                    val i = Intent(this@FloatingControlService, JourneyService::class.java)
                        .setAction(JourneyService.ACTION_SPEAK).putExtra(JourneyService.EXTRA_TEXT, phrase)
                    if (Build.VERSION.SDK_INT >= 26) startForegroundService(i) else startService(i)
                }
            }
            row.addView(chip, LinearLayout.LayoutParams(-2, (48 * scale).toInt()).apply {
                marginEnd = (5 * scale).toInt()
            })
        }
        announcements.forEachIndexed { index, item -> addCommand(rows[index % 2], item.first, item.second) }

        val quick = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        fun quickButton(label: String, action: String, color: Int) {
            val v = TextView(this).apply {
                text = label; textSize = 12f * scale; gravity = Gravity.CENTER
                setTextColor(Color.WHITE); background = rounded(color, 10f)
                setPadding((12 * scale).toInt(), (5 * scale).toInt(), (12 * scale).toInt(), (5 * scale).toInt())
                setOnClickListener { sendJourney(action) }
            }
            quick.addView(v, LinearLayout.LayoutParams(0, (42 * scale).toInt(), 1f).apply { marginEnd = (5 * scale).toInt() })
        }
        quickButton("▶ BẮT ĐẦU", JourneyService.ACTION_START, 0xFF1769AA.toInt())
        quickButton("■ KẾT THÚC", JourneyService.ACTION_END, 0xFF8A3C43.toInt())
        root.addView(quick, LinearLayout.LayoutParams(-1, (46 * scale).toInt()).apply { topMargin = (4 * scale).toInt() })

        val scroll = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false }
        val content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        rows.forEach { row ->
            val scroller = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false; addView(row) }
            content.addView(scroller)
        }
        // Replace the row views with horizontally scrollable command lanes.
        root.removeViews(1, 2)
        content.addView(quick)
        root.addView(content, 1)

        val type = if (Build.VERSION.SDK_INT >= 26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY else WindowManager.LayoutParams.TYPE_PHONE
        val lp = WindowManager.LayoutParams(WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT, type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT).apply {
            gravity = Gravity.TOP or Gravity.START
            x = prefs.getInt("float_x", 24); y = prefs.getInt("float_y", 180)
        }
        var downX = 0f; var downY = 0f; var originX = 0; var originY = 0
        header.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> { downX = event.rawX; downY = event.rawY; originX = lp.x; originY = lp.y; true }
                MotionEvent.ACTION_MOVE -> { lp.x = originX + (event.rawX - downX).toInt(); lp.y = originY + (event.rawY - downY).toInt(); try { window?.updateViewLayout(root, lp) } catch (_: Exception) {}; true }
                MotionEvent.ACTION_UP -> { prefs.edit().putInt("float_x", lp.x).putInt("float_y", lp.y).apply(); true }
                else -> false
            }
        }
        try { window?.addView(root, lp); panel = root }
        catch (_: Exception) { stopSelf() }
    }

    private fun sendJourney(action: String) {
        val i = Intent(this, JourneyService::class.java).setAction(action)
        if (Build.VERSION.SDK_INT >= 26) startForegroundService(i) else startService(i)
    }
    override fun onDestroy() {
        panel?.let { try { window?.removeView(it) } catch (_: Exception) {} }
        panel = null
        super.onDestroy()
    }
    override fun onBind(intent: Intent?): IBinder? = null
}
