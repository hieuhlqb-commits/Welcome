package vn.hieuchao.xe

import android.os.Bundle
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
    private val prefs by lazy { getSharedPreferences("hieu_chao_xe", MODE_PRIVATE) }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(primary = Color(0xFF80B7FF))) {
                var volume by remember { mutableFloatStateOf(prefs.getFloat("volume", 1f)) }
                var gps by remember { mutableFloatStateOf(prefs.getFloat("gps_threshold", 8f)) }
                var accel by remember { mutableFloatStateOf(prefs.getFloat("accel_threshold", 1.8f)) }
                var size by remember { mutableFloatStateOf(prefs.getFloat("float_size", 1f)) }
                var alpha by remember { mutableFloatStateOf(prefs.getFloat("float_alpha", 0.88f)) }
                var color by remember { mutableIntStateOf(prefs.getInt("float_color", 0xDD202833.toInt())) }
                var icon by remember { mutableIntStateOf(prefs.getInt("float_icon", 0)) }
                val icons = listOf("▶ ■", "●", "🚗", "🎙")
                val colors = listOf(0xDD202833.toInt(), 0xDD263D65.toInt(), 0xDD234B3A.toInt(), 0xDDB04A20.toInt())
                Scaffold(topBar = { TopAppBar(title = { Text("Cài đặt HieuChaoXe") }) }) { padding ->
                    Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Âm thanh", style = MaterialTheme.typography.titleLarge)
                        Text("Âm lượng đọc: ${(volume * 100).toInt()}%")
                        Slider(value = volume, onValueChange = { volume = it; prefs.edit().putFloat("volume", it).apply() }, valueRange = 0.1f..1f)
                        Text("Nhận diện hành trình", style = MaterialTheme.typography.titleLarge)
                        Text("Ngưỡng tốc độ GPS: ${gps.toInt()} km/h")
                        Slider(value = gps, onValueChange = { gps = it; prefs.edit().putFloat("gps_threshold", it).apply() }, valueRange = 3f..30f)
                        Text("Ngưỡng gia tốc: ${"%.1f".format(accel)} m/s²")
                        Slider(value = accel, onValueChange = { accel = it; prefs.edit().putFloat("accel_threshold", it).apply() }, valueRange = 0.5f..5f)
                        Text("Nút điều khiển nổi", style = MaterialTheme.typography.titleLarge)
                        Text("Biểu tượng")
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            icons.forEachIndexed { i, label -> FilterChip(selected = icon == i, onClick = { icon = i; prefs.edit().putInt("float_icon", i).apply() }, label = { Text(label) }) }
                        }
                        Text("Kích thước: ${(size * 100).toInt()}%")
                        Slider(value = size, onValueChange = { size = it; prefs.edit().putFloat("float_size", it).apply() }, valueRange = 0.65f..1.6f)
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
    }
}
