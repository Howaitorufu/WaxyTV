package fr.waxy.player

import android.view.SurfaceView
import androidx.media3.common.*
import androidx.media3.common.text.CueGroup
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.*
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory

@androidx.media3.common.util.UnstableApi
class Backend:PlayerEngine {
 private var player:ExoPlayer?=null
 override var decoder="—"
 override var frames=0L
 override val expectsVideo get()=player?.let{it.videoFormat!=null || it.currentTracks.groups.any{g->g.type==C.TRACK_TYPE_VIDEO}}==true
 override var errorCode="EXO_ERROR"
 override fun streams():Streams {
  val ex=player ?: return Streams()
  fun count(type:Int)=ex.currentTracks.groups.filter{it.type==type}.sumOf{it.length}
  return Streams(safeMime(ex.videoFormat?.sampleMimeType),safeMime(ex.audioFormat?.sampleMimeType),
   count(C.TRACK_TYPE_AUDIO),count(C.TRACK_TYPE_TEXT))
 }
 override val position get()=player?.currentPosition ?: 0L
 override val duration get()=player?.duration?.coerceAtLeast(0) ?: 0L
 override val running get()=player?.isPlaying==true
 override val info get()=player?.videoSize?.let{"${it.width} × ${it.height} · Media3"}.orEmpty()
 override var caption=""
 override fun start(view:SurfaceView,url:String,at:Long,timeout:Int,buffer:Int,ready:()->Unit,end:()->Unit,error:()->Unit){
  val source=DefaultHttpDataSource.Factory().setConnectTimeoutMs(timeout*1000).setReadTimeoutMs(timeout*1000)
  val load=DefaultLoadControl.Builder().setBufferDurationsMs(buffer*1000,50000,750,1500).build()
  val renderers=DefaultRenderersFactory(view.context).setEnableDecoderFallback(true)
  val ex=ExoPlayer.Builder(view.context,renderers).setMediaSourceFactory(DefaultMediaSourceFactory(source)).setLoadControl(load).build()
  player=ex
  ex.trackSelectionParameters=ex.trackSelectionParameters.buildUpon()
   .setPreferredAudioLanguages("fr-FR","fr","fra","fre","fr-CA").build()
  ex.setVideoSurfaceView(view)
  ex.addAnalyticsListener(object:AnalyticsListener {
   override fun onVideoDecoderInitialized(eventTime:AnalyticsListener.EventTime,decoderName:String,initializedTimestampMs:Long,initializationDurationMs:Long){
    decoder=safeDecoder(decoderName)
    android.util.Log.i("WaxyTV.Video","Décodeur vidéo · $decoder")
   }
  })
  ex.addListener(object:Player.Listener {
   override fun onRenderedFirstFrame(){frames++}
   override fun onPlaybackStateChanged(state:Int){
    if(state==Player.STATE_READY)ready()
    if(state==Player.STATE_ENDED)end()
   }
   override fun onCues(cueGroup:CueGroup){caption=cueGroup.cues.mapNotNull{it.text}.joinToString("\n")}
   override fun onPlayerError(e:PlaybackException){errorCode=e.errorCodeName;error()}
  })
  if(at>0)ex.setMediaItem(MediaItem.fromUri(url),at) else ex.setMediaItem(MediaItem.fromUri(url))
  ex.prepare()
  ex.play()
 }
 override fun toggle(){player?.let{if(it.playWhenReady)it.pause() else it.play()}}
 override fun seek(ms:Long){if(duration>0)player?.seekTo(ms.coerceIn(0,duration))}
 override fun tracks():List<Pair<String,()->Unit>> {
  val ex=player ?: return emptyList()
  val choices=mutableListOf<Pair<String,()->Unit>>()
  fun select(type:Int,override:TrackSelectionOverride?=null,disabled:Boolean=false){
   val b=ex.trackSelectionParameters.buildUpon().clearOverridesOfType(type).setTrackTypeDisabled(type,disabled)
   if(override!=null)b.setOverrideForType(override)
   ex.trackSelectionParameters=b.build()
  }
  choices+="Auto HD" to {select(C.TRACK_TYPE_VIDEO)}
  choices+="Sans sous-titres" to {select(C.TRACK_TYPE_TEXT,disabled=true)}
  for(g in ex.currentTracks.groups)for(i in 0 until g.length){
   if(!g.isTrackSupported(i))continue
   val f=g.getTrackFormat(i)
   val name=f.label ?: f.language ?: "#$i"
   val label=when(g.type){
    C.TRACK_TYPE_VIDEO->"${f.height}p"
    C.TRACK_TYPE_AUDIO->"Audio · $name"
    C.TRACK_TYPE_TEXT->"ST · $name"
    else->continue
   }
   choices+=label to {select(g.type,TrackSelectionOverride(g.mediaTrackGroup,i))}
  }
  return choices
 }
 override fun release(){player?.release();player=null}
}

const val hasMedia3=true
@androidx.media3.common.util.UnstableApi
fun exoPlayer():PlayerEngine=Backend()
