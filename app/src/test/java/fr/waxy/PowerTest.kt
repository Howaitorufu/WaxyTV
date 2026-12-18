package fr.waxy
import fr.waxy.presentation.*
import org.junit.Test
import org.junit.Assert.*
class PowerTest {
 @Test fun minimalAlwaysEconomical(){
  assertTrue(economical(AppDesign.MinimalTV,false))
  assertFalse(economical(AppDesign.Cinema,false))
  for(choice in AppDesign.values()){
   assertEquals(0,displaySpec(choice,true).motion)
   assertEquals(1f,displaySpec(choice,true).zoom)
  }
 }
}
