package `in`.chanakya.assistance.wake

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import `in`.chanakya.assistance.BuildConfig
import org.json.JSONArray
import org.json.JSONObject
import java.net.URL
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.net.ssl.HttpsURLConnection

object Brain {
    private const val alias="chanakya.personal.gemini"
    private fun key():SecretKey {
        val ks=KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(alias,null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance("AES","AndroidKeyStore").apply {
            init(KeyGenParameterSpec.Builder(alias,KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build())
        }.generateKey()
    }
    fun save(c:Context,value:String) {
        val prefs=c.getSharedPreferences("personal_ai",0)
        if(value.isBlank()) { prefs.edit().clear().apply(); return }
        require(value.trim().matches(Regex("[A-Za-z0-9_-]{20,180}"))) { "Check the API key format." }
        val cipher=Cipher.getInstance("AES/GCM/NoPadding"); cipher.init(Cipher.ENCRYPT_MODE,key())
        val encoded=cipher.doFinal(value.trim().toByteArray())
        prefs.edit().putString("data",Base64.encodeToString(encoded,Base64.NO_WRAP))
            .putString("iv",Base64.encodeToString(cipher.iv,Base64.NO_WRAP)).apply()
    }
    private fun personal(c:Context):String {
        val prefs=c.getSharedPreferences("personal_ai",0)
        val data=prefs.getString("data",null) ?: return BuildConfig.GEMINI_API_KEY
        val cipher=Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE,key(),GCMParameterSpec(128,Base64.decode(prefs.getString("iv",""),0)))
        return String(cipher.doFinal(Base64.decode(data,0)))
    }
    fun reply(context:Context,words:String):String {
        val api=personal(context)
        val direct=api.isNotBlank()
        require(direct || BuildConfig.API_URL.isNotBlank()) { "Gemini API key missing. Open My Circle & Privacy → Gemini API key." }
        val url=if(direct) "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent" else BuildConfig.API_URL
        val conn=URL(url).openConnection() as HttpsURLConnection
        try {
            conn.connectTimeout=6000; conn.readTimeout=15000; conn.instanceFollowRedirects=false
            conn.requestMethod="POST"; conn.doOutput=true; conn.setRequestProperty("Content-Type","application/json")
            val text=words.take(2000)
            val body=if(direct) {
                conn.setRequestProperty("x-goog-api-key",api)
                fun parts(value:String)=JSONObject().put("parts",JSONArray().put(JSONObject().put("text",value)))
                JSONObject().put("system_instruction",parts("You are Chanakya AI, a wise, deeply empathetic Telugu elder sibling and guardian. Speak in warm, simple, natural Telugu (Tenglish friendly). Never lecture or judge. When the user is angry, hurt (love/family betrayal), or panicked, calm them down in 2-3 short sentences, validate their pain, stop impulsive actions, and gently guide them back to loved ones."))
                    .put("contents",JSONArray().put(parts(text).put("role","user")))
            } else JSONObject().put("text",text)
            conn.outputStream.use { it.write(body.toString().toByteArray()) }
            val status=conn.responseCode
            if(status !in 200..299) {
                val raw=conn.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
                var reason=runCatching { JSONObject(raw).optJSONObject("error")?.optString("message") }.getOrNull().orEmpty()
                if(direct) reason=reason.replace(api,"[redacted]")
                error("Gemini HTTP $status: "+reason.ifBlank { conn.responseMessage })
            }
            val json=JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
            if(!direct) return json.getString("text").also { require(it.isNotBlank()) }
            val candidate=json.optJSONArray("candidates")?.optJSONObject(0) ?: error("Gemini returned no candidate: "+json.optJSONObject("promptFeedback")?.optString("blockReason","unspecified"))
            val parts=candidate.optJSONObject("content")?.optJSONArray("parts")
            return (0 until (parts?.length() ?: 0)).joinToString("") { parts!!.getJSONObject(it).let { part -> if(part.optBoolean("thought")) "" else part.optString("text") } }
                .trim().ifEmpty { error("Gemini returned no spoken text: "+candidate.optString("finishReason")) }
        } finally { conn.disconnect() }
    }
}
