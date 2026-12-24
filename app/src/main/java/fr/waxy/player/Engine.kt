package fr.waxy.player

import android.view.View

interface PlayerEngine {
 val caption:String get()=""
 val position:Long
 val duration:Long
 val frames:Long get()=0L
 val decoder:String get()="—"
 val expectsVideo:Boolean
 val running:Boolean
 val errorCode:String
 fun streams():Streams
 val info:String
 val diagnostics:String get()=""
 val firstPicture:Boolean? get()=frames>0
 fun start(view:View,decode:Decode,url:String,at:Long,timeout:Int,buffer:Int,ready:()->Unit,end:()->Unit,error:()->Unit)
 fun toggle()
 fun seek(ms:Long)
 fun trackChoices():List<TrackChoice> = emptyList()
 fun tracks():List<Pair<String,()->Unit>> = trackChoices().map{
  val label=when(it.kind){
   TrackKind.Audio->"Audio · ${it.label}"
   TrackKind.Subtitle->if(it.label=="Aucun")"Sans sous-titres" else "ST · ${it.label}"
   TrackKind.Video->it.label
  }
  label to it.select
 }
 fun release()
}

enum class Motor(val label:String){
 AUTO("Automatique — recommandé"), EXO("Media3 / ExoPlayer"), VLC("VLC / LibVLC"), ANDROID("Android MediaPlayer");
 fun resolve(available:Boolean,vlc:Boolean=false):Motor {
  val engines=availableEngines(available,vlc)
  return if(this in engines)this else engines.first()
 }
}

fun availableEngines(media3:Boolean=hasMedia3,vlc:Boolean=hasVlc)=buildList {
 if(media3)add(Motor.EXO)
 if(vlc)add(Motor.VLC)
 add(Motor.ANDROID)
}

fun List<Motor>.fallback(current:Motor):Motor? {
 val index=indexOf(current)
 return if(index<0)null else getOrNull(index+1)
}

fun resumeAt(live:Boolean,position:Long)=if(live)0L else position.coerceAtLeast(0)

fun newEngine(choice:Motor):PlayerEngine? = try {
 when(choice.resolve(hasMedia3,hasVlc)){
  Motor.EXO->exoPlayer()
  Motor.VLC->vlcPlayer()
  Motor.ANDROID->PlatformPlayer()
  Motor.AUTO->null
 }
}catch(_:RuntimeException){null}catch(_:LinkageError){null}
