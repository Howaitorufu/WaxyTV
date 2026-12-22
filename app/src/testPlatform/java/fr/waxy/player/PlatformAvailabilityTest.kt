package fr.waxy.player

import org.junit.Assert.*
import org.junit.Test

class PlatformAvailabilityTest {
 @Test fun noVlcDependency(){
  assertFalse(hasVlc)
  assertNull(vlcPlayer())
  assertEquals(listOf(Motor.ANDROID),availableEngines())
  assertEquals(Motor.ANDROID,Motor.VLC.resolve(hasMedia3,hasVlc))
 }
}
