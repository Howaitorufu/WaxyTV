package fr.waxy.player

private val delays=listOf(1500L,3000L,5000L)
fun retryDelay(attempt:Int)=delays.getOrNull(attempt)

// Never include host, path, query or fragment. Xtream credentials may appear in any of them.
fun redactUrl(url:String):String {
 val path=url.substringBefore('?').substringBefore('#').lowercase()
 return when(path.substringAfterLast('.',"")){
  "m3u8"->"HLS"
  "ts"->"MPEG-TS"
  "mpd"->"DASH"
  "mp4"->"MP4"
  "mkv"->"MKV"
  else->"Autre"
 }
}

class Watchdog(private val started:Long,private val timeout:Long){
 private var changed=started
 private var last=-1L
 private var lastFrame=0L
 fun check(now:Long,ready:Boolean,paused:Boolean,position:Long,frames:Long=0):String? {
  if(!ready)return if(now-started>=timeout)"START_TIMEOUT" else null
  if(paused || position!=last || frames!=lastFrame){last=position;lastFrame=frames;changed=now}
  return if(now-changed>=maxOf(12000L,timeout))"STALLED" else null
 }
}

data class Streams(val video:String="—",val audio:String="—",val audioCount:Int=0,val subtitles:Int=0)
data class Report(val motor:String="—",val type:String="—",val resolution:String="—",
 val details:String="",val decoder:String="—",val streams:Streams=Streams(),val state:String="Inactif",val error:String="—",val delayMs:Long?=null){
 fun summary()=listOf("Moteur · $motor", "Format · $type", "Résolution · $resolution",
  "Décodeur · $decoder", details, "Vidéo · ${streams.video}", "Audio · ${streams.audio}", "Pistes audio · ${streams.audioCount}   Sous-titres · ${streams.subtitles}",
  "État · $state", "Dernière erreur · $error","Préparation · ${delayMs?.let{"$it ms"} ?: "—"}").joinToString("\n")
}

fun safeMime(value:String?)=value?.takeIf{it.matches(Regex("(audio|video)/[a-zA-Z0-9.+_-]{1,48}"))} ?: "—"

fun safeDecoder(value:String)=value.takeIf{it.matches(Regex("[a-zA-Z0-9._-]{1,128}"))} ?: "—"

// Count continuous playback time only. Audio-only streams have no video obligation.
class FirstFrameGuard {
 private var since:Long?=null
 fun expired(now:Long,playing:Boolean,video:Boolean,rendered:Boolean):Boolean {
  if(!playing || !video || rendered){since=null;return false}
  val start=since ?: now.also{since=it}
  return now-start>=10000L
 }
}
