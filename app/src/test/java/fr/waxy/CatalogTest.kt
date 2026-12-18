package fr.waxy

import org.junit.Test
import org.junit.Assert.*
import fr.waxy.xtream.*
import fr.waxy.network.Http
import fr.waxy.domain.*
import com.google.gson.JsonParser

class CatalogTest {
 @Test fun optionalFields(){
  val x=Xtream(Http(5),"p",Access("https://example.invalid"))
  val e=x.parse(JsonParser.parseString("""{"stream_id":1,"rating":"8.2","added":"123","backdrop_path":["poster"],"tv_archive":1,"tv_archive_duration":"3"}""").asJsonObject,LIVE,emptyMap())
  assertEquals(123L,e.added)
  assertEquals(8.2,e.rating,0.01)
  assertEquals("poster",e.backdrop)
  assertEquals(3,e.archive)
 }
}
