package fr.waxy

import fr.waxy.player.*
import org.junit.Assert.*
import org.junit.Test

class FrenchAudioTest {
 @Test fun recognizesProviderTags(){
  for(code in listOf("fra","fre","FR","fr_CA","fr-FR","Français","French","VF")){
   assertEquals(5,preferredFrench(listOf(AudioOption(1,"en"),AudioOption(5,code)),1))
  }
 }
 @Test fun noFrenchKeepsDefault(){
  assertNull(preferredFrench(listOf(AudioOption(0,"en"),AudioOption(1,"und","VOSTFR")),0))
 }
 @Test fun fallbackLabel(){
  assertEquals(7,preferredFrench(listOf(AudioOption(7,"und","French 5.1")),0))
 }
 @Test fun standardBeforeDescription(){
  assertEquals(4,preferredFrench(listOf(AudioOption(1,"fr-FR","Audiodescription"),AudioOption(4,"fr")),1))
 }
 @Test fun preferFranceWhenAvailable(){
  assertEquals(2,preferredFrench(listOf(AudioOption(1,"fr-CA"),AudioOption(2,"fr-FR")),1))
 }
 @Test fun keepEquivalentTrack(){
  assertEquals(2,preferredFrench(listOf(AudioOption(1,"fr"),AudioOption(2,"fra")),2))
 }
}
