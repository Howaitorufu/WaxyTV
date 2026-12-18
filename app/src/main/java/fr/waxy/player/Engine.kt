package fr.waxy.player

import android.view.SurfaceView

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
 fun start(view:SurfaceView,url:String,at:Long,timeout:Int,buffer:Int,ready:()->Unit,end:()->Unit,error:()->Unit)
 fun toggle()
 fun seek(ms:Long)
 fun tracks():List<Pair<String,()->Unit>>
 fun release()
}

enum class Motor(val label:String){
 AUTO("Automatique — recommandé"), EXO("Media3 / ExoPlayer"), ANDROID("Android MediaPlayer");
 fun resolve(available:Boolean):Motor=if(this==ANDROID||!available)ANDROID else EXO
}

fun newEngine(choice:Motor):PlayerEngine? {
 if(choice.resolve(hasMedia3)==Motor.EXO){
  return try{exoPlayer()}catch(_:RuntimeException){null}catch(_:LinkageError){null}
 }
 return try{PlatformPlayer()}catch(_:RuntimeException){null}
}
