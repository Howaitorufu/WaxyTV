package fr.waxy

import fr.waxy.data.PlaybackRepository
import fr.waxy.domain.*
import org.junit.Assert.*
import org.junit.Test

class PlaybackTest {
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
