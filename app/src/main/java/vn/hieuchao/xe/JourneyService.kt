package vn.hieuchao.xe

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import org.json.JSONArray
import java.util.Locale

class JourneyService : Service(), TextToSpeech.OnInitListener {
 companion object {
  const val ACTION_START="vn.hieuchao.xe.START"
  const val ACTION_END="vn.hieuchao.xe.END"
  const val ACTION_ENABLE_AUTO="vn.hieuchao.xe.AUTO_ON"
  const val ACTION_DISABLE_AUTO="vn.hieuchao.xe.AUTO_OFF"
  const val ACTION_SPEAK="vn.hieuchao.xe.SPEAK"
  const val ACTION_REFRESH_SPEECH="vn.hieuchao.xe.REFRESH_SPEECH"
  const val ACTION_REFRESH_DETECTION="vn.hieuchao.xe.REFRESH_DETECTION"
  const val ACTION_BT_CONNECTED="vn.hieuchao.xe.BT_CONNECTED"
  const val EXTRA_TEXT="announcement_text"
  private const val CHANNEL="hieu_chao_journey"
 }
 private var tts:TextToSpeech?=null
 private var ttsReady=false
 private var tripActive=false
 private val queue=ArrayDeque<String>()
 private val handler=Handler(Looper.getMainLooper())
 private var focusRequest:AudioFocusRequest?=null

 override fun onCreate(){
  super.onCreate()
  createChannel()
  startForeground(7,notification("Đang chờ kết nối Bluetooth với xe"))
  tts=TextToSpeech(this,this)
 }
 override fun onStartCommand(intent:Intent?,flags:Int,startId:Int):Int{
  when(intent?.action){
   ACTION_START->{tripActive=true;speak("Chúng ta bắt đầu di chuyển ạ! Nếu cần điều chỉnh nhiệt độ trong xe, anh chị cứ trao đổi với em nhé!")}
   ACTION_END->{if(tripActive)speak("Anh chị nhớ kiểm tra hành lý trước khi xuống xe. Khi xuống xe, anh chị vui lòng xuống phía cửa bên phải và chú ý quan sát các phương tiện xung quanh để đảm bảo an toàn ạ! Cảm ơn anh chị đã lựa chọn chuyến xe. Chúc anh chị một ngày tốt lành!");tripActive=false}
   ACTION_ENABLE_AUTO->{getSharedPreferences("hieu_chao_xe",MODE_PRIVATE).edit().putBoolean("auto",true).apply();updateNotification("Đang chờ Bluetooth kết nối với xe")}
   ACTION_DISABLE_AUTO->{getSharedPreferences("hieu_chao_xe",MODE_PRIVATE).edit().putBoolean("auto",false).apply();queue.clear();updateNotification("Đã tắt tự động phát")}
   ACTION_BT_CONNECTED->{if(autoEnabled()){handler.removeCallbacksAndMessages(null);handler.postDelayed({playConnectionAnnouncements()},1400L)}}
   ACTION_SPEAK->intent.getStringExtra(EXTRA_TEXT)?.takeIf{it.isNotBlank()}?.let{ speak(it) }
   ACTION_REFRESH_SPEECH->if(ttsReady)tts?.let{applySpeechSettings(it)}
   ACTION_REFRESH_DETECTION->updateNotification(if(autoEnabled())"Đang chờ Bluetooth kết nối với xe" else "Tự động đang tắt")
  }
  return START_STICKY
 }
 private fun autoEnabled()=getSharedPreferences("hieu_chao_xe",MODE_PRIVATE).getBoolean("auto",false)
 private fun playConnectionAnnouncements(){
  if(!autoEnabled())return
  val selected=mutableListOf<String>()
  val raw=getSharedPreferences("hieu_chao_xe",MODE_PRIVATE).getString("announcements",null)
  if(raw!=null)try{
   val arr=JSONArray(raw)
   for(i in 0 until arr.length()){
    val item=arr.getJSONObject(i)
    if(!item.optBoolean("enabled",true))continue
    val title=item.optString("title").lowercase(Locale.ROOT)
    if("chào" in title || "thắt dây" in title || "dây an toàn" in title){
     val phrase=item.optString("phrase").trim()
     if(phrase.isNotEmpty())selected.add(phrase)
    }
   }
  }catch(_:Exception){}
  if(selected.isEmpty())selected.add("Xin chào! Rất vui được phục vụ anh chị.")
  queue.clear();queue.addAll(selected.distinct())
  updateNotification("Bluetooth đã kết nối – đang phát lời chào")
  speakNext()
 }
 private fun speak(text:String){queue.clear();queue.addLast(text);speakNext()}
 private fun speakNext(){
  if(queue.isEmpty()||!ttsReady)return
  val engine=tts?:return
  applySpeechSettings(engine);requestAudioFocus()
  val volume=getSharedPreferences("hieu_chao_xe",MODE_PRIVATE).getFloat("volume",1f).coerceIn(0.1f,1f)
  val params=android.os.Bundle().apply{putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME,volume)}
  val result=engine.speak(queue.removeFirst(),TextToSpeech.QUEUE_ADD,params,"hcx-"+System.currentTimeMillis())
  if(result==TextToSpeech.ERROR)updateNotification("Không phát được âm thanh – kiểm tra TTS")
  if(queue.isEmpty())updateNotification("Đã gửi thông báo tới hệ thống âm thanh xe")
 }
 private fun requestAudioFocus(){
  val manager=getSystemService(AUDIO_SERVICE) as AudioManager
  if(Build.VERSION.SDK_INT>=26){
   val attrs=AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build()
   val req=AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK).setAudioAttributes(attrs).setOnAudioFocusChangeListener{}.build()
   focusRequest=req;manager.requestAudioFocus(req)
  }else{
   @Suppress("DEPRECATION")
   manager.requestAudioFocus(null,AudioManager.STREAM_MUSIC,AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
  }
 }
 private fun applySpeechSettings(engine:TextToSpeech){
  val p=getSharedPreferences("hieu_chao_xe",MODE_PRIVATE)
  engine.setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
  engine.setLanguage(Locale("vi","VN"));engine.setSpeechRate(p.getFloat("rate",0.95f));engine.setPitch(p.getFloat("pitch",1f))
  p.getString("voice",null)?.takeIf{it.isNotBlank()}?.let{name->engine.voices?.firstOrNull{it.name==name}?.let{engine.voice=it}}
 }
 override fun onInit(status:Int){
  if(status==TextToSpeech.SUCCESS){
   ttsReady=true
   tts?.let{engine->
    applySpeechSettings(engine)
    engine.setOnUtteranceProgressListener(object:UtteranceProgressListener(){
     override fun onStart(id:String?){}
     override fun onDone(id:String?){handler.post{ speakNext() }}
     @Deprecated("Deprecated in Java")
     override fun onError(id:String?){handler.post{ speakNext() }}
    })
   }
   speakNext()
  }else updateNotification("Không khởi tạo được giọng đọc – kiểm tra cài đặt TTS")
 }
 private fun createChannel(){if(Build.VERSION.SDK_INT>=26)getSystemService(NotificationManager::class.java).createNotificationChannel(NotificationChannel(CHANNEL,"HieuChaoXe",NotificationManager.IMPORTANCE_LOW))}
 private fun notification(message:String):Notification{
  val b=if(Build.VERSION.SDK_INT>=26)Notification.Builder(this,CHANNEL)else Notification.Builder(this)
  return b.setContentTitle("HieuChaoXe").setContentText(message).setSmallIcon(android.R.drawable.ic_dialog_info).build()
 }
 private fun updateNotification(message:String){getSystemService(NotificationManager::class.java).notify(7,notification(message))}
 override fun onDestroy(){
  handler.removeCallbacksAndMessages(null);tts?.stop();tts?.shutdown()
  val manager=getSystemService(AUDIO_SERVICE) as AudioManager
  if(Build.VERSION.SDK_INT>=26)focusRequest?.let{manager.abandonAudioFocusRequest(it)}
  super.onDestroy()
 }
 override fun onBind(intent:Intent?):IBinder?=null
}