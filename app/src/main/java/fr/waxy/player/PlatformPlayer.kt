package fr.waxy.player

import android.media.MediaPlayer
import android.media.MediaPlayer.TrackInfo.*
import android.view.*
import android.graphics.SurfaceTexture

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
 private var failure:()->Unit={}
 private fun guard(action:()->Unit){
  if(released)return
  try {action()}catch(_:RuntimeException){prepared=false;failure()}
 }
 private var surface:Surface?=null
 override val position get()=if(prepared) player.currentPosition.toLong() else 0L
 override val duration get()=if(prepared) player.duration.toLong() else 0L
 override val running get()=prepared && player.isPlaying
 override val info get()=if(prepared)"${player.videoWidth} × ${player.videoHeight} · Android" else ""
 override fun start(view:TextureView,url:String,at:Long,timeout:Int,buffer:Int,ready:()->Unit,end:()->Unit,error:()->Unit){
  texture=view
  failure=error
  fun attach(t:SurfaceTexture)=guard{
   surface?.release()
   surface=Surface(t)
   player.setSurface(surface)
  }
  view.surfaceTextureListener=object:TextureView.SurfaceTextureListener {
   override fun onSurfaceTextureAvailable(t:SurfaceTexture,w:Int,h:Int)=attach(t)
   override fun onSurfaceTextureDestroyed(t:SurfaceTexture):Boolean {surface?.release();surface=null;return true}
   override fun onSurfaceTextureUpdated(t:SurfaceTexture){frames++}
   override fun onSurfaceTextureSizeChanged(t:SurfaceTexture,w:Int,h:Int){}
  }
  view.surfaceTexture?.let{attach(it)}
  player.setOnErrorListener {_,what,extra->errorCode="ANDROID_${what}_$extra";prepared=false;error();true}
  player.setOnCompletionListener {end()}
  player.setOnInfoListener {_,what,_->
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
  player.setDataSource(url)
  player.prepareAsync()
 }
 override fun toggle()=guard{if(prepared){if(running)player.pause() else player.start()}}
 override fun seek(ms:Long)=guard{if(duration>0){
  val position=ms.coerceIn(0,duration)
  if(android.os.Build.VERSION.SDK_INT>=26) player.seekTo(position,MediaPlayer.SEEK_CLOSEST_SYNC)
  else player.seekTo(position.coerceAtMost(Int.MAX_VALUE.toLong()).toInt())
 }}
 override fun tracks()=if(!prepared)emptyList() else player.trackInfo.mapIndexedNotNull {i,t->
  if(t.trackType==MEDIA_TRACK_TYPE_AUDIO) "Audio · ${t.language} #$i" to {player.selectTrack(i);manualAudio=true} else null
 }
 override fun release(){
  released=true
  handler.removeCallbacks(retryAudio)
  player.setOnInfoListener(null)
  prepared=false
  texture?.surfaceTextureListener=null
  texture=null
  player.setOnPreparedListener(null)
  player.setOnErrorListener(null)
  player.setOnCompletionListener(null)
  player.release()
  surface?.release()
  surface=null
 }
}

