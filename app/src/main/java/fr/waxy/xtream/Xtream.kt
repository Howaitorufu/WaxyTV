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
 private fun array(action:String,category:String?=null,emit:(JsonObject)->Unit)=http.read(
  if(category==null)api(action) else api(action,"category_id",category)) {
  val r=JsonReader(it.reader())
  r.beginArray()
  while(r.hasNext()) emit(JsonParser.parseReader(r).asJsonObject)
  r.endArray()
  require(r.peek()==com.google.gson.stream.JsonToken.END_DOCUMENT)
 }
 fun parse(o:JsonObject,kind:String,categories:Map<String,String>):Entry {
  val id=o.field(if(kind==SERIES) "series_id" else "stream_id")
  require(id.isNotBlank())
  val group=categories[o.field("category_id").trim()].orEmpty()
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
   backdrop=backdrop(o),number=o.field("num").toIntOrNull() ?: 0,categoryId=o.field("category_id").trim())
 }
 var outputs:Set<String> = emptySet()
  private set
 fun authenticate(){outputs=http.read(api()){verifyUser(it.reader())}}
 // Only try small lists with an explicit uncategorized bucket. Keep the
 // attempt bounded and private so a failed request never pollutes staging.
 private fun filtered(action:String,kind:String,authorized:Map<String,String>):List<Entry>? {
  if(authorized.size !in 2..8 || "0" !in authorized)return null
  val rows=mutableMapOf<String,Entry>()
  try {
   for(id in authorized.keys.sortedBy{it=="0"}){
    val before=rows.size
    array(action,id){o->
     if(rows.size>=1000 || o.field("category_id").trim()!=id)throw Problem("Filtre incohérent")
     val e=parse(o,kind,authorized)
     if(rows.put(e.id,e)!=null)throw Problem("Doublon")
    }
    if(rows.size==before)return null
   }
  } catch(e:Exception){return null}
  return rows.values.toList()
 }
 fun sync(progress:(String)->Unit,emit:(Entry)->Unit,validated:Boolean=false,diagnostic:(String)->Unit={}) {
  val start=System.nanoTime()
  if(!validated)authenticate()
  diagnostic(if(validated)"auth=prévalidée" else "authMs=${(System.nanoTime()-start)/1000000}")
  val separator=Regex("""^\s*#{3,}\s*(.+?)\s*#{3,}\s*$""")
  val sectionByCategory=mutableMapOf<String,String>()
  for((kind,prefix) in listOf(LIVE to "live",MOVIE to "vod",SERIES to "series")){
   progress(kind)
   val groups=mutableMapOf<String,String>()
   val begin=System.nanoTime()
   array("get_${prefix}_categories"){groups[it.field("category_id").trim()]=it.field("category_name").trim()}
   val hasCategoryList=groups.isNotEmpty()
   val authorized=groups.filter{it.key.isNotEmpty() && it.value.isNotBlank()}
   val loaded=System.nanoTime()
   val action=if(kind==SERIES)"get_series" else "get_${prefix}_streams"
   // Live section boundaries depend on the order of the global response.
   val rows=if(kind==LIVE)null else filtered(action,kind,authorized)
   var separators=0
   var arabicIgnored=0
   var received=0
   var kept=0
   if(rows!=null){
    rows.forEach(emit)
    received=rows.size
    kept=rows.size
   } else {
    array(action){o->
     received++
     val id=o.field("category_id").trim()
     if(hasCategoryList && (id.isEmpty() || id !in authorized))return@array
     if(kind==LIVE){
      val marker=separator.matchEntire(o.field("name"))
      if(marker!=null){
       sectionByCategory[id]=marker.groupValues[1].trim().uppercase()
       separators++
       return@array
      }
      if(sectionByCategory[id]=="ARABIC"){
       arabicIgnored++
       return@array
      }
     }
     emit(parse(o,kind,authorized))
     kept++
    }
   }
   val sections=if(kind==LIVE)" pseudoSeparateurs=$separators pseudoArabicIgnores=$arabicIgnored" else ""
   diagnostic("$prefix categoriesRaw=${groups.size} categoriesAuthorized=${authorized.size} categoriesMs=${(loaded-begin)/1000000} parCategorie=${rows!=null} reçus=$received conservés=$kept ignorés=${received-kept}$sections importMs=${(System.nanoTime()-loaded)/1000000}")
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
      parent=item.id,adult=item.adult,number=(season.toIntOrNull() ?: 0)*10000+n,categoryId=item.categoryId))
    }
   }
  }
 }
}
