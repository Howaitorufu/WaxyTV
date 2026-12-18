package fr.waxy

import fr.waxy.epg.stamp
import org.junit.Assert.*
import org.junit.Test

class FireTvTimeTest {
 @Test fun xmltvOffsets(){
  for (s in listOf("19700101000000","19700101000000 Z","19700101013000 +01:30",
      "19691231190000 -0500","19700101020000 +02")) assertEquals(s,0L,stamp(s))
 }
 @Test fun invalidDates(){
  assertNull(stamp("19700230000000"))
  assertNull(stamp("19700101000000 XYZ"))
 }
}
