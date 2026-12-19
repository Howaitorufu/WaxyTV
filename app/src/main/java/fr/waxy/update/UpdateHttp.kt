package fr.waxy.update

import okhttp3.*
import java.util.concurrent.TimeUnit

private val redirectCodes=setOf(301,302,303,307,308)
private const val MAX_REDIRECTS=5

internal fun updateClient():OkHttpClient =
 OkHttpClient.Builder()
  .connectTimeout(12,TimeUnit.SECONDS).readTimeout(30,TimeUnit.SECONDS)
  .cookieJar(CookieJar.NO_COOKIES).retryOnConnectionFailure(false)
  .followRedirects(false).followSslRedirects(false)
  .addInterceptor(::followUpdateRedirects)
  .build()

// Un seul Call conserve le délai global et l’annulation sur toute la chaîne.
private fun followUpdateRedirects(chain:Interceptor.Chain):Response {
 var url=chain.request().url
 val visited=mutableSetOf<HttpUrl>()
 while(true){
  if(!url.isHttps || url.username.isNotEmpty() || url.password.isNotEmpty())
   throw UpdateFailure("Redirection interdite.")
  if(!visited.add(url) || visited.size>MAX_REDIRECTS+1)
   throw UpdateFailure("Boucle ou trop de redirections.")
  // Requête neuve sans en-têtes hérités. GitHub signe la query du CDN.
  val response=chain.proceed(Request.Builder().url(url).get().build())
  if(response.code !in redirectCodes)return response
  response.use {
   val location=it.headers.values("Location").singleOrNull()
   url=location?.let(url::resolve) ?: throw UpdateFailure("Redirection invalide.")
  }
 }
}
