package vn.hieuchao.xe

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.IBinder
import android.speech.tts.TextToSpeech
import java.util.Locale

class JourneyService : Service(), LocationListener, TextToSpeech.OnInitListener, SensorEventListener {
    companion object {
        const val ACTION_START = "vn.hieuchao.xe.START"
        const val ACTION_END = "vn.hieuchao.xe.END"
        const val ACTION_ENABLE_AUTO = "vn.hieuchao.xe.AUTO_ON"
        const val ACTION_DISABLE_AUTO = "vn.hieuchao.xe.AUTO_OFF"
        const val ACTION_SPEAK = "vn.hieuchao.xe.SPEAK"
        const val ACTION_REFRESH_SPEECH = "vn.hieuchao.xe.REFRESH_SPEECH"
        const val ACTION_REFRESH_DETECTION = "vn.hieuchao.xe.REFRESH_DETECTION"
        const val EXTRA_TEXT = "announcement_text"
        private const val CHANNEL = "hieu_chao_journey"
    }
    private lateinit var locationManager: LocationManager
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var pendingSpeech: String? = null
    private var auto = false
    private var tripActive = false
    private var lastAnnouncementAt = 0L
    private var lastStartSpeechAt = 0L
    private var lastAccelAt = 0L
    private lateinit var sensorManager: SensorManager

    override fun onCreate() {
        super.onCreate()
        createChannel()
        startForeground(7, notification("Đang chờ điều khiển hành trình"))
        locationManager = getSystemService(LOCATION_SERVICE) as LocationManager
        sensorManager = getSystemService(SENSOR_SERVICE) as SensorManager
        tts = TextToSpeech(this, this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> { tripActive = true; speak("Chúng ta bắt đầu di chuyển ạ! Nếu cần điều chỉnh nhiệt độ trong xe, anh chị cứ trao đổi với em nhé!") }
            ACTION_END -> {
                if (tripActive) {
                    speak("Anh chị nhớ kiểm tra hành lý trước khi xuống xe. Khi xuống xe, anh chị vui lòng xuống phía cửa bên phải và chú ý quan sát các phương tiện xung quanh để đảm bảo an toàn ạ! Cảm ơn anh chị đã lựa chọn chuyến xe. Chúc anh chị một ngày tốt lành!")
                }
                tripActive = false
            }
            ACTION_ENABLE_AUTO -> { auto = true; val p = getSharedPreferences("hieu_chao_xe", MODE_PRIVATE); if (p.getBoolean("gps_detection_enabled", true)) beginLocation(); if (p.getBoolean("accel_detection_enabled", true)) sensorManager.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION)?.let { sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_NORMAL) } }
            ACTION_DISABLE_AUTO -> { auto = false; try { locationManager.removeUpdates(this) } catch (_: Exception) {}; sensorManager.unregisterListener(this) }
            ACTION_REFRESH_DETECTION -> { if (auto) { try { locationManager.removeUpdates(this) } catch (_: Exception) {}; sensorManager.unregisterListener(this); val p = getSharedPreferences("hieu_chao_xe", MODE_PRIVATE); if (p.getBoolean("gps_detection_enabled", true)) beginLocation(); if (p.getBoolean("accel_detection_enabled", true)) sensorManager.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION)?.let { sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_NORMAL) } } }
            ACTION_SPEAK -> intent.getStringExtra(EXTRA_TEXT)?.takeIf { it.isNotBlank() }?.let { speak(it) }
            ACTION_REFRESH_SPEECH -> tts?.let { if (ttsReady) applySpeechSettings(it) }
            ACTION_REFRESH_DETECTION -> { auto = getSharedPreferences("hieu_chao_xe", MODE_PRIVATE).getBoolean("auto", auto); try { locationManager.removeUpdates(this) } catch (_: Exception) {}; sensorManager.unregisterListener(this); val p = getSharedPreferences("hieu_chao_xe", MODE_PRIVATE); if (auto && p.getBoolean("gps_detection_enabled", true)) beginLocation(); if (auto && p.getBoolean("accel_detection_enabled", true)) sensorManager.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION)?.let { sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_NORMAL) } }
        }
        return START_STICKY
    }

    private fun beginLocation() {
        try {
            if (checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION) == android.content.pm.PackageManager.PERMISSION_GRANTED ||
                checkSelfPermission(android.Manifest.permission.ACCESS_COARSE_LOCATION) == android.content.pm.PackageManager.PERMISSION_GRANTED) {
                locationManager.requestLocationUpdates(LocationManager.GPS_PROVIDER, 5000L, 15f, this)
                locationManager.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, 10000L, 30f, this)
            }
        } catch (_: SecurityException) { }
    }

    override fun onLocationChanged(location: Location) {
        if (!auto) return
        val speed = if (location.hasSpeed()) location.speed * 3.6f else 0f
        val prefs = getSharedPreferences("hieu_chao_xe", MODE_PRIVATE)
        if (!prefs.getBoolean("gps_detection_enabled", true)) return
        if (!prefs.getBoolean("gps_detection_enabled", true)) return
        val threshold = prefs.getFloat("gps_threshold", 8f)
        val accelConfirmed = prefs.getBoolean("accel_detection_enabled", true) && speed >= 3f && System.currentTimeMillis() - lastAccelAt < 5000L
        if ((speed >= threshold || accelConfirmed) && !tripActive && System.currentTimeMillis() - lastStartSpeechAt > 120_000L) {
            tripActive = true
            lastStartSpeechAt = System.currentTimeMillis()
            speak("Chúng ta bắt đầu di chuyển ạ!")
        }
        // A brief stop or traffic light never ends a trip. End trip remains a manual action.
    }

    private fun speak(text: String) {
        val now = System.currentTimeMillis()
        if (now - lastAnnouncementAt < 5000L) return
        lastAnnouncementAt = now
        val prefs = getSharedPreferences("hieu_chao_xe", MODE_PRIVATE)
        val engine = tts
        if (!ttsReady || engine == null) {
            pendingSpeech = text
            updateNotification("Đang khởi tạo giọng đọc…")
            return
        }
        applySpeechSettings(engine)
        val volume = prefs.getFloat("volume", 1f).coerceIn(0.1f, 1f)
        val params = android.os.Bundle().apply { putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, volume) }
        engine.speak(text, TextToSpeech.QUEUE_FLUSH, params, "journey-" + now)
        updateNotification(if (tripActive) "Đang trong hành trình" else "Đang chờ điều khiển hành trình")
    }

    private fun applySpeechSettings(engine: TextToSpeech) {
        val prefs = getSharedPreferences("hieu_chao_xe", MODE_PRIVATE)
        engine.setLanguage(Locale("vi", "VN"))
        engine.setSpeechRate(prefs.getFloat("rate", 0.95f))
        engine.setPitch(prefs.getFloat("pitch", 1f))
        val voiceName = prefs.getString("voice", null)
        if (!voiceName.isNullOrBlank()) {
            engine.voices?.firstOrNull { it.name == voiceName }?.let { engine.voice = it }
        }
    }
    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            ttsReady = true
            tts?.let { applySpeechSettings(it) }
            pendingSpeech?.also { pendingSpeech = null; lastAnnouncementAt = 0L; speak(it) }
        }
    }
    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            getSystemService(NotificationManager::class.java).createNotificationChannel(NotificationChannel(CHANNEL, "HieuChaoXe", NotificationManager.IMPORTANCE_LOW))
        }
    }
    private fun notification(message: String): Notification {
        val builder = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this, CHANNEL) else Notification.Builder(this)
        return builder.setContentTitle("HieuChaoXe").setContentText(message).setSmallIcon(android.R.drawable.ic_dialog_info).build()
    }
    private fun updateNotification(message: String) {
        getSystemService(NotificationManager::class.java).notify(7, notification(message))
    }
    override fun onSensorChanged(event: SensorEvent?) {
        if (!auto || !getSharedPreferences("hieu_chao_xe", MODE_PRIVATE).getBoolean("accel_detection_enabled", true) || event == null || event.values.size < 3) return
        val magnitude = kotlin.math.sqrt(event.values[0] * event.values[0] + event.values[1] * event.values[1] + event.values[2] * event.values[2])
        val threshold = getSharedPreferences("hieu_chao_xe", MODE_PRIVATE).getFloat("accel_threshold", 1.8f)
        if (magnitude >= threshold) lastAccelAt = System.currentTimeMillis()
    }
    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
    override fun onProviderEnabled(provider: String) {}
    override fun onProviderDisabled(provider: String) {}
    override fun onStatusChanged(provider: String?, status: Int, extras: android.os.Bundle?) {}
    override fun onDestroy() {
        try { locationManager.removeUpdates(this) } catch (_: Exception) {}
        try { sensorManager.unregisterListener(this) } catch (_: Exception) {}
        tts?.shutdown()
        super.onDestroy()
    }
    override fun onBind(intent: Intent?): IBinder? = null
}
