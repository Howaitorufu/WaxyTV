package fr.waxy
import fr.waxy.xtream.*
import fr.waxy.domain.Access
import fr.waxy.network.Problem
import org.junit.Test
import org.junit.Assert.*
class AuthTest {
 @Test fun failedChecksNeverPersist(){
  for(raw in listOf("bad","{}","""{"user_info":{"auth":0}}""","""{"user_info":{"auth":1,"status":"Expired"}}""")){
   var saved=false
   try {validateBeforeSave({verifyUser(raw.reader())}){saved=true};fail()}catch(_:Problem){}
   assertFalse(saved)
  }
 }
 @Test fun validAccount(){
  var saved=false
  validateBeforeSave({verifyUser("""{"user_info":{"auth":"1"}}""".reader())}){saved=true}
  assertTrue(saved)
 }
 @Test(expected=Problem::class) fun invalidUrl(){validateSource("p","Xtream",Access("bad","u","p"))}
}
