package fr.waxy.update

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import java.io.File
import android.content.pm.Signature
import fr.waxy.BuildConfig

class UpdateProvider:FileProvider()

internal fun Signature.sha256():String = fingerprint(toByteArray())

@Suppress("DEPRECATION")
private fun PackageInfo.identity():Identity {
 val current=if(Build.VERSION.SDK_INT>=28) signingInfo?.apkContentsSigners else null
 val signers=current?.takeIf{it.isNotEmpty()} ?: signatures
 val code=if(Build.VERSION.SDK_INT>=28)longVersionCode else versionCode.toLong()
 return Identity(packageName,code,signers.orEmpty().map{it.sha256()}.toSet())
}

@Suppress("DEPRECATION")
private fun readPackage(archive:Boolean,load:(Int)->PackageInfo?):Pair<PackageInfo,Identity>{
 val legacy=PackageManager.GET_SIGNATURES
 if(Build.VERSION.SDK_INT>=28){
  val result=runCatching {
   val info=load(PackageManager.GET_SIGNING_CERTIFICATES or legacy) ?: return@runCatching null
   val id=info.identity()
   if(id.certificates.isEmpty() || id.packageName.isBlank() || id.code<=0 ||
     (archive && (info.versionName.isNullOrBlank() || info.applicationInfo==null))) null
   else info to id
  }.getOrNull()
  if(result!=null)return result
 }
 val info=load(legacy) ?: throw UpdateFailure("APK corrompu ou signature illisible.")
 return info to info.identity()
}

private fun archiveMinSdk(pm:PackageManager,info:PackageInfo,file:File):Int {
 val app=info.applicationInfo ?: throw UpdateFailure("Informations Android absentes.")
 if(Build.VERSION.SDK_INT>=24)return app.minSdkVersion
 // API 23 ne publie pas ApplicationInfo.minSdkVersion.
 app.sourceDir=file.absolutePath
 app.publicSourceDir=file.absolutePath
 pm.getResourcesForApplication(app).assets.openXmlResourceParser("AndroidManifest.xml").use { xml ->
  while(xml.next()!=org.xmlpull.v1.XmlPullParser.END_DOCUMENT){
   if(xml.eventType==org.xmlpull.v1.XmlPullParser.START_TAG && xml.depth==2 && xml.name=="uses-sdk")
    return xml.getAttributeIntValue("http://schemas.android.com/apk/res/android","minSdkVersion",-1)
  }
 }
 throw UpdateFailure("Version Android minimale illisible.")
}

@Suppress("DEPRECATION")
fun verifyArchive(context:Context,file:File,release:Release) {
 try{
  verifyStructure(file,release.size)
  val pm=context.packageManager
  val installed=readPackage(false){pm.getPackageInfo(BuildConfig.APPLICATION_ID,it)}.second
  val (archive,identity)=readPackage(true){pm.getPackageArchiveInfo(file.absolutePath,it)}
  verifyIdentity(installed,identity,release.versionCode)
  verifyMetadata(release,archive.versionName,archiveMinSdk(pm,archive,file),Build.VERSION.SDK_INT)
 } catch(e:UpdateFailure){throw e}
 catch(_:Exception){throw UpdateFailure("Impossible de vérifier l’APK et son certificat.")}
}

fun needsPermission(context:Context):Boolean =
 Build.VERSION.SDK_INT>=26 && !context.packageManager.canRequestPackageInstalls()

fun openPermission(context:Context){
 if(Build.VERSION.SDK_INT>=26){
  context.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
   Uri.parse("package:"+context.packageName)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
 }
}

fun install(context:Context,file:File){
 val uri=FileProvider.getUriForFile(context,context.packageName+".updates",file)
 val intent=Intent(Intent.ACTION_VIEW).setDataAndType(uri,"application/vnd.android.package-archive")
  .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
 context.startActivity(intent)
}
