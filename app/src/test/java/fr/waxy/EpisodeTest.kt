package fr.waxy
import fr.waxy.domain.*
import fr.waxy.player.canAdvance
import org.junit.Assert.*
import org.junit.Test
class EpisodeTest {
 @Test fun onlyAdvanceWithinSeries(){
  val c=Card(Entry("p","ep:1","1",EP,parent="s",number=10001),false,0,0,false)
  val next=c.copy(item=c.item.copy(id="ep:2",number=20001))
  assertTrue(canAdvance(c,next,true))
  assertFalse(canAdvance(c,null,true))
  assertFalse(canAdvance(c,next,false))
  assertFalse(canAdvance(c,next.copy(item=next.item.copy(parent="other")),true))
  assertFalse(canAdvance(next,c,true))
 }
}
