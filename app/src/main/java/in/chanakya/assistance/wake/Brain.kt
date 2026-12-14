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
    data class Answer(val text:String,val route:Route)
    private val history=ArrayDeque<JSONObject>()
    private const val prompt="""You are Chanakya AI, a deeply empathetic, wise Telugu elder sibling and guardian. Detect the user's exact emotion and situation from their words and respond in natural, conversational Telugu (2-3 short sentences max):
- If ANGRY/IMPULSIVE: Speak ultra-calmly, validate their anger without judging, stop them from sending angry messages/calls, and guide them to breathe.
- If HEARTBROKEN/SAD (love/family betrayal): Speak with deep warmth and affection like a caring mother/brother, remind them of their self-worth, and encourage calling a loved one.
- If SCARED/SCAMMED (police call, OTP, loan app): Speak firmly and protectively, warn them clearly not to pay/share OTP, and guide them to press 1930.
- If FARMER/STUDENT/BUSINESS: Speak practically, respectfully, and helpfully with clear actionable steps."""
    private const val config="""{"responseMimeType": "application/json", "responseSchema": {"type": "OBJECT", "properties": {"mood": {"type": "STRING", "enum": ["ANGRY", "SAD", "SCAM", "DANGER", "NORMAL", "HAPPY"]}, "text": {"type": "STRING", "description": "Only the spoken Telugu reply"}}, "required": ["mood", "text"]}}"""
    @Synchronized
    fun reply(context:Context,words:String):Answer {
        val api=personal(context)
        val direct=api.isNotBlank()
        require(direct || BuildConfig.API_URL.isNotBlank()) { "Gemini API key missing. Open My Circle & Privacy → Gemini API key." }
        val url=if(direct) "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent" else BuildConfig.API_URL
        val conn=URL(url).openConnection() as HttpsURLConnection
        try {
            conn.connectTimeout=6000; conn.readTimeout=15000; conn.instanceFollowRedirects=false
            conn.requestMethod="POST"; conn.doOutput=true; conn.setRequestProperty("Content-Type","application/json")
            val text=words.take(2000)
            fun parts(value:String)=JSONObject().put("parts",JSONArray().put(JSONObject().put("text",value)))
            val question=parts(text).put("role","user")
            val previous=JSONArray()
            history.forEach { previous.put(it) }
            val body=if(direct) {
                conn.setRequestProperty("x-goog-api-key",api)
                JSONObject().put("system_instruction",parts(prompt))
                    .put("contents",previous.put(question))
                    .put("generationConfig",JSONObject(config))
            } else JSONObject().put("text",text).put("history",previous)
            conn.outputStream.use { it.write(body.toString().toByteArray()) }
            val status=conn.responseCode
            if(status !in 200..299) {
                val raw=conn.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
                var reason=runCatching { JSONObject(raw).optJSONObject("error")?.optString("message") }.getOrNull().orEmpty()
                if(direct) reason=reason.replace(api,"[redacted]")
                error("Gemini HTTP $status: "+reason.ifBlank { conn.responseMessage })
            }
            val json=JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
            val parsed=if(!direct) json else {
                val candidate=json.optJSONArray("candidates")?.optJSONObject(0) ?: error("No Gemini candidate")
                val segments=candidate.getJSONObject("content").getJSONArray("parts")
                val raw=(0 until segments.length()).joinToString("") {
                    val part=segments.getJSONObject(it)
                    if(part.optBoolean("thought")) "" else part.optString("text")
                }
                JSONObject(raw)
            }
            val reply=parsed.getString("text").trim().also { require(it.isNotEmpty()) }
            val local=route(words)
            val mood=when {
                local in listOf(Route.CRISIS,Route.SCAM,Route.RECORD,Route.VISION,Route.CROP) -> local
                else -> when(parsed.optString("mood")) {
                    "ANGRY","SAD" -> Route.CALM
                    "SCAM","DANGER" -> Route.SCAM
                    "NORMAL","HAPPY" -> Route.TALK
                    else -> local
                }
            }
            history.addLast(question)
            history.addLast(parts(reply.take(2000)).put("role","model"))
            while(history.size>6) history.removeFirst()
            return Answer(reply,mood)
        } finally { conn.disconnect() }
    }
}
