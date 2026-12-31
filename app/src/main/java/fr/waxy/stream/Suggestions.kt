package fr.waxy.stream

import com.google.gson.stream.JsonReader
import com.google.gson.stream.JsonToken
import java.net.URI
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

internal data class Suggestion(val id:String,val name:String,val url:String,
    val description:String?,val category:String?,val order:Int,val enabled:Boolean)

internal fun siteKey(url:String):String {
    val u=URI(url)
    return u.host.lowercase(Locale.ROOT)+
        (if(u.port in listOf(-1,443)) "" else ":"+u.port)+u.rawPath.ifEmpty { "/" }+
        (u.rawQuery?.let { "?$it" } ?: "")+(u.rawFragment?.let { "#$it" } ?: "")
}

internal fun parseSuggestions(json:String):List<Suggestion> {
    val r=JsonReader(json.reader())
    fun string(limit:Int):String {
        require(r.peek()==JsonToken.STRING)
        return r.nextString().also { s ->
            require(s.length in 1..limit && s.trim()==s && s.none { it.isISOControl() })
        }
    }
    fun number():Int {
        require(r.peek()==JsonToken.NUMBER)
        return r.nextString().toInt().also { require(it in 0..1000000) }
    }
    fun fields(read:(String)->Unit) {
        val seen=mutableSetOf<String>()
        r.beginObject()
        while(r.hasNext()){
            val key=r.nextName()
            require(seen.add(key))
            read(key)
        }
        r.endObject()
    }
    val ids=mutableSetOf<String>()
    val urls=mutableSetOf<String>()
    val sites=mutableListOf<Suggestion>()
    var version=false
    var date=false
    var list=false
    fields { key ->
        when(key){
            "schemaVersion" -> version=number()==1
            "updatedAt" -> {
                val value=string(20)
                val format=SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'",Locale.US)
                format.isLenient=false
                format.timeZone=TimeZone.getTimeZone("UTC")
                date=value.length==20 && format.format(format.parse(value)!!)==value
            }
            "sites" -> {
                r.beginArray()
                while(r.hasNext()){
                    require(sites.size<100)
                    var id=""
                    var name=""
                    var url=""
                    var description:String?=null
                    var category:String?=null
                    var order:Int?=null
                    var enabled:Boolean?=null
                    fields { field ->
                        when(field){
                            "id" -> id=string(64)
                            "name" -> name=string(60)
                            "url" -> url=string(2048)
                            "description" -> description=string(300)
                            "category" -> category=string(60)
                            "order" -> order=number()
                            "enabled" -> enabled=r.nextBoolean()
                            else -> error("Champ inconnu")
                        }
                    }
                    require(id.matches(Regex("[a-z0-9][a-z0-9_-]*")) && ids.add(id))
                    require(name.isNotEmpty() && url.startsWith("https://") && validSite(url))
                    require(URI(url).rawAuthority.matches(Regex("[a-zA-Z0-9.-]+(:[0-9]+)?")) && urls.add(siteKey(url)))
                    sites.add(Suggestion(id,name,url,description,category,requireNotNull(order),requireNotNull(enabled)))
                }
                r.endArray()
                list=true
            }
            else -> error("Champ inconnu")
        }
    }
    require(version && date && list && r.peek()==JsonToken.END_DOCUMENT)
    return sites.filter { it.enabled }.sortedWith(compareBy({it.order},{it.id}))
}
