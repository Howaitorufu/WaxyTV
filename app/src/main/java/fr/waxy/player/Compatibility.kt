package fr.waxy.player

enum class Decode(val label:String){
 AUTO("Automatique"), HW("Matériel (HW)"), SW("Logiciel (SW)")
}
enum class Output(val label:String){
 AUTO("Automatique"), SURFACE("SurfaceView — Performance et HDR"), TEXTURE("TextureView — Compatibilité")
}
enum class LiveFormat(val label:String){
 AUTO("Automatique"), TS("MPEG-TS (.ts)"), HLS("HLS (.m3u8)")
}

data class Compatibility(val decode:Decode=Decode.AUTO,val output:Output=Output.AUTO,val live:LiveFormat=LiveFormat.AUTO){
 fun values()=mapOf("decode" to decode.name,"output" to output.name,"liveFormat" to live.name)
 companion object {
  fun load(values:Map<String,*>)=Compatibility(
   Decode.values().find{it.name==values["decode"]} ?: Decode.AUTO,
   Output.values().find{it.name==values["output"]} ?: Output.AUTO,
   LiveFormat.values().find{it.name==values["liveFormat"]} ?: LiveFormat.AUTO)
 }
}

fun Decode.accepts(hw:Boolean,sw:Boolean)=when(this){
 Decode.AUTO->true
 Decode.HW->hw
 Decode.SW->sw
}
fun Output.useTexture(accelerated:Boolean)=this==Output.TEXTURE && accelerated
fun usableSurface(attached:Boolean,shown:Boolean,width:Int,height:Int,valid:Boolean)=
 attached && shown && width>0 && height>0 && valid

fun liveUrl(url:String,xtreamLive:Boolean,allowed:Set<String>,format:LiveFormat):String {
 if(!xtreamLive || !Regex("/live/[^/?#]+/[^/?#]+/[0-9]+[.]ts$").containsMatchIn(url))return url
 val hls="m3u8" in allowed && (format==LiveFormat.HLS || "ts" !in allowed)
 return if(hls)url.removeSuffix(".ts")+".m3u8" else url
}
