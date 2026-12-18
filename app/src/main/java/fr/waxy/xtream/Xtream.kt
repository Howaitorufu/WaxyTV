package fr.waxy.xtream

import com.google.gson.*
import com.google.gson.stream.JsonReader
import fr.waxy.domain.*
import fr.waxy.m3u.adultGroup
import fr.waxy.network.*
import okhttp3.HttpUrl.Companion.toHttpUrl

fun JsonObject.field(key:String)=get(key)?.takeIf{it.isJsonPrimitive}?.asString.orEmpty()
fun metadata(o:JsonObject)=listOf("year","releaseDate","duration","genre","rating","plot","description")
 .map(o::field).filter { it.isNotBlank() }.distinct().joinToString("  •  ")

private fun backdrop(o:JsonObject):String {
 val b=o.get("backdrop_path") ?: return ""
 return if(b.isJsonArray)b.asJsonArray.firstOrNull{it.isJsonPrimitive}?.asString.orEmpty() else o.field("backdrop_path")
}

class Xtream(private val http:Http,private val p:String,private val access:Access) {
 private val root=access.url.trimEnd('/').toHttpUrl()
 fun api(action:String="",key:String="",value:String="",path:String="player_api.php"):String {
  val b=root.newBuilder().addPathSegment(path).addQueryParameter("username",access.user)
   .addQueryParameter("password",access.password)
  if(action.isNotEmpty()) b.addQueryParameter("action",action)
  if(key.isNotEmpty()) b.addQueryParameter(key,value)
  return b.build().toString()
 }
 private fun stream(type:String,id:String,extension:String)=root.newBuilder().addPathSegment(type)
  .addPathSegment(access.user).addPathSegment(access.password).addPathSegment("$id.$extension").build().toString()
 private fun array(action:String,emit:(JsonObject)->Unit)=http.read(api(action)) {
  val r=JsonReader(it.reader())
  r.beginArray()
  while(r.hasNext()) emit(JsonParser.parseReader(r).asJsonObject)
  r.endArray()
 }
 fun parse(o:JsonObject,kind:String,categories:Map<String,String>):Entry {
  val id=o.field(if(kind==SERIES) "series_id" else "stream_id")
  require(id.isNotBlank())
  val group=categories[o.field("category_id")].orEmpty()
  val link=when(kind) {
   SERIES->""
   LIVE->stream("live",id,"ts")
   else->stream("movie",id,o.field("container_extension").ifBlank{"mp4"})
  }
  return Entry(p,"$kind:$id",o.field("name"),kind,group,link,o.field("stream_icon").ifBlank{o.field("cover")},
   o.field("epg_channel_id"),metadata(o),adult=o.field("is_adult")=="1" || adultGroup(group),
   added=o.field("added").toLongOrNull() ?: 0,
   rating=o.field("rating").toDoubleOrNull() ?: 0.0,
   archive=if(o.field("tv_archive")=="1")o.field("tv_archive_duration").toIntOrNull()?.coerceIn(0,365) ?: 0 else 0,
   backdrop=backdrop(o),number=o.field("num").toIntOrNull() ?: 0)
 }
 fun authenticate()=http.read(api()){verifyUser(it.reader())}
 fun sync(progress:(String)->Unit,emit:(Entry)->Unit,validated:Boolean=false) {
  if(!validated)authenticate()
  for((kind,prefix) in listOf(LIVE to "live",MOVIE to "vod",SERIES to "series")){
   progress(kind)
   val groups=mutableMapOf<String,String>()
   array("get_${prefix}_categories"){groups[it.field("category_id")]=it.field("category_name")}
   array(if(kind==SERIES) "get_series" else "get_${prefix}_streams"){emit(parse(it,kind,groups))}
  }
 }
 fun details(item:Entry,emit:(Entry)->Unit){
  val movie=item.kind==MOVIE
  val type=if(movie) "vod" else "series"
  http.read(api("get_${type}_info","${type}_id",item.id.substringAfter(':'))){
   val obj=JsonParser.parseReader(it.reader()).asJsonObject
   obj.getAsJsonObject("info")?.let { info->emit(item.copy(backdrop=backdrop(info),info=metadata(info).ifBlank{item.info})) }
   if(!movie) for((season,list) in obj.getAsJsonObject("episodes").entrySet()){
    for(v in list.asJsonArray){
     val ep=v.asJsonObject
     val id=ep.field("id")
     require(id.isNotBlank())
     val n=ep.field("episode_num").toIntOrNull() ?: 0
     emit(Entry(p,"ep:$id","S$season · E$n  "+ep.field("title"),EP,"Saison $season",
      stream("series",id,ep.field("container_extension").ifBlank{"mp4"}),ep.get("info")?.takeIf{it.isJsonObject}?.asJsonObject?.field("movie_image").orEmpty().ifBlank{item.image},
      info=ep.get("info")?.takeIf{it.isJsonObject}?.let{metadata(it.asJsonObject)}.orEmpty(),
      parent=item.id,adult=item.adult,number=(season.toIntOrNull() ?: 0)*10000+n))
    }
   }
  }
 }
}
