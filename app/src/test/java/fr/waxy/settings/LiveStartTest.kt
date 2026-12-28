package fr.waxy.settings

import org.junit.Assert.*
import org.junit.Test

class LiveStartTest {
 private val groups=listOf("Sport"," fr |  France fHd ","France 4K")
 @Test fun automatic(){
  assertEquals(groups[1],launchCategory(groups,null))
  assertEquals("Sport",launchCategory(groups,null,false))
  assertEquals("Sport",launchCategory(listOf("","Sport"),null))
  assertNull(launchCategory(emptyList(),"Sport"))
  assertNull(launchCategory(listOf(" "),null))
 }
 @Test fun profilesAndReload(){
  val disk=mutableMapOf<String,String?>()
  fun reload()=LiveStart({disk[it]}){key,value->disk[key]=value}
  reload().set("A","France 4K")
  reload().set("B","Sport")
  assertEquals("France 4K",launchCategory(groups,reload().get("A")))
  assertEquals(groups[1],launchCategory(groups.dropLast(1),reload().get("A")))
  reload().set("A",null)
  assertEquals(groups[1],launchCategory(groups,reload().get("A")))
  assertEquals("Sport",launchCategory(groups,reload().get("B")))
 }
}
