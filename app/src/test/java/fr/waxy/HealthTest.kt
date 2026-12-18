package fr.waxy
import fr.waxy.player.*
import org.junit.Test
import org.junit.Assert.*
class HealthTest {
 @Test fun noCredentials(){
  assertEquals("HLS",redactUrl("https://secret:secret@host/live/secret/secret/1.m3u8?username=secret&password=secret"))
  assertEquals("Autre",redactUrl("https://example.invalid/secret?token=secret"))
 }
 @Test fun liveFramesKeepFrozenClockAlive(){
  val w=Watchdog(0,10000)
  assertNull(w.check(1000,true,false,0,1))
  assertNull(w.check(16000,true,false,0,150))
  assertEquals("STALLED",w.check(32000,true,false,0,150))
 }
 @Test fun boundedRetries(){
  assertEquals(listOf(1500L,3000L,5000L,null),(0..3).map(::retryDelay))
 }
 @Test fun detectsStallButNotPause(){
  val w=Watchdog(0,5000)
  assertEquals("START_TIMEOUT",w.check(5000,false,false,0))
  assertNull(w.check(6000,true,false,10))
  assertNull(w.check(30000,true,true,10))
  assertNull(w.check(30500,true,false,10))
  assertEquals("STALLED",w.check(43000,true,false,10))
 }
}
