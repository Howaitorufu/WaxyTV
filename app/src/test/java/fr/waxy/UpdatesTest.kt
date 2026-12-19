package fr.waxy

import fr.waxy.update.*
import org.junit.Assert.*
import org.junit.Test
import java.io.*
import java.util.concurrent.CancellationException

class UpdatesTest {
 @Test fun updateOrderUsesCodeEvenWhenDisplayNameSuggestsOtherwise(){
  val remote=parseRelease(json)
  val reminder=Reminder()
  val local=BuildConfig.VERSION_CODE
  fun offered(release:Release)=reminder.offer(release.versionCode,local,false,true,0L)
  assertTrue(offered(remote.copy(versionName="0.0.1",versionCode=local+1)))
  assertFalse(offered(remote.copy(versionName="99.0.0",versionCode=local)))
  assertFalse(offered(remote.copy(versionName="99.0.0",versionCode=local-1)))
 }
 private val sha="ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad"
 private val json="""{"versionCode":12,"versionName":"0.5.1","minSdk":23,"apkUrl":"https://example.invalid/app.apk","sha256":"$sha","size":3,"releaseNotes":["test"],"mandatory":true}"""
 private val installed=Identity(PACKAGE_ID,11,setOf(sha))
 private val next=installed.copy(code=12)
 private fun digest()=transfer("abc".byteInputStream(),ByteArrayOutputStream(),100,3)
 @Test fun ignore(){
  val r=Reminder().choose(Decision.IGNORE,12,100)
  assertFalse(r.offer(12,11,false,true,101))
  assertTrue(r.offer(13,11,false,true,101))
 }
 @Test fun manualOverridesIgnore(){
  assertTrue(Reminder(12).offer(12,11,true,false,0))
  assertFalse(Reminder().offer(11,11,true,true,0))
 }
 @Test fun postpone(){
  val r=Reminder().choose(Decision.LATER,12,10)
  assertFalse(r.offer(12,11,false,true,11))
  assertTrue(r.offer(12,11,false,true,10+LATER_MS))
  assertTrue(r.offer(13,11,false,true,11))
 }
 @Test fun remoteBack(){
  assertEquals(Reminder().choose(Decision.LATER,12,100),Reminder().choose(Decision.BACK,12,100))
 }
 @Test fun disabled(){assertFalse(Reminder().offer(12,11,false,false,0))}
 @Test fun timeout(){
  try{
   transfer(object:InputStream(){override fun read():Int=throw java.net.SocketTimeoutException()},ByteArrayOutputStream(),100)
   fail()
  }catch(_:java.net.SocketTimeoutException){
   assertEquals("",checkFailure(true))
   assertTrue(checkFailure(false).isNotBlank())
  }
 }
 @Test fun current(){assertFalse(newer(11,11))}
 @Test fun older(){assertFalse(newer(10,11))}
 @Test fun update(){
  val release=parseRelease(json)
  assertTrue(newer(release.versionCode,11))
  assertTrue(release.mandatory)
  assertEquals(listOf("test"),release.releaseNotes)
 }
 @Test fun malformed(){
  for(text in listOf("{}", "{",json+"[]",json.replace(sha,"bad"),json.replace("https:","http:"),
    json.replace(":12",":0"),json.replace(":12",":12.5"),json.replace(":3,",":-1,"),
    json.replace("{","{\"versionCode\":14,"),json.replace("https://","https://user:pass@"))){
   try{parseRelease(text);fail()}catch(_:UpdateFailure){}
  }
 }
 @Test fun shaValid(){verifyHash(sha,digest())}
 @Test(expected=UpdateFailure::class) fun shaInvalid(){verifyHash("0".repeat(64),digest())}
 @Test fun signatureMatches(){verifyIdentity(installed,next,12)}
 @Test(expected=UpdateFailure::class) fun wrongPackage(){verifyIdentity(installed,next.copy(packageName="other"),12)}
 @Test(expected=UpdateFailure::class) fun wrongVersion(){verifyIdentity(installed,next,13)}
 @Test(expected=UpdateFailure::class) fun downgrade(){verifyIdentity(installed,installed.copy(code=9),9)}
 @Test(expected=UpdateFailure::class) fun differentSigner(){verifyIdentity(installed,next.copy(certificates=setOf("0".repeat(64))),12)}
 @Test(expected=UpdateFailure::class) fun unsigned(){verifyIdentity(installed,next.copy(certificates=emptySet()),12)}
 @Test fun cancellation(){
  val out=ByteArrayOutputStream()
  var active=true
  try{
   transfer(ByteArray(100000).inputStream(),out,100000,100000,{active}){active=false}
   fail()
  }catch(_:CancellationException){}
  assertTrue(out.size() in 1..99999)
 }
 @Test(expected=IOException::class) fun networkFailure(){
  transfer(object:InputStream(){override fun read():Int=throw IOException()},ByteArrayOutputStream(),100)
 }
 @Test(expected=UpdateFailure::class) fun truncated(){transfer("ab".byteInputStream(),ByteArrayOutputStream(),100,3)}
 @Test(expected=UpdateFailure::class) fun tooLarge(){transfer("abcd".byteInputStream(),ByteArrayOutputStream(),3)}
 @Test fun progress(){
  val steps=mutableListOf<Int>()
  transfer(ByteArray(80000).inputStream(),ByteArrayOutputStream(),80000,80000){steps.add(it)}
  assertEquals(100,steps.last())
  assertTrue(steps.zipWithNext().all{it.first<it.second})
 }
 @Test fun api23(){for(api in 23..25){assertFalse(perSource(api));assertFalse(modernSignature(api))}}
 @Test fun api26(){for(api in 26..27){assertTrue(perSource(api));assertFalse(modernSignature(api))}}
 @Test fun api28(){for(api in listOf(28,34,36)){assertTrue(perSource(api));assertTrue(modernSignature(api))}}
 @Test fun automatic(){
  assertTrue(due(true,0,100))
  assertFalse(due(false,0,100))
  assertFalse(due(true,100,100+DAY_MS-1))
  assertTrue(due(true,100,100+DAY_MS))
  assertFalse(due(true,100,50))
 }
 @Test fun fingerprintFromBytes(){
  val bytes="abc".toByteArray()
  assertEquals(sha,fingerprint(bytes))
  assertEquals(fingerprint(bytes),fingerprint(bytes.copyOf()))
 }
 @Test(expected=UpdateFailure::class) fun emptyCertificate(){fingerprint(byteArrayOf())}
 @Test(expected=UpdateFailure::class) fun sameCode(){verifyIdentity(installed,installed,11)}
 @Test(expected=UpdateFailure::class) fun missingInstalledSigner(){
  verifyIdentity(installed.copy(certificates=emptySet()),next,12)
 }
 @Test fun requiredFields(){
  for(key in listOf("versionCode","versionName","minSdk","apkUrl","sha256","size")){
   assertThrows(UpdateFailure::class.java){parseRelease(json.replace(key,"absent"))}
  }
 }
 @Test fun sizeBounds(){
  for(size in listOf(0L,MAX_APK+1))assertThrows(UpdateFailure::class.java){parseRelease(json.replace(":3,",":$size,"))}
 }
 @Test fun exactAsset(){
  val url="https://github.com/test/releases/download/v1/Asset.Normalized-23.apk"
  assertEquals(url,parseRelease(json.replace("https://example.invalid/app.apk",url)).apkUrl)
 }
 @Test fun metadata(){
  val release=parseRelease(json)
  verifyMetadata(release,release.versionName,23,23)
  assertThrows(UpdateFailure::class.java){verifyMetadata(release,"other",23,23)}
  assertThrows(UpdateFailure::class.java){verifyMetadata(release,release.versionName,24,23)}
  assertThrows(UpdateFailure::class.java){verifyMetadata(release.copy(minSdk=24),release.versionName,23,23)}
 }
 @Test fun apkStructure(){
  val file=File.createTempFile("update",".apk")
  try{
   val entries=listOf("AndroidManifest.xml","classes.dex")
   for(count in 1..3){
    java.util.zip.ZipOutputStream(file.outputStream()).use{zip->
     for((i,name) in entries.withIndex())if(count and (1 shl i)!=0){
      zip.putNextEntry(java.util.zip.ZipEntry(name))
      zip.write(1)
      zip.closeEntry()
     }
    }
    if(count==3)verifyStructure(file,file.length())
    else assertThrows(UpdateFailure::class.java){verifyStructure(file,file.length())}
    assertThrows(UpdateFailure::class.java){verifyStructure(file,file.length()+1)}
   }
  }finally{file.delete()}
 }
}
