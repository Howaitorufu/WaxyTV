package fr.waxy

import fr.waxy.presentation.*
import fr.waxy.settings.DesignPreferences
import kotlinx.coroutines.*
import org.junit.Test
import org.junit.Assert.*
import java.io.IOException

class AppearanceTest {
 private class Memory:DesignPreferences {
  var name:String?=null
  var fail=false
  override suspend fun load()=name
  override suspend fun save(id:String){
   if(fail)throw IOException()
   name=id
  }
 }

 @Test fun confirmAndRestart()=runBlocking{
  val preferences=Memory()
  for(choice in AppDesign.values()){
   val controller=Appearance(preferences,this)
   yield()
   assertTrue(controller.ready)
   var closed=false
   controller.confirm(choice){closed=true}
   yield()
   assertTrue(closed)
   assertEquals(choice,controller.saved)
   val restarted=Appearance(preferences,this)
   yield()
   assertEquals(choice,restarted.saved)
  }
 }

 @Test fun writeFailureKeepsOldChoice()=runBlocking{
  val preferences=Memory().apply{name="Cinema";fail=true}
  val controller=Appearance(preferences,this)
  yield()
  controller.confirm(AppDesign.MinimalTV){fail("Dialog must remain open")}
  yield()
  assertTrue(controller.error)
  assertFalse(controller.saving)
  assertEquals(AppDesign.Cinema,controller.saved)
 }
}
