package fr.waxy.settings

import android.content.Context
import fr.waxy.player.*
import androidx.compose.runtime.*

class Options(context:Context){
 private val prefs=context.getSharedPreferences("options",0)
 val liveStart=LiveStart({prefs.getString(it,null)}){key,value->
  prefs.edit().putString(key,value).apply()
 }
 private val kidsModePreference=KidsModePreference(object:KidsModeStorage{
  override fun read(defaultValue:Boolean)=prefs.getBoolean("kidsMode",defaultValue)
  override fun write(enabled:Boolean){prefs.edit().putBoolean("kidsMode",enabled).apply()}
 })
 var lowPower by mutableStateOf(prefs.getBoolean("lowPower",false))
 var autoNext by mutableStateOf(prefs.getBoolean("autoNext",true))
 var quality by mutableStateOf(prefs.getString("quality","Automatique") ?: "Automatique")
 var compatibility by mutableStateOf(Compatibility.load(prefs.all))
 fun resetVideo(){
  compatibility=Compatibility()
  motor=Motor.AUTO
  videoMode="Fill"
  saveVideo()
 }
 fun saveVideo(){
  val editor=prefs.edit().putString("motor",motor.name).putString("videoMode",validatedVideoMode(videoMode))
  compatibility.values().forEach{(key,value)->editor.putString(key,value)}
  editor.apply()
 }
 var motor by mutableStateOf(Motor.values().find{it.name==prefs.all["motor"]} ?: Motor.AUTO)
 var videoMode by mutableStateOf(validatedVideoMode(prefs.all["videoMode"] as? String))
 var kidsMode by mutableStateOf(kidsModePreference.load())
  private set
 internal var kidsPinEncrypted by mutableStateOf(prefs.getString("kidsPinEncrypted",null).orEmpty())
 internal var kidsPinFailures by mutableIntStateOf(prefs.getInt("kidsPinFailures",0))
 internal var kidsPinBlockedUntil by mutableLongStateOf(prefs.getLong("kidsPinBlockedUntil",0L))
 var active by mutableStateOf(prefs.getString("profile","").orEmpty())
 var light by mutableStateOf(prefs.getBoolean("light",false))
 var adult by mutableStateOf(prefs.getBoolean("adult",false))
 var start by mutableStateOf(prefs.getBoolean("start",false))
 var reverse by mutableStateOf(prefs.getBoolean("reverse",false))
 var timeout by mutableIntStateOf(prefs.getInt("timeout",15))
 var buffer by mutableIntStateOf(prefs.getInt("buffer",10))
 var instant by mutableStateOf(prefs.getBoolean("instant",false))
 fun save(){
  prefs.edit().putBoolean("lowPower",lowPower).putBoolean("autoNext",autoNext).putString("quality",quality).putString("motor",motor.name).putBoolean("instant",instant).putString("profile",active).putBoolean("light",light).putBoolean("adult",adult)
   .putBoolean("start",start).putBoolean("reverse",reverse).putInt("timeout",timeout)
   .putInt("buffer",buffer).putString("videoMode",validatedVideoMode(videoMode))
   .putString("kidsPinEncrypted",kidsPinEncrypted).putInt("kidsPinFailures",kidsPinFailures)
   .putLong("kidsPinBlockedUntil",kidsPinBlockedUntil).apply()
  kidsModePreference.save(kidsMode)
 }
 fun updateKidsMode(enabled:Boolean){kidsMode=enabled;kidsModePreference.save(enabled)}
}
