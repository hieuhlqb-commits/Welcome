package vn.hieuchao.xe

import android.os.Bundle
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.Color

class SettingsActivity : ComponentActivity() {
    private val micPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted -> getSharedPreferences("hieu_chao_xe", MODE_PRIVATE).edit().putBoolean("mic_permission_granted", granted).apply() }
    private val prefs by lazy { getSharedPreferences("hieu_chao_xe", MODE_PRIVATE) }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(primary = Color(0xFF80B7FF))) {
                var volume by remember { mutableFloatStateOf(prefs.getFloat("volume", 1f)) }
                var gps by remember { mutableFloatStateOf(prefs.getFloat("gps_threshold", 8f)) }
                var accel by remember { mutableFloatStateOf(prefs.getFloat("accel_threshold", 1.8f)) }
                var gpsEnabled by remember { mutableStateOf(prefs.getBoolean("gps_detection_enabled", true)) }
                var accelEnabled by remember { mutableStateOf(prefs.getBoolean("accel_detection_enabled", true)) }
                var micGranted by remember { mutableStateOf(checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) }
                var size by remember { mutableFloatStateOf(prefs.getFloat("float_size", 1.25f)) }
                var alpha by remember { mutableFloatStateOf(prefs.getFloat("float_alpha", 0.96f)) }
                var color by remember { mutableIntStateOf(prefs.getInt("float_color", 0xF01D2938.toInt())) }
                var icon by remember { mutableIntStateOf(prefs.getInt("float_icon", 0)) }
                val icons = listOf("▶ ■", "●", "🚗", "🎙")
                val colors = listOf(0xDD202833.toInt(), 0xDD263D65.toInt(), 0xDD234B3A.toInt(), 0xDDB04A20.toInt())
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Cài đặt HieuChaoXe", style = MaterialTheme.typography.headlineSmall)
                        Text("Âm thanh", style = MaterialTheme.typography.titleLarge)
                        Text("Âm lượng đọc: ${(volume * 100).toInt()}%")
                        Slider(value = volume, onValueChange = { volume = it; prefs.edit().putFloat("volume", it).apply() }, valueRange = 0.1f..1f)
                        Text("Nhận diện hành trình", style = MaterialTheme.typography.titleLarge)
                        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Text("Nhận diện bằng GPS"); Text("Tắt để giảm sử dụng GPS", style = MaterialTheme.typography.bodySmall) }; Switch(checked = gpsEnabled, onCheckedChange = { gpsEnabled = it; prefs.edit().putBoolean("gps_detection_enabled", it).apply(); sendDetectionRefresh() }) }
                        Text("Ngưỡng tốc độ GPS: ${gps.toInt()} km/h")
                        Slider(value = gps, onValueChange = { gps = it; prefs.edit().putFloat("gps_threshold", it).apply() }, valueRange = 3f..30f)
                        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Text("Nhận diện bằng gia tốc"); Text("Tắt để ngừng dùng cảm biến gia tốc", style = MaterialTheme.typography.bodySmall) }; Switch(checked = accelEnabled, onCheckedChange = { accelEnabled = it; prefs.edit().putBoolean("accel_detection_enabled", it).apply(); sendDetectionRefresh() }) }
                        Text("Ngưỡng gia tốc: ${"%.1f".format(accel)} m/s²")
                        Slider(value = accel, onValueChange = { accel = it; prefs.edit().putFloat("accel_threshold", it).apply() }, valueRange = 0.5f..5f)
                        Text("Micro và nhận diện âm thanh", style = MaterialTheme.typography.titleLarge)
                        Text(if (micGranted) "Đã cấp quyền micro trên thiết bị." else "Chưa cấp quyền micro.")
                        OutlinedButton(onClick = { if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) micGranted = true else micPermission.launch(Manifest.permission.RECORD_AUDIO) }, modifier = Modifier.fillMaxWidth()) { Text(if (micGranted) "Kiểm tra quyền micro" else "Cấp quyền micro") }
                        Text("Quyền micro chỉ là bước chuẩn bị. Bản hiện tại chưa có bộ thu mẫu, lưu mẫu và đối chiếu âm thanh; vì vậy chưa tự nhận diện tiếng đóng cửa hoặc tiếng cài dây. Không tự bật micro nền khi chưa có chức năng và sự đồng ý rõ ràng.", style = MaterialTheme.typography.bodySmall)
                        Text("Nút điều khiển nổi", style = MaterialTheme.typography.titleLarge)
                        Text("Biểu tượng")
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            icons.forEachIndexed { i, label -> FilterChip(selected = icon == i, onClick = { icon = i; prefs.edit().putInt("float_icon", i).apply() }, label = { Text(label) }) }
                        }
                        Text("Kích thước: ${(size * 100).toInt()}%")
                        Slider(value = size, onValueChange = { size = it }, valueRange = 0.85f..1.8f, onValueChangeFinished = {
                            prefs.edit().putFloat("float_size", size).apply()
                            if (prefs.getBoolean("floating", false) && Settings.canDrawOverlays(this@SettingsActivity)) {
                                val refresh = Intent(this@SettingsActivity, FloatingControlService::class.java).setAction(FloatingControlService.ACTION_SHOW)
                                if (Build.VERSION.SDK_INT >= 26) startForegroundService(refresh) else startService(refresh)
                            }
                        })
                        Text("Độ trong suốt: ${(alpha * 100).toInt()}%")
                        Slider(value = alpha, onValueChange = { alpha = it; prefs.edit().putFloat("float_alpha", it).apply() }, valueRange = 0.35f..1f)
                        Text("Màu nền")
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            colors.forEachIndexed { i, value -> FilterChip(selected = color == value, onClick = { color = value; prefs.edit().putInt("float_color", value).apply() }, label = { Text(listOf("Than", "Xanh", "Lục", "Cam")[i]) }) }
                        }
                        Text("Vị trí nút nổi có thể kéo trực tiếp trên màn hình. Thứ tự thông báo có thể thay đổi bằng nút mũi tên Lên/Xuống ở từng thẻ.")
                        Text("Micro và nhận diện dây an toàn/cửa xe: chưa bật nhận diện âm thanh trong bản này. Không dùng micro để kết luận chắc chắn khách đã thắt dây.")
                        OutlinedButton(onClick = { finish() }, modifier = Modifier.fillMaxWidth()) { Text("Đóng cài đặt") }
                    }
            }
        }
    }

    private fun sendDetectionRefresh() {
        if (prefs.getBoolean("auto", false)) {
            val intent = Intent(this, JourneyService::class.java).setAction(JourneyService.ACTION_REFRESH_DETECTION)
            if (Build.VERSION.SDK_INT >= 26) startForegroundService(intent) else startService(intent)
        }
    }
}
