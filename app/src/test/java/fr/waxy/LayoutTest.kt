package fr.waxy

import fr.waxy.presentation.*
import org.junit.Test
import org.junit.Assert.*

class LayoutTest {
 @Test fun profilesDifferInLayout(){
  val specs=AppDesign.values().map{it.spec}
  assertEquals(4,specs.map{it.hero}.distinct().size)
  assertEquals(4,specs.map{it.navigation}.distinct().size)
  assertTrue(AppDesign.ZenStyle.spec.gap>AppDesign.WaxyPremium.spec.gap)
  assertTrue(AppDesign.Cinema.spec.poster>AppDesign.WaxyPremium.spec.poster)
 }
}
