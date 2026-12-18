package fr.waxy
import fr.waxy.player.Motor
import org.junit.Test
import org.junit.Assert.*
class MotorTest {
 @Test fun autoUsesAvailablePlayer(){
  assertEquals(Motor.EXO,Motor.AUTO.resolve(true))
  assertEquals(Motor.ANDROID,Motor.AUTO.resolve(false))
  assertEquals(Motor.ANDROID,Motor.EXO.resolve(false))
  assertEquals(Motor.ANDROID,Motor.ANDROID.resolve(true))
 }
}
