package ai.chanakya.astra
import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
object Vault {
 private const val alias="astra_v4"
 @Synchronized private fun key():SecretKey {
  val ks=KeyStore.getInstance("AndroidKeyStore").apply{load(null)}
  (ks.getKey(alias,null) as? SecretKey)?.let{return it}
  return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore").apply{init(KeyGenParameterSpec.Builder(alias,KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT).setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build())}.generateKey()
 }
 fun put(c:Context,name:String,value:String){val cipher=Cipher.getInstance("AES/GCM/NoPadding");cipher.init(Cipher.ENCRYPT_MODE,key());cipher.updateAAD(name.toByteArray());val bytes=cipher.iv+cipher.doFinal(value.toByteArray(Charsets.UTF_8));check(c.getSharedPreferences("vault",0).edit().putString(name,Base64.encodeToString(bytes,Base64.NO_WRAP)).commit())}
 fun get(c:Context,name:String):String? {val raw=c.getSharedPreferences("vault",0).getString(name,null)?:return null;val b=Base64.decode(raw,Base64.NO_WRAP);val cipher=Cipher.getInstance("AES/GCM/NoPadding");cipher.init(Cipher.DECRYPT_MODE,key(),GCMParameterSpec(128,b.copyOfRange(0,12)));cipher.updateAAD(name.toByteArray());return String(cipher.doFinal(b.copyOfRange(12,b.size)),Charsets.UTF_8)}
 fun remove(c:Context,name:String){c.getSharedPreferences("vault",0).edit().remove(name).apply()}
}
