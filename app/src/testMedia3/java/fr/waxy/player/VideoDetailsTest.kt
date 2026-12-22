package fr.waxy.player

import androidx.media3.common.C
import org.junit.Assert.*
import org.junit.Test

class VideoDetailsTest {
 @Test fun motors(){assertEquals(listOf(Motor.EXO,Motor.VLC,Motor.ANDROID),availableEngines())}
 @Test fun sdr(){assertEquals("AVC · SDR",videoDetails("video/avc",null,C.COLOR_TRANSFER_SDR))}
 @Test fun pq(){assertEquals("HEVC · HDR10/PQ",videoDetails(null,"hvc1.2.4",C.COLOR_TRANSFER_ST2084))}
 @Test fun hlg(){assertEquals("HEVC · HLG",videoDetails("video/hevc",null,C.COLOR_TRANSFER_HLG))}
 @Test fun dolby(){assertEquals("Dolby Vision",videoDetails("video/hevc","dvhe.05.06",C.COLOR_TRANSFER_ST2084))}
 @Test fun unknown(){
  assertEquals("HEVC",videoDetails("video/hevc",null,-1))
  assertEquals("",videoDetails(null,null,null))
 }
}
