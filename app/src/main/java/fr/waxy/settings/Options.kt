package fr.waxy.settings

import android.content.Context
import fr.waxy.player.Motor
import androidx.compose.runtime.*

class Options(context:Context){
 private val prefs=context.getSharedPreferences("options",0)
 var lowPower by mutableStateOf(prefs.getBoolean("lowPower",false))
 var autoNext by mutableStateOf(prefs.getBoolean("autoNext",true))
 var quality by mutableStateOf(prefs.getString("quality","Automatique") ?: "Automatique")
 var motor by mutableStateOf(Motor.values().find{it.name==prefs.getString("motor",null)} ?: Motor.AUTO)
 var videoMode by mutableStateOf(validatedVideoMode(prefs.getString("videoMode",null)))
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
   .putInt("buffer",buffer).putString("videoMode",validatedVideoMode(videoMode)).apply()
 }
}
