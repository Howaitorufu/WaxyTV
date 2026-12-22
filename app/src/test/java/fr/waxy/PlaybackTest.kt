package fr.waxy

import fr.waxy.data.PlaybackRepository
import fr.waxy.domain.*
import fr.waxy.player.*
import fr.waxy.player.Motor.*
import org.junit.Assert.*
import org.junit.Test

class PlaybackTest {
 @Test fun vlcLabel(){assertEquals("VLC / LibVLC",VLC.label)}
 @Test fun platformOnly(){assertEquals(listOf(ANDROID),availableEngines(false,false))}
 @Test fun noVlc(){
  val engines=availableEngines(true,false)
  assertFalse(VLC in engines)
  assertEquals(ANDROID,engines.fallback(EXO))
 }
 @Test fun autoOrder(){
  val engines=availableEngines(true,true)
  assertEquals(EXO,AUTO.resolve(true,true))
  assertEquals(VLC,engines.fallback(EXO))
  assertEquals(ANDROID,engines.fallback(VLC))
 }
 @Test fun noAutomaticWrap(){
  for(exo in listOf(false,true))for(vlc in listOf(false,true)){
   val engines=availableEngines(exo,vlc)
   assertNull(engines.fallback(ANDROID))
   assertEquals(engines,generateSequence(engines.first()){engines.fallback(it)}.take(4).toList())
  }
 }
 @Test fun switchVod(){assertEquals(45678L,resumeAt(false,45678L))}
 @Test fun switchLive(){assertEquals(0L,resumeAt(true,45678L))}

 private val rows=mutableMapOf<Pair<String,String>,Mark>()
 private val repo=PlaybackRepository({p,id->rows[p to id]}){rows[it.profile to it.id]=it}
 private val movie=Entry("p","1","Film",MOVIE)

 @Test fun profilesAreIndependent(){
  repo.change(movie,Mark::toggle)
  repo.change(movie.copy(profile="q")){it.played(42,50,100,false)}
  assertTrue(rows.getValue("p" to "1").favorite)
  assertFalse(rows.getValue("q" to "1").favorite)
  assertEquals(0L,rows.getValue("p" to "1").time)
 }
 @Test fun completeThenReplay(){
  repo.change(movie){it.played(1,100,100,true)}
  repo.change(movie,Mark::toggle)
  assertEquals(0L,rows.values.single().position)
  repo.change(movie){it.played(2,30,100,false)}
  assertEquals(Mark("p","1",true,2,30,100,true),rows.values.single())
 }
 @Test(expected=IllegalArgumentException::class) fun cannotChangeOwner(){
  repo.change(movie){it.copy(profile="q")}
 }
}
