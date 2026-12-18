package fr.waxy

import fr.waxy.presentation.*
import org.junit.Assert.*
import org.junit.Test

class DesignTest {
 @Test fun restore(){
  assertEquals(AppDesign.WaxyPremium,AppDesign.restore(null))
  assertEquals(AppDesign.WaxyPremium,AppDesign.restore("obsolete"))
  AppDesign.values().forEach{assertEquals(it,AppDesign.restore(it.name))}
 }
 @Test fun minimal(){
  val spec=AppDesign.MinimalTV.spec
  assertEquals(0,spec.motion)
  assertEquals(Hero.None,spec.hero)
  assertEquals(1f,spec.zoom,0f)
 }
}
