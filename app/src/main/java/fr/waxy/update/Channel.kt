package fr.waxy.update

import com.google.gson.stream.JsonReader
import com.google.gson.stream.JsonToken
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.io.*
import java.security.MessageDigest
import java.util.concurrent.CancellationException

const val PACKAGE_ID="fr.waxy.iptv"
const val DAY_MS=86_400_000L
const val MAX_APK=256L*1024*1024
const val MAX_JSON=65536L

data class Release(val versionCode:Int,val versionName:String,val minSdk:Int,
 val apkUrl:String,val sha256:String,val size:Long,val releaseNotes:List<String>,val mandatory:Boolean)

class UpdateFailure(val detail:String):IOException(detail)
fun newer(remote:Int,local:Int)=remote>local
fun due(enabled:Boolean,last:Long,now:Long)=enabled && (last==0L || now-last>=DAY_MS)
fun perSource(sdk:Int)=sdk>=26
fun modernSignature(sdk:Int)=sdk>=28

fun publicUrl(raw:String):String{
 val url=raw.trim().toHttpUrlOrNull() ?: throw UpdateFailure("Adresse HTTPS invalide.")
 if(!url.isHttps || url.username.isNotEmpty() || url.password.isNotEmpty() ||
  url.query!=null || url.fragment!=null)throw UpdateFailure("Utilisez une URL HTTPS publique sans identifiants ni paramètres.")
 return raw.trim()
}

fun parseRelease(json:String):Release {
 try {
  val reader=JsonReader(json.reader())
  var code=0
  var name=""
  var min=0
  var apk=""
  var hash=""
  var size=0L
  var mandatory=false
  val notes=mutableListOf<String>()
  val keys=mutableSetOf<String>()
  fun string():String {require(reader.peek()==JsonToken.STRING);return reader.nextString()}
  fun number():Long {require(reader.peek()==JsonToken.NUMBER);return reader.nextString().toLong()}
  fun positive()=number().also{require(it in 1..Int.MAX_VALUE.toLong())}.toInt()
  reader.beginObject()
  while(reader.hasNext()){
   val key=reader.nextName()
   require(keys.add(key))
   when(key){
    "versionCode"->code=positive()
    "versionName"->name=string().also{require(it==it.trim())}
    "minSdk"->min=positive()
    "apkUrl"->apk=publicUrl(string())
    "sha256"->hash=string().lowercase()
    "size"->size=number()
    "mandatory"->{require(reader.peek()==JsonToken.BOOLEAN);mandatory=reader.nextBoolean()}
    "releaseNotes"->{
     reader.beginArray()
     while(reader.hasNext()){
      require(notes.size<100)
      notes+=string().also{require(it.length<=2000)}
     }
     reader.endArray()
    }
    else->reader.skipValue()
   }
  }
  reader.endObject()
  require(reader.peek()==JsonToken.END_DOCUMENT && code>0 && min>0 && name.length in 1..80 &&
   apk.isNotEmpty() && hash.matches(Regex("[a-f0-9]{64}")) && size in 1..MAX_APK)
  return Release(code,name,min,apk,hash,size,notes,mandatory)
 }catch(_:Exception){throw UpdateFailure("Fichier de mise à jour invalide.")}
}

fun transfer(input:InputStream,out:OutputStream,limit:Long,expected:Long?=null,
 active:()->Boolean={true},progress:(Int)->Unit={}):String {
 val digest=MessageDigest.getInstance("SHA-256")
 val buffer=ByteArray(32768)
 var total=0L
 var previous=-1
 while(true){
  if(!active())throw CancellationException()
  val n=input.read(buffer)
  if(n<0)break
  total+=n
  if(total>limit || (expected!=null && total>expected))throw UpdateFailure("Taille du fichier incorrecte.")
  out.write(buffer,0,n)
  digest.update(buffer,0,n)
  if(expected!=null){
   val percent=(total*100/expected).toInt()
   if(percent!=previous){progress(percent);previous=percent}
  }
 }
 if(!active())throw CancellationException()
 if(expected!=null && total!=expected)throw UpdateFailure("Téléchargement interrompu. Réessayez.")
 return digest.digest().hex()
}

fun verifyHash(expected:String,actual:String){
 if(!expected.equals(actual,true))throw UpdateFailure("SHA-256 incorrect. Installation annulée.")
}

internal fun fingerprint(bytes:ByteArray):String {
 if(bytes.isEmpty())throw UpdateFailure("Certificat vide.")
 return MessageDigest.getInstance("SHA-256").digest(bytes).hex()
}

private fun ByteArray.hex()=joinToString(""){"%02x".format(it)}

internal fun verifyStructure(file:File,size:Long){
 if(!file.isFile || !file.canRead() || file.length()!=size || size !in 1..MAX_APK)
  throw UpdateFailure("APK illisible ou taille incorrecte.")
 java.util.zip.ZipFile(file).use{zip->
  for(name in listOf("AndroidManifest.xml","classes.dex")){
   if((zip.getEntry(name)?.size ?: 0)<=0)throw UpdateFailure("APK incomplet ou corrompu.")
  }
 }
}

internal fun verifyMetadata(release:Release,name:String?,minSdk:Int,sdk:Int){
 if(name!=release.versionName)throw UpdateFailure("Nom de version incohérent.")
 if(release.minSdk !in 1..sdk || minSdk !in 1..sdk)throw UpdateFailure("Version Android incompatible.")
}

private fun Identity.diagnostic()=certificates.sorted().joinToString(", ",prefix="(${certificates.size}) "){it.take(12)+"…"}

data class Identity(val packageName:String,val code:Long,val certificates:Set<String>)
fun verifyIdentity(installed:Identity,archive:Identity,announced:Int){
 if(installed.packageName!=PACKAGE_ID || archive.packageName!=PACKAGE_ID)
  throw UpdateFailure("Cet APK n’appartient pas à WaxyTV.")
 if(archive.code<=installed.code || archive.code!=announced.toLong())
  throw UpdateFailure("Version APK incorrecte ou déjà installée.")
 if(installed.certificates.isEmpty() || installed.certificates.any{!it.matches(Regex("[0-9a-f]{64}"))} || installed.certificates!=archive.certificates)
  throw UpdateFailure("Signature refusée.\nInstallée ${installed.diagnostic()}\nAPK ${archive.diagnostic()}")
}

const val LATER_MS=12*60*60*1000L
enum class Decision { LATER, BACK, IGNORE }
data class Reminder(val ignored:Int=0,val postponed:Int=0,val until:Long=0){
 fun choose(action:Decision,version:Int,now:Long)=when(action){
  Decision.IGNORE->Reminder(ignored=version)
  Decision.BACK,Decision.LATER->copy(postponed=version,until=now+LATER_MS)
 }
 fun offer(remote:Int,local:Int,manual:Boolean,enabled:Boolean,now:Long):Boolean=
  newer(remote,local) && (manual || (enabled && remote!=ignored && (remote!=postponed || now>=until)))
}
fun checkFailure(silent:Boolean)=if(silent)"" else "Impossible de vérifier les mises à jour."
