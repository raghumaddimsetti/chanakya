package ai.chanakya.astra

import java.security.SecureRandom
import java.util.Base64
import javax.crypto.*
import javax.crypto.spec.*

object Backup7 {
  fun origin(s: String): String {
    val uri = java.net.URI(s.trim())
    require(
        uri.scheme == "https" &&
            uri.host != null &&
            uri.rawUserInfo == null &&
            uri.query == null &&
            uri.fragment == null &&
            uri.path in listOf("", "/"))
    return "https://" + uri.rawAuthority
  }

  fun seal(text: String, password: CharArray): String {
    val prefix = ByteArray(28).also { SecureRandom().nextBytes(it) }
    return Base64.getEncoder()
        .encodeToString(prefix + crypt(prefix, password, text.toByteArray(), Cipher.ENCRYPT_MODE))
  }

  fun open(data: String, password: CharArray): String {
    val bytes = Base64.getDecoder().decode(data)
    require(bytes.size >= 45)
    return String(
        crypt(
            bytes.copyOfRange(0, 28),
            password,
            bytes.copyOfRange(28, bytes.size),
            Cipher.DECRYPT_MODE),
        Charsets.UTF_8)
  }

  private fun crypt(
      prefix: ByteArray,
      password: CharArray,
      input: ByteArray,
      mode: Int
  ): ByteArray {
    require(password.size >= 12)
    val spec = PBEKeySpec(password, prefix.copyOfRange(0, 16), 600000, 256)
    try {
      val key = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec)
      return Cipher.getInstance("AES/GCM/NoPadding").run {
        init(mode, SecretKeySpec(key.encoded, "AES"), GCMParameterSpec(128, prefix, 16, 12))
        updateAAD("astra-backup-v1".toByteArray())
        doFinal(input)
      }
    } finally {
      spec.clearPassword()
      password.fill(' ')
    }
  }
}
