package fr.waxy

import org.junit.Test
import org.junit.Assert.*
import fr.waxy.domain.*
import fr.waxy.network.*
import fr.waxy.xtream.*
import fr.waxy.m3u.*
import fr.waxy.epg.*
import com.google.gson.JsonParser

class ParsersTest {
 @Test fun m3u(){
  val list=mutableListOf<Entry>()
  playlist("""#EXTM3U
#EXTINF:-1 tvg-id="a" group-title="A,B",Nom
one.m3u8""".byteInputStream(),"p","https://example.invalid/list",list::add)
  assertEquals("A,B",list.single().category)
  assertEquals("https://example.invalid/one.m3u8",list.single().url)
 }
 @Test(expected=Problem::class) fun invalid(){playlist("bad".byteInputStream(),"p",""){}}
 @Test fun xml(){
  val shows=mutableListOf<Show>()
  xmltv("""<tv><programme channel="a" start="19700101010000 +0100" stop="19700101020000 +0100"><title>A &amp; B</title></programme></tv>""".byteInputStream(),"p",shows::add)
  assertEquals(0L,shows.single().start)
  assertEquals("A & B",shows.single().title)
 }
 @Test fun xtream(){
  val x=Xtream(Http(5),"p",Access("https://example.invalid","a/b","&"))
  val e=x.parse(JsonParser.parseString("""{"stream_id":7,"category_id":3,"name":"A"}""").asJsonObject,LIVE,mapOf("3" to "Group"))
  assertEquals("Group",e.category)
  assertEquals("3",e.categoryId)
  assertTrue(e.url.endsWith("/a%2Fb/&/7.ts"))
  assertTrue(x.api().contains("password=%26"))
 }
 @Test fun favorite(){val m=Mark("p","x");assertEquals(m,m.toggle().toggle())}
 @Test fun history(){
  val m=Mark("p","x").toggle().played(1,30,50,false)
  assertEquals(30L,m.position)
  assertTrue(m.favorite)
  assertTrue(m.played(2,50,50,true).seen)
 }
}
