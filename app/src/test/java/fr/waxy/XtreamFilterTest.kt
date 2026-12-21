package fr.waxy

import java.net.ServerSocket
import kotlin.concurrent.thread
import fr.waxy.domain.*
import fr.waxy.network.Http
import fr.waxy.xtream.Xtream
import java.net.InetSocketAddress
import org.junit.Assert.*
import org.junit.Test

class XtreamFilterTest {
 private val calls=mutableListOf<String>()
 private val stats=mutableListOf<String>()
 private val staging=mutableListOf<Entry>()
 private fun sync(reply:(String)->String){
  val server=ServerSocket()
  server.bind(InetSocketAddress("127.0.0.1",0))
  val worker=thread(isDaemon=true){
   while(!server.isClosed){
    val socket=try{server.accept()}catch(e:java.net.SocketException){break}
    socket.use{
     it.soTimeout=3000
     val input=it.getInputStream().bufferedReader()
     val key=input.readLine().substringAfter("action=").substringBefore(" ")
     while(!input.readLine().isNullOrEmpty()){}
     calls+=key
     val body=reply(key).toByteArray()
     val code=if(body.isEmpty())500 else 200
     val out=it.getOutputStream()
     out.write("HTTP/1.1 $code Test\r\nConnection: close\r\nContent-Length: ${body.size}\r\n\r\n".toByteArray())
     out.write(body)
    }
   }
  }
  try {
   Xtream(Http(3),"p",Access("http://127.0.0.1:${server.localPort}"))
    .sync({},{staging+=it},true){stats+=it}
  } finally {server.close();worker.join()}
 }
 private fun row(id:Int,category:String)="""
  {"stream_id":$id,"series_id":$id,"category_id":$category}
 """
 @Test fun onlyAllowedRowsReachStagingPerType(){
  sync {when(it){
   "get_live_categories"->"""[{"category_id":" 1 "}]"""
   "get_vod_categories"->"""[{"category_id":2}]"""
   "get_series_categories"->"""[{"category_id":"special"}]"""
   else->"""[${row(1,"1")},${row(2,"2")},${row(3,"\"special\"")},{"category_id":9}]"""
  }}
  assertEquals(listOf("$LIVE:1","$MOVIE:2","$SERIES:3"),staging.map{it.id})
  assertEquals(3,stats.count{"reçus=4 conservés=1 ignorés=3" in it})
 }
 @Test fun unassignedAndEmptyList(){
  sync {when(it){
   "get_live_categories"->"""[{"category_id":1}]"""
   "get_live_streams"->"""[{"stream_id":1},${row(2,"null")},${row(3,"\"\"")},${row(4,"0")},${row(5,"99")}]"""
   "get_vod_streams"->"[${row(6,"99")}]"
   else->"[]"
  }}
  assertEquals(listOf("$MOVIE:6"),staging.map{it.id})
 }
 private fun rows(vararg ids:String)=ids.mapIndexed{i,id->row(i+1,"\"$id\"")}.joinToString(",","[","]")
 @Test fun strictFallbackForAllTypes(){
  sync {when{
   it.endsWith("_categories")->"""[{"category_id":"1"},{"category_id":"2"}]"""
   else->rows("1","2","3","","0")
  }}
  assertEquals(listOf(LIVE,MOVIE,SERIES).flatMap{listOf("$it:1","$it:2")},staging.map{it.id})
  assertEquals(3,stats.count{"reçus=5 conservés=2 ignorés=3" in it})
 }
 @Test fun explicitZeroEmptyGroupsAndSpecialIds(){
  sync {when(it){
   "get_live_categories"->"""[{"category_id":"0"},{"category_id":"1"},{"category_id":"2"}]"""
   "get_live_streams"->rows("0")
   "get_vod_streams"->rows("999","")
   "get_series_categories"->"""[{"category_id":"special-id"}]"""
   "get_series"->rows("special-id","other-id")
   else->"[]"
  }}
  assertTrue("get_live_streams" in calls)
  assertEquals(listOf("$LIVE:1","$MOVIE:1","$MOVIE:2","$SERIES:1"),staging.map{it.id})
 }
 @Test fun rejectedRowsNeverReachParseOrEmit(){
  sync {when(it){
   "get_live_categories"->"""[{"category_id":""}]"""
   // parse requires stream_id, so parsing the first row would fail.
   "get_live_streams"->"""[{"category_id":""},{"stream_id":2,"category_id":"0"}]"""
   else->"[]"
  }}
  assertTrue(staging.isEmpty())
  assertTrue(stats.any{"reçus=2 conservés=0 ignorés=2" in it})
 }
 private fun filtered(last:String){
  sync {when(it){
   "get_live_categories"->"""[{"category_id":1},{"category_id":0}]"""
   "get_live_streams&category_id=1"->"[${row(1,"1")}]"
   "get_live_streams&category_id=0"->last
   "get_live_streams"->"[${row(3,"1")},${row(4,"9")}]"
   else->"[]"
  }}
 }
 @Test fun supported(){
  filtered("[${row(2,"0")}]")
  assertFalse("get_live_streams" in calls)
  assertEquals(listOf("$LIVE:1","$LIVE:2"),staging.map{it.id})
 }
 private fun fallback(last:String){
  filtered(last)
  assertEquals(2,calls.count{"category_id=" in it})
  assertEquals(1,calls.count{it=="get_live_streams"})
  assertEquals(listOf("$LIVE:3"),staging.map{it.id})
 }
 @Test fun ignoredFilter()=fallback("[${row(2,"0")},${row(3,"1")}]")
 @Test fun httpError()=fallback("")
 @Test fun duplicate()=fallback("[${row(1,"0")}]")
 @Test fun emptyResponse()=fallback("[]")
 @Test fun truncated()=fallback("[")
}
