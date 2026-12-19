package fr.waxy.update

import android.app.Application
import android.os.Build
import androidx.compose.runtime.*
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import fr.waxy.BuildConfig
import kotlinx.coroutines.*
import okhttp3.*
import java.io.*
import java.util.concurrent.TimeUnit

class Updates(private val app:Application):AndroidViewModel(app){
 private val prefs=app.getSharedPreferences("stable_updates",0).also { p ->
  if(!BuildConfig.DEBUG && p.contains("url")){
   val auto=p.getBoolean("auto",true)
   p.edit().clear().putBoolean("auto",auto).apply()
  }
 }
 private val client by lazy { updateClient() }
 var url by mutableStateOf(if(BuildConfig.DEBUG) prefs.getString("url",null) ?: BuildConfig.UPDATE_MANIFEST_URL else BuildConfig.UPDATE_MANIFEST_URL)
  private set
 var automatic by mutableStateOf(prefs.getBoolean("auto",true))
  private set
 var last by mutableLongStateOf(prefs.getLong("last",0))
  private set
 var available by mutableStateOf<Release?>(null)
  private set
 var message by mutableStateOf("")
  private set
 var busy by mutableStateOf(false)
  private set
 var percent by mutableIntStateOf(-1)
  private set
 var permission by mutableStateOf(false)
  private set
 var prompt by mutableStateOf(false)
  private set
 var latest by mutableStateOf(prefs.getString("latest","").orEmpty())
  private set
 var ignoredName by mutableStateOf(prefs.getString("ignoredName","").orEmpty())
  private set
 var retry by mutableStateOf(false)
  private set
 var channelStatus by mutableStateOf(if(last==0L)"Non vérifié" else "Dernière vérification réussie")
  private set
 private var manualOpen=false
 private var reminder=Reminder(prefs.getInt("ignoredVersionCode",0),prefs.getInt("postponed",0),prefs.getLong("until",0))
 private var foreground=false
 private var ready:File?=null
 private var task:Job?=null
 @Volatile private var request:Call?=null
 private val folder get()=File(app.cacheDir,"updates")
 val configured get()=runCatching{!java.net.URI(url).host.endsWith(".invalid",true)}.getOrDefault(false)

 init {
  viewModelScope.launch(Dispatchers.IO){
   runCatching {folder.listFiles()?.filter{it.lastModified()<System.currentTimeMillis()-DAY_MS}?.forEach{it.delete()}}
  }
  viewModelScope.launch{
   delay(2000)
   if(!automatic || !configured || manualOpen || busy || available!=null)return@launch
   val now=System.currentTimeMillis()
   if(due(automatic,prefs.getLong("attempt",0),now))checkNow(true)
   else if(reminder.postponed!=0 && now>=reminder.until){
    val cached=prefs.getString("stableJson",null) ?: return@launch
    runCatching{show(parseRelease(cached),true)}
   }
  }
 }

 fun manual(open:Boolean){manualOpen=open}
 private fun show(release:Release,silent:Boolean){
  if(reminder.offer(release.versionCode,BuildConfig.VERSION_CODE,!silent,automatic,System.currentTimeMillis())){
   if(release.minSdk>Build.VERSION.SDK_INT && silent)return
   available=release
   prompt=silent && !manualOpen
   if(release.minSdk>Build.VERSION.SDK_INT)message="Cette version nécessite Android API ${release.minSdk}."
  }else if(!silent)message="WaxyTV est à jour."
 }
 fun decide(action:Decision){
  if(busy){cancel();prompt=false}
  val v=available
  if(v!=null){
   reminder=reminder.choose(action,v.versionCode,System.currentTimeMillis())
   if(action==Decision.IGNORE)ignoredName=v.versionName
   prefs.edit().putString("ignoredName",ignoredName).putInt("ignoredVersionCode",reminder.ignored)
    .putInt("postponed",reminder.postponed).putLong("until",reminder.until).apply()
  }
  if(busy)available=null else later()
 }
 fun resetIgnored(){
  reminder=Reminder()
  ignoredName=""
  prefs.edit().remove("ignoredName").remove("ignoredVersionCode").remove("postponed")
   .remove("until").remove("attempt").apply()
  message="Version ignorée réinitialisée."
 }
 fun toggle(){
  automatic=!automatic
  prefs.edit().putBoolean("auto",automatic).apply()
 }
 fun configure(address:String):Boolean{
  if(!BuildConfig.DEBUG || busy)return false
  return try {
   val value=publicUrl(address)
   if(value!=url){
    url=value
    last=0
    resetIgnored()
    later()
    latest=""
    channelStatus="Non vérifié"
    prefs.edit().putString("url",value).remove("last").remove("stableJson").remove("latest").apply()
   }
   true
  }catch(e:UpdateFailure){message=e.detail;false}
 }
 private fun later(){
  if(busy)return
  prompt=false
  retry=false
  available=null
  ready?.delete()
  ready=null
  permission=false
  message=""
 }
 private suspend fun <T> fetch(address:String,limit:Long,seconds:Long,read:(InputStream)->T):T {
  val call=client.newCall(Request.Builder().url(publicUrl(address)).get().build())
  call.timeout().timeout(seconds,TimeUnit.SECONDS)
  request=call
  try {
   currentCoroutineContext().ensureActive()
   return call.execute().use {response->
    if(response.code!=200)throw IOException()
    val body=response.body ?: throw IOException()
    if(body.contentLength()>limit)throw UpdateFailure("Taille du fichier incorrecte.")
    read(body.byteStream())
   }
  }finally{request=null}
 }

 fun checkNow(silent:Boolean=false){
  if(busy)return
  if(!configured){message="Configurez l’adresse HTTPS du canal Stable.";return}
  later()
  busy=true
  val address=url
  prefs.edit().putLong("attempt",System.currentTimeMillis()).apply()
  task=viewModelScope.launch{
   try{
    val (release,json)=withContext(Dispatchers.IO){
     fetch(address,MAX_JSON,20){stream->
      val bytes=ByteArrayOutputStream()
      transfer(stream,bytes,MAX_JSON)
      val data=bytes.toString("UTF-8")
      parseRelease(data) to data
     }
    }
    last=System.currentTimeMillis()
    latest=release.versionName
    channelStatus="Accessible"
    prefs.edit().putLong("last",last).putString("latest",latest).putString("stableJson",json).apply()
    show(release,silent)
   }catch(e:CancellationException){throw e}
   catch(e:Exception){channelStatus="Indisponible";message=checkFailure(silent)}
   finally{busy=false}
  }
 }
 fun cancel(){
  if(percent>=0){
   task?.cancel()
   request?.cancel()
  }
 }
 fun download(){
  val release=available ?: return
  if(busy || release.minSdk>Build.VERSION.SDK_INT)return
  ready?.delete()
  ready=null
  permission=false
  message=""
  busy=true
  retry=false
  percent=0
  task=viewModelScope.launch{
   var draft:File?=null
   var keep=false
   try{
    val result=withContext(Dispatchers.IO){
     val job=currentCoroutineContext().job
     val dir=folder.apply{mkdirs()}
     val file=File.createTempFile("waxy-", ".part",dir)
     draft=file
     val digest=fetch(release.apkUrl,release.size,600){input->
      file.outputStream().buffered().use {out->
       transfer(input,out,MAX_APK,release.size,{job.isActive}){percent=it}
      }
     }
     job.ensureActive()
     verifyHash(release.sha256,digest)
     job.ensureActive()
     val apk=File(dir,file.nameWithoutExtension+".apk")
     if(!file.renameTo(apk))throw IOException()
     draft=apk
     verifyArchive(app,apk,release)
     job.ensureActive()
     apk
    }
    keep=true
    ready=result
    present(true)
   }catch(_:CancellationException){retry=true;message="Téléchargement annulé."}
   catch(e:Exception){
    retry=true
    message=if(!isActive)"Téléchargement annulé." else (e as? UpdateFailure)?.detail ?: "Téléchargement interrompu."
   }finally{
    if(!keep)draft?.delete()
    busy=false
    percent=-1
   }
  }
 }
 fun resume(){foreground=true;present()}
 fun pause(){foreground=false}
 private fun present(openSettings:Boolean=false){
  val file=ready ?: return
  if(!foreground)return
  try {
   permission=perSource(Build.VERSION.SDK_INT) && needsPermission(app)
   if(permission){
    message="Autorisez WaxyTV à installer cette mise à jour dans les paramètres Android."
    if(openSettings)authorize()
    return
   }
   if(file.length()!=available?.size)throw IOException()
   install(app,file)
   ready=null
   message="Confirmez la mise à jour dans l’installateur Android."
  }catch(_:Exception){
   ready=null
   file.delete()
   retry=true
   message="Impossible d’ouvrir l’installateur. Vérifiez les autorisations de l’appareil."
  }
 }
 fun authorize(){
  if(permission)try{openPermission(app)}catch(_:Exception){message="Ouvrez les paramètres Android des sources inconnues pour autoriser WaxyTV."}
 }
 override fun onCleared(){request?.cancel();ready?.delete();super.onCleared()}
}
