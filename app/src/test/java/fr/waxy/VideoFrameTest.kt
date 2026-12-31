package fr.waxy

import fr.waxy.player.videoFrame
import org.junit.Assert.assertEquals
import org.junit.Test

class VideoFrameTest {
 @Test fun centeredFrames(){
  fun check(mode:String,size:String,w:Float,h:Float){
   val frame=videoFrame(1920f,1080f,mode,"$size · Android")
   assertEquals(w,frame.first,.01f)
   assertEquals(h,frame.second,.01f)
  }
  check("Fit","1920 × 1080",1920f,1080f)
  check("Fit","2350 × 1000",1920f,1920f/2.35f)
  check("Fit","2520 × 1080",1920f,1920f*9/21)
  check("Fit","640 × 480",1440f,1080f)
  check("Fill","640 × 480",1920f,1080f)
  check("Zoom","640 × 480",1872f,1404f)
 }
}
