package fr.waxy.data

import android.security.keystore.*
import android.util.Base64
import java.security.KeyStore
import javax.crypto.*
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec
import java.security.SecureRandom
import android.content.Context

class Vault(private val context:Context) {
 private val wrappingKey by lazy {
  val store=KeyStore.getInstance("AndroidKeyStore").apply {load(null)}
  (store.getKey("waxy",null) as? SecretKey) ?: KeyGenerator.getInstance("AES","AndroidKeyStore").run {
   init(KeyGenParameterSpec.Builder("waxy",KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
    .setBlockModes("GCM").setEncryptionPaddings("NoPadding").build())
   generateKey()
  }
 }
 private fun cipher()=Cipher.getInstance("AES/GCM/NoPadding")
 // One Keystore operation per process, not per channel or poster.
 private val key by lazy {
  val prefs=context.getSharedPreferences("vault",Context.MODE_PRIVATE)
  val wrapped=prefs.getString("wrapped",null)
  val bytes=if(wrapped!=null)decrypt(wrapped,wrappingKey) else {
   val fresh=ByteArray(32).also{SecureRandom().nextBytes(it)}
   check(prefs.edit().putString("wrapped",encrypt(fresh,wrappingKey)).commit())
   fresh
  }
  SecretKeySpec(bytes,"AES")
 }
 fun seal(value:String):String {
  if(value.isEmpty()) return ""
  return encrypt(value.toByteArray(),key)
 }
 private fun encrypt(value:ByteArray,key:SecretKey):String {
  val c=cipher().apply {init(Cipher.ENCRYPT_MODE,key)}
  return Base64.encodeToString(c.iv+c.doFinal(value),Base64.NO_WRAP)
 }
 fun open(value:String):String {
  if(value.isEmpty()) return ""
  return String(decrypt(value,key),Charsets.UTF_8)
 }
 private fun decrypt(value:String,key:SecretKey):ByteArray {
  val bytes=Base64.decode(value,Base64.NO_WRAP)
  val c=cipher().apply{init(Cipher.DECRYPT_MODE,key,GCMParameterSpec(128,bytes,0,12))}
  return c.doFinal(bytes,12,bytes.size-12)
 }
}
