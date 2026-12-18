package fr.waxy

import org.junit.Test
import org.junit.Assert.*
import fr.waxy.xtream.archiveLink
import java.util.TimeZone
class ArchiveTest {
 @Test fun durationAndPath(){
  assertEquals("https://example.invalid/base/timeshift/a%2Fb/c/2/1970-01-01:00-00/5.ts",
   archiveLink("https://example.invalid/base/live/a%2Fb/c/5.ts",0,61000,TimeZone.getTimeZone("UTC")))
 }
}

