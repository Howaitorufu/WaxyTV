package fr.waxy

import fr.waxy.domain.*
import org.junit.Assert.*
import org.junit.Test

class ProfileEditTest {
 private val source=Access("https://example.invalid","user","pass")
 private val profile=Profile("id","Avant","Xtream","sealed",123L)
 @Test fun renameKeepsCacheAndIdentity(){
  assertEquals(profile.copy(name="Après"),profile.revise("Après","Xtream",source,source){error("unexpected encryption")})
 }
 @Test fun newSourceKeepsIdentityAndReplacesSecret(){
  val next=Access("content://example/list")
  val result=profile.revise("Liste","Fichier",source,next){assertEquals(next,it);"new"}
  assertEquals(Profile("id","Liste","Fichier","new",0L),result)
 }
 @Test fun guideOrPasswordRequiresRefresh(){
  for(next in listOf(source.copy(guide="https://example.invalid/guide"),source.copy(password="changed"))){
   assertEquals("new",profile.revise("Avant","Xtream",source,next){"new"}.secret)
  }
 }
 @Test(expected=IllegalArgumentException::class) fun rejectBlankName(){
  profile.revise(" ","Xtream",source,source){"new"}
 }
}
