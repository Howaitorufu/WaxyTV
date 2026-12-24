package fr.waxy.presentation

import android.app.Application
import android.util.Log
import androidx.compose.runtime.*
import androidx.lifecycle.*
import androidx.room.Room
import com.google.gson.Gson
import fr.waxy.BuildConfig
import fr.waxy.data.*
import fr.waxy.database.Cache
import fr.waxy.domain.*
import fr.waxy.network.*
import fr.waxy.xtream.*
import fr.waxy.settings.Options
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import java.util.UUID

class Model(app:Application):AndroidViewModel(app){
 val options=Options(app)
 val appearance=Appearance(fr.waxy.settings.DesignStorage(app),viewModelScope)
 private val db=Room.databaseBuilder(app,Cache::class.java,"waxy.db").addMigrations(fr.waxy.database.upgrade,fr.waxy.database.guideMigration,fr.waxy.database.kidsCategoryMigration).build()
 val dao=db.dao()
 val vault=Vault(app)
 private val repo:Repository=Local(app,db,vault)
 val profiles=dao.profiles().stateIn(viewModelScope,SharingStarted.Eagerly,emptyList())
 var status by mutableStateOf("")
 var busy by mutableStateOf(false)
 var report by mutableStateOf(fr.waxy.player.Report())
 fun record(value:fr.waxy.player.Report){
  report=value
  if(BuildConfig.DEBUG)Log.d("WaxyTV.Player",value.summary())
 }
 var playing by mutableStateOf<Card?>(null)
 private var queue=emptyList<String>()
 private var zapJob:Job?=null
 private var category:String?=null
 var launched=false
 private fun task(label:String,work:suspend ()->Unit){
  if(busy)return
  busy=true
  status=label
  viewModelScope.launch {
   try {
    withContext(Dispatchers.IO){work()}
    status=""
   } catch(e:Exception){
    if(BuildConfig.DEBUG)Log.w("WaxyTV","$label · ${e.javaClass.simpleName}")
    status=when(e){
     is Problem->e.message.orEmpty()
     is java.net.SocketTimeoutException->"Délai dépassé"
     is java.net.UnknownHostException, is java.net.ConnectException->"Serveur inaccessible. Vérifiez son adresse et le réseau."
     is java.io.IOException->"Source inaccessible. Vérifiez le réseau ou le fichier."
     else->"Données invalides ou source inaccessible"
    }
   } finally {busy=false}
  }
 }
 fun add(name:String,type:String,a:Access,done:()->Unit)=task("Vérification de la connexion…"){
  validateSource(name,type,a)
  val p=Profile(UUID.randomUUID().toString(),name,type,vault.seal(Gson().toJson(a)))
  validateBeforeSave({
   if(type=="Xtream"){
    val source=Xtream(Http(options.timeout),p.id,a)
    source.authenticate()
    getApplication<Application>().getSharedPreferences("liveOutputs",0).edit().putStringSet(p.id,source.outputs).apply()
   }
  }){dao.save(p)}
  withContext(Dispatchers.Main.immediate){
   options.active=p.id
   options.save()
   done()
  }
  repo.sync(p,options.timeout,validated=true){message->viewModelScope.launch{status=message}}
 }
 suspend fun readAccess(p:Profile):Access=withContext(Dispatchers.IO){
  Gson().fromJson(vault.open(p.secret),Access::class.java)
 }
 fun editProfile(p:Profile,name:String,type:String,a:Access,saved:()->Unit)=task("Enregistrement"){
  validateSource(name,type,a)
  val revised=p.revise(name,type,readAccess(p),a){vault.seal(Gson().toJson(it))}
  if(revised.secret==p.secret){
   dao.save(revised)
   withContext(Dispatchers.Main.immediate){saved()}
  } else repo.sync(revised,options.timeout,true,{viewModelScope.launch{saved()}}){message->
   viewModelScope.launch{status=message}
  }
 }
 private fun syncNow(p:Profile)=repo.sync(p,options.timeout){message->viewModelScope.launch{status=message}}
 fun sync(p:Profile)=task("Synchronisation"){syncNow(p)}
 fun details(p:Profile,item:Entry)=task("Fiche"){
  if(options.kidsMode && !kidsAllowed(item))throw Problem("Ce contenu n'est pas disponible dans l'espace Enfant.")
  repo.details(p,item,options.timeout)
 }
 fun clear(p:Profile,delete:Boolean)=task("Nettoyage"){
  db.runInTransaction {
   dao.clear(p.id,true)
   dao.clearGuide(p.id)
   if(delete){dao.forget(p.id);dao.remove(p.id)} else dao.save(p.copy(updated=0,guideUpdated=0))
  }
 }
 fun update(e:Entry,block:(Mark)->Mark){
  viewModelScope.launch {
   try{withContext(Dispatchers.IO){if(!options.kidsMode||kidsAllowed(e))repo.change(e,block)}}
   catch(ex:CancellationException){throw ex}
   catch(ex:Exception){status="Impossible d’enregistrer la progression ou le favori"}
  }
 }
 fun last(p:Profile,parent:String=""){
  viewModelScope.launch {
   val card=withContext(Dispatchers.IO){dao.last(p.id,if(parent=="") LIVE else EP,parent,options.adult)}
   if(card!=null && options.active==p.id) play(card,listOf(card),if(parent.isBlank())card.item.category else null) else status="Aucune lecture précédente"
  }
 }
 fun play(card:Card,list:List<Card>,activeCategory:String?=null){
  if(options.kidsMode){
   viewModelScope.launch{
    val allowed=runCatching{withContext(Dispatchers.IO){kidsAllowed(card.item)}}.getOrDefault(false)
    if(!options.kidsMode || !allowed){status="Ce contenu n'est pas disponible dans l'espace Enfant.";return@launch}
    startPlaying(card,list,activeCategory)
   }
   return
  }
  startPlaying(card,list,activeCategory)
 }
 private fun startPlaying(card:Card,list:List<Card>,activeCategory:String?){
  zapJob?.cancel()
  category=activeCategory
  queue=if(activeCategory==null)list.filter{it.item.kind==LIVE}.map{it.item.id} else emptyList()
  playing=card
 }
 private suspend fun kidsAllowed(entry:Entry):Boolean{
  if(entry.profile!=options.active)return false
  val base=if(entry.kind==EP)dao.entry(entry.profile,entry.parent).first() ?: return false else entry
  val refs=dao.categoryRefs(entry.profile,base.kind).first()
  val categories=fr.waxy.domain.KidsCategoryDetector.detect(refs)
  val candidate=if(entry.kind==EP)base.copy(title=entry.title,info=entry.info,adult=base.adult||entry.adult) else entry
  return fr.waxy.domain.kidsSafe(candidate,categories)
 }
 fun checkKidsContent(entry:Entry,result:(Boolean)->Unit){
  viewModelScope.launch{
   val allowed=runCatching{withContext(Dispatchers.IO){kidsAllowed(entry)}}.getOrDefault(false)
   result(allowed)
  }
 }
 fun setKidsMode(enabled:Boolean){options.updateKidsMode(enabled);options.save()}
 val hasKidsPin:Boolean get()=options.kidsPinEncrypted.isNotBlank()
 fun configureKidsPin(pin:String,done:()->Unit){
  if(pin.length !in 4..8 || pin.any{!it.isDigit()}){status="Le code parental doit contenir 4 à 8 chiffres";return}
  viewModelScope.launch {
   try{
    val sealed=withContext(Dispatchers.IO){vault.seal(pin)}
    options.kidsPinEncrypted=sealed
    options.kidsPinFailures=0
    options.kidsPinBlockedUntil=0L
    options.updateKidsMode(true)
    options.save()
    status=""
    done()
   }catch(_:Exception){status="Impossible d'enregistrer le code parental"}
  }
 }
 fun verifyKidsPin(pin:String,done:(Boolean)->Unit){
  viewModelScope.launch {
   val now=System.currentTimeMillis()
   if(now<options.kidsPinBlockedUntil){status="Réessayez dans ${(options.kidsPinBlockedUntil-now+999)/1000} s";done(false);return@launch}
   val valid=withContext(Dispatchers.IO){runCatching{pinMatches(pin,vault.open(options.kidsPinEncrypted))}.getOrDefault(false)}
   if(valid){options.kidsPinFailures=0;options.kidsPinBlockedUntil=0L}
   else {
    options.kidsPinFailures++
    if(options.kidsPinFailures>=5){options.kidsPinFailures=0;options.kidsPinBlockedUntil=System.currentTimeMillis()+60_000L}
   }
   options.save()
   done(valid)
  }
 }
 fun replay(card:Card,show:Show){
  viewModelScope.launch {
   try {
    val e=card.item
    val link=withContext(Dispatchers.IO){
     vault.seal(fr.waxy.xtream.archiveLink(vault.open(e.url),show.start,show.end))
    }
    if(options.active==e.profile)play(card.copy(item=e.copy(url=link,title=show.title,kind="Replay"),position=0),emptyList())
   } catch(ex:Exception){status="Archive indisponible"}
  }
 }
 fun zap(delta:Int){
  val current=playing ?: return
  if(current.item.kind!=LIVE)return
  val p=current.item.profile
  val group=category
  val adult=options.adult
  zapJob?.cancel()
  zapJob=viewModelScope.launch {
   try {
    if(group!=null && queue.isEmpty())queue=withContext(Dispatchers.IO){dao.channelIds(p,group,adult)}
    val id=nextChannel(queue,current.item.id,delta,options.reverse) ?: return@launch
    val target=dao.watch(p,id,adult).first()
    if(target!=null && options.kidsMode && !kidsAllowed(target.item))return@launch
    if(playing===current && target!=null && options.active==p)playing=target
   }catch(e:CancellationException){throw e}
   catch(_:Exception){status="Chaîne indisponible"}
  }
 }
}

