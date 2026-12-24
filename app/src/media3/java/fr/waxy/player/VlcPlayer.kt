package fr.waxy.player

import android.net.Uri
import android.view.SurfaceView
import android.view.View
import org.videolan.libvlc.LibVLC
import org.videolan.libvlc.Media
import org.videolan.libvlc.MediaPlayer
import org.videolan.libvlc.interfaces.IMedia

const val hasVlc=true
fun vlcPlayer():PlayerEngine=VlcPlayer()

class VlcPlayer:PlayerEngine {
 private var library:LibVLC?=null
 private var player:MediaPlayer?=null
 private var media:Media?=null
 private var surface:View?=null
 private var videoOutput=false
 private var pendingResume=0L
 private val resize=View.OnLayoutChangeListener { _,l,t,r,b,_,_,_,_->
  if(r>l && b>t)player?.getVLCVout()?.setWindowSize(r-l,b-t)
 }

 override val firstPicture get()=media?.stats?.let{if(it.displayedPictures>0)true else null}
 override val diagnostics get()=listOfNotNull("Effectif · inconnu",
  selectedVideo()?.takeIf{it.frameRateNum>0 && it.frameRateDen>0}?.let{"${it.frameRateNum.toFloat()/it.frameRateDen} i/s"},
  media?.stats?.let{"Images perdues · ${it.lostPictures}"}).joinToString("\n")
 override val errorCode="VLC_ERROR"
 override val position get()=player?.time?.takeIf{it>=0} ?: pendingResume
 override val duration get()=player?.length?.coerceAtLeast(0) ?: 0L
 override val running get()=player?.isPlaying==true
 override val expectsVideo get()=player?.videoTracks.orEmpty().any{it.id>=0}
 // Some outputs do not report picture statistics. Vout is a single presence
 // signal in that case, never a clock or a synthetic stream of frames.
 override val frames get()=maxOf(media?.stats?.displayedPictures?.toLong() ?: 0L,if(videoOutput)1L else 0L)
 // In 3.7.8 getCurrentVideoTrack() returns the first video descriptor.
 // Match the selected ES instead when multiple angles are present.
 private fun selectedVideo():IMedia.VideoTrack? {
  val source=media ?: return null
  val id=player?.videoTrack ?: return null
  if(id<0)return null
  for(i in 0 until source.trackCount){
   val track=source.getTrack(i)
   if(track is IMedia.VideoTrack && track.id==id)return track
  }
  return null
 }
 override val info get():String {
  val track=selectedVideo()
  val size=track?.takeIf{it.width>0 && it.height>0}?.let{"${it.width} × ${it.height}"} ?: "—"
  return listOfNotNull(size,"VLC / LibVLC",track?.codec?.takeIf{it.isNotBlank()},"HDR : inconnu").joinToString(" · ")
 }
 override fun streams()=Streams(video=selectedVideo()?.codec ?: "—",
  audioCount=player?.audioTracks.orEmpty().count{it.id>=0},
  subtitles=player?.spuTracks.orEmpty().count{it.id>=0})

 override fun start(view:android.view.View,decode:Decode,url:String,at:Long,timeout:Int,buffer:Int,ready:()->Unit,end:()->Unit,error:()->Unit){
  try {
   val lib=LibVLC(view.context.applicationContext)
   library=lib
   val p=MediaPlayer(lib)
   player=p
   surface=view
   view.addOnLayoutChangeListener(resize)
   p.getVLCVout().apply {
    if(view is SurfaceView)setVideoView(view) else setVideoView(view as android.view.TextureView)
    attachViews()
    if(view.width>0 && view.height>0)setWindowSize(view.width,view.height)
   }
   val source=Media(lib,Uri.parse(url))
   media=source
   if(decode!=Decode.AUTO)source.setHWDecoderEnabled(decode==Decode.HW,decode==Decode.HW)
   p.media=source
   var first=true
   pendingResume=at.coerceAtLeast(0)
   fun restore(){
    if(pendingResume>0 && p.isSeekable)seek(pendingResume)
   }
   p.setEventListener { event->
    if(player!==p)return@setEventListener
    when(event.type){
     MediaPlayer.Event.Playing->if(first){
      first=false
      restore()
      if(p.videoTrack<0)p.videoTracks.orEmpty().firstOrNull{it.id>=0}?.let{p.setVideoTrack(it.id)}
      // Optional language metadata must not prevent playback.
      runCatching {
       val options=(0 until source.trackCount).mapNotNull{source.getTrack(it) as? IMedia.AudioTrack}
        .filter{it.id>=0}.map{AudioOption(it.id,it.language,it.description)}
       preferredFrench(options,p.audioTrack)?.let{if(it!=p.audioTrack)p.setAudioTrack(it)}
      }
      ready()
     }
     MediaPlayer.Event.SeekableChanged->if(!first)restore()
     MediaPlayer.Event.Vout->if(event.voutCount>0)videoOutput=true
     MediaPlayer.Event.EndReached->end()
     MediaPlayer.Event.EncounteredError->error()
    }
   }
   p.play()
  }catch(e:Exception){release();throw e}
   catch(e:LinkageError){release();throw e}
 }

 override fun toggle(){player?.let{if(it.isPlaying)it.pause() else it.play()}}
 override fun seek(ms:Long){
  val p=player ?: return
  if(!p.isSeekable)return
  pendingResume=0
  p.setTime(ms.coerceIn(0,duration.takeIf{it>0} ?: Long.MAX_VALUE))
 }
 override fun trackChoices():List<TrackChoice> {
  val p=player ?: return emptyList()
  return buildList {
   fun choices(kind:TrackKind,tracks:Array<MediaPlayer.TrackDescription>?,current:Int,select:(Int)->Boolean){
    for(track in tracks.orEmpty())if(track.id>=0){
     add(TrackChoice(kind,track.name.orEmpty(),track.id==current){if(player===p)select(track.id)})
    }
   }
   choices(TrackKind.Audio,p.audioTracks,p.audioTrack,p::setAudioTrack)
   add(TrackChoice(TrackKind.Subtitle,"Aucun",p.spuTrack<0){if(player===p)p.setSpuTrack(-1)})
   choices(TrackKind.Subtitle,p.spuTracks,p.spuTrack,p::setSpuTrack)
   choices(TrackKind.Video,p.videoTracks,p.videoTrack,p::setVideoTrack)
  }
 }

 override fun release(){
  val p=player
  player=null
  surface?.removeOnLayoutChangeListener(resize)
  surface=null
  runCatching{p?.setEventListener(null)}
  runCatching{p?.stop()}
  runCatching{p?.getVLCVout()?.detachViews()}
  runCatching{p?.release()}
  runCatching{media?.release()}
  media=null
  runCatching{library?.release()}
  library=null
  pendingResume=0
  videoOutput=false
 }
}
