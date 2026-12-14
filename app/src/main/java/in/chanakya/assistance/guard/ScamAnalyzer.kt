package `in`.chanakya.assistance.guard

import android.content.ContentResolver
import android.graphics.*
import android.net.Uri
import android.util.Base64
import `in`.chanakya.assistance.BuildConfig
import java.io.ByteArrayOutputStream
import java.net.URL
import javax.net.ssl.HttpsURLConnection
import org.json.JSONObject

data class Verdict(val level:String, val detail:String)
object ScamAnalyzer {
    private val redPatterns = listOf(
        Regex("""(?:digital arrest|డిజిటల్ అరెస్ట్).{0,100}(?:transfer|deposit|pay now|డబ్బు పంప)"""),
        Regex("""(?:lottery|లాటరీ).{0,100}(?:processing fee|claim fee|advance fee|ముందస్తు ఫీజు)"""),
        Regex("""(?:send me|tell me|share with me|నాకు చెప్పండి|నాకు పంపండి)\s+(?:your |the |మీ )?(?:otp|ఓటీపీ)""")
    )
    private fun jpeg(resolver:ContentResolver,uri:Uri):String {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it,null,bounds) }
        require(bounds.outWidth > 0 && bounds.outHeight > 0)
        var sample = 1
        while (maxOf(bounds.outWidth,bounds.outHeight) / sample > 1600) sample *= 2
        val bitmap = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it,null,BitmapFactory.Options().apply { inSampleSize = sample }) }
            ?: error("Image unreadable")
        try {
            val output = ByteArrayOutputStream()
            require(bitmap.compress(Bitmap.CompressFormat.JPEG,80,output) && output.size() <= 1700000)
            return Base64.encodeToString(output.toByteArray(),Base64.NO_WRAP)
        } finally { bitmap.recycle() }
    }
    fun analyze(resolver: ContentResolver, kind:String, text:String, image:Uri?): Verdict {
        val localRed = image == null && redPatterns.any { it.containsMatchIn(text.lowercase().replace('\n',' ')) }
        val fallback = Verdict(if (localRed) "RED" else "YELLOW","Local check only • Gemini unavailable")
        if (BuildConfig.API_URL.isBlank()) return fallback
        return runCatching {
            val body = JSONObject().put("kind",kind)
            if (image != null) body.put("image",jpeg(resolver,image)) else body.put("text",text)
            val c = URL(URL(BuildConfig.API_URL),"analyze").openConnection() as HttpsURLConnection
            try {
                c.instanceFollowRedirects = false; c.requestMethod = "POST"; c.doOutput = true
                c.connectTimeout = 5000; c.readTimeout = 18000
                c.setRequestProperty("Content-Type","application/json")
                c.outputStream.use { it.write(body.toString().toByteArray()) }
                require(c.responseCode == 200)
                val result = JSONObject(c.inputStream.bufferedReader().use { it.readText() })
                val level = result.getString("level")
                require(level in listOf("RED","YELLOW","GREEN"))
                Verdict(if (localRed) "RED" else level, if (localRed) "High-risk wording detected" else "Gemini • "+result.getString("category").replace('_',' '))
            } finally { c.disconnect() }
        }.getOrDefault(fallback)
    }
}
