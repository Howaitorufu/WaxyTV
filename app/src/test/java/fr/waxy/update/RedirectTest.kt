package fr.waxy.update

import okhttp3.*
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayOutputStream

class RedirectTest {
 private val start="https://github.com/example/file.apk"
 private val cdn="https://cdn.example/file.apk?sig=temporary%2Bvalue"
 private val sha="ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad"
 private val requests=mutableListOf<String>()

 private fun download(locations:List<String>,code:Int=302,size:Long=3,hash:String=sha){
  val client=updateClient().newBuilder().addInterceptor { chain ->
   val req=chain.request()
   assertNull(req.header("Cookie"))
   assertNull(req.header("Authorization"))
   val location=locations.getOrNull(requests.size)
   requests+=req.url.toString()
   val response=Response.Builder().request(req).protocol(Protocol.HTTP_1_1).message("test")
   if(location==null)response.code(200).body("abc".toResponseBody()).build()
   else response.code(code).header("Location",location).body("".toResponseBody()).build()
  }.build()
  val request=Request.Builder().url(start).header("Cookie","test").header("Authorization","test").build()
  client.newCall(request).execute().use {
   assertEquals(200,it.code)
   verifyHash(hash,transfer(it.body!!.byteStream(),ByteArrayOutputStream(),MAX_APK,size))
  }
 }

 @Test fun httpsRedirects(){
  for(code in listOf(301,302,303,307,308)){
   requests.clear()
   download(listOf("/next",cdn),code)
   assertEquals(listOf(start,"https://github.com/next",cdn),requests)
  }
 }
 @Test fun insecureTargets(){
  for(url in listOf("http://cdn.example/file","https://user:pass@cdn.example/file","ftp://cdn.example/file")){
   requests.clear()
   assertThrows(UpdateFailure::class.java){download(listOf(url))}
   assertEquals(listOf(start),requests)
  }
 }
 @Test fun loop(){
  assertThrows(UpdateFailure::class.java){download(listOf(start))}
  assertEquals(1,requests.size)
 }
 @Test fun redirectLimit(){
  val hops=(1..6).map{"/hop$it"}
  download(hops.take(5))
  requests.clear()
  assertThrows(UpdateFailure::class.java){download(hops)}
  assertEquals(6,requests.size)
 }
 @Test fun redirectedSize(){
  for(size in listOf(2L,4L)){
   requests.clear()
   assertThrows(UpdateFailure::class.java){download(listOf(cdn),size=size)}
   assertEquals(cdn,requests.last())
  }
 }
 @Test fun redirectedHash(){
  assertThrows(UpdateFailure::class.java){download(listOf(cdn),hash="0".repeat(64))}
  assertEquals(cdn,requests.last())
 }
}
