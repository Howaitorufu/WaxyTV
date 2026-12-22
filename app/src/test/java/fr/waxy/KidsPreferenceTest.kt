package fr.waxy

import fr.waxy.settings.KidsModePreference
import fr.waxy.settings.KidsModeStorage
import org.junit.Assert.*
import org.junit.Test

class KidsPreferenceTest {
 private class MemoryStorage(var value:Boolean?=null):KidsModeStorage{
  override fun read(defaultValue:Boolean)=value ?: defaultValue
  override fun write(enabled:Boolean){value=enabled}
 }
 @Test fun kidsModeIsOffByDefaultAndSurvivesReload(){
  val storage=MemoryStorage()
  val first=KidsModePreference(storage)
  assertFalse(first.load())
  first.save(true)
  assertTrue(KidsModePreference(storage).load())
  KidsModePreference(storage).save(false)
  assertFalse(KidsModePreference(storage).load())
 }
}
