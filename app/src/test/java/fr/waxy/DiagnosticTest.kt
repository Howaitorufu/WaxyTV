package fr.waxy

import org.junit.Test
import org.junit.Assert.*

class DiagnosticTest {
 @Test fun hidesMessagesEvenInNestedCauses(){
  val root=IllegalStateException("private-password").apply {
   stackTrace=arrayOf(StackTraceElement("fr.waxy.Video","play","secret-source",27))
  }
  val report=diagnostic(RuntimeException("https://example.invalid",root))
  assertTrue(report.contains("IllegalStateException"))
  assertTrue(report.contains("Video.play (27)"))
  assertFalse(report.contains("secret-source"))
  assertFalse(report.contains("private-password"))
  assertFalse(report.contains("example.invalid"))
 }
}
