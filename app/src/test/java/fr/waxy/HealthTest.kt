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
 @Test fun missingVideoDespiteAudioProgress(){
  val guard=FirstFrameGuard()
  assertFalse(guard.expired(0,true,true,false))
  assertFalse(guard.expired(9999,true,true,false))
  assertTrue(guard.expired(10000,true,true,false))
  assertFalse(guard.expired(10001,true,true,true))
 }
 @Test fun pauseBufferingAndAudioOnlyDoNotTriggerFallback(){
  val guard=FirstFrameGuard()
  assertFalse(guard.expired(0,true,true,false))
  assertFalse(guard.expired(20000,false,true,false))
  assertFalse(guard.expired(30000,true,true,false))
  assertFalse(guard.expired(50000,true,false,false))
  assertFalse(guard.expired(60000,true,true,true))
 }
 @Test fun diagnosticMetadataIsFiltered(){
  assertEquals("—",safeDecoder("https://example.invalid/path"))
  assertEquals("—",safeMime("video/avc?token=test"))
  assertEquals("OMX.vendor.h264",safeDecoder("OMX.vendor.h264"))
  assertEquals("video/avc",safeMime("video/avc"))
 }
}
