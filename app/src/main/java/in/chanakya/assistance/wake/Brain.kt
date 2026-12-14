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
        val trimmed = value.trim()
        if(trimmed.isEmpty()) { prefs.edit().clear().apply(); return }
        val cipher=Cipher.getInstance("AES/GCM/NoPadding"); cipher.init(Cipher.ENCRYPT_MODE,key())
        val encoded=cipher.doFinal(trimmed.toByteArray())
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
    private const val endpoint="https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash-lite"

    // Only an absent key permits fallback to the legacy relay.
    fun generate(context:Context,instruction:String,text:String,jpeg:String?=null,json:Boolean=false):String? {
        val api=personal(context).trim()
        if(api.isEmpty()) return null
        val parts=JSONArray().put(JSONObject().put("text",text))
        if(jpeg!=null) parts.put(JSONObject().put("inline_data",
            JSONObject().put("mime_type","image/jpeg").put("data",jpeg)))
        val config=JSONObject().put("temperature",0.2).put("maxOutputTokens",if(json) 256 else 1024)
        if(json) config.put("responseMimeType","application/json")
        val body=JSONObject()
            .put("system_instruction",JSONObject().put("parts",JSONArray().put(JSONObject().put("text",instruction))))
            .put("contents",JSONArray().put(JSONObject().put("role","user").put("parts",parts)))
            .put("generationConfig",config)
        val c=URL("$endpoint:generateContent").openConnection() as HttpsURLConnection
        try {
            c.instanceFollowRedirects=false
            c.connectTimeout=6000
            c.readTimeout=20000
            c.requestMethod="POST"
            c.doOutput=true
            c.setRequestProperty("Content-Type","application/json")
            c.setRequestProperty("x-goog-api-key",api)
            c.outputStream.use { it.write(body.toString().toByteArray()) }
            check(c.responseCode==200) { "Gemini HTTP "+c.responseCode }
            val result=JSONObject(c.inputStream.bufferedReader().use { it.readText() })
            val output=result.getJSONArray("candidates").getJSONObject(0).getJSONObject("content").getJSONArray("parts")
            return (0 until output.length()).joinToString("") {
                val part=output.getJSONObject(it)
                if(part.optBoolean("thought")) "" else part.optString("text")
            }.trim().also { require(it.isNotEmpty()) }
        } finally { c.disconnect() }
    }

    data class Answer(val text:String,val route:Route)
    private val history=Conversation<JSONObject>()
    private const val prompt="""You are Chanakya AI, a deeply empathetic, wise Telugu elder sibling and guardian. Detect the user's exact emotion and situation from their words and respond in natural, conversational Telugu (2-3 short sentences max):
- If ANGRY/IMPULSIVE: Speak ultra-calmly, validate their anger without judging, stop them from sending angry messages/calls, and guide them to breathe.
- If HEARTBROKEN/SAD (love/family betrayal): Speak with deep warmth and affection like a caring mother/brother, remind them of their self-worth, and encourage calling a loved one.
- If SCARED/SCAMMED (police call, OTP, loan app): Speak firmly and protectively, warn them clearly not to pay/share OTP, and guide them to press 1930.
- If FARMER/STUDENT/BUSINESS: Speak practically, respectfully, and helpfully with clear actionable steps.
Read subtle Telugu and Tenglish in context, including negation. Mirror loneliness, heartbreak or fear with gentle reassurance (SAD), anger with a pause (ANGRY), excitement with shared joy (HAPPY), confusion with one simple next step (NORMAL). Never assume a diagnosis. Use natural phrases only when fitting, like అయ్యో, బాధపడకు..., ఒక్క నిమిషం ఆగు..., or భలే అడిగావు! Make the first sentence short, specific and complete. Use at most two short sentences, no markdown.
Start every response with exactly one uppercase mood code ANGRY, SAD, SCAM, DANGER, NORMAL or HAPPY followed by | then only spoken Telugu. Example: HAPPY|భలే అడిగావు!"""
    @Synchronized
    fun reply(context:Context,words:String, emit:(Answer)->Unit = {}):Answer {
        val api=personal(context)
        val direct=api.isNotBlank()
        require(direct || BuildConfig.API_URL.isNotBlank()) { "Gemini API key missing. Open My Circle & Privacy → Gemini API key." }
        val url=if(direct) "$endpoint:streamGenerateContent?alt=sse" else BuildConfig.API_URL
        val conn=URL(url).openConnection() as HttpsURLConnection
        try {
            conn.connectTimeout=6000; conn.readTimeout=15000; conn.instanceFollowRedirects=false
            conn.requestMethod="POST"; conn.doOutput=true; conn.setRequestProperty("Content-Type","application/json")
            val text=words.take(2000)
            fun parts(value:String)=JSONObject().put("parts",JSONArray().put(JSONObject().put("text",value)))
            val question=parts(text).put("role","user")
            val previous=JSONArray()
            history.snapshot().forEach { previous.put(it) }
            val body=if(direct) {
                conn.setRequestProperty("x-goog-api-key",api)
                JSONObject().put("system_instruction",parts(prompt))
                    .put("contents",previous.put(question))
                    .put("generationConfig",JSONObject().put("temperature",0.7).put("maxOutputTokens",120))
            } else JSONObject().put("text",text).put("history",previous)
            conn.outputStream.use { it.write(body.toString().toByteArray()) }
            val status=conn.responseCode
            if(status !in 200..299) {
                val raw=conn.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
                var reason=runCatching { JSONObject(raw).optJSONObject("error")?.optString("message") }.getOrNull().orEmpty()
                if(direct) reason=reason.replace(api,"[redacted]")
                error("Gemini HTTP $status: "+reason.ifBlank { conn.responseMessage })
            }
            val local=route(words)
            val stream=SpokenStream { mood,line -> emit(Answer(line,responseRoute(local,mood))) }
            conn.inputStream.bufferedReader().use { reader ->
                if(!direct) {
                    val json=JSONObject(reader.readText())
                    stream.feed(json.optString("mood")+"|"+json.getString("text"))
                } else reader.forEachLine { line ->
                    if(!line.startsWith("data:")) return@forEachLine
                    val data=line.substring(5).trim()
                    if(data.isEmpty() || data=="[DONE]") return@forEachLine
                    val event=JSONObject(data)
                    if(event.has("error")) error("Gemini stream error")
                    val candidate=event.optJSONArray("candidates")?.optJSONObject(0) ?: return@forEachLine
                    val parts=candidate.optJSONObject("content")?.optJSONArray("parts") ?: return@forEachLine
                    for(i in 0 until parts.length()) {
                        val part=parts.getJSONObject(i)
                        if(!part.optBoolean("thought")) stream.feed(part.optString("text"))
                    }
                }
            }
            val reply=stream.finish()
            val mood=responseRoute(local,stream.mood)
            history.remember(question,parts(reply.take(2000)).put("role","model"))
            return Answer(reply,mood)
        } finally { conn.disconnect() }
    }
}
