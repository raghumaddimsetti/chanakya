package ai.chanakya.astra

import java.net.URL
import javax.net.ssl.HttpsURLConnection
import org.json.*

object Gemini {
    const val api = "https://generativelanguage.googleapis.com/v1beta/models"

    fun choose(names: List<String>): String? =
        names
            .filter { it.matches(Regex("gemini-[0-9]+([.][0-9]+)?-flash(-lite)?")) }
            .sortedWith(
                compareByDescending<String> { it.contains("lite") }
                    .thenByDescending {
                        it.substringAfter("gemini-").substringBefore("-").toDoubleOrNull() ?: 0.0
                    }
            )
            .firstOrNull()

    fun issue(code: Int) =
        when (code) {
            400,
            401,
            403 -> "Check your Gemini key, project access and model settings."
            404 -> "Model unavailable. Retry with the model field blank."
            429 -> "Gemini quota or rate limit reached. Check quota or retry later."
            in 500..599 -> "AI service unavailable. Try again shortly."
            else -> "AI request failed ($code)."
        }

    fun verify(key: String, custom: String): String {
        require(key.isNotBlank() && key.none { it.isWhitespace() })
        fun request(url: String, body: String? = null): JSONObject {
            val c = URL(url).openConnection() as HttpsURLConnection
            try {
                c.connectTimeout = 12000
                c.readTimeout = 20000
                c.instanceFollowRedirects = false
                c.setRequestProperty("x-goog-api-key", key)
                if (body != null) {
                    c.requestMethod = "POST"
                    c.doOutput = true
                    c.setRequestProperty("Content-Type", "application/json")
                    c.outputStream.use { it.write(body.toByteArray()) }
                }
                if (c.responseCode !in 200..299) error(issue(c.responseCode))
                return JSONObject(c.inputStream.bufferedReader().use { it.readText() })
            } finally {
                c.disconnect()
            }
        }
        val model =
            custom.ifBlank {
                val a = request("$api?pageSize=1000").getJSONArray("models")
                val names =
                    (0 until a.length())
                        .map { a.getJSONObject(it) }
                        .filter {
                            it.optJSONArray("supportedGenerationMethods")?.let { methods ->
                                (0 until methods.length()).any { j ->
                                    methods.optString(j) == "generateContent"
                                }
                            } == true
                        }
                        .map { it.getString("name").removePrefix("models/") }
                choose(names)
                    ?: error("No stable Flash model found. Enter a model ID from your account.")
            }
        require(model.matches(Regex("gemini-[A-Za-z0-9._-]+")))
        val test =
            request(
                "$api/$model:generateContent",
                """{"contents":[{"role":"user","parts":[{"text":"Reply with OK."}]}]}""",
            )
        val parts =
            test
                .optJSONArray("candidates")
                ?.optJSONObject(0)
                ?.optJSONObject("content")
                ?.optJSONArray("parts")
        if (
            parts == null ||
                (0 until parts.length()).none {
                    parts.optJSONObject(it)?.optString("text").orEmpty().isNotBlank()
                }
        )
            error("Gemini did not return text. Try another model.")
        return model
    }
}
