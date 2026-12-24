package fr.waxy

import fr.waxy.player.*
import fr.waxy.xtream.verifyUser
import org.junit.Assert.*
import org.junit.Test

class CompatibilityTest {
 @Test fun upgradeAndReset(){
  val old=mapOf("motor" to "VLC","videoMode" to "Zoom","kidsPinEncrypted" to "opaque")
  assertEquals(Compatibility(),Compatibility.load(old))
  val custom=Compatibility(Decode.SW,Output.TEXTURE,LiveFormat.HLS)
  val saved=old+custom.values()
  assertEquals(custom,Compatibility.load(saved))
  val reset=saved+Compatibility().values()
  assertEquals(Compatibility(),Compatibility.load(reset))
  assertEquals("opaque",reset["kidsPinEncrypted"])
  assertEquals(Compatibility(),Compatibility.load(mapOf("decode" to 3,"output" to "bad","liveFormat" to "")))
 }
 @Test fun codecs(){
  assertTrue(Decode.HW.accepts(true,false))
  assertFalse(Decode.HW.accepts(false,true))
  assertTrue(Decode.SW.accepts(false,true))
  assertFalse(Decode.SW.accepts(true,false))
  assertTrue(Decode.AUTO.accepts(false,false))
 }
 @Test fun hdrAndSurfaceLifetime(){
  assertFalse(Output.AUTO.useTexture(true))
  assertFalse(Output.SURFACE.useTexture(true))
  assertFalse(Output.TEXTURE.useTexture(false))
  assertTrue(Output.TEXTURE.useTexture(true))
  assertFalse(usableSurface(false,true,1,1,true))
  assertFalse(usableSurface(true,true,0,1,true))
  assertTrue(usableSurface(true,true,1,1,true))
  assertFalse(usableSurface(true,true,1,1,false))
 }
 @Test fun switching(){
  val chain=availableEngines(true,true)
  assertEquals(Motor.VLC,chain.fallback(Motor.EXO))
  assertEquals(Motor.ANDROID,chain.fallback(Motor.VLC))
  assertNull(chain.fallback(Motor.ANDROID))
  assertEquals(12345L,resumeAt(false,12345))
  assertEquals(0L,resumeAt(true,12345))
  assertEquals(Motor.ANDROID,Motor.VLC.resolve(false,false))
 }
 @Test fun provider(){
  val allowed=verifyUser("""{"user_info":{"auth":1,"allowed_output_formats":["m3u8","ts","rtmp"]}}""".reader())
  assertEquals(setOf("ts","m3u8"),allowed)
  val ts="https://example.invalid/live/a/b/7.ts"
  val hls=ts.removeSuffix("ts")+"m3u8"
  assertEquals(hls,liveUrl(ts,true,allowed,LiveFormat.HLS))
  assertEquals(hls,liveUrl(ts,true,setOf("m3u8"),LiveFormat.AUTO))
  assertEquals(ts,liveUrl(ts,true,allowed,LiveFormat.TS))
  assertEquals(ts,liveUrl(ts,true,setOf("ts"),LiveFormat.HLS))
  assertEquals(ts,liveUrl(ts,false,allowed,LiveFormat.HLS))
  for(url in listOf(ts+"?x=1",ts.replace("live","movie"),ts.replace("live","series")))
   assertEquals(url,liveUrl(url,true,allowed,LiveFormat.HLS))
 }
}
