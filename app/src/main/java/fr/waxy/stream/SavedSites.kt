package fr.waxy.stream

import android.content.SharedPreferences
import java.net.URI
import java.util.UUID

internal data class Bookmark(
    val name:String, val url:String, val tv:Boolean?=null,
    val id:String=UUID.randomUUID().toString()
) {
    val host get()=URI(url).host
    fun smart(global:Boolean)=tv ?: global
}

internal data class Library(
    val sites:List<Bookmark>, val home:String?, val global:Boolean,
    val resume:Boolean=false, val lastId:String?=null, val lastUrl:String?=null
) {
    fun find(id:String?)=sites.find { it.id==id }
    fun launch():Pair<Bookmark,String>? {
        val last=find(lastId)
        if(resume && last!=null && lastUrl!=null && validSite(lastUrl)) return last to lastUrl
        return find(home)?.let { it to it.url }
    }
    fun put(item:Bookmark):Library {
        require(validSite(item.url) && item.name.isNotBlank())
        val old=find(item.id) ?: return copy(sites=sites+item)
        val edited=copy(sites=sites.map { if(it.id==item.id) item else it })
        return if(lastId==item.id && old.url!=item.url) edited.copy(lastId=null,lastUrl=null) else edited
    }
    fun delete(id:String)=copy(sites=sites.filterNot { it.id==id },home=home?.takeUnless { it==id },
        lastId=lastId?.takeUnless { it==id },lastUrl=if(lastId==id) null else lastUrl)

    companion object {
        fun migrate(active:String,previous:String?,smart:Boolean):Library {
            val items=listOfNotNull(active,previous).distinct().filter(::validSite).map { Bookmark(URI(it).host,it) }
            return Library(items,items.find { it.url==active }?.id,smart)
        }
    }
}

internal class SiteStore(private val prefs:SharedPreferences) {
    private fun read():Library {
        val global=prefs.getBoolean("smart",false)
        val ids=prefs.getString("sites.ids",null)
            ?: return Library.migrate(prefs.getString("active",null).orEmpty(),prefs.getString("previous",null),global)
        val items=ids.split(',').mapNotNull { id ->
            val url=prefs.getString("$id.url",null) ?: return@mapNotNull null
            if(!validSite(url)) return@mapNotNull null
            Bookmark(prefs.getString("$id.name",null) ?: URI(url).host,url,
                if(prefs.contains("$id.tv")) prefs.getBoolean("$id.tv",false) else null,id)
        }
        return Library(items,prefs.getString("home",null),global,prefs.getBoolean("resume",false),
            prefs.getString("last.id",null),prefs.getString("last.url",null))
    }
    var data=read()
        private set
    init { if(!prefs.contains("sites.ids")) save(data) }

    fun save(next:Library) {
        val edit=prefs.edit().putString("sites.ids",next.sites.joinToString(","){it.id})
            .putString("home",next.home).putBoolean("resume",next.resume).putBoolean("smart",next.global)
            .putString("last.id",next.lastId).putString("last.url",next.lastUrl)
            .putString("active",next.find(next.home)?.url.orEmpty()).remove("previous")
            .putInt("version",fr.waxy.BuildConfig.VERSION_CODE)
        data.sites.filter { next.find(it.id)==null }.forEach {
            edit.remove("${it.id}.name").remove("${it.id}.url").remove("${it.id}.tv")
        }
        for(item in next.sites) {
            edit.putString("${item.id}.name",item.name).putString("${item.id}.url",item.url)
            if(item.tv==null) edit.remove("${item.id}.tv") else edit.putBoolean("${item.id}.tv",item.tv)
        }
        edit.apply()
        data=next
    }
    fun visit(id:String?,url:String) {
        if(data.find(id)==null || !validSite(url) || (data.lastId==id && data.lastUrl==url)) return
        data=data.copy(lastId=id,lastUrl=url)
        prefs.edit().putString("last.id",id).putString("last.url",url).apply()
    }
}
