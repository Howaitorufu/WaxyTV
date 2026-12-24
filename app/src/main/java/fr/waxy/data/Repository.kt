package fr.waxy.data

import android.content.Context
import android.net.Uri
import com.google.gson.Gson
import fr.waxy.database.Cache
import fr.waxy.domain.*
import fr.waxy.network.*
import fr.waxy.xtream.Xtream
import fr.waxy.m3u.playlist
import fr.waxy.epg.xmltv
import java.util.zip.GZIPInputStream

interface Repository {
 fun sync(profile:Profile,timeout:Int,replace:Boolean=false,committed:()->Unit={},validated:Boolean=false,status:(String)->Unit)
 fun details(profile:Profile,item:Entry,timeout:Int)
 fun change(item:Entry,edit:(Mark)->Mark)
}
class Local(private val context:Context,private val db:Cache,private val vault:Vault):Repository {
 private val dao=db.dao()
 private val playback=PlaybackRepository(dao::mark,dao::save)
 private fun access(p:Profile)=Gson().fromJson(vault.open(p.secret),Access::class.java)
 private fun lock(item:Entry)=item.copy(backdrop=vault.seal(item.backdrop),url=vault.seal(item.url),image=vault.seal(item.image))
 override fun change(item:Entry,edit:(Mark)->Mark){
  db.runInTransaction {
   playback.change(item,edit)
  }
 }
 override fun details(profile:Profile,item:Entry,timeout:Int){
  if(profile.type!="Xtream") return
  val x=Xtream(Http(timeout),profile.id,access(profile))
  val items=mutableListOf<Entry>()
  val plain=item.copy(url=vault.open(item.url),image=vault.open(item.image),backdrop=vault.open(item.backdrop))
  x.details(plain){e->items+=lock(if(e.id==item.id && e.backdrop.isBlank())e.copy(backdrop=plain.backdrop) else e)}
  db.runInTransaction {
   if(item.kind==SERIES && items.any{it.kind==EP})dao.clearEpisodes(profile.id,item.id)
   dao.entries(items)
  }
 }
 override fun sync(profile:Profile,timeout:Int,replace:Boolean,committed:()->Unit,validated:Boolean,status:(String)->Unit){
  val start=System.nanoTime()
  var roomNs=0L
  fun diagnostic(message:String){if(fr.waxy.BuildConfig.DEBUG)android.util.Log.d("WaxySync",message)}
  val p=profile.id
  val a=access(profile)
  val http=Http(timeout)
  val x=if(profile.type=="Xtream") Xtream(http,p,a) else null
  // Reserved profile outside the UUID namespace. Only one import runs at a time.
  val stage="staging:"+p
  dao.clear(stage,true)
  dao.clearGuide(stage)
  val batch=ArrayList<Entry>(200)
  var count=0
  fun flush(){if(batch.isNotEmpty()){
   val t=System.nanoTime()
   dao.entries(batch)
   roomNs+=System.nanoTime()-t
   batch.clear()
   status("$count titres")
  }}
  fun add(e:Entry){batch+=lock(e.copy(profile=stage));count++;if(batch.size>=200)flush()}
  val url=a.guide.ifBlank {x?.api(path="xmltv.php").orEmpty()}
  try {
   when {
    x!=null->x.sync(status,::add,validated,::diagnostic)
    profile.type=="Fichier"->context.contentResolver.openInputStream(Uri.parse(a.url))?.use { playlist(it,p,"",::add) }
    else->http.read(a.url){ playlist(it,p,a.url,::add) }
   }
   if(count==0) throw Problem("Catalogue vide")
   flush()
   val publish=System.nanoTime()
   db.runInTransaction {
    dao.clear(p,replace)
    dao.publishEntries(stage,p)
    if(!replace)dao.prune(p)
    if(replace)dao.clearGuide(p)
    dao.save(profile.copy(updated=System.currentTimeMillis(),guideUpdated=if(replace)0 else profile.guideUpdated))
   }
   if(x!=null && !validated)context.getSharedPreferences("liveOutputs",0).edit().putStringSet(p,x.outputs).apply()
   roomNs+=System.nanoTime()-publish
  } finally {dao.clear(stage,true)}
  diagnostic("roomMs=${roomNs/1000000} catalogueMs=${(System.nanoTime()-start)/1000000}")
  committed()
  if(url.isBlank()) return
  status("Guide TV")
  val guide=System.nanoTime()
  try {
   var n=0
   val shows=ArrayList<Show>(500)
   http.read(url){raw->
    val buf=raw.buffered()
    buf.mark(2)
    val gzip=buf.read()==31 && buf.read()==139
    buf.reset()
    xmltv(if(gzip) GZIPInputStream(buf) else buf,stage) {
     shows+=it
     n++
     if(shows.size==500){dao.shows(shows);shows.clear();status("$n programmes")}
    }
   }
   if(n==0)throw Problem("Guide vide")
   if(shows.isNotEmpty())dao.shows(shows)
   db.runInTransaction {
    dao.clearGuide(p)
    dao.publishShows(stage,p)
    dao.guideDate(p,System.currentTimeMillis())
   }
  } catch(e:Exception){throw Problem(if(replace)"Profil enregistré, guide indisponible." else "Catalogue actualisé, guide indisponible. Ancien guide conservé.")}
  finally {
   dao.clearGuide(stage)
   diagnostic("epgMs=${(System.nanoTime()-guide)/1000000} totalMs=${(System.nanoTime()-start)/1000000}")
  }
 }
}
