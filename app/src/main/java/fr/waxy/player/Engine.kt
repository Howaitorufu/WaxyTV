package fr.waxy.player

import android.view.TextureView

interface PlayerEngine {
 val caption:String get()=""
 val position:Long
 val duration:Long
 val frames:Long get()=0L
 val running:Boolean
 val errorCode:String
 fun streams():Streams
 val info:String
 fun start(view:TextureView,url:String,at:Long,timeout:Int,buffer:Int,ready:()->Unit,end:()->Unit,error:()->Unit)
 fun toggle()
 fun seek(ms:Long)
 fun tracks():List<Pair<String,()->Unit>>
 fun release()
}

enum class Motor(val label:String){
 AUTO("Automatique"), EXO("Media3 / ExoPlayer"), ANDROID("MediaPlayer");
 fun resolve(available:Boolean):Motor=if(this==ANDROID||!available)ANDROID else EXO
}

fun newEngine(choice:Motor):PlayerEngine? {
 if(choice.resolve(hasMedia3)==Motor.EXO){
  try{exoPlayer()?.let{return it}}catch(_:RuntimeException){}catch(_:LinkageError){}
 }
 return try{PlatformPlayer()}catch(_:RuntimeException){null}
}
