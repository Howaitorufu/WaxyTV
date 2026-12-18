package fr.waxy.network

import okhttp3.*
import java.io.InputStream
import java.util.concurrent.TimeUnit

class Problem(message:String):Exception(message)
class Http(seconds:Int) {
 private val client=OkHttpClient.Builder().connectTimeout(seconds.toLong(),TimeUnit.SECONDS)
  .readTimeout(seconds.toLong(),TimeUnit.SECONDS).followSslRedirects(false).build()
 fun <T> read(url:String, block:(InputStream)->T):T {
  client.newCall(Request.Builder().url(url).build()).execute().use {
   if(it.code in listOf(401,403)) throw Problem("Accès refusé. Vérifiez vos identifiants.")
   if(!it.isSuccessful) throw Problem("Erreur HTTP ${it.code}")
   return block(it.body!!.byteStream())
  }
 }
}
