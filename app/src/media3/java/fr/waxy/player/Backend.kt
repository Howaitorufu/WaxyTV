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
 private var actual="inconnu"
 private var dropped=0L
 override val diagnostics get():String {
  val f=player?.videoFormat
  val color=f?.colorInfo
  val space=when(color?.colorSpace){
   C.COLOR_SPACE_BT601->"BT.601"
   C.COLOR_SPACE_BT709->"BT.709"
   C.COLOR_SPACE_BT2020->"BT.2020"
   else->"—"
  }
  val range=when(color?.colorRange){
   C.COLOR_RANGE_LIMITED->"limitée"
   C.COLOR_RANGE_FULL->"complète"
   else->"—"
  }
  val transfer=when(color?.colorTransfer){
   C.COLOR_TRANSFER_SDR->"SDR"
   C.COLOR_TRANSFER_ST2084->"PQ"
   C.COLOR_TRANSFER_HLG->"HLG"
   else->"—"
  }
  return listOfNotNull("Effectif · $actual","Espace · $space · Plage · $range · Transfert · $transfer",
   f?.frameRate?.takeIf{it>0}?.let{"$it i/s"},"Images perdues · $dropped").joinToString("\n")
 }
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
 override val info get()=player?.let { ex->
  val size=ex.videoSize
  val format=ex.videoFormat
  val resolution=if(size.width>0 && size.height>0)"${size.width} × ${size.height}" else "—"
  val details=videoDetails(format?.sampleMimeType,format?.codecs,format?.colorInfo?.colorTransfer)
  listOfNotNull(resolution,"Media3",details.takeIf{it.isNotEmpty()}).joinToString(" · ")
 }.orEmpty()
 override var caption=""
 override fun start(view:android.view.View,decode:Decode,url:String,at:Long,timeout:Int,buffer:Int,ready:()->Unit,end:()->Unit,error:()->Unit){
  val source=DefaultHttpDataSource.Factory().setConnectTimeoutMs(timeout*1000).setReadTimeoutMs(timeout*1000)
  val load=DefaultLoadControl.Builder().setBufferDurationsMs(buffer*1000,50000,750,1500).build()
  val renderers=DefaultRenderersFactory(view.context).setEnableDecoderFallback(true)
  val codecs=java.util.concurrent.ConcurrentHashMap<String,String>()
  renderers.setMediaCodecSelector { mime,secure,tunneling->
   androidx.media3.exoplayer.mediacodec.MediaCodecSelector.DEFAULT.getDecoderInfos(mime,secure,tunneling).filter{codec->
    if(!mime.startsWith("video/"))true else {
     codecs[codec.name]=when{
      codec.softwareOnly->"logiciel"
      codec.hardwareAccelerated->"matériel"
      else->"inconnu"
     }
     decode.accepts(codec.hardwareAccelerated,codec.softwareOnly)
    }
   }
  }
  val ex=ExoPlayer.Builder(view.context,renderers).setMediaSourceFactory(DefaultMediaSourceFactory(source)).setLoadControl(load).build()
  player=ex
  ex.trackSelectionParameters=ex.trackSelectionParameters.buildUpon()
   .setPreferredAudioLanguages("fr-FR","fr","fra","fre","fr-CA").build()
  if(view is SurfaceView)ex.setVideoSurfaceView(view) else ex.setVideoTextureView(view as android.view.TextureView)
  ex.addAnalyticsListener(object:AnalyticsListener {
   override fun onDroppedVideoFrames(eventTime:AnalyticsListener.EventTime,droppedFrames:Int,elapsedMs:Long){dropped+=droppedFrames}
   override fun onVideoDecoderInitialized(eventTime:AnalyticsListener.EventTime,decoderName:String,initializedTimestampMs:Long,initializationDurationMs:Long){
    decoder=safeDecoder(decoderName)
    actual=codecs[decoderName] ?: "inconnu"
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
 override fun trackChoices():List<TrackChoice> {
  val ex=player ?: return emptyList()
  val choices=mutableListOf<TrackChoice>()
  fun select(type:Int,override:TrackSelectionOverride?=null,disabled:Boolean=false){
   val b=ex.trackSelectionParameters.buildUpon().clearOverridesOfType(type).setTrackTypeDisabled(type,disabled)
   if(override!=null)b.setOverrideForType(override)
   ex.trackSelectionParameters=b.build()
  }
  choices+=TrackChoice(TrackKind.Video,"Auto HD",ex.trackSelectionParameters.overrides.values.none{it.type==C.TRACK_TYPE_VIDEO}){select(C.TRACK_TYPE_VIDEO)}
  choices+=TrackChoice(TrackKind.Subtitle,"Aucun",!ex.currentTracks.isTypeSelected(C.TRACK_TYPE_TEXT)){select(C.TRACK_TYPE_TEXT,disabled=true)}
  for(g in ex.currentTracks.groups)for(i in 0 until g.length){
   if(!g.isTrackSupported(i))continue
   val f=g.getTrackFormat(i)
   val name=f.label?.takeIf{it.isNotBlank()} ?: f.language.orEmpty()
   val kind=when(g.type){
    C.TRACK_TYPE_VIDEO->TrackKind.Video
    C.TRACK_TYPE_AUDIO->TrackKind.Audio
    C.TRACK_TYPE_TEXT->TrackKind.Subtitle
    else->continue
   }
   val label=if(kind==TrackKind.Video && f.height>0)"${f.height}p" else name
   val selected=g.isTrackSelected(i) && (kind!=TrackKind.Video || !choices.first().selected)
   choices+=TrackChoice(kind,label,selected){select(g.type,TrackSelectionOverride(g.mediaTrackGroup,i))}
  }
  return choices
 }
 override fun release(){player?.release();player=null}
}

const val hasMedia3=true

internal fun videoDetails(mime:String?,codecs:String?,transfer:Int?):String {
 val tags=codecs.orEmpty().lowercase().split(",").map{it.trim().substringBefore(".")}
 val codec=when {
  mime=="video/dolby-vision" || tags.any{it in setOf("dvhe","dvh1","dvav","dva1","dav1")}->return "Dolby Vision"
  mime=="video/hevc" || tags.any{it=="hev1" || it=="hvc1"}->"HEVC"
  mime=="video/avc" || tags.any{it=="avc1" || it=="avc3"}->"AVC"
  mime=="video/av01" || "av01" in tags->"AV1"
  else->mime?.removePrefix("video/")
 }
 val color=when(transfer){
  C.COLOR_TRANSFER_SDR->"SDR"
  C.COLOR_TRANSFER_ST2084->"HDR10/PQ"
  C.COLOR_TRANSFER_HLG->"HLG"
  else->null
 }
 return listOfNotNull(codec,color).joinToString(" · ")
}

@androidx.media3.common.util.UnstableApi
fun exoPlayer():PlayerEngine=Backend()
