package vn.hieuchao.xe

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.GnssStatus
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import kotlin.math.sqrt

class SettingsActivity : ComponentActivity(), LocationListener, SensorEventListener {
    private val micPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        getSharedPreferences("hieu_chao_xe", MODE_PRIVATE).edit().putBoolean("mic_permission_granted", granted).apply()
        micGranted = granted
    }
    private val prefs by lazy { getSharedPreferences("hieu_chao_xe", MODE_PRIVATE) }
    private lateinit var locations: LocationManager
    private lateinit var sensors: SensorManager
    private var liveSpeed by mutableFloatStateOf(0f)
    private var liveAccuracy by mutableFloatStateOf(0f)
    private var liveAccel by mutableFloatStateOf(0f)
    private var satellites by mutableIntStateOf(0)
    private var gpsFix by mutableStateOf(false)
    private var micLevel by mutableFloatStateOf(0f)
    private var micMeasuring by mutableStateOf(false)
    private var micMessage by mutableStateOf("Chưa đo micro")
    private var micGranted by mutableStateOf(false)
    private var gnssCallback: GnssStatus.Callback? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        locations = getSystemService(LOCATION_SERVICE) as LocationManager
        sensors = getSystemService(SENSOR_SERVICE) as SensorManager
        micGranted = checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(primary = Color(0xFF80B7FF))) {
                var volume by remember { mutableFloatStateOf(prefs.getFloat("volume", 1f)) }
                var gps by remember { mutableFloatStateOf(prefs.getFloat("gps_threshold", 8f)) }
                var accel by remember { mutableFloatStateOf(prefs.getFloat("accel_threshold", 1.8f)) }
                var gpsEnabled by remember { mutableStateOf(prefs.getBoolean("gps_detection_enabled", true)) }
                var accelEnabled by remember { mutableStateOf(prefs.getBoolean("accel_detection_enabled", true)) }
                var micSensitivity by remember { mutableFloatStateOf(prefs.getFloat("mic_sensitivity", 0.55f)) }
                var size by remember { mutableFloatStateOf(prefs.getFloat("float_size", 1.25f)) }
                var alpha by remember { mutableFloatStateOf(prefs.getFloat("float_alpha", 0.96f)) }
                var color by remember { mutableIntStateOf(prefs.getInt("float_color", 0xF01D2938.toInt())) }
                var icon by remember { mutableIntStateOf(prefs.getInt("float_icon", 0)) }
                val icons = listOf("▶ ■", "●", "🚗", "🎙")
                val colors = listOf(0xDD202833.toInt(), 0xDD263D65.toInt(), 0xDD234B3A.toInt(), 0xDDB04A20.toInt())
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Cài đặt HieuChaoXe", style = MaterialTheme.typography.headlineSmall)
                    Text("Âm thanh thông báo", style = MaterialTheme.typography.titleLarge)
                    Text("Âm lượng đọc: ${(volume * 100).toInt()}%")
                    Slider(value = volume, onValueChange = { volume = it; prefs.edit().putFloat("volume", it).apply() }, valueRange = 0.1f..1f)

                    Text("Nhận diện hành trình", style = MaterialTheme.typography.titleLarge)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) { Text("Nhận diện bằng GPS"); Text("Tắt để giảm hao pin", style = MaterialTheme.typography.bodySmall) }
                        Switch(checked = gpsEnabled, onCheckedChange = { gpsEnabled = it; prefs.edit().putBoolean("gps_detection_enabled", it).apply(); sendDetectionRefresh(); refreshSensors(gpsEnabled, accelEnabled) })
                    }
                    Text("Ngưỡng tốc độ GPS: ${gps.toInt()} km/h")
                    Slider(value = gps, onValueChange = { gps = it; prefs.edit().putFloat("gps_threshold", it).apply() }, valueRange = 3f..30f)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) { Text("Nhận diện bằng gia tốc"); Text("Tắt để ngừng dùng cảm biến gia tốc", style = MaterialTheme.typography.bodySmall) }
                        Switch(checked = accelEnabled, onCheckedChange = { accelEnabled = it; prefs.edit().putBoolean("accel_detection_enabled", it).apply(); sendDetectionRefresh(); refreshSensors(gpsEnabled, accelEnabled) })
                    }
                    Text("Ngưỡng gia tốc: ${"%.1f".format(accel)} m/s²")
                    Slider(value = accel, onValueChange = { accel = it; prefs.edit().putFloat("accel_threshold", it).apply() }, valueRange = 0.5f..5f)
                    Card {
                        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Text("Trạng thái cảm biến trực tiếp", style = MaterialTheme.typography.titleMedium)
                            Text("GPS: ${if (gpsFix) "Đã có vị trí" else "Đang chờ tín hiệu"}")
                            Text("Tốc độ: ${"%.1f".format(liveSpeed)} km/h   •   Độ chính xác: ${if (gpsFix) "±${liveAccuracy.toInt()} m" else "—"}")
                            Text("Vệ tinh: ${if (satellites > 0) satellites.toString() else "Chưa có dữ liệu"}")
                            Text("Gia tốc hiện tại: ${"%.2f".format(liveAccel)} m/s²")
                            Text("Dữ liệu trực tiếp chỉ cập nhật khi màn hình cài đặt mở và quyền/vị trí thiết bị cho phép.", style = MaterialTheme.typography.bodySmall)
                        }
                    }

                    Text("Micro – đo mức âm thanh", style = MaterialTheme.typography.titleLarge)
                    Text(if (micGranted) "Đã cấp quyền micro." else "Chưa cấp quyền micro.")
                    OutlinedButton(onClick = { if (micGranted) micMessage = "Quyền micro đã được cấp." else micPermission.launch(Manifest.permission.RECORD_AUDIO) }, modifier = Modifier.fillMaxWidth()) {
                        Text(if (micGranted) "Kiểm tra quyền micro" else "Cấp quyền micro")
                    }
                    Text("Mức âm thanh: ${micLevel.toInt()}%")
                    LinearProgressIndicator(progress = { (micLevel / 100f).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
                    Text(micMessage, style = MaterialTheme.typography.bodySmall)
                    Button(onClick = { measureMicrophone() }, enabled = micGranted && !micMeasuring, modifier = Modifier.fillMaxWidth()) {
                        Text(if (micMeasuring) "Đang đo trong 3 giây…" else "Đo micro 3 giây")
                    }
                    Text("Độ nhạy phát hiện: ${(micSensitivity * 100).toInt()}%")
                    Slider(value = micSensitivity, onValueChange = { micSensitivity = it; prefs.edit().putFloat("mic_sensitivity", it).apply() }, valueRange = 0.1f..1f)
                    Text("Bản này đã có cấp quyền và đo mức âm thanh micro khi bấm nút. Chưa có bộ học/lưu mẫu tiếng đóng cửa hoặc tiếng cài dây và chưa tự phát lệnh theo mẫu; không dùng âm thanh để kết luận chắc chắn khách đã thắt dây.", style = MaterialTheme.typography.bodySmall)

                    Text("Nút điều khiển nổi", style = MaterialTheme.typography.titleLarge)
                    Text("Biểu tượng")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        icons.forEachIndexed { i, label ->
                            FilterChip(selected = icon == i, onClick = { icon = i; prefs.edit().putInt("float_icon", i).apply() }, label = { Text(label) })
                        }
                    }
                    Text("Kích thước: ${(size * 100).toInt()}%")
                    Slider(value = size, onValueChange = { size = it }, valueRange = 0.85f..1.8f, onValueChangeFinished = {
                        prefs.edit().putFloat("float_size", size).apply(); refreshFloatingPanel()
                    })
                    Text("Độ trong suốt: ${(alpha * 100).toInt()}%")
                    Slider(value = alpha, onValueChange = { alpha = it; prefs.edit().putFloat("float_alpha", it).apply() }, valueRange = 0.35f..1f, onValueChangeFinished = { refreshFloatingPanel() })
                    Text("Màu nền")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        colors.forEachIndexed { i, value ->
                            FilterChip(selected = color == value, onClick = { color = value; prefs.edit().putInt("float_color", value).apply(); refreshFloatingPanel() }, label = { Text(listOf("Than", "Xanh", "Lục", "Cam")[i]) })
                        }
                    }
                    Text("Bảng nổi: các câu lệnh hiển thị theo đúng thứ tự trong danh sách thông báo. Giữ thanh kéo ở mép trên để di chuyển bảng.")
                    OutlinedButton(onClick = { finish() }, modifier = Modifier.fillMaxWidth()) { Text("Đóng cài đặt") }
                }
            }
        }
    }

    private fun measureMicrophone() {
        if (micMeasuring || !micGranted) return
        micMeasuring = true
        micMessage = "Đang đo âm thanh xung quanh…"
        Thread {
            var recorder: AudioRecord? = null
            try {
                val rate = 16000
                val min = AudioRecord.getMinBufferSize(rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
                recorder = AudioRecord(MediaRecorder.AudioSource.MIC, rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, maxOf(min, rate / 2))
                if (recorder.state != AudioRecord.STATE_INITIALIZED) throw IllegalStateException("Không khởi tạo được micro")
                val data = ShortArray(1024)
                var total = 0.0
                var count = 0
                recorder.startRecording()
                val until = System.currentTimeMillis() + 3000L
                while (System.currentTimeMillis() < until) {
                    val n = recorder.read(data, 0, data.size)
                    if (n > 0) {
                        var sum = 0.0
                        for (i in 0 until n) sum += data[i].toDouble() * data[i].toDouble()
                        val rms = sqrt(sum / n) / 32768.0
                        total += rms; count++
                    }
                }
                val measured = if (count > 0) ((total / count) * 1000.0).toFloat().coerceIn(0f, 100f) else 0f
                runOnUiThread {
                    micLevel = measured
                    prefs.edit().putFloat("mic_noise_floor", measured).apply()
                    micMessage = "Đã đo xong. Mức nền đã lưu để tham khảo; hãy đo trong cabin yên tĩnh."
                    micMeasuring = false
                }
            } catch (e: Exception) {
                runOnUiThread { micMessage = "Không đo được micro: ${e.message ?: "lỗi thiết bị"}"; micMeasuring = false }
            } finally {
                try { recorder?.stop() } catch (_: Exception) {}
                recorder?.release()
            }
        }.start()
    }

    @SuppressLint("MissingPermission")
    private fun refreshSensors(gps: Boolean, accel: Boolean) {
        try { locations.removeUpdates(this) } catch (_: Exception) {}
        try { gnssCallback?.let { if (Build.VERSION.SDK_INT >= 24) locations.unregisterGnssStatusCallback(it) } } catch (_: Exception) {}
        gnssCallback = null
        sensors.unregisterListener(this)
        if (gps && (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
                    checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED)) {
            try {
                locations.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000L, 0f, this)
                if (Build.VERSION.SDK_INT >= 24) {
                    val callback = object : GnssStatus.Callback() {
                        override fun onSatelliteStatusChanged(status: GnssStatus) {
                            var used = 0
                            for (i in 0 until status.satelliteCount) if (status.usedInFix(i)) used++
                            satellites = used
                        }
                    }
                    gnssCallback = callback
                    locations.registerGnssStatusCallback(callback, android.os.Handler(mainLooper))
                }
            } catch (_: Exception) {}
        }
        if (accel) sensors.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION)?.let {
            sensors.registerListener(this, it, SensorManager.SENSOR_DELAY_NORMAL)
        }
    }

    private fun refreshFloatingPanel() {
        if (prefs.getBoolean("floating", false) && Settings.canDrawOverlays(this)) {
            val i = Intent(this, FloatingControlService::class.java).setAction(FloatingControlService.ACTION_SHOW)
            if (Build.VERSION.SDK_INT >= 26) startForegroundService(i) else startService(i)
        }
    }

    private fun sendDetectionRefresh() {
        if (prefs.getBoolean("auto", false)) {
            val i = Intent(this, JourneyService::class.java).setAction(JourneyService.ACTION_REFRESH_DETECTION)
            if (Build.VERSION.SDK_INT >= 26) startForegroundService(i) else startService(i)
        }
    }

    override fun onResume() {
        super.onResume()
        refreshSensors(prefs.getBoolean("gps_detection_enabled", true), prefs.getBoolean("accel_detection_enabled", true))
    }
    override fun onPause() {
        refreshSensors(false, false)
        super.onPause()
    }
    override fun onLocationChanged(location: Location) {
        gpsFix = true
        liveSpeed = if (location.hasSpeed()) location.speed * 3.6f else 0f
        liveAccuracy = if (location.hasAccuracy()) location.accuracy else 0f
    }
    override fun onSensorChanged(event: SensorEvent?) {
        if (event == null || event.values.size < 3) return
        liveAccel = sqrt(event.values[0] * event.values[0] + event.values[1] * event.values[1] + event.values[2] * event.values[2])
    }
    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
    override fun onProviderEnabled(provider: String) {}
    override fun onProviderDisabled(provider: String) { if (provider == LocationManager.GPS_PROVIDER) gpsFix = false }
    override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
}
