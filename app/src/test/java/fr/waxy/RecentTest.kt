package fr.waxy

import fr.waxy.domain.*
import org.junit.Assert.*
import org.junit.Test

class RecentTest {
 private val ep=Entry("p","e","Episode",EP,"Saison 3",number=30005)
 @Test fun label(){
  assertEquals("S3 · E5",ep.episodeLabel())
  assertEquals("01:05 / 1:15:00",Card(ep,false,65000,4500000,false).playbackLabel())
 }
 @Test fun replayAfterCompletion(){
  assertEquals("✓ Terminé",Card(ep,false,0,5000,true).playbackLabel())
  assertEquals("00:02 / 00:05",Card(ep,false,2000,5000,true).playbackLabel())
 }
}
