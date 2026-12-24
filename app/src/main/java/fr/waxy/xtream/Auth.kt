package fr.waxy.xtream

import com.google.gson.JsonParser
import fr.waxy.domain.Access
import fr.waxy.network.Problem
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.io.Reader

fun verifyUser(reader:Reader):Set<String>{
 val user=try {
  JsonParser.parseReader(reader).asJsonObject.getAsJsonObject("user_info")
 } catch(e:com.google.gson.JsonIOException){throw e.cause ?: e}
 catch(e:RuntimeException){null}
 val auth=user?.field("auth").orEmpty()
 if(auth=="0")throw Problem("Identifiant ou mot de passe incorrect")
 if(auth!="1")throw Problem("Réponse du serveur Xtream invalide")
 if(user?.field("status")?.lowercase() in listOf("expired","banned","disabled"))
  throw Problem("Abonnement expiré ou désactivé")
 return user?.get("allowed_output_formats")?.takeIf{it.isJsonArray}?.asJsonArray
  ?.mapNotNull{it.takeIf{v->v.isJsonPrimitive}?.asString?.lowercase()}
  ?.filter{it=="ts" || it=="m3u8"}?.toSet().orEmpty()
}

fun validateSource(name:String,type:String,a:Access){
 if(name.isBlank()||a.url.isBlank()||type=="Xtream"&&(a.user.isBlank()||a.password.isBlank()))
  throw Problem("Complétez les champs obligatoires")
 if(type!="Fichier" && a.url.toHttpUrlOrNull()==null)throw Problem("URL du serveur invalide")
 if(a.guide.isNotBlank() && a.guide.toHttpUrlOrNull()==null)throw Problem("URL du guide invalide")
}

internal fun validateBeforeSave(check:()->Unit,save:()->Unit){
 check()
 save()
}
