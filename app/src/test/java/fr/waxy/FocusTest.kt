package fr.waxy
import fr.waxy.presentation.restoreTarget
import org.junit.Test
import org.junit.Assert.*
class FocusTest {
 @Test fun onlySavedKeyboardTarget(){
  assertTrue(restoreTarget("film42","film42",true))
  assertFalse(restoreTarget("film42","film1",true))
  assertFalse(restoreTarget("film42","film42",false))
  assertFalse(restoreTarget(null,"film42",true))
 }
}
