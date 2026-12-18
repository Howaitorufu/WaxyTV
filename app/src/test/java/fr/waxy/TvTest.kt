package fr.waxy
import fr.waxy.domain.*
import org.junit.Test
import org.junit.Assert.*
class TvTest {
 @Test fun pastOnly(){
  val c=Entry("p","1","A",LIVE,channel="a",archive=1)
  val s=Show("p","a",10,20,"test","")
  assertTrue(canReplay(c,s,20))
  assertFalse(canReplay(c,s,15))
  assertFalse(canReplay(c.copy(archive=0),s,20))
  assertFalse(canReplay(c,s,86400011))
  assertFalse(canReplay(c.copy(channel="b"),s,20))
 }
 @Test fun crossPagesAndWrap(){
  val ids=(1..201).map{it.toString()}
  assertEquals("81",nextChannel(ids,"80",1,false))
  assertEquals("1",nextChannel(ids,"201",1,false))
  assertEquals("201",nextChannel(ids,"1",1,true))
  assertNull(nextChannel(emptyList(),"1",1,false))
 }
}
