package fr.waxy.m3u

import fr.waxy.domain.*
import fr.waxy.network.Problem
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.io.InputStream
import java.security.MessageDigest

private val attributes=Regex("""([\w-]+)\s*=\s*"([^"]*)"""")
fun playlist(input:InputStream,p:String,base:String,emit:(Entry)->Unit) {
 val root=base.toHttpUrlOrNull()
 var tags=emptyMap<String,String>()
 var title=""
 var count=0
 val digest=MessageDigest.getInstance("SHA-256")
 for(raw in input.bufferedReader().lineSequence()) {
  val line=raw.trim().removePrefix("\uFEFF")
  when {
   line.startsWith("#EXT-X-") && count==0 -> {
    if(root==null) throw Problem("Pour un manifeste HLS, indiquez son URL.")
    emit(Entry(p,"hls","Flux HLS",LIVE,url=base,number=1))
    return
   }
   line.startsWith("#EXTINF",true) -> {
    tags=attributes.findAll(line).associate { it.groupValues[1].lowercase() to it.groupValues[2] }
    title=attributes.replace(line,"").substringAfter(',',"").trim()
   }
   line.isNotEmpty() && !line.startsWith("#") -> {
    val url=(line.toHttpUrlOrNull() ?: root?.resolve(line)) ?: continue
    if(title.isEmpty() && !line.startsWith("http",true)) continue
    val group=tags["group-title"].orEmpty()
    val key=hex(digest.digest(url.toString().toByteArray()))
    val kind=if(url.encodedPath.substringAfterLast('.').lowercase() in listOf("mp4","mkv","avi","mov") || "/movie/" in url.encodedPath) MOVIE else LIVE
    count++
    emit(Entry(p,key,title.ifBlank {tags["tvg-name"] ?: "Flux $count"},kind,group,url.toString(),
     tags["tvg-logo"].orEmpty(),tags["tvg-id"].orEmpty(),adult=tags["adult"]=="1" || adultGroup(group),
     number=tags["tvg-chno"]?.toIntOrNull() ?: count))
    title=""
    tags=emptyMap()
   }
  }
 }
 if(count==0) throw Problem("Playlist vide ou invalide")
}
private fun hex(bytes:ByteArray)=java.math.BigInteger(1,bytes).toString(16)
fun adultGroup(name:String)=Regex("""(?i)\b(adulte?s?|xxx|porn\w*)\b|18\+""").containsMatchIn(name)
