package vn.hieuchao.xe

import android.bluetooth.BluetoothA2dp
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothProfile
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build

class BluetoothConnectionReceiver : BroadcastReceiver() {
 override fun onReceive(context:Context,intent:Intent){
  val action=intent.action?:return
  val prefs=context.getSharedPreferences("hieu_chao_xe",Context.MODE_PRIVATE)
  if(!prefs.getBoolean("auto",false))return
  val connected=when(action){
   BluetoothDevice.ACTION_ACL_CONNECTED->true
   BluetoothDevice.ACTION_ACL_DISCONNECTED->false
   BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED->intent.getIntExtra(BluetoothProfile.EXTRA_STATE,BluetoothProfile.STATE_DISCONNECTED)==BluetoothProfile.STATE_CONNECTED
   else->return
  }
  val was=prefs.getBoolean("vehicle_bluetooth_connected",false)
  prefs.edit().putBoolean("vehicle_bluetooth_connected",connected).apply()
  if(connected&&!was){
   val service=Intent(context,JourneyService::class.java).setAction(JourneyService.ACTION_BT_CONNECTED)
   try{if(Build.VERSION.SDK_INT>=26)context.startForegroundService(service)else context.startService(service)}catch(_:Exception){}
  }
 }
}