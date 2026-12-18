package fr.waxy
import fr.waxy.domain.*
import org.junit.Assert.*
import org.junit.Test
class QualityTest {
 private fun card(title:String,category:String="A")=Card(Entry("p",title,title,MOVIE,category),false,0,0,false)
 @Test fun suffixOnly(){
  assertEquals("Avatar",edition("Avatar 4K HDR HEVC").base)
  assertEquals("HD World",edition("HD World").base)
  assertEquals("TF1HD",edition("TF1HD").base)
  assertEquals("Film 2024",edition("Film 2024 1080p").base)
 }
 @Test fun safeGroups(){
  assertEquals(2,editions(listOf(card("A HD"),card("A 4K","B"))).size)
  assertEquals(2,editions(listOf(card("A HD"),card("A HD"))).size)
  assertEquals(1,editions(listOf(card("A"),card("A 4K"),card("A HD"))).size)
 }
 @Test fun bestOrPreferred(){
  val cards=listOf(card("A HD"),card("A 4K"),card("A FHD"))
  assertEquals(cards[1],preferred(cards,"Automatique"))
  assertEquals(cards[0],preferred(cards,"HD"))
  assertEquals(cards[1],preferred(cards,"SD"))
 }
}
