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
import java.util.zip.ZipFile
import fr.waxy.BuildConfig

class UpdateProvider:FileProvider()

@Suppress("DEPRECATION")
private fun PackageInfo.identity():Identity {
 val current=if(Build.VERSION.SDK_INT>=28)signingInfo?.apkContentsSigners?.takeIf{it.isNotEmpty()} else null
 val signers=current ?: signatures
 val code=if(Build.VERSION.SDK_INT>=28)longVersionCode else versionCode.toLong()
 return Identity(packageName,code,signers.orEmpty().map{it.toCharsString()}.toSet())
}

@Suppress("DEPRECATION")
fun verifyArchive(context:Context,file:File,release:Release) {
 try{
  ZipFile(file).use{zip->
   if(zip.getEntry("AndroidManifest.xml")==null || zip.getEntry("classes.dex")==null)
    throw UpdateFailure("APK incomplet ou corrompu.")
  }
  val pm=context.packageManager
  val flags=if(modernSignature(Build.VERSION.SDK_INT))PackageManager.GET_SIGNING_CERTIFICATES else PackageManager.GET_SIGNATURES
  val installed=pm.getPackageInfo(BuildConfig.APPLICATION_ID,flags)
  val archive=pm.getPackageArchiveInfo(file.absolutePath,flags)
   ?: throw UpdateFailure("APK corrompu ou signature illisible.")
  verifyIdentity(installed.identity(),archive.identity(),release.versionCode)
  if(archive.versionName!=release.versionName)throw UpdateFailure("Nom de version incohérent.")
  if(release.minSdk>Build.VERSION.SDK_INT || (Build.VERSION.SDK_INT>=24 &&
    (archive.applicationInfo?.minSdkVersion ?: Int.MAX_VALUE)>Build.VERSION.SDK_INT))
   throw UpdateFailure("Version Android incompatible.")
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
