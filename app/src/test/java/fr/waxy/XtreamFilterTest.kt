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
   "get_live_categories"->"""[{"category_id":" 1 ","category_name":"France"}]"""
   "get_vod_categories"->"""[{"category_id":2,"category_name":"Sports"}]"""
   "get_series_categories"->"""[{"category_id":"special","category_name":"Special"}]"""
   else->"""[${row(1,"1")},${row(2,"2")},${row(3,"\"special\"")},{"category_id":9}]"""
  }}
  assertEquals(listOf("$LIVE:1","$MOVIE:2","$SERIES:3"),staging.map{it.id})
  assertEquals(3,stats.count{"reçus=4 conservés=1 ignorés=3" in it})
 }
 @Test fun unassignedAndEmptyList(){
  sync {when(it){
   "get_live_categories"->"""[{"category_id":1,"category_name":"France"}]"""
   "get_live_streams"->"""[{"stream_id":1},${row(2,"null")},${row(3,"\"\"")},${row(4,"0")},${row(5,"99")}]"""
   "get_vod_streams"->"[${row(6,"99")}]"
   else->"[]"
  }}
  assertEquals(listOf("$MOVIE:6"),staging.map{it.id})
 }
 private fun rows(vararg ids:String)=ids.mapIndexed{i,id->row(i+1,"\"$id\"")}.joinToString(",","[","]")
 @Test fun strictFallbackForAllTypes(){
  sync {when{
   it.endsWith("_categories")->"""[{"category_id":"1","category_name":"France"},{"category_id":"2","category_name":"Sports"}]"""
   else->rows("1","2","3","","0")
  }}
  assertEquals(listOf(LIVE,MOVIE,SERIES).flatMap{listOf("$it:1","$it:2")},staging.map{it.id})
  assertEquals(3,stats.count{"reçus=5 conservés=2 ignorés=3" in it})
 }
 @Test fun explicitZeroEmptyGroupsAndSpecialIds(){
  sync {when(it){
   "get_live_categories"->"""[{"category_id":"0","category_name":"Non classé"},{"category_id":"1","category_name":"France"},{"category_id":"2","category_name":"Sports"}]"""
   "get_live_streams"->rows("0")
   "get_vod_streams"->rows("999","","0")
   "get_series_categories"->"""[{"category_id":"special-id","category_name":"Special"}]"""
   "get_series"->rows("special-id","other-id")
   else->"[]"
  }}
  assertTrue("get_live_streams" in calls)
  assertEquals(listOf("$LIVE:1","$MOVIE:1","$MOVIE:2","$MOVIE:3","$SERIES:1"),staging.map{it.id})
 }
 @Test fun rejectedRowsNeverReachParseOrEmit(){
  sync {when(it){
   "get_live_categories"->"""[{"category_id":"","category_name":"Invalid"}]"""
   // parse requires stream_id, so parsing the first row would fail.
   "get_live_streams"->"""[{"category_id":""},{"stream_id":2,"category_id":"0"}]"""
   else->"[]"
  }}
  assertTrue(staging.isEmpty())
  assertTrue(stats.any{"reçus=2 conservés=0 ignorés=2" in it})
 }
 @Test fun blankNamesAreRejectedBeforeParseAndEmit(){
  sync {when(it){
   "get_live_categories"->"""[{"category_id":"1","category_name":"France"},{"category_id":"99","category_name":""}]"""
   "get_vod_categories"->"""[{"category_id":"1","category_name":"France"},{"category_id":"99","category_name":"     "}]"""
   "get_series_categories"->"""[{"category_id":"0","category_name":""},{"category_id":"1","category_name":"France"}]"""
   "get_series"->rows("0","1")
   // The missing stream_id would make parse fail.
   else->"""[{"category_id":"99"},{"stream_id":1,"category_id":"99"},{"stream_id":2,"category_id":"1"}]"""
  }}
  assertEquals(listOf("$LIVE:2","$MOVIE:2","$SERIES:2"),staging.map{it.id})
  assertEquals(3,stats.count{"categoriesRaw=2 categoriesAuthorized=1" in it})
 }
 @Test fun allBlankNamesDoNotEnableCompatibility(){
  sync {when{
   it.endsWith("_categories")->"""[{"category_id":"1","category_name":""},{"category_id":"2","category_name":""}]"""
   else->rows("1","2","999","","0")
  }}
  assertTrue(staging.isEmpty())
  assertEquals(3,stats.count{"reçus=5 conservés=0 ignorés=5" in it})
 }
 private val arabic="###### ARABIC ######"
 private val uk="###### UK ######"
 private val categories="""[{"category_id":"2243","category_name":"Sports"},{"category_id":"100","category_name":"France"}]"""
 private fun live(vararg titles:String,groups:String=categories){
  val body=titles.mapIndexed{i,title->
   val id=title.substringBefore(':',"2243")
   val name=title.substringAfter(':')
   """{"stream_id":$i,"category_id":"$id","name":"$name"}"""
  }.joinToString(",","[","]")
  sync {when(it){
   "get_live_categories"->groups
   "get_live_streams"->body
   else->"[]"
  }}
 }
 private fun kept(vararg titles:String)=assertEquals(titles.toList(),staging.map{it.title})

 @Test fun arabicBlock(){
  live(arabic,"AR| BEIN SPORT","AR| BEIN NEWS",uk,"UK| SKY SPORT NEWS")
  kept("UK| SKY SPORT NEWS")
  assertTrue(stats.any{"reçus=5 conservés=1 ignorés=4 pseudoSeparateurs=2 pseudoArabicIgnores=2" in it})
 }
 @Test fun wholeBlockRegardlessOfPrefix(){
  live(arabic,"AR| TEST","CHAINE SANS PREFIXE",uk,"UK| TEST")
  kept("UK| TEST")
 }
 @Test fun prefixOutsideBlock(){
  live(uk,"AR| TEST HORS BLOC","UK| TEST")
  kept("AR| TEST HORS BLOC","UK| TEST")
 }
 @Test fun interleavedCategories(){
  live(arabic,"100:###### FRANCE ######","AR| BEIN SPORT","100:FR| TF1")
  kept("FR| TF1")
 }
 @Test fun resumeAtNextSection(){
  live(arabic,"AR| TEST",uk,"UK| TEST")
  kept("UK| TEST")
 }
 @Test fun noMarkersImported(){
  live("### UK ###","###### FRANCE ######","###SPORT###")
  kept()
 }
 @Test fun strictMarkersAndExactSection(){
  live("## ARABIC ##","ARABIC SPORTS","ARABIC ######","### ARABIC SPORTS ###","Channel")
  kept("## ARABIC ##","ARABIC SPORTS","ARABIC ######","Channel")
 }
 @Test fun normalizedSections(){
  live(arabic,"A",uk,"###### arabic ######","B",uk,"  ######   Arabic   ######  ","C")
  kept()
 }
 @Test fun noMarkers(){
  live("AR| TEST","100:TF1","Sports")
  kept("AR| TEST","TF1","Sports")
 }
 @Test fun whitelistBeforeMarkers(){
  live("99:Unknown","99:$arabic","99:Hidden","Allowed")
  kept("Allowed")
  assertTrue(stats.any{"pseudoSeparateurs=0 pseudoArabicIgnores=0" in it})
 }
 @Test fun missingStreamIdsNeverParsedOrEmitted(){
  sync {when(it){
   "get_live_categories"->categories
   "get_live_streams"->"""[{"category_id":2243,"name":"$arabic"},{"category_id":2243,"name":"Hidden"},{"category_id":2243,"name":"$uk"}]"""
   else->"[]"
  }}
  kept()
  assertTrue(stats.any{"pseudoSeparateurs=2 pseudoArabicIgnores=1" in it})
 }
 @Test fun eligibleLiveStillUsesGlobalOrder(){
  live(arabic,"Hidden",uk,"Visible",groups="""[{"category_id":2243,"category_name":"Sports"},{"category_id":0,"category_name":"Other"}]""")
  assertEquals(listOf("get_live_streams"),calls.filter{it.startsWith("get_live_streams")})
  kept("Visible")
 }
 @Test fun compatibilityStillHonorsLiveMarkers(){
  live(arabic,"Hidden","100:Visible",groups="[]")
  kept("Visible")
 }
 @Test fun vodAndSeriesIgnoreSectionSyntax(){
  sync {when(it){
   "get_vod_streams","get_series"->"""[{"stream_id":1,"series_id":1,"name":"$arabic"},{"stream_id":2,"series_id":2,"name":"AR| TEST"}]"""
   else->"[]"
  }}
  kept(arabic,"AR| TEST",arabic,"AR| TEST")
 }
 @Test fun filteredRequestsOnlyNamedCategories(){
  sync {when(it){
   "get_vod_categories"->"""[{"category_id":"0","category_name":"Non classé"},{"category_id":"1","category_name":" France "},{"category_id":"99","category_name":""}]"""
   "get_vod_streams&category_id=1"->"[${row(1,"1")}]"
   "get_vod_streams&category_id=0"->"[${row(2,"0")}]"
   "get_vod_streams&category_id=99"->"[${row(3,"99")}]"
   else->"[]"
  }}
  assertEquals(listOf("get_vod_streams&category_id=1","get_vod_streams&category_id=0"),calls.filter{it.startsWith("get_vod_streams")})
  assertEquals(listOf("France","Non classé"),staging.map{it.category})
 }
 private fun filtered(last:String){
  sync {when(it){
   "get_vod_categories"->"""[{"category_id":1,"category_name":"France"},{"category_id":0,"category_name":"Non classé"}]"""
   "get_vod_streams&category_id=1"->"[${row(1,"1")}]"
   "get_vod_streams&category_id=0"->last
   "get_vod_streams"->"[${row(3,"1")},${row(4,"9")}]"
   else->"[]"
  }}
 }
 @Test fun supported(){
  filtered("[${row(2,"0")}]")
  assertFalse("get_vod_streams" in calls)
  assertEquals(listOf("$MOVIE:1","$MOVIE:2"),staging.map{it.id})
 }
 private fun fallback(last:String){
  filtered(last)
  assertEquals(2,calls.count{"category_id=" in it})
  assertEquals(1,calls.count{it=="get_vod_streams"})
  assertEquals(listOf("$MOVIE:3"),staging.map{it.id})
 }
 @Test fun ignoredFilter()=fallback("[${row(2,"0")},${row(3,"1")}]")
 @Test fun httpError()=fallback("")
 @Test fun duplicate()=fallback("[${row(1,"0")}]")
 @Test fun emptyResponse()=fallback("[]")
 @Test fun truncated()=fallback("[")
}
