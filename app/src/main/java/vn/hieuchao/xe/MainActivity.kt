package vn.hieuchao.xe

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.speech.tts.TextToSpeech
import android.speech.tts.Voice
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

data class Announcement(val id: Long, val title: String, val phrase: String, val enabled: Boolean = true, val icon: String = "")

class MainActivity : ComponentActivity(), TextToSpeech.OnInitListener {
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var voiceList by mutableStateOf<List<Voice>>(emptyList())
    private val prefs by lazy { getSharedPreferences("hieu_chao_xe", Context.MODE_PRIVATE) }
    private val permissionLauncher = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tts = TextToSpeech(this, this)
        val permissions = mutableListOf<String>()
        if (Build.VERSION.SDK_INT >= 31) permissions.add(Manifest.permission.BLUETOOTH_CONNECT)
        if (Build.VERSION.SDK_INT >= 33) permissions.add(Manifest.permission.POST_NOTIFICATIONS)
        if (permissions.isNotEmpty()) permissionLauncher.launch(permissions.toTypedArray())
        setContent { HieuChaoXeScreen() }
    }

    override fun onResume() {
        super.onResume()
        if (prefs.getBoolean("floating", false) && Settings.canDrawOverlays(this)) {
            val intent = Intent(this, FloatingControlService::class.java).setAction(FloatingControlService.ACTION_SHOW)
            if (Build.VERSION.SDK_INT >= 26) startForegroundService(intent) else startService(intent)
        }
    }

    override fun onInit(status: Int) {
        ttsReady = status == TextToSpeech.SUCCESS
        if (ttsReady) {
            tts?.language = Locale("vi", "VN")
            voiceList = tts?.voices?.filter { it.locale.language == "vi" }?.sortedBy { it.name } ?: emptyList()
            applySpeechSettings()
        }
    }

    private fun applySpeechSettings() {
        val engine = tts ?: return
        engine.setSpeechRate(prefs.getFloat("rate", 0.95f))
        engine.setPitch(prefs.getFloat("pitch", 1.0f))
        val name = prefs.getString("voice", null)
        voiceList.firstOrNull { it.name == name }?.let { engine.voice = it }
    }

    private fun speak(text: String) {
        if (!ttsReady) return
        applySpeechSettings()
        val volume = prefs.getFloat("volume", 1f).coerceIn(0.1f, 1f)
        val params = android.os.Bundle().apply { putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, volume) }
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, params, "hcx-" + System.currentTimeMillis())
    }

    private fun loadAnnouncements(): MutableList<Announcement> {
        val raw = prefs.getString("announcements", null)
        if (raw != null) return try {
            val arr = JSONArray(raw)
            MutableList(arr.length()) { i -> arr.getJSONObject(i).let {
                Announcement(it.getLong("id"), it.getString("title"), it.getString("phrase"), it.optBoolean("enabled", true), it.optString("icon", ""))
            } }
        } catch (_: Exception) { defaults() }
        return defaults()
    }

    private fun defaults() = mutableListOf(
        Announcement(1, "Chào khách", "Xin chào! Rất vui được phục vụ anh chị."),
        Announcement(2, "Thắt dây an toàn", "Anh chị vui lòng thắt dây an toàn trong suốt hành trình để bảo vệ bản thân và chấp hành đúng quy định giao thông ạ!"),
        Announcement(3, "Bắt đầu di chuyển", "Chúng ta bắt đầu di chuyển ạ! Nếu cần điều chỉnh nhiệt độ trong xe, anh chị cứ trao đổi với em nhé!"),
        Announcement(4, "Kiểm tra cửa", "Mời anh chị kiểm tra cửa xe đã đóng an toàn."),
        Announcement(5, "Giữ trật tự", "Mong anh chị giữ không gian thoải mái trên xe."),
        Announcement(6, "Xe đang chạy", "Xe đang di chuyển, vui lòng không mở cửa."),
        Announcement(7, "Sắp đến nơi", "Chúng ta sắp tới nơi rồi ạ!"),
        Announcement(8, "Kiểm tra hành lý", "Anh chị nhớ kiểm tra hành lý trước khi xuống xe."),
        Announcement(9, "Xuống xe an toàn", "Khi xuống xe, anh chị vui lòng xuống phía cửa bên phải và chú ý quan sát các phương tiện xung quanh để đảm bảo an toàn ạ!"),
        Announcement(10, "Cảm ơn", "Cảm ơn anh chị đã lựa chọn chuyến xe."),
        Announcement(11, "Tạm biệt", "Chúc anh chị một ngày tốt lành!")
    )

    private fun saveAnnouncements(list: List<Announcement>) {
        val arr = JSONArray()
        list.forEach { arr.put(JSONObject().put("id", it.id).put("title", it.title).put("phrase", it.phrase).put("enabled", it.enabled).put("icon", it.icon)) }
        prefs.edit().putString("announcements", arr.toString()).apply()
    }

    @Composable
    private fun HieuChaoXeScreen() {
        var announcements by remember { mutableStateOf(loadAnnouncements()) }
        var editing by remember { mutableStateOf<Announcement?>(null) }
        var adding by remember { mutableStateOf(false) }
        var title by remember { mutableStateOf("") }
        var phrase by remember { mutableStateOf("") }
        var chosenIcon by remember { mutableStateOf("🔔") }
        val iconChoices = listOf("👋", "🛡️", "🚦", "🚪", "🤫", "🚗", "📍", "🧳", "🚶", "💐", "🙋", "🔔", "🎤", "🔊", "⭐", "❤️", "☀️", "🌙", "📢", "⚠️", "🎵", "🏁", "🧼", "❄️")
        var rate by remember { mutableFloatStateOf(prefs.getFloat("rate", 0.95f)) }
        var pitch by remember { mutableFloatStateOf(prefs.getFloat("pitch", 1f)) }
        var auto by remember { mutableStateOf(prefs.getBoolean("auto", false)) }
        var floating by remember { mutableStateOf(prefs.getBoolean("floating", false)) }
        var voiceIndex by remember { mutableIntStateOf(0) }
        val selectedVoice = voiceList.firstOrNull { it.name == prefs.getString("voice", null) }
        LaunchedEffect(voiceList) { voiceIndex = voiceList.indexOf(selectedVoice).coerceAtLeast(0) }

        MaterialTheme(colorScheme = darkColorScheme(primary = androidx.compose.ui.graphics.Color(0xFF80B7FF))) {
            Scaffold { padding ->
                LazyColumn(Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    item {
                        Spacer(Modifier.height(12.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("HieuChaoXe", style = MaterialTheme.typography.headlineMedium)
                                Text("Trợ lý thông báo trên xe", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            FilledTonalIconButton(onClick = { startActivity(Intent(this@MainActivity, SettingsActivity::class.java)) }) {
                                Icon(Icons.Default.Settings, "Cài đặt")
                            }
                        }
                    }
                    item {
                        Card(shape = RoundedCornerShape(18.dp)) {
                            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("Điều khiển hành trình", style = MaterialTheme.typography.titleLarge)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(onClick = { startService(JourneyService.ACTION_START) }, modifier = Modifier.weight(1f)) { Text("Bắt đầu") }
                                    OutlinedButton(onClick = { startService(JourneyService.ACTION_END) }, modifier = Modifier.weight(1f)) { Text("Kết thúc") }
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) { Text("Tự động phát khi kết nối Bluetooth"); Text("Không dùng GPS hoặc cảm biến", style = MaterialTheme.typography.bodySmall) }
                                    Switch(checked = auto, onCheckedChange = {
                                        auto = it; prefs.edit().putBoolean("auto", it).putBoolean("vehicle_bluetooth_connected", false).apply()
                                        if (it) startService(JourneyService.ACTION_ENABLE_AUTO) else startService(JourneyService.ACTION_DISABLE_AUTO)
                                    })
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) { Text("Nút điều khiển nổi"); Text("Hiển thị trên ứng dụng khác", style = MaterialTheme.typography.bodySmall) }
                                    Switch(checked = floating, onCheckedChange = {
                                        floating = it; prefs.edit().putBoolean("floating", it).apply()
                                        if (it && !Settings.canDrawOverlays(this@MainActivity)) {
                                            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
                                        } else if (it) {
                                            val overlayIntent = Intent(this@MainActivity, FloatingControlService::class.java).setAction(FloatingControlService.ACTION_SHOW)
                                            if (Build.VERSION.SDK_INT >= 26) startForegroundService(overlayIntent) else startService(overlayIntent)
                                        } else stopService(Intent(this@MainActivity, FloatingControlService::class.java))
                                    })
                                }
                            }
                        }
                    }
                    item {
                        Card(shape = RoundedCornerShape(18.dp)) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Giọng đọc", style = MaterialTheme.typography.titleLarge)
                                Text(if (voiceList.isEmpty()) "Đang tải giọng tiếng Việt hoặc thiết bị chưa cài giọng phù hợp." else "Giọng: ${voiceList.getOrNull(voiceIndex)?.name ?: "Mặc định"}")
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(enabled = voiceList.isNotEmpty(), onClick = {
                                        voiceIndex = (voiceIndex - 1 + voiceList.size) % voiceList.size
                                        prefs.edit().putString("voice", voiceList[voiceIndex].name).apply(); applySpeechSettings(); startService(Intent(this@MainActivity, JourneyService::class.java).setAction(JourneyService.ACTION_REFRESH_SPEECH))
                                    }) { Text("Giọng trước") }
                                    OutlinedButton(enabled = voiceList.isNotEmpty(), onClick = {
                                        voiceIndex = (voiceIndex + 1) % voiceList.size
                                        prefs.edit().putString("voice", voiceList[voiceIndex].name).apply(); applySpeechSettings(); startService(Intent(this@MainActivity, JourneyService::class.java).setAction(JourneyService.ACTION_REFRESH_SPEECH))
                                    }) { Text("Giọng tiếp") }
                                }
                                Text("Tốc độ: ${"%.2f".format(rate)}")
                                Slider(value = rate, onValueChange = { rate = it }, valueRange = 0.65f..1.35f, onValueChangeFinished = { prefs.edit().putFloat("rate", rate).apply(); applySpeechSettings(); startService(Intent(this@MainActivity, JourneyService::class.java).setAction(JourneyService.ACTION_REFRESH_SPEECH)) })
                                Text("Cao độ: ${"%.2f".format(pitch)}")
                                Slider(value = pitch, onValueChange = { pitch = it }, valueRange = 0.7f..1.4f, onValueChangeFinished = { prefs.edit().putFloat("pitch", pitch).apply(); applySpeechSettings(); startService(Intent(this@MainActivity, JourneyService::class.java).setAction(JourneyService.ACTION_REFRESH_SPEECH)) })
                                OutlinedButton(onClick = { speak("Xin chào! Đây là giọng đọc thử của HieuChaoXe.") }) { Icon(Icons.Default.PlayArrow, null); Text("Nghe thử") }
                            }
                        }
                    }
                    item {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Nội dung thông báo", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                            FilledTonalIconButton(onClick = { title = ""; phrase = ""; chosenIcon = "🔔"; adding = true }) { Icon(Icons.Default.Add, "Thêm") }
                        }
                    }
                    items(announcements, key = { it.id }) { item ->
                        Card(shape = RoundedCornerShape(14.dp)) {
                            Column(Modifier.padding(12.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text(item.title, style = MaterialTheme.typography.titleMedium)
                                        Text(item.phrase, style = MaterialTheme.typography.bodyMedium)
                                    }
                                    Switch(checked = item.enabled, onCheckedChange = { value ->
                                        announcements = announcements.map { if (it.id == item.id) it.copy(enabled = value) else it }.toMutableList()
                                        saveAnnouncements(announcements)
                                    })
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    TextButton(onClick = { speak(item.phrase) }, modifier = Modifier.weight(1f)) {
                                        Icon(Icons.Default.PlayArrow, null); Text("Đọc", maxLines = 1)
                                    }
                                    TextButton(onClick = { title = item.title; phrase = item.phrase; chosenIcon = item.icon.ifBlank { defaultAnnouncementIcon(item.title) }; editing = item }, modifier = Modifier.weight(1f)) {
                                        Icon(Icons.Default.Edit, null); Text("Sửa", maxLines = 1)
                                    }
                                    IconButton(
                                        onClick = {
                                            val index = announcements.indexOfFirst { it.id == item.id }
                                            if (index > 0) { val copy = announcements.toMutableList(); val v = copy.removeAt(index); copy.add(index - 1, v); announcements = copy; saveAnnouncements(copy) }
                                        },
                                        enabled = announcements.indexOfFirst { it.id == item.id } > 0,
                                        modifier = Modifier.size(36.dp)
                                    ) { Icon(Icons.Default.KeyboardArrowUp, "Lên") }
                                    IconButton(
                                        onClick = {
                                            val index = announcements.indexOfFirst { it.id == item.id }
                                            if (index in 0 until announcements.lastIndex) { val copy = announcements.toMutableList(); val v = copy.removeAt(index); copy.add(index + 1, v); announcements = copy; saveAnnouncements(copy) }
                                        },
                                        enabled = announcements.indexOfFirst { it.id == item.id } < announcements.lastIndex,
                                        modifier = Modifier.size(36.dp)
                                    ) { Icon(Icons.Default.KeyboardArrowDown, "Xuống") }
                                    IconButton(onClick = { announcements = announcements.filterNot { it.id == item.id }.toMutableList(); saveAnnouncements(announcements) }, modifier = Modifier.size(36.dp)) {
                                        Icon(Icons.Default.Delete, "Xóa")
                                    }
                                }
                                var dragDistance by remember(item.id) { mutableFloatStateOf(0f) }
                                val currentAnnouncements by rememberUpdatedState(announcements)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.DragHandle, "Giữ và kéo để đổi thứ tự", modifier = Modifier
                                        .pointerInput(item.id) {
                                            detectDragGesturesAfterLongPress(
                                                onDrag = { change, amount ->
                                                    change.consume()
                                                    dragDistance += amount.y
                                                    if (dragDistance > 42f || dragDistance < -42f) {
                                                        val latest = currentAnnouncements
                                                        val index = latest.indexOfFirst { it.id == item.id }
                                                        val target = (index + if (dragDistance > 0) 1 else -1).coerceIn(0, latest.lastIndex)
                                                        if (index >= 0 && target != index) {
                                                            val copy = latest.toMutableList()
                                                            val moved = copy.removeAt(index)
                                                            copy.add(target, moved)
                                                            announcements = copy
                                                            saveAnnouncements(copy)
                                                        }
                                                        dragDistance = 0f
                                                    }
                                                },
                                                onDragEnd = { dragDistance = 0f },
                                                onDragCancel = { dragDistance = 0f }
                                            )
                                        })
                                    Text("Giữ biểu tượng kéo để đổi vị trí", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                    item { Spacer(Modifier.height(24.dp)) }
                }
            }
        }
        if (adding || editing != null) {
            AlertDialog(onDismissRequest = { adding = false; editing = null }, title = { Text(if (adding) "Thêm thông báo" else "Sửa thông báo") },
                text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Tên tình huống") })
                    OutlinedTextField(value = phrase, onValueChange = { phrase = it }, label = { Text("Nội dung đọc") }, minLines = 3)
                    Text("Chọn biểu tượng")
                    androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(iconChoices) { candidate ->
                            FilterChip(selected = chosenIcon == candidate, onClick = { chosenIcon = candidate }, label = { Text(candidate, style = MaterialTheme.typography.titleLarge) })
                        }
                    }
                } },
                confirmButton = { TextButton(onClick = {
                    if (title.isNotBlank() && phrase.isNotBlank()) {
                        val old = editing
                        announcements = if (old == null) (announcements + Announcement(System.currentTimeMillis(), title.trim(), phrase.trim(), icon = chosenIcon)).toMutableList()
                        else announcements.map { if (it.id == old.id) it.copy(title = title.trim(), phrase = phrase.trim(), icon = chosenIcon) else it }.toMutableList()
                        saveAnnouncements(announcements)
                    }
                    adding = false; editing = null
                }) { Text("Lưu") } },
                dismissButton = { TextButton(onClick = { adding = false; editing = null }) { Text("Hủy") } })
        }
    }


    private fun defaultAnnouncementIcon(title: String): String {
        val t = title.lowercase(Locale.ROOT)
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

    private fun startService(action: String) {
        val intent = Intent(this, JourneyService::class.java).setAction(action)
        if (Build.VERSION.SDK_INT >= 26) startForegroundService(intent) else startService(intent)
    }

    override fun onDestroy() {
        tts?.stop(); tts?.shutdown(); super.onDestroy()
    }
}
