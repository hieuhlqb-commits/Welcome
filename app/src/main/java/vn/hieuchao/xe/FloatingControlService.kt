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
import java.util.Locale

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
        if (Settings.canDrawOverlays(this)) {
            panel?.let { try { window?.removeView(it) } catch (_: Exception) {} }
            panel = null
            showPanel()
        } else stopSelf()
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

        // Minimal header: keep only the automatic-mode switch and close control.
        // Removing the long title lets the floating panel become a slim vertical strip.
        val dragHandle = TextView(this).apply {
            text = listOf("⠿", "●", "🚗", "🎙").getOrElse(prefs.getInt("float_icon", 0)) { "⠿" }; textSize = 18f * scale; gravity = Gravity.CENTER
            setTextColor(0xCCFFFFFF.toInt()); contentDescription = "Giữ và kéo để di chuyển bảng nổi"
            background = rounded(0x443A526B, 8f)
        }
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val autoSwitch = Switch(this).apply {
            text = ""
            showText = false
            isChecked = prefs.getBoolean("auto", false)
            setOnCheckedChangeListener { _, checked ->
                prefs.edit().putBoolean("auto", checked).apply()
                sendJourney(if (checked) JourneyService.ACTION_ENABLE_AUTO else JourneyService.ACTION_DISABLE_AUTO)
            }
        }
        header.addView(autoSwitch, LinearLayout.LayoutParams(0, -1, 1f))
        val close = TextView(this).apply {
            text = "✕"; textSize = 19f * scale; gravity = Gravity.CENTER
            setTextColor(Color.WHITE); setPadding((5 * scale).toInt(), 0, (3 * scale).toInt(), 0)
            setOnClickListener { stopSelf() }
        }
        header.addView(close)
        root.addView(dragHandle, LinearLayout.LayoutParams(-1, (22 * scale).toInt()).apply { bottomMargin = (3 * scale).toInt() })
        root.addView(header, LinearLayout.LayoutParams(-1, (34 * scale).toInt()))

        fun iconFor(label: String): String {
            val t = label.lowercase(Locale.ROOT)
            return when {
                "chào" in t -> "👋"
                "thắt dây" in t || "dây an toàn" in t -> "🛡️"
                "bắt đầu" in t -> "🚦"
                "cửa" in t -> "🚪"
                "trật tự" in t -> "🤫"
                "xe đang" in t -> "🚗"
                "sắp đến" in t -> "📍"
                "hành lý" in t -> "🧳"
                "xuống xe" in t -> "🚶"
                "cảm ơn" in t -> "💐"
                "tạm biệt" in t -> "🙋"
                else -> "🔔"
            }
        }
        val announcements = mutableListOf<Triple<String, String, String>>()
        val raw = prefs.getString("announcements", null)
        if (raw != null) try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                if (obj.optBoolean("enabled", true)) announcements.add(Triple(obj.optString("title"), obj.optString("phrase"), obj.optString("icon").ifBlank { iconFor(obj.optString("title")) }))
            }
        } catch (_: Exception) {}
        if (announcements.isEmpty()) {
            announcements.addAll(listOf(
                Triple("Chào khách", "Xin chào! Rất vui được phục vụ anh chị.", "👋"),
                Triple("Thắt dây", "Anh chị vui lòng thắt dây an toàn trong suốt hành trình để bảo vệ bản thân và chấp hành đúng quy định giao thông ạ!", "🛡️"),
                Triple("Bắt đầu", "Chúng ta bắt đầu di chuyển ạ!", "🚦"),
                Triple("Kiểm tra cửa", "Mời anh chị kiểm tra cửa xe đã đóng an toàn.", "🚪"),
                Triple("Giữ trật tự", "Mong anh chị giữ không gian thoải mái trên xe.", "🤫"),
                Triple("Xe đang chạy", "Xe đang di chuyển, vui lòng không mở cửa.", "🚗"),
                Triple("Sắp đến nơi", "Chúng ta sắp tới nơi rồi ạ!", "📍"),
                Triple("Hành lý", "Anh chị nhớ kiểm tra hành lý trước khi xuống xe.", "🧳"),
                Triple("Xuống xe", "Khi xuống xe, anh chị vui lòng xuống phía cửa bên phải và chú ý quan sát các phương tiện xung quanh để đảm bảo an toàn ạ!", "🚶"),
                Triple("Cảm ơn", "Cảm ơn anh chị đã lựa chọn chuyến xe.", "💐"),
                Triple("Tạm biệt", "Chúc anh chị một ngày tốt lành!", "🙋")
            ))
        }

        // One vertical command column. Preserve the order stored in app settings.
        val commandColumn = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
        }
        fun addCommand(label: String, phrase: String, icon: String, index: Int) {
            val palette = intArrayOf(0xFF245A83.toInt(), 0xFF365A79.toInt(), 0xFF42634F.toInt(), 0xFF66513A.toInt(), 0xFF5A456E.toInt())
            val size = (48 * scale).toInt().coerceAtLeast(40)
            val button = TextView(this).apply {
                text = icon
                textSize = 20f * scale
                includeFontPadding = false
                maxLines = 1
                setTextColor(Color.WHITE)
                gravity = Gravity.CENTER
                contentDescription = label
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(palette[index % palette.size])
                    setStroke((2 * scale).toInt().coerceAtLeast(2), 0xAAFFFFFF.toInt())
                }
                elevation = 5f * scale
                setOnClickListener {
                    val i = Intent(this@FloatingControlService, JourneyService::class.java)
                        .setAction(JourneyService.ACTION_SPEAK).putExtra(JourneyService.EXTRA_TEXT, phrase)
                    if (Build.VERSION.SDK_INT >= 26) startForegroundService(i) else startService(i)
                }
            }
            commandColumn.addView(button, LinearLayout.LayoutParams(size, size).apply {
                topMargin = (3 * scale).toInt()
                bottomMargin = (3 * scale).toInt()
            })
        }
        announcements.forEachIndexed { index, item -> addCommand(item.first, item.second, item.third, index) }

        // All actions share one narrow vertical rail: announcements first (saved order),
        // then journey start/end and the GPS/MIC settings shortcuts.
        fun quickButton(symbol: String, description: String, action: String, color: Int, openSettings: Boolean = false) {
            val size = (48 * scale).toInt().coerceAtLeast(42)
            val v = TextView(this).apply {
                text = symbol
                contentDescription = description
                textSize = if (symbol.length > 2) 11f * scale else 20f * scale
                gravity = Gravity.CENTER
                setTextColor(Color.WHITE)
                includeFontPadding = false
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(color)
                    setStroke((1.5f * scale).toInt().coerceAtLeast(1), 0xAAFFFFFF.toInt())
                }
                elevation = 5f * scale
                setOnClickListener {
                    if (openSettings) {
                        startActivity(Intent(this@FloatingControlService, SettingsActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    } else sendJourney(action)
                }
            }
            commandColumn.addView(v, LinearLayout.LayoutParams(size, size).apply {
                topMargin = (3 * scale).toInt()
                bottomMargin = (3 * scale).toInt()
            })
        }
        quickButton("▶", "Bắt đầu hành trình", JourneyService.ACTION_START, 0xFF1769AA.toInt())
        quickButton("■", "Kết thúc hành trình", JourneyService.ACTION_END, 0xFF8A3C43.toInt())
        quickButton("GPS", "Mở cài đặt GPS và nhận diện", "", 0xFF315B83.toInt(), true)
        quickButton("MIC", "Mở cài đặt micro", "", 0xFF526044.toInt(), true)

        val scroller = android.widget.ScrollView(this).apply {
            isVerticalScrollBarEnabled = true
            overScrollMode = View.OVER_SCROLL_IF_CONTENT_SCROLLS
            addView(commandColumn, android.view.ViewGroup.LayoutParams(-1, -2))
        }
        val iconSize = (48 * scale).toInt().coerceAtLeast(40)
        val desiredScrollHeight = commandColumn.childCount * (iconSize + (6 * scale).toInt())
        val maxScrollHeight = (480 * resources.displayMetrics.density).toInt()
        root.addView(scroller, LinearLayout.LayoutParams((iconSize + (8 * scale).toInt()), desiredScrollHeight.coerceAtMost(maxScrollHeight)))
        val type = if (Build.VERSION.SDK_INT >= 26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY else WindowManager.LayoutParams.TYPE_PHONE
        val lp = WindowManager.LayoutParams(WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT, type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT).apply {
            gravity = Gravity.TOP or Gravity.START
            x = prefs.getInt("float_x", 24); y = prefs.getInt("float_y", 180)
        }
        var downX = 0f; var downY = 0f; var originX = 0; var originY = 0
        dragHandle.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> { downX = event.rawX; downY = event.rawY; originX = lp.x; originY = lp.y; true }
                MotionEvent.ACTION_MOVE -> { lp.x = originX + (event.rawX - downX).toInt(); lp.y = originY + (event.rawY - downY).toInt(); try { window?.updateViewLayout(root, lp) } catch (_: Exception) {}; true }
                MotionEvent.ACTION_UP -> { prefs.edit().putInt("float_x", lp.x).putInt("float_y", lp.y).apply(); true }
                else -> true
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
