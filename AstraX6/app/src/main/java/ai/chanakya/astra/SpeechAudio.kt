package ai.chanakya.astra

import android.media.MediaDataSource
import android.util.Base64
import java.net.URL
import javax.net.ssl.HttpsURLConnection
import org.json.JSONObject

class SpeechAudio(private val bytes: ByteArray) : MediaDataSource() {
    override fun getSize() = bytes.size.toLong()

    override fun readAt(position: Long, buffer: ByteArray, offset: Int, size: Int): Int {
        if (position < 0 || position >= bytes.size) return -1
        val n = minOf(size, bytes.size - position.toInt())
        bytes.copyInto(buffer, offset, position.toInt(), position.toInt() + n)
        return n
    }

    override fun close() {
        bytes.fill(0)
    }

    companion object {
        fun request(session: Brain.Session, text: String, language: String): SpeechAudio {
            require(session.endpoint.isNotBlank() && session.model != "managed")
            val c = URL(session.endpoint + "/speech").openConnection() as HttpsURLConnection
            try {
                c.requestMethod = "POST"
                c.instanceFollowRedirects = false
                c.doOutput = true
                c.connectTimeout = 4000
                c.readTimeout = 8000
                c.setRequestProperty("Authorization", "Bearer " + session.key)
                c.setRequestProperty("Content-Type", "application/json")
                c.outputStream.use {
                    it.write(
                        JSONObject()
                            .put("text", text.take(1200))
                            .put("language", language)
                            .toString()
                            .toByteArray()
                    )
                }
                require(c.responseCode == 200)
                val audio =
                    JSONObject(c.inputStream.bufferedReader().use { it.readText() })
                        .getString("audioContent")
                return SpeechAudio(Base64.decode(audio, Base64.DEFAULT))
            } finally {
                c.disconnect()
            }
        }
    }
}
