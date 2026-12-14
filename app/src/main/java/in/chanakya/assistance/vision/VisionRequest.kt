package `in`.chanakya.assistance.vision

import android.graphics.*
import android.util.Base64
import androidx.camera.core.ImageProxy
import `in`.chanakya.assistance.BuildConfig
import java.io.ByteArrayOutputStream
import java.net.URL
import javax.net.ssl.HttpsURLConnection
import org.json.JSONObject

object VisionRequest {
    fun encode(frame:ImageProxy):String {
        // ImageCapture's default in-memory output is JPEG. Re-encode pixels to omit metadata.
        require(frame.format == ImageFormat.JPEG)
        val data = frame.planes.first().buffer.let { ByteArray(it.remaining()).also(it::get) }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(data,0,data.size,bounds)
        var sample = 1
        while (maxOf(bounds.outWidth,bounds.outHeight)/sample > 2400) sample *= 2
        val bitmap = requireNotNull(BitmapFactory.decodeByteArray(data,0,data.size,BitmapFactory.Options().apply { inSampleSize=sample }))
        try {
            val upright = Bitmap.createBitmap(bitmap,0,0,bitmap.width,bitmap.height,
                Matrix().apply { postRotate(frame.imageInfo.rotationDegrees.toFloat()) },true)
            try {
                val output = ByteArrayOutputStream()
                for (quality in listOf(85,70,50)) {
                    output.reset(); require(upright.compress(Bitmap.CompressFormat.JPEG,quality,output))
                    if (output.size() <= 1650000) return Base64.encodeToString(output.toByteArray(),Base64.NO_WRAP)
                }
                error("Frame too large")
            } finally { if (upright !== bitmap) upright.recycle() }
        } finally { bitmap.recycle() }
    }
    fun describe(mode:VisionMode,image:String):String {
        val c = URL(URL(BuildConfig.API_URL),"vision").openConnection() as HttpsURLConnection
        try {
            c.instanceFollowRedirects=false; c.connectTimeout=5000; c.readTimeout=18000
            c.requestMethod="POST"; c.doOutput=true; c.setRequestProperty("Content-Type","application/json")
            c.outputStream.use { it.write(JSONObject().put("mode",mode.name).put("image",image).toString().toByteArray()) }
            require(c.responseCode == 200)
            return JSONObject(c.inputStream.bufferedReader().use { it.readText() }).getString("text").trim().also { require(it.isNotEmpty()) }
        } finally { c.disconnect() }
    }
}
