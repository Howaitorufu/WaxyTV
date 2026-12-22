package fr.waxy

import fr.waxy.player.*
import fr.waxy.settings.validatedVideoMode
import org.junit.Assert.*
import org.junit.Test

class PlayerLabelsTest {
 @Test fun compactNames(){
  assertEquals(listOf("Auto","Media3","VLC","Android"),Motor.values().map{it.compact})
 }
 @Test fun displayFormats(){
  assertEquals("Ajuster",formats["Fit"])
  assertEquals("Remplir",formats["Fill"])
  assertEquals(listOf("Fit","Fill","Zoom","16:9","4:3"),formats.keys.toList())
 }
 @Test fun videoModeDefaultsAndValidates(){
  assertEquals("Fill",validatedVideoMode(null))
  assertEquals("Fill",validatedVideoMode(""))
  for(mode in listOf("Fill","Fit","Zoom","16:9","4:3"))assertEquals(mode,validatedVideoMode(mode))
  assertEquals("Fill",validatedVideoMode("broken"))
 }
 @Test fun languageNames(){
  assertEquals("Français (Canada)",languageLabel("French (Canadian) - [French]"))
  assertEquals("Français",languageLabel("fre"))
  assertEquals("Anglais",languageLabel("English"))
  assertEquals("Espagnol",languageLabel("Spanish"))
 }
 @Test fun unknownAndDescriptiveLabelsStayIntact(){
  for(label in listOf("French 5.1 AD","Original commentary","Track 2"))assertEquals(label,languageLabel(label))
 }
 @Test fun menuKeepsRealTrackAndSelection(){
  var chosen=-1
  val raw=listOf("fr","French","   ","Français · 2").mapIndexed{i,name->
   TrackChoice(TrackKind.Audio,name,i==1){chosen=i}
  }+TrackChoice(TrackKind.Subtitle,"Aucun",true){}
  val audio=raw.forMenu(TrackKind.Audio)
  assertEquals(4,audio.map{it.label}.toSet().size)
  assertTrue(audio.none{it.label.isBlank()})
  audio.single{it.selected}.select()
  assertEquals(1,chosen)
 }
 @Test fun badgesNeverGuess(){
  assertEquals(listOf("HEVC","HDR10/PQ","3840 × 2160"),badges("3840 × 2160 · Media3 · HEVC · HDR10/PQ"))
  assertTrue(badges("— · VLC / LibVLC · HDR : inconnu").isEmpty())
  assertTrue(badges("0 × 0 · Android").isEmpty())
 }
 @Test fun timecodes(){
  assertEquals("01:14:32",stamp(4472000))
  assertEquals("00:00:00",stamp(-1))
 }
}
