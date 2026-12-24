package fr.waxy.player

import android.media.MediaPlayer
import android.media.MediaPlayer.TrackInfo.*
import android.view.*


class PlatformPlayer:PlayerEngine {
 private val player=MediaPlayer()
 override var errorCode="ANDROID_ERROR"
 override fun streams():Streams {
  val tracks=player.trackInfo
  fun mime(kind:Int):String {
   val selected=runCatching{player.getSelectedTrack(kind)}.getOrDefault(-1)
   val track=tracks.getOrNull(selected) ?: tracks.firstOrNull{it.trackType==kind}
   return track?.format?.getString("mime")?.takeIf{it.matches(Regex("(audio|video)/[a-zA-Z0-9.+_-]{1,48}"))} ?: "—"
  }
  return Streams(mime(MEDIA_TRACK_TYPE_VIDEO),mime(MEDIA_TRACK_TYPE_AUDIO),
   tracks.count{it.trackType==MEDIA_TRACK_TYPE_AUDIO},tracks.count{it.trackType==MEDIA_TRACK_TYPE_SUBTITLE||it.trackType==MEDIA_TRACK_TYPE_TIMEDTEXT})
 }
 private var manualAudio=false
 private val handler=android.os.Handler(android.os.Looper.getMainLooper())
 private val retryAudio=Runnable{preferFrench()}
 private fun preferFrench(){
  if(!prepared || released || manualAudio)return
  // Some HLS streams publish the audio groups only after playback starts.
  try {
   val options=player.trackInfo.mapIndexedNotNull {i,t->
    if(t.trackType!=MEDIA_TRACK_TYPE_AUDIO)null
    else AudioOption(i,t.language,runCatching{t.format?.getString("label")}.getOrNull())
   }
   val current=player.getSelectedTrack(MEDIA_TRACK_TYPE_AUDIO)
   val target=preferredFrench(options,current) ?: return
   if(target!=current)player.selectTrack(target)
  } catch(_:RuntimeException){
   // Track selection is optional on some Android decoders.
  }
 }
 override var frames=0L
 private var prepared=false
 private var released=false
 private var texture:TextureView?=null
 private var output:Surface?=null
 private var buffering=false
 override val diagnostics get()="Effectif · inconnu (choix Android)"
 private var holder:SurfaceHolder?=null
 private var callback:SurfaceHolder.Callback?=null
 override val expectsVideo get()=prepared && (player.videoWidth>0 ||
  runCatching{player.trackInfo.any{it.trackType==MEDIA_TRACK_TYPE_VIDEO}}.getOrDefault(false))
 private var failure:()->Unit={}
 private fun guard(action:()->Unit){
  if(released)return
  try {action()}catch(_:RuntimeException){prepared=false;failure()}
 }

 override val position get()=if(prepared) player.currentPosition.toLong() else 0L
 override val duration get()=if(prepared) player.duration.toLong() else 0L
 override val running get()=prepared && !buffering && player.isPlaying
 override val info get()=if(prepared)"${player.videoWidth} × ${player.videoHeight} · Android" else ""
 override fun start(view:android.view.View,decode:Decode,url:String,at:Long,timeout:Int,buffer:Int,ready:()->Unit,end:()->Unit,error:()->Unit){
  failure=error
  player.setOnErrorListener {_,what,extra->errorCode="ANDROID_${what}_$extra";prepared=false;error();true}
  player.setOnCompletionListener {end()}
  player.setOnInfoListener {_,what,_->
   if(what==MediaPlayer.MEDIA_INFO_BUFFERING_START)buffering=true
   if(what==MediaPlayer.MEDIA_INFO_BUFFERING_END)buffering=false
   if(what==MediaPlayer.MEDIA_INFO_VIDEO_RENDERING_START)frames++
   if(what==MediaPlayer.MEDIA_INFO_METADATA_UPDATE || what==MediaPlayer.MEDIA_INFO_VIDEO_RENDERING_START)preferFrench()
   false
  }
  player.setOnPreparedListener {mp->guard{
   prepared=true
   preferFrench()
   handler.postDelayed(retryAudio,750L)
   handler.postDelayed(retryAudio,3000L)
   if(at>0)seek(at)
   mp.start()
   ready()
   }
  }
  if(view is TextureView){
   texture=view
   fun bind(t:android.graphics.SurfaceTexture){
    val next=Surface(t)
    check(next.isValid)
    output=next
    player.setSurface(next)
   }
   view.surfaceTextureListener=object:TextureView.SurfaceTextureListener {
    override fun onSurfaceTextureAvailable(t:android.graphics.SurfaceTexture,w:Int,h:Int)=guard{bind(t)}
    override fun onSurfaceTextureDestroyed(t:android.graphics.SurfaceTexture):Boolean {
     guard{player.setSurface(null)}
     output?.release()
     output=null
     return true
    }
    override fun onSurfaceTextureUpdated(t:android.graphics.SurfaceTexture)=Unit
    override fun onSurfaceTextureSizeChanged(t:android.graphics.SurfaceTexture,w:Int,h:Int)=Unit
   }
   bind(checkNotNull(view.surfaceTexture))
   player.setDataSource(url)
   player.prepareAsync()
   return
  }
  require(view is SurfaceView)
  var started=false
  val listener=object:SurfaceHolder.Callback {
   override fun surfaceCreated(h:SurfaceHolder)=guard{
    player.setDisplay(h)
    if(!started){
     started=true
     player.setDataSource(url)
     player.prepareAsync()
    }
   }
   override fun surfaceDestroyed(h:SurfaceHolder)=guard{player.setDisplay(null)}
   override fun surfaceChanged(h:SurfaceHolder,format:Int,width:Int,height:Int)=Unit
  }
  holder=view.holder
  callback=listener
  view.holder.addCallback(listener)
  if(view.holder.surface.isValid)listener.surfaceCreated(view.holder)
 }
 override fun toggle()=guard{if(prepared){if(running)player.pause() else player.start()}}
 override fun seek(ms:Long)=guard{if(duration>0){
  val position=ms.coerceIn(0,duration)
  if(android.os.Build.VERSION.SDK_INT>=26) player.seekTo(position,MediaPlayer.SEEK_CLOSEST_SYNC)
  else player.seekTo(position.coerceAtMost(Int.MAX_VALUE.toLong()).toInt())
 }}
 override fun trackChoices():List<TrackChoice>{
  if(!prepared)return emptyList()
  val current=runCatching{player.getSelectedTrack(MEDIA_TRACK_TYPE_AUDIO)}.getOrDefault(-1)
  return player.trackInfo.mapIndexedNotNull {i,t->
   if(t.trackType==MEDIA_TRACK_TYPE_AUDIO) TrackChoice(TrackKind.Audio,t.language,i==current){player.selectTrack(i);manualAudio=true} else null
  }
 }
 override fun release(){
  released=true
  handler.removeCallbacks(retryAudio)
  player.setOnInfoListener(null)
  prepared=false
  callback?.let{holder?.removeCallback(it)}
  holder=null
  callback=null
  player.setOnPreparedListener(null)
  player.setOnErrorListener(null)
  player.setOnCompletionListener(null)
  texture?.surfaceTextureListener=null
  texture=null
  player.release()
  output?.release()
  output=null

 }
}

