package vn.hieuchao.xe

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

class SettingsActivity:ComponentActivity(){
 private val prefs by lazy{getSharedPreferences("hieu_chao_xe",MODE_PRIVATE)}
 override fun onCreate(savedInstanceState:Bundle?){super.onCreate(savedInstanceState)
  setContent{
   MaterialTheme(colorScheme=darkColorScheme(primary=Color(0xFF80B7FF))){
    var volume by remember{mutableFloatStateOf(prefs.getFloat("volume",1f))}
    var size by remember{mutableFloatStateOf(prefs.getFloat("float_size",1.25f))}
    var alpha by remember{mutableFloatStateOf(prefs.getFloat("float_alpha",0.96f))}
    var color by remember{mutableIntStateOf(prefs.getInt("float_color",0xF01D2938.toInt()))}
    var icon by remember{mutableIntStateOf(prefs.getInt("float_icon",0))}
    var auto by remember{mutableStateOf(prefs.getBoolean("auto",false))}
    val icons=listOf("▶ ■","●","🚗","🎙")
    val colors=listOf(0xDD202833.toInt(),0xDD263D65.toInt(),0xDD234B3A.toInt(),0xDDB04A20.toInt())
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
     Text("Cài đặt HieuChaoXe",style=MaterialTheme.typography.headlineSmall)
     Text("Âm thanh thông báo",style=MaterialTheme.typography.titleLarge)
     Text("Âm lượng đọc: ${(volume*100).toInt()}%")
     Slider(value=volume,onValueChange={volume=it;prefs.edit().putFloat("volume",it).apply()},valueRange=0.1f..1f)
     Text("Tự động phát khi kết nối Bluetooth",style=MaterialTheme.typography.titleLarge)
     Text("Khi điện thoại kết nối Bluetooth với xe, ứng dụng phát lời chào và câu nhắc thắt dây an toàn đã bật. Không sử dụng GPS, micro hay cảm biến.")
     Row(verticalAlignment=Alignment.CenterVertically){
      Text("Tự động phát",modifier=Modifier.weight(1f))
      Switch(checked=auto,onCheckedChange={enabled->
       auto=enabled;prefs.edit().putBoolean("auto",enabled).putBoolean("vehicle_bluetooth_connected",false).apply()
       val i=Intent(this@SettingsActivity,JourneyService::class.java).setAction(if(enabled)JourneyService.ACTION_ENABLE_AUTO else JourneyService.ACTION_DISABLE_AUTO)
       if(Build.VERSION.SDK_INT>=26)startForegroundService(i)else startService(i)
      })
     }
     Text("Nút điều khiển nổi",style=MaterialTheme.typography.titleLarge)
     Text("Biểu tượng")
     Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){icons.forEachIndexed{i,label->FilterChip(selected=icon==i,onClick={icon=i;prefs.edit().putInt("float_icon",i).apply();refreshFloatingPanel()},label={Text(label)})}}
     Text("Kích thước: ${(size*100).toInt()}%")
     Slider(value=size,onValueChange={size=it},valueRange=0.85f..1.8f,onValueChangeFinished={prefs.edit().putFloat("float_size",size).apply();refreshFloatingPanel()})
     Text("Độ trong suốt: ${(alpha*100).toInt()}%")
     Slider(value=alpha,onValueChange={alpha=it;prefs.edit().putFloat("float_alpha",it).apply()},valueRange=0.35f..1f,onValueChangeFinished={refreshFloatingPanel()})
     Text("Màu nền")
     Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){colors.forEachIndexed{i,value->FilterChip(selected=color==value,onClick={color=value;prefs.edit().putInt("float_color",value).apply();refreshFloatingPanel()},label={Text(listOf("Than","Xanh","Lục","Cam")[i])})}}
     Text("Bảng nổi giữ nguyên thứ tự câu thông báo ở màn hình chính. Giữ thanh kéo phía trên để di chuyển.")
     OutlinedButton(onClick={finish()},modifier=Modifier.fillMaxWidth()){Text("Đóng cài đặt")}
    }
   }
  }
 }
 private fun refreshFloatingPanel(){
  if(prefs.getBoolean("floating",false)&&Settings.canDrawOverlays(this)){
   val i=Intent(this,FloatingControlService::class.java).setAction(FloatingControlService.ACTION_SHOW)
   if(Build.VERSION.SDK_INT>=26)startForegroundService(i)else startService(i)
  }
 }
}